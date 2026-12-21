#!/usr/bin/env python3
"""Patch a JingMatrix LSPatch 1.2 CLI jar for 16 KiB page-size devices.

LSPatch 1.2 aligns stored native libraries and the embedded
`assets/lspatch/origin.apk` entry to 4096 bytes. On Android builds with
16 KiB memory pages, bionic's loader rejects `liblspatch.so` unless its zip
data starts on a 16 KiB boundary, so patched apps crash at launch.

This changes the two alignment constants in `ApkPatcher` from 4096 to 16384
(the same change as LSPatch PR #141). Everything else in the jar is untouched.
Pass the patched jar to the normal LSPatch CLI command.
"""

import argparse
import sys
import zipfile

TARGET_CLASS = "org/lsposed/patch/ApkPatcher.class"
OLD_CONSTANT = b"\x11\x10\x00"  # sipush 4096
NEW_CONSTANT = b"\x11\x40\x00"  # sipush 16384
EXPECTED_OCCURRENCES = 2


def patch_jar(source, destination):
    with zipfile.ZipFile(source, "r") as src:
        try:
            class_bytes = src.read(TARGET_CLASS)
        except KeyError:
            raise SystemExit("%s does not contain %s" % (source, TARGET_CLASS))
        count = class_bytes.count(OLD_CONSTANT)
        if count != EXPECTED_OCCURRENCES:
            raise SystemExit(
                "expected %d alignment constants in %s, found %d; "
                "this script targets JingMatrix LSPatch 1.2"
                % (EXPECTED_OCCURRENCES, TARGET_CLASS, count)
            )
        patched = class_bytes.replace(OLD_CONSTANT, NEW_CONSTANT)
        with zipfile.ZipFile(destination, "w") as dst:
            for item in src.infolist():
                data = patched if item.filename == TARGET_CLASS else src.read(item.filename)
                dst.writestr(item, data)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", help="original lspatch.jar")
    parser.add_argument("destination", help="patched jar to write")
    args = parser.parse_args()
    patch_jar(args.source, args.destination)
    print("Wrote 16 KiB-aligned LSPatch jar: %s" % args.destination)


if __name__ == "__main__":
    main()
