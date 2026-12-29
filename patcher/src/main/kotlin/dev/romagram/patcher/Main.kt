package dev.romagram.patcher

import java.io.File

fun main(args: Array<String>) {
    if (args.size == 2 && (args[0] == "--verify-anchors" || args[0] == "--resolve-anchors")) {
        val verifyOnly = args[0] == "--verify-anchors"
        val hostApk = File(args[1])
        val report = AnchorResolver.resolveAll(hostApk, PatchAnchors.ALL_TARGETS, ignoreKnownNames = true)
        println(
            "ANCHOR SCAN: ${report.scannedClasses} classes across ${report.scannedDexFiles} DEXs in ${report.elapsedMs}ms"
        )
        println(
            "  Unique: ${report.uniqueCount}/${report.targets.size} " +
                "(exact=${report.exactCount}, remapped=${report.remappedCount}, " +
                "ambiguous=${report.ambiguousTargets.size}, missing=${report.missingTargets.size})"
        )
        if (!verifyOnly) {
            for (t in report.targets) {
                val dest = t.resolvedDescriptor ?: t.candidates.joinToString(",")
                println("  [${t.status}] ${t.anchor.id}: ${t.anchor.knownDescriptor} -> $dest (${t.dexName ?: "-"})")
            }
        } else {
            for (t in report.ambiguousTargets) {
                println("  [AMBIGUOUS] ${t.anchor.id} (${t.anchor.knownDescriptor}): ${t.candidates}")
            }
            for (t in report.missingTargets) {
                println("  [MISSING] ${t.anchor.id} (${t.anchor.knownDescriptor}) missingMethods=${t.missingMethods}")
            }
        }
        if (verifyOnly && (!report.allVerifiedUnique || report.remappedCount > 0)) {
            kotlin.system.exitProcess(2)
        }
        if (!verifyOnly && !report.allVerifiedUnique) {
            kotlin.system.exitProcess(2)
        }
        return
    }

    if (args.size != 3) {
        System.err.println("Usage: patcher <host-apk> <module-apk> <output-unsigned-apk>")
        System.err.println("   or: patcher --verify-anchors <host-apk>")
        System.err.println("   or: patcher --resolve-anchors <host-apk>")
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
