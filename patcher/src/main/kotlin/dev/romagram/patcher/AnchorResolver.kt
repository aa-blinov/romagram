package dev.romagram.patcher

import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import java.io.BufferedInputStream
import java.io.File
import java.util.zip.ZipFile

enum class ResolutionStatus {
    EXACT_UNIQUE,
    REMAPPED_UNIQUE,
    AMBIGUOUS,
    MISSING
}

data class ResolvedTarget(
    val anchor: ClassAnchor,
    val status: ResolutionStatus,
    val resolvedDescriptor: String?,
    val dexName: String?,
    val candidates: List<String> = emptyList(),
    val resolvedMethods: Map<String, String> = emptyMap(),
    val missingMethods: List<String> = emptyList()
)

data class ResolutionReport(
    val targets: List<ResolvedTarget>,
    val scannedClasses: Int,
    val scannedDexFiles: Int,
    val elapsedMs: Long
) {
    val uniqueCount: Int get() = targets.count {
        (it.status == ResolutionStatus.EXACT_UNIQUE || it.status == ResolutionStatus.REMAPPED_UNIQUE) &&
            it.missingMethods.isEmpty()
    }
    val exactCount: Int get() = targets.count { it.status == ResolutionStatus.EXACT_UNIQUE && it.missingMethods.isEmpty() }
    val remappedCount: Int get() = targets.count { it.status == ResolutionStatus.REMAPPED_UNIQUE && it.missingMethods.isEmpty() }
    val ambiguousTargets: List<ResolvedTarget> get() = targets.filter { it.status == ResolutionStatus.AMBIGUOUS }
    val missingTargets: List<ResolvedTarget> get() = targets.filter {
        it.status == ResolutionStatus.MISSING || it.missingMethods.isNotEmpty()
    }
    val allVerifiedUnique: Boolean get() = uniqueCount == targets.size
}

/**
 * Single-pass multi-DEX structural anchor matcher used to verify and port
 * Romagram hook sites across Instagram versions without relying on obfuscated names.
 */
