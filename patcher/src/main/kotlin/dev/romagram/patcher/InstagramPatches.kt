package dev.romagram.patcher

import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MethodImplementationBuilder
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction12x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction31i
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableStringReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableTypeReference
import dev.romagram.patcher.DexPatchPrimitives.PREFS_CLASS
import dev.romagram.patcher.DexPatchPrimitives.RUNTIME_CLASS
import dev.romagram.patcher.DexPatchPrimitives.addOrWrapSetImageResource
import dev.romagram.patcher.DexPatchPrimitives.fieldRef
import dev.romagram.patcher.DexPatchPrimitives.injectBeforeConstructorReturn
import dev.romagram.patcher.DexPatchPrimitives.invokeOriginalOpcode
import dev.romagram.patcher.DexPatchPrimitives.methodKey
import dev.romagram.patcher.DexPatchPrimitives.methodRef
import dev.romagram.patcher.DexPatchPrimitives.renameAndStub
import dev.romagram.patcher.DexPatchPrimitives.replaceMethods

/**
 * Applies all verified Romagram bytecode patches for Instagram 459.1.0.56.68
 * (versionCode 386514807). Tracks every patch site and fails loudly if any
 * expected class or method signature is missing.
 */
class InstagramPatches {
    private val appliedSites = LinkedHashSet<String>()

    val targetClasses: Set<String> = setOf(
        "Lcom/instagram/app/InstagramAppShell;",
        "Lcom/instagram/actionbar/ActionBarTitleViewSwitcher;",
        "Lcom/instagram/ui/swipenavigation/container/SwipeNavigationContainer;",
        "Lcom/instagram/common/ui/base/IgTextView;",
        "Lcom/instagram/common/ui/base/IgSimpleImageView;",
        "Lcom/instagram/common/ui/widget/imageview/IgImageView;",
        "Lcom/instagram/inappbrowser/fragments/BrowserLiteInMainProcessIGActivity;",
        "LX/0W5Z;",
        "LX/01ga;",
        "LX/03Yu;",
        "LX/0Arh;",
        "LX/08e6;",
        "LX/06ju;",
        "LX/06jv;",
        "LX/04fl;",
        "LX/06BQ;",
        "LX/00Zl;",
        "LX/0LAb;",
        "LX/0BW4;",
        "LX/0gNr;",
        "LX/04ol;",
        "LX/0nel;",
        "LX/0nBz;",
        "LX/0nqg;",
        "LX/0Bly;",
        "LX/0Bmj;",
        "LX/0R5p;",
        "LX/0HUf;",
        "LX/06ym;",
        "LX/09am;",
        "LX/01u0;",
        "Lcom/instagram/analytics/analytics2/IgAnalytics2TaskBasedUploader;",
        "Lcom/instagram/analytics/analytics2/IGAnalytics2SimpleUploader;",
        "Lcom/instagram/api/tigon/IGTigonQuickPerformanceLogger;",
        "LX/06ot;",
        "LX/08e1;",
        "LX/07yx;",
        "Lcom/facebook/falco/sampling/FFSamplingBridgeJava;",
        "LX/01x5;",
        "LX/01xZ;",
        "LX/025z;",
        "LX/08n2;",
        "Lcom/facebook/profilo/logger/api/ProfiloClassLoadTracer;",
        "Lcom/instagram/ui/widget/search/SearchController;",
        "Lcom/instagram/igds/components/search/IgdsInlineSearchBox;",
        "LX/02s6;",
        "LX/00N4;",
        "LX/01Ql;",
        "LX/07BT;",
        "LX/0OGD;",
        "LX/05kt;",
        "LX/0Rja;",
        "LX/07fp;",
        "Lcom/instagram/ui/widget/textview/IgTextLayoutView;",
        "Lcom/instagram/reels/ui/views/reelavatar/view/shared/ReelAvatarWithBadgeView;",
        "LX/03kU;",
        "LX/03ea;",
        "Lcom/instagram/direct/store/impl/DirectThreadStoreImpl;",
        "LX/01ZB;",
        "LX/02Qa;",
        "Linstagram/features/direct/visual/internal/DirectVisualMessageViewerController;",
        "LX/0GbJ;",
        "LX/0HkN;",
        "LX/06eO;",
        "Lcom/airbnb/lottie/LottieAnimationView;",
        "LX/06h4;",
    )

    val expectedSites: Set<String> = setOf(
        "InstagramAppShell.onCreate",
        "InstagramAppShell.onTrimMemory",
        "ActionBarTitleViewSwitcher.<init>",
        "X.0W5Z.onCreateView",
        "SwipeNavigationContainer.onTouchEvent",
        "SwipeNavigationContainer.onInterceptTouchEvent",
        "BrowserLiteInMainProcessIGActivity.onCreate",
        "IgTextView.setText",
        "IgSimpleImageView.setImageResource",
        "IgImageView.setImageResource",
        "X.01ga.A0B",
        "X.03Yu.A0R",
        "X.0Arh.A0A",
        "X.08e6.A0O",
        "X.06ju.A01",
        "X.06jv.A00",
        "X.04fl.<init>",
        "X.06BQ.<init>",
        "X.00Zl.run",
        "X.0LAb.run",
        "X.0BW4.A00",
        "X.0gNr.A07",
        "X.04ol.A08",
        "X.04ol.A09",
        "X.04ol.A03",
        "X.0nel.A00",
        "X.0nBz.A01",
        "X.0nqg.A09",
        "X.0Bly.A0L",
        "X.0Bmj.A0k",
        "X.0Bmj.A0h",
        "X.0Bmj.A0c",
        "X.0R5p.onViewCreated",
        "X.0HUf.A0c",
        "X.06ym.A00",
        "X.09am.A00",
        "X.01u0.A0f",
        "IgAnalytics2TaskBasedUploader.HxZ",
        "IGAnalytics2SimpleUploader.HxZ",
        "IGTigonQuickPerformanceLogger.withMarkers",
        "X.06ot.EIz",
        "X.06ot.Gw9",
        "X.06ot.Gxg",
        "X.08e1.A02",
        "X.07yx.A00",
        "FFSamplingBridgeJava.doUpload",
        "X.01x5.A03",
        "X.01x5.E9X",
        "X.01x5.GpE",
        "X.01xZ.A00",
        "X.025z.A04",
        "X.08n2.A0L",
        "ProfiloClassLoadTracer.setInstance",
        "SearchController.<init>",
        "IgdsInlineSearchBox.setHint",
        "IgdsInlineSearchBox.setHints",
        "IgdsInlineSearchBox.A07",
        "X.02s6.A02",
        "X.00N4.A08",
        "X.01Ql.Ffz",
        "X.07BT.<init>",
        "X.0OGD.A04",
        "X.05kt.A0H",
        "X.08e6.A0G",
        "X.0Rja.A00",
        "X.07fp.A04",
        "IgTextLayoutView.setTextLayout",
        "ReelAvatarWithBadgeView.setSingleAvatarUrlAndVisibility",
        "IgImageView.setUrl",
        "X.03kU.A0K",
        "X.03kU.A0A",
        "X.03ea.A0A",
        "DirectThreadStoreImpl.Gtl",
        "X.01ZB.A01",
        "X.02Qa.A0u",
        "DirectVisualMessageViewerController.A09",
        "X.0GbJ.A00",
        "X.0HkN.A00",
        "X.06eO.A02",
        "LottieAnimationView.setRepeatCount",
        "X.06h4.A04",
    )

    fun appliedCount(): Int = appliedSites.size

