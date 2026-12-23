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
      heroKicker: "Made for Roma",
      heroLine1: "Romagram",
      heroLine2: "for Instagram",
      heroLede: "Instagram without ads or tracking — save photos and Reels, watch stories quietly.",
      downloadFull: "Download the app",
      downloadClone: "Clone build",
      viewSource: "Source code",
      heroNote: "Self-signed, not affiliated with Meta or Instagram. Modifying the app carries account risk — use a secondary account.",
      featuresKicker: "Inside the app",
      featuresTitle: "What changes",
      showcaseTitle: "One menu inside Instagram",
      showcaseText: "Tap a group to highlight its toggles.",
      showcaseTabsAria: "Romagram settings groups",
      tabGhostTitle: "Ghost mode",
      tabGhostDesc: "Stories, typing, Direct and Live",
      tabAnalyticsTitle: "No tracking",
      tabAnalyticsDesc: "Analytics off by default",
      tabAdsTitle: "No ads",
      tabAdsDesc: "Feed, Stories, Reels and Explore",
      tabControlsTitle: "Reading controls",
      tabControlsDesc: "Swipe lock and external browser",
      showcasePath: "Settings and activity → Romagram",
      showcaseAlt: "Romagram settings dialog inside Instagram",
      featGhostTitle: "Ghost mode",
      featGhostText: "Hide story views, typing, read receipts and live presence independently.",
      featAdsTitle: "No ads",
      featAdsText: "Your thumb deserves a break — sponsored posts stay out of feed, Stories, Reels and Explore.",
      featDownloadTitle: "One-tap downloads",
      featDownloadText: "Save original photos, Reels and Stories straight to Downloads/Romagram.",
      featTelemetryTitle: "Less tracking",
      featTelemetryText: "Analytics, trackers and crash reports are blocked on device.",
      featUploadTitle: "Better uploads",
      featUploadText: "Raises client bitrate from 9 to 12 Mbps; Instagram servers may still re-encode.",
      featIdentityTitle: "Romagram look",
      featIdentityText: "Custom icon, clean top bar and 480p / 720p / 1080p feed quality picker.",
      loveStamp: "For Roma",
      loveSealAria: "Send a warm pulse",
      loveKicker: "With love for my friend Roma",
      loveTitle: "Who is so far away, yet always so close to my heart",
      loveText: "Distance makes small gestures matter more — so I made you a quieter corner of an app we open every day.",
      loveChip1: "Hugging you across the distance",
      loveChip2: "Always in my thoughts",
      loveSignature: "— your friend, always close",
      installKicker: "Setup",
      installTitle: "Three steps",
      step1Title: "Download",
      step1Text: "Pick the full app or the side-by-side clone.",
      step1FullLink: "Full app (romagram-full.apk)",
      step1CloneLink: "Clone (romagram-clone.apk)",
      step2Title: "Install",
      step2Text: "Install over Romagram to keep your login. Switching from stock Instagram? Remove it once for the full build.",
      step3Title: "Sign in",
      step3Text: "Sign in and open Settings and activity → Romagram. Changed toggles restart the app.",
      disclaimerKicker: "Important",
      disclaimerTitle: "Disclaimer",
      disc1: "Independent project — not affiliated with Meta Platforms, Inc., Instagram or Google.",
      disc2: "Builds are self-signed, so Android may warn about an unknown developer.",
      disc3: "romagram-full.apk and romagram-clone.apk are patched builds. Modifying Instagram may violate its Terms of Service and lead to a permanent ban — use a secondary account.",
      disc4: "Provided as-is under the MIT License without warranty. Download only from GitHub Releases.",
      faqTitle: "FAQ",
      faq1Q: "Do I need root?",
      faq1A: "No — install either APK like a regular Android app.",
      faq2Q: "Full app vs clone build?",
      faq2A: "Full replaces Instagram (com.instagram.android). Clone uses a separate package so both can stay installed.",
      faq3Q: "Which Instagram version is inside?",
      faq3A: "Instagram 459.1.0.56.68 for 64-bit Android. Turn off store auto-updates to stay on this build.",
      faq4Q: "Why does Android warn about the app?",
      faq4A: "The APKs are self-signed outside Google Play and Meta, so Android flags an unknown developer.",
      faq5Q: "Do settings apply right away?",
      faq5A: "Closing the Romagram dialog after a change restarts Instagram automatically so it takes effect.",
      faq6Q: "Is Romagram free?",
      faq6A: "Yes — open source under MIT, no subscriptions or extra accounts.",
      faq7Q: "Who is Roma?",
      faq7A: "The friend this project was made for. Everyone else is welcome to use it.",
      bandLine1: "A calmer feed",
      bandLine2: "and a little love.",
      bandText: "Try the full app or the side-by-side clone. Read the disclaimer before signing in.",
      footerTagline: "A quieter Instagram for Android.",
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
      heroKicker: "Сделано для Ромы",
      heroLine1: "Romagram",
      heroLine2: "для Instagram",
      heroLede: "Instagram без рекламы и слежки — сохраняй фото и Reels, смотри истории незаметно.",
      downloadFull: "Скачать приложение",
      downloadClone: "Клон-сборка",
      viewSource: "Исходный код",
      heroNote: "Самоподписанная сборка, не связана с Meta и Instagram. Есть риск для аккаунта — используй запасной.",
      featuresKicker: "Внутри",
      featuresTitle: "Что меняется",
      showcaseTitle: "Всё в одном меню",
      showcaseText: "Нажми на группу, чтобы подсветить переключатели.",
      showcaseTabsAria: "Группы настроек Romagram",
      tabGhostTitle: "Режим невидимки",
      tabGhostDesc: "Истории, набор, Direct и эфиры",
      tabAnalyticsTitle: "Без слежки",
      tabAnalyticsDesc: "Аналитика выключена сразу",
      tabAdsTitle: "Без рекламы",
      tabAdsDesc: "Лента, истории, Reels и Explore",
      tabControlsTitle: "Удобное чтение",
      tabControlsDesc: "Блок свайпа и внешний браузер",
      showcasePath: "Настройки и действия → Romagram",
      showcaseAlt: "Окно настроек Romagram внутри Instagram",
      featGhostTitle: "Режим невидимки",
      featGhostText: "Скрывай просмотры историй, набор текста, прочтение и присутствие в эфирах.",
      featAdsTitle: "Без рекламы",
      featAdsText: "Твой палец заслуживает отдыха — реклама убрана из ленты, историй, Reels и Explore.",
      featDownloadTitle: "Сохранение в касание",
      featDownloadText: "Оригинальные фото, Reels и истории сохраняются прямо в Downloads/Romagram.",
      featTelemetryTitle: "Меньше слежки",
      featTelemetryText: "Аналитика, трекеры и отчёты о сбоях блокируются на телефоне.",
      featUploadTitle: "Качественнее загрузка",
      featUploadText: "Поднимает битрейт с 9 до 12 Мбит/с; серверы Instagram всё ещё могут сжать видео.",
      featIdentityTitle: "Цельный вид",
      featIdentityText: "Своя иконка, чистая шапка и выбор качества ленты: 480p, 720p или 1080p.",
      loveStamp: "Для Ромы",
      loveSealAria: "Отправить тёплый импульс",
      loveKicker: "С любовью для моего друга Ромы",
      loveTitle: "Который так далеко, но всегда так близко в сердце",
      loveText: "На расстоянии особенно важны маленькие жесты — поэтому я собрал для тебя спокойный уголок в приложении на каждый день.",
      loveChip1: "Обнимаю тебя через расстояние",
      loveChip2: "Всегда в моих мыслях",
      loveSignature: "— твой друг, всегда рядом",
      installKicker: "Установка",
      installTitle: "Три шага",
      step1Title: "Скачай",
      step1Text: "Выбери полную сборку или клон рядом с обычным Instagram.",
      step1FullLink: "Полная (romagram-full.apk)",
      step1CloneLink: "Клон (romagram-clone.apk)",
      step2Title: "Установи",
      step2Text: "Ставь поверх Romagram, чтобы не терять вход. Для полной сборки вместо обычного Instagram сначала удали его один раз.",
      step3Title: "Войди",
      step3Text: "Войди и открой «Настройки и действия» → Romagram. После изменений окно перезапустится само.",
      disclaimerKicker: "Важно",
      disclaimerTitle: "Дисклеймер",
      disc1: "Независимый проект — не связан с Meta Platforms, Inc., Instagram или Google.",
      disc2: "Сборки самоподписанные — предупреждение Android о неизвестном разработчике нормально.",
      disc3: "romagram-full.apk и romagram-clone.apk — пропатченные сборки. Изменение Instagram может нарушать Условия использования и привести к блокировке — используй запасной аккаунт.",
      disc4: "Предоставляется «как есть» под лицензией MIT без гарантий. Скачивай только из GitHub Releases.",
      faqTitle: "Частые вопросы",
      faq1Q: "Нужен ли root?",
      faq1A: "Нет — любая сборка ставится как обычный Android APK.",
      faq2Q: "Чем отличаются две сборки?",
      faq2A: "Полная заменяет Instagram (com.instagram.android). Клон использует отдельный пакет и ставится рядом.",
      faq3Q: "Какая версия Instagram внутри?",
      faq3A: "Instagram 459.1.0.56.68 для 64-битного Android. Отключи автообновление в магазине, чтобы не перезаписать сборку.",
      faq4Q: "Почему Android предупреждает о приложении?",
      faq4A: "Сборки подписаны локальным ключом вне Google Play и Meta, поэтому Android помечает разработчика как неизвестного.",
      faq5Q: "Настройки применяются сразу?",
      faq5A: "После изменений окно само перезапустит Instagram при закрытии, чтобы настройки вступили в силу.",
      faq6Q: "Romagram бесплатный?",
      faq6A: "Да — открытый код под лицензией MIT, без подписок и лишних аккаунтов.",
      faq7Q: "Кто такой Рома?",
      faq7A: "Друг, для которого и делался этот проект. Но пользоваться может каждый.",
      bandLine1: "Лента поспокойнее",
      bandLine2: "и немного любви.",
      bandText: "Попробуй полную сборку или клон — перед входом прочитай дисклеймер.",
      footerTagline: "Более спокойный Instagram для Android.",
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
    root.classList.remove("i18n-boot");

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
    var hasScrollTimeline = Boolean(
      window.CSS && window.CSS.supports &&
      window.CSS.supports("animation-timeline", "scroll()")
    );

    function clamp(value, min, max) {
      return Math.min(max === undefined ? 1 : max, Math.max(min === undefined ? 0 : min, value));
    }

    // Mark hero settled after entrance animations finish so live parallax takes over seamlessly
    if (prefersReduced.matches) {
      root.classList.add("hero-settled");
    } else {
      window.setTimeout(function () {
        root.classList.add("hero-settled");
      }, 850);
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

      if (progress && !hasScrollTimeline) {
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
              if (!document.hidden && !userTouched) {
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

    selectTab(0, false);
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
    setUpWaxSeal();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
