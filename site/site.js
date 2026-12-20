(function () {
  "use strict";

  var translations = {
    en: {
      skip: "Skip to content",
      navFeatures: "Features",
      navInstall: "Install",
      navNotes: "Field notes",
      navDisclaimer: "Disclaimer",
      navFaq: "FAQ",
      navDownload: "Download",
      heroLine1: "Instagram,",
      heroLine2: "on your terms.",
      heroLede: "Ghost mode, ad-free feeds, native media downloads, telemetry blocking and higher-quality uploads, without root and wrapped in a clean Romagram identity.",
      downloadModule: "Download module",
      viewSource: "View source",
      heroNote: "Self-signed module APK (v0.1.0). Requires your own arm64-v8a Instagram 459.1.0.56.68 APK and LSPatch. Not affiliated with Meta.",
      heroPoint1: "No root required",
      heroPoint2: "MIT-licensed source",
      heroPoint3: "Works inside the native menus",
      chipTelemetry: "Telemetry blocked",
      chipAds: "Ads filtered",
      chipUpload: "12 Mbps upload path",
      mockStory1: "Your story",
      mockStory2: "friends",
      mockStory3: "reels",
      mockStory4: "explore",
      mockUser: "your feed",
      mockAudio: "Original audio",
      mockMediaTag: "Clean timeline",
      mockSheetTitle: "More actions",
      mockDownload: "Download",
      mockDownloadMeta: "to Downloads/Romagram",
      mockSave: "Save",
      mockRemix: "Remix",
      factBuild: "Target Instagram build",
      factAbi: "Supported ABI",
      factRoot: "Root permissions needed",
      factLicense: "Open-source license",
      featuresTitle: "Everything you miss from classic mods, rebuilt for IG 459.",
      featuresLede: "Each hook targets a specific IG 459 flow, is written as a Kotlin Xposed module, and is wired into LSPatch with DexKit anchors so updates are easy to audit.",
      tagGhost: "Ghost mode",
      featGhostTitle: "Watch without leaving footprints.",
      featGhostText: "Hide story views, typing indicators, Direct read receipts and live viewer heartbeats. Toggles live in one settings dialog and can be switched independently.",
      featGhostMeta: "Stories · Typing · Direct · Live",
      tagAds: "Clean feed",
      featAdsTitle: "Ads filtered at the response layer.",
      featAdsText: "Timeline, Stories, Reels, Explore and async ad payloads are rewritten before parsing. The response keeps its exact byte length, so IG never sees a broken Content-Length.",
      featAdsMeta: "Timeline · Stories · Reels · Explore",
      tagDownload: "Native download",
      featDownloadTitle: "A Download row where you already look.",
      featDownloadText: "Posts, Reels and Stories get a native Download item with the Romagram icon. Files land in Downloads/Romagram with username, date and slide numbering.",
      tagTelemetry: "Telemetry off",
      featTelemetryTitle: "Logging endpoints stop at localhost.",
      featTelemetryText: "Analytics URLs, MQTT config, Tigon telemetry paths and early crash pings are redirected or skipped. Functional API traffic stays untouched.",
      tagUpload: "High quality upload",
      featUploadTitle: "12 Mbps on the client side.",
      featUploadText: "Forces the high-quality media upload path and raises client video transcode bitrate from 9 Mbps to 12 Mbps. Instagram may still re-encode server-side.",
      tagIdentity: "One identity",
      featIdentityTitle: "Romagram from launcher to settings.",
      featIdentityText: "A unified icon set, Romagram label, a dedicated entry in Settings and activity, and a clean settings dialog built in the Instagram visual language.",
      showcaseTitle: "Settings that feel native, not bolted on.",
      showcaseLede: "Romagram opens from the bottom of Settings and activity, or by holding the top bar title. Every switch writes to the same preferences file inside Instagram's data directory, and takes effect without a reboot.",
      showcasePoint1: "Bilingual settings header in English and Russian",
      showcasePoint2: "Localized Download label and native icon in post, Reel and Story menus",
      showcasePoint3: "Diagnostics and MobileConfig tools for advanced users",
      settingsMockTitle: "Romagram settings",
      settingGhost: "Block stories seen requests",
      settingAds: "Filter ads in feed, Stories, Reels and Explore",
      settingTelemetry: "Block telemetry endpoints and crash pings",
      settingUpload: "Boost video transcode bitrate to 12 Mbps",
      installTitle: "Three steps from download to first launch.",
      installLede: "Romagram ships as a self-signed LSPatch module. It does not include Instagram itself; you patch your own arm64-v8a APK with LSPatch injectdex mode.",
      step1Title: "Download the module",
      step1Text: "Grab romagram-module.apk from the latest GitHub release. Android may warn about an unknown developer because the APK is signed with a local debug certificate.",
      step1Link: "Open releases",
      step2Title: "Patch your own Instagram APK",
      step2Text: "Merge the base and config APKs for Instagram 459.1.0.56.68, then inject the module with LSPatch. The injectdex flag is required; without it Instagram switches class loaders and fails with VerifyError.",
      step3Title: "Install and open Romagram",
      step3Text: "Install the patched APK, sign in, then open Settings and activity and tap Romagram. Enable the switches you want and restart Instagram if a hook needs a fresh process.",
      terminalTitle: "Patch with LSPatch",
      installNote: "Full build and patch notes live in",
      installNoteLink: "docs/build.md",
      notesTitle: "What was verified on a logged-in Android 15 emulator.",
      notesLede: "No testimonials, no invented numbers. These are the checks recorded in the repository from a Pixel 7 arm64-v8a emulator running Android 15.",
      noteVerified: "Verified",
      noteFeedTitle: "Feed, Reels and Stories still load",
      noteFeedText: "After ad filtering and telemetry blocking, the timeline, Reels and Stories open without crashes. Logs show Ads filtered and Telemetry blocked lines.",
      noteDownloadTitle: "Native Download saves valid files",
      noteDownloadText: "Post carousels, Reels and Story photos were downloaded from the native menu into Downloads/Romagram and checked with ffprobe and file magic.",
      noteMeasured: "Measured",
      noteUploadTitle: "Upload bitrate: 9 Mbps to 12 Mbps",
      noteUploadText: "The module logged a client transcode bump from 9,000,000 to 12,000,000 bps. Instagram still re-encoded the published Reel to 720p near 1 Mbps, so treat the server output as a separate limit.",
      disclaimerTitle: "Honest disclaimer: this is a community build for friends.",
      disclaimerLede: "Romagram was built as a personal project and shared so other people can try it. Read the limits before you install anything.",
      disc1: "Independent project. Romagram is not affiliated with, endorsed by, or sponsored by Meta Platforms, Inc., Instagram, or Google.",
      disc2: "Self-signed package. The module APK is signed with a local developer/debug certificate and is not an official Google Play or Meta release. Android and Play Protect may show an unknown developer warning.",
      disc3: "No patched Instagram APK. This repository distributes the Romagram module and source code, not Meta's proprietary Instagram app. You must supply your own legally obtained Instagram 459.1.0.56.68 arm64-v8a APK and patch it with LSPatch.",
      disc4: "Account risk. Modifying Instagram may violate its Terms of Service and can lead to account restrictions or a permanent ban. Use a secondary account, keep backups, and do not test on an account you cannot afford to lose.",
      disc5: "No warranty. The module is provided as-is under the MIT License, without guarantees of fitness, stability, or compatibility with future Instagram versions. Hooks target one specific build and can break after an update.",
      disc6: "Download only from the official repository and its GitHub Releases. A re-uploaded APK from another source may be modified or unsafe.",
      faqTitle: "Questions people ask before flashing.",
      faq1Q: "Is Romagram free?",
      faq1A: "Yes. The source code is MIT-licensed and the module APK is published on GitHub Releases. There are no paid tiers, accounts or servers operated by the project.",
      faq2Q: "Does it require root?",
      faq2A: "No. Romagram runs as an LSPatch module injected into the Instagram APK with the injectdex flag. You need adb or a file manager to install the patched APK.",
      faq3Q: "Which Instagram version works?",
      faq3A: "Instagram 459.1.0.56.68, versionCode 386514807, arm64-v8a. Every hook is anchored to that build; newer Instagram releases may rename classes and break hooks until the module is updated.",
      faq4Q: "Why does Android say the app is unsafe?",
      faq4A: "Because the build is self-signed with a local debug certificate rather than signed by Meta or distributed through Google Play. That warning is expected for community builds; verify the SHA-256 on the release page before installing.",
      faq5Q: "Will downloads always work for videos?",
      faq5A: "Not always. Photos and indexed videos match the media cache reliably. A Story video loaded from an old on-disk cache and missing from network logs falls back to the recent-media chooser. The limitations are documented in the README and docs.",
      bandTitle: "Take your feed back, with your eyes open.",
      bandText: "Download the self-signed module, read the disclaimer, and patch your own Instagram APK with LSPatch.",
      footerCopy: "MIT License, 2026 Alexander Blinov. Not affiliated with Meta or Instagram.",
      footerGithub: "GitHub",
      footerLicense: "License",
      copied: "Copied"
    },
    ru: {
      skip: "Перейти к содержанию",
      navFeatures: "Возможности",
      navInstall: "Установка",
      navNotes: "Проверка",
      navDisclaimer: "Дисклеймер",
      navFaq: "Вопросы",
      navDownload: "Скачать",
      heroLine1: "Instagram —",
      heroLine2: "на твоих условиях.",
      heroLede: "Режим призрака, лента без рекламы, нативное скачивание медиа, блокировка телеметрии и загрузка видео в лучшем качестве. Без root, в едином стиле Romagram.",
      downloadModule: "Скачать модуль",
      viewSource: "Исходники",
      heroNote: "Самоподписанный APK модуля (v0.1.0). Нужны собственный APK Instagram 459.1.0.56.68 arm64-v8a и LSPatch. Не связан с Meta.",
      heroPoint1: "Не нужен root",
      heroPoint2: "Открытый код под MIT",
      heroPoint3: "Встроено в нативные меню",
      chipTelemetry: "Телеметрия заблокирована",
      chipAds: "Реклама отфильтрована",
      chipUpload: "Загрузка до 12 Мбит/с",
      mockStory1: "Ваша история",
      mockStory2: "друзья",
      mockStory3: "рилсы",
      mockStory4: "интересное",
      mockUser: "ваша лента",
      mockAudio: "Оригинальный звук",
      mockMediaTag: "Чистая лента",
      mockSheetTitle: "Дополнительно",
      mockDownload: "Скачать",
      mockDownloadMeta: "в Downloads/Romagram",
      mockSave: "Сохранить",
      mockRemix: "Ремикс",
      factBuild: "Целевая сборка Instagram",
      factAbi: "Поддерживаемый ABI",
      factRoot: "Нужны root-права",
      factLicense: "Открытая лицензия",
      featuresTitle: "Всё, чего не хватает классическим модам, заново для IG 459.",
      featuresLede: "Каждый хук привязан к конкретному сценарию IG 459, написан на Kotlin для Xposed и подключён в LSPatch через DexKit-якоря, чтобы обновления было легко проверять.",
      tagGhost: "Режим призрака",
      featGhostTitle: "Смотрите, не оставляя следов.",
      featGhostText: "Скрывает просмотры историй, индикаторы набора, отметки прочтения в Direct и heartbeat зрителей эфира. Переключатели собраны в одном окне настроек и работают независимо.",
      featGhostMeta: "Истории · Набор · Direct · Эфиры",
      tagAds: "Чистая лента",
      featAdsTitle: "Реклама отфильтрована на уровне ответа.",
      featAdsText: "Рекламные вставки в ленте, историях, Reels, Explore и async-ответах переписываются до парсинга. Длина тела ответа сохраняется байт в байт, поэтому IG не видит сломанный Content-Length.",
      featAdsMeta: "Лента · Истории · Reels · Explore",
      tagDownload: "Нативное скачивание",
      featDownloadTitle: "Строка «Скачать» там, где вы уже смотрите.",
      featDownloadText: "В меню постов, Reels и историй появляется пункт «Скачать» с иконкой Romagram. Файлы сохраняются в Downloads/Romagram с именем пользователя, датой и номером слайда.",
      tagTelemetry: "Без телеметрии",
      featTelemetryTitle: "Логирование останавливается на localhost.",
      featTelemetryText: "Аналитические URL, MQTT-конфиг, телеметрические пути Tigon и ранние crash-пинги перенаправляются или пропускаются. Рабочие API-запросы не затрагиваются.",
      tagUpload: "Высокое качество",
      featUploadTitle: "12 Мбит/с на стороне клиента.",
      featUploadText: "Включает путь загрузки в высоком качестве и поднимает битрейт транскодирования видео с 9 до 12 Мбит/с. Instagram всё ещё может перекодировать файл на сервере.",
      tagIdentity: "Единый стиль",
      featIdentityTitle: "Romagram от лаунчера до настроек.",
      featIdentityText: "Единый набор иконок, имя Romagram, отдельный пункт в разделе «Настройки и действия» и аккуратный диалог настроек в визуальном языке Instagram.",
      showcaseTitle: "Настройки выглядят родными, а не прикрученными.",
      showcaseLede: "Romagram открывается внизу раздела «Настройки и действия» или долгим нажатием на заголовок сверху. Каждый переключатель пишет в тот же файл prefs внутри данных Instagram и применяется без перезапуска.",
      showcasePoint1: "Двуязычная шапка настроек на английском и русском",
      showcasePoint2: "Локализованная подпись «Скачать» и нативная иконка в меню постов, Reels и историй",
      showcasePoint3: "Диагностика и MobileConfig для продвинутых пользователей",
      settingsMockTitle: "Настройки Romagram",
      settingGhost: "Блокировать отметки просмотра историй",
      settingAds: "Фильтровать рекламу в ленте, историях, Reels и Explore",
      settingTelemetry: "Блокировать телеметрию и crash-пинги",
      settingUpload: "Поднять битрейт видео до 12 Мбит/с",
      installTitle: "Три шага от скачивания до первого запуска.",
      installLede: "Romagram поставляется как самоподписанный модуль LSPatch. Внутри нет Instagram: вы патчите собственный APK arm64-v8a в режиме injectdex.",
      step1Title: "Скачайте модуль",
      step1Text: "Возьмите romagram-module.apk из последнего GitHub Release. Android может предупредить о неизвестном разработчике, потому что APK подписан локальным debug-сертификатом.",
      step1Link: "Открыть релизы",
      step2Title: "Пропатчите свой APK Instagram",
      step2Text: "Склейте base и config APK для Instagram 459.1.0.56.68, затем вшейте модуль через LSPatch. Флаг injectdex обязателен: без него Instagram переключает загрузчик классов и падает с VerifyError.",
      step3Title: "Установите и откройте Romagram",
      step3Text: "Установите пропатченный APK, войдите в аккаунт, откройте «Настройки и действия» и нажмите Romagram. Включите нужные переключатели и перезапустите Instagram, если хуку нужен новый процесс.",
      terminalTitle: "Патчинг через LSPatch",
      installNote: "Полные инструкции по сборке и патчингу лежат в",
      installNoteLink: "docs/build.md",
      notesTitle: "Что проверено на эмуляторе Android 15 с залогиненным аккаунтом.",
      notesLede: "Без отзывов и выдуманных цифр. Это проверки из репозитория на эмуляторе Pixel 7 arm64-v8a под Android 15.",
      noteVerified: "Проверено",
      noteFeedTitle: "Лента, Reels и истории загружаются",
      noteFeedText: "После фильтрации рекламы и блокировки телеметрии лента, Reels и истории открываются без крашей. В логах есть строки Ads filtered и Telemetry blocked.",
      noteDownloadTitle: "Нативное скачивание сохраняет валидные файлы",
      noteDownloadText: "Карусели постов, Reels и фото историй скачивались через нативное меню в Downloads/Romagram и проверялись через ffprobe и сигнатуру файла.",
      noteMeasured: "Измерено",
      noteUploadTitle: "Битрейт загрузки: с 9 до 12 Мбит/с",
      noteUploadText: "Модуль зафиксировал рост клиентского транскодирования с 9 000 000 до 12 000 000 бит/с. Сервер Instagram всё равно перекодировал опубликованный Reel в 720p около 1 Мбит/с, поэтому серверный результат — отдельный лимит.",
      disclaimerTitle: "Честный дисклеймер: это сообщественная сборка для друзей.",
      disclaimerLede: "Romagram собирался как личный проект и выложен, чтобы другие тоже могли попробовать. Прочитайте ограничения до установки.",
      disc1: "Независимый проект. Romagram не связан с Meta Platforms, Inc., Instagram или Google, не одобрен и не спонсируется ими.",
      disc2: "Самоподписанный пакет. APK модуля подписан локальным сертификатом разработчика/debug и не является официальным релизом Google Play или Meta. Android и Play Protect могут показать предупреждение о неизвестном разработчике.",
      disc3: "Без пропатченного Instagram APK. Репозиторий распространяет модуль Romagram и исходный код, а не проприетарное приложение Meta. Вам нужен собственный легально полученный APK Instagram 459.1.0.56.68 arm64-v8a, который вы патчите через LSPatch.",
      disc4: "Риск для аккаунта. Модификация Instagram может нарушать его Условия использования и привести к ограничениям или блокировке аккаунта. Используйте дополнительный аккаунт, делайте резервные копии и не тестируйте на аккаунте, которым не готовы рисковать.",
      disc5: "Без гарантий. Модуль предоставляется «как есть» под лицензией MIT, без гарантий пригодности, стабильности или совместимости с будущими версиями Instagram. Хуки рассчитаны на одну сборку и могут сломаться после обновления.",
      disc6: "Скачивайте только из официального репозитория и его GitHub Releases. Перезалитый APK из другого источника может быть изменён и небезопасен.",
      faqTitle: "Вопросы, которые задают перед установкой.",
      faq1Q: "Romagram бесплатный?",
      faq1A: "Да. Исходный код под MIT, APK модуля публикуется в GitHub Releases. Нет платных тарифов, аккаунтов или серверов проекта.",
      faq2Q: "Нужен ли root?",
      faq2A: "Нет. Romagram работает как модуль LSPatch, вшитый в APK Instagram с флагом injectdex. Для установки пропатченного APK понадобится adb или файловый менеджер.",
      faq3Q: "Какая версия Instagram поддерживается?",
      faq3A: "Instagram 459.1.0.56.68, versionCode 386514807, arm64-v8a. Все хуки привязаны к этой сборке; в новых версиях классы могут переименовать, и хуки сломаются до обновления модуля.",
      faq4Q: "Почему Android пишет, что приложение небезопасно?",
      faq4A: "Сборка подписана локальным debug-сертификатом, а не Meta и не распространяется через Google Play. Для сообщественных сборок это ожидаемо; сверьте SHA-256 на странице релиза перед установкой.",
      faq5Q: "Скачивание видео работает всегда?",
      faq5A: "Не всегда. Фото и проиндексированные видео надёжно сопоставляются с кэшем медиа. Видео истории из старого дискового кэша, не попавшее в сетевые логи, открывает выбор из недавних медиа. Ограничения описаны в README и docs.",
      bandTitle: "Верните свою ленту — с открытыми глазами.",
      bandText: "Скачайте самоподписанный модуль, прочитайте дисклеймер и пропатчите свой APK Instagram через LSPatch.",
      footerCopy: "Лицензия MIT, 2026 Alexander Blinov. Не связан с Meta или Instagram.",
      footerGithub: "GitHub",
      footerLicense: "Лицензия",
      copied: "Скопировано"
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
      var saved = window.localStorage.getItem("romagram-lang");
      if (saved === "ru" || saved === "en") {
        return saved;
      }
    } catch (error) {
      // Storage or URLSearchParams can be unavailable in hardened browsers.
    }
    var nav = (navigator.language || "en").toLowerCase();
    return nav.indexOf("ru") === 0 ? "ru" : "en";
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

    var copyButtons = document.querySelectorAll("[data-copy]");
    Array.prototype.forEach.call(copyButtons, function (button) {
      button.setAttribute("data-copy-label", dict.copied || "Copied");
    });

    Array.prototype.forEach.call(document.querySelectorAll("[data-lang-btn]"), function (button) {
      var active = button.getAttribute("data-lang-btn") === currentLang;
      button.setAttribute("aria-pressed", active ? "true" : "false");
    });

    var title = currentLang === "ru"
      ? "Romagram — Instagram на твоих условиях"
      : "Romagram — Instagram, on your terms";
    document.title = title;

    var meta = document.querySelector('meta[name="description"]');
    if (meta) {
      meta.setAttribute("content", currentLang === "ru"
        ? "Romagram — модуль LSPatch для Instagram 459.1.0.56.68 на arm64-v8a: режим призрака, лента без рекламы, скачивание медиа, блокировка телеметрии и загрузка в высоком качестве."
        : "Romagram is a privacy-first LSPatch tweak suite for Instagram 459.1.0.56.68 on arm64-v8a: ghost mode, ad-free feeds, native media downloads, telemetry blocking, and higher-quality uploads.");
    }

    try {
      window.localStorage.setItem("romagram-lang", currentLang);
    } catch (error) {
      // Persisting the choice is optional when storage is blocked.
    }
  }

  function setUpLanguageSwitch() {
    Array.prototype.forEach.call(document.querySelectorAll("[data-lang-btn]"), function (button) {
      button.addEventListener("click", function () {
        applyLanguage(button.getAttribute("data-lang-btn"));
      });
    });
    applyLanguage(currentLang);
  }

  function setUpCopyButtons() {
    Array.prototype.forEach.call(document.querySelectorAll("[data-copy]"), function (button) {
      button.addEventListener("click", function () {
        var text = button.getAttribute("data-copy");
        var original = button.textContent;
        var done = function () {
          var dict = translations[currentLang] || translations.en;
          button.textContent = dict.copied || "Copied";
          button.setAttribute("aria-live", "polite");
          window.setTimeout(function () {
            button.textContent = original;
            button.removeAttribute("aria-live");
          }, 1400);
        };

        if (navigator.clipboard && navigator.clipboard.writeText) {
          navigator.clipboard.writeText(text).then(done, function () {});
          return;
        }

        var area = document.createElement("textarea");
        area.value = text;
        area.setAttribute("readonly", "");
        area.style.position = "absolute";
        area.style.left = "-9999px";
        document.body.appendChild(area);
        area.select();
        try {
          document.execCommand("copy");
          done();
        } catch (error) {
          // The command is visible on screen either way.
        }
        document.body.removeChild(area);
      });
    });
  }

  function init() {
    setUpLanguageSwitch();
    setUpCopyButtons();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
