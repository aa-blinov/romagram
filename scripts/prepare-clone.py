#!/usr/bin/env python3
"""Prepare an APKEditor-decoded Instagram host for the side-by-side clone build.

Usage:
    python3 scripts/prepare-clone.py DECODED_DIR \
        [--package com.romagram.clone] [--label "Romagram Clone"]

The decoded directory is expected to come from:
    java -Xmx4g -jar APKEditor.jar d -i BRANDED_HOST.apk -o DECODED_DIR -t xml -f

The script changes the manifest package, rewrites every declared provider
authority and app-defined permission to the clone namespace, updates matching
hardcoded authority string literals in smali, and changes the launcher label
resource value. Component class names stay untouched because they refer to
classes inside the Instagram DEX files.
"""

import argparse
import os
import re
import sys


OLD_PACKAGE = "com.instagram.android"
OLD_NAMESPACE = "com.instagram."


def map_authority(old, new_package):
    if old.startswith(OLD_PACKAGE + "."):
        return new_package + "." + old[len(OLD_PACKAGE) + 1:]
    if old.startswith(OLD_NAMESPACE):
        return new_package + "." + old[len(OLD_NAMESPACE):]
    return old


def prepare(decoded_dir, new_package, label, label_resource):
    manifest_path = os.path.join(decoded_dir, "AndroidManifest.xml")
    if not os.path.isfile(manifest_path):
        raise SystemExit("missing %s" % manifest_path)
    manifest = open(manifest_path, encoding="utf-8").read()
    package_attr = 'package="%s"' % OLD_PACKAGE
    if package_attr not in manifest:
        raise SystemExit("manifest does not contain %s" % package_attr)
    manifest = manifest.replace(package_attr, 'package="%s"' % new_package, 1)

    app_start = manifest.find("<application")
    app_end = manifest.find("</application>")
    if app_start < 0 or app_end < 0:
        raise SystemExit("manifest has no <application> section")
    app = manifest[app_start:app_end]
    old_authorities = sorted(set(re.findall(r'android:authorities="([^"]+)"', app)))
    mapping = {}
    for old in old_authorities:
        new = map_authority(old, new_package)
        if new != old:
            mapping[old] = new

    def replace_authority(match):
        old = match.group(1)
        return 'android:authorities="%s"' % mapping.get(old, old)

    manifest = re.sub(r'android:authorities="([^"]+)"', replace_authority, manifest)
    manifest = manifest.replace(
        'android:name="%s.permission.' % OLD_PACKAGE,
        'android:name="%s.permission.' % new_package,
    )
    manifest = manifest.replace(
        'android:permission="%s.permission.' % OLD_PACKAGE,
        'android:permission="%s.permission.' % new_package,
    )
    manifest = manifest.replace(
        'android:name="%s.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"' % OLD_PACKAGE,
        'android:name="%s.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"' % new_package,
    )
    manifest = manifest.replace(
        'android:taskAffinity="%s.' % OLD_PACKAGE,
        'android:taskAffinity="%s.' % new_package,
    )
    open(manifest_path, "w", encoding="utf-8").write(manifest)

    changed_files = 0
    changed_hits = 0
    if mapping:
        pattern = re.compile(
            "|".join(re.escape(key) for key in sorted(mapping, key=len, reverse=True))
        )
        smali_root = os.path.join(decoded_dir, "smali")
        for base, _dirs, files in os.walk(smali_root):
            for name in files:
                if not name.endswith(".smali"):
                    continue
                path = os.path.join(base, name)
                with open(path, encoding="utf-8") as handle:
                    content = handle.read()
                if not any(old in content for old in mapping):
                    continue
                updated, count = pattern.subn(lambda m: mapping[m.group(0)], content)
                if count and updated != content:
                    with open(path, "w", encoding="utf-8") as handle:
                        handle.write(updated)
                    changed_files += 1
                    changed_hits += count

    label_changed = False
    resources_root = os.path.join(decoded_dir, "resources")
    if os.path.isdir(resources_root):
        pattern = re.compile(
            r'(<string name="%s">)(.*?)(</string>)' % re.escape(label_resource),
            re.S,
        )
        for base, _dirs, files in os.walk(resources_root):
            if "strings.xml" not in files:
                continue
            path = os.path.join(base, "strings.xml")
            content = open(path, encoding="utf-8").read()
            updated, count = pattern.subn(
                lambda m: m.group(1) + label + m.group(3), content, count=1
            )
            if count:
                open(path, "w", encoding="utf-8").write(updated)
                label_changed = True
                break

    print("Prepared clone host in %s" % decoded_dir)
    print("Package: %s" % new_package)
    print("Authorities rewritten: %d" % len(mapping))
    print("Smali files updated: %d (%d literal replacements)" % (changed_files, changed_hits))
    print("Label updated: %s" % ("yes" if label_changed else "no"))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("decoded_dir", help="APKEditor XML-mode decoded host directory")
    parser.add_argument("--package", default="com.romagram.clone")
    parser.add_argument("--label", default="Romagram Clone")
    parser.add_argument("--label-resource", default="string_0x7f130009")
    args = parser.parse_args()
    prepare(args.decoded_dir, args.package, args.label, args.label_resource)


if __name__ == "__main__":
    try:
        main()
    except BrokenPipeError:
        sys.exit(0)
