#!/usr/bin/env python3
"""Create a source-free APK index with app call-site evidence for public artifacts."""
from __future__ import annotations

import argparse
import json
import re
from collections import Counter
from pathlib import Path

RELEVANT_FILE = re.compile(
    r"pair|androidservice|remote|connectsdk|discover|firetv|castservice|device|"
    r"whisperlink|devicepicker|registrar|explorer|transport",
    re.I,
)
CLASS_DECL = re.compile(r"\b(class|interface|enum)\s+([A-Za-z_$][\w$]*)")
METHOD_DECL = re.compile(
    r"^\s*(?:(?:public|protected|private|static|final|synchronized|abstract|override|open|internal|native|default)\s+)*"
    r"[\w.$<>?,\[\] ]+\s+([A-Za-z_$][\w$]*)\s*\([^;]*\)\s*(?:throws\s+[\w., ]+)?\s*\{"
)
SYMBOL = re.compile(r"\b[A-Z][A-Z0-9_]{3,}\b")
TERMS = re.compile(r"pair|pin|code|auth|cert|tls|ssl|socket|websocket|remote|service|discovery|mdns|ssdp|port|protobuf|request|ack|transport|whisper", re.I)
PACKAGE = re.compile(r"^\s*package\s+([A-Za-z0-9_.]+)\s*;?", re.M)
CONTROL = {"if", "for", "while", "switch", "catch", "synchronized", "return", "throw", "new"}
TARGETS = (
    "SimpleDevicePicker", "PairingDialog", "DevicePicker", "ConnectableDevice",
    "DiscoveryManager", "NewAndroidService", "AndroidService", "FireTVService",
    "FireTVDiscoveryProvider", "CastService", "CastDiscoveryProvider", "DIALService",
    "DLNAService", "WebOSTVService", "Whisperlink", "DeviceConnectService",
)
THIRD_PARTY_PREFIXES = (
    "android/", "androidx/", "kotlin/", "kotlinx/", "org/", "javax/",
    "com/amazon/", "com/connectsdk/", "com/google/", "com/facebook/",
    "com/adjust/", "com/android/", "com/bytedance/", "com/bumptech/",
)


def method_signatures(source: str, limit: int = 120) -> list[str]:
    methods = []
    for line in source.splitlines():
        match = METHOD_DECL.match(line)
        if match and match.group(1) not in CONTROL:
            signature = re.sub(r"\s+", " ", line.strip())
            if len(signature) <= 240:
                methods.append(signature)
                if len(methods) >= limit:
                    break
    return methods


def summarize(source_dir: Path) -> dict:
    files = sorted(source_dir.rglob("*.java")) if source_dir.exists() else []
    relevant = [path for path in files if RELEVANT_FILE.search(str(path))]
    records = []
    symbols = set()
    app_records = []
    call_sites = []
    package_counts: Counter[str] = Counter()
    protocol_evidence = []

    for path in files:
        source = path.read_text(encoding="utf-8", errors="replace")
        rel = path.relative_to(source_dir).as_posix()
        package_match = PACKAGE.search(source)
        package = package_match.group(1) if package_match else "(default)"
        package_counts[package] += 1
        classes = sorted(set(m.group(2) for m in CLASS_DECL.finditer(source)))
        methods = method_signatures(source)

        # Only structural metadata is emitted. String literal values and source lines are never copied.
        if RELEVANT_FILE.search(str(path)):
            without_literals = re.sub(r'"(?:\\.|[^"\\])*"', '""', source)
            symbols.update(SYMBOL.findall(without_literals))
            records.append({"file": rel, "classes": classes, "method_signatures": methods})

        if not rel.startswith(THIRD_PARTY_PREFIXES):
            app_records.append({
                "file": rel,
                "package": package,
                "classes": classes,
                "method_signatures": methods[:60],
            })

        # Record only file/class/method/target names, never a source-code excerpt.
        current_method = "(class initializer)"
        current_class = classes[0] if classes else "(unknown class)"
        for line in source.splitlines():
            class_match = CLASS_DECL.search(line)
            if class_match:
                current_class = class_match.group(2)
            method_match = METHOD_DECL.match(line)
            if method_match and method_match.group(1) not in CONTROL:
                current_method = method_match.group(1)
            for target in TARGETS:
                if target not in line:
                    continue
                if re.search(r"\bimport\s+[^;]*\b" + re.escape(target) + r"\b", line):
                    kind = "import"
                elif re.search(r"\bnew\s+" + re.escape(target) + r"\b", line):
                    kind = "construction"
                elif re.search(r"\b" + re.escape(target) + r"\s*\.", line):
                    kind = "static_or_member_reference"
                else:
                    kind = "type_or_symbol_reference"
                call_sites.append({
                    "file": rel,
                    "class": current_class,
                    "method": current_method,
                    "target": target,
                    "kind": kind,
                })

        if any(target in rel for target in ("NewAndroidService", "AndroidService", "SimpleDevicePicker", "PairingDialog", "DiscoveryManager", "FireTVService", "CastService")):
            protocol_evidence.append({"file": rel, "classes": classes, "method_signatures": methods[:160]})

    return {
        "summary_type": "sanitised-structure-and-call-site-index; no decompiled source, source lines, or string literal values are included",
        "java_files_scanned": len(files),
        "relevant_files_indexed": len(records),
        "application_package_file_counts": dict(sorted(package_counts.items(), key=lambda item: (-item[1], item[0]))[:250]),
        "application_class_files": app_records[:1500],
        "protocol_entrypoint_evidence": protocol_evidence[:200],
        "cross_reference_call_sites": call_sites[:5000],
        "relevant_constant_identifiers": sorted(symbol for symbol in symbols if TERMS.search(symbol))[:500],
        "files": records[:500],
    }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source-dir", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    report = summarize(args.source_dir)
    args.output.write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(
        "Wrote sanitised index: "
        f"{report['java_files_scanned']} Java files, "
        f"{len(report['application_class_files'])} app/other class files, "
        f"{len(report['cross_reference_call_sites'])} cross-reference sites; "
        "source and string literal values excluded"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
