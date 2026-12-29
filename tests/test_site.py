import json
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SITE = ROOT / "site"
HTML = (SITE / "index.html").read_text(encoding="utf-8")
CSS = (SITE / "style.css").read_text(encoding="utf-8")
JS = (SITE / "site.js").read_text(encoding="utf-8")

VERSION = re.search(
    r'versionName\s*=\s*"([^"]+)"',
    (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8"),
).group(1)
MODULE_DOWNLOAD_URL = f"https://github.com/aa-blinov/romagram/releases/download/v{VERSION}/romagram-{VERSION}.apk"
FULL_DOWNLOAD_URL = f"https://github.com/aa-blinov/romagram/releases/download/v{VERSION}/romagram-full-{VERSION}.apk"
CLONE_DOWNLOAD_URL = f"https://github.com/aa-blinov/romagram/releases/download/v{VERSION}/romagram-clone-{VERSION}.apk"


def html_text_keys():
    return set(re.findall(r'data-i18n="([^"]+)"', HTML))


def html_attribute_keys():
    return set(re.findall(r'data-i18n-(?:alt|aria-label)="([^"]+)"', HTML))


def js_language_keys(lang):
    match = re.search(r"\n    %s: \{\n(.*?)\n    \}" % lang, JS, re.S)
    if not match:
        raise AssertionError("missing %s dictionary in site.js" % lang)
    return set(re.findall(r"^      ([A-Za-z0-9]+):", match.group(1), re.M))


class LandingPageTests(unittest.TestCase):
    def test_required_files_and_assets_exist(self):
        for rel in [
            "index.html",
            "style.css",
            "site.js",
            "assets/app-icon.png",
            "assets/app-icon-96.webp",
            "assets/apple-touch-icon.png",
            "assets/favicon.png",
            "assets/logo-wide.png",
            "assets/download-icon.png",
            "assets/app-settings.png",
            "assets/app-settings.webp",
            "assets/fonts/Onest-Variable.ttf",
            "assets/fonts/Onest-Variable.woff2",
            "assets/fonts/OFL.txt",
            "assets/og-cover.png",
        ]:
            self.assertTrue((SITE / rel).is_file(), "missing site/%s" % rel)
        for obsolete in [
            "assets/hero-horizon.webp",
            "assets/hero-midground.webp",
            "assets/hero-foreground.webp",
            "assets/LICENSE-aster.txt",
        ]:
            self.assertFalse((SITE / obsolete).exists(), "obsolete site/%s should be removed" % obsolete)

    def test_metadata_and_structured_data(self):
        self.assertIn('<meta charset="utf-8">', HTML)
        self.assertIn(f'data-version="{VERSION}"', HTML)
        self.assertIn('name="description"', HTML)
        self.assertIn('name="viewport"', HTML)
        self.assertNotIn("user-scalable=no", HTML.lower())
        self.assertNotIn("maximum-scale=1", HTML.lower())
        self.assertIn('property="og:title"', HTML)
        self.assertIn('rel="canonical"', HTML)
        self.assertIn('rel="stylesheet" href="style.css"', HTML)
        self.assertIn('src="site.js"', HTML)
        self.assertIn('rel="preload" href="assets/app-settings.webp"', HTML)
        block = re.search(r'<script type="application/ld\+json">(.*?)</script>', HTML, re.S)
        self.assertIsNotNone(block)
        data = json.loads(block.group(1))
        self.assertEqual(data["name"], "Romagram")
        self.assertEqual(data["softwareVersion"], VERSION)
        self.assertIn("Android", data["operatingSystem"])
        self.assertNotIn("459.1.0.56.68", data["description"])
        desc_meta = re.search(r'<meta name="description" content="([^"]+)"', HTML).group(1)
        self.assertNotIn("459.1.0.56.68", desc_meta)

    def test_dynamic_version_sync_and_no_ig_version_in_hero(self):
        self.assertEqual(HTML.count("459.1.0.56.68"), 1)
        self.assertIn('data-i18n="faq2A">Instagram 459.1.0.56.68', HTML)
        self.assertIn('data-release-asset="full"', HTML)
        self.assertIn('data-release-asset="clone"', HTML)
        self.assertIn('data-release-filename="full"', HTML)
        self.assertIn('data-release-filename="clone"', HTML)
        self.assertIn("data-version-label", HTML)
        self.assertIn("api.github.com/repos/aa-blinov/romagram/releases/latest", JS)
        self.assertIn("{version}", JS)
        self.assertNotIn("459.1.0.56.68", re.search(r'heroLede: "([^"]+)"', JS).group(1))

    def test_download_buttons_point_to_stable_release_assets(self):
        self.assertIn(FULL_DOWNLOAD_URL, HTML)
        self.assertIn(CLONE_DOWNLOAD_URL, HTML)
        self.assertGreaterEqual(HTML.count(FULL_DOWNLOAD_URL), 4)
        self.assertGreaterEqual(HTML.count(CLONE_DOWNLOAD_URL), 3)
        self.assertRegex(
            HTML,
            r'id="heroDownload"\s+href="%s"' % re.escape(FULL_DOWNLOAD_URL),
        )
        self.assertIn("self-signed", HTML.lower())

    def test_landing_page_offers_only_app_and_clone_not_module(self):
        self.assertNotIn(MODULE_DOWNLOAD_URL, HTML)
        self.assertNotIn("romagram.apk", HTML)
        self.assertNotIn(f"romagram-{VERSION}.apk", HTML)
        self.assertNotIn("module", HTML.lower())
        self.assertNotIn("downloadModule", JS)
        self.assertNotIn("step1ModuleLink", JS)
        self.assertNotIn("Модуль", JS)

    def test_disclaimer_covers_required_statements(self):
        lower = HTML.lower()
        for phrase in [
            "not affiliated",
            "meta platforms",
            "self-signed",
            "unknown developer",
            f"romagram-full-{VERSION}.apk",
            f"romagram-clone-{VERSION}.apk",
            "patched build",
            "terms of service",
            "permanent ban",
            "warranty",
        ]:
            self.assertIn(phrase, lower)

    def test_english_and_russian_dictionaries_cover_all_html_keys(self):
        html_keys = html_text_keys()
        attr_keys = html_attribute_keys()
        en_keys = js_language_keys("en")
        ru_keys = js_language_keys("ru")
        self.assertEqual(en_keys, ru_keys)
        self.assertEqual(html_keys - en_keys, set())
        self.assertEqual(attr_keys - en_keys, set())
        self.assertGreaterEqual(len(en_keys), 70)

    def test_russian_copy_and_language_switcher(self):
        for phrase in ["для Instagram", "Скачать Full APK", "Дисклеймер", "Частые вопросы", "слежку"]:
            self.assertIn(phrase, JS)
        self.assertIn("lang-switch", HTML)
        self.assertIn('data-lang-btn="en"', HTML)
        self.assertIn('data-lang-btn="ru"', HTML)
        self.assertIn("navigator.languages", JS)

    def test_russian_copy_addresses_the_reader_informally(self):
        formal = re.compile(
            r"(?<![а-яё])(вы|вас|ваш|ваша|ваше|ваши|вам)(?![а-яё])|"
            r"Скачайте|Установите|Откройте|войдите|найдите|используйте|"
            r"делайте|пользуйтесь|передавайте|загляните|Сохраняйте|"
            r"скрывайте|выбирайте|загружайте|Скрывайте|Блокируйте|"
            r"Ставьте|удалите|Отключите|Попробуйте",
            re.IGNORECASE,
        )
        self.assertIsNone(formal.search(JS))
        for phrase in ["Скачай", "Войди", "открой", "удали", "Отключи"]:
            self.assertIn(phrase, JS)

    def test_faq_opens_one_item_at_a_time(self):
        details = re.findall(r"<details\b[^>]*>", HTML)
        self.assertGreaterEqual(len(details), 5)
        for tag in details:
            self.assertIn('name="faq"', tag)
        self.assertIn("setUpFaq", JS)
        self.assertIn('querySelectorAll(".faq-list details")', JS)
        self.assertIn("other.open = false", JS)

    def test_meta_prism_structure_and_full_feature_catalog(self):
        combined = HTML + CSS + JS
        for removed in ["For Roma", "love-heart", "hero-heart", "With love for my friend Roma", "backdrop-heart", "closing-heart"]:
            self.assertNotIn(removed, combined)
        for section in ['id="features"', 'id="all-features"', 'id="downloads"', 'id="install"', 'id="faq"', 'id="disclaimer"']:
            self.assertIn(section, HTML)
        self.assertIn("prism-stage", HTML)
        self.assertIn("spec-grid", HTML)
        self.assertIn("builds-grid", HTML)
        for feature in [
            "Ghost: Stories",
            "Ghost: Direct",
            "Ghost: Typing",
            "Ghost: Live",
            "Ghost: Screenshot",
            "Ghost: Online",
            "Direct: Keep Deleted",
            "Direct: Unlimited View Once",
            "Disable Analytics",
            "Remove Ads",
            "Clean Feed",
            "Hide Meta AI",
            "Carousel Start First",
            "Confirm Like",
            "Confirm Direct Call",
            "Disable Swipe Nav",
            "External Browser",
            "Clickable Links",
            "Copy Captions and Bio",
            "HD Profile Picture",
            "Exact Post Dates",
            "One-Tap Downloads",
            "Feed Post Quality",
            "Disable Video Autoplay",
            "High Quality Upload",
            "Background Saver",
            "Disable FBNS and MQTT",
            "Native Bytecode Patch",
        ]:
            self.assertIn(feature, HTML)

    def test_no_em_dashes_dot_separators_or_emojis(self):
        for forbidden in ["—", "•", "·", "🙂"]:
            self.assertNotIn(forbidden, HTML, f"found forbidden character {forbidden!r} in index.html")
            self.assertNotIn(forbidden, JS, f"found forbidden character {forbidden!r} in site.js")
        self.assertNotIn("•", CSS)
        self.assertNotIn("·", CSS)

    def test_accessibility_hooks(self):
        self.assertIn('class="skip-link"', HTML)
        self.assertIn('href="#main"', HTML)
        self.assertIn('<main id="main">', HTML)
        self.assertIn(":focus-visible", CSS)
        self.assertIn("cursor: pointer", CSS)
        self.assertIn("prefers-reduced-motion", CSS)
        self.assertIn('aria-controls="nav-links"', HTML)
        self.assertIn("data-nav-toggle", HTML)
        self.assertIn('data-i18n-alt="showcaseAlt"', HTML)
        self.assertIn("setUpNav", JS)
        self.assertEqual(HTML.count("<h1"), 1)

    def test_design_system_css_avoids_banned_hacks(self):
        self.assertNotIn("gradient-text", CSS)
        self.assertNotIn("backdrop-filter", CSS)
        for token in ["--blue: #0866ff", "--ink: #0b0d10", "@font-face", "Onest"]:
            self.assertIn(token, CSS)

    def test_local_links_and_images_resolve(self):
        for attr in re.findall(r'(?:href|src)="([^"]+)"', HTML):
            if attr.startswith(("http://", "https://", "#", "mailto:")):
                continue
            target = (SITE / attr).resolve()
            self.assertTrue(target.exists(), "broken local reference: %s" % attr)

    def test_no_external_runtime_dependencies(self):
        self.assertNotIn("cdn.", HTML.lower())
        self.assertNotIn("fonts.googleapis", HTML.lower())
        self.assertNotIn("unpkg.com", HTML.lower())
        self.assertNotIn("cdnjs", HTML.lower())

    def test_motion_stays_minimal_and_clean(self):
        for removed in ["setUpMagnetic", "data-magnetic", "--mag-x", "--tilt-x", "--glare-x", "--hero-px", "pointermove"]:
            self.assertNotIn(removed, HTML + CSS + JS)


if __name__ == "__main__":
    unittest.main()
