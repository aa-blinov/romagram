package dev.romagram.patcher

import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.Annotation
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.DualReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodProtoReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.Reference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import com.android.tools.smali.dexlib2.iface.value.AnnotationEncodedValue
import com.android.tools.smali.dexlib2.iface.value.ArrayEncodedValue
import com.android.tools.smali.dexlib2.iface.value.EncodedValue
import com.android.tools.smali.dexlib2.iface.value.EnumEncodedValue
import com.android.tools.smali.dexlib2.iface.value.FieldEncodedValue
import com.android.tools.smali.dexlib2.iface.value.MethodEncodedValue
import com.android.tools.smali.dexlib2.iface.value.TypeEncodedValue
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore
import com.android.tools.smali.dexlib2.writer.pool.DexPool
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.ArrayDeque
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class PatchSummary(
    val patchedDexFiles: List<String>,
    val appliedHooks: Int,
    val expectedHooks: Int,
    val payloadDexName: String,
    val payloadClassCount: Int,
    val payloadDexBytes: Int,
    val elapsedMs: Long
)

object ApkPatcher {
    private const val META_PATH = "assets/secondary-program-dex-jars/metadata.txt"
    private const val MANIFEST_PATH = "assets/secondary-program-dex-jars/dex_manifest.txt"
    private const val BASELINE_PROF_PATH = "assets/dexopt/baseline.prof"
    private const val BASELINE_PROFM_PATH = "assets/dexopt/baseline.profm"
    private const val PAYLOAD_DEX_NAME = "classes33.dex"
    private const val CANARY_CLASS_DOT = "secondary.dex32.Canary"
    private const val CANARY_DESCRIPTOR = "Lsecondary/dex32/Canary;"

