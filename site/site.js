(function () {
  "use strict";

  var translations = {
    en: {
      skip: "Skip to content",
      navFeatures: "Features",
      navInstall: "Install",
      navNotes: "What was tested",
      navDisclaimer: "Disclaimer",
      navFaq: "FAQ",
      navDownload: "Download",
      heroLine1: "Romagram",
      heroLine2: "for Instagram.",
      heroLede: "Ghost mode, ad blocking, media downloads, telemetry blocking and uploads up to 12 Mbps in one app for Instagram. Works as an LSPatch module, root not required.",
      downloadModule: "Download Romagram",
      viewSource: "View source",
      heroNote: "Self-signed Romagram APK (v0.1.0). Works as an LSPatch module: you need your own arm64-v8a Instagram 459.1.0.56.68 APK and LSPatch. Not affiliated with Meta.",
      heroPoint1: "No root required",
      heroPoint2: "MIT-licensed source",
      heroPoint3: "Works in Instagram's own menus",
      chipTelemetry: "Telemetry blocked",
      chipAds: "Ads blocked",
      chipUpload: "Upload up to 12 Mbps",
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
      factBuild: "Instagram version",
      factAbi: "Architecture",
      factRoot: "Root required",
      factLicense: "License",
      featuresTitle: "Features",
      featuresLede: "Hooks for Instagram 459.1.0.56.68, written in Kotlin for Xposed and connected through LSPatch with DexKit anchors.",
      tagGhost: "Ghost mode",
      featGhostTitle: "Hide story views, typing and read receipts.",
      featGhostText: "Story views, typing indicators, Direct read receipts and live viewer counts can be turned off separately in the settings dialog.",
      featGhostMeta: "Stories · Typing · Direct · Live",
      tagAds: "Ad blocking",
      featAdsTitle: "Block ads in feeds, Stories, Reels and Explore.",
      featAdsText: "Ad payloads are removed from timeline, Stories, Reels, Explore and async responses before parsing. The response keeps its original byte length, so Instagram does not see a broken Content-Length.",
      featAdsMeta: "Timeline · Stories · Reels · Explore",
      tagDownload: "Media downloads",
      featDownloadTitle: "Download button in post, Reel and Story menus.",
      featDownloadText: "The native menu gets a Download item with the Romagram icon. Files are saved to Downloads/Romagram with username, date and slide number.",
      tagTelemetry: "Telemetry blocking",
      featTelemetryTitle: "Block analytics and crash reports.",
      featTelemetryText: "Analytics URLs, MQTT config, Tigon telemetry paths and early crash pings are redirected to localhost or skipped. Normal API requests are not changed.",
      tagUpload: "Upload quality",
      featUploadTitle: "Raise upload bitrate to 12 Mbps.",
      featUploadText: "Enables Instagram's high-quality upload path and raises the client video transcode bitrate from 9 to 12 Mbps. Instagram can still re-encode the video on its servers.",
      tagIdentity: "Branding",
      featIdentityTitle: "Romagram icon, name and settings.",
      featIdentityText: "The launcher icon and label, the Settings and activity entry and the settings dialog all use the Romagram name and icon.",
      showcaseTitle: "Romagram settings.",
      showcaseLede: "Open it from the bottom of Settings and activity, or by holding the top bar title. Each switch writes to Instagram's preferences file and applies without a restart.",
      showcasePoint1: "English and Russian settings header",
      showcasePoint2: "Localized Download label and icon in post, Reel and Story menus",
      showcasePoint3: "Diagnostics and MobileConfig tools",
      settingsMockTitle: "Romagram settings",
      settingGhost: "Block story seen requests",
      settingAds: "Filter ads in feed, Stories, Reels and Explore",
      settingTelemetry: "Block telemetry endpoints and crash pings",
      settingUpload: "Raise video bitrate to 12 Mbps",
      installTitle: "Installation",
      installLede: "Romagram is a self-signed app that works as an LSPatch module. It does not include Instagram. Patch your own arm64-v8a APK with LSPatch in injectdex mode.",
      step1Title: "Download Romagram",
      step1Text: "Download romagram.apk from the latest GitHub release. Android may warn about an unknown developer because the APK uses a local debug certificate.",
      step1Link: "Open releases",
      step2Title: "Patch your Instagram APK",
      step2Text: "Merge the base and config APKs for Instagram 459.1.0.56.68, then connect Romagram with LSPatch. The injectdex flag is required. Without it Instagram switches class loaders and fails with VerifyError.",
      step3Title: "Install and open Romagram",
      step3Text: "Install the patched APK, sign in, open Settings and activity and tap Romagram. If you are updating an existing patched build, use adb install -r and do not uninstall the old app.",
      terminalTitle: "Patch with LSPatch",
      installNote: "Build and patch notes:",
      installNoteLink: "docs/build.md",
      notesTitle: "What was tested",
      notesLede: "Checks recorded on a logged-in Pixel 7 arm64-v8a emulator running Android 15.",
      noteVerified: "Verified",
      noteFeedTitle: "Feed, Reels and Stories load",
      noteFeedText: "After ad blocking and telemetry blocking, the feed, Reels and Stories open without crashes. Logs include Ads filtered and Telemetry blocked entries.",
      noteDownloadTitle: "Downloads save valid files",
      noteDownloadText: "Post carousels, Reels and Story photos were downloaded from the native menu to Downloads/Romagram and checked with ffprobe and file type detection.",
      noteMeasured: "Measured",
      noteUploadTitle: "Client upload bitrate: 9 to 12 Mbps",
      noteUploadText: "The log shows the client transcode bitrate raised from 9,000,000 to 12,000,000 bps. Instagram re-encoded the published test Reel to 720p at about 1 Mbps, so server output has its own limit.",
      disclaimerTitle: "Disclaimer",
      disclaimerLede: "Romagram is a personal project shared so others can test it. Read the limits below before installing.",
      disc1: "Romagram is an independent project. It is not affiliated with, endorsed by, or sponsored by Meta Platforms, Inc., Instagram, or Google.",
      disc2: "The Romagram APK is self-signed with a local developer/debug certificate. It is not an official Google Play or Meta release, so Android and Play Protect may show an unknown developer warning.",
      disc3: "No patched Instagram APK is distributed in this repository or its releases. You need your own legally obtained Instagram 459.1.0.56.68 arm64-v8a APK and patch it with LSPatch.",
      disc4: "Modifying Instagram may violate its Terms of Service and can lead to account restrictions or a permanent ban. Use a secondary account, keep backups, and do not test on an account you cannot afford to lose.",
      disc5: "Romagram is provided as-is under the MIT License, without a warranty of fitness, stability or compatibility with future Instagram versions. Hooks target one build and can break after an update.",
      disc6: "Download only from the official repository and its GitHub Releases. An APK from another source may be modified or unsafe.",
      faqTitle: "FAQ",
      faq1Q: "Is Romagram free?",
      faq1A: "Yes. The source code is MIT-licensed and the Romagram APK is published in GitHub Releases. There are no paid tiers, accounts or project servers.",
      faq2Q: "Does it need root?",
      faq2A: "No. Romagram runs as an LSPatch module injected into the Instagram APK with the injectdex flag. You need adb or a file manager to install the patched APK.",
      faq3Q: "Which Instagram version is supported?",
      faq3A: "Instagram 459.1.0.56.68, versionCode 386514807, arm64-v8a. Hooks are tied to this build. A newer Instagram version may rename classes and break them until the app is updated.",
      faq4Q: "Why does Android warn about the app?",
      faq4A: "The build is self-signed with a local debug certificate instead of being signed by Meta or distributed through Google Play. Verify the SHA-256 on the release page before installing.",
      faq5Q: "Do video downloads always work?",
      faq5A: "No. Photos and indexed videos are matched from the media cache. A Story video loaded from an old disk cache and missing from network logs opens the recent-media chooser instead. The README and docs describe these limits.",
      faq6Q: "Is romagram.apk a standalone app?",
      faq6A: "No. It is the Romagram module APK with no launcher icon, so it cannot be installed or opened on its own. It has to be applied to your own Instagram APK with LSPatch. The repository does not include patched or standalone Instagram.",
      bandTitle: "Download Romagram",
      bandText: "Download the self-signed Romagram app, read the disclaimer and patch your own Instagram APK with LSPatch.",
      footerCopy: "MIT License, 2026 Alexander Blinov. Not affiliated with Meta or Instagram.",
      footerGithub: "GitHub",
      footerLicense: "License",
      copied: "Copied"
    },
    ru: {
      skip: "Перейти к содержанию",
      navFeatures: "Возможности",
      navInstall: "Установка",
      navNotes: "Что проверено",
      navDisclaimer: "Дисклеймер",
      navFaq: "Вопросы",
      navDownload: "Скачать",
      heroLine1: "Romagram",
      heroLine2: "для Instagram.",
      heroLede: "Режим невидимки, блокировка рекламы, скачивание медиа, отключение телеметрии и загрузка видео до 12 Мбит/с в одном приложении для Instagram. Работает как модуль LSPatch, root не нужен.",
      downloadModule: "Скачать Romagram",
      viewSource: "Исходники",
      heroNote: "Самоподписанный APK Romagram (v0.1.0). Работает как модуль LSPatch: нужен собственный APK Instagram 459.1.0.56.68 arm64-v8a и LSPatch. Проект не связан с Meta.",
      heroPoint1: "Root не нужен",
      heroPoint2: "Исходный код под MIT",
      heroPoint3: "Работает в штатных меню Instagram",
      chipTelemetry: "Телеметрия заблокирована",
      chipAds: "Реклама заблокирована",
      chipUpload: "Загрузка до 12 Мбит/с",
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
      factBuild: "Версия Instagram",
      factAbi: "Архитектура",
      factRoot: "Нужен root",
      factLicense: "Лицензия",
      featuresTitle: "Возможности",
      featuresLede: "Хуки для Instagram 459.1.0.56.68: код на Kotlin для Xposed и подключение через LSPatch с якорями DexKit.",
      tagGhost: "Режим невидимки",
      featGhostTitle: "Скрытие просмотров историй, набора и прочтения.",
      featGhostText: "Просмотры историй, индикатор набора, отметки прочтения в Direct и счётчик зрителей эфира отключаются отдельно в окне настроек.",
      featGhostMeta: "Истории · Набор · Direct · Эфир",
      tagAds: "Блокировка рекламы",
      featAdsTitle: "Блокировка рекламы в ленте, историях, Reels и Explore.",
      featAdsText: "Рекламные вставки удаляются из ленты, историй, Reels, Explore и async-ответов до парсинга. Длина тела ответа сохраняется, поэтому Instagram не видит сломанный Content-Length.",
      featAdsMeta: "Лента · Истории · Reels · Explore",
      tagDownload: "Скачивание медиа",
      featDownloadTitle: "Кнопка «Скачать» в меню постов, Reels и историй.",
      featDownloadText: "В штатном меню появляется пункт «Скачать» с иконкой Romagram. Файлы сохраняются в Downloads/Romagram с именем пользователя, датой и номером слайда.",
      tagTelemetry: "Блокировка телеметрии",
      featTelemetryTitle: "Блокировка аналитики и crash-отчётов.",
      featTelemetryText: "Аналитические URL, MQTT-конфиг, телеметрические пути Tigon и ранние crash-пинги перенаправляются на localhost или пропускаются. Обычные API-запросы не меняются.",
      tagUpload: "Качество загрузки",
      featUploadTitle: "Битрейт загрузки до 12 Мбит/с.",
      featUploadText: "Включает путь загрузки в высоком качестве и поднимает битрейт транскодирования видео на устройстве с 9 до 12 Мбит/с. Instagram всё ещё может перекодировать видео на своих серверах.",
      tagIdentity: "Оформление",
      featIdentityTitle: "Иконка, название и настройки Romagram.",
      featIdentityText: "Иконка и название на главном экране, пункт в разделе «Настройки и действия» и окно настроек используют имя и иконку Romagram.",
      showcaseTitle: "Настройки Romagram",
      showcaseLede: "Открываются внизу раздела «Настройки и действия» или долгим нажатием на заголовок сверху. Каждый переключатель пишет в файл настроек Instagram и применяется без перезапуска.",
      showcasePoint1: "Шапка настроек на английском и русском",
      showcasePoint2: "Локализованная подпись «Скачать» и иконка в меню постов, Reels и историй",
      showcasePoint3: "Диагностика и MobileConfig",
      settingsMockTitle: "Настройки Romagram",
      settingGhost: "Блокировать отметки просмотра историй",
      settingAds: "Фильтровать рекламу в ленте, историях, Reels и Explore",
      settingTelemetry: "Блокировать телеметрию и crash-пинги",
      settingUpload: "Поднять битрейт видео до 12 Мбит/с",
      installTitle: "Установка",
      installLede: "Romagram — самоподписанное приложение, которое работает как модуль LSPatch. Instagram в него не входит. Пропатчите собственный APK arm64-v8a через LSPatch в режиме injectdex.",
      step1Title: "Скачать Romagram",
      step1Text: "Скачайте romagram.apk из последнего GitHub Release. Android может предупредить о неизвестном разработчике, потому что APK подписан локальным debug-сертификатом.",
      step1Link: "Открыть релизы",
      step2Title: "Пропатчить APK Instagram",
      step2Text: "Склейте base и config APK для Instagram 459.1.0.56.68, затем подключите Romagram через LSPatch. Флаг injectdex обязателен. Без него Instagram переключает загрузчик классов и падает с VerifyError.",
      step3Title: "Установить и открыть Romagram",
      step3Text: "Установите пропатченный APK, войдите в аккаунт, откройте «Настройки и действия» и нажмите Romagram. Если обновляете уже пропатченную сборку, ставьте через adb install -r и не удаляйте старое приложение.",
      terminalTitle: "Патчинг через LSPatch",
      installNote: "Инструкции по сборке и патчингу:",
      installNoteLink: "docs/build.md",
      notesTitle: "Что проверено",
      notesLede: "Проверки на эмуляторе Pixel 7 arm64-v8a с Android 15 и входом в аккаунт.",
      noteVerified: "Проверено",
      noteFeedTitle: "Лента, Reels и истории открываются",
      noteFeedText: "После блокировки рекламы и телеметрии лента, Reels и истории открываются без крашей. В логах есть записи Ads filtered и Telemetry blocked.",
      noteDownloadTitle: "Скачивание сохраняет корректные файлы",
      noteDownloadText: "Карусели постов, Reels и фото историй скачивались через штатное меню в Downloads/Romagram и проверялись через ffprobe и определение типа файла.",
      noteMeasured: "Измерено",
      noteUploadTitle: "Битрейт загрузки: с 9 до 12 Мбит/с",
      noteUploadText: "В логе видно, что битрейт транскодирования на устройстве вырос с 9 000 000 до 12 000 000 бит/с. Сервер Instagram перекодировал опубликованный тестовый Reel в 720p около 1 Мбит/с, поэтому у серверного результата свой предел.",
      disclaimerTitle: "Дисклеймер",
      disclaimerLede: "Romagram — личный проект, которым я поделился для тестирования. Прочитайте ограничения до установки.",
      disc1: "Romagram — независимый проект. Он не связан с Meta Platforms, Inc., Instagram или Google, не одобрен и не спонсируется ими.",
      disc2: "APK Romagram самоподписанный: используется локальный сертификат разработчика/debug. Это не официальный релиз Google Play или Meta, поэтому Android и Play Protect могут показать предупреждение о неизвестном разработчике.",
      disc3: "Пропатченный APK Instagram в репозитории и релизах не распространяется. Вам нужен собственный легально полученный APK Instagram 459.1.0.56.68 arm64-v8a, который вы патчите через LSPatch.",
      disc4: "Модификация Instagram может нарушать его Условия использования и привести к ограничениям или блокировке аккаунта. Используйте дополнительный аккаунт, делайте резервные копии и не тестируйте на аккаунте, которым не готовы рисковать.",
      disc5: "Romagram предоставляется «как есть» под лицензией MIT, без гарантии пригодности, стабильности или совместимости с будущими версиями Instagram. Хуки рассчитаны на одну сборку и могут сломаться после обновления.",
      disc6: "Скачивайте только из официального репозитория и его GitHub Releases. APK из другого источника может быть изменён или небезопасен.",
      faqTitle: "Частые вопросы",
      faq1Q: "Romagram бесплатный?",
      faq1A: "Да. Исходный код под MIT, APK Romagram публикуется в GitHub Releases. Платных тарифов, аккаунтов и серверов проекта нет.",
      faq2Q: "Нужен ли root?",
      faq2A: "Нет. Romagram работает как модуль LSPatch, вшитый в APK Instagram с флагом injectdex. Для установки пропатченного APK понадобится adb или файловый менеджер.",
      faq3Q: "Какая версия Instagram поддерживается?",
      faq3A: "Instagram 459.1.0.56.68, versionCode 386514807, arm64-v8a. Хуки привязаны к этой сборке. В новой версии Instagram классы могут переименовать, и хуки сломаются до обновления приложения.",
      faq4Q: "Почему Android предупреждает о приложении?",
      faq4A: "Сборка подписана локальным debug-сертификатом, а не Meta и не распространяется через Google Play. Сверьте SHA-256 на странице релиза перед установкой.",
      faq5Q: "Скачивание видео работает всегда?",
      faq5A: "Нет. Фото и проиндексированные видео сопоставляются с кэшем медиа. Видео истории из старого дискового кэша, которого нет в сетевых логах, открывает выбор из недавних медиа. Ограничения описаны в README и docs.",
      faq6Q: "romagram.apk — это отдельное приложение?",
      faq6A: "Нет. Это APK модуля Romagram без иконки запуска, поэтому его нельзя установить или открыть отдельно. Его нужно подключить к собственному APK Instagram через LSPatch. Готового Instagram в репозитории нет.",
      bandTitle: "Скачать Romagram",
      bandText: "Скачайте самоподписанное приложение Romagram, прочитайте дисклеймер и пропатчите свой APK Instagram через LSPatch.",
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

    var copyButtons = document.querySelectorAll("[data-copy]");
    Array.prototype.forEach.call(copyButtons, function (button) {
      button.setAttribute("data-copy-label", dict.copied || "Copied");
    });

    var title = currentLang === "ru"
      ? "Romagram — приложение для Instagram 459.1.0.56.68"
      : "Romagram — app for Instagram 459.1.0.56.68";
    document.title = title;

    var meta = document.querySelector('meta[name="description"]');
    if (meta) {
      meta.setAttribute("content", currentLang === "ru"
        ? "Romagram — приложение для Instagram 459.1.0.56.68 на arm64-v8a: режим невидимки, блокировка рекламы, скачивание медиа, отключение телеметрии и загрузка до 12 Мбит/с."
        : "Romagram adds ghost mode, ad blocking, media downloads, telemetry blocking and uploads up to 12 Mbps to Instagram 459.1.0.56.68 on arm64-v8a.");
    }
  }

  function setUpLanguage() {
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
    setUpLanguage();
    setUpCopyButtons();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
