package dev.romagram.patcher

/**
 * Declarative anchor specification for a hooked Instagram class or method.
 * Obfuscated `LX/...;` classes carry structural anchors (strings, un-obfuscated
 * external references, integer/wide constants, field-type counts, and method
 * signatures) so [AnchorResolver] can verify or relocate every hook target
 * without relying on obfuscated class or method names.
 */
data class ClassAnchor(
    val id: String,
    val knownDescriptor: String,
    val additionalKnownDescriptors: Set<String> = emptySet(),
    val isObfuscated: Boolean = knownDescriptor.startsWith("LX/"),
    val requiredSuperclass: String? = null,
    val requiredInterfaces: Set<String> = emptySet(),
    val requiredStrings: Set<String> = emptySet(),
    val requiredExternalRefs: Set<String> = emptySet(),
    val requiredWideConsts: Set<Long> = emptySet(),
    val requiredFieldTypeCounts: Map<String, Int> = emptyMap(),
    val requiredMethodCountRange: IntRange? = null,
    val requiredFieldCountRange: IntRange? = null,
    val requiredMethods: List<MethodAnchor> = emptyList(),
)

data class MethodAnchor(
    val siteId: String,
    val knownName: String,
    val knownParams: List<String>,
    val knownReturnType: String,
    val isStatic: Boolean? = null,
    val requiredStrings: Set<String> = emptySet(),
    val requiredExternalRefs: Set<String> = emptySet(),
    val requiredWideConsts: Set<Long> = emptySet(),
    val requiredParamCount: Int = knownParams.size,
    val matchKnownNameWhenUnobfuscated: Boolean = !knownName.matches(Regex("^[A-Za-z0-9]{2,3}$")),
    val optionalOverride: Boolean = false,
    val additionalSiteIds: List<String> = emptyList(),
)

object PatchAnchors {
    private fun m(
        siteId: String,
        name: String,
        params: List<String>,
        ret: String,
        isStatic: Boolean? = null,
        strings: Set<String> = emptySet(),
        refs: Set<String> = emptySet(),
        consts: Set<Long> = emptySet(),
        matchByName: Boolean = !name.matches(Regex("^[A-Za-z0-9]{2,3}$")),
        optionalOverride: Boolean = false,
        additionalSiteIds: List<String> = emptyList(),
    ) = MethodAnchor(
        siteId = siteId,
        knownName = name,
        knownParams = params,
        knownReturnType = ret,
        isStatic = isStatic,
        requiredStrings = strings,
        requiredExternalRefs = refs,
        requiredWideConsts = consts,
        matchKnownNameWhenUnobfuscated = matchByName,
        optionalOverride = optionalOverride,
        additionalSiteIds = additionalSiteIds,
    )

