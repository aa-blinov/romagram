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
            "assets/apple-touch-icon.png",
            "assets/favicon.png",
            "assets/logo-wide.png",
            "assets/download-icon.png",
            "assets/app-settings.png",
            "assets/hero-horizon.webp",
            "assets/hero-midground.webp",
            "assets/hero-foreground.webp",
            "assets/LICENSE-aster.txt",
            "assets/fonts/Onest-Variable.ttf",
            "assets/fonts/OFL.txt",
            "assets/og-cover.png",
        ]:
            self.assertTrue((SITE / rel).is_file(), "missing site/%s" % rel)

    def test_metadata_and_structured_data(self):
        self.assertIn('<meta charset="utf-8">', HTML)
        self.assertIn('name="description"', HTML)
        self.assertIn('name="viewport"', HTML)
        self.assertIn('property="og:title"', HTML)
        self.assertIn('rel="canonical"', HTML)
        self.assertIn('rel="stylesheet" href="style.css"', HTML)
        self.assertIn('src="site.js"', HTML)
        self.assertIn('rel="preload" href="assets/hero-horizon.webp"', HTML)
        block = re.search(r'<script type="application/ld\+json">(.*?)</script>', HTML, re.S)
        self.assertIsNotNone(block)
        data = json.loads(block.group(1))
        self.assertEqual(data["name"], "Romagram")
        self.assertIn("Android", data["operatingSystem"])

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

    def test_russian_copy_is_present(self):
        for phrase in ["для Instagram", "Скачать приложение", "Дисклеймер", "Частые вопросы", "слежки"]:
            self.assertIn(phrase, JS)
        self.assertNotIn("lang-switch", HTML)
        self.assertNotIn("data-lang-btn", HTML)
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
        for phrase in ["Попробуй", "Войди", "открой", "Скачай", "сохраняй"]:
            self.assertIn(phrase, JS.lower() if phrase[0] == "о" else JS)

    def test_faq_opens_one_item_at_a_time(self):
        details = re.findall(r"<details\b[^>]*>", HTML)
        self.assertGreaterEqual(len(details), 4)
        for tag in details:
            self.assertIn('name="faq"', tag)
        self.assertIn("setUpFaq", JS)
        self.assertIn('querySelectorAll(".faq-list details")', JS)
        self.assertIn("other.open = false", JS)

    def test_aster_editorial_structure_and_romance(self):
        for phrase in [
            "With love for my friend Roma",
            "Who is so far away, yet always so close to my heart",
            "For Roma",
            "love-heart",
            "hero-heart",
            "backdrop-heart",
            "closing-heart",
            "heart-beat",
            "heart-float",
            "love-chips",
            "loveSignature",
            "love-stamp",
        ]:
            self.assertIn(phrase, HTML + CSS + JS)
        for phrase in [
            "С любовью для моего друга Ромы",
            "Который так далеко, но всегда так близко в сердце",
            "Обнимаю тебя через расстояние",
            "Твой палец заслуживает отдыха",
            "Лента поспокойнее",
            "и немного любви.",
        ]:
            self.assertIn(phrase, JS)
        self.assertNotIn("вы получите", JS.lower())
        self.assertIn('id="love"', HTML)
        self.assertIn('id="features"', HTML)
        self.assertIn('id="install"', HTML)
        self.assertIn('id="faq"', HTML)
        self.assertIn('id="disclaimer"', HTML)
        self.assertIn("hero-scene", HTML)
        self.assertIn("showcase-shell", HTML)
        self.assertIn("feature-grid", HTML)
        self.assertIn("faq-layout", HTML)
        self.assertGreaterEqual(HTML.count("hero-heart"), 8)
        self.assertGreaterEqual(HTML.count("closing-heart"), 4)

    def test_accessibility_hooks(self):
        self.assertIn('class="skip-link"', HTML)
        self.assertIn('href="#main"', HTML)
        self.assertIn('<main id="main">', HTML)
        self.assertIn(":focus-visible", CSS)
        self.assertIn("prefers-reduced-motion", CSS)
        self.assertNotIn('aria-pressed="true"', HTML)
        self.assertIn("aria-label=", HTML)
        self.assertIn('aria-controls="nav-links"', HTML)
        self.assertIn("data-nav-toggle", HTML)
        self.assertIn('data-i18n-alt="showcaseAlt"', HTML)
        self.assertIn("setUpNav", JS)
        self.assertEqual(HTML.count('<h1'), 1)

    def test_design_system_css_avoids_banned_hacks(self):
        self.assertNotIn("gradient-text", CSS)
        self.assertNotIn("backdrop-filter", CSS)
        self.assertNotIn("🙂", HTML + CSS + JS)
        for token in ["--blue: #0866ff", "--ink: #0b0d10", "@font-face", "Onest", "--coral:", "--display:"]:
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

    def test_motion_stays_compositor_friendly(self):
        for removed in ["setUpMagnetic", "data-magnetic", "--mag-x", "--tilt-x", "--glare-x", "--hero-px"]:
            self.assertNotIn(removed, HTML + CSS + JS)
        self.assertNotIn("pointermove", JS)
        self.assertIn("animation-timeline: scroll(root block)", CSS)
        self.assertIn("hasScrollTimeline", JS)
        self.assertIn("(hover: none), (max-width: 760px)", CSS)


if __name__ == "__main__":
    unittest.main()
