-dontobfuscate
-keep class dev.romagram.mod.RomagramRuntime { public static *; }
-keep class dev.romagram.mod.RomagramPrefs {
    public static boolean cachedGhostLive;
    public static boolean cachedGhostStories;
    public static boolean cachedGhostTyping;
    public static boolean cachedGhostDirect;
    public static boolean cachedGhostScreenshot;
    public static boolean cachedGhostOnline;
    public static boolean cachedDisableAnalytics;
    public static boolean cachedLinkifyComments;
    public static boolean cachedBackgroundSaver;
    public static boolean cachedDisableFbnsMqtt;
    public static boolean cachedCleanFeed;
    public static boolean cachedHideMetaAi;
    public static boolean cachedConfirmLike;
    public static boolean cachedConfirmDirectCall;
    public static boolean cachedCopyText;
    public static boolean cachedHdAvatar;
    public static boolean cachedDisableAutoplay;
    public static boolean cachedExactTimestamps;
    public static boolean cachedDirectAntiDelete;
    public static boolean cachedDirectViewOnce;
    public static boolean cachedHighRefreshRate;
    public static boolean cachedSmoothScroll;
    public static *;
}
-keep class dev.romagram.mod.SettingsDialog { *; }
-keep class dev.romagram.mod.BrandAssets { *; }
-keep class dev.romagram.mod.FeedQuality { *; }
# Never rename or rewrite kotlin.* members because host Instagram DEXs provide kotlin.* at runtime.
# ApkPatcher.selectReachablePayloadClasses still prunes unreachable or host-provided kotlin.* classes.
-keep,allowshrinking class kotlin.** { *; }
-dontwarn de.robv.android.xposed.**
-dontwarn org.luckypray.dexkit.**
-dontwarn sun.misc.Unsafe
-dontnote **
