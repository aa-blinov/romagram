(function () {
  "use strict";

  var translations = {
    en: {
      skip: "Skip to content",
      navFeatures: "Features",
      navInstall: "Install",
      navFaq: "FAQ",
      navDisclaimer: "Disclaimer",
      navDownload: "Download",
      heroLine1: "Romagram",
      heroLine2: "for Instagram",
      heroLede: "Instagram without ads, tracking or read receipts — save photos and Reels, hide story views, control feed quality and upload in better quality",
      downloadFull: "Download the app",
      downloadClone: "Clone build",
      downloadModule: "Get the module",
      viewSource: "View source",
      heroNote: "Self-signed build, not affiliated with Meta or Instagram. Modifying Instagram can put your account at risk — use a backup account",
      chipTelemetry: "No tracking",
      chipAds: "No ads",
      chipUpload: "Better uploads",
      featuresTitle: "What you get",
      featuresLede: "Everything works inside Instagram",
      featGhostTitle: "Ghost mode",
      featGhostText: "Hide story views, read receipts, typing and live viewers",
      featAdsTitle: "No ads",
      featAdsText: "No ads in your feed, Stories, Reels or Explore",
      featDownloadTitle: "One-tap downloads",
      featDownloadText: "Save photos and Reels from the menu to Downloads/Romagram",
      featTelemetryTitle: "Less tracking",
      featTelemetryText: "Block analytics and crash reports before they leave your phone",
      featUploadTitle: "Better uploads",
      featUploadText: "Higher-quality video uploads, though Instagram can still compress them",
      featIdentityTitle: "Romagram look",
      featIdentityText: "Custom icon, clean top bar, feed quality selector and auto-restarting settings",
      installTitle: "Install",
      installLede: "The full app is ready to install. The module is for patching your own copy",
      step1Title: "Download",
      step1Text: "Get the full app, the clone build for a second package name, or the small module if you patch Instagram yourself",
      step1FullLink: "Full app (romagram-full.apk)",
      step1CloneLink: "Clone build (romagram-clone.apk)",
      step1ModuleLink: "Module only (romagram.apk)",
      step2Title: "Install",
      step2Text: "Install the full app over an existing Romagram build, or install the clone build alongside Instagram. Remove stock Instagram first before installing the original-package build",
      step3Title: "Sign in",
      step3Text: "Open Instagram, sign in and find Romagram in Settings and activity. Changed settings restart the app automatically when you close the dialog",
      disclaimerTitle: "Disclaimer",
      disc1: "Romagram is an independent project. It is not affiliated with, endorsed by, or sponsored by Meta Platforms, Inc., Instagram or Google",
      disc2: "The builds are self-signed and not released by Meta or Google Play. Android may warn you about an unknown developer — that is expected",
      disc3: "The full and clone apps are patched builds with Instagram inside (romagram-full.apk, romagram-clone.apk). Modifying Instagram may violate its Terms of Service and can lead to account restrictions or a permanent ban. Use a secondary account and keep backups",
      disc4: "Provided as-is under the MIT License, without a warranty of fitness, stability or compatibility with future Instagram versions. Download only from the official repository and its GitHub Releases",
      faqTitle: "FAQ",
      faq1Q: "Is Romagram free?",
      faq1A: "Yes. It is free, with no account or subscription. The source code is open under the MIT License",
      faq2Q: "Do I need root?",
      faq2A: "No. Install the app like any other APK. The module is only for people who patch Instagram themselves",
      faq3Q: "Which Instagram version does it work with?",
      faq3A: "Instagram 459.1.0.56.68 on 64-bit Android phones. Turn off auto-updates to stay on this version",
      faq4Q: "Why does Android warn about the app?",
      faq4A: "The builds are self-signed and not from Google Play or Meta, so Android may call it an unknown app. That is normal",
      faq5Q: "What is the difference between the downloads?",
      faq5A: "romagram-full.apk uses package com.instagram.android. romagram-clone.apk uses com.romagram.clone and the label Romagram Clone so it can be installed alongside. The module only patches your own copy and cannot be opened on its own",
      faq6Q: "Do downloads always work?",
      faq6A: "Almost always. An old Story video from cache may open your recent media instead of saving",
      faq7Q: "Do settings apply right away?",
      faq7A: "No. Changing any toggle or feed quality and closing the Romagram dialog restarts Instagram automatically so all hooks reload with the new values. If nothing changed, the app stays open",
      faq8Q: "What is the clone build?",
      faq8A: "romagram-clone.apk is the same patched app under package com.romagram.clone with the label Romagram Clone. Separate provider authorities and permissions let it install next to the original-package build; the same account-risk warnings apply",
      bandTitle: "Try Romagram",
      bandText: "Download the full app, the clone build for a separate package name, or grab the module if you patch Instagram yourself. Read the disclaimer first",
      footerCopy: "MIT License, 2026 Alexander Blinov. Not affiliated with Meta or Instagram",
      footerGithub: "GitHub",
      footerLicense: "License"
    },
    ru: {
      skip: "Перейти к содержанию",
      navFeatures: "Возможности",
      navInstall: "Установка",
      navFaq: "Вопросы",
      navDisclaimer: "Дисклеймер",
      navDownload: "Скачать",
      heroLine1: "Romagram",
      heroLine2: "для Instagram",
      heroLede: "Instagram без рекламы, слежки и отметок о прочтении — сохраняйте фото и Reels, скрывайте просмотры историй, выбирайте качество ленты и загружайте видео в лучшем качестве",
      downloadFull: "Скачать приложение",
      downloadClone: "Клон-сборка",
      downloadModule: "Скачать модуль",
      viewSource: "Исходники",
      heroNote: "Самоподписанная сборка, не связана с Meta и Instagram. Изменение Instagram может поставить аккаунт под угрозу — используйте запасной аккаунт",
      chipTelemetry: "Без слежки",
      chipAds: "Без рекламы",
      chipUpload: "Лучше качество загрузки",
      featuresTitle: "Что вы получите",
      featuresLede: "Всё работает прямо внутри Instagram",
      featGhostTitle: "Режим невидимки",
      featGhostText: "Скрывайте просмотры историй, отметки о прочтении, набор и зрителей эфира",
      featAdsTitle: "Без рекламы",
      featAdsText: "Никакой рекламы в ленте, историях, Reels и Explore",
      featDownloadTitle: "Скачивание в одно касание",
      featDownloadText: "Сохраняйте фото и Reels из меню в Downloads/Romagram",
      featTelemetryTitle: "Меньше слежки",
      featTelemetryText: "Блокируйте аналитику и отчёты о сбоях до отправки",
      featUploadTitle: "Лучше качество загрузки",
      featUploadText: "Видео уходит в лучшем качестве, но Instagram всё ещё может его сжать",
      featIdentityTitle: "Фирменный вид",
      featIdentityText: "Своя иконка, чистый верхний бар, выбор качества ленты и настройки с автоперезапуском",
      installTitle: "Установка",
      installLede: "Полное приложение готово к установке. Модуль — для тех, кто патчит свою копию",
      step1Title: "Скачать",
      step1Text: "Скачайте полное приложение, клон-сборку с другим именем пакета или небольшой модуль, если патчите Instagram сами",
      step1FullLink: "Приложение (romagram-full.apk)",
      step1CloneLink: "Клон-сборка (romagram-clone.apk)",
      step1ModuleLink: "Только модуль (romagram.apk)",
      step2Title: "Установить",
      step2Text: "Ставьте полное приложение поверх уже установленной Romagram или клон-сборку рядом с Instagram. Перед установкой сборки с исходным пакетом сначала удалите стоковый Instagram",
      step3Title: "Войти",
      step3Text: "Откройте Instagram, войдите и найдите Romagram в разделе «Настройки и действия». После изменения настроек приложение само перезапустится при закрытии окна",
      disclaimerTitle: "Дисклеймер",
      disc1: "Romagram — независимый проект. Он не связан с Meta Platforms, Inc., Instagram или Google, не одобрен и не спонсируется ими",
      disc2: "Сборки самоподписанные и выпущены не Meta и не в Google Play. Android может предупредить о неизвестном разработчике — это нормально",
      disc3: "Полное приложение и клон-сборка — пропатченные сборки с Instagram внутри (romagram-full.apk, romagram-clone.apk). Изменение Instagram может нарушать его Условия использования и привести к ограничениям или блокировке аккаунта. Используйте запасной аккаунт и делайте резервные копии",
      disc4: "Предоставляется «как есть» под лицензией MIT, без гарантии пригодности, стабильности или совместимости с будущими версиями Instagram. Скачивайте только из официального репозитория и его GitHub Releases",
      faqTitle: "Частые вопросы",
      faq1Q: "Romagram бесплатный?",
      faq1A: "Да. Это бесплатно, без аккаунта и подписки. Исходный код открыт под лицензией MIT",
      faq2Q: "Нужен ли root?",
      faq2A: "Нет. Установите приложение как обычный APK. Модуль нужен только тем, кто патчит Instagram сам",
      faq3Q: "С какой версией Instagram это работает?",
      faq3A: "Instagram 459.1.0.56.68 на 64-битных Android-телефонах. Отключите автообновление, чтобы остаться на этой версии",
      faq4Q: "Почему Android предупреждает о приложении?",
      faq4A: "Сборки самоподписанные и выпущены не в Google Play и не Meta, поэтому Android может назвать приложение неизвестным. Это нормально",
      faq5Q: "Чем отличаются загрузки?",
      faq5A: "romagram-full.apk использует пакет com.instagram.android. romagram-clone.apk использует com.romagram.clone и название Romagram Clone, поэтому его можно ставить рядом. Модуль нужен только для патчинга своей копии Instagram и отдельно не открывается",
      faq6Q: "Скачивание работает всегда?",
      faq6A: "Почти всегда. Старое видео истории из кэша может открыть недавние медиа вместо сохранения",
      faq7Q: "Настройки применяются сразу?",
      faq7A: "Нет. После изменения переключателя или качества ленты и закрытия окна Romagram приложение Instagram автоматически перезапускается, чтобы все хуки перечитали настройки. Если ничего не менялось, приложение остаётся открытым",
      faq8Q: "Что такое клон-сборка?",
      faq8A: "romagram-clone.apk — то же пропатченное приложение с пакетом com.romagram.clone и названием Romagram Clone. Другие authorities провайдеров и разрешения позволяют ставить его рядом со сборкой с исходным пакетом; предупреждения о риске для аккаунта те же",
      bandTitle: "Попробуйте Romagram",
      bandText: "Скачайте полное приложение, клон-сборку с отдельным именем пакета или модуль, если патчите Instagram сами. Сначала загляните в дисклеймер",
      footerCopy: "Лицензия MIT, 2026 Alexander Blinov. Не связан с Meta или Instagram",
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