object AnchorResolver {
    fun resolveAll(
        hostApk: File,
        anchors: List<ClassAnchor> = PatchAnchors.ALL_TARGETS,
        ignoreKnownNames: Boolean = true
    ): ResolutionReport {
        val startMs = System.currentTimeMillis()
        require(hostApk.isFile) { "Missing host APK: ${hostApk.absolutePath}" }

        val matchesById = LinkedHashMap<String, MutableList<Pair<String, ClassDef>>>()
        val exactByDesc = if (!ignoreKnownNames) {
            anchors.associateBy { it.knownDescriptor }
        } else {
            emptyMap()
        }
        val unobfuscatedByDesc = anchors.filter { !it.isObfuscated }.associateBy { it.knownDescriptor }
        val obfuscatedAnchors = anchors.filter { it.isObfuscated }
        val allRequiredStrings = HashSet<String>()
        val allRequiredRefs = HashSet<String>()
        val allRequiredConsts = HashSet<Long>()
        for (a in obfuscatedAnchors) {
            allRequiredStrings.addAll(a.requiredStrings)
            allRequiredRefs.addAll(a.requiredExternalRefs)
            allRequiredConsts.addAll(a.requiredWideConsts)
        }

        // Fast inverted index: only inspect bytecode strings/refs/consts when class header passes.
        var scannedDex = 0
        var scannedClasses = 0
        ZipFile(hostApk).use { zf ->
            val dexEntries = zf.entries().asSequence()
                .filter { it.name.matches(Regex("classes[0-9]*\\.dex")) }
                .sortedBy {
                    if (it.name == "classes.dex") 1
                    else it.name.removePrefix("classes").removeSuffix(".dex").toIntOrNull() ?: Int.MAX_VALUE
                }
                .toList()
            scannedDex = dexEntries.size

            for (entry in dexEntries) {
                val raw = zf.getInputStream(entry).use { it.readBytes() }
                val dex = DexBackedDexFile.fromInputStream(null, BufferedInputStream(raw.inputStream()))
                for (cls in dex.classes) {
                    scannedClasses++
                    val desc = cls.type

                    if (!ignoreKnownNames) {
                        val exact = exactByDesc[desc]
                        if (exact != null) {
                            matchesById.getOrPut(exact.id) { ArrayList() }.add(entry.name to cls)
                            continue
                        }
                    }

                    val unobf = unobfuscatedByDesc[desc]
                    if (unobf != null) {
                        matchesById.getOrPut(unobf.id) { ArrayList() }.add(entry.name to cls)
                        continue
                    }

                    // Filter obfuscated anchors by cheap class header attributes first.
                    val fieldCount = countIterable(cls.fields)
                    val methodCount = countIterable(cls.methods)
                    var candidates: MutableList<ClassAnchor>? = null
                    for (a in obfuscatedAnchors) {
                        if (matchesHeader(cls, fieldCount, methodCount, a)) {
                            if (candidates == null) candidates = ArrayList(2)
                            candidates.add(a)
                        }
                    }
                    if (candidates == null) continue

                    // Collect strings, external refs, and wide constants in one pass over instructions.
                    val foundStrings = HashSet<String>()
                    val foundRefs = HashSet<String>()
                    val foundConsts = HashSet<Long>()
                    val needStrings = candidates.any { it.requiredStrings.isNotEmpty() }
                    val needRefs = candidates.any { it.requiredExternalRefs.isNotEmpty() }
                    val needConsts = candidates.any { it.requiredWideConsts.isNotEmpty() }

                    if (needStrings || needRefs || needConsts) {
                        for (m in cls.methods) {
                            val impl = m.implementation ?: continue
                            for (insn in impl.instructions) {
                                if (insn is ReferenceInstruction) {
                                    val ref = insn.reference
                                    if (needStrings && ref is StringReference) {
                                        val s = ref.string
                                        if (s in allRequiredStrings) foundStrings.add(s)
                                    } else if (needRefs && ref is MethodReference) {
                                        val key = "${ref.definingClass}->${ref.name}"
                                        if (key in allRequiredRefs) foundRefs.add(key)
                                    } else if (needRefs && ref is FieldReference) {
                                        val key = "${ref.definingClass}.${ref.name}"
                                        if (key in allRequiredRefs) foundRefs.add(key)
                                    }
                                } else if (needConsts && insn is WideLiteralInstruction) {
                                    val v = insn.wideLiteral
                                    if (v in allRequiredConsts) foundConsts.add(v)
                                } else if (needConsts && insn is NarrowLiteralInstruction) {
                                    val v = insn.narrowLiteral.toLong()
                                    if (v in allRequiredConsts) foundConsts.add(v)
                                }
                            }
                        }
                    }

                    for (a in candidates) {
                        if (!foundStrings.containsAll(a.requiredStrings)) continue
                        if (!foundRefs.containsAll(a.requiredExternalRefs)) continue
                        if (!foundConsts.containsAll(a.requiredWideConsts)) continue
                        if (a.requiredFieldTypeCounts.isNotEmpty() && !matchesFieldTypeCounts(cls, a.requiredFieldTypeCounts)) {
                            continue
                        }
                        if (a.requiredMethods.isNotEmpty() && !hasMethodShapeMatch(cls, a.requiredMethods)) {
                            continue
                        }
                        matchesById.getOrPut(a.id) { ArrayList() }.add(entry.name to cls)
                    }
                }
            }
        }

        val results = anchors.map { anchor ->
            val hits = matchesById[anchor.id].orEmpty()
            val expectedCount = 1 + anchor.additionalKnownDescriptors.size
            val expectedSet = buildSet {
                add(anchor.knownDescriptor)
                addAll(anchor.additionalKnownDescriptors)
            }
            when {
                hits.size < expectedCount -> ResolvedTarget(
                    anchor = anchor,
                    status = ResolutionStatus.MISSING,
                    resolvedDescriptor = if (hits.isNotEmpty()) hits.joinToString(",") { it.second.type } else null,
                    dexName = hits.firstOrNull()?.first,
                    missingMethods = anchor.requiredMethods.flatMap { listOf(it.siteId) + it.additionalSiteIds }
                )
                hits.size > expectedCount -> ResolvedTarget(
                    anchor = anchor,
                    status = ResolutionStatus.AMBIGUOUS,
                    resolvedDescriptor = null,
                    dexName = null,
                    candidates = hits.map { "${it.second.type}@${it.first}" }
                )
                else -> {
                    val resolvedMethods = LinkedHashMap<String, String>()
                    val missingMethods = LinkedHashSet<String>()
                    for ((_, cls) in hits) {
                        val (rm, mm) = resolveMethods(cls, anchor.requiredMethods, ignoreKnownNames)
                        resolvedMethods.putAll(rm)
                        missingMethods.addAll(mm)
                    }
                    val actualSet = hits.map { it.second.type }.toSet()
                    val status = if (actualSet == expectedSet) {
                        ResolutionStatus.EXACT_UNIQUE
                    } else {
                        ResolutionStatus.REMAPPED_UNIQUE
                    }
                    ResolvedTarget(
                        anchor = anchor,
                        status = status,
                        resolvedDescriptor = hits.joinToString(",") { it.second.type },
                        dexName = hits.map { it.first }.distinct().joinToString(","),
                        resolvedMethods = resolvedMethods,
                        missingMethods = missingMethods.toList()
                    )
                }
            }
        }

        return ResolutionReport(
            targets = results,
            scannedClasses = scannedClasses,
            scannedDexFiles = scannedDex,
            elapsedMs = System.currentTimeMillis() - startMs
        )
    }