    fun patch(hostApk: File, moduleApk: File, outputApk: File): PatchSummary {
        val startMs = System.currentTimeMillis()
        require(hostApk.isFile) { "Missing host APK: ${hostApk.absolutePath}" }
        require(moduleApk.isFile) { "Missing module APK: ${moduleApk.absolutePath}" }

        val patcher = InstagramPatches()
        val patchedDexBytes = LinkedHashMap<String, ByteArray>()
        val dexSha1ByName = LinkedHashMap<String, String>()
        val dexRemaps = LinkedHashMap<String, BaselineProfileFilter.DexRemap>()
        val untouchedDexInfo = LinkedHashMap<String, BaselineProfileFilter.UntouchedDexInfo>()
        val hostClasses = HashSet<String>(131072)

        val hostZip = ZipFile(hostApk)
        hostZip.use { zf ->
            val dexEntries = zf.entries().asSequence()
                .filter { it.name.matches(Regex("classes[0-9]*\\.dex")) }
                .sortedBy { dexOrdinal(it.name) }
                .toList()

            println("Scanning ${dexEntries.size} host DEX file(s)...")
            for (entry in dexEntries) {
                val raw = zf.getInputStream(entry).use { it.readBytes() }
                val dex = DexBackedDexFile.fromInputStream(null, BufferedInputStream(raw.inputStream()))
                for (cls in dex.classes) {
                    hostClasses.add(cls.type)
                }
                val needsPatch = dex.classes.any { it.type in patcher.targetClasses }
                if (!needsPatch) {
                    dexSha1ByName[entry.name] = sha1Hex(raw)
                    val types = Array(dex.typeSection.size) { i -> dex.typeSection[i] }
                    untouchedDexInfo[entry.name] = BaselineProfileFilter.UntouchedDexInfo(
                        crc32 = entry.crc.toInt(),
                        numMethodIds = dex.methodSection.size,
                        numTypeIds = types.size,
                        typeIdToClassDefIdx = buildTypeIdToClassDefIdx(dex, types)
                    )
                    continue
                }

                val (oldTypes, oldMethods) = extractDexTables(dex)
                val pool = DexPool(dex.opcodes)
                var countInDex = 0
                for (cls in dex.classes) {
                    if (cls.type in patcher.targetClasses) {
                        val patched = patcher.patchClass(cls)
                        pool.internClass(patched)
                        countInDex++
                    } else {
                        pool.internClass(cls)
                    }
                }
                val outStore = MemoryDataStore(raw.size + 65536)
                pool.writeTo(outStore)
                val patchedBytes = outStore.data.copyOf(outStore.size)
                patchedDexBytes[entry.name] = patchedBytes
                dexSha1ByName[entry.name] = sha1Hex(patchedBytes)

                val patchedDex = DexBackedDexFile.fromInputStream(null, BufferedInputStream(patchedBytes.inputStream()))
                val (newTypes, newMethods) = extractDexTables(patchedDex)
                val newTypeMap = HashMap<String, Int>(newTypes.size * 2)
                for (i in newTypes.indices) newTypeMap.putIfAbsent(newTypes[i], i)
                val newMethodMap = HashMap<String, Int>(newMethods.size * 2)
                for (i in newMethods.indices) newMethodMap.putIfAbsent(newMethods[i], i)
                val newCrc = CRC32().apply { update(patchedBytes) }.value.toInt()
                dexRemaps[entry.name] = BaselineProfileFilter.DexRemap(
                    oldCrc32 = entry.crc.toInt(),
                    newCrc32 = newCrc,
                    oldTypeDescriptors = oldTypes,
                    oldMethodKeys = oldMethods,
                    newTypeIndexByDescriptor = newTypeMap,
                    newMethodIndexByKey = newMethodMap,
                    newNumMethodIds = newMethods.size,
                    newNumTypeIds = newTypes.size,
                    newTypeIdToClassDefIdx = buildTypeIdToClassDefIdx(patchedDex, newTypes)
                )
                println("  Patched ${entry.name}: $countInDex class(es) (${raw.size / 1024} -> ${outStore.size / 1024} KiB)")
            }

            patcher.verifyAllApplied()

            val (payloadBytes, payloadClassCount) = buildPayloadDex(moduleApk, hostClasses)
            println("Built $PAYLOAD_DEX_NAME: $payloadClassCount class(es), ${payloadBytes.size / 1024} KiB")

            val metadataBytes = updateMetadata(
                zf.getInputStream(zf.getEntry(META_PATH)).use { it.readBytes() },
                dexSha1ByName,
                sha1Hex(payloadBytes)
            )
            val manifestBytes = updateDexManifest(
                zf.getInputStream(zf.getEntry(MANIFEST_PATH)).use { it.readBytes() }
            )
            val payloadProfile = buildPayloadBaselineProfile(payloadBytes)
            println("Built $PAYLOAD_DEX_NAME baseline profile: ${payloadProfile.classTypeIndices.size} class(es), ${payloadProfile.hotMethodIndices.size} hot method(s)")
            val filteredProfile = zf.getEntry(BASELINE_PROF_PATH)?.let { entry ->
                val rawProf = zf.getInputStream(entry).use { it.readBytes() }
                BaselineProfileFilter.remapAndFilterP010WithInfo(
                    original = rawProf,
                    remaps = dexRemaps,
                    untouchedDexInfo = untouchedDexInfo,
                    syntheticEntries = listOf(payloadProfile)
                )
            }
            if (filteredProfile != null) {
                val untouched = filteredProfile.keptDexCount - filteredProfile.remappedDexCount - filteredProfile.syntheticDexCount
                println("Updated $BASELINE_PROF_PATH: kept ${filteredProfile.keptDexCount}/${filteredProfile.totalDexCount} DEX entries ($untouched untouched, ${filteredProfile.remappedDexCount} remapped, ${filteredProfile.syntheticDexCount} payload, ${filteredProfile.bytes.size / 1024} KiB)")
                val profm = filteredProfile.profmBytes
                if (profm != null) {
                    println("Updated $BASELINE_PROFM_PATH: ${profm.size / 1024} KiB (${filteredProfile.keptDexCount} DEX entries)")
                } else {
                    println("Dropped $BASELINE_PROFM_PATH (could not build M002 metadata)")
                }
            } else {
                println("Dropped $BASELINE_PROF_PATH (missing or incompatible)")
            }

            outputApk.parentFile?.mkdirs()
            ZipOutputStream(FileOutputStream(outputApk)).use { zos ->
                zos.setLevel(Deflater.BEST_COMPRESSION)
                var wroteProfm = false
                val entries = zf.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val name = entry.name
                    if (shouldDropEntry(name)) continue
                    if (name == BASELINE_PROF_PATH) {
                        if (filteredProfile != null) {
                            writeEntry(zos, name, filteredProfile.bytes, ZipEntry.STORED)
                        }
                        continue
                    }
                    if (name == BASELINE_PROFM_PATH) {
                        val profm = filteredProfile?.profmBytes
                        if (profm != null) {
                            writeEntry(zos, name, profm, ZipEntry.STORED)
                            wroteProfm = true
                        }
                        continue
                    }
                    val replacement = when (name) {
                        META_PATH -> metadataBytes
                        MANIFEST_PATH -> manifestBytes
                        else -> patchedDexBytes[name]
                    }
                    if (replacement != null) {
                        writeEntry(zos, name, replacement, entry.method)
                    } else {
                        val bytes = zf.getInputStream(entry).use { it.readBytes() }
                        val targetMethod = if (name.startsWith("assets/graphics/") && entry.method == ZipEntry.STORED) {
                            ZipEntry.DEFLATED
                        } else {
                            entry.method
                        }
                        writeEntry(zos, name, bytes, targetMethod)
                    }
                }
                if (!wroteProfm) {
                    filteredProfile?.profmBytes?.let { writeEntry(zos, BASELINE_PROFM_PATH, it, ZipEntry.STORED) }
                }
                // Match host classes32.dex compression mode for classes33.dex.
                val dexMethod = zf.getEntry("classes32.dex")?.method ?: ZipEntry.DEFLATED
                writeEntry(zos, PAYLOAD_DEX_NAME, payloadBytes, dexMethod)
            }

            val elapsed = System.currentTimeMillis() - startMs
            return PatchSummary(
                patchedDexFiles = patchedDexBytes.keys.toList(),
                appliedHooks = patcher.appliedCount(),
                expectedHooks = patcher.expectedSites.size,
                payloadDexName = PAYLOAD_DEX_NAME,
                payloadClassCount = payloadClassCount,
                payloadDexBytes = payloadBytes.size,
                elapsedMs = elapsed
            )
        }
    }

    private fun buildPayloadDex(moduleApk: File, hostClasses: Set<String>): Pair<ByteArray, Int> {
        val moduleClasses = LinkedHashMap<String, ClassDef>()
        ZipFile(moduleApk).use { zf ->
            val dexEntries = zf.entries().asSequence()
                .filter { it.name.matches(Regex("classes[0-9]*\\.dex")) }
                .sortedBy { dexOrdinal(it.name) }
                .toList()
            for (entry in dexEntries) {
                val raw = zf.getInputStream(entry).use { it.readBytes() }
                val dex = DexBackedDexFile.fromInputStream(null, BufferedInputStream(raw.inputStream()))
                for (cls in dex.classes) {
                    moduleClasses.putIfAbsent(cls.type, cls)
                }
            }
        }

        val selected = selectReachablePayloadClasses(moduleClasses, hostClasses)
        val pool = DexPool(Opcodes.forApi(28))
        for (cls in selected) {
            pool.internClass(cls)
        }
        val canary = DexPatchPrimitives.buildCanaryClass(CANARY_DESCRIPTOR)
        pool.internClass(canary)

        val store = MemoryDataStore(512 * 1024)
        pool.writeTo(store)
        return store.data.copyOf(store.size) to (selected.size + 1)
    }

    internal fun selectReachablePayloadClasses(
        moduleClasses: Map<String, ClassDef>,
        hostClasses: Set<String>
    ): List<ClassDef> {
        val selected = LinkedHashMap<String, ClassDef>()
        val queue = ArrayDeque<ClassDef>()

        // Seed with all native Romagram runtime classes (excluding Xposed & DexKit helpers).
        for (cls in moduleClasses.values) {
            val t = cls.type
            if (t.startsWith("Ldev/romagram/mod/") &&
                !t.startsWith("Ldev/romagram/mod/RomagramHook") &&
                !t.startsWith("Ldev/romagram/mod/DexTarget")
            ) {
                if (selected.putIfAbsent(t, cls) == null) {
                    queue.addLast(cls)
                }
            }
        }

        val deps = HashSet<String>()
        while (queue.isNotEmpty()) {
            val cls = queue.removeFirst()
            deps.clear()
            collectReferencedTypes(cls, deps)
            for (raw in deps) {
                val dep = normalizeClassDescriptor(raw) ?: continue
                if (dep.startsWith("Lde/robv/android/xposed/") || dep.startsWith("Lorg/luckypray/dexkit/")) {
                    throw IllegalStateException("Forbidden dependency reachable from native payload: $dep")
                }
                if (dep !in hostClasses && dep !in selected) {
                    val target = moduleClasses[dep] ?: continue
                    selected[dep] = target
                    queue.addLast(target)
                }
            }
        }

        return selected.values.toList()
    }

    private fun normalizeClassDescriptor(raw: String?): String? {
        if (raw.isNullOrEmpty()) return null
        val trimmed = raw.trimStart('[')
        return if (trimmed.startsWith('L')) trimmed else null
    }

    private fun collectReferencedTypes(cls: ClassDef, out: MutableSet<String>) {
        cls.superclass?.let(out::add)
        out.addAll(cls.interfaces)
        collectAnnotations(cls.annotations, out)

        for (field in cls.fields) {
            out.add(field.type)
            collectAnnotations(field.annotations, out)
            field.initialValue?.let { collectEncodedValue(it, out) }
        }

        for (method in cls.methods) {
            out.add(method.returnType)
            for (paramType in method.parameterTypes) {
                out.add(paramType.toString())
            }
            for (param in method.parameters) {
                collectAnnotations(param.annotations, out)
            }
            collectAnnotations(method.annotations, out)

            val impl = method.implementation ?: continue
            for (insn in impl.instructions) {
                if (insn is ReferenceInstruction) {
                    collectReference(insn.reference, out)
                }
                if (insn is DualReferenceInstruction) {
                    collectReference(insn.reference2, out)
                }
            }
            for (tb in impl.tryBlocks) {
                for (handler in tb.exceptionHandlers) {
                    handler.exceptionType?.let(out::add)
                }
            }
        }
    }

    private fun collectReference(ref: Reference?, out: MutableSet<String>) {
        when (ref) {
            is TypeReference -> out.add(ref.type)
            is FieldReference -> {
                out.add(ref.definingClass)
                out.add(ref.type)
            }
            is MethodReference -> {
                out.add(ref.definingClass)
                out.add(ref.returnType)
                for (p in ref.parameterTypes) {
                    out.add(p.toString())
                }
            }
            is MethodProtoReference -> {
                out.add(ref.returnType)
                for (p in ref.parameterTypes) {
                    out.add(p.toString())
                }
            }
        }
    }

    private fun collectAnnotations(annotations: Set<Annotation>, out: MutableSet<String>) {
        for (ann in annotations) {
            out.add(ann.type)
            for (el in ann.elements) {
                collectEncodedValue(el.value, out)
            }
        }
    }

    private fun collectEncodedValue(value: EncodedValue, out: MutableSet<String>) {
        when (value) {
            is TypeEncodedValue -> out.add(value.value)
            is FieldEncodedValue -> {
                out.add(value.value.definingClass)
                out.add(value.value.type)
            }
            is MethodEncodedValue -> {
                out.add(value.value.definingClass)
                out.add(value.value.returnType)
                for (p in value.value.parameterTypes) {
                    out.add(p.toString())
                }
            }
            is EnumEncodedValue -> {
                out.add(value.value.definingClass)
                out.add(value.value.type)
            }
            is AnnotationEncodedValue -> {
                out.add(value.type)
                for (el in value.elements) {
                    collectEncodedValue(el.value, out)
                }
            }
            is ArrayEncodedValue -> {
                for (item in value.value) {
                    collectEncodedValue(item, out)
                }
            }
        }
    }

    internal fun updateMetadata(
        original: ByteArray,
        dexSha1ByName: Map<String, String>,
        payloadSha1: String
    ): ByteArray {
        val lines = original.toString(Charsets.UTF_8).lines().toMutableList()
        val missing = ArrayList<String>()
        var foundPayload = false
        for (i in lines.indices) {
            val line = lines[i].trim()
            if (line.isEmpty() || line.startsWith(".")) continue
            val parts = line.split(' ')
            if (parts.size >= 3) {
                val dexName = parts[0]
                if (dexName == PAYLOAD_DEX_NAME) {
                    lines[i] = "$PAYLOAD_DEX_NAME $payloadSha1 ${parts[2]}"
                    foundPayload = true
                } else {
                    val updatedSha1 = dexSha1ByName[dexName]
                    if (updatedSha1 != null) {
                        lines[i] = "$dexName $updatedSha1 ${parts[2]}"
                    } else {
                        missing.add(dexName)
                    }
                }
            }
        }
        check(missing.isEmpty()) { "Missing SHA-1 for metadata.txt DEX entries: $missing" }
        val cleaned = lines.dropLastWhile { it.isEmpty() }.toMutableList()
        if (!foundPayload) {
            cleaned.add("$PAYLOAD_DEX_NAME $payloadSha1 $CANARY_CLASS_DOT")
        }
        return (cleaned.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8)
    }

    private fun updateDexManifest(original: ByteArray): ByteArray {
        val text = original.toString(Charsets.UTF_8).trimEnd('\n', '\r')
        val entry = "$CANARY_DESCRIPTOR,ordinal=32,coldstart=1,extended=0,primary=0,scroll=0,background=0"
        return if (text.contains(CANARY_DESCRIPTOR)) {
            (text + "\n").toByteArray(Charsets.UTF_8)
        } else {
            (text + "\n" + entry + "\n").toByteArray(Charsets.UTF_8)
        }
    }

    private fun shouldDropEntry(name: String): Boolean {
        if (name.startsWith("META-INF/")) {
            val upper = name.uppercase()
            if (upper.endsWith(".SF") || upper.endsWith(".RSA") ||
                upper.endsWith(".DSA") || upper.endsWith(".EC") ||
                upper == "META-INF/MANIFEST.MF"
            ) return true
        }
        return false
    }

    private fun writeEntry(zos: ZipOutputStream, name: String, data: ByteArray, method: Int) {
        val entry = ZipEntry(name)
        entry.time = 0L
        if (method == ZipEntry.STORED) {
            entry.method = ZipEntry.STORED
            entry.size = data.size.toLong()
            entry.compressedSize = data.size.toLong()
            val crc = CRC32()
            crc.update(data)
            entry.crc = crc.value
        } else {
            entry.method = ZipEntry.DEFLATED
        }
        zos.putNextEntry(entry)
        zos.write(data)
        zos.closeEntry()
    }

    private fun buildPayloadBaselineProfile(payloadBytes: ByteArray): BaselineProfileFilter.SyntheticDexProfile {
        val dex = DexBackedDexFile.fromInputStream(null, BufferedInputStream(payloadBytes.inputStream()))
        val (types, methods) = extractDexTables(dex)
        val typeIdxByDesc = HashMap<String, Int>(types.size * 2)
        for (i in types.indices) typeIdxByDesc.putIfAbsent(types[i], i)
        val methodIdxByKey = HashMap<String, Int>(methods.size * 2)
        for (i in methods.indices) methodIdxByKey.putIfAbsent(methods[i], i)

        val hotClasses = ArrayList<Int>()
        val hotMethods = ArrayList<Int>()
        for (cls in dex.classes) {
            val t = cls.type
            if (!t.startsWith("Ldev/romagram/mod/")) continue
            if (t == "Ldev/romagram/mod/BrandAssets;" || t.startsWith("Ldev/romagram/mod/SettingsDialog")) continue
            typeIdxByDesc[t]?.let(hotClasses::add)
            for (m in cls.directMethods) {
                if (m.implementation == null) continue
                methodIdxByKey[fullMethodKey(m)]?.let(hotMethods::add)
            }
            for (m in cls.virtualMethods) {
                if (m.implementation == null) continue
                methodIdxByKey[fullMethodKey(m)]?.let(hotMethods::add)
            }
        }
        check(hotMethods.isNotEmpty()) { "Payload baseline profile matched 0 hot methods" }
        val crc = CRC32().apply { update(payloadBytes) }.value.toInt()
        val midArray = hotMethods.toIntArray()
        return BaselineProfileFilter.SyntheticDexProfile(
            dexName = PAYLOAD_DEX_NAME,
            dexCrc32 = crc,
            numMethodIds = methods.size,
            classTypeIndices = hotClasses.toIntArray(),
            hotMethodIndices = midArray,
            startupMethodIndices = midArray,
            postStartupMethodIndices = midArray,
            numTypeIds = types.size,
            typeIdToClassDefIdx = buildTypeIdToClassDefIdx(dex, types)
        )
    }

    private fun buildTypeIdToClassDefIdx(dex: DexBackedDexFile, typeDescs: Array<String>): IntArray {
        val typeIdxByDesc = HashMap<String, Int>(typeDescs.size * 2)
        for (i in typeDescs.indices) typeIdxByDesc.putIfAbsent(typeDescs[i], i)
        val map = IntArray(typeDescs.size) { -1 }
        var cdefIdx = 0
        for (cls in dex.classes) {
            val tid = typeIdxByDesc[cls.type]
            if (tid != null && tid in map.indices) {
                map[tid] = cdefIdx
            }
            cdefIdx++
        }
        return map
    }

    private fun fullMethodKey(m: MethodReference): String = buildString(64) {
        append(m.definingClass)
        append("->")
        append(m.name)
        append('(')
        for (p in m.parameterTypes) append(p)
        append(')')
        append(m.returnType)
    }

    private fun extractDexTables(dex: DexBackedDexFile): Pair<Array<String>, Array<String>> {
        val types = dex.typeSection
        val typeDescs = Array(types.size) { i -> types[i] }
        val methods = dex.methodSection
        val methodKeys = Array(methods.size) { i -> fullMethodKey(methods[i]) }
        return typeDescs to methodKeys
    }

    private fun dexOrdinal(name: String): Int {
        if (name == "classes.dex") return 1
        return name.removePrefix("classes").removeSuffix(".dex").toIntOrNull() ?: Int.MAX_VALUE
    }

    private fun sha1Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            sb.append("0123456789abcdef"[v ushr 4])
            sb.append("0123456789abcdef"[v and 0x0F])
        }
        return sb.toString()
    }
}
