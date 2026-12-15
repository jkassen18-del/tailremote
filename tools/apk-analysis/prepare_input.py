#!/usr/bin/env python3
"""Fetch and safely prepare an APK/XAPK/APKS archive for static analysis."""
from __future__ import annotations

import argparse
import hashlib
import ipaddress
import json
import shutil
import socket
import stat
import sys
import urllib.error
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path, PurePosixPath

MAX_DOWNLOAD = 500 * 1024 * 1024
MAX_ENTRIES = 10_000
MAX_UNCOMPRESSED = 1_500 * 1024 * 1024
MAX_ENTRY = 600 * 1024 * 1024


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise urllib.error.HTTPError(req.full_url, code, "Redirects are not accepted; provide a direct download URL", headers, fp)


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def validate_public_https_url(value: str) -> None:
    parsed = urllib.parse.urlparse(value)
    if parsed.scheme != "https" or not parsed.hostname or parsed.username or parsed.password:
        raise ValueError("Download URL must be HTTPS and must not contain embedded credentials")
    if parsed.port not in (None, 443):
        raise ValueError("Only the default HTTPS port is accepted")
    try:
        addresses = {item[4][0] for item in socket.getaddrinfo(parsed.hostname, 443, type=socket.SOCK_STREAM)}
    except OSError as exc:
        raise ValueError(f"Could not resolve download host: {exc}") from exc
    if not addresses:
        raise ValueError("Download host did not resolve")
    for address in addresses:
        if not ipaddress.ip_address(address).is_global:
            raise ValueError("Download host resolves to a non-public IP address")


def download(url: str, destination: Path) -> None:
    validate_public_https_url(url)
    opener = urllib.request.build_opener(NoRedirect())
    request = urllib.request.Request(url, headers={"User-Agent": "TailRemote-APK-Analysis/1.0"})
    with opener.open(request, timeout=30) as response:
        length = response.headers.get("Content-Length")
        if length and int(length) > MAX_DOWNLOAD:
            raise ValueError(f"Download exceeds {MAX_DOWNLOAD // (1024 * 1024)} MiB limit")
        total = 0
        with destination.open("wb") as output:
            while True:
                chunk = response.read(1024 * 1024)
                if not chunk:
                    break
                total += len(chunk)
                if total > MAX_DOWNLOAD:
                    raise ValueError("Download exceeded the 500 MiB limit")
                output.write(chunk)
    if destination.stat().st_size == 0:
        raise ValueError("Downloaded file is empty")


def safe_apk_entries(archive: zipfile.ZipFile):
    infos = archive.infolist()
    if len(infos) > MAX_ENTRIES:
        raise ValueError("Archive contains too many entries")
    total = 0
    seen = set()
    apk_infos = []
    for info in infos:
        name = info.filename
        path = PurePosixPath(name)
        mode = (info.external_attr >> 16) & 0xFFFF
        if path.is_absolute() or ".." in path.parts or "\\" in name or (len(name) > 1 and name[1] == ":"):
            raise ValueError(f"Unsafe archive path rejected: {name!r}")
        if stat.S_ISLNK(mode):
            raise ValueError(f"Archive symlink rejected: {name!r}")
        if name in seen:
            raise ValueError(f"Duplicate archive entry rejected: {name!r}")
        seen.add(name)
        if info.flag_bits & 0x1:
            raise ValueError("Encrypted archive entries are not supported")
        if info.file_size > MAX_ENTRY:
            raise ValueError(f"Archive entry exceeds size limit: {name!r}")
        total += info.file_size
        if total > MAX_UNCOMPRESSED:
            raise ValueError("Archive expands beyond the 1.5 GiB safety limit")
        if info.file_size > 0 and info.compress_size == 0:
            raise ValueError(f"Invalid compressed size for {name!r}")
        if info.compress_size and info.file_size / info.compress_size > 250:
            raise ValueError(f"Suspicious compression ratio for {name!r}")
        if not info.is_dir() and path.suffix.lower() == ".apk":
            apk_infos.append(info)
    if not apk_infos:
        raise ValueError("No APK files found in the supplied archive")
    return apk_infos


