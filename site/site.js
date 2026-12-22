(function () {
  "use strict";

  var translations = {
    en: {
      skip: "Skip to content",
      navFeatures: "Features",
      navLove: "For Roma",
      navInstall: "Install",
      navFaq: "FAQ",
      navDisclaimer: "Disclaimer",
      navDownload: "Download",
      navOpen: "Open menu",
      navClose: "Close menu",
      heroKicker: "For Roma, built into Instagram",
      heroLine1: "Romagram",
      heroLine2: "for Instagram",
      heroLede: "Instagram without ads, tracking or read receipts. Save photos and Reels, hide story views, choose feed quality and keep your phone quiet.",
      downloadFull: "Download the app",
      downloadClone: "Clone build",
      viewSource: "Source code",
      heroNote: "Self-signed build, not affiliated with Meta or Instagram. Modifying Instagram carries account risk — use a secondary account.",
      heroFacts: "Open source under MIT · No root required · Made for Roma",
      promiseKicker: "A quieter client",
      promiseLine1: "A quiet feed.",
      promiseLine2: "And a letter tucked inside.",
      promiseNote: "Built by hand for one person, kept open for anyone who prefers a calmer phone.",
      specTargetLabel: "Base build",
      specTargetVal: "Instagram 459.1",
      specInstallLabel: "Setup",
      specInstallVal: "No root required",
      specQualityLabel: "Feed quality",
      specQualityVal: "480p to 1080p",
      specSourceLabel: "License",
      specSourceVal: "MIT open source",
      featuresKicker: "Inside the app",
      featuresTitle: "What changes",
      featuresLede: "Every switch lives directly inside Instagram settings. No companion app, no background clutter.",
      showcaseKicker: "Settings dialog",
      showcaseTitle: "One menu inside Instagram",
      showcaseText: "Open Settings and activity, tap Romagram, and choose what stays quiet. Select a group below to highlight its toggles on the screen.",
      showcaseTabsAria: "Romagram settings groups",
      tabGhostTitle: "Ghost mode",
      tabGhostDesc: "Live, Stories, Typing and Direct receipts",
      tabAnalyticsTitle: "Disable analytics",
      tabAnalyticsDesc: "Telemetry, logging and crash pings on by default",
      tabAdsTitle: "Remove ads",
      tabAdsDesc: "Feed, Stories, Reels and Explore filtering",
      tabControlsTitle: "Reading controls",
      tabControlsDesc: "Swipe lock, external browser and clickable links",
      showcasePath: "Settings and activity → Romagram",
      showcaseAlt: "Romagram settings dialog inside Instagram",
      featGhostTitle: "Ghost mode",
      featGhostHead: "Quiet presence across Stories, Direct and Live.",
      featGhostText: "Independently hide story views, typing indicators, read receipts and live viewer heartbeats while the rest of the app behaves normally.",
      featAdsTitle: "No ads",
      featAdsHead: "Your thumb deserves a break.",
      featAdsText: "Sponsored posts and promoted cards are filtered out of your feed, Stories, Reels and Explore before they settle into view.",
      featDownloadTitle: "One-tap downloads",
      featDownloadHead: "Direct saves straight to your gallery.",
      featDownloadText: "A native Download item in post, Reel and Story menus saves original photos and videos into Downloads/Romagram.",
      featTelemetryTitle: "Less tracking",
      featTelemetryHead: "Analytics stopped before leaving the device.",
      featTelemetryText: "Telemetry endpoints, MQTT logging and early crash pings are redirected locally or skipped right from cold start.",
      featUploadTitle: "Better uploads",
      featUploadHead: "Higher bitrate out of your phone.",
      featUploadText: "Raises client video transcoding from 9 to 12 Mbps. Instagram may still re-encode the published Reel on its servers.",
      featIdentityTitle: "Romagram look",
      featIdentityHead: "Cohesive from icon to settings.",
      featIdentityText: "Custom icon, clean top bar, feed resolution picker and an automatic soft restart whenever a preference changes.",
      loveStamp: "For Roma",
      loveSealAria: "Send a warm pulse",
      loveKicker: "With love for my friend Roma",
      loveTitle: "Who is so far away, yet always so close to my heart",
      loveText: "Distance has a way of making small gestures matter more. So I built you a quieter corner of an app we open every day.",
      loveChip1: "Hugging you across the distance",
      loveChip2: "Always in my thoughts",
      loveChip3: "Made for you, Roma",
      loveSub: "May your feed stay free of noise, your stories stay yours, and every Reel you want to keep save on the first tap.",
      lovePs: "P.S. Press the wax seal if you want a small reminder that I miss you.",
      loveSignature: "— your friend, always close",
      installKicker: "Setup",
      installTitle: "Install in three steps",
      installLede: "Pick either the original-package build or the side-by-side clone. Both install like a standard Android APK.",
      step1Title: "Download",
      step1Text: "Choose the full build for the original package, or the clone build to run alongside stock Instagram.",
      step1FullLink: "Full app (romagram-full.apk)",
      step1CloneLink: "Clone build (romagram-clone.apk)",
      step2Title: "Install",
      step2Text: "Update directly over an existing Romagram build to keep your login. Switching from stock Instagram requires removing it once before installing the full package. Confirm the unknown-app prompt in Android.",
      step3Title: "Sign in",
      step3Text: "Open the app, sign in, and find Romagram under Settings and activity. Any changed setting restarts the task cleanly when you close the dialog.",
      disclaimerKicker: "Before installing",
      disclaimerTitle: "Disclaimer",
      disc1: "Romagram is an independent project. It is not affiliated with, endorsed by, or sponsored by Meta Platforms, Inc., Instagram or Google",
      disc2: "The builds are self-signed and not released by Meta or Google Play. Android may warn you about an unknown developer — that is expected",
      disc3: "The full and clone apps are patched builds with Instagram inside (romagram-full.apk, romagram-clone.apk). Modifying Instagram may violate its Terms of Service and can lead to account restrictions or a permanent ban. Use a secondary account and keep backups",
      disc4: "Provided as-is under the MIT License, without a warranty of fitness, stability or compatibility with future Instagram versions. Download only from the official repository and its GitHub Releases",
      faqKicker: "Questions",
      faqTitle: "FAQ",
      faqLede: "Practical notes on compatibility, updates, downloads and how the clone build differs.",
      faq1Q: "Is Romagram free?",
      faq1A: "Yes. No accounts, no subscriptions, and full source code published under the MIT License.",
      faq2Q: "Do I need root?",
      faq2A: "No. Install either build like a regular Android APK.",
      faq3Q: "Which Instagram version does it work with?",
      faq3A: "Instagram 459.1.0.56.68 on 64-bit Android phones. Disable auto-updates to stay on this build.",
      faq4Q: "Why does Android warn about the app?",
      faq4A: "The APKs are self-signed outside Google Play and Meta, so Android flags them as coming from an unknown developer. That is expected.",
      faq5Q: "What is the difference between the two downloads?",
      faq5A: "romagram-full.apk uses package com.instagram.android. romagram-clone.apk uses com.romagram.clone under the label Romagram Clone so it installs alongside Instagram.",
      faq6Q: "Do downloads always work?",
      faq6A: "Almost always. An older Story video served from cache may open a recent-media picker instead of saving directly.",
      faq7Q: "Do settings apply right away?",
      faq7A: "No. Closing the Romagram dialog after changing a toggle or feed quality restarts the Instagram task automatically so hooks reload with the new values. Leaving values unchanged keeps the app open.",
      faq8Q: "What is the clone build?",
      faq8A: "romagram-clone.apk is the same patched app under package com.romagram.clone with label Romagram Clone. Separate provider authorities and permissions allow side-by-side installation; the same account-risk warnings apply.",
      faq9Q: "Who is Roma?",
      faq9A: "The friend this project was originally built for. Everyone else is welcome to use it too.",
      bandKicker: "Download",
      bandLine1: "A calmer feed",
      bandLine2: "and a little love.",
      bandText: "Choose the full package or the side-by-side clone build. Read the disclaimer first before signing in.",
      bandNote: "Tested on Android 15 and 17 · Open source under MIT",
      footerTagline: "A quieter Instagram for Android.",
      footerCopy: "MIT License, 2026 Alexander Blinov. Built with love for Roma. Not affiliated with Meta or Instagram.",
      footerExplore: "Explore",
      footerProject: "Project",
      footerGithub: "GitHub",
      footerLicense: "License"
    },
    ru: {
      skip: "Перейти к содержанию",
      navFeatures: "Возможности",
      navLove: "Для Ромы",
      navInstall: "Установка",
      navFaq: "Вопросы",
      navDisclaimer: "Дисклеймер",
      navDownload: "Скачать",
      navOpen: "Открыть меню",
      navClose: "Закрыть меню",
      heroKicker: "Для Ромы, прямо внутри Instagram",
      heroLine1: "Romagram",
      heroLine2: "для Instagram",
      heroLede: "Instagram без рекламы, слежки и отметок о прочтении. Сохраняй фото и Reels, скрывай просмотры историй и сам решай, что остаётся тихим.",
      downloadFull: "Скачать приложение",
      downloadClone: "Клон-сборка",
      viewSource: "Исходный код",
      heroNote: "Самоподписанная сборка, не связана с Meta и Instagram. Изменение клиента несёт риск для аккаунта — используй запасной.",
      heroFacts: "Открытый код под MIT · Без root · Сделано для Ромы",
      promiseKicker: "Спокойный клиент",
      promiseLine1: "Тихая лента.",
      promiseLine2: "И письмо, спрятанное внутри.",
      promiseNote: "Собрано вручную для одного близкого человека и оставлено открытым для всех, кому по душе тишина.",
      specTargetLabel: "Базовая версия",
      specTargetVal: "Instagram 459.1",
      specInstallLabel: "Установка",
      specInstallVal: "Без root",
      specQualityLabel: "Качество ленты",
      specQualityVal: "От 480p до 1080p",
      specSourceLabel: "Лицензия",
      specSourceVal: "MIT, открытый код",
      featuresKicker: "Внутри приложения",
      featuresTitle: "Что меняется",
      featuresLede: "Все переключатели живут прямо в настройках Instagram. Без отдельных приложений и лишнего фонового шума.",
      showcaseKicker: "Окно настроек",
      showcaseTitle: "Одно меню внутри Instagram",
      showcaseText: "Открой «Настройки и действия», нажми Romagram и отметь нужное. Нажми на пункт ниже, чтобы подсветить переключатели на экране.",
      showcaseTabsAria: "Группы настроек Romagram",
      tabGhostTitle: "Режим невидимки",
      tabGhostDesc: "Эфиры, истории, набор текста и прочтение в Direct",
      tabAnalyticsTitle: "Без аналитики",
      tabAnalyticsDesc: "Телеметрия, логи и краш-репорты отключены сразу",
      tabAdsTitle: "Без рекламы",
      tabAdsDesc: "Фильтрация ленты, историй, Reels и Explore",
      tabControlsTitle: "Управление чтением",
      tabControlsDesc: "Блок свайпа, внешний браузер и кликабельные ссылки",
      showcasePath: "Настройки и действия → Romagram",
      showcaseAlt: "Окно настроек Romagram внутри Instagram",
      featGhostTitle: "Режим невидимки",
      featGhostHead: "Тихое присутствие в историях, Direct и эфирах.",
      featGhostText: "Отдельно скрывай просмотры историй, индикатор набора, отметки о прочтении и присутствие в эфире — всё остальное работает как обычно.",
      featAdsTitle: "Без рекламы",
      featAdsHead: "Твой палец заслуживает отдыха.",
      featAdsText: "Спонсорские карточки и промо-посты вырезаются из ленты, историй, Reels и Explore ещё до появления на экране.",
      featDownloadTitle: "Сохранение в касание",
      featDownloadHead: "Прямо в галерею без лишних сайтов.",
      featDownloadText: "Пункт «Скачать» в меню поста, Reels и истории сохраняет оригинальные фото и видео в Downloads/Romagram.",
      featTelemetryTitle: "Меньше слежки",
      featTelemetryHead: "Аналитика останавливается внутри телефона.",
      featTelemetryText: "Запросы телеметрии, MQTT-логи и ранние отчёты о сбоях перенаправляются локально или пропускаются с самого старта.",
      featUploadTitle: "Лучше качество загрузки",
      featUploadHead: "Более высокий битрейт на выходе.",
      featUploadText: "Поднимает битрейт перекодирования с 9 до 12 Мбит/с. Серверы Instagram всё же могут сжать готовый Reels при публикации.",
      featIdentityTitle: "Цельный вид",
      featIdentityHead: "Единый стиль от иконки до настроек.",
      featIdentityText: "Своя иконка, чистая верхняя строка, выбор разрешения ленты и аккуратный перезапуск окна после изменения переключателей.",
      loveStamp: "Для Ромы",
      loveSealAria: "Отправить тёплый импульс",
      loveKicker: "С любовью для моего друга Ромы",
      loveTitle: "Который так далеко, но всегда так близко в сердце",
      loveText: "На расстоянии особенно важны маленькие жесты. Поэтому я собрал для тебя спокойный уголок в приложении, которое мы открываем каждый день.",
      loveChip1: "Обнимаю тебя через расстояние",
      loveChip2: "Всегда в моих мыслях",
      loveChip3: "Сделано для тебя, Рома",
      loveSub: "Пусть лента остаётся чистой, истории — только твоими, а каждое нужное видео сохраняется с первого нажатия.",
      lovePs: "P.S. Нажми на сургучную печать, если хочется маленького напоминания, что я скучаю.",
      loveSignature: "— твой друг, всегда рядом",
      installKicker: "Установка",
      installTitle: "Три простых шага",
      installLede: "Подойдёт полная сборка вместо обычного Instagram или клон, который ставится рядом с ним.",
      step1Title: "Скачай",
      step1Text: "Возьми полную сборку с исходным именем пакета или клон-сборку для параллельной установки.",
      step1FullLink: "Приложение (romagram-full.apk)",
      step1CloneLink: "Клон-сборка (romagram-clone.apk)",
      step2Title: "Установи",
      step2Text: "Обновляй поверх уже стоящего Romagram, чтобы сохранить вход. Если сейчас стоит обычный Instagram, его нужно один раз удалить перед установкой полной сборки. Подтверди запрос Android на установку.",
      step3Title: "Войди",
      step3Text: "Открой приложение, войди в аккаунт и открой Romagram в «Настройках и действиях». После изменений окно перезапустится само при закрытии диалога.",
      disclaimerKicker: "Перед установкой",
      disclaimerTitle: "Дисклеймер",
      disc1: "Romagram — независимый проект. Он не связан с Meta Platforms, Inc., Instagram или Google, не одобрен и не спонсируется ими",
      disc2: "Сборки самоподписанные и выпущены не Meta и не в Google Play. Android может предупредить о неизвестном разработчике — это нормально",
      disc3: "Полное приложение и клон-сборка — пропатченные сборки с Instagram внутри (romagram-full.apk, romagram-clone.apk). Изменение Instagram может нарушать его Условия использования и привести к ограничениям или блокировке аккаунта. Используй запасной аккаунт и делай резервные копии",
      disc4: "Предоставляется «как есть» под лицензией MIT, без гарантии пригодности, стабильности или совместимости с будущими версиями Instagram. Скачивай только из официального репозитория и его GitHub Releases",
      faqKicker: "Вопросы",
      faqTitle: "Частые вопросы",
      faqLede: "Коротко о совместимости, обновлениях, сохранениях и отличиях клон-сборки.",
      faq1Q: "Romagram бесплатный?",
      faq1A: "Да. Без подписок и аккаунтов, весь исходный код открыт под лицензией MIT.",
      faq2Q: "Нужен ли root?",
      faq2A: "Нет. Обе сборки ставятся как обычный Android APK.",
      faq3Q: "С какой версией Instagram работает?",
      faq3A: "Instagram 459.1.0.56.68 на 64-битных Android-смартфонах. Отключи автообновление, чтобы остаться на этой версии.",
      faq4Q: "Почему Android предупреждает о приложении?",
      faq4A: "Сборки подписаны локальным ключом вне Google Play и Meta, поэтому Android помечает разработчика как неизвестного. Так и должно быть.",
      faq5Q: "Чем отличаются две сборки?",
      faq5A: "romagram-full.apk использует пакет com.instagram.android. romagram-clone.apk использует com.romagram.clone и название Romagram Clone, чтобы стоять рядом.",
      faq6Q: "Сохранение работает всегда?",
      faq6A: "Почти всегда. Старое видео истории из кэша иногда открывает выбор недавних медиа вместо прямого скачивания.",
      faq7Q: "Настройки применяются сразу?",
      faq7A: "Нет. Если изменить переключатель или качество ленты и закрыть окно Romagram, задача Instagram автоматически перезапустится с новыми значениями. Без изменений приложение остаётся открытым.",
      faq8Q: "Что такое клон-сборка?",
      faq8A: "romagram-clone.apk — то же пропатченное приложение с пакетом com.romagram.clone и именем Romagram Clone. Отдельные authorities и разрешения позволяют ставить его рядом с оригинальным пакетом; предупреждения о риске те же.",
      faq9Q: "Кто такой Рома?",
      faq9A: "Друг, для которого изначально и делался этот проект. Все остальные тоже могут пользоваться.",
      bandKicker: "Скачать",
      bandLine1: "Лента поспокойнее",
      bandLine2: "и немного любви.",
      bandText: "Попробуй полную сборку или клон с отдельным именем пакета. Перед входом обязательно прочитай дисклеймер.",
      bandNote: "Проверено на Android 15 и 17 · Открытый код, MIT",
      footerTagline: "Более спокойный Instagram для Android.",
      footerCopy: "Лицензия MIT, 2026 Alexander Blinov. Сделано с любовью для Ромы. Не связан с Meta или Instagram.",
      footerExplore: "Разделы",
      footerProject: "Проект",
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
      // Ignore hardened browsers without URLSearchParams.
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
  var prefersReduced = window.matchMedia
    ? window.matchMedia("(prefers-reduced-motion: reduce)")
    : { matches: false };
  var finePointer = window.matchMedia
    ? window.matchMedia("(hover: hover) and (pointer: fine)")
    : { matches: false };

  function translation(key) {
    var dict = translations[currentLang] || translations.en;
    return Object.prototype.hasOwnProperty.call(dict, key) ? dict[key] : key;
  }

  function applyLanguage(lang) {
    currentLang = normalizeLang(lang);
    var dict = translations[currentLang] || translations.en;
    var root = document.documentElement;
    root.lang = currentLang;

    Array.prototype.forEach.call(document.querySelectorAll("[data-i18n]"), function (node) {
      var key = node.getAttribute("data-i18n");
      if (Object.prototype.hasOwnProperty.call(dict, key)) {
        node.textContent = dict[key];
      }
    });

    Array.prototype.forEach.call(document.querySelectorAll("[data-i18n-alt]"), function (node) {
      var key = node.getAttribute("data-i18n-alt");
      if (Object.prototype.hasOwnProperty.call(dict, key)) {
        node.setAttribute("alt", dict[key]);
      }
    });

    Array.prototype.forEach.call(document.querySelectorAll("[data-i18n-aria-label]"), function (node) {
      var key = node.getAttribute("data-i18n-aria-label");
      if (Object.prototype.hasOwnProperty.call(dict, key)) {
        node.setAttribute("aria-label", dict[key]);
      }
    });

    var navToggle = document.querySelector("[data-nav-toggle]");
    if (navToggle) {
      var open = navToggle.getAttribute("aria-expanded") === "true";
      navToggle.setAttribute("aria-label", translation(open ? "navClose" : "navOpen"));
    }

    document.title = currentLang === "ru"
      ? "Romagram — Instagram поспокойнее"
      : "Romagram — a calmer Instagram for Android";

    var meta = document.querySelector('meta[name="description"]');
    if (meta) {
      meta.setAttribute("content", currentLang === "ru"
        ? "Instagram без рекламы, слежки и отметок о прочтении — сохраняй фото и Reels, скрывай просмотры историй и выбирай качество ленты. Без root."
        : "Instagram without ads, tracking or read receipts — save photos and Reels, hide story views, choose feed quality and upload at a higher bitrate. No root needed.");
    }
  }

  function setUpLanguage() {
    applyLanguage(currentLang);
  }

  function setUpNav() {
    var toggle = document.querySelector("[data-nav-toggle]");
    var shell = document.querySelector(".nav-shell");
    if (!toggle || !shell) {
      return;
    }

    function setOpen(open) {
      shell.classList.toggle("nav-open", open);
      toggle.setAttribute("aria-expanded", String(open));
      toggle.setAttribute("aria-label", translation(open ? "navClose" : "navOpen"));
    }

    toggle.addEventListener("click", function () {
      setOpen(toggle.getAttribute("aria-expanded") !== "true");
    });

    Array.prototype.forEach.call(shell.querySelectorAll(".nav-links a"), function (link) {
      link.addEventListener("click", function () {
        setOpen(false);
      });
    });

    document.addEventListener("keydown", function (event) {
      if (event.key === "Escape" && toggle.getAttribute("aria-expanded") === "true") {
        setOpen(false);
        toggle.focus();
      }
    });

    document.addEventListener("click", function (event) {
      if (!shell.contains(event.target)) {
        setOpen(false);
      }
    });
  }

  var scheduleLayoutMeasure = function () {};

  function setUpFaq() {
    var items = document.querySelectorAll(".faq-list details");
    Array.prototype.forEach.call(items, function (item) {
      item.addEventListener("toggle", function () {
        if (!item.open) {
          scheduleLayoutMeasure();
          return;
        }
        Array.prototype.forEach.call(items, function (other) {
          if (other !== item && other.open) {
            other.open = false;
          }
        });
        scheduleLayoutMeasure();
      });
    });
  }

  function setUpReveal() {
    var root = document.documentElement;
    root.classList.add("js");
    var items = document.querySelectorAll("[data-reveal]");
    if (!("IntersectionObserver" in window) || prefersReduced.matches) {
      Array.prototype.forEach.call(items, function (item) {
        item.classList.add("is-visible");
      });
      return;
    }
    var observer = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (entry.isIntersecting) {
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        }
      });
    }, { threshold: 0.12, rootMargin: "0px 0px -6% 0px" });
    Array.prototype.forEach.call(items, function (item) {
      observer.observe(item);
    });
  }

  function setUpViewportPlayState() {
    var targets = document.querySelectorAll(".hero, .showcase-stage, .feature-card, .love, .closing");
    if (!targets.length) {
      return;
    }
    if (!("IntersectionObserver" in window) || prefersReduced.matches) {
      Array.prototype.forEach.call(targets, function (el) {
        el.classList.add("is-inview");
      });
      return;
    }
    var observer = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        entry.target.classList.toggle("is-inview", entry.isIntersecting);
      });
    }, { threshold: 0.01, rootMargin: "80px 0px 80px 0px" });
    Array.prototype.forEach.call(targets, function (el) {
      observer.observe(el);
    });
  }

  function setUpScrollEngine() {
    var root = document.documentElement;
    var header = document.querySelector("[data-header]");
    var hero = document.querySelector("[data-hero]");
    var progress = document.querySelector(".page-progress span");
    var navContainer = document.querySelector("[data-nav-links]");
    var indicator = document.querySelector("[data-nav-indicator]");
    var navLinks = Array.prototype.slice.call(document.querySelectorAll("[data-nav-link]"));

    var sections = navLinks.map(function (link) {
      var id = link.getAttribute("href").slice(1);
      return { link: link, section: document.getElementById(id), top: 0, left: 0, width: 0 };
    }).filter(function (item) {
      return Boolean(item.section);
    });

    // Cached layout geometry to avoid forced reflows during scroll
    var docRange = 1;
    var heroRange = 720;
    var winH = window.innerHeight || 800;
    var isDesktopHero = true;
    var isDesktopNav = true;

    var lastScrolled = null;
    var lastHeroProgress = null;
    var lastActiveNav = -2;
    var ticking = false;
    var measureTimer = 0;

    function clamp(value, min, max) {
      return Math.min(max === undefined ? 1 : max, Math.max(min === undefined ? 0 : min, value));
    }

    // Mark hero settled after entrance animations finish so live parallax takes over seamlessly
    if (prefersReduced.matches) {
      root.classList.add("hero-settled");
    } else {
      window.setTimeout(function () {
        root.classList.add("hero-settled");
      }, 1700);
    }

    function measureLayout() {
      winH = window.innerHeight || 800;
      var winW = window.innerWidth || 1280;
      isDesktopHero = winW > 680;
      isDesktopNav = winW > 1040;
      docRange = Math.max(1, root.scrollHeight - winH);
      heroRange = Math.min(720, winH * 0.9) || 720;

      if (!isDesktopHero && hero && lastHeroProgress !== 0) {
        hero.style.removeProperty("--hero-progress");
        hero.style.removeProperty("--hero-px");
        hero.style.removeProperty("--hero-py");
        lastHeroProgress = 0;
      }

      if (isDesktopNav && navContainer && indicator) {
        var cRect = navContainer.getBoundingClientRect();
        var currentY = window.pageYOffset || root.scrollTop || 0;
        sections.forEach(function (item) {
          var lRect = item.link.getBoundingClientRect();
          item.top = item.section.getBoundingClientRect().top + currentY;
          item.left = lRect.left - cRect.left;
          item.width = lRect.width;
        });
      } else if (indicator) {
        indicator.style.opacity = "0";
      }

      lastActiveNav = -2;
      renderScroll();
    }

    scheduleLayoutMeasure = function () {
      if (measureTimer) {
        window.clearTimeout(measureTimer);
      }
      measureTimer = window.setTimeout(function () {
        measureTimer = 0;
        measureLayout();
      }, 80);
    };

    function renderScroll() {
      var y = window.pageYOffset || root.scrollTop || 0;

      if (progress) {
        progress.style.transform = "scaleX(" + clamp(y / docRange).toFixed(4) + ")";
      }

      var scrolled = y > 24;
      if (header && scrolled !== lastScrolled) {
        header.classList.toggle("is-scrolled", scrolled);
        lastScrolled = scrolled;
      }

      if (hero && isDesktopHero && !prefersReduced.matches) {
        var hp = clamp(y / heroRange).toFixed(4);
        if (hp !== lastHeroProgress) {
          hero.style.setProperty("--hero-progress", hp);
          lastHeroProgress = hp;
        }
      }

      if (isDesktopNav && indicator && sections.length) {
        var scrollMid = y + winH * 0.34;
        var activeIdx = -1;
        for (var i = 0; i < sections.length; i += 1) {
          if (sections[i].top <= scrollMid) {
            activeIdx = i;
          }
        }
        if (activeIdx !== lastActiveNav) {
          sections.forEach(function (item, idx) {
            item.link.classList.toggle("is-active", idx === activeIdx);
          });
          if (activeIdx >= 0) {
            var activeItem = sections[activeIdx];
            indicator.style.width = activeItem.width.toFixed(1) + "px";
            indicator.style.transform = "translate3d(" + activeItem.left.toFixed(1) + "px, 0, 0)";
            indicator.style.opacity = "1";
          } else {
            indicator.style.opacity = "0";
          }
          lastActiveNav = activeIdx;
        }
      }

      ticking = false;
    }

    function requestRender() {
      if (!ticking) {
        ticking = true;
        window.requestAnimationFrame(renderScroll);
      }
    }

    // Pointer parallax scoped strictly to .hero on fine-pointer desktops
    var targetPx = 0;
    var targetPy = 0;
    var currentPx = 0;
    var currentPy = 0;
    var lerpFrame = 0;

    function animatePointer() {
      currentPx += (targetPx - currentPx) * 0.08;
      currentPy += (targetPy - currentPy) * 0.08;
      hero.style.setProperty("--hero-px", currentPx.toFixed(4));
      hero.style.setProperty("--hero-py", currentPy.toFixed(4));
      if (Math.abs(targetPx - currentPx) > 0.002 || Math.abs(targetPy - currentPy) > 0.002) {
        lerpFrame = window.requestAnimationFrame(animatePointer);
      } else {
        lerpFrame = 0;
      }
    }

    if (hero && finePointer.matches && !prefersReduced.matches) {
      var heroRect = null;
      hero.addEventListener("pointerenter", function () {
        heroRect = hero.getBoundingClientRect();
      }, { passive: true });

      hero.addEventListener("pointermove", function (event) {
        if (!isDesktopHero) {
          return;
        }
        if (!heroRect) {
          heroRect = hero.getBoundingClientRect();
        }
        targetPx = clamp(((event.clientX - heroRect.left) / heroRect.width - 0.5) * 2, -1, 1);
        targetPy = clamp(((event.clientY - heroRect.top) / heroRect.height - 0.5) * 2, -1, 1);
        if (!lerpFrame) {
          lerpFrame = window.requestAnimationFrame(animatePointer);
        }
      }, { passive: true });

      hero.addEventListener("pointerleave", function () {
        heroRect = null;
        targetPx = 0;
        targetPy = 0;
        if (!lerpFrame) {
          lerpFrame = window.requestAnimationFrame(animatePointer);
        }
      });
    }

    window.addEventListener("scroll", requestRender, { passive: true });
    window.addEventListener("resize", scheduleLayoutMeasure, { passive: true });
    window.addEventListener("load", measureLayout);
    if (prefersReduced.addEventListener) {
      prefersReduced.addEventListener("change", measureLayout);
    }
    measureLayout();
  }

  function setUpShowcase() {
    var tabs = Array.prototype.slice.call(document.querySelectorAll("[data-showcase-tab]"));
    var focusBox = document.querySelector("[data-phone-focus]");
    var stage = document.querySelector("[data-phone-stage]");
    var phone = document.querySelector("[data-phone]");
    if (!tabs.length || !focusBox) {
      return;
    }

    var activeIndex = 0;
    var userTouched = false;
    var cycleTimer = 0;

    function selectTab(index, fromUser) {
      activeIndex = (index + tabs.length) % tabs.length;
      if (fromUser) {
        userTouched = true;
        if (cycleTimer) {
          window.clearInterval(cycleTimer);
          cycleTimer = 0;
        }
      }
      tabs.forEach(function (tab, i) {
        var active = i === activeIndex;
        tab.classList.toggle("is-active", active);
        tab.setAttribute("aria-selected", String(active));
      });
      var selected = tabs[activeIndex];
      var topPct = parseFloat(selected.getAttribute("data-focus-top") || "23.4");
      var heightPct = parseFloat(selected.getAttribute("data-focus-height") || "22.8");
      focusBox.style.setProperty("--focus-y", topPct.toFixed(1) + "%");
      focusBox.style.setProperty("--focus-scale", (heightPct / 100).toFixed(4));
      focusBox.style.setProperty("--focus-end", (topPct + heightPct).toFixed(2) + "%");
    }

    tabs.forEach(function (tab, i) {
      tab.addEventListener("click", function () {
        selectTab(i, true);
      });
      tab.addEventListener("keydown", function (event) {
        if (event.key === "ArrowDown" || event.key === "ArrowRight") {
          event.preventDefault();
          selectTab(i + 1, true);
          tabs[activeIndex].focus();
        } else if (event.key === "ArrowUp" || event.key === "ArrowLeft") {
          event.preventDefault();
          selectTab(i - 1, true);
          tabs[activeIndex].focus();
        }
      });
    });

    // Gentle auto-highlight while visible until the user picks a row
    if ("IntersectionObserver" in window && !prefersReduced.matches) {
      var showcaseObserver = new IntersectionObserver(function (entries) {
        entries.forEach(function (entry) {
          if (entry.isIntersecting && !userTouched && !cycleTimer) {
            cycleTimer = window.setInterval(function () {
              if (!userTouched) {
                selectTab(activeIndex + 1, false);
              }
            }, 4200);
          } else if (!entry.isIntersecting && cycleTimer) {
            window.clearInterval(cycleTimer);
            cycleTimer = 0;
          }
        });
      }, { threshold: 0.28 });
      if (stage) {
        showcaseObserver.observe(stage);
      }
    }

    // Cursor-tracked 3D tilt and specular glare on fine-pointer desktops only
    if (stage && phone && finePointer.matches && !prefersReduced.matches) {
      var stageRect = null;
      stage.addEventListener("pointerenter", function () {
        stageRect = stage.getBoundingClientRect();
      }, { passive: true });

      stage.addEventListener("pointermove", function (event) {
        if (!stageRect) {
          stageRect = stage.getBoundingClientRect();
        }
        var nx = ((event.clientX - stageRect.left) / stageRect.width - 0.5) * 2;
        var ny = ((event.clientY - stageRect.top) / stageRect.height - 0.5) * 2;
        phone.style.setProperty("--tilt-x", (nx * 7.5).toFixed(2));
        phone.style.setProperty("--tilt-y", (ny * -6.5).toFixed(2));
        phone.style.setProperty("--glare-x", ((nx * 0.5 + 0.5) * 100).toFixed(1) + "%");
        phone.style.setProperty("--glare-y", ((ny * 0.5 + 0.5) * 100).toFixed(1) + "%");
      }, { passive: true });

      stage.addEventListener("pointerleave", function () {
        stageRect = null;
        phone.style.setProperty("--tilt-x", "0");
        phone.style.setProperty("--tilt-y", "0");
      });
    }

    selectTab(0, false);
  }

  function setUpMagnetic() {
    if (!finePointer.matches || prefersReduced.matches) {
      return;
    }
    Array.prototype.forEach.call(document.querySelectorAll("[data-magnetic]"), function (el) {
      el.addEventListener("pointermove", function (event) {
        var rect = el.getBoundingClientRect();
        var dx = ((event.clientX - rect.left) / rect.width - 0.5) * 8;
        var dy = ((event.clientY - rect.top) / rect.height - 0.5) * 6;
        el.style.setProperty("--mag-x", dx.toFixed(2) + "px");
        el.style.setProperty("--mag-y", dy.toFixed(2) + "px");
      }, { passive: true });

      el.addEventListener("pointerleave", function () {
        el.style.setProperty("--mag-x", "0px");
        el.style.setProperty("--mag-y", "0px");
      });
    });
  }

  function setUpWaxSeal() {
    var seal = document.querySelector("[data-wax-seal]");
    var stamp = document.querySelector("[data-love-stamp]");
    var burst = document.querySelector("[data-seal-burst]");
    if (!seal || !burst) {
      return;
    }

    var colors = ["#dc5878", "#c43d63", "#efc174", "#f099ac", "#b63259"];

    function triggerBurst() {
      if (prefersReduced.matches) {
        return;
      }
      var count = 12;
      for (var i = 0; i < count; i += 1) {
        var svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
        svg.setAttribute("viewBox", "0 0 24 24");
        svg.setAttribute("class", "seal-particle");
        var use = document.createElementNS("http://www.w3.org/2000/svg", "use");
        use.setAttribute("href", "#i-heart");
        svg.appendChild(use);

        var angle = (-Math.PI * 0.85) + (i / (count - 1)) * (Math.PI * 0.7) + (Math.random() - 0.5) * 0.35;
        var dist = 62 + Math.random() * 68;
        var tx = Math.cos(angle) * dist;
        var ty = Math.sin(angle) * dist - 14;
        var rot = (Math.random() - 0.5) * 70;
        var size = 10 + Math.round(Math.random() * 8);

        svg.style.setProperty("--p-x", tx.toFixed(1) + "px");
        svg.style.setProperty("--p-y", ty.toFixed(1) + "px");
        svg.style.setProperty("--p-rot", rot.toFixed(1) + "deg");
        svg.style.setProperty("--p-size", size + "px");
        svg.style.setProperty("--p-color", colors[i % colors.length]);

        svg.addEventListener("animationend", function () {
          if (this.parentNode) {
            this.parentNode.removeChild(this);
          }
        });
        burst.appendChild(svg);
      }
    }

    seal.addEventListener("click", triggerBurst);
    if (stamp) {
      stamp.addEventListener("click", triggerBurst);
    }
  }

  function init() {
    setUpLanguage();
    setUpNav();
    setUpFaq();
    setUpReveal();
    setUpViewportPlayState();
    setUpScrollEngine();
    setUpShowcase();
    setUpMagnetic();
    setUpWaxSeal();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
