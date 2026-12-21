(function () {
  "use strict";

  var translations = {
    en: {
      skip: "Skip to content",
      navFeatures: "Features",
      navInstall: "Install",
      navGoodToKnow: "Good to know",
      navDisclaimer: "Disclaimer",
      navFaq: "FAQ",
      navDownload: "Download",
      heroLine1: "Romagram",
      heroLine2: "for Instagram.",
      heroLede: "Instagram with the annoying parts turned off. No ads in your feed, no read receipts, no tracking — plus one-tap downloads and better-quality uploads. No root needed.",
      downloadFull: "Download the app",
      downloadModule: "Get the module",
      viewSource: "View source",
      heroNote: "Self-signed build, not affiliated with Meta or Instagram. Modifying Instagram can put your account at risk — use a backup account.",
      heroPoint1: "No root needed",
      heroPoint2: "Free and open source",
      heroPoint3: "Lives right inside Instagram",
      chipTelemetry: "No tracking",
      chipAds: "No ads",
      chipUpload: "Better uploads",
      mockStory1: "Your story",
      mockStory2: "friends",
      mockStory3: "reels",
      mockStory4: "explore",
      mockUser: "your feed",
      mockAudio: "Original audio",
      mockMediaTag: "No ads",
      mockSheetTitle: "More actions",
      mockDownload: "Download",
      mockDownloadMeta: "to Downloads/Romagram",
      mockSave: "Save",
      mockRemix: "Remix",
      factValueFree: "Free",
      factLabelFree: "No paid plans",
      factValueRoot: "No root",
      factLabelRoot: "Just install the app",
      factValueSignup: "No sign-up",
      factLabelSignup: "No extra account needed",
      factValueOpen: "Open source",
      factLabelOpen: "MIT license on GitHub",
      featuresTitle: "What you get",
      featuresLede: "Everything works right inside Instagram — there is no second app to open or remember.",
      tagGhost: "Ghost mode",
      featGhostTitle: "Look without leaving a trace.",
      featGhostText: "Turn off story views, read receipts, typing status and live viewer counts — each one separately.",
      featGhostMeta: "Stories · Direct · Typing · Live",
      tagAds: "No ads",
      featAdsTitle: "A feed without the ads.",
      featAdsText: "Ads disappear from your feed, Stories, Reels and Explore, so there is more room for the people you follow.",
      featAdsMeta: "Feed · Stories · Reels · Explore",
      tagDownload: "Downloads",
      featDownloadTitle: "Save photos and videos in one tap.",
      featDownloadText: "A Download button appears in post, Reel and Story menus. Files are saved to Downloads/Romagram with the username and date in the name.",
      tagTelemetry: "Less tracking",
      featTelemetryTitle: "Stop the background reporting.",
      featTelemetryText: "Analytics and crash reports are blocked before they leave your phone. The rest of the app keeps working as usual.",
      tagUpload: "Better uploads",
      featUploadTitle: "Post videos in higher quality.",
      featUploadText: "Romagram asks Instagram to keep more of the video's original quality before posting. Instagram can still compress the video afterwards.",
      tagIdentity: "A fresh look",
      featIdentityTitle: "Romagram from icon to settings.",
      featIdentityText: "The app gets the Romagram name, icon and a cleaner top bar, plus its own settings screen inside Instagram.",
      showcaseTitle: "One place for all the switches.",
      showcaseLede: "Open Settings and activity and tap Romagram at the bottom, or just hold the title bar at the top of your feed. Flip a switch and it takes effect right away — no restart needed.",
      showcasePoint1: "Open it from the bottom of Settings and activity",
      showcasePoint2: "Or hold the title bar on your feed",
      showcasePoint3: "Changes apply right away",
      settingsMockTitle: "Romagram settings",
      settingGhost: "Do not show that you viewed a story",
      settingAds: "Hide ads in feed, Stories, Reels and Explore",
      settingTelemetry: "Block analytics and crash reports",
      settingUpload: "Ask for higher video quality when uploading",
      installTitle: "Install",
      installLede: "The full download is ready to use: Romagram with Instagram inside. Already patch Instagram yourself? Grab the small module file instead.",
      step1Title: "Download the build you need",
      step1Text: "Most people want the full app. The module file is only for people who patch Instagram themselves — it cannot be opened on its own.",
      step1FullLink: "Full app (romagram-full.apk)",
      step1ModuleLink: "Module only (romagram.apk)",
      step1Link: "All releases",
      step2Title: "Install it on your phone",
      step2Text: "Open the downloaded file and allow installs from unknown sources if Android asks. Coming from the Play Store version? Uninstall Instagram first — Android will not install one over the other. Already using Romagram? Install the new file right over it to keep your login and data.",
      step3Title: "Sign in and make it yours",
      step3Text: "Open Instagram, sign in and go to Settings and activity → Romagram. Flip the switches you want — they work immediately.",
      installNote: "Prefer to patch Instagram yourself? The build notes are in",
      installNoteLink: "docs/build.md",
      notesTitle: "Good to know",
      notesLede: "A few honest notes before you install.",
      noteWorks: "Works",
      noteGood: "Good to know",
      noteLimit: "Worth knowing",
      noteFeedTitle: "The usual browsing still works",
      noteFeedText: "Feed, Reels and Stories load as usual with ad and tracking blocking turned on.",
      noteUploadTitle: "Uploads start at higher quality",
      noteUploadText: "Romagram sends a higher-quality video to Instagram, but Instagram can still compress it after you post.",
      noteDownloadTitle: "Some older Story videos may not save directly",
      noteDownloadText: "If a Story video was loaded a while ago and cannot be fetched again, Download may open your recent media instead of saving the file right away.",
      disclaimerTitle: "Disclaimer",
      disclaimerLede: "Romagram is a personal project I am sharing so other people can try it. A few things to know before you install.",
      disc1: "Romagram is an independent project. It is not affiliated with, endorsed by, or sponsored by Meta Platforms, Inc., Instagram, or Google.",
      disc2: "The builds are self-signed and are not released by Meta or Google Play. Android may warn you about an unknown developer — that is expected.",
      disc3: "The full download is the ready-made patched build with Instagram inside (romagram-full.apk). The smaller module (romagram.apk) is only for people who patch their own copy.",
      disc4: "Modifying Instagram may violate its Terms of Service and can lead to account restrictions or a permanent ban. Use a secondary account, keep backups, and do not test this on an account you cannot afford to lose.",
      disc5: "Romagram is provided as-is under the MIT License, without a warranty of fitness, stability or compatibility with future Instagram versions. It is built for one version of Instagram and may break after an update.",
      disc6: "Download only from the official repository and its GitHub Releases. An APK from anywhere else may have been changed or be unsafe.",
      faqTitle: "FAQ",
      faq1Q: "Is Romagram free?",
      faq1A: "Yes. It is a personal project, free to use, with no accounts, subscriptions or paid tiers. The source code is open under the MIT License.",
      faq2Q: "Do I need root?",
      faq2A: "No. You install it like any other Android app. The smaller module download is only for people who patch Instagram themselves — it cannot be installed or opened on its own.",
      faq3Q: "Which Instagram version does it work with?",
      faq3A: "This build is made for Instagram 459.1.0.56.68 on 64-bit Android phones. If Instagram updates, some features may stop working until Romagram is updated. Turning off automatic updates can help you stay on the supported version.",
      faq4Q: "Why does Android warn about the app?",
      faq4A: "Because the build is self-signed and does not come from Google Play or Meta, Android may call it an unknown app. That is expected. The release page lists a checksum if you want to check the file before installing.",
      faq5Q: "Do downloads always work?",
      faq5A: "Almost always. Photos and most videos save straight to your phone. If a Story video was loaded a while ago and cannot be fetched again, the Download button may open your recent media instead.",
      faq6Q: "What is the difference between the two downloads?",
      faq6A: "The full download (romagram-full.apk) is the ready-to-use patched build with Instagram inside. The module (romagram.apk) is small and only for people who patch their own Instagram copy — it has no icon and cannot be opened on its own.",
      faq7Q: "Can my account get restricted?",
      faq7A: "Modifying Instagram can break its rules, so there is a real risk of restrictions or a ban. Use a secondary account and keep backups of anything you care about.",
      bandTitle: "Give Romagram a try.",
      bandText: "Download the full app, or grab the module if you patch Instagram yourself. Read the disclaimer first — it is short and honest.",
      footerCopy: "MIT License, 2026 Alexander Blinov. Not affiliated with Meta or Instagram.",
      footerGithub: "GitHub",
      footerLicense: "License"
    },
    ru: {
      skip: "Перейти к содержанию",
      navFeatures: "Возможности",
      navInstall: "Установка",
      navGoodToKnow: "Полезно знать",
      navDisclaimer: "Дисклеймер",
      navFaq: "Вопросы",
      navDownload: "Скачать",
      heroLine1: "Romagram",
      heroLine2: "для Instagram.",
      heroLede: "Instagram без раздражающих мелочей. Никакой рекламы в ленте, отметок о прочтении и слежки — плюс скачивание фото и видео в одно касание и загрузка видео в лучшем качестве. Root не нужен.",
      downloadFull: "Скачать приложение",
      downloadModule: "Скачать модуль",
      viewSource: "Исходники",
      heroNote: "Самоподписанная сборка, не связана с Meta и Instagram. Изменение Instagram может поставить аккаунт под угрозу — используйте запасной аккаунт.",
      heroPoint1: "Root не нужен",
      heroPoint2: "Бесплатно и с открытым кодом",
      heroPoint3: "Живёт прямо внутри Instagram",
      chipTelemetry: "Без слежки",
      chipAds: "Без рекламы",
      chipUpload: "Загрузка в лучшем качестве",
      mockStory1: "Ваша история",
      mockStory2: "друзья",
      mockStory3: "рилсы",
      mockStory4: "интересное",
      mockUser: "ваша лента",
      mockAudio: "Оригинальный звук",
      mockMediaTag: "Без рекламы",
      mockSheetTitle: "Дополнительно",
      mockDownload: "Скачать",
      mockDownloadMeta: "в Downloads/Romagram",
      mockSave: "Сохранить",
      mockRemix: "Ремикс",
      factValueFree: "Бесплатно",
      factLabelFree: "Без платных тарифов",
      factValueRoot: "Без root",
      factLabelRoot: "Просто установите приложение",
      factValueSignup: "Без регистрации",
      factLabelSignup: "Дополнительный аккаунт не нужен",
      factValueOpen: "Открытый код",
      factLabelOpen: "Лицензия MIT на GitHub",
      featuresTitle: "Что вы получите",
      featuresLede: "Всё работает прямо внутри Instagram — отдельное приложение открывать не нужно.",
      tagGhost: "Режим невидимки",
      featGhostTitle: "Смотрите, не оставляя следов.",
      featGhostText: "Отключите просмотры историй, отметки о прочтении, статус «печатает» и счётчик зрителей эфира — каждый пункт отдельно.",
      featGhostMeta: "Истории · Direct · Набор · Эфир",
      tagAds: "Без рекламы",
      featAdsTitle: "Лента без рекламы.",
      featAdsText: "Реклама исчезает из ленты, историй, Reels и Explore — остаётся больше места для тех, кого вы читаете.",
      featAdsMeta: "Лента · Истории · Reels · Explore",
      tagDownload: "Скачивание",
      featDownloadTitle: "Сохраняйте фото и видео в одно касание.",
      featDownloadText: "В меню постов, Reels и историй появляется кнопка «Скачать». Файлы сохраняются в Downloads/Romagram, а в имени — имя пользователя и дата.",
      tagTelemetry: "Меньше слежки",
      featTelemetryTitle: "Остановите фоновую отчётность.",
      featTelemetryText: "Аналитика и отчёты о сбоях блокируются до отправки. Всё остальное приложение работает как обычно.",
      tagUpload: "Лучше качество загрузки",
      featUploadTitle: "Публикуйте видео в лучшем качестве.",
      featUploadText: "Romagram просит Instagram сохранить качество видео повыше перед отправкой. Instagram всё ещё может сжать видео уже на своей стороне.",
      tagIdentity: "Новый вид",
      featIdentityTitle: "Romagram от иконки до настроек.",
      featIdentityText: "У приложения появляются имя и иконка Romagram, более чистый верхний бар и собственный экран настроек внутри Instagram.",
      showcaseTitle: "Все переключатели в одном месте.",
      showcaseLede: "Откройте «Настройки и действия» и нажмите Romagram внизу или просто задержите заголовок вверху ленты. Переключатель срабатывает сразу — перезапуск не нужен.",
      showcasePoint1: "Открывается внизу раздела «Настройки и действия»",
      showcasePoint2: "Или задержите заголовок вверху ленты",
      showcasePoint3: "Изменения применяются сразу",
      settingsMockTitle: "Настройки Romagram",
      settingGhost: "Не показывать, что вы посмотрели историю",
      settingAds: "Скрывать рекламу в ленте, историях, Reels и Explore",
      settingTelemetry: "Блокировать аналитику и отчёты о сбоях",
      settingUpload: "Просить лучшее качество видео при загрузке",
      installTitle: "Установка",
      installLede: "Полная сборка готова к использованию: Romagram вместе с Instagram. Если вы сами патчите Instagram, скачайте небольшой файл модуля.",
      step1Title: "Скачайте нужную сборку",
      step1Text: "Почти всем нужно полное приложение. Модуль — только для тех, кто патчит Instagram самостоятельно, сам по себе он не запускается.",
      step1FullLink: "Приложение (romagram-full.apk)",
      step1ModuleLink: "Только модуль (romagram.apk)",
      step1Link: "Все релизы",
      step2Title: "Установите на телефон",
      step2Text: "Откройте скачанный файл и разрешите установку из неизвестных источников, если Android спросит. Переходите с версии из Play Store? Сначала удалите Instagram — поверх неё Android установку не пропустит. Уже пользуетесь Romagram? Ставьте новый файл поверх, чтобы сохранить вход и данные.",
      step3Title: "Войдите и настройте под себя",
      step3Text: "Откройте Instagram, войдите в аккаунт и перейдите в «Настройки и действия» → Romagram. Включите нужные переключатели — они работают сразу.",
      installNote: "Хотите пропатчить Instagram сами? Инструкция по сборке — в",
      installNoteLink: "docs/build.md",
      notesTitle: "Полезно знать",
      notesLede: "Пара честных замечаний перед установкой.",
      noteWorks: "Работает",
      noteGood: "Полезно знать",
      noteLimit: "Стоит знать",
      noteFeedTitle: "Обычный просмотр работает",
      noteFeedText: "Лента, Reels и истории загружаются как обычно, даже когда блокировка рекламы и слежки включена.",
      noteUploadTitle: "Видео уходит в лучшем качестве",
      noteUploadText: "Romagram отправляет в Instagram видео лучшего качества, но Instagram всё ещё может сжать его после публикации.",
      noteDownloadTitle: "Некоторые старые видео историй могут не скачаться сразу",
      noteDownloadText: "Если видео истории было загружено давно и больше не загружается, кнопка «Скачать» может открыть недавние медиа вместо сохранения файла.",
      disclaimerTitle: "Дисклеймер",
      disclaimerLede: "Romagram — личный проект, которым я делюсь, чтобы другие могли его попробовать. Несколько важных вещей до установки.",
      disc1: "Romagram — независимый проект. Он не связан с Meta Platforms, Inc., Instagram или Google, не одобрен и не спонсируется ими.",
      disc2: "Сборки самоподписанные и выпущены не Meta и не в Google Play. Android может предупредить о неизвестном разработчике — это нормально.",
      disc3: "Полная сборка — это готовый пропатченный Instagram (romagram-full.apk). Небольшой модуль (romagram.apk) нужен только тем, кто патчит свою копию сам.",
      disc4: "Изменение Instagram может нарушать его Условия использования и привести к ограничениям или блокировке аккаунта. Используйте дополнительный аккаунт, делайте резервные копии и не тестируйте на аккаунте, которым не готовы рисковать.",
      disc5: "Romagram предоставляется «как есть» под лицензией MIT, без гарантии пригодности, стабильности или совместимости с будущими версиями Instagram. Сборка рассчитана на одну версию Instagram и может сломаться после обновления.",
      disc6: "Скачивайте только из официального репозитория и его GitHub Releases. APK из другого источника мог быть изменён или оказаться небезопасным.",
      faqTitle: "Частые вопросы",
      faq1Q: "Romagram бесплатный?",
      faq1A: "Да. Это личный проект, пользоваться им можно бесплатно. Нет аккаунтов, подписок и платных тарифов. Исходный код открыт под лицензией MIT.",
      faq2Q: "Нужен ли root?",
      faq2A: "Нет. Приложение ставится как любое другое приложение для Android. Небольшой модуль нужен только тем, кто патчит Instagram сам, — отдельно его нельзя установить или открыть.",
      faq3Q: "С какой версией Instagram это работает?",
      faq3A: "Эта сборка рассчитана на Instagram 459.1.0.56.68 на 64-битных Android-телефонах. Если Instagram обновится, часть функций может перестать работать до обновления Romagram. Отключите автообновление, чтобы остаться на поддерживаемой версии.",
      faq4Q: "Почему Android предупреждает о приложении?",
      faq4A: "Сборка самоподписанная и выпущена не в Google Play и не Meta, поэтому Android может назвать её неизвестным приложением. Это нормально. На странице релиза есть контрольная сумма — по ней можно проверить файл до установки.",
      faq5Q: "Скачивание работает всегда?",
      faq5A: "Почти всегда. Фото и большинство видео сохраняются сразу. Если видео истории было загружено давно и больше не загружается, кнопка «Скачать» может открыть недавние медиа вместо сохранения.",
      faq6Q: "Чем отличаются две загрузки?",
      faq6A: "Полная загрузка (romagram-full.apk) — это готовый пропатченный Instagram. Модуль (romagram.apk) — небольшой файл только для тех, кто патчит свою копию Instagram сам; у него нет иконки, и отдельно он не запускается.",
      faq7Q: "Могут ли ограничить аккаунт?",
      faq7A: "Изменение Instagram может нарушать его правила, поэтому риск ограничений или блокировки реальный. Используйте дополнительный аккаунт и храните резервные копии важного.",
      bandTitle: "Попробуйте Romagram.",
      bandText: "Скачайте готовое приложение или модуль, если патчите Instagram сами. Сначала загляните в дисклеймер — он короткий и честный.",
      footerCopy: "Лицензия MIT, 2026 Alexander Blinov. Не связан с Meta или Instagram.",
      footerGithub: "GitHub",
      footerLicense: "Лицензия"
    }
  };

  function normalizeLang(value) {
    return value && value.toLowerCase().indexOf("ru") === 0 ? "ru" : "en";
  }

  function initialLang() {
    try {
      var params = new URLSearchParams(window.location.search);
      var query = params.get("lang");
      if (query === "ru" || query === "en") {
        return query;
      }
    } catch (error) {
      // URLSearchParams can be unavailable in hardened browsers.
    }
    var languages = navigator.languages && navigator.languages.length
      ? navigator.languages
      : [navigator.language || "en"];
    for (var i = 0; i < languages.length; i += 1) {
      if (String(languages[i]).toLowerCase().indexOf("ru") === 0) {
        return "ru";
      }
    }
    return "en";
  }

  var currentLang = initialLang();

  function applyLanguage(lang) {
    currentLang = normalizeLang(lang);
    var dict = translations[currentLang] || translations.en;
    document.documentElement.lang = currentLang;

    var nodes = document.querySelectorAll("[data-i18n]");
    Array.prototype.forEach.call(nodes, function (node) {
      var key = node.getAttribute("data-i18n");
      if (Object.prototype.hasOwnProperty.call(dict, key)) {
        node.textContent = dict[key];
      }
    });

    var title = currentLang === "ru"
      ? "Romagram — Instagram без лишнего"
      : "Romagram — a calmer Instagram for Android";
    document.title = title;

    var meta = document.querySelector('meta[name="description"]');
    if (meta) {
      meta.setAttribute("content", currentLang === "ru"
        ? "Instagram без рекламы, слежки и отметок о прочтении. Сохраняйте фото и видео, скрывайте просмотры историй и загружайте видео в лучшем качестве. Root не нужен."
        : "Instagram without ads, tracking or read receipts. Save photos and videos, hide your story views and upload in better quality. No root needed.");
    }
  }

  function setUpLanguage() {
    applyLanguage(currentLang);
  }

  function setUpFaq() {
    var items = document.querySelectorAll(".faq-list details");
    Array.prototype.forEach.call(items, function (item) {
      item.addEventListener("toggle", function () {
        if (!item.open) {
          return;
        }
        Array.prototype.forEach.call(items, function (other) {
          if (other !== item && other.open) {
            other.open = false;
          }
        });
      });
    });
  }

  function init() {
    setUpLanguage();
    setUpFaq();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