def main() -> int:
    parser = argparse.ArgumentParser()
    source = parser.add_mutually_exclusive_group(required=True)
    source.add_argument("--url", help="Direct HTTPS URL to an APK/XAPK/APKS file")
    source.add_argument("--local-file", type=Path, help=argparse.SUPPRESS)
    parser.add_argument("--output-dir", required=True, type=Path)
    args = parser.parse_args()

    output = args.output_dir.resolve()
    output.mkdir(parents=True, exist_ok=True)
    incoming = output / "incoming.bin"
    apks_dir = output / "apks"
    apks_dir.mkdir(exist_ok=True)

    try:
        if args.local_file is not None:
            if not args.local_file.is_file() or args.local_file.stat().st_size > MAX_DOWNLOAD:
                raise ValueError("Local input is missing or exceeds the 500 MiB limit")
            shutil.copyfile(args.local_file, incoming)
            suffix = args.local_file.suffix.lower()
        else:
            download(args.url, incoming)
            suffix = Path(urllib.parse.urlparse(args.url).path).suffix.lower()
        input_hash = sha256(incoming)
        input_size = incoming.stat().st_size
        if suffix == ".apk":
            target = apks_dir / "base.apk"
            shutil.copyfile(incoming, target)
            if not zipfile.is_zipfile(target):
                raise ValueError("The supplied APK is not a valid ZIP-based APK archive")
            apk_records = [{"archive_name": "base.apk", "output_name": "base.apk", "size_bytes": target.stat().st_size, "sha256": sha256(target)}]
            archive_manifest = None
        else:
            with zipfile.ZipFile(incoming) as archive:
                entries = safe_apk_entries(archive)
                manifest = None
                try:
                    manifest_info = archive.getinfo("manifest.json")
                    if manifest_info.file_size <= 2 * 1024 * 1024:
                        manifest = json.loads(archive.read("manifest.json"))
                except (KeyError, json.JSONDecodeError, UnicodeDecodeError):
                    pass
                if isinstance(manifest, dict) and isinstance(manifest.get("split_apks"), list):
                    order = {
                        item.get("file"): (0 if item.get("id") == "base" else index + 1)
                        for index, item in enumerate(manifest["split_apks"])
                        if isinstance(item, dict) and isinstance(item.get("file"), str)
                    }
                    entries.sort(key=lambda item: order.get(item.filename, len(order) + 1))
                else:
                    entries.sort(key=lambda item: (0 if "base" in PurePosixPath(item.filename).name.lower() else 1, item.filename))
                apk_records = []
                for index, info in enumerate(entries, start=1):
                    output_name = "base.apk" if index == 1 else f"split-{index:02d}.apk"
                    target = apks_dir / output_name
                    with archive.open(info) as source_stream, target.open("wb") as destination:
                        shutil.copyfileobj(source_stream, destination, length=1024 * 1024)
                    if not zipfile.is_zipfile(target):
                        raise ValueError(f"Archive entry is not a valid APK: {info.filename!r}")
                    apk_records.append({"archive_name": info.filename, "output_name": output_name, "size_bytes": target.stat().st_size, "sha256": sha256(target)})
                archive_manifest = manifest
        manifest_summary = None
        if isinstance(archive_manifest, dict):
            manifest_summary = {
                key: archive_manifest.get(key)
                for key in ("package_name", "name", "version_name", "version_code", "min_sdk_version", "target_sdk_version", "permissions", "split_configs")
            }
        report = {
            "input_sha256": input_hash,
            "input_size_bytes": input_size,
            "input_extension": suffix or "unknown",
            "archive_manifest": manifest_summary,
            "apk_files": apk_records,
            "note": "Static analysis only. APK files were not executed. The original archive is excluded from the uploaded report artifact.",
        }
        (output / "metadata.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
        incoming.unlink(missing_ok=True)
        print(f"Prepared {len(apk_records)} APK file(s); source SHA-256: {input_hash}")
        return 0
    except Exception as exc:
        incoming.unlink(missing_ok=True)
        shutil.rmtree(apks_dir, ignore_errors=True)
        print(f"APK preparation failed: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
