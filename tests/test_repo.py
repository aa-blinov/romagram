import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
README = (ROOT / "README.md").read_text(encoding="utf-8")
PRODUCT = (ROOT / "PRODUCT.md").read_text(encoding="utf-8")
DESIGN = (ROOT / "DESIGN.md").read_text(encoding="utf-8")
GITIGNORE = (ROOT / ".gitignore").read_text(encoding="utf-8")


def relative_links(text):
    links = []
    for target in re.findall(r"(?<!!)\[[^\]]*\]\(([^)]+)\)", text):
        if target.startswith(("http://", "https://", "#", "mailto:")):
            continue
        links.append(target.split("#", 1)[0])
    return links


class RepositoryTests(unittest.TestCase):
    def test_required_house_files_exist(self):
        for rel in [
            "README.md",
            "AGENTS.md",
            "PRODUCT.md",
            "DESIGN.md",
            "CHANGELOG.md",
            "CONTRIBUTING.md",
            "CODE_OF_CONDUCT.md",
            "SECURITY.md",
            "LICENSE",
            ".editorconfig",
            ".gitignore",
            ".impeccable/config.json",
            ".impeccable/design.json",
            ".github/workflows/ci.yml",
            ".github/workflows/house-style.yml",
            ".github/workflows/release.yml",
            ".github/workflows/pages.yml",
            ".github/ISSUE_TEMPLATE/bug_report.md",
            "docs/README.md",
            "docs/architecture.md",
            "docs/build.md",
            "docs/disclaimer.md",
            "docs/screenshots/README.md",
            "docs/screenshots/landing-en.png",
            "docs/screenshots/landing-ru.png",
        ]:
            self.assertTrue((ROOT / rel).is_file(), "missing %s" % rel)

    def test_readme_links_resolve(self):
        for target in relative_links(README):
            if target.startswith(("http://", "https://")):
                continue
            self.assertTrue((ROOT / target).exists(), "README link missing: %s" % target)

    def test_docs_links_resolve(self):
        for path in (ROOT / "docs").rglob("*.md"):
            text = path.read_text(encoding="utf-8")
            for target in relative_links(text):
                resolved = (path.parent / target).resolve()
                self.assertTrue(resolved.exists(), "%s -> %s missing" % (path.relative_to(ROOT), target))

    def test_product_and_design_markers(self):
        self.assertIn("impeccable:product-schema 1", PRODUCT)
        self.assertIn("## Brand Commitments", PRODUCT)
        self.assertIn("## Accessibility & Inclusion", PRODUCT)
        self.assertIn("name: romagram", DESIGN)
        self.assertIn("## Do's and Don'ts", DESIGN)

    def test_large_binaries_are_ignored(self):
        for pattern in ["*.apk", "work/", "out/", "tools/", "build/", "dist/"]:
            self.assertIn(pattern, GITIGNORE)

    def test_no_template_markers_in_committed_docs(self):
        for path in list(ROOT.glob("*.md")) + list((ROOT / "docs").rglob("*.md")):
            text = path.read_text(encoding="utf-8")
            self.assertNotIn("house-style: template", text, "%s still has template marker" % path)
            self.assertNotIn("{{", text, "%s still has placeholder token" % path)

    def test_module_version_is_consistent(self):
        gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
        html = (ROOT / "site/index.html").read_text(encoding="utf-8")
        version = re.search(r'versionName\s*=\s*"([^"]+)"', gradle).group(1)
        self.assertIn(f'data-version="{version}"', html)
        self.assertIn(f'"softwareVersion": "{version}"', html)
        self.assertIn(f"romagram-full-{version}.apk", html)
        self.assertIn(f"romagram-clone-{version}.apk", html)
        self.assertIn(f"## [{version}]", (ROOT / "CHANGELOG.md").read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
