# APK Intelligence workflow

The **APK Intelligence** workflow performs static analysis of Android APK, XAPK and APKS packages. It is intended for applications you own or are authorized to inspect.

## Run it

1. Open **Actions → APK Intelligence → Run workflow**.
2. Supply an **HTTPS download URL** to the APK/XAPK/APKS file. HTTPS redirects are followed only after each destination is checked for a public IP address.
3. Start the workflow and open its run summary.
4. Download the `apk-analysis-<run id>` artifact. It contains package/hash metadata and a sanitised class/method index, not the original APK or decompiled source.

The URL must resolve to public IP addresses, use HTTPS on the default port, and return the file directly or redirect only to validated public HTTPS destinations. The input is limited to 500 MiB. The XAPK/APKS archive is limited to 10,000 entries and 1.5 GiB expanded size. The workflow does not accept authenticated URLs with embedded credentials or signed query URLs that must remain secret.

## Included analysis

- Safe archive validation and extraction of APK entries only.
- SHA-256 hashes for the source archive and each extracted APK split.
- XAPK package/version/SDK/permission metadata when `manifest.json` is present.
- JADX decompilation of the base APK inside the ephemeral runner.
- A sanitised index of relevant class names, method signatures and constant identifiers; source lines and string literal values are excluded.

## Safety model

- The APK is never installed or executed.
- Archive paths, traversal entries, symlinks, duplicate names, encrypted entries, suspicious compression ratios, excessive entry counts and oversized archives are rejected.
- The downloader accepts HTTPS only, rejects non-public DNS results and validates every HTTPS redirect destination before following it.
- The analysis job has read-only repository permissions and receives no repository secrets.
- JADX is pinned to v1.5.7 and its release ZIP is checked against the published SHA-256 digest.
- Raw APKs, downloaded tools and full decompiled source are removed before artifact upload. Analysis artifacts expire after three days.
- **This repository is public. GitHub Actions artifacts are therefore not private.** The workflow uploads only metadata and a sanitised symbol index; it deliberately does not upload the APK or decompiled source.

## Limitations

JADX is a static decompiler, not a complete source recovery tool. Obfuscation, native code, reflection and dynamic loading can hide behavior. A symbol index is a navigation aid, not proof of a protocol. Confirm important findings by tracing call sites and testing against devices you are authorized to access. This workflow is not a malware sandbox and does not execute untrusted applications.
