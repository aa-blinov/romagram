(function () {
  "use strict";

  var STORAGE_KEY = "romagram_lang";
  var RELEASE_CACHE_KEY = "romagram_latest_release";
  var RELEASE_CACHE_TTL_MS = 10 * 60 * 1000;
  var LATEST_RELEASE_API = "https://api.github.com/repos/aa-blinov/romagram/releases/latest";
  var RELEASE_BASE_URL = "https://github.com/aa-blinov/romagram/releases/download";
  var VERSION_RE = /^\d+\.\d+\.\d+(?:[-+][A-Za-z0-9.]+)?$/;

  var translations = {
    en: {
      skip: "Skip to content",
      navAria: "Primary navigation",
      brandAria: "Romagram home",
      navFeatures: "Features",
      navAll: "Full list",
      navBuilds: "Builds",
      navInstall: "Install",
      navFaq: "FAQ",
      navDisclaimer: "Disclaimer",
      navDownload: "Download APK",
      navMenu: "Menu",
      navClose: "Close",
      langAria: "Language",
      iconAlt: "Romagram app icon",
      heroTitle: "Take back control of Instagram.",
      heroLede: "Open-source Android mod for Instagram without root. Blocks ads and tracking, strips suggested clutter and Meta AI, adds Ghost Mode, one-tap downloads, safety prompts, and background battery saving.",
      downloadFull: "Download Full APK",
      downloadClone: "Download Clone APK",
      heroNote: "Self-signed open-source APK, not affiliated with Meta or Instagram. Modifying the app carries account risk, so use a secondary account.",
      viewSource: "Source on GitHub",
      showcaseTabsAria: "Preview screens",
      tabFeed: "Clean Feed",
      tabMenu: "Mod Menu",
      tabDirect: "Direct Safety",
      showcaseAlt: "Romagram settings dialog inside Instagram",
      stageCapFeed: "Clean Feed without ads or clutter",
      stageCapMenu: "Native Romagram menu inside Instagram",
      stageCapDirect: "No Meta AI and call confirmation",
      mockYou: "You",
      mockFeedFiltered: "Ads, Suggested posts, and Threads cards hidden",
      mockFeedBadge: "Clean Feed active",
      mockInbox: "Inbox",
      mockSearch: "Search",
      mockSeenHidden: "Read receipts hidden",
      mockTypingHidden: "Typing status off",
      mockAudio: "Audio message",
      mockPhoto: "Shared a photo",
      mockCallTitle: "Start audio call?",
      mockCancel: "Cancel",
      mockCall: "Call",
      featuresTitle: "What Romagram changes",
      featuresSub: "Every tweak lives inside Instagram Settings and activity, with no companion app and no root needed.",
      hl1Title: "Ad and telemetry blocker",
      hl1Text: "Filters sponsored entries in feed, Stories, Reels, Explore, and async ads. Drops analytics batches, crash pings, and Falco uploads while keeping onboarding and consent state working.",
      hl2Title: "Clean Feed and Hide Meta AI",
      hl2Text: "Removes Suggested posts, recommended inventory, Threads cards, netego, and surveys from your feed. Hides Meta AI buttons, the ring icon, and search prompts in Search and Direct.",
      hl3Title: "Ghost Mode and safety prompts",
      hl3Text: "Independently hides Story views, Direct read receipts, typing status, and live viewer heartbeats. Asks confirmation before liking posts or starting Direct audio and video calls.",
      hl4Title: "Downloads, quality, and battery",
      hl4Text: "Adds native Download buttons for photos, carousels, Reels, and Stories. Includes 480p, 720p, and 1080p feed quality, 12 Mbps client uploads, and background saver for lower RAM and battery draw.",
      allTitle: "Complete list of advantages",
      allSub: "All toggles and built-in improvements included in Romagram {version}, with honest default states.",
      grpPrivacy: "Privacy and Ghost Mode",
      grpFeed: "Feed and Interface",
      grpSafety: "Safety and Navigation",
      grpMedia: "Media, Performance, and Builds",
      defOn: "On by default",
      fGhostStoriesT: "Ghost: Stories",
      fGhostStoriesD: "Blocks media/seen requests and seen-state updates when watching Stories.",
      fGhostDirectT: "Ghost: Direct",
      fGhostDirectD: "Blocks Direct read receipts, voice played, permanent media seen, and visual photo or video seen and replay mutations.",
      fGhostTypingT: "Ghost: Typing",
      fGhostTypingD: "Hides typing indicators over both MQTT (indicate_activity) and HTTP (broadcast/activity).",
      fGhostLiveT: "Ghost: Live",
      fGhostLiveD: "Blocks live viewer heartbeat requests and live preview seen state (xig_ig_live_write_seen_state).",
      fGhostShotT: "Ghost: Screenshot",
      fGhostShotD: "Suppresses screenshot notifications in Direct disappearing and Vanish mode threads.",
      fGhostOnlineT: "Ghost: Online",
      fGhostOnlineD: "Hides online and active status by blocking the DGW presence stream.",
      fAntiDeleteT: "Direct: Keep Deleted",
      fAntiDeleteD: "Keeps messages unsent by others locally and marks them as deleted instead of removing them.",
      fViewOnceT: "Direct: Unlimited View Once",
      fViewOnceD: "Keeps disappearing photos and videos replayable, suppresses seen and replay signals, and adds long-press download.",
      fAnalyticsT: "Disable Analytics",
      fAnalyticsD: "Blocks telemetry endpoints, Analytics2 batches, native Falco uploads, MQTT analytics, and crash pings while letting essential onboarding and consent state through.",
      fRemoveAdsT: "Remove Ads",
      fRemoveAdsD: "Filters ads across feed, Stories, Reels, Explore, and async ad slots while preserving exact response byte length.",
      fCleanFeedT: "Clean Feed",
      fCleanFeedD: "Hides Suggested posts, recommended inventory, Threads cards, netego blocks, upsells, and surveys while keeping organic posts.",
      fHideMetaAiT: "Hide Meta AI",
      fHideMetaAiD: "Removes Meta AI buttons, the ring icon, and search suggestions in Search, Explore, and Direct Inbox.",
      fCarouselT: "Carousel Start First",
      fCarouselD: "Always opens multi-photo feed carousels on the first slide instead of jumping ahead.",
      fBrandingT: "Clean Branding",
      fBrandingD: "Custom Romagram icon and launcher label, hidden top bar wordmark, unified download icon, and bilingual in-app settings entry.",
      fConfirmLikeT: "Confirm Like",
      fConfirmLikeD: "Asks before liking posts via the heart button or double-tap. Skips the prompt when unliking or double-tapping an already-liked post.",
      fConfirmCallT: "Confirm Direct Call",
      fConfirmCallD: "Asks before starting audio or video calls in Direct to prevent accidental taps.",
      fSwipeT: "Disable Swipe Nav",
      fSwipeD: "Locks accidental horizontal swipes between feed, camera, and Direct.",
      fBrowserT: "External Browser",
      fBrowserD: "Opens web links in your system browser instead of the in-app browser.",
      fLinksT: "Clickable Links",
      fLinksD: "Turns plain URLs inside comments and text views into tappable links.",
      fCopyTextT: "Copy Captions and Bio",
      fCopyTextD: "Long-press captions, comments, and profile bios to copy text straight to the clipboard.",
      fHdAvatarT: "HD Profile Picture",
      fHdAvatarD: "Long-press any profile avatar to view it in full HD and save it to Downloads/Romagram.",
      fExactDatesT: "Exact Post Dates",
      fExactDatesD: "Replaces relative post timestamps with exact local date and time.",
      fDownloadT: "One-Tap Downloads",
      fDownloadD: "Adds a native Download item to post, Reel, and Story menus, saving files through MediaStore to Downloads/Romagram.",
      fFeedQualityT: "Feed Post Quality",
      fFeedQualityD: "Select Auto (untouched), 480p data saver, 720p balanced, or 1080p high quality per post.",
      fNoAutoplayT: "Disable Video Autoplay",
      fNoAutoplayD: "Stops feed videos and Reels from autoplaying while scrolling to save data and battery.",
      fHighRefreshT: "Lock High Refresh Rate",
      fHighRefreshD: "Blocks low Surface.setFrameRate hints during feed and Reels video playback to preserve 90 or 120 Hz smoothness.",
      fSmoothScrollT: "Smooth Scroll",
      fSmoothScrollD: "Defers feed video autoplay during fast fling, clamps infinite decorative Lottie loops, and uses zero-DOM feed filtering to reduce GC pauses.",
      fUploadT: "High Quality Upload",
      fUploadD: "Raises client video transcode bitrate from 9 Mbps to 12 Mbps. Instagram servers may still re-encode published videos.",
      fBgSaverT: "Background Saver",
      fBgSaverD: "Disables 16 background prefetch, ML training, and dump receivers/services, blocks 8 background JobServices safely at schedule time, and trims memory more aggressively when backgrounded.",
      fFbnsT: "Disable FBNS and MQTT",
      fFbnsD: "Opt-in for Google Play devices using FCM. Stops background push daemons to reduce idle RAM usage.",
      fNativeT: "Native Bytecode Patch",
      fNativeD: "Patched directly into Instagram DEX bytecode with no root and no LSPatch runtime. Keeps full 33/33 ART baseline profiles including the Romagram payload and includes Diagnostics plus a MobileConfig viewer.",
      buildsTitle: "Choose your build",
      buildsSub: "Both APKs carry the same Romagram features for arm64-v8a Android and work without root.",
      buildFullTag: "Replaces Instagram",
      buildFullDesc: "Uses package com.instagram.android so system links and share targets work as expected.",
      bf1: "Remove stock Instagram once before first install",
      bf2: "Update later in place without losing your login",
      bf3: "Self-signed with the Romagram Release key",
      buildCloneTag: "Side by side",
      buildCloneDesc: "Uses package com.romagram.clone with the label Romagram Clone to coexist with official Instagram.",
      bc1: "No need to uninstall stock Instagram",
      bc2: "Separate app icon, storage, and login session",
      bc3: "Practical for testing with a secondary account",
      installTitle: "Installation",
      step1Title: "Download an APK",
      step1Text: "Pick the Full build to replace Instagram, or Clone to keep both apps installed.",
      step1FullLink: "romagram-full-{version}.apk",
      step1CloneLink: "romagram-clone-{version}.apk",
      step2Title: "Install safely",
      step2Text: "If you already use Romagram, install the new APK over it to keep your login. Switching from stock Instagram to the Full build requires removing stock once.",
      step3Title: "Configure inside the app",
      step3Text: "Sign in and open Settings and activity, then Romagram. Changing toggles or feed quality restarts the task automatically so the new settings apply.",
      faqTitle: "FAQ",
      faqSub: "Practical answers about compatibility, builds, and known limits.",
      faq1Q: "Do I need root?",
      faq1A: "No. Both APKs install like regular Android apps on 64-bit arm64-v8a devices.",
      faq2Q: "Which Instagram version is inside?",
      faq2A: "Instagram 459.1.0.56.68 for arm64-v8a Android. Disable Play Store auto-updates so the store does not overwrite the Full build.",
      faq3Q: "Full or Clone: which build should I pick?",
      faq3A: "Pick Clone if you want to keep official Instagram or test with a secondary account first. Pick Full if you want Romagram as your single Instagram client.",
      faq4Q: "Do downloads always save directly?",
      faq4A: "Posts, carousels, Reels, and Story photos usually save straight to Downloads/Romagram. An older cached Story video may open a recent-media chooser instead.",
      faq5Q: "Why does Android show an unknown developer warning?",
      faq5A: "Romagram APKs are self-signed outside Google Play. Verify the SHA-256 checksum on GitHub Releases before installing.",
      disclaimerTitle: "Disclaimer",
      disc1: "Independent, self-signed project, not affiliated with Meta Platforms, Inc., Instagram, or Google. Android's unknown developer warning is expected during installation.",
      disc2: "romagram-full-{version}.apk and romagram-clone-{version}.apk are patched builds provided as-is without warranty. Modifying Instagram may violate its Terms of Service and risk a permanent ban, so use a secondary account.",
      footerProject: "Project links",
      footerGithub: "GitHub",
      footerReleases: "Releases",
      footerLicense: "License"
    },
    ru: {
      skip: "Перейти к содержанию",
      navAria: "Основная навигация",
      brandAria: "На главную Romagram",
      navFeatures: "Возможности",
      navAll: "Полный список",
      navBuilds: "Сборки",
      navInstall: "Установка",
      navFaq: "Вопросы",
      navDisclaimer: "Дисклеймер",
      navDownload: "Скачать APK",
      navMenu: "Меню",
      navClose: "Закрыть",
      langAria: "Язык",
      iconAlt: "Иконка приложения Romagram",
      heroTitle: "Верни контроль над Instagram.",
      heroLede: "Открытый Android-мод для Instagram без root. Убирает рекламу и слежку, скрывает рекомендации и Meta AI, добавляет режим невидимки, загрузку медиа в одно касание, подтверждения действий и экономию батареи.",
      downloadFull: "Скачать Full APK",
      downloadClone: "Скачать Clone APK",
      heroNote: "Самоподписанная сборка с открытым кодом, не связана с Meta и Instagram. Изменение приложения несет риск для аккаунта, лучше заходить с запасного.",
      viewSource: "Код на GitHub",
      showcaseTabsAria: "Экраны предпросмотра",
      tabFeed: "Чистая лента",
      tabMenu: "Меню мода",
      tabDirect: "Безопасный Direct",
      showcaseAlt: "Диалог настроек Romagram внутри Instagram",
      stageCapFeed: "Чистая лента без рекламы и мусора",
      stageCapMenu: "Встроенное меню Romagram внутри Instagram",
      stageCapDirect: "Без Meta AI и с подтверждением звонков",
      mockYou: "Ты",
      mockFeedFiltered: "Реклама, рекомендации и карточки Threads скрыты",
      mockFeedBadge: "Чистая лента активна",
      mockInbox: "Direct",
      mockSearch: "Поиск",
      mockSeenHidden: "Прочтение скрыто",
      mockTypingHidden: "Статус набора выключен",
      mockAudio: "Голосовое сообщение",
      mockPhoto: "Новое фото",
      mockCallTitle: "Начать аудиозвонок?",
      mockCancel: "Отмена",
      mockCall: "Позвонить",
      featuresTitle: "Что меняет Romagram",
      featuresSub: "Все переключатели встроены прямо в «Настройки и действия» внутри Instagram. Отдельное приложение и root не нужны.",
      hl1Title: "Блокировка рекламы и телеметрии",
      hl1Text: "Вырезает рекламу из ленты, историй, Reels, Explore и асинхронных блоков. Отбрасывает пакеты аналитики, отчёты о сбоях и выгрузки Falco, сохраняя служебные события онбординга и согласий.",
      hl2Title: "Чистая лента и скрытие Meta AI",
      hl2Text: "Убирает рекомендованные посты, карточки Threads, netego-блоки и опросы из ленты. Скрывает кнопки Meta AI, кольцо и подсказки в поиске и Direct.",
      hl3Title: "Режим невидимки и защита от случайных нажатий",
      hl3Text: "Отдельно скрывает просмотры историй, прочтение в Direct, статус набора и сигналы зрителя в эфирах. Спрашивает подтверждение перед лайком и перед аудио- или видеозвонком.",
      hl4Title: "Загрузка медиа, качество и батарея",
      hl4Text: "Добавляет родную кнопку скачивания для фото, каруселей, Reels и историй. Есть выбор качества ленты (480p, 720p, 1080p), загрузка видео в 12 Мбит/с и экономия фона.",
      allTitle: "Полный список преимуществ",
      allSub: "Все переключатели и встроенные доработки Romagram {version} с честным указанием значений по умолчанию.",
      grpPrivacy: "Приватность и невидимка",
      grpFeed: "Лента и интерфейс",
      grpSafety: "Безопасность и навигация",
      grpMedia: "Медиа, производительность и сборка",
      defOn: "Включено сразу",
      fGhostStoriesT: "Ghost: Stories",
      fGhostStoriesD: "Блокирует запросы media/seen и не отправляет отметку о просмотре историй.",
      fGhostDirectT: "Ghost: Direct",
      fGhostDirectD: "Блокирует отметки о прочтении сообщений, прослушивании голосовых, просмотре фото, видео и повторов в Direct.",
      fGhostTypingT: "Ghost: Typing",
      fGhostTypingD: "Скрывает статус набора текста через MQTT (indicate_activity) и HTTP (broadcast/activity).",
      fGhostLiveT: "Ghost: Live",
      fGhostLiveD: "Блокирует heartbeat-запросы зрителя в прямых эфирах и отметку просмотра превью эфира.",
      fGhostShotT: "Ghost: Screenshot",
      fGhostShotD: "Подавляет уведомления о скриншотах в исчезающих чатах и режиме Vanish.",
      fGhostOnlineT: "Ghost: Online",
      fGhostOnlineD: "Скрывает статус «в сети», блокируя поток присутствия DGW.",
      fAntiDeleteT: "Direct: Keep Deleted",
      fAntiDeleteD: "Сохраняет сообщения, которые удалил собеседник, и помечает их как удалённые.",
      fViewOnceT: "Direct: Unlimited View Once",
      fViewOnceD: "Оставляет исчезающие фото и видео доступными для повторного просмотра и скачивания по долгому нажатию.",
      fAnalyticsT: "Disable Analytics",
      fAnalyticsD: "Блокирует эндпоинты телеметрии, пакеты Analytics2, выгрузки Falco, аналитику MQTT и пинги сбоев, пропуская только важные события онбординга и согласий.",
      fRemoveAdsT: "Remove Ads",
      fRemoveAdsD: "Фильтрует рекламу в ленте, историях, Reels, Explore и async_ads с точным сохранением длины HTTP-ответа.",
      fCleanFeedT: "Clean Feed",
      fCleanFeedD: "Скрывает рекомендованные посты, карточки Threads, netego, апселлы и опросы, оставляя только органические публикации.",
      fHideMetaAiT: "Hide Meta AI",
      fHideMetaAiD: "Убирает кнопки Meta AI, кольцо и подсказки в поиске, Explore и Direct Inbox.",
      fCarouselT: "Carousel Start First",
      fCarouselD: "Всегда открывает карусели в ленте с первого слайда.",
      fBrandingT: "Чистое оформление",
      fBrandingD: "Своя иконка и название Romagram, убранный логотип в верхней шапке, единая иконка загрузки и двуязычный заголовок настроек.",
      fConfirmLikeT: "Confirm Like",
      fConfirmLikeD: "Спрашивает подтверждение перед лайком по кнопке сердца и двойным тапом. Снятие лайка и повторный двойной тап по уже лайкнутому посту проходят без диалога.",
      fConfirmCallT: "Confirm Direct Call",
      fConfirmCallD: "Спрашивает подтверждение перед началом аудио- или видеозвонка в Direct, чтобы защитить от случайного нажатия.",
      fSwipeT: "Disable Swipe Nav",
      fSwipeD: "Блокирует случайные горизонтальные свайпы между лентой, камерой и Direct.",
      fBrowserT: "External Browser",
      fBrowserD: "Открывает ссылки в системном браузере вместо встроенного окна Instagram.",
      fLinksT: "Clickable Links",
      fLinksD: "Делает обычные URL-адреса в комментариях и текстовых блоках кликабельными.",
      fCopyTextT: "Copy Captions and Bio",
      fCopyTextD: "Копирует подписи к постам, комментарии и биографию профиля по долгому нажатию.",
      fHdAvatarT: "HD Profile Picture",
      fHdAvatarD: "Открывает аватарку профиля в полном HD по долгому нажатию с кнопкой сохранения в Downloads/Romagram.",
      fExactDatesT: "Exact Post Dates",
      fExactDatesD: "Показывает точную дату и время публикации вместо относительного времени.",
      fDownloadT: "Загрузка в одно касание",
      fDownloadD: "Добавляет пункт «Скачать» в меню постов, Reels и историй. Сохраняет файлы через MediaStore в Downloads/Romagram.",
      fFeedQualityT: "Качество постов в ленте",
      fFeedQualityD: "Выбор Auto (без изменений), 480p (экономия трафика), 720p (баланс) или 1080p (высокое качество).",
      fNoAutoplayT: "Disable Video Autoplay",
      fNoAutoplayD: "Отключает автозапуск видео и Reels в ленте при прокрутке для экономии батареи и трафика.",
      fHighRefreshT: "Lock High Refresh Rate",
      fHighRefreshD: "Блокирует понижение герцовки экрана через Surface.setFrameRate при воспроизведении видео, сохраняя плавные 90 или 120 Гц.",
      fSmoothScrollT: "Smooth Scroll",
      fSmoothScrollD: "Откладывает автозапуск видео при быстром скролле, ограничивает бесконечные анимации Lottie и фильтрует ленту без лишних пауз GC.",
      fUploadT: "High Quality Upload",
      fUploadD: "Поднимает битрейт перекодирования видео на телефоне с 9 до 12 Мбит/с. Серверы Instagram всё равно могут сжать итоговый ролик.",
      fBgSaverT: "Background Saver",
      fBgSaverD: "Отключает 16 фоновых ресиверов и сервисов предзагрузки, обучения ML и дампов, безопасно блокирует планирование 8 фоновых JobService и активнее освобождает память в фоне.",
      fFbnsT: "Disable FBNS and MQTT",
      fFbnsD: "Опционально для устройств с Google Play и FCM. Останавливает фоновые процессы :fbns и :mqtt для экономии оперативной памяти.",
      fNativeT: "Нативный патч байткода",
      fNativeD: "Встраивается прямо в DEX-код Instagram без root и без LSPatch. Сохраняет полный профиль ART 33/33 вместе с кодом Romagram, включает Diagnostics и просмотр MobileConfig.",
      buildsTitle: "Выбор сборки",
      buildsSub: "Оба APK содержат одинаковые функции Romagram для 64-битного Android (arm64-v8a) и работают без root.",
      buildFullTag: "Вместо Instagram",
      buildFullDesc: "Пакет com.instagram.android: системные ссылки и меню «Поделиться» работают как в оригинальном клиенте.",
      bf1: "Перед первой установкой один раз удали обычный Instagram",
      bf2: "Обновляй поверх без выхода из аккаунта",
      bf3: "Подписана ключом Romagram Release",
      buildCloneTag: "Рядом с оригиналом",
      buildCloneDesc: "Пакет com.romagram.clone с названием Romagram Clone для параллельной установки с официальным приложением.",
      bc1: "Не нужно удалять обычный Instagram",
      bc2: "Отдельная иконка, память и вход в аккаунт",
      bc3: "Удобно для теста с запасным аккаунтом",
      installTitle: "Установка",
      step1Title: "Скачай APK",
      step1Text: "Бери Full для замены Instagram или Clone, чтобы держать оба приложения рядом.",
      step1FullLink: "romagram-full-{version}.apk",
      step1CloneLink: "romagram-clone-{version}.apk",
      step2Title: "Установи аккуратно",
      step2Text: "Если Romagram уже стоит, просто поставь новый APK поверх, чтобы не потерять вход. Для перехода с обычного Instagram на Full удали сток один раз.",
      step3Title: "Настрой внутри",
      step3Text: "Войди в аккаунт и открой «Настройки и действия», затем Romagram. После смены переключателей или качества ленты окно перезапустится само.",
      faqTitle: "Частые вопросы",
      faqSub: "Короткие ответы про совместимость, выбор сборки и известные ограничения.",
      faq1Q: "Нужен ли root?",
      faq1A: "Нет. Обе сборки ставятся как обычные Android APK на устройства arm64-v8a.",
      faq2Q: "Какая версия Instagram внутри?",
      faq2A: "Instagram 459.1.0.56.68 для arm64-v8a. Отключи автообновление в магазине, чтобы Full-сборка не перезаписалась.",
      faq3Q: "Что выбрать: Full или Clone?",
      faq3A: "Clone подходит, если хочешь оставить официальный Instagram или проверить мод на запасном аккаунте. Full подойдёт как единственный клиент.",
      faq4Q: "Скачивание всегда сохраняет файл напрямую?",
      faq4A: "Посты, карусели, Reels и фото из историй обычно сохраняются сразу в Downloads/Romagram. Для старого видео из кэша историй иногда открывается список недавних медиа.",
      faq5Q: "Почему Android предупреждает о неизвестном разработчике?",
      faq5A: "Сборки Romagram самоподписаны и распространяются вне Google Play. Перед установкой проверь контрольную сумму SHA-256 на странице релизов GitHub.",
      disclaimerTitle: "Дисклеймер",
      disc1: "Независимый самоподписанный проект, не связанный с Meta Platforms, Inc., Instagram или Google. Предупреждение Android о неизвестном разработчике нормально при установке.",
      disc2: "romagram-full-{version}.apk и romagram-clone-{version}.apk являются пропатченными сборками «как есть» без гарантий. Изменение Instagram может нарушать Условия использования и привести к блокировке аккаунта, поэтому лучше заходить с запасного.",
      footerProject: "Ссылки проекта",
      footerGithub: "GitHub",
      footerReleases: "Релизы",
      footerLicense: "Лицензия"
    }
  };

  function normalizeLang(value) {
    return value && String(value).toLowerCase().indexOf("ru") === 0 ? "ru" : "en";
  }

  function initialLang() {
    try {
      var params = new URLSearchParams(window.location.search);
      var query = params.get("lang");
      if (query === "ru" || query === "en") {
        return query;
      }
    } catch (e) {
      // Ignore environments without URLSearchParams.
    }
    try {
      var saved = window.localStorage ? localStorage.getItem(STORAGE_KEY) : null;
      if (saved === "ru" || saved === "en") {
        return saved;
      }
    } catch (e) {
      // Ignore storage access errors.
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
  var currentVersion = document.documentElement.getAttribute("data-version") || "0.3.7";

  function formatTemplate(text) {
    return String(text).replace(/\{version\}/g, currentVersion);
  }

  function translation(key) {
    var dict = translations[currentLang] || translations.en;
    var raw = Object.prototype.hasOwnProperty.call(dict, key) ? dict[key] : key;
    return formatTemplate(raw);
  }

  function applyVersion(version) {
    var clean = String(version || "").trim().replace(/^v/i, "");
    if (!VERSION_RE.test(clean)) {
      return;
    }
    currentVersion = clean;
    document.documentElement.setAttribute("data-version", clean);

    var fullFile = "romagram-full-" + clean + ".apk";
    var cloneFile = "romagram-clone-" + clean + ".apk";
    var fullUrl = RELEASE_BASE_URL + "/v" + clean + "/" + fullFile;
    var cloneUrl = RELEASE_BASE_URL + "/v" + clean + "/" + cloneFile;

    Array.prototype.forEach.call(document.querySelectorAll('a[data-release-asset="full"]'), function (link) {
      link.setAttribute("href", fullUrl);
    });
    Array.prototype.forEach.call(document.querySelectorAll('a[data-release-asset="clone"]'), function (link) {
      link.setAttribute("href", cloneUrl);
    });
    Array.prototype.forEach.call(document.querySelectorAll('[data-release-filename="full"]'), function (node) {
      node.textContent = fullFile;
    });
    Array.prototype.forEach.call(document.querySelectorAll('[data-release-filename="clone"]'), function (node) {
      node.textContent = cloneFile;
    });
    Array.prototype.forEach.call(document.querySelectorAll("[data-version-label]"), function (node) {
      node.textContent = "v" + clean;
    });

    applyLanguage(currentLang, false);
  }

  function applyLanguage(lang, persist) {
    currentLang = normalizeLang(lang);
    var dict = translations[currentLang] || translations.en;
    var root = document.documentElement;
    root.lang = currentLang;

    if (persist) {
      try {
        if (window.localStorage) {
          localStorage.setItem(STORAGE_KEY, currentLang);
        }
      } catch (e) {
        // Ignore storage write errors.
      }
    }

    Array.prototype.forEach.call(document.querySelectorAll("[data-i18n]"), function (node) {
      var key = node.getAttribute("data-i18n");
      if (Object.prototype.hasOwnProperty.call(dict, key)) {
        node.textContent = formatTemplate(dict[key]);
      }
    });

    Array.prototype.forEach.call(document.querySelectorAll("[data-i18n-alt]"), function (node) {
      var key = node.getAttribute("data-i18n-alt");
      if (Object.prototype.hasOwnProperty.call(dict, key)) {
        node.setAttribute("alt", formatTemplate(dict[key]));
      }
    });

    Array.prototype.forEach.call(document.querySelectorAll("[data-i18n-aria-label]"), function (node) {
      var key = node.getAttribute("data-i18n-aria-label");
      if (Object.prototype.hasOwnProperty.call(dict, key)) {
        node.setAttribute("aria-label", formatTemplate(dict[key]));
      }
    });

    Array.prototype.forEach.call(document.querySelectorAll("[data-lang-btn]"), function (btn) {
      var active = btn.getAttribute("data-lang-btn") === currentLang;
      btn.setAttribute("aria-pressed", active ? "true" : "false");
    });

    var navToggle = document.querySelector("[data-nav-toggle]");
    if (navToggle) {
      var label = navToggle.querySelector(".nav-toggle-label");
      var isOpen = navToggle.getAttribute("aria-expanded") === "true";
      if (label) {
        label.textContent = translation(isOpen ? "navClose" : "navMenu");
      }
    }

    document.title = currentLang === "ru"
      ? "Romagram, открытый Android-мод для Instagram"
      : "Romagram, an open-source Android mod for Instagram";

    var meta = document.querySelector('meta[name="description"]');
    if (meta) {
      meta.setAttribute("content", currentLang === "ru"
        ? "Открытый Android-мод для Instagram без root. Убирает рекламу и аналитику, скрывает рекомендации и Meta AI, добавляет режим невидимки, загрузку медиа и экономию батареи."
        : "Open-source Android mod for Instagram without root. Blocks ads and analytics, removes suggested clutter and Meta AI, adds Ghost Mode, one-tap downloads, safety prompts, and battery optimization.");
    }

    root.classList.remove("i18n-boot");
  }

  function syncLatestRelease() {
    try {
      if (window.sessionStorage) {
        var cachedRaw = sessionStorage.getItem(RELEASE_CACHE_KEY);
        if (cachedRaw) {
          var cached = JSON.parse(cachedRaw);
          if (cached && cached.version && (Date.now() - cached.ts) < RELEASE_CACHE_TTL_MS) {
            if (cached.version !== currentVersion) {
              applyVersion(cached.version);
            }
            return;
          }
        }
      }
    } catch (e) {
      // Ignore cache read errors.
    }

    if (typeof window.fetch !== "function") {
      return;
    }

    window.fetch(LATEST_RELEASE_API, {
      headers: { "Accept": "application/vnd.github+json" }
    }).then(function (resp) {
      if (!resp || !resp.ok) {
        return null;
      }
      return resp.json();
    }).then(function (data) {
      if (!data || !data.tag_name) {
        return;
      }
      var ver = String(data.tag_name).trim().replace(/^v/i, "");
      if (!VERSION_RE.test(ver)) {
        return;
      }
      if (Array.isArray(data.assets) && data.assets.length > 0) {
        var hasFull = data.assets.some(function (a) { return a && a.name === "romagram-full-" + ver + ".apk"; });
        var hasClone = data.assets.some(function (a) { return a && a.name === "romagram-clone-" + ver + ".apk"; });
        if (!hasFull || !hasClone) {
          return;
        }
      }
      try {
        if (window.sessionStorage) {
          sessionStorage.setItem(RELEASE_CACHE_KEY, JSON.stringify({ version: ver, ts: Date.now() }));
        }
      } catch (e) {
        // Ignore storage write errors.
      }
      if (ver !== currentVersion) {
        applyVersion(ver);
      }
    }).catch(function () {
      // Keep the baked-in fallback version when offline or rate-limited.
    });
  }

  function setUpLanguage() {
    applyLanguage(currentLang, false);
    Array.prototype.forEach.call(document.querySelectorAll("[data-lang-btn]"), function (btn) {
      btn.addEventListener("click", function () {
        var target = btn.getAttribute("data-lang-btn");
        if (target) {
          applyLanguage(target, true);
        }
      });
    });
  }

  function setUpNav() {
    var toggle = document.querySelector("[data-nav-toggle]");
    var links = document.querySelector("[data-nav-links]");
    if (!toggle || !links) {
      return;
    }

    function setOpen(open, returnFocus) {
      toggle.setAttribute("aria-expanded", open ? "true" : "false");
      links.classList.toggle("is-open", open);
      var label = toggle.querySelector(".nav-toggle-label");
      if (label) {
        label.textContent = translation(open ? "navClose" : "navMenu");
      }
      if (!open && returnFocus) {
        toggle.focus();
      }
    }

    toggle.addEventListener("click", function () {
      setOpen(toggle.getAttribute("aria-expanded") !== "true", false);
    });

    Array.prototype.forEach.call(links.querySelectorAll("a[href]"), function (link) {
      link.addEventListener("click", function () {
        setOpen(false, false);
      });
    });

    document.addEventListener("click", function (event) {
      if (toggle.getAttribute("aria-expanded") !== "true") {
        return;
      }
      if (!links.contains(event.target) && !toggle.contains(event.target)) {
        setOpen(false, false);
      }
    });

    document.addEventListener("keydown", function (event) {
      if (event.key === "Escape" && toggle.getAttribute("aria-expanded") === "true") {
        setOpen(false, true);
      }
    });
  }

  function setUpShowcaseTabs() {
    var stage = document.querySelector("[data-showcase-stage]");
    var tabs = Array.prototype.slice.call(document.querySelectorAll("[data-showcase-tab]"));
    if (!stage || !tabs.length) {
      return;
    }

    function activate(tab, focusTab) {
      var target = tab.getAttribute("data-showcase-tab");
      if (!target) {
        return;
      }
      stage.setAttribute("data-showcase-stage", target);
      tabs.forEach(function (item) {
        var active = item === tab;
        item.classList.toggle("is-active", active);
        item.setAttribute("aria-selected", active ? "true" : "false");
        item.setAttribute("tabindex", active ? "0" : "-1");
      });
      if (focusTab) {
        tab.focus();
      }
    }

    tabs.forEach(function (tab, index) {
      tab.setAttribute("tabindex", tab.classList.contains("is-active") ? "0" : "-1");
      tab.addEventListener("click", function () {
        activate(tab, false);
      });
      tab.addEventListener("keydown", function (event) {
        if (event.key === "ArrowRight") {
          event.preventDefault();
          activate(tabs[(index + 1) % tabs.length], true);
        } else if (event.key === "ArrowLeft") {
          event.preventDefault();
          activate(tabs[(index - 1 + tabs.length) % tabs.length], true);
        } else if (event.key === "Home") {
          event.preventDefault();
          activate(tabs[0], true);
        } else if (event.key === "End") {
          event.preventDefault();
          activate(tabs[tabs.length - 1], true);
        }
      });
    });
  }

  function setUpFaq() {
    var items = Array.prototype.slice.call(document.querySelectorAll(".faq-list details"));
    if (!items.length) {
      return;
    }
    items.forEach(function (item) {
      item.addEventListener("toggle", function () {
        if (!item.open) {
          return;
        }
        items.forEach(function (other) {
          if (other !== item && other.open) {
            other.open = false;
          }
        });
      });
    });
  }

  function init() {
    setUpLanguage();
    setUpNav();
    setUpShowcaseTabs();
    setUpFaq();
    syncLatestRelease();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