    fun verifyAllApplied() {
        val missing = expectedSites - appliedSites
        if (missing.isNotEmpty()) {
            throw IllegalStateException("Missing ${missing.size} patch site(s): ${missing.sorted()}")
        }
    }

    fun patchClass(cls: ClassDef): ClassDef {
        if (cls.type !in targetClasses) return cls
        return when (cls.type) {
            "Lcom/instagram/app/InstagramAppShell;" -> patchAppShell(cls)
            "Lcom/instagram/actionbar/ActionBarTitleViewSwitcher;" -> patchActionBar(cls)
            "LX/0W5Z;" -> patchSettingsFragment(cls)
            "Lcom/instagram/ui/swipenavigation/container/SwipeNavigationContainer;" -> patchSwipeNav(cls)
            "Lcom/instagram/inappbrowser/fragments/BrowserLiteInMainProcessIGActivity;" -> patchBrowserLite(cls)
            "Lcom/instagram/common/ui/base/IgTextView;" -> patchIgTextView(cls)
            "Lcom/instagram/common/ui/base/IgSimpleImageView;" -> {
                appliedSites += "IgSimpleImageView.setImageResource"
                addOrWrapSetImageResource(cls)
            }
            "Lcom/instagram/common/ui/widget/imageview/IgImageView;" -> patchIgImageView(cls)
            "Lcom/instagram/ui/widget/textview/IgTextLayoutView;" -> patchIgTextLayoutView(cls)
            "Lcom/instagram/reels/ui/views/reelavatar/view/shared/ReelAvatarWithBadgeView;" -> patchReelAvatarView(cls)
            "LX/03kU;" -> patchFeedVideoAutoplay(cls)
            "LX/03ea;" -> patchExactTimestamp(cls)
            "Lcom/instagram/direct/store/impl/DirectThreadStoreImpl;" -> patchDirectAntiDelete(cls)
            "LX/01ZB;" -> patchDirectViewOnceExpired(cls)
            "LX/02Qa;" -> patchDirectViewOnceMode(cls)
            "Linstagram/features/direct/visual/internal/DirectVisualMessageViewerController;" -> patchDirectVisualViewer(cls)
            "LX/0GbJ;" -> patchSurfaceFrameRate(cls, "X.0GbJ.A00")
            "LX/0HkN;" -> patchSurfaceFrameRate(cls, "X.0HkN.A00")
            "LX/06eO;" -> patchScrollAutoplayVelocity(cls)
            "Lcom/airbnb/lottie/LottieAnimationView;" -> patchLottieRepeatCount(cls)
            "LX/06h4;" -> patchJobScheduler(cls)
            "LX/01ga;" -> patchGhostStories(cls)
            "LX/03Yu;" -> patchGhostTyping(cls)
            "LX/0Arh;" -> patchGhostDirect(cls)
            "LX/08e6;" -> patchRequestPathFilter(cls)
            "LX/06ju;" -> patchAnalyticsUrl(cls, "A01", "analytics-url", "X.06ju.A01")
            "LX/06jv;" -> patchAnalyticsUrl(cls, "A00", "telemetry-host", "X.06jv.A00")
            "LX/04fl;" -> patchTigonRequestInit(cls)
            "LX/06BQ;" -> patchMqttConfigInit(cls)
            "LX/00Zl;" -> patchEarlyPing(cls, "debug_ping", "X.00Zl.run")
            "LX/0LAb;" -> patchEarlyPing(cls, "appstartup_ping", "X.0LAb.run")
            "LX/0BW4;" -> patchHqUploadFlag(cls)
            "LX/0gNr;" -> patchUploadBitrate(cls)
            "LX/04ol;" -> patchTigonResponse(cls)
            "LX/0nel;" -> patchMediaMenuCreator(cls)
            "LX/0nBz;" -> patchMediaMenuWhitelist(cls)
            "LX/0nqg;" -> patchMediaMenuClick(cls)
            "LX/0Bly;" -> patchReelsActionSheet(cls)
            "LX/0Bmj;" -> patchClipsOptions(cls)
            "LX/0R5p;" -> patchMimicryFragment(cls)
            "LX/0HUf;" -> patchMimicryAdapter(cls)
            "LX/06ym;" -> patchMediaHashGetter(cls, "X.06ym.A00")
            "LX/09am;" -> patchMediaHashGetter(cls, "X.09am.A00")
            "LX/01u0;" -> patchCarouselStartHelper(cls)
            "Lcom/instagram/analytics/analytics2/IgAnalytics2TaskBasedUploader;" ->
                patchAnalytics2Uploader(cls, "IgAnalytics2TaskBasedUploader.HxZ")
            "Lcom/instagram/analytics/analytics2/IGAnalytics2SimpleUploader;" ->
                patchAnalytics2Uploader(cls, "IGAnalytics2SimpleUploader.HxZ")
            "Lcom/instagram/api/tigon/IGTigonQuickPerformanceLogger;" -> patchTigonQpl(cls)
            "LX/06ot;" -> patchAnalyticsLogger(cls)
            "LX/08e1;" -> patchAnalyticsRequestBuilder(cls)
            "LX/07yx;" -> patchSigningInfoWrapper(cls)
            "Lcom/facebook/falco/sampling/FFSamplingBridgeJava;" -> patchFalcoSamplingBridge(cls)
            "LX/01x5;" -> patchFbnsRegistrar(cls)
            "LX/01xZ;" -> patchFbnsInitHelper(cls)
            "LX/025z;" -> patchComponentEnableHelper(cls, "A04", "X.025z.A04")
            "LX/08n2;" -> patchComponentEnableHelper(cls, "A0L", "X.08n2.A0L")
            "Lcom/facebook/profilo/logger/api/ProfiloClassLoadTracer;" -> patchProfiloClassLoadTracer(cls)
            "Lcom/instagram/ui/widget/search/SearchController;" -> patchSearchController(cls)
            "Lcom/instagram/igds/components/search/IgdsInlineSearchBox;" -> patchInlineSearchBox(cls)
            "LX/02s6;" -> patchDirectCallStart(cls)
            "LX/00N4;" -> patchFeedDoubleTapLike(cls)
            "LX/01Ql;" -> patchFeedUfiLike(cls)
            "LX/07BT;" -> patchDirectSearchModel(cls)
            "LX/0OGD;" -> patchDirectSearchComposeAlt(cls)
            "LX/05kt;" -> patchDirectMutationDispatch(cls)
            "LX/0Rja;" -> patchLivePreviewSeen(cls)
            "LX/07fp;" -> patchOnlinePresenceStream(cls)
            else -> cls
        }
    }

    private fun findVirtual(cls: ClassDef, name: String, params: List<String>, ret: String): Method =
        cls.virtualMethods.firstOrNull {
            it.name == name && it.parameterTypes.map(CharSequence::toString) == params && it.returnType == ret
        } ?: throw IllegalStateException("Virtual method not found: ${cls.type}->$name(${params.joinToString("")})$ret")

    private fun findDirect(cls: ClassDef, name: String, params: List<String>, ret: String): Method =
        cls.directMethods.firstOrNull {
            it.name == name && it.parameterTypes.map(CharSequence::toString) == params && it.returnType == ret
        } ?: throw IllegalStateException("Direct method not found: ${cls.type}->$name(${params.joinToString("")})$ret")