    /** In-memory helper for unit tests over synthetic ClassDefs. */
    fun matchClassesInMemory(
        classes: Collection<ClassDef>,
        anchors: List<ClassAnchor>,
        ignoreKnownNames: Boolean = true
    ): ResolutionReport {
        val startMs = System.currentTimeMillis()
        val results = ArrayList<ResolvedTarget>(anchors.size)
        for (anchor in anchors) {
            val hits = classes.filter { cls ->
                if (!ignoreKnownNames && cls.type == anchor.knownDescriptor) return@filter true
                if (!anchor.isObfuscated) return@filter cls.type == anchor.knownDescriptor
                val fc = countIterable(cls.fields)
                val mc = countIterable(cls.methods)
                if (!matchesHeader(cls, fc, mc, anchor)) return@filter false
                val strs = HashSet<String>()
                val refs = HashSet<String>()
                val consts = HashSet<Long>()
                for (m in cls.methods) {
                    val impl = m.implementation ?: continue
                    for (insn in impl.instructions) {
                        if (insn is ReferenceInstruction) {
                            when (val ref = insn.reference) {
                                is StringReference -> strs.add(ref.string)
                                is MethodReference -> refs.add("${ref.definingClass}->${ref.name}")
                                is FieldReference -> refs.add("${ref.definingClass}.${ref.name}")
                            }
                        } else if (insn is WideLiteralInstruction) {
                            consts.add(insn.wideLiteral)
                        } else if (insn is NarrowLiteralInstruction) {
                            consts.add(insn.narrowLiteral.toLong())
                        }
                    }
                }
                strs.containsAll(anchor.requiredStrings) &&
                    refs.containsAll(anchor.requiredExternalRefs) &&
                    consts.containsAll(anchor.requiredWideConsts) &&
                    matchesFieldTypeCounts(cls, anchor.requiredFieldTypeCounts) &&
                    hasMethodShapeMatch(cls, anchor.requiredMethods)
            }
            val expectedCount = 1 + anchor.additionalKnownDescriptors.size
            val expectedSet = buildSet {
                add(anchor.knownDescriptor)
                addAll(anchor.additionalKnownDescriptors)
            }
            val target = when {
                hits.size < expectedCount -> ResolvedTarget(
                    anchor = anchor,
                    status = ResolutionStatus.MISSING,
                    resolvedDescriptor = if (hits.isNotEmpty()) hits.joinToString(",") { it.type } else null,
                    dexName = if (hits.isNotEmpty()) "memory" else null,
                    missingMethods = anchor.requiredMethods.flatMap { listOf(it.siteId) + it.additionalSiteIds }
                )
                hits.size > expectedCount -> ResolvedTarget(
                    anchor = anchor,
                    status = ResolutionStatus.AMBIGUOUS,
                    resolvedDescriptor = null,
                    dexName = null,
                    candidates = hits.map { it.type }
                )
                else -> {
                    val resolvedMethods = LinkedHashMap<String, String>()
                    val missingMethods = LinkedHashSet<String>()
                    for (cls in hits) {
                        val (rm, mm) = resolveMethods(cls, anchor.requiredMethods, ignoreKnownNames)
                        resolvedMethods.putAll(rm)
                        missingMethods.addAll(mm)
                    }
                    val actualSet = hits.map { it.type }.toSet()
                    ResolvedTarget(
                        anchor = anchor,
                        status = if (actualSet == expectedSet) ResolutionStatus.EXACT_UNIQUE else ResolutionStatus.REMAPPED_UNIQUE,
                        resolvedDescriptor = hits.joinToString(",") { it.type },
                        dexName = "memory",
                        resolvedMethods = resolvedMethods,
                        missingMethods = missingMethods.toList()
                    )
                }
            }
            results.add(target)
        }
        return ResolutionReport(results, classes.size, 1, System.currentTimeMillis() - startMs)
    }

