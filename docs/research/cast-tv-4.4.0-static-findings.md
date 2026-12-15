# Cast TV 4.4.0 — preliminary static findings

**Source supplied by the project owner:** `Cast+for+Chromecast+&+TV+Cast_4.4.0_APKPure.xapk`  
**Analysis mode:** archive inspection and DEX string extraction only. The application was not installed or executed. No third-party scanning service was used.

## Package metadata observed

- Package: `com.casttv.castforchromecast.screencast`
- Version name: `4.4.0`
- Version code: `44003`
- Minimum SDK: 24
- Target SDK: 36
- XAPK contains a base APK, an ARM64 split, an xxhdpi split, and `manifest.json`.
- Declared network-related permissions include `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, and `CHANGE_WIFI_MULTICAST_STATE`.

## Pairing and discovery leads found in DEX strings

The base APK contains references to the Connect SDK family, including:

- `com.connectsdk.discovery.DiscoveryManager`
- `com.connectsdk.discovery.provider.SSDPDiscoveryProvider`
- `com.connectsdk.discovery.provider.CastDiscoveryProvider`
- `com.connectsdk.device.ConnectableDevice`
- `com.connectsdk.device.PairingDialog`
- `com.connectsdk.service.DeviceService$PairingType`
- `com.connectsdk.service.AndroidService` and `com.connectsdk.service.NewAndroidService`
- `com.connectsdk.service.FireTVService`
- `com.connectsdk.service.WebOSTVService`, `RokuService`, `DLNAService`, `CastService`, and `AirPlayService`
- `com.connectsdk.device.PairingCodeDialog`

Additional protocol-related strings include `PAIRINGREQUEST`, `PAIRINGREQUESTACK`, `PairingRequestAck`, `STATE_PAIRING`, and WebSocket handshake/header strings.

## What this establishes — and what it does not

The package appears to bundle a Connect SDK-derived multi-platform discovery/control stack, with pairing UI and an Android-specific service. SSDP and Cast discovery providers are present. Pairing request/acknowledgement message names and WebSocket support are present in the DEX strings.

These are strong leads for the TV pairing experience described by the owner. However, string extraction does **not** prove that the observed pairing dialog uses the Android TV Remote Service protocol, which device service is selected for a particular TV, the exact discovery service type/port, or the authentication/key exchange sequence. Those require JADX source-level tracing and controlled testing against an owner-authorized TV.

## TailRemote implementation decision

Do not copy proprietary implementation code or assume a single universal protocol. Continue to keep these capabilities separate:

1. Android TV native remote pairing/control, only for devices exposing a compatible service.
2. Google Cast media sessions, through the existing Cast sender.
3. ADB-over-TCP control, including the existing Tailscale route.
4. Other receiver protocols (for example DLNA/SSDP or Fire TV-specific control) as distinct, capability-detected transports.

The current TailRemote app has Google Cast sender support and ADB-over-TCP control, but no native pairing flow. The next implementation step is source-level inspection of `NewAndroidService`, `PairingClient` and the pairing dialog, followed by protocol verification before adding a dependency or writing transport code.

## Limitations

- JADX has not yet been run against this XAPK in this environment.
- No live network capture or TV pairing session was performed.
- No protocol ports, certificate format, cryptographic handshake or pairing code algorithm are asserted here.
- The supplied XAPK is not included in the repository or analysis artifacts.