    private fun patchAppShell(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "onCreate", emptyList(), "V")
        val beforeRef = methodRef(RUNTIME_CLASS, "onAppCreateBefore", listOf("Landroid/app/Application;"), "V")
        val afterRef = methodRef(RUNTIME_CLASS, "onAppCreateAfter", listOf("Landroid/app/Application;"), "V")
        val (w, r) = renameAndStub(m, localRegisters = 0) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 1, beforeRef))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 1, afterRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "InstagramAppShell.onCreate"

        val superTrimRef = methodRef("Landroid/app/Application;", "onTrimMemory", listOf("I"), "V")
        val mapTrimRef = methodRef(RUNTIME_CLASS, "mapTrimMemoryLevel", listOf("I"), "I")
        val tb = MethodImplementationBuilder(2)
        // v0 = this, v1 = level
        tb.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 1, 1, mapTrimRef))
        tb.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
        tb.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_SUPER_RANGE, 0, 2, superTrimRef))
        tb.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        val onTrimOverride = ImmutableMethod(
            cls.type,
            "onTrimMemory",
            listOf(ImmutableMethodParameter("I", emptySet(), null)),
            "V",
            AccessFlags.PUBLIC.value,
            emptySet(),
            emptySet(),
            tb.methodImplementation
        )
        appliedSites += "InstagramAppShell.onTrimMemory"

        return replaceMethods(
            cls,
            replaceVirtual = mapOf(methodKey(m) to w),
            addDirect = listOf(r),
            addVirtual = listOf(onTrimOverride)
        )
    }

    private fun patchActionBar(cls: ClassDef): ClassDef {
        val targetRef = methodRef(RUNTIME_CLASS, "onActionBarInit", listOf("Ljava/lang/Object;"), "V")
        val replace = LinkedHashMap<String, Method>()
        for (m in cls.directMethods) {
            if (m.name == "<init>") {
                replace[methodKey(m)] = injectBeforeConstructorReturn(m, targetRef)
            }
        }
        if (replace.isEmpty()) throw IllegalStateException("No <init> found on ${cls.type}")
        appliedSites += "ActionBarTitleViewSwitcher.<init>"
        return replaceMethods(cls, replaceDirect = replace)
    }

    private fun patchSettingsFragment(cls: ClassDef): ClassDef {
        val m = findVirtual(
            cls, "onCreateView",
            listOf("Landroid/view/LayoutInflater;", "Landroid/view/ViewGroup;", "Landroid/os/Bundle;"),
            "Landroid/view/View;"
        )
        val hookRef = methodRef(RUNTIME_CLASS, "onSettingsCreateView", listOf("Landroid/view/View;"), "Landroid/view/View;")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
        }
        appliedSites += "X.0W5Z.onCreateView"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchSwipeNav(cls: ClassDef): ClassDef {
        val hookRef = methodRef(RUNTIME_CLASS, "onSwipeTouch", listOf("Landroid/view/View;", "Landroid/view/MotionEvent;"), "Z")
        val replace = LinkedHashMap<String, Method>()
        val add = ArrayList<Method>()
        for (name in listOf("onTouchEvent", "onInterceptTouchEvent")) {
            val m = findVirtual(cls, name, listOf("Landroid/view/MotionEvent;"), "Z")
            val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
                b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, hookRef))
                b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
                b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
                b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
                b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
                b.addLabel("call_orig")
                b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
                b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
                b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
            }
            replace[methodKey(m)] = w
            add += r
            appliedSites += "SwipeNavigationContainer.$name"
        }
        return replaceMethods(cls, replaceVirtual = replace, addDirect = add)
    }

    private fun patchBrowserLite(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "onCreate", listOf("Landroid/os/Bundle;"), "V")
        val hookRef = methodRef(RUNTIME_CLASS, "onBrowserLiteCreate", listOf("Landroid/app/Activity;"), "Z")
        val superOnCreate = methodRef(cls.superclass ?: "Lcom/instagram/base/activity/IgFragmentActivity;", "onCreate", listOf("Landroid/os/Bundle;"), "V")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            // Android requires Activity.onCreate to invoke super.onCreate even when finishing immediately.
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_SUPER_RANGE, p0, n, superOnCreate))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "BrowserLiteInMainProcessIGActivity.onCreate"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchIgTextView(cls: ClassDef): ClassDef {
        val m = findVirtual(
            cls, "setText",
            listOf("Ljava/lang/CharSequence;", "Landroid/widget/TextView\$BufferType;"),
            "V"
        )
        val filterRef = methodRef(
            RUNTIME_CLASS,
            "filterIgTextViewText",
            listOf("Landroid/widget/TextView;", "Ljava/lang/CharSequence;"),
            "Ljava/lang/CharSequence;"
        )
        val hookRef = methodRef(RUNTIME_CLASS, "onIgTextViewSetText", listOf("Landroid/widget/TextView;", "Ljava/lang/CharSequence;"), "V")
        val hideMetaAiFlag = fieldRef(PREFS_CLASS, "cachedHideMetaAi", "Z")
        val linkifyFlag = fieldRef(PREFS_CLASS, "cachedLinkifyComments", "Z")
        val copyFlag = fieldRef(PREFS_CLASS, "cachedCopyText", "Z")
        // locals: v0 = cached flags; skip Kotlin dispatch completely when all toggles are off.
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, hideMetaAiFlag))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, filterRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, p0 + 1))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, linkifyFlag))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_NEZ, 0, b.getLabel("call_after")))
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, copyFlag))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("done")))
            b.addLabel("call_after")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, hookRef))
            b.addLabel("done")
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "IgTextView.setText"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchGhostStories(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A0B", emptyList(), "Z")
        val hookRef = methodRef(RUNTIME_CLASS, "onGhostStoriesGate", listOf("Z"), "Z")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
        }
        appliedSites += "X.01ga.A0B"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchGhostTyping(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A0R", listOf("Z"), "V")
        val hookRef = methodRef(RUNTIME_CLASS, "shouldBlockGhostTyping", listOf("Z"), "Z")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0 + 1, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.03Yu.A0R"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchGhostDirect(cls: ClassDef): ClassDef {
        val m = findDirect(
            cls, "A0A",
            listOf("Lcom/instagram/common/session/UserSession;", "LX/04qL;", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;"),
            "V"
        )
        val hookRef = methodRef(RUNTIME_CLASS, "shouldBlockGhostDirect", emptyList(), "Z")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 0, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.0Arh.A0A"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchRequestPathFilter(cls: ClassDef): ClassDef {
        val mO = findVirtual(cls, "A0O", listOf("Ljava/lang/String;", "[Ljava/lang/Object;"), "V")
        val hookRef = methodRef(RUNTIME_CLASS, "filterRequestPath", listOf("Ljava/lang/String;"), "Ljava/lang/String;")
        val (wO, rO) = renameAndStub(mO, localRegisters = 0) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0 + 1, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, p0 + 1))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.08e6.A0O"

        val mG = findVirtual(cls, "A0G", listOf("Ljava/lang/String;"), "V")
        val (wG, rG) = renameAndStub(mG, localRegisters = 0) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0 + 1, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, p0 + 1))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.08e6.A0G"

        return replaceMethods(
            cls,
            replaceVirtual = mapOf(methodKey(mO) to wO, methodKey(mG) to wG),
            addDirect = listOf(rO, rG)
        )
    }

    private fun patchAnalyticsUrl(cls: ClassDef, methodName: String, kindLabel: String, site: String): ClassDef {
        val m = cls.directMethods.firstOrNull {
            it.name == methodName && it.parameterTypes.size == 2 && it.parameterTypes[1] == "Z" && it.returnType == "Ljava/lang/String;"
        } ?: throw IllegalStateException("Method not found: ${cls.type}->$methodName")
        val hookRef = methodRef(RUNTIME_CLASS, "overrideAnalyticsUrl", listOf("Z", "Ljava/lang/String;"), "Ljava/lang/String;")
        // locals: v0 = kind String, v1 = result/bool -> wait: invoke-static/range needs contiguous (Z, String)!
        // locals: v0 = boolean pigeon, v1 = String kind, v2 = String override result
        val (w, r) = renameAndStub(m, localRegisters = 3) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE, 0, p0 + 1))
            b.addInstruction(BuilderInstruction21c(Opcode.CONST_STRING, 1, ImmutableStringReference(kindLabel)))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 2, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 2))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 2, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 2))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 2))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 2))
        }
        appliedSites += site
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchTigonRequestInit(cls: ClassDef): ClassDef {
        val targetRef = methodRef(RUNTIME_CLASS, "onTigonRequestInit", listOf("Ljava/lang/Object;"), "V")
        val replace = LinkedHashMap<String, Method>()
        for (m in cls.directMethods) {
            if (m.name == "<init>") replace[methodKey(m)] = injectBeforeConstructorReturn(m, targetRef)
        }
        if (replace.isEmpty()) throw IllegalStateException("No <init> found on ${cls.type}")
        appliedSites += "X.04fl.<init>"
        return replaceMethods(cls, replaceDirect = replace)
    }

    private fun patchMqttConfigInit(cls: ClassDef): ClassDef {
        val targetRef = methodRef(RUNTIME_CLASS, "onMqttConfigInit", listOf("Ljava/lang/Object;"), "V")
        val replace = LinkedHashMap<String, Method>()
        for (m in cls.directMethods) {
            if (m.name == "<init>") replace[methodKey(m)] = injectBeforeConstructorReturn(m, targetRef)
        }
        if (replace.isEmpty()) throw IllegalStateException("No <init> found on ${cls.type}")
        appliedSites += "X.06BQ.<init>"
        return replaceMethods(cls, replaceDirect = replace)
    }

    private fun patchEarlyPing(cls: ClassDef, label: String, site: String): ClassDef {
        val m = findVirtual(cls, "run", emptyList(), "V")
        val hookRef = methodRef(RUNTIME_CLASS, "shouldBlockEarlyPing", listOf("Ljava/lang/String;"), "Z")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.CONST_STRING, 0, ImmutableStringReference(label)))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += site
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchHqUploadFlag(cls: ClassDef): ClassDef {
        val m = findDirect(cls, "A00", listOf("LX/02od;"), "Z")
        val hookRef = methodRef(RUNTIME_CLASS, "shouldForceHqUpload", emptyList(), "Z")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 0, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 1))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
        }
        appliedSites += "X.0BW4.A00"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchUploadBitrate(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A07", listOf("LX/0fde;"), "V")
        val hookRef = methodRef(RUNTIME_CLASS, "onUploadBitrateComputed", listOf("Ljava/lang/Object;"), "V")
        val (w, r) = renameAndStub(m, localRegisters = 0) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0 + 1, 1, hookRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.0gNr.A07"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchTigonResponse(cls: ClassDef): ClassDef {
        val m8 = findVirtual(cls, "A08", listOf("LX/04fl;", "Ljava/io/IOException;"), "V")
        val onErr = methodRef(RUNTIME_CLASS, "onTigonError", listOf("Ljava/lang/Object;"), "V")
        val (w8, r8) = renameAndStub(m8, localRegisters = 0) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 1, onErr))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.04ol.A08"

        val flUriField = fieldRef("LX/04fl;", "A08", "Ljava/net/URI;")
        val m9 = findVirtual(cls, "A09", listOf("LX/04fl;", "Ljava/nio/ByteBuffer;"), "V")
        val onChunk = methodRef(
            RUNTIME_CLASS,
            "onTigonChunk",
            listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/net/URI;", "Ljava/nio/ByteBuffer;"),
            "Z"
        )
        // locals: v0=owner, v1=fl, v2=uri, v3=bb; p0=v4, p1=v5, p2=v6.
        val (w9, r9) = renameAndStub(m9, localRegisters = 4) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 0, p0))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 1, p0 + 1))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, p0 + 1, b.getLabel("null_uri")))
            b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 2, p0 + 1, flUriField))
            b.addInstruction(BuilderInstruction10t(Opcode.GOTO, b.getLabel("call_hook")))
            b.addLabel("null_uri")
            b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 2, 0))
            b.addLabel("call_hook")
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 3, p0 + 2))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 4, onChunk))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.04ol.A09"

        val m3 = findVirtual(cls, "A03", listOf("LX/04fl;"), "V")
        val onComplete = methodRef(
            RUNTIME_CLASS,
            "onTigonComplete",
            listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/net/URI;"),
            "V"
        )
        // locals: v0=owner, v1=fl, v2=uri; p0=v3, p1=v4.
        val (w3, r3) = renameAndStub(m3, localRegisters = 3) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 0, p0))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 1, p0 + 1))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, p0 + 1, b.getLabel("null_uri")))
            b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 2, p0 + 1, flUriField))
            b.addInstruction(BuilderInstruction10t(Opcode.GOTO, b.getLabel("call_hook")))
            b.addLabel("null_uri")
            b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 2, 0))
            b.addLabel("call_hook")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 3, onComplete))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.04ol.A03"

        return replaceMethods(
            cls,
            replaceVirtual = mapOf(methodKey(m8) to w8, methodKey(m9) to w9, methodKey(m3) to w3),
            addDirect = listOf(r8, r9, r3)
        )
    }

    private fun patchMediaMenuCreator(cls: ClassDef): ClassDef {
        val m = findDirect(
            cls, "A00",
            listOf(
                "LX/001J;",
                "Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;",
                "LX/0nel;",
                "LX/0e5k;",
                "Ljava/lang/CharSequence;",
                "Ljava/util/ArrayList;",
                "Z"
            ),
            "V"
        )
        val skipRef = methodRef(RUNTIME_CLASS, "shouldSkipMediaMenuAdd", listOf("Ljava/lang/Object;", "Ljava/util/ArrayList;"), "Z")
        val afterRef = methodRef(RUNTIME_CLASS, "onMediaMenuAfterAdd", listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/util/ArrayList;"), "V")
        // locals: v0 = opt / style, v1 = list / creator, v2 = list / flag
        val (w, r) = renameAndStub(m, localRegisters = 3) { b, origRef, p0, n ->
            // before: shouldSkipMediaMenuAdd(p1=opt, p5=list)
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 0, p0 + 1))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 1, p0 + 5))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 2, skipRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 2))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 2, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            // after: onMediaMenuAfterAdd(p0=style, p2=creator, p5=list)
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 0, p0))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 1, p0 + 2))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 2, p0 + 5))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 3, afterRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.0nel.A00"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchMediaMenuWhitelist(cls: ClassDef): ClassDef {
        val m = findDirect(cls, "A01", listOf("Z"), "Ljava/util/List;")
        val hookRef = methodRef(RUNTIME_CLASS, "onMediaMenuWhitelist", listOf("Ljava/util/List;"), "Ljava/util/List;")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
        }
        appliedSites += "X.0nBz.A01"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchMediaMenuClick(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A09", listOf("Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;"), "V")
        val hookRef = methodRef(RUNTIME_CLASS, "onMediaMenuClick", listOf("Ljava/lang/Object;", "Ljava/lang/Object;"), "Z")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.0nqg.A09"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchReelsActionSheet(cls: ClassDef): ClassDef {
        val m = findDirect(
            cls, "A0L",
            listOf("Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;", "LX/0eWP;"),
            "V"
        )
        val skipRef = methodRef(RUNTIME_CLASS, "shouldSkipReelsActionAdd", listOf("Ljava/lang/Object;", "Ljava/lang/Object;"), "Z")
        val afterRef = methodRef(RUNTIME_CLASS, "onReelsActionAfterAdd", listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/lang/Object;"), "V")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0 + 1, 2, skipRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 3, afterRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.0Bly.A0L"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchClipsOptions(cls: ClassDef): ClassDef {
        val mk = findVirtual(cls, "A0k", listOf("LX/0mLI;", "LX/0Nzf;", "Ljava/util/List;"), "V")
        val listHook = methodRef(RUNTIME_CLASS, "onClipsOptionsList", listOf("Ljava/util/List;"), "Ljava/util/List;")
        val (wk, rk) = renameAndStub(mk, localRegisters = 0) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0 + 3, 1, listHook))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, p0 + 3))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.0Bmj.A0k"

        val mh = findVirtual(cls, "A0h", listOf("Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;", "LX/0nYc;", "LX/0a8q;"), "V")
        val clickHook = methodRef(RUNTIME_CLASS, "onClipsOptionClick", listOf("Ljava/lang/Object;", "Ljava/lang/Object;"), "Z")
        val (wh, rh) = renameAndStub(mh, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, clickHook))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.0Bmj.A0h"

        val mc = findVirtual(
            cls, "A0c",
            listOf(
                "Landroid/content/Context;",
                "Lcom/instagram/feed/media/mediaoption/MediaOption\$Option;",
                "LX/0mLI;",
                "LX/0Nzf;",
                "Ljava/lang/Integer;",
                "Ljava/lang/String;"
            ),
            "V"
        )
        val sheetHook = methodRef(
            RUNTIME_CLASS, "onClipsSheetAddBefore",
            listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/lang/Object;"),
            "V"
        )
        val (wc, rc) = renameAndStub(mc, localRegisters = 0) { b, origRef, p0, n ->
            // p0=this, p1=ctx, p2=opt, p3=sheetBuilder, p4=c0Nzf are already contiguous!
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 5, sheetHook))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.0Bmj.A0c"

        return replaceMethods(
            cls,
            replaceVirtual = mapOf(methodKey(mk) to wk, methodKey(mh) to wh, methodKey(mc) to wc),
            addDirect = listOf(rk, rh, rc)
        )
    }

    private fun patchMimicryFragment(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "onViewCreated", listOf("Landroid/view/View;", "Landroid/os/Bundle;"), "V")
        val hookRef = methodRef(RUNTIME_CLASS, "onMimicryViewCreated", listOf("Ljava/lang/Object;", "Landroid/view/View;"), "V")
        val (w, r) = renameAndStub(m, localRegisters = 0) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, hookRef))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.0R5p.onViewCreated"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchMimicryAdapter(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A0c", listOf("LX/08Cg;", "I"), "V")
        val hookRef = methodRef(RUNTIME_CLASS, "onMimicryBindHolder", listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "I"), "V")
        val (w, r) = renameAndStub(m, localRegisters = 0) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 3, hookRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.0HUf.A0c"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchMediaHashGetter(cls: ClassDef, site: String): ClassDef {
        val m = findDirect(cls, "A00", listOf(cls.type, "I"), "Ljava/lang/Object;")
        val hookRef = methodRef(RUNTIME_CLASS, "shouldForceCarouselStartFirst", emptyList(), "Z")
        // locals: v0 = hash constant / boolean result; p0 = v1 (media obj), p1 = v2 (hash int).
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction31i(Opcode.CONST, 0, 0x321be811))
            b.addInstruction(BuilderInstruction22t(Opcode.IF_NE, p0 + 1, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 0, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
        }
        appliedSites += site
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchCarouselStartHelper(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A0f", listOf("LX/06j7;", "I"), "Ljava/lang/String;")
        val hookRef = methodRef(RUNTIME_CLASS, "shouldForceCarouselStartFirst", emptyList(), "Z")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 0, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
        }
        appliedSites += "X.01u0.A0f"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchAnalytics2Uploader(cls: ClassDef, site: String): ClassDef {
        val m = findVirtual(cls, "HxZ", listOf("LX/0kEg;", "LX/0cUh;", "LX/0iWZ;"), "V")
        val flagRef = fieldRef(PREFS_CLASS, "cachedDisableAnalytics", "Z")
        val dropRef = methodRef(RUNTIME_CLASS, "onAnalytics2Upload", listOf("Ljava/lang/Object;"), "Z")
        // p0=this, p1=0kEg, p2=0cUh (callback), p3=0iWZ; v0=flag/result.
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0 + 2, 1, dropRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += site
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchTigonQpl(cls: ClassDef): ClassDef {
        val m = findDirect(cls, "withMarkers", listOf("LX/04fl;", "Lkotlin/jvm/functions/Function1;"), "V")
        val flagRef = fieldRef(PREFS_CLASS, "cachedDisableAnalytics", "Z")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "IGTigonQuickPerformanceLogger.withMarkers"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchAnalyticsLogger(cls: ClassDef): ClassDef {
        val flagRef = fieldRef(PREFS_CLASS, "cachedDisableAnalytics", "Z")
        val eventNameField = fieldRef("LX/02vt;", "A05", "Ljava/lang/String;")
        val allowRef = methodRef(RUNTIME_CLASS, "shouldAllowAnalyticsEventName", listOf("Ljava/lang/String;"), "Z")
        val queueRef = methodRef(RUNTIME_CLASS, "onAnalyticsEventNameQueued", listOf("Ljava/lang/String;"), "Z")
        val replace = LinkedHashMap<String, Method>()
        val add = ArrayList<Method>()

        val mEiz = findVirtual(cls, "EIz", listOf("LX/02vt;"), "Z")
        val (wEiz, rEiz) = renameAndStub(mEiz, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, p0 + 1, b.getLabel("null_event")))
            b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 0, p0 + 1, eventNameField))
            b.addInstruction(BuilderInstruction10t(Opcode.GOTO, b.getLabel("check_name")))
            b.addLabel("null_event")
            b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
            b.addLabel("check_name")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 1, allowRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_NEZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
        }
        replace[methodKey(mEiz)] = wEiz
        add += rEiz
        appliedSites += "X.06ot.EIz"

        for (name in listOf("Gw9", "Gxg")) {
            val m = findVirtual(cls, name, listOf("LX/02vt;"), "V")
            val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
                b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
                b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
                b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, p0 + 1, b.getLabel("null_event")))
                b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 0, p0 + 1, eventNameField))
                b.addInstruction(BuilderInstruction10t(Opcode.GOTO, b.getLabel("check_name")))
                b.addLabel("null_event")
                b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
                b.addLabel("check_name")
                b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 1, queueRef))
                b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
                b.addInstruction(BuilderInstruction21t(Opcode.IF_NEZ, 0, b.getLabel("call_orig")))
                b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
                b.addLabel("call_orig")
                b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
                b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            }
            replace[methodKey(m)] = w
            add += r
            appliedSites += "X.06ot.$name"
        }

        return replaceMethods(cls, replaceVirtual = replace, addDirect = add)
    }

    private fun patchAnalyticsRequestBuilder(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A02", listOf("LX/0iWZ;", "I", "I"), "LX/03lX;")
        val enterRef = methodRef(RUNTIME_CLASS, "enterEssentialAnalyticsUpload", emptyList(), "Z")
        val exitRef = methodRef(RUNTIME_CLASS, "exitEssentialAnalyticsUpload", listOf("Z"), "V")
        // locals: v0 = prev flag (Z), v1 = result LX/03lX;
        val (w, r) = renameAndStub(m, localRegisters = 2) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 0, enterRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 1, exitRef))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 1))
        }
        appliedSites += "X.08e1.A02"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchSigningInfoWrapper(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A00", emptyList(), "LX/021A;")
        val pkgNameField = fieldRef("LX/07yx;", "A02", "Ljava/lang/String;")
        val hookRef = methodRef(
            RUNTIME_CLASS,
            "onSigningInfoResolved",
            listOf("Ljava/lang/String;", "Ljava/lang/Object;"),
            "Ljava/lang/Object;"
        )
        val returnTypeRef = ImmutableTypeReference("LX/021A;")
        // locals: v0 = pkgName (String), v1 = result LX/021A;
        val (w, r) = renameAndStub(m, localRegisters = 2) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 1, b.getLabel("done")))
            b.addInstruction(BuilderInstruction22c(Opcode.IGET_OBJECT, 0, p0, pkgNameField))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 2, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1))
            b.addInstruction(BuilderInstruction21c(Opcode.CHECK_CAST, 1, returnTypeRef))
            b.addLabel("done")
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 1))
        }
        appliedSites += "X.07yx.A00"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchFalcoSamplingBridge(cls: ClassDef): ClassDef {
        val m = findDirect(cls, "doUpload", listOf("Ljava/nio/ByteBuffer;", "Z", "Z"), "V")
        val flagRef = fieldRef(PREFS_CLASS, "cachedDisableAnalytics", "Z")
        val callbackField = fieldRef(
            "Lcom/facebook/falco/sampling/FFSamplingBridgeJava;",
            "sUploadCallback",
            "LX/0tDe;"
        )
        val shortCircuitRef = methodRef(RUNTIME_CLASS, "shouldShortCircuitFalcoUpload", emptyList(), "Z")
        val glwRef = methodRef("LX/0tDe;", "GLW", listOf("Ljava/io/InputStream;"), "V")
        // locals: v0 = flag / callback, v1 = result / null InputStream; p0=v2, p1=v3, p2=v4.
        val (w, r) = renameAndStub(m, localRegisters = 2) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 0, callbackField))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 0, shortCircuitRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 1))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 1, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 1, 0))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_INTERFACE_RANGE, 0, 2, glwRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "FFSamplingBridgeJava.doUpload"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchFbnsRegistrar(cls: ClassDef): ClassDef {
        val flagRef = fieldRef(PREFS_CLASS, "cachedDisableFbnsMqtt", "Z")
        val specs = listOf(
            Triple("A03", emptyList<String>(), "X.01x5.A03"),
            Triple("E9X", listOf("LX/05dh;", "Ljava/lang/String;", "Z"), "X.01x5.E9X"),
            Triple("GpE", listOf("LX/0Lif;", "Ljava/lang/Integer;"), "X.01x5.GpE"),
        )
        val replace = LinkedHashMap<String, Method>()
        val add = ArrayList<Method>()
        for ((name, params, site) in specs) {
            val m = findVirtual(cls, name, params, "V")
            val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
                b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
                b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
                b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
                b.addLabel("call_orig")
                b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
                b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            }
            replace[methodKey(m)] = w
            add += r
            appliedSites += site
        }
        return replaceMethods(cls, replaceVirtual = replace, addDirect = add)
    }

    private fun patchFbnsInitHelper(cls: ClassDef): ClassDef {
        val flagRef = fieldRef(PREFS_CLASS, "cachedDisableFbnsMqtt", "Z")
        val m = findVirtual(cls, "A00", listOf("Ljava/lang/String;"), "V")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.01xZ.A00"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchComponentEnableHelper(cls: ClassDef, methodName: String, site: String): ClassDef {
        val m = findDirect(
            cls,
            methodName,
            listOf("Landroid/content/Context;", "Ljava/lang/String;", "Z"),
            "V"
        )
        val guardRef = methodRef(RUNTIME_CLASS, "shouldBlockComponentEnable", listOf("Ljava/lang/String;"), "Z")
        // locals: v0 = result; p0=v1 Context, p1=v2 String, p2=v3 Boolean enable.
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, p0 + 2, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0 + 1, 1, guardRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += site
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchProfiloClassLoadTracer(cls: ClassDef): ClassDef {
        val flagRef = fieldRef(PREFS_CLASS, "cachedDisableAnalytics", "Z")
        val m = findDirect(
            cls,
            "setInstance",
            listOf("Lcom/facebook/profilo/logger/api/ProfiloClassLoadTracer;"),
            "V"
        )
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "ProfiloClassLoadTracer.setInstance"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchSearchController(cls: ClassDef): ClassDef {
        val targetRef = methodRef(RUNTIME_CLASS, "onSearchControllerInit", listOf("Ljava/lang/Object;"), "V")
        val replace = LinkedHashMap<String, Method>()
        for (m in cls.directMethods) {
            if (m.name == "<init>") {
                replace[methodKey(m)] = injectBeforeConstructorReturn(m, targetRef)
            }
        }
        if (replace.isEmpty()) throw IllegalStateException("No <init> found on ${cls.type}")
        appliedSites += "SearchController.<init>"
        return replaceMethods(cls, replaceDirect = replace)
    }

    private fun patchInlineSearchBox(cls: ClassDef): ClassDef {
        val flagRef = fieldRef(PREFS_CLASS, "cachedHideMetaAi", "Z")
        val replace = LinkedHashMap<String, Method>()
        val add = ArrayList<Method>()

        val mHint = findVirtual(cls, "setHint", listOf("Ljava/lang/String;"), "V")
        val filterHintRef = methodRef(
            RUNTIME_CLASS,
            "filterSearchHint",
            listOf("Landroid/view/View;", "Ljava/lang/String;"),
            "Ljava/lang/String;"
        )
        val (wHint, rHint) = renameAndStub(mHint, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, filterHintRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, p0 + 1))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        replace[methodKey(mHint)] = wHint
        add += rHint
        appliedSites += "IgdsInlineSearchBox.setHint"

        val mHints = findVirtual(cls, "setHints", listOf("Ljava/util/List;"), "V")
        val filterHintsRef = methodRef(
            RUNTIME_CLASS,
            "filterSearchHints",
            listOf("Landroid/view/View;", "Ljava/util/List;"),
            "Ljava/util/List;"
        )
        val (wHints, rHints) = renameAndStub(mHints, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, filterHintsRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, p0 + 1))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        replace[methodKey(mHints)] = wHints
        add += rHints
        appliedSites += "IgdsInlineSearchBox.setHints"

        val mAction = findVirtual(cls, "A07", listOf("Landroid/view/View\$OnClickListener;", "I", "I"), "V")
        val hideActionRef = methodRef(
            RUNTIME_CLASS,
            "shouldHideSearchCustomAction",
            listOf("Landroid/view/View;", "I", "I"),
            "Z"
        )
        // locals: v0 = flag/this, v1 = iconResId, v2 = descResId; p0=v3, p1=v4, p2=v5, p3=v6
        val (wAction, rAction) = renameAndStub(mAction, localRegisters = 3) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 0, p0))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE, 1, p0 + 2))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE, 2, p0 + 3))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 3, hideActionRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        replace[methodKey(mAction)] = wAction
        add += rAction
        appliedSites += "IgdsInlineSearchBox.A07"

        return replaceMethods(cls, replaceVirtual = replace, addDirect = add)
    }

    private fun patchDirectCallStart(cls: ClassDef): ClassDef {
        val flagRef = fieldRef(PREFS_CLASS, "cachedConfirmDirectCall", "Z")
        val m = findVirtual(
            cls,
            "A02",
            listOf(
                "LX/09TM;",
                "LX/0T9g;",
                "Lcom/instagram/model/rtc/cowatch/RtcStartCoWatchPlaybackArguments;",
                "Z"
            ),
            "V"
        )
        val hookRef = methodRef(
            RUNTIME_CLASS,
            "onDirectCallStart",
            listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/lang/Object;", "Z"),
            "Z"
        )
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, n, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.02s6.A02"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchFeedDoubleTapLike(cls: ClassDef): ClassDef {
        val flagRef = fieldRef(PREFS_CLASS, "cachedConfirmLike", "Z")
        val m = findVirtual(
            cls,
            "A08",
            listOf("Landroid/view/View;", "LX/06ym;", "LX/0LOd;", "LX/05vE;", "I"),
            "V"
        )
        val hookRef = methodRef(
            RUNTIME_CLASS,
            "onFeedDoubleTapLike",
            listOf(
                "Ljava/lang/Object;",
                "Landroid/view/View;",
                "Ljava/lang/Object;",
                "Ljava/lang/Object;",
                "Ljava/lang/Object;",
                "I"
            ),
            "Z"
        )
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, n, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.00N4.A08"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchFeedUfiLike(cls: ClassDef): ClassDef {
        val flagRef = fieldRef(PREFS_CLASS, "cachedConfirmLike", "Z")
        val m = findVirtual(
            cls,
            "Ffz",
            listOf("LX/06ym;", "LX/05vE;", "Ljava/lang/String;", "Lkotlin/jvm/functions/Function0;", "I"),
            "V"
        )
        val hookRef = methodRef(
            RUNTIME_CLASS,
            "onFeedUfiLike",
            listOf(
                "Ljava/lang/Object;",
                "Ljava/lang/Object;",
                "Ljava/lang/Object;",
                "Ljava/lang/String;",
                "Ljava/lang/Object;",
                "I"
            ),
            "Z"
        )
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, n, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.01Ql.Ffz"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchDirectSearchModel(cls: ClassDef): ClassDef {
        val targetRef = methodRef(RUNTIME_CLASS, "onDirectSearchModelInit", listOf("Ljava/lang/Object;"), "V")
        val replace = LinkedHashMap<String, Method>()
        for (m in cls.directMethods) {
            if (m.name == "<init>") {
                replace[methodKey(m)] = injectBeforeConstructorReturn(m, targetRef)
            }
        }
        if (replace.isEmpty()) throw IllegalStateException("No <init> found on ${cls.type}")
        appliedSites += "X.07BT.<init>"
        return replaceMethods(cls, replaceDirect = replace)
    }

    private fun patchDirectSearchComposeAlt(cls: ClassDef): ClassDef {
        val flagRef = fieldRef(PREFS_CLASS, "cachedHideMetaAi", "Z")
        val m = findDirect(
            cls,
            "A04",
            listOf("LX/1nbA;", "LX/070a;", "LX/06Tn;", "LX/0AGr;", "LX/0I7S;", "I", "I"),
            "V"
        )
        val hookRef = methodRef(RUNTIME_CLASS, "onDirectSearchAltModel", listOf("Ljava/lang/Object;"), "V")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0 + 3, 1, hookRef))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.0OGD.A04"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchDirectMutationDispatch(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A0H", listOf("LX/02Y1;"), "Z")
        val directFlag = fieldRef(PREFS_CLASS, "cachedGhostDirect", "Z")
        val shotFlag = fieldRef(PREFS_CLASS, "cachedGhostScreenshot", "Z")
        val viewOnceFlag = fieldRef(PREFS_CLASS, "cachedDirectViewOnce", "Z")
        val typeMethod = methodRef("LX/02Y1;", "A04", emptyList(), "Ljava/lang/String;")
        val hookRef = methodRef(RUNTIME_CLASS, "shouldBlockDirectMutationType", listOf("Ljava/lang/String;"), "Z")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, directFlag))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_NEZ, 0, b.getLabel("check_mutation")))
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, shotFlag))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_NEZ, 0, b.getLabel("check_mutation")))
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, viewOnceFlag))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addLabel("check_mutation")
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, p0 + 1, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_VIRTUAL_RANGE, p0 + 1, 1, typeMethod))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
        }
        appliedSites += "X.05kt.A0H"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchLivePreviewSeen(cls: ClassDef): ClassDef {
        val m = findDirect(
            cls,
            "A00",
            listOf("Lcom/instagram/common/session/UserSession;", "LX/0Rja;", "Ljava/lang/String;", "LX/0KCm;"),
            "Ljava/lang/Object;"
        )
        val flagRef = fieldRef(PREFS_CLASS, "cachedGhostLive", "Z")
        val hookRef = methodRef(RUNTIME_CLASS, "onGhostLiveSeenBlocked", emptyList(), "V")
        val boolFalseRef = fieldRef("Ljava/lang/Boolean;", "FALSE", "Ljava/lang/Boolean;")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 0, hookRef))
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_OBJECT, 0, boolFalseRef))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
        }
        appliedSites += "X.0Rja.A00"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchOnlinePresenceStream(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A04", listOf("LX/07ep;"), "V")
        val flagRef = fieldRef(PREFS_CLASS, "cachedGhostOnline", "Z")
        val hookRef = methodRef(RUNTIME_CLASS, "onGhostOnlineBlocked", emptyList(), "V")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 0, hookRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.07fp.A04"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchIgImageView(cls: ClassDef): ClassDef {
        appliedSites += "IgImageView.setImageResource"
        val withIcon = addOrWrapSetImageResource(cls)
        val m = findVirtual(withIcon, "setUrl", listOf("LX/01nS;"), "V")
        val flagRef = fieldRef(PREFS_CLASS, "cachedHdAvatar", "Z")
        val hookRef = methodRef(
            RUNTIME_CLASS,
            "onIgImageViewSetUrl",
            listOf("Landroid/view/View;", "Ljava/lang/Object;"),
            "V"
        )
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("done")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, hookRef))
            b.addLabel("done")
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "IgImageView.setUrl"
        return replaceMethods(withIcon, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchIgTextLayoutView(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "setTextLayout", listOf("Landroid/text/Layout;"), "V")
        val flagRef = fieldRef(PREFS_CLASS, "cachedCopyText", "Z")
        val hookRef = methodRef(
            RUNTIME_CLASS,
            "onIgTextLayoutViewSetLayout",
            listOf("Landroid/view/View;", "Landroid/text/Layout;"),
            "V"
        )
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("done")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, hookRef))
            b.addLabel("done")
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "IgTextLayoutView.setTextLayout"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchReelAvatarView(cls: ClassDef): ClassDef {
        val m = findVirtual(
            cls,
            "setSingleAvatarUrlAndVisibility",
            listOf("Lcom/instagram/common/typedurl/ImageUrl;", "LX/0LFw;"),
            "V"
        )
        val flagRef = fieldRef(PREFS_CLASS, "cachedHdAvatar", "Z")
        val hookRef = methodRef(
            RUNTIME_CLASS,
            "onProfileAvatarBound",
            listOf("Landroid/view/View;", "Ljava/lang/Object;"),
            "V"
        )
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("done")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, hookRef))
            b.addLabel("done")
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "ReelAvatarWithBadgeView.setSingleAvatarUrlAndVisibility"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchFeedVideoAutoplay(cls: ClassDef): ClassDef {
        val flagRef = fieldRef(PREFS_CLASS, "cachedDisableAutoplay", "Z")
        val hookRef = methodRef(RUNTIME_CLASS, "onAutoplayBlocked", emptyList(), "V")

        val mk = findVirtual(cls, "A0K", emptyList(), "V")
        val (wk, rk) = renameAndStub(mk, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 0, hookRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.03kU.A0K"

        val ma = findDirect(cls, "A0A", listOf("LX/03kU;", "LX/05jM;"), "V")
        val (wa, ra) = renameAndStub(ma, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 0, hookRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(ma), p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.03kU.A0A"

        return replaceMethods(
            cls,
            replaceVirtual = mapOf(methodKey(mk) to wk),
            replaceDirect = mapOf(methodKey(ma) to wa),
            addDirect = listOf(rk, ra)
        )
    }

    private fun patchExactTimestamp(cls: ClassDef): ClassDef {
        val m = findDirect(
            cls,
            "A0A",
            listOf(
                "Landroid/content/res/Resources;",
                "LX/07kT;",
                "LX/03ea;",
                "Ljava/lang/Integer;",
                "D",
                "D",
                "Z",
                "Z",
                "Z",
                "Z"
            ),
            "Ljava/lang/String;"
        )
        val flagRef = fieldRef(PREFS_CLASS, "cachedExactTimestamps", "Z")
        val hookRef = methodRef(RUNTIME_CLASS, "formatExactTimestamp", listOf("D", "D"), "Ljava/lang/String;")
        // p0=v1 Res, v2 07kT, v3 03ea, v4 Int, v5..v6 d, v7..v8 d2, v9..v12 ZZZZ
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0 + 4, 4, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
        }
        appliedSites += "X.03ea.A0A"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchDirectAntiDelete(cls: ClassDef): ClassDef {
        val m = findVirtual(
            cls,
            "Gtl",
            listOf(
                "Lcom/instagram/model/direct/DirectThreadKey;",
                "Ljava/lang/Integer;",
                "Ljava/lang/String;",
                "Ljava/lang/String;",
                "Z"
            ),
            "V"
        )
        val flagRef = fieldRef(PREFS_CLASS, "cachedDirectAntiDelete", "Z")
        val hookRef = methodRef(
            RUNTIME_CLASS,
            "onDirectMessageRemove",
            listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/lang/String;", "Ljava/lang/String;"),
            "Z"
        )
        // locals: v0=this, v1=threadKey, v2=msgId, v3=clientCtx; p0=v4
        val (w, r) = renameAndStub(m, localRegisters = 4) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 0, p0))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 1, p0 + 1))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 2, p0 + 3))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE_OBJECT, 3, p0 + 4))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 4, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "DirectThreadStoreImpl.Gtl"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchDirectViewOnceExpired(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A01", emptyList(), "Z")
        val flagRef = fieldRef(PREFS_CLASS, "cachedDirectViewOnce", "Z")
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
        }
        appliedSites += "X.01ZB.A01"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchDirectViewOnceMode(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A0u", emptyList(), "Ljava/lang/String;")
        val flagRef = fieldRef(PREFS_CLASS, "cachedDirectViewOnce", "Z")
        val hookRef = methodRef(RUNTIME_CLASS, "rewriteViewOnceMode", listOf("Ljava/lang/String;"), "Ljava/lang/String;")
        // locals: v0 = result String, v1 = flag
        val (w, r) = renameAndStub(m, localRegisters = 2) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 1, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 1, b.getLabel("done")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0))
            b.addLabel("done")
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
        }
        appliedSites += "X.02Qa.A0u"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchDirectVisualViewer(cls: ClassDef): ClassDef {
        val m = findDirect(
            cls,
            "A09",
            listOf(
                "LX/02Qa;",
                "LX/0mLC;",
                "Linstagram/features/direct/visual/internal/DirectVisualMessageViewerController;"
            ),
            "V"
        )
        val flagRef = fieldRef(PREFS_CLASS, "cachedDirectViewOnce", "Z")
        val hookRef = methodRef(
            RUNTIME_CLASS,
            "onDirectVisualMessageBound",
            listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "Ljava/lang/Object;"),
            "V"
        )
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("done")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 3, hookRef))
            b.addLabel("done")
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "DirectVisualMessageViewerController.A09"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchSurfaceFrameRate(cls: ClassDef, siteId: String): ClassDef {
        val m = findDirect(cls, "A00", listOf("Landroid/view/Surface;", "F"), "V")
        val flagRef = fieldRef(PREFS_CLASS, "cachedHighRefreshRate", "Z")
        val hookRef = methodRef(RUNTIME_CLASS, "shouldBlockSurfaceFrameRate", listOf("F"), "Z")
        // static void A00(Surface, float): local v0, p0=v1 (Surface), p1=v2 (float)
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, p0 + 1, 0, 0, 0, 0, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += siteId
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchScrollAutoplayVelocity(cls: ClassDef): ClassDef {
        val m = findDirect(cls, "A02", listOf("LX/0afv;", "LX/03kF;", "J", "Z", "Z"), "Z")
        val flagRef = fieldRef(PREFS_CLASS, "cachedSmoothScroll", "Z")
        val hookRef = methodRef(
            RUNTIME_CLASS,
            "shouldDeferAutoplayForScroll",
            listOf("Ljava/lang/Object;", "J"),
            "Z"
        )
        // static boolean A02(0afv, 03kF, long, boolean, boolean):
        // local v0, p0=v1 (0afv), p1=v2 (03kF), p2..p3=v3..v4 (long), p4=v5 (Z), p5=v6 (Z)
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, p0, p0 + 2, p0 + 3, 0, 0, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(invokeOriginalOpcode(m), p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
        }
        appliedSites += "X.06eO.A02"
        return replaceMethods(cls, replaceDirect = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchLottieRepeatCount(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "setRepeatCount", listOf("I"), "V")
        val flagRef = fieldRef(PREFS_CLASS, "cachedSmoothScroll", "Z")
        val hookRef = methodRef(RUNTIME_CLASS, "filterLottieRepeatCount", listOf("I"), "I")
        // virtual void setRepeatCount(int): local v0, p0=v1 (this), p1=v2 (int)
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, p0 + 1, 0, 0, 0, 0, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction12x(Opcode.MOVE, p0 + 1, 0))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "LottieAnimationView.setRepeatCount"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }

    private fun patchJobScheduler(cls: ClassDef): ClassDef {
        val m = findVirtual(cls, "A04", listOf("LX/06OU;", "Ljava/lang/Class;"), "V")
        val flagRef = fieldRef(PREFS_CLASS, "cachedBackgroundSaver", "Z")
        val hookRef = methodRef(RUNTIME_CLASS, "shouldBlockJobSchedule", listOf("Ljava/lang/Class;"), "Z")
        // virtual void A04(LX/06OU;, Class): local v0, p0=v1 (this), p1=v2 (06OU), p2=v3 (Class)
        val (w, r) = renameAndStub(m, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction21c(Opcode.SGET_BOOLEAN, 0, flagRef))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0 + 2, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_orig")))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            b.addLabel("call_orig")
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }
        appliedSites += "X.06h4.A04"
        return replaceMethods(cls, replaceVirtual = mapOf(methodKey(m) to w), addDirect = listOf(r))
    }
}
