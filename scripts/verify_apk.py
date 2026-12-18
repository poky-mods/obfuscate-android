#!/usr/bin/env python3
"""Verify that a built APK is a real archive with DEX and no plaintext test secrets.

The test app's `internal` package is the obfuscation target: its class name must
be renamed away and its string literal must not survive in plaintext.
"""
import sys
import zipfile
from pathlib import Path

# Literals that must be encoded away by the obfuscation transform.
SECRETS = (b"internal-secret-token",)
# Class names that must disappear from the DEX after renaming.
FORBIDDEN_CLASSES = (b"Lcom/example/obfuscate/test/internal/ObfuscatedDemo;",)


def main() -> int:
    if len(sys.argv) != 2:
        print("usage: verify_apk.py <path-to-apk>", file=sys.stderr)
        return 2

    apk = Path(sys.argv[1])
    if not apk.is_file():
        print(f"APK not found: {apk}", file=sys.stderr)
        return 1

    with zipfile.ZipFile(apk) as archive:
        names = archive.namelist()
        dex = [name for name in names
               if name == "classes.dex" or name.startswith("classes") and name.endswith(".dex")]
        if not dex:
            print("APK has no classes.dex", file=sys.stderr)
            return 1
        if "AndroidManifest.xml" not in names:
            print("APK has no AndroidManifest.xml", file=sys.stderr)
            return 1

        total = 0
        for name in dex:
            payload = archive.read(name)
            total += len(payload)
            for secret in SECRETS:
                if secret in payload:
                    print(f"plaintext literal {secret!r} survived in {name}", file=sys.stderr)
                    return 1
            for forbidden in FORBIDDEN_CLASSES:
                if forbidden in payload:
                    print(f"unrenamed class {forbidden.decode()} still present in {name}", file=sys.stderr)
                    return 1

        print(f"OK: {apk} ({apk.stat().st_size} bytes), {len(dex)} DEX file(s), {total} DEX bytes")
        print("OK: obfuscated string literals and class names are not present in DEX")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
