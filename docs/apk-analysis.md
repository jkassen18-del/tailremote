# APK Intelligence workflow

The **APK Intelligence** workflow performs static analysis of Android APK, XAPK and APKS packages. It is intended for applications you own or are authorized to inspect.

## Run it

1. Open **Actions → APK Intelligence → Run workflow**.
2. Supply an **HTTPS download URL** to the APK/XAPK/APKS file. HTTPS redirects are followed only after each destination is checked for a public IP address.
3. Start the workflow and open its run summary.
4. Download the `apk-analysis-<run id>` artifact. It contains the package/hash metadata, JADX output and protocol-reference search results.

The URL must resolve to public IP addresses, use HTTPS on the default port, and return the file directly or redirect only to validated public HTTPS destinations. The input is limited to 500 MiB. The XAPK/APKS archive is limited to 10,000 entries and 1.5 GiB expanded size. The workflow does not accept authenticated URLs with embedded credentials.

## Included analysis

- Safe archive validation and extraction of APK entries only.
- SHA-256 hashes for the source archive and each extracted APK split.
- XAPK package/version/SDK/permission metadata when `manifest.json` is present.
- JADX decompilation of the base APK, including resources and manifest decoding.
- Search output for common pairing, discovery, Cast, SSDP, UPnP and WebSocket references.

## Safety model

- The APK is never installed or executed.
- Archive paths, traversal entries, symlinks, duplicate names, encrypted entries, suspicious compression ratios, excessive entry counts and oversized archives are rejected.
- The downloader accepts HTTPS only, rejects non-public DNS results and validates every HTTPS redirect destination before following it.
- The analysis job has read-only repository permissions and receives no repository secrets.
- JADX is pinned to v1.5.7 and its release ZIP is checked against the published SHA-256 digest.
- Raw APKs and downloaded tools are removed before artifact upload. Analysis artifacts expire after three days.
- Decompiled code may contain proprietary material. Keep artifacts within the repository's authorized audience and do not publish them or commit them to the repository.

## Limitations

JADX is a static decompiler, not a complete source recovery tool. Obfuscation, native code, reflection and dynamic loading can hide behavior. String matches are leads, not proof of a protocol. Confirm important findings by tracing call sites and testing against devices you are authorized to access. This workflow is not a malware sandbox and does not execute untrusted applications.
