package dev.romagram.patcher

import java.io.File

fun main(args: Array<String>) {
    if (args.size != 3) {
        System.err.println("Usage: patcher <host-apk> <module-apk> <output-unsigned-apk>")
        kotlin.system.exitProcess(1)
    }
    val hostApk = File(args[0])
    val moduleApk = File(args[1])
    val outputApk = File(args[2])

    val summary = ApkPatcher.patch(hostApk, moduleApk, outputApk)
    println("DONE in ${summary.elapsedMs}ms")
    println("  Patched DEX files (${summary.patchedDexFiles.size}): ${summary.patchedDexFiles.joinToString(", ")}")
    println("  Hooks applied: ${summary.appliedHooks}/${summary.expectedHooks}")
    println("  Payload: ${summary.payloadDexName} (${summary.payloadClassCount} classes, ${summary.payloadDexBytes / 1024} KiB)")
    println("  Output: ${outputApk.absolutePath} (${outputApk.length() / (1024 * 1024)} MiB)")
}