    private fun matchesHeader(cls: ClassDef, fieldCount: Int, methodCount: Int, anchor: ClassAnchor): Boolean {
        anchor.requiredSuperclass?.let { if (cls.superclass != it) return false }
        if (anchor.requiredInterfaces.isNotEmpty() && !cls.interfaces.containsAll(anchor.requiredInterfaces)) return false
        anchor.requiredFieldCountRange?.let { if (fieldCount !in it) return false }
        anchor.requiredMethodCountRange?.let { if (methodCount !in it) return false }
        return true
    }

    private fun matchesFieldTypeCounts(cls: ClassDef, required: Map<String, Int>): Boolean {
        if (required.isEmpty()) return true
        val counts = HashMap<String, Int>()
        for (f in cls.fields) {
            counts[f.type] = (counts[f.type] ?: 0) + 1
        }
        for ((type, minCount) in required) {
            if ((counts[type] ?: 0) < minCount) return false
        }
        return true
    }

    private fun hasMethodShapeMatch(cls: ClassDef, required: List<MethodAnchor>): Boolean {
        for (ma in required) {
            if (ma.optionalOverride) continue
            val found = cls.methods.any { m -> methodMatchesAnchor(m, ma, ignoreKnownNames = true) }
            if (!found) return false
        }
        return true
    }

    private fun resolveMethods(
        cls: ClassDef,
        anchors: List<MethodAnchor>,
        ignoreKnownNames: Boolean
    ): Pair<Map<String, String>, List<String>> {
        val resolved = LinkedHashMap<String, String>()
        val missing = ArrayList<String>()
        for (ma in anchors) {
            val exact = cls.methods.firstOrNull { m ->
                m.name == ma.knownName &&
                    m.returnType == ma.knownReturnType &&
                    m.parameterTypes.map(CharSequence::toString) == ma.knownParams
            }
            val match = if (!ignoreKnownNames && exact != null) {
                exact
            } else {
                cls.methods.firstOrNull { m -> methodMatchesAnchor(m, ma, ignoreKnownNames) }
            }
            if (match != null) {
                resolved[ma.siteId] = "${match.name}(${match.parameterTypes.joinToString("")})${match.returnType}"
            } else if (ma.optionalOverride) {
                resolved[ma.siteId] = "${ma.knownName}(${ma.knownParams.joinToString("")})${ma.knownReturnType}[override]"
            } else {
                missing.add(ma.siteId)
            }
        }
        return resolved to missing
    }

    private fun methodMatchesAnchor(m: Method, ma: MethodAnchor, ignoreKnownNames: Boolean): Boolean {
        if (ma.matchKnownNameWhenUnobfuscated && m.name != ma.knownName) return false
        if (!ignoreKnownNames && m.name != ma.knownName) return false
        if (ma.isStatic != null) {
            val isStatic = (m.accessFlags and AccessFlags.STATIC.value) != 0
            if (isStatic != ma.isStatic) return false
        }
        if (ma.knownName == "<init>") return true
        if (m.parameterTypes.size != ma.requiredParamCount) return false
        if (!ma.knownReturnType.startsWith("LX/") && m.returnType != ma.knownReturnType) return false
        if (ma.requiredStrings.isNotEmpty()) {
            val impl = m.implementation ?: return false
            val found = HashSet<String>()
            for (insn in impl.instructions) {
                if (insn is ReferenceInstruction && insn.reference is StringReference) {
                    val s = (insn.reference as StringReference).string
                    if (s in ma.requiredStrings) found.add(s)
                }
            }
            if (!found.containsAll(ma.requiredStrings)) return false
        }
        return true
    }

    private fun countIterable(it: Iterable<*>): Int {
        var n = 0
        for (@Suppress("UNUSED_VARIABLE") x in it) n++
        return n
    }
}