    val ALL_TARGETS: List<ClassAnchor> = listOf(
        // --- Un-obfuscated Instagram / Meta framework classes ---
        ClassAnchor(
            id = "InstagramAppShell",
            knownDescriptor = "Lcom/instagram/app/InstagramAppShell;",
            requiredMethods = listOf(
                m("InstagramAppShell.onCreate", "onCreate", emptyList(), "V", false),
                m("InstagramAppShell.onTrimMemory", "onTrimMemory", listOf("I"), "V", false, matchByName = true, optionalOverride = true),
            )
        ),
        ClassAnchor(
            id = "ActionBarTitleViewSwitcher",
            knownDescriptor = "Lcom/instagram/actionbar/ActionBarTitleViewSwitcher;",
            requiredMethods = listOf(
                m("ActionBarTitleViewSwitcher.<init>", "<init>", emptyList(), "V", false, matchByName = true),
            )
        ),
        ClassAnchor(
            id = "SwipeNavigationContainer",
            knownDescriptor = "Lcom/instagram/ui/swipenavigation/container/SwipeNavigationContainer;",
            requiredMethods = listOf(
                m("SwipeNavigationContainer.onTouchEvent", "onTouchEvent", listOf("Landroid/view/MotionEvent;"), "Z", false),
                m("SwipeNavigationContainer.onInterceptTouchEvent", "onInterceptTouchEvent", listOf("Landroid/view/MotionEvent;"), "Z", false),
            )
        ),
        ClassAnchor(
            id = "IgTextView",
            knownDescriptor = "Lcom/instagram/common/ui/base/IgTextView;",
            requiredMethods = listOf(
                m("IgTextView.setText", "setText", listOf("Ljava/lang/CharSequence;", "Landroid/widget/TextView\$BufferType;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "IgSimpleImageView",
            knownDescriptor = "Lcom/instagram/common/ui/base/IgSimpleImageView;",
            requiredMethods = listOf(
                m("IgSimpleImageView.setImageResource", "setImageResource", listOf("I"), "V", false, matchByName = true, optionalOverride = true),
            )
        ),
        ClassAnchor(
            id = "IgImageView",
            knownDescriptor = "Lcom/instagram/common/ui/widget/imageview/IgImageView;",
            requiredMethods = listOf(
                m("IgImageView.setImageResource", "setImageResource", listOf("I"), "V", false, matchByName = true, optionalOverride = true),
                m("IgImageView.setUrl", "setUrl", listOf("LX/01nS;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "BrowserLiteInMainProcessIGActivity",
            knownDescriptor = "Lcom/instagram/inappbrowser/fragments/BrowserLiteInMainProcessIGActivity;",
            requiredMethods = listOf(
                m("BrowserLiteInMainProcessIGActivity.onCreate", "onCreate", listOf("Landroid/os/Bundle;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "IgAnalytics2TaskBasedUploader",
            knownDescriptor = "Lcom/instagram/analytics/analytics2/IgAnalytics2TaskBasedUploader;",
            requiredMethods = listOf(
                m("IgAnalytics2TaskBasedUploader.HxZ", "HxZ", listOf("LX/0kEg;", "LX/0cUh;", "LX/0iWZ;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "IGAnalytics2SimpleUploader",
            knownDescriptor = "Lcom/instagram/analytics/analytics2/IGAnalytics2SimpleUploader;",
            requiredMethods = listOf(
                m("IGAnalytics2SimpleUploader.HxZ", "HxZ", listOf("LX/0kEg;", "LX/0cUh;", "LX/0iWZ;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "IGTigonQuickPerformanceLogger",
            knownDescriptor = "Lcom/instagram/api/tigon/IGTigonQuickPerformanceLogger;",
            requiredMethods = listOf(
                m("IGTigonQuickPerformanceLogger.withMarkers", "withMarkers", listOf("LX/04fl;", "Lkotlin/jvm/functions/Function1;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "FFSamplingBridgeJava",
            knownDescriptor = "Lcom/facebook/falco/sampling/FFSamplingBridgeJava;",
            requiredMethods = listOf(
                m("FFSamplingBridgeJava.doUpload", "doUpload", listOf("Ljava/nio/ByteBuffer;", "Z", "Z"), "V", true),
            )
        ),
        ClassAnchor(
            id = "ProfiloClassLoadTracer",
            knownDescriptor = "Lcom/facebook/profilo/logger/api/ProfiloClassLoadTracer;",
            requiredMethods = listOf(
                m("ProfiloClassLoadTracer.setInstance", "setInstance", listOf("Lcom/facebook/profilo/logger/api/ProfiloClassLoadTracer;"), "V", true),
            )
        ),
        ClassAnchor(
            id = "SearchController",
            knownDescriptor = "Lcom/instagram/ui/widget/search/SearchController;",
            requiredMethods = listOf(
                m("SearchController.<init>", "<init>", emptyList(), "V", false, matchByName = true),
            )
        ),
        ClassAnchor(
            id = "IgdsInlineSearchBox",
            knownDescriptor = "Lcom/instagram/igds/components/search/IgdsInlineSearchBox;",
            requiredMethods = listOf(
                m("IgdsInlineSearchBox.setHint", "setHint", listOf("Ljava/lang/String;"), "V", false),
                m("IgdsInlineSearchBox.setHints", "setHints", listOf("Ljava/util/List;"), "V", false),
                m("IgdsInlineSearchBox.A07", "A07", listOf("Landroid/view/View\$OnClickListener;", "I", "I"), "V", false),
            )
        ),
        ClassAnchor(
            id = "IgTextLayoutView",
            knownDescriptor = "Lcom/instagram/ui/widget/textview/IgTextLayoutView;",
            requiredMethods = listOf(
                m("IgTextLayoutView.setTextLayout", "setTextLayout", listOf("Landroid/text/Layout;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "ReelAvatarWithBadgeView",
            knownDescriptor = "Lcom/instagram/reels/ui/views/reelavatar/view/shared/ReelAvatarWithBadgeView;",
            requiredMethods = listOf(
                m("ReelAvatarWithBadgeView.setSingleAvatarUrlAndVisibility", "setSingleAvatarUrlAndVisibility", listOf("Lcom/instagram/common/typedurl/ImageUrl;", "LX/0LFw;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "DirectThreadStoreImpl",
            knownDescriptor = "Lcom/instagram/direct/store/impl/DirectThreadStoreImpl;",
            requiredMethods = listOf(
                m("DirectThreadStoreImpl.Gtl", "Gtl", listOf("Lcom/instagram/model/direct/DirectThreadKey;", "Ljava/lang/Integer;", "Ljava/lang/String;", "Ljava/lang/String;", "Z"), "V", false),
            )
        ),
        ClassAnchor(
            id = "DirectVisualMessageViewerController",
            knownDescriptor = "Linstagram/features/direct/visual/internal/DirectVisualMessageViewerController;",
            requiredMethods = listOf(
                m("DirectVisualMessageViewerController.A09", "A09", listOf("LX/02Qa;", "LX/0mLC;", "Linstagram/features/direct/visual/internal/DirectVisualMessageViewerController;"), "V", true),
            )
        ),

        // --- Obfuscated LX/* classes matched strictly by structural anchors ---
        ClassAnchor(
            id = "SettingsScreenFragment",
            knownDescriptor = "LX/0W5Z;",
            requiredStrings = setOf("entry_point"),
            requiredExternalRefs = setOf(
                "Lcom/instagram/settings2/core/viewmodel/SettingsScreenViewModel;->A08",
            ),
            requiredFieldCountRange = 12..12,
            requiredMethodCountRange = 10..10,
            requiredMethods = listOf(
                m("X.0W5Z.onCreateView", "onCreateView", listOf("Landroid/view/LayoutInflater;", "Landroid/view/ViewGroup;", "Landroid/os/Bundle;"), "Landroid/view/View;", false, matchByName = true),
            )
        ),
        ClassAnchor(
            id = "StoriesSeenStateSerializer",
            knownDescriptor = "LX/01ga;",
            requiredStrings = setOf("PendingReelSeenState", "media/seen/?reel=%s&live_vod=0", "Failed to serialize seen state to json"),
            requiredMethods = listOf(
                m("X.01ga.A0B", "A0B", emptyList(), "Z", false),
            )
        ),
        ClassAnchor(
            id = "DirectTypingService",
            knownDescriptor = "LX/03Yu;",
            requiredStrings = setOf("IGDirectTypingStatusService", "is_typing_indicator_enabled", "indicate_activity"),
            requiredMethods = listOf(
                m("X.03Yu.A0R", "A0R", listOf("Z"), "V", false),
            )
        ),
        ClassAnchor(
            id = "DirectThreadSeenSender",
            knownDescriptor = "LX/0Arh;",
            requiredStrings = setOf("mark_thread_seen-", "direct_thread_mute_button", "toggle_thread_lock_on"),
            requiredMethods = listOf(
                m("X.0Arh.A0A", "A0A", listOf("Lcom/instagram/common/session/UserSession;", "LX/04qL;", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;"), "V", true, strings = setOf("mark_thread_seen-")),
            )
        ),
        ClassAnchor(
            id = "IgApiRequestBuilder",
            knownDescriptor = "LX/08e6;",
            requiredStrings = setOf("IGAPIRequestBuilder", "IGAPI path with encoded chars found.", "igapi_param_checker"),
            requiredMethods = listOf(
                m("X.08e6.A0O", "A0O", listOf("Ljava/lang/String;", "[Ljava/lang/Object;"), "V", false),
                m("X.08e6.A0G", "A0G", listOf("Ljava/lang/String;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "AnalyticsUrlHelper",
            knownDescriptor = "LX/06ju;",
            requiredStrings = setOf("graph.instagram.com", "logging_host", "/settings/sandbox/web/sandbox"),
            requiredFieldCountRange = 0..0,
            requiredMethods = listOf(
                m("X.06ju.A01", "A01", listOf("Ljava/lang/String;", "Z"), "Ljava/lang/String;", true),
            )
        ),
        ClassAnchor(
            id = "TelemetryEndpointBuilder",
            knownDescriptor = "LX/06jv;",
            requiredStrings = setOf("https://", "/pigeon_nest", "/logging_client_events"),
            requiredFieldCountRange = 0..0,
            requiredMethodCountRange = 1..1,
            requiredMethods = listOf(
                m("X.06jv.A00", "A00", listOf("Ljava/lang/String;", "Z"), "Ljava/lang/String;", true),
            )
        ),
        ClassAnchor(
            id = "TigonHttpRequest",
            knownDescriptor = "LX/04fl;",
            requiredStrings = setOf("https://malformed.url.invalid/", "HttpRequest_malformed_url", "{Uri: %s. RequestId: %d}"),
            requiredMethods = listOf(
                m("X.04fl.<init>", "<init>", emptyList(), "V", false, matchByName = true),
            )
        ),
        ClassAnchor(
            id = "MqttConfig",
            knownDescriptor = "LX/06BQ;",
            requiredStrings = setOf("mqtt-mini.facebook.com", "php_sandbox_host_name", "https://graph.facebook.com/logging_client_events"),
            requiredMethods = listOf(
                m("X.06BQ.<init>", "<init>", emptyList(), "V", false, matchByName = true),
            )
        ),
        ClassAnchor(
            id = "DebugPingRunnable",
            knownDescriptor = "LX/00Zl;",
            requiredInterfaces = setOf("Ljava/lang/Runnable;"),
            requiredStrings = setOf("user_id=0&report_type=debug_ping&debug_ping_ver=", "https://b-www.facebook.com/mobile/extra_data_collector/"),
            requiredMethods = listOf(
                m("X.00Zl.run", "run", emptyList(), "V", false),
            )
        ),
        ClassAnchor(
            id = "AppStartupPingThread",
            knownDescriptor = "LX/0LAb;",
            requiredSuperclass = "Ljava/lang/Thread;",
            requiredStrings = setOf("user_id=0&report_type=appstartup&app_id=", "https://b-www.facebook.com/mobile/extra_data_collector/"),
            requiredMethods = listOf(
                m("X.0LAb.run", "run", emptyList(), "V", false),
            )
        ),
        ClassAnchor(
            id = "HqUploadFlag",
            knownDescriptor = "LX/0BW4;",
            requiredStrings = setOf("high_quality_media_upload"),
            requiredFieldCountRange = 0..0,
            requiredMethodCountRange = 1..1,
            requiredMethods = listOf(
                m("X.0BW4.A00", "A00", listOf("LX/02od;"), "Z", true),
            )
        ),
        ClassAnchor(
            id = "UploadBitrateCalculator",
            knownDescriptor = "LX/0gNr;",
            requiredStrings = setOf("ig_media_transcode_param", "download_bw_reading_err", "direct_ephemeral"),
            requiredMethods = listOf(
                m("X.0gNr.A07", "A07", listOf("LX/0fde;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "TigonResponseDispatcher",
            knownDescriptor = "LX/04ol;",
            requiredStrings = setOf("RequestCallbackDispatcher.interceptors", "RequestCallbackDispatcher.callback", "Invalid State %s with exception %s"),
            requiredMethods = listOf(
                m("X.04ol.A08", "A08", listOf("LX/04fl;", "Ljava/io/IOException;"), "V", false),
                m("X.04ol.A09", "A09", listOf("LX/04fl;", "Ljava/nio/ByteBuffer;"), "V", false),
                m("X.04ol.A03", "A03", listOf("LX/04fl;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "MediaMenuCreator",
            knownDescriptor = "LX/0nel;",
            requiredStrings = setOf("MediaOptionsOverflowMenuCreator", "feed_action_sheet", "system_share_sheet"),
            requiredMethods = listOf(
                m("X.0nel.A00", "A00", listOf("LX/001J;", "Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;", "LX/0nel;", "LX/0e5k;", "Ljava/lang/CharSequence;", "Ljava/util/ArrayList;", "Z"), "V", true),
            )
        ),
        ClassAnchor(
            id = "MediaMenuWhitelist",
            knownDescriptor = "LX/0nBz;",
            requiredExternalRefs = setOf(
                "Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;.SHOW_PROFILE_MENTION",
                "Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;.COMMUNITY_NOTE_COMPOSER_INTERSTITIAL",
                "Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;.ADD_TAGGED_POST_TO_MAIN_GRID",
            ),
            requiredFieldCountRange = 0..0,
            requiredMethods = listOf(
                m("X.0nBz.A01", "A01", listOf("Z"), "Ljava/util/List;", true),
            )
        ),
        ClassAnchor(
            id = "MediaMenuClickHelper",
            knownDescriptor = "LX/0nqg;",
            requiredStrings = setOf("profile_grid_edit_post_clicked", "com.instagram.feed.suggested_comments.debug_tool_bottomsheet", "feed_contextual_self_profile_more_menu"),
            requiredMethods = listOf(
                m("X.0nqg.A09", "A09", listOf("Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "ReelsActionSheet",
            knownDescriptor = "LX/0Bly;",
            requiredStrings = setOf("GizmoOwnerOverflowBottomSheet", "mimicry_kit_eligible", "InternalToolsProbe"),
            requiredMethods = listOf(
                m("X.0Bly.A0L", "A0L", listOf("Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;", "LX/0eWP;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "ClipsMoreOptionsHelper",
            knownDescriptor = "LX/0Bmj;",
            requiredStrings = setOf("ClipsOrganicMoreOptionsHelper", "Unsupported click action for Clips Viewer Overflow menu.", "opt_in_auto_graduate"),
            requiredMethods = listOf(
                m("X.0Bmj.A0k", "A0k", listOf("LX/0mLI;", "LX/0Nzf;", "Ljava/util/List;"), "V", false),
                m("X.0Bmj.A0h", "A0h", listOf("Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;", "LX/0nYc;", "LX/0a8q;"), "V", false),
                m("X.0Bmj.A0c", "A0c", listOf("Landroid/content/Context;", "Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;", "LX/0mLI;", "LX/0Nzf;", "Ljava/lang/Integer;", "Ljava/lang/String;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "MimicryBottomSheetFragment",
            knownDescriptor = "LX/0R5p;",
            requiredStrings = setOf("stories_mimicry_menu_bottom_sheet"),
            requiredMethods = listOf(
                m("X.0R5p.onViewCreated", "onViewCreated", listOf("Landroid/view/View;", "Landroid/os/Bundle;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "MimicryBottomSheetAdapter",
            knownDescriptor = "LX/0HUf;",
            requiredWideConsts = setOf(2131628070L, 2131437568L, 2131437569L, 2131437567L),
            requiredFieldCountRange = 5..5,
            requiredMethodCountRange = 4..4,
            requiredMethods = listOf(
                m("X.0HUf.A0c", "A0c", listOf("LX/08Cg;", "I"), "V", false),
            )
        ),
        ClassAnchor(
            id = "MediaModel",
            knownDescriptor = "LX/06ym;",
            requiredStrings = setOf("XDTMediaDict", "Media#updateFields", "ERROR_IMAGE_VERSIONS2_CONTENT_ID_MISMATCH"),
            requiredMethods = listOf(
                m("X.06ym.A00", "A00", listOf("LX/06ym;", "I"), "Ljava/lang/Object;", true),
            )
        ),
        ClassAnchor(
            id = "MediaDictData",
            knownDescriptor = "LX/09am;",
            requiredStrings = setOf("collab_follow_button_info", "collection_canvas_template", "combined_view_count"),
            requiredMethods = listOf(
                m("X.09am.A00", "A00", listOf("LX/09am;", "I"), "Ljava/lang/Object;", true),
            )
        ),
        ClassAnchor(
            id = "CarouselStartHelper",
            knownDescriptor = "LX/01u0;",
            requiredStrings = setOf("Media#CarouselIndex"),
            requiredFieldCountRange = 1..1,
            requiredMethods = listOf(
                m("X.01u0.A0f", "A0f", listOf("LX/06j7;", "I"), "Ljava/lang/String;", false),
            )
        ),
        ClassAnchor(
            id = "AnalyticsEventLogger",
            knownDescriptor = "LX/06ot;",
            requiredStrings = setOf("%.3f"),
            requiredWideConsts = setOf(4652007308841189376L),
            requiredFieldTypeCounts = mapOf("Ljava/lang/String;" to 1, "Z" to 1),
            requiredFieldCountRange = 7..7,
            requiredMethodCountRange = 9..9,
            requiredMethods = listOf(
                m("X.06ot.EIz", "EIz", listOf("LX/02vt;"), "Z", false),
                m("X.06ot.Gw9", "Gw9", listOf("LX/02vt;"), "V", false),
                m("X.06ot.Gxg", "Gxg", listOf("LX/02vt;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "AnalyticsRequestBuilder",
            knownDescriptor = "LX/08e1;",
            requiredStrings = setOf("use_gzip_to_upload", "ffdb_token", "x-fb-exp-tag"),
            requiredMethods = listOf(
                m("X.08e1.A02", "A02", listOf("LX/0iWZ;", "I", "I"), "LX/03lX;", false),
            )
        ),
        ClassAnchor(
            id = "SigningInfoWrapper",
            knownDescriptor = "LX/07yx;",
            requiredExternalRefs = setOf(
                "Landroid/content/pm/PackageInfo;.signingInfo",
                "Landroid/content/pm/SigningInfo;->getApkContentsSigners",
                "Landroid/content/pm/SigningInfo;->getSigningCertificateHistory",
            ),
            requiredMethodCountRange = 2..2,
            requiredMethods = listOf(
                m("X.07yx.A00", "A00", emptyList(), "LX/021A;", false),
            )
        ),
        ClassAnchor(
            id = "FbnsPushRegistrar",
            knownDescriptor = "LX/01x5;",
            requiredStrings = setOf("FbnsPushRegistrarOnAppForegrounded", "com.facebook.rti.fbns.intent.UNREGISTER", "push_reg_sub_type"),
            requiredMethods = listOf(
                m("X.01x5.A03", "A03", emptyList(), "V", false),
                m("X.01x5.E9X", "E9X", listOf("LX/05dh;", "Ljava/lang/String;", "Z"), "V", false),
                m("X.01x5.GpE", "GpE", listOf("LX/0Lif;", "Ljava/lang/Integer;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "FbnsInitHelper",
            knownDescriptor = "LX/01xZ;",
            requiredStrings = setOf("com.facebook.rti.pushv2.inapp.InappFbnsService", "Orca.START"),
            requiredFieldCountRange = 3..3,
            requiredMethodCountRange = 2..2,
            requiredMethods = listOf(
                m("X.01xZ.A00", "A00", listOf("Ljava/lang/String;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "FbnsComponentEnableHelper",
            knownDescriptor = "LX/025z;",
            requiredStrings = setOf("mqtt-gw.pushnotifs.com", "EXPLICIT_DELIVERY_ACK", "DELIVERY_RETRY_INTERVAL"),
            requiredMethods = listOf(
                m("X.025z.A04", "A04", listOf("Landroid/content/Context;", "Ljava/lang/String;", "Z"), "V", true),
            )
        ),
        ClassAnchor(
            id = "AppComponentEnableHelper",
            knownDescriptor = "LX/08n2;",
            requiredStrings = setOf("com.facebook.gizmo_debug", "madewithpocket.com", "com.android.vending"),
            requiredMethods = listOf(
                m("X.08n2.A0L", "A0L", listOf("Landroid/content/Context;", "Ljava/lang/String;", "Z"), "V", true),
            )
        ),
        ClassAnchor(
            id = "DirectCallStarter",
            knownDescriptor = "LX/02s6;",
            requiredStrings = setOf("DirectFragment.RTC_CALL_SOURCE", "DirectFragment.DIRECT_FRAGMENT_COWATCH_ARGUMENTS", "direct_thread_video_call_xma_start_call_confirmation_count"),
            requiredMethods = listOf(
                m("X.02s6.A02", "A02", listOf("LX/09TM;", "LX/0T9g;", "Lcom/instagram/model/rtc/cowatch/RtcStartCoWatchPlaybackArguments;", "Z"), "V", false),
            )
        ),
        ClassAnchor(
            id = "FeedDoubleTapLikeHandler",
            knownDescriptor = "LX/00N4;",
            requiredStrings = setOf("feed_ad_t2d_001_test", "commerce_page_feed_of_ads", "Error setting 2x playback speed"),
            requiredMethods = listOf(
                m("X.00N4.A08", "A08", listOf("Landroid/view/View;", "LX/06ym;", "LX/0LOd;", "LX/05vE;", "I"), "V", false),
            )
        ),
        ClassAnchor(
            id = "FeedUfiLikeHandler",
            knownDescriptor = "LX/01Ql;",
            requiredStrings = setOf("like_from_ufi", "ufi_like_clicked", "like_media"),
            requiredMethods = listOf(
                m("X.01Ql.Ffz", "Ffz", listOf("LX/06ym;", "LX/05vE;", "Ljava/lang/String;", "Lkotlin/jvm/functions/Function0;", "I"), "V", false),
            )
        ),
        ClassAnchor(
            id = "DirectSearchModel",
            knownDescriptor = "LX/07BT;",
            requiredFieldTypeCounts = mapOf("I" to 2, "J" to 1, "Ljava/lang/Integer;" to 1, "Ljava/util/List;" to 1, "Z" to 6),
            requiredFieldCountRange = 13..13,
            requiredMethodCountRange = 2..2,
            requiredMethods = listOf(
                m("X.07BT.<init>", "<init>", listOf("LX/07BR;"), "V", false, matchByName = true),
            )
        ),
        ClassAnchor(
            id = "DirectSearchComposeAlt",
            knownDescriptor = "LX/0OGD;",
            requiredStrings = setOf("search_row"),
            requiredExternalRefs = setOf("Landroidx/compose/runtime/EffectsKt;->A05"),
            requiredWideConsts = setOf(-1332998706L, -61136037L, -535498396L),
            requiredMethods = listOf(
                m("X.0OGD.A04", "A04", listOf("LX/1nbA;", "LX/070a;", "LX/06Tn;", "LX/0AGr;", "LX/0I7S;", "I", "I"), "V", true),
            )
        ),
        ClassAnchor(
            id = "DirectMutationDispatcher",
            knownDescriptor = "LX/05kt;",
            requiredStrings = setOf("dmm_head_at_first_check", "direct_mutation_send_retry_failure", "retryAfterFailure.deferredNcc"),
            requiredMethods = listOf(
                m("X.05kt.A0H", "A0H", listOf("LX/02Y1;"), "Z", false),
            )
        ),
        ClassAnchor(
            id = "LivePreviewSeenState",
            knownDescriptor = "LX/0Rja;",
            requiredStrings = setOf("FeedLivePreviewWriteSeenState", "xig_ig_live_write_seen_state"),
            requiredMethods = listOf(
                m("X.0Rja.A00", "A00", listOf("Lcom/instagram/common/session/UserSession;", "LX/0Rja;", "Ljava/lang/String;", "LX/0KCm;"), "Ljava/lang/Object;", true),
            )
        ),
        ClassAnchor(
            id = "IgDgwPresenceClient",
            knownDescriptor = "LX/07fp;",
            requiredStrings = setOf("IgPresenceDgwManagerThread", ", presence_status:", ", user_ids_count: "),
            requiredMethods = listOf(
                m("X.07fp.A04", "A04", listOf("LX/07ep;"), "V", false),
            )
        ),
        ClassAnchor(
            id = "FeedVideoAutoplayController",
            knownDescriptor = "LX/03kU;",
            requiredStrings = setOf("FeedVideoModule", "FeedVideo.resetFeedPreview", "FeedVideo.stopVideoPlayer"),
            requiredMethods = listOf(
                m("X.03kU.A0K", "A0K", emptyList(), "V", false),
                m("X.03kU.A0A", "A0A", listOf("LX/03kU;", "LX/05jM;"), "V", true),
            )
        ),
        ClassAnchor(
            id = "TimestampFormatter",
            knownDescriptor = "LX/03ea;",
            requiredStrings = setOf("%d:%02d", "%d:%02d:%02d", "MMMM d"),
            requiredFieldCountRange = 1..1,
            requiredMethods = listOf(
                m("X.03ea.A0A", "A0A", listOf("Landroid/content/res/Resources;", "LX/07kT;", "LX/03ea;", "Ljava/lang/Integer;", "D", "D", "Z", "Z", "Z", "Z"), "Ljava/lang/String;", true),
            )
        ),
        ClassAnchor(
            id = "DirectVisualMedia",
            knownDescriptor = "LX/01ZB;",
            requiredExternalRefs = setOf("Lcom/instagram/reels/interactive/Interactive;.A1R"),
            requiredFieldTypeCounts = mapOf("I" to 1, "Ljava/lang/Long;" to 3, "Ljava/lang/String;" to 2, "Ljava/util/List;" to 1, "Ljava/util/Set;" to 1),
            requiredFieldCountRange = 13..13,
            requiredMethodCountRange = 3..3,
            requiredMethods = listOf(
                m("X.01ZB.A01", "A01", emptyList(), "Z", false),
            )
        ),
        ClassAnchor(
            id = "DirectMessage",
            knownDescriptor = "LX/02Qa;",
            requiredStrings = setOf("DirectMessage.createPendingMessage", "DirectMessage.updateIsMessageEmoji", "DirectMessage.updateShouldShowHFI"),
            requiredMethods = listOf(
                m("X.02Qa.A0u", "A0u", emptyList(), "Ljava/lang/String;", false),
            )
        ),
        ClassAnchor(
            id = "VideoFrameReleaseHelperApi30",
            knownDescriptor = "LX/0GbJ;",
            additionalKnownDescriptors = setOf("LX/0HkN;"),
            requiredSuperclass = "Ljava/lang/Object;",
            requiredStrings = setOf("VideoFrameReleaseHelper", "Failed to call Surface.setFrameRate"),
            requiredExternalRefs = setOf("Landroid/view/Surface;->setFrameRate"),
            requiredMethodCountRange = 1..1,
            requiredMethods = listOf(
                m("X.0GbJ.A00", "A00", listOf("Landroid/view/Surface;", "F"), "V", true, additionalSiteIds = listOf("X.0HkN.A00")),
            )
        ),
        ClassAnchor(
            id = "FeedVideoScrollVelocityGate",
            knownDescriptor = "LX/06eO;",
            requiredSuperclass = "Ljava/lang/Object;",
            requiredStrings = setOf("param at index = "),
            requiredExternalRefs = setOf("Ljava/lang/Math;->abs"),
            requiredWideConsts = setOf(7000L),
            requiredFieldCountRange = 1..1,
            requiredMethods = listOf(
                m("X.06eO.A02", "A02", listOf("LX/0afv;", "LX/03kF;", "J", "Z", "Z"), "Z", true),
            )
        ),
        ClassAnchor(
            id = "LottieAnimationView",
            knownDescriptor = "Lcom/airbnb/lottie/LottieAnimationView;",
            requiredMethods = listOf(
                m("LottieAnimationView.setRepeatCount", "setRepeatCount", listOf("I"), "V", false),
            )
        ),
        ClassAnchor(
            id = "JobSchedulerCompat",
            knownDescriptor = "LX/06h4;",
            requiredStrings = setOf("jobscheduler"),
            requiredExternalRefs = setOf(
                "Landroid/app/job/JobScheduler;->getPendingJob",
                "Landroid/app/job/JobInfo\$Builder;-><init>",
                "Landroid/app/job/JobScheduler;->schedule"
            ),
            requiredFieldTypeCounts = mapOf("Landroid/content/Context;" to 1, "Z" to 1),
            requiredMethods = listOf(
                m(
                    "X.06h4.A04",
                    "A04",
                    listOf("LX/06OU;", "Ljava/lang/Class;"),
                    "V",
                    false,
                    refs = setOf("Landroid/app/job/JobScheduler;->schedule")
                ),
            )
        ),
    )

    val ALL_CLASSES: Set<String> = ALL_TARGETS.flatMapTo(LinkedHashSet()) {
        listOf(it.knownDescriptor) + it.additionalKnownDescriptors
    }
    val ALL_SITE_IDS: Set<String> = ALL_TARGETS.flatMapTo(LinkedHashSet()) { anchor ->
        anchor.requiredMethods.flatMap { listOf(it.siteId) + it.additionalSiteIds }
    }
}
