#!/usr/bin/env python3
"""Create a source-free index of relevant decompiled symbols for public artifacts."""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path

RELEVANT_FILE = re.compile(
    r"pair|androidservice|remote|connectsdk|discover|firetv|castservice|device|"
    r"whisperlink|devicepicker|registrar|explorer|transport",
    re.I,
)
CLASS_DECL = re.compile(r"\\b(class|interface|enum)\\s+([A-Za-z_$][\\w$]*)")
METHOD_DECL = re.compile(r"^\\s*(?:(?:public|protected|private|static|final|synchronized|abstract|override|open|internal|native|default)\\s+)*[\\w.$<>?,\\[\\] ]+\\s+([A-Za-z_$][\\w$]*)\\s*\\([^;]*\\)\\s*(?:throws\\s+[\\w., ]+)?\\s*\\{")
SYMBOL = re.compile(r"\\b[A-Z][A-Z0-9_]{3,}\\b")
TERMS = re.compile(r"pair|pin|code|auth|cert|tls|ssl|socket|websocket|remote|service|discovery|mdns|ssdp|port|protobuf|request|ack|transport|whisper", re.I)
CONTROL = {"if", "for", "while", "switch", "catch", "synchronized", "return", "throw", "new"}


def summarize(source_dir: Path) -> dict:
    files = sorted(source_dir.rglob("*.java")) if source_dir.exists() else []
    relevant = [path for path in files if RELEVANT_FILE.search(str(path))]
    records = []
    symbols = set()
    for path in relevant:
        text = path.read_text(encoding="utf-8", errors="replace")
        classes = sorted(set(match.group(2) for match in CLASS_DECL.finditer(text)))
        methods = []
        for line in text.splitlines():
            if len(methods) >= 120:
                break
            match = METHOD_DECL.match(line)
            if match and match.group(1) not in CONTROL:
                signature = re.sub(r"\\s+", " ", line.strip())
                if len(signature) <= 240:
                    methods.append(signature)
        without_literals = re.sub(r'"(?:\\\\.|[^"\\\\])*"', '""', text)
        symbols.update(SYMBOL.findall(without_literals))
        records.append({
            "file": path.relative_to(source_dir).as_posix(),
            "classes": classes,
            "method_signatures": methods,
        })
    return {
        "summary_type": "symbol-index-only; no decompiled source or string literal values are included",
        "java_files_scanned": len(files),
        "relevant_files_indexed": len(records),
        "relevant_constant_identifiers": sorted(symbol for symbol in symbols if TERMS.search(symbol))[:500],
        "files": records[:500],
    }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source-dir", required=True, type=Path)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(summarize(args.source_dir), indent=2), encoding="utf-8")
    print("Wrote sanitised class/method index; source files and string literal values are excluded")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
