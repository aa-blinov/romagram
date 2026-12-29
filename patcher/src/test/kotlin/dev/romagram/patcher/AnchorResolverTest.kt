package dev.romagram.patcher

import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MethodImplementationBuilder
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableStringReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnchorResolverTest {
    private fun makeClassWithString(desc: String, methodName: String, str: String, isStatic: Boolean = false): ImmutableClassDef {
        val b = MethodImplementationBuilder(2)
        b.addInstruction(BuilderInstruction21c(Opcode.CONST_STRING, 0, ImmutableStringReference(str)))
        b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        val flags = AccessFlags.PUBLIC.value or if (isStatic) AccessFlags.STATIC.value else 0
        val method = ImmutableMethod(
            desc,
            methodName,
            emptyList(),
            "V",
            flags,
            emptySet(),
            emptySet(),
            b.methodImplementation
        )
        return ImmutableClassDef(
            desc,
            AccessFlags.PUBLIC.value,
            "Ljava/lang/Object;",
            emptyList(),
            null,
            emptySet(),
            emptyList(),
            emptyList(),
            if (isStatic) listOf(method) else emptyList(),
            if (isStatic) emptyList() else listOf(method)
        )
    }

    @Test
    fun allPatchClassesAndSitesHaveAnchorSpecs() {
        val patches = InstagramPatches()
        assertEquals(
            "PatchAnchors.ALL_CLASSES must match InstagramPatches.targetClasses",
            patches.targetClasses,
            PatchAnchors.ALL_CLASSES
        )
        assertEquals(
            "PatchAnchors.ALL_SITE_IDS must match InstagramPatches.expectedSites",
            patches.expectedSites,
            PatchAnchors.ALL_SITE_IDS
        )
        for (anchor in PatchAnchors.ALL_TARGETS) {
            if (anchor.isObfuscated) {
                val hasStructural = anchor.requiredStrings.isNotEmpty() ||
                    anchor.requiredExternalRefs.isNotEmpty() ||
                    anchor.requiredWideConsts.isNotEmpty() ||
                    anchor.requiredFieldTypeCounts.isNotEmpty()
                assertTrue("Obfuscated anchor ${anchor.id} must have structural criteria", hasStructural)
            }
        }
    }

    @Test
    fun resolvesRemappedObfuscatedClassUniquely() {
        val anchor = ClassAnchor(
            id = "SampleService",
            knownDescriptor = "LX/0AAA;",
            requiredStrings = setOf("unique_anchor_token"),
            requiredMethods = listOf(
                MethodAnchor("SampleService.run", "A01", emptyList(), "V", isStatic = false, matchKnownNameWhenUnobfuscated = false)
            )
        )
        val classes = listOf(
            makeClassWithString("LX/9ZZZ;", "B09", "unique_anchor_token"),
            makeClassWithString("LX/0BBB;", "A01", "something_else")
        )
        val report = AnchorResolver.matchClassesInMemory(classes, listOf(anchor), ignoreKnownNames = true)
        assertEquals(1, report.uniqueCount)
        assertEquals(1, report.remappedCount)
        assertEquals(ResolutionStatus.REMAPPED_UNIQUE, report.targets[0].status)
        assertEquals("LX/9ZZZ;", report.targets[0].resolvedDescriptor)
        assertTrue(report.targets[0].missingMethods.isEmpty())
    }

    @Test
    fun detectsAmbiguousAndMissingTargets() {
        val anchorAmbig = ClassAnchor(
            id = "Dup",
            knownDescriptor = "LX/0AAA;",
            requiredStrings = setOf("shared_str")
        )
        val anchorMissing = ClassAnchor(
            id = "Gone",
            knownDescriptor = "LX/0CCC;",
            requiredStrings = setOf("never_exists")
        )
        val classes = listOf(
            makeClassWithString("LX/1111;", "A00", "shared_str"),
            makeClassWithString("LX/2222;", "A00", "shared_str")
        )
        val report = AnchorResolver.matchClassesInMemory(classes, listOf(anchorAmbig, anchorMissing), ignoreKnownNames = true)
        assertEquals(0, report.uniqueCount)
        assertEquals(1, report.ambiguousTargets.size)
        assertEquals(1, report.missingTargets.size)
        assertEquals(ResolutionStatus.AMBIGUOUS, report.targets[0].status)
        assertEquals(ResolutionStatus.MISSING, report.targets[1].status)
    }

    @Test
    fun resolvesMultiClassAnchorWithAdditionalDescriptors() {
        val anchor = ClassAnchor(
            id = "PairHelper",
            knownDescriptor = "LX/0AAA;",
            additionalKnownDescriptors = setOf("LX/0BBB;"),
            requiredStrings = setOf("pair_anchor_token"),
            requiredMethods = listOf(
                MethodAnchor("PairHelper.a", "A00", emptyList(), "V", isStatic = false, matchKnownNameWhenUnobfuscated = false, additionalSiteIds = listOf("PairHelper.b"))
            )
        )
        val classes = listOf(
            makeClassWithString("LX/0AAA;", "A00", "pair_anchor_token"),
            makeClassWithString("LX/0BBB;", "A00", "pair_anchor_token"),
        )
        val report = AnchorResolver.matchClassesInMemory(classes, listOf(anchor), ignoreKnownNames = true)
        assertEquals(1, report.uniqueCount)
        assertEquals(1, report.exactCount)
        assertEquals(ResolutionStatus.EXACT_UNIQUE, report.targets[0].status)
        assertTrue(report.targets[0].missingMethods.isEmpty())
    }
}
