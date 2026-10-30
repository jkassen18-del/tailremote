# TailRemote installer for Windows
# Right-click > Run with PowerShell   (or: powershell -ExecutionPolicy Bypass -File install.ps1)
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
$Hub  = Join-Path $Root "hub"
Set-Location $Root

Write-Host "`n== TailRemote setup ==" -ForegroundColor Cyan

# 1. Python
$py = Get-Command python -ErrorAction SilentlyContinue
if (-not $py -or (& python --version 2>&1) -notmatch "Python 3\.(1[0-9])") {
    Write-Host "Python 3.10+ not found. Installing with winget..." -ForegroundColor Yellow
    winget install -e --id Python.Python.3.12 --accept-package-agreements --accept-source-agreements
    $env:Path = [Environment]::GetEnvironmentVariable("Path","Machine") + ";" + [Environment]::GetEnvironmentVariable("Path","User")
}

# 2. venv + packages
if (-not (Test-Path "$Hub\.venv")) { python -m venv "$Hub\.venv" }
& "$Hub\.venv\Scripts\python.exe" -m pip install --upgrade pip -q
& "$Hub\.venv\Scripts\python.exe" -m pip install -r "$Hub\requirements.txt" -q
Write-Host "Python packages installed." -ForegroundColor Green

# 3. Android platform-tools (adb) for the TV sticks
if (-not (Test-Path "$Hub\platform-tools\adb.exe")) {
    Write-Host "Downloading Android platform-tools (adb)..."
    $zip = Join-Path $env:TEMP "platform-tools.zip"
    Invoke-WebRequest "https://dl.google.com/android/repository/platform-tools-latest-windows.zip" -OutFile $zip
    Expand-Archive $zip -DestinationPath $Hub -Force
    Remove-Item $zip
}
Write-Host "adb ready." -ForegroundColor Green

# 4. Create config + token (first run of server writes config.json)
& "$Hub\.venv\Scripts\python.exe" -c "import sys; sys.path.insert(0, r'$Hub'); import os; os.chdir(r'$Hub'); import server" | Out-Null
$cfg = Get-Content "$Hub\config.json" | ConvertFrom-Json

# 5. Start automatically when you sign in (must run in your desktop session to move the mouse / take screenshots)
$startup = [Environment]::GetFolderPath("Startup")
$lnk = Join-Path $startup "TailRemote.lnk"
$ws = New-Object -ComObject WScript.Shell
$s = $ws.CreateShortcut($lnk)
$s.TargetPath = "$Hub\.venv\Scripts\pythonw.exe"
$s.Arguments = "`"$Hub\server.py`""
$s.WorkingDirectory = $Hub
$s.WindowStyle = 7
$s.Save()
Write-Host "Added to Startup (runs hidden when you sign in)." -ForegroundColor Green

# 6. Start it now
Get-CimInstance Win32_Process -Filter "Name='pythonw.exe'" | Where-Object { $_.CommandLine -like "*server.py*" } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
Start-Process "$Hub\.venv\Scripts\pythonw.exe" -ArgumentList "`"$Hub\server.py`"" -WorkingDirectory $Hub -WindowStyle Hidden
Start-Sleep 2

# 7. Publish on your tailnet with HTTPS via Tailscale Serve
$ts = "C:\Program Files\Tailscale\tailscale.exe"
if (-not (Test-Path $ts)) { $ts = "tailscale" }
$url = $null
try {
    & $ts serve --bg $cfg.port | Out-Null
    $dns = ((& $ts status --json | ConvertFrom-Json).Self.DNSName).TrimEnd(".")
    $url = "https://$dns/"
} catch {
    Write-Host "Tailscale Serve failed: $($_.Exception.Message)" -ForegroundColor Yellow
    Write-Host "Enable MagicDNS + HTTPS certificates at https://login.tailscale.com/admin/dns then run:  tailscale serve --bg $($cfg.port)" -ForegroundColor Yellow
}

Write-Host "`n================================================" -ForegroundColor Cyan
if ($url) { Write-Host " Open on your iPhone (Tailscale on):  $url" -ForegroundColor White }
Write-Host " Access token:  $($cfg.token)" -ForegroundColor White
if ($url) { Write-Host " One-tap link:  $url`?token=$($cfg.token)" -ForegroundColor White }
Write-Host " Then Safari > Share > Add to Home Screen" -ForegroundColor White
Write-Host "================================================`n" -ForegroundColor Cyan
Read-Host "Press Enter to close"
