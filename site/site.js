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
      heroKicker: "A tiny love letter to Roma, disguised as an Instagram upgrade",
      heroLine1: "Romagram",
      heroLine2: "for Instagram",
      heroLede: "Instagram without ads, tracking or read receipts — save photos and Reels, hide story views, pick feed quality and upload in better quality. Your feed, minus the nonsense.",
      downloadFull: "Download the app",
      downloadClone: "Clone build",
      viewSource: "View source",
      heroNote: "Self-signed build, not affiliated with Meta or Instagram. Modifying Instagram can put your account at risk — use a backup account",
      chipTelemetry: "No tracking",
      chipAds: "No ads",
      chipUpload: "Better uploads",
      featuresTitle: "What you get",
      featuresLede: "Everything works inside Instagram. Nothing extra to explain to your phone.",
      featGhostTitle: "Ghost mode",
      featGhostText: "Hide story views, read receipts, typing and live viewers. Be a rumor, not a notification.",
      featAdsTitle: "No ads",
      featAdsText: "No ads in your feed, Stories, Reels or Explore. Your thumb deserves a break.",
      featDownloadTitle: "One-tap downloads",
      featDownloadText: "Save photos and Reels from the menu to Downloads/Romagram. Because \"save\" should actually save.",
      featTelemetryTitle: "Less tracking",
      featTelemetryText: "Block analytics and crash reports before they leave your phone. Your business stays your business.",
      featUploadTitle: "Better uploads",
      featUploadText: "Higher-quality video uploads, though Instagram can still compress them. We try; Instagram tries harder.",
      featIdentityTitle: "Romagram look",
      featIdentityText: "Custom icon, clean top bar, feed quality selector and auto-restarting settings. Dressed like a proper app.",
      loveKicker: "With love for my friend Roma",
      loveTitle: "Who is so far away, yet always so close to my heart",
      loveText: "They say distance makes the heart grow fonder. Mine just keeps growing this app for you.",
      loveChip1: "Hugging you across the distance",
      loveChip2: "Always in my thoughts",
      loveChip3: "This one is for you, Roma",
      loveSub: "May your feed be ad-free, your stories unseen, and your Reels downloaded before the Wi-Fi gives up.",
      lovePs: "P.S. Yes, this whole app is just an elaborate way to say: I miss you, Roma.",
      loveSignature: "— your friend, always close",
      installTitle: "Install",
      installLede: "The full app and the clone build are ready to install. No secret handshake required.",
      step1Title: "Download",
      step1Text: "Get the full app or the clone build for a second package name. Both install like a normal APK, only cooler.",
      step1FullLink: "Full app (romagram-full.apk)",
      step1CloneLink: "Clone build (romagram-clone.apk)",
      step2Title: "Install",
      step2Text: "Install the full app over an existing Romagram build, or install the clone build alongside Instagram. Remove stock Instagram first before installing the original-package build. Android may dramatically ask if you are sure — you are.",
      step3Title: "Sign in",
      step3Text: "Open Instagram, sign in and find Romagram in Settings and activity. Changed settings restart the app automatically when you close the dialog. It is very polite like that.",
      disclaimerTitle: "Disclaimer",
      disc1: "Romagram is an independent project. It is not affiliated with, endorsed by, or sponsored by Meta Platforms, Inc., Instagram or Google",
      disc2: "The builds are self-signed and not released by Meta or Google Play. Android may warn you about an unknown developer — that is expected",
      disc3: "The full and clone apps are patched builds with Instagram inside (romagram-full.apk, romagram-clone.apk). Modifying Instagram may violate its Terms of Service and can lead to account restrictions or a permanent ban. Use a secondary account and keep backups",
      disc4: "Provided as-is under the MIT License, without a warranty of fitness, stability or compatibility with future Instagram versions. Download only from the official repository and its GitHub Releases",
      faqTitle: "FAQ",
      faq1Q: "Is Romagram free?",
      faq1A: "Yes. It is free, with no account or subscription. The source code is open under the MIT License. Cheaper than a plane ticket to someone you miss.",
      faq2Q: "Do I need root?",
      faq2A: "No. Install the app like any other APK. Your phone does the heavy lifting; we just bring the good mood.",
      faq3Q: "Which Instagram version does it work with?",
      faq3A: "Instagram 459.1.0.56.68 on 64-bit Android phones. Turn off auto-updates to stay on this version",
      faq4Q: "Why does Android warn about the app?",
      faq4A: "The builds are self-signed and not from Google Play or Meta, so Android may call it an unknown app. That is normal. Even cool apps have trust issues.",
      faq5Q: "What is the difference between the downloads?",
      faq5A: "romagram-full.apk uses package com.instagram.android. romagram-clone.apk uses com.romagram.clone and the label Romagram Clone so it can be installed alongside",
      faq6Q: "Do downloads always work?",
      faq6A: "Almost always. An old Story video from cache may open your recent media instead of saving. Instagram keeps its secrets.",
      faq7Q: "Do settings apply right away?",
      faq7A: "No. Changing any toggle or feed quality and closing the Romagram dialog restarts Instagram automatically so all hooks reload with the new values. If nothing changed, the app stays open. It knows when to relax.",
      faq8Q: "What is the clone build?",
      faq8A: "romagram-clone.apk is the same patched app under package com.romagram.clone with the label Romagram Clone. Separate provider authorities and permissions let it install next to the original-package build; the same account-risk warnings apply",
      faq9Q: "Who is Roma?",
      faq9A: "The very friend this whole thing was made for. If you are not Roma, you are still welcome to use the app — and to say hi.",
      bandTitle: "Try Romagram",
      bandText: "Download the full app or the clone build for a separate package name. Read the disclaimer first — it is the only serious paragraph here.",
      footerCopy: "MIT License, 2026 Alexander Blinov. Made with love for Roma. Not affiliated with Meta or Instagram.",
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
      heroKicker: "Маленькое письмо любви для Ромы, замаскированное под улучшение Instagram",
      heroLine1: "Romagram",
      heroLine2: "для Instagram",
      heroLede: "Instagram без рекламы, слежки и отметок о прочтении — сохраняй фото и Reels, скрывай просмотры историй, выбирай качество ленты и загружай видео в лучшем качестве. Твоя лента — без лишнего шума.",
      downloadFull: "Скачать приложение",
      downloadClone: "Клон-сборка",
      viewSource: "Исходники",
      heroNote: "Самоподписанная сборка, не связана с Meta и Instagram. Изменение Instagram может поставить аккаунт под угрозу — используй запасной аккаунт",
      chipTelemetry: "Без слежки",
      chipAds: "Без рекламы",
      chipUpload: "Лучше качество загрузки",
      featuresTitle: "Что ты получишь",
      featuresLede: "Всё работает прямо внутри Instagram. Телефону ничего лишнего объяснять не придётся.",
      featGhostTitle: "Режим невидимки",
      featGhostText: "Скрывай просмотры историй, отметки о прочтении, набор и зрителей эфира. Будь слухом, а не уведомлением.",
      featAdsTitle: "Без рекламы",
      featAdsText: "Никакой рекламы в ленте, историях, Reels и Explore. Твой палец заслуживает отдыха.",
      featDownloadTitle: "Скачивание в одно касание",
      featDownloadText: "Сохраняй фото и Reels из меню в Downloads/Romagram. Потому что «сохранить» должно сохранять.",
      featTelemetryTitle: "Меньше слежки",
      featTelemetryText: "Блокируй аналитику и отчёты о сбоях до отправки. Твои дела остаются твоими.",
      featUploadTitle: "Лучше качество загрузки",
      featUploadText: "Видео уходит в лучшем качестве, но Instagram всё ещё может его сжать. Мы стараемся, Instagram старается сильнее.",
      featIdentityTitle: "Фирменный вид",
      featIdentityText: "Своя иконка, чистый верхний бар, выбор качества ленты и настройки с автоперезапуском. Одёжка с иголочки.",
      loveKicker: "С любовью для моего друга Ромы",
      loveTitle: "Который так далеко, но всегда так близко в сердце",
      loveText: "Говорят, расстояние делает сердце нежнее. Моё решило отрастить целое приложение для тебя.",
      loveChip1: "Обнимаю тебя через расстояние",
      loveChip2: "Всегда в моих мыслях",
      loveChip3: "Это для тебя, Рома",
      loveSub: "Пусть лента будет без рекламы, истории — невидимыми, а Reels скачиваются раньше, чем сдастся Wi-Fi.",
      lovePs: "P.S. Да, всё это приложение — просто изящный повод сказать: я скучаю, Рома.",
      loveSignature: "— твой друг, который всегда рядом",
      installTitle: "Установка",
      installLede: "Полное приложение и клон-сборка готовы к установке. Секретное рукопожатие не требуется.",
      step1Title: "Скачать",
      step1Text: "Скачай полное приложение или клон-сборку с другим именем пакета. Оба ставятся как обычный APK, только с характером.",
      step1FullLink: "Приложение (romagram-full.apk)",
      step1CloneLink: "Клон-сборка (romagram-clone.apk)",
      step2Title: "Установить",
      step2Text: "Ставь полное приложение поверх уже установленной Romagram или клон-сборку рядом с Instagram. Перед установкой сборки с исходным пакетом сначала удали стоковый Instagram. Android может драматично спросить, уверен ли ты. Ты уверен.",
      step3Title: "Войти",
      step3Text: "Открой Instagram, войди и найди Romagram в разделе «Настройки и действия». После изменения настроек приложение само перезапустится при закрытии окна. Очень воспитанное приложение.",
      disclaimerTitle: "Дисклеймер",
      disc1: "Romagram — независимый проект. Он не связан с Meta Platforms, Inc., Instagram или Google, не одобрен и не спонсируется ими",
      disc2: "Сборки самоподписанные и выпущены не Meta и не в Google Play. Android может предупредить о неизвестном разработчике — это нормально",
      disc3: "Полное приложение и клон-сборка — пропатченные сборки с Instagram внутри (romagram-full.apk, romagram-clone.apk). Изменение Instagram может нарушать его Условия использования и привести к ограничениям или блокировке аккаунта. Используй запасной аккаунт и делай резервные копии",
      disc4: "Предоставляется «как есть» под лицензией MIT, без гарантии пригодности, стабильности или совместимости с будущими версиями Instagram. Скачивай только из официального репозитория и его GitHub Releases",
      faqTitle: "Частые вопросы",
      faq1Q: "Romagram бесплатный?",
      faq1A: "Да. Бесплатно, без аккаунта и подписки. Исходный код открыт под лицензией MIT. Дешевле билета к тому, по кому скучаешь.",
      faq2Q: "Нужен ли root?",
      faq2A: "Нет. Установи приложение как обычный APK. Всю тяжёлую работу делает телефон, мы лишь добавляем хорошего настроения.",
      faq3Q: "С какой версией Instagram это работает?",
      faq3A: "Instagram 459.1.0.56.68 на 64-битных Android-телефонах. Отключи автообновление, чтобы остаться на этой версии",
      faq4Q: "Почему Android предупреждает о приложении?",
      faq4A: "Сборки самоподписанные и выпущены не в Google Play и не Meta, поэтому Android может назвать приложение неизвестным. Это нормально. Даже у классных приложений бывают проблемы с доверием.",
      faq5Q: "Чем отличаются загрузки?",
      faq5A: "romagram-full.apk использует пакет com.instagram.android. romagram-clone.apk использует com.romagram.clone и название Romagram Clone, поэтому его можно ставить рядом",
      faq6Q: "Скачивание работает всегда?",
      faq6A: "Почти всегда. Старое видео истории из кэша может открыть недавние медиа вместо сохранения. У Instagram тоже есть свои секреты.",
      faq7Q: "Настройки применяются сразу?",
      faq7A: "Нет. После изменения переключателя или качества ленты и закрытия окна Romagram приложение Instagram автоматически перезапускается, чтобы все хуки перечитали настройки. Если ничего не менялось, приложение остаётся открытым. Оно знает, когда можно расслабиться.",
      faq8Q: "Что такое клон-сборка?",
      faq8A: "romagram-clone.apk — то же пропатченное приложение с пакетом com.romagram.clone и названием Romagram Clone. Другие authorities провайдеров и разрешения позволяют ставить его рядом со сборкой с исходным пакетом; предупреждения о риске для аккаунта те же",
      faq9Q: "Кто такой Рома?",
      faq9A: "Тот самый друг, для которого всё это и делалось. Если ты не Рома — всё равно пользуйся приложением и передавай привет.",
      bandTitle: "Попробуй Romagram",
      bandText: "Скачай полное приложение или клон-сборку с отдельным именем пакета. Сначала загляни в дисклеймер — это единственный серьёзный абзац на странице.",
      footerCopy: "Лицензия MIT, 2026 Alexander Blinov. Сделано с любовью для Ромы. Не связан с Meta или Instagram.",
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
        ? "Instagram без рекламы, слежки и отметок о прочтении — маленькое письмо любви для Ромы, замаскированное под Android-приложение. Сохраняй фото и видео, скрывай просмотры историй и загружай видео в лучшем качестве. Root не нужен."
        : "Instagram without ads, tracking or read receipts — a tiny love letter to Roma disguised as an Android app. Save photos and videos, hide your story views and upload in better quality. No root needed.");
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
