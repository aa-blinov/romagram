package dev.romagram.patcher

import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.builder.MethodImplementationBuilder
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore
import com.android.tools.smali.dexlib2.writer.pool.DexPool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream

class DexPatchPrimitivesTest {
    private fun roundTrip(cls: com.android.tools.smali.dexlib2.iface.ClassDef): com.android.tools.smali.dexlib2.iface.ClassDef {
        val pool = DexPool(Opcodes.forApi(28))
        pool.internClass(cls)
        val store = MemoryDataStore(8192)
        pool.writeTo(store)
        val dex = DexBackedDexFile.fromInputStream(null, BufferedInputStream(store.data.copyOf(store.size).inputStream()))
        return dex.classes.first { it.type == cls.type }
    }

    @Test
    fun renameAndStubPreservesOriginalImplementationAndRoundTrips() {
        val mb = MethodImplementationBuilder(2)
        mb.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 1))
        mb.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
        val orig = ImmutableMethod(
            "Lcom/example/Target;", "flag", emptyList(), "Z",
            AccessFlags.PUBLIC.value or AccessFlags.FINAL.value,
            emptySet(), emptySet(), mb.methodImplementation
        )
        val hookRef = DexPatchPrimitives.methodRef("Ldev/romagram/mod/RomagramRuntime;", "onGhostStoriesGate", listOf("Z"), "Z")
        val (wrapper, renamed) = DexPatchPrimitives.renameAndStub(orig, localRegisters = 1) { b, origRef, p0, n ->
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, n, origRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 0, 1, hookRef))
            b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
            b.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
        }
        val cls = ImmutableClassDef(
            "Lcom/example/Target;", AccessFlags.PUBLIC.value, "Ljava/lang/Object;",
            emptyList(), null, emptySet(), emptyList(), emptyList(),
            listOf(renamed), listOf(wrapper)
        )
        val read = roundTrip(cls)
        val readRenamed = read.directMethods.firstOrNull { it.name == "flag\$romagram" }
        val readWrapper = read.virtualMethods.firstOrNull { it.name == "flag" }
        assertNotNull(readRenamed)
        assertNotNull(readWrapper)
        assertTrue((readRenamed!!.accessFlags and AccessFlags.PRIVATE.value) != 0)
        assertEquals(2, readWrapper!!.implementation!!.registerCount)
    }

    @Test
    fun injectBeforeConstructorReturnInsertsHookAndRoundTrips() {
        val mb = MethodImplementationBuilder(2)
        mb.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        val ctor = ImmutableMethod(
            "Lcom/example/Widget;", "<init>",
            listOf(ImmutableMethodParameter("Ljava/lang/Object;", emptySet(), null)), "V",
            AccessFlags.PUBLIC.value or AccessFlags.CONSTRUCTOR.value,
            emptySet(), emptySet(), mb.methodImplementation
        )
        val hookRef = DexPatchPrimitives.methodRef("Ldev/romagram/mod/RomagramRuntime;", "onActionBarInit", listOf("Ljava/lang/Object;"), "V")
        val patched = DexPatchPrimitives.injectBeforeConstructorReturn(ctor, hookRef)
        val cls = ImmutableClassDef(
            "Lcom/example/Widget;", AccessFlags.PUBLIC.value, "Ljava/lang/Object;",
            emptyList(), null, emptySet(), emptyList(), emptyList(),
            listOf(patched), emptyList()
        )
        val read = roundTrip(cls)
        val insns = read.directMethods.first().implementation!!.instructions.toList()
        assertEquals(Opcode.INVOKE_STATIC_RANGE, insns[0].opcode)
        assertEquals(Opcode.RETURN_VOID, insns[1].opcode)
    }

    @Test
    fun addOrWrapSetImageResourceAndCanaryRoundTrip() {
        val cls = ImmutableClassDef(
            "Lcom/example/Img;", AccessFlags.PUBLIC.value, "Landroid/widget/ImageView;",
            emptyList(), null, emptySet(), emptyList(), emptyList(),
            emptyList(), emptyList()
        )
        val patched = roundTrip(DexPatchPrimitives.addOrWrapSetImageResource(cls))
        val m = patched.virtualMethods.firstOrNull { it.name == "setImageResource" }
        assertNotNull(m)
        assertEquals(3, m!!.implementation!!.registerCount)

        val canary = roundTrip(DexPatchPrimitives.buildCanaryClass())
        assertEquals("Lsecondary/dex32/Canary;", canary.type)
    }

    @Test
    fun selectReachablePayloadClassesPrunesUnusedAndBlocksForbidden() {
        val rootCall = MethodImplementationBuilder(2).apply {
            addInstruction(
                BuilderInstruction3rc(
                    Opcode.INVOKE_STATIC_RANGE, 0, 0,
                    DexPatchPrimitives.methodRef("Lkotlin/Reachable;", "hi", emptyList(), "V")
                )
            )
            addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }.methodImplementation
        val root = ImmutableClassDef(
            "Ldev/romagram/mod/Root;", AccessFlags.PUBLIC.value, "Ljava/lang/Object;",
            emptyList(), null, emptySet(), emptyList(), emptyList(),
            listOf(
                ImmutableMethod(
                    "Ldev/romagram/mod/Root;", "run", emptyList(), "V",
                    AccessFlags.PUBLIC.value, emptySet(), emptySet(), rootCall
                )
            ),
            emptyList()
        )
        val reachable = ImmutableClassDef(
            "Lkotlin/Reachable;", AccessFlags.PUBLIC.value, "Lkotlin/InHost;",
            emptyList(), null, emptySet(), emptyList(), emptyList(),
            emptyList(), emptyList()
        )
        val unused = ImmutableClassDef(
            "Lkotlin/Unused;", AccessFlags.PUBLIC.value, "Ljava/lang/Object;",
            emptyList(), null, emptySet(), emptyList(), emptyList(),
            emptyList(), emptyList()
        )
        val inHost = ImmutableClassDef(
            "Lkotlin/InHost;", AccessFlags.PUBLIC.value, "Ljava/lang/Object;",
            emptyList(), null, emptySet(), emptyList(), emptyList(),
            emptyList(), emptyList()
        )

        val selected = ApkPatcher.selectReachablePayloadClasses(
            moduleClasses = listOf(root, reachable, unused, inHost).associateBy { it.type },
            hostClasses = setOf("Lkotlin/InHost;")
        ).map { it.type }.toSet()

        assertEquals(setOf("Ldev/romagram/mod/Root;", "Lkotlin/Reachable;"), selected)

        val badCall = MethodImplementationBuilder(1).apply {
            addInstruction(
                BuilderInstruction3rc(
                    Opcode.INVOKE_STATIC_RANGE, 0, 0,
                    DexPatchPrimitives.methodRef("Lde/robv/android/xposed/XposedBridge;", "log", emptyList(), "V")
                )
            )
            addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
        }.methodImplementation
        val badRoot = ImmutableClassDef(
            "Ldev/romagram/mod/Bad;", AccessFlags.PUBLIC.value, "Ljava/lang/Object;",
            emptyList(), null, emptySet(), emptyList(), emptyList(),
            listOf(
                ImmutableMethod(
                    "Ldev/romagram/mod/Bad;", "run", emptyList(), "V",
                    AccessFlags.PUBLIC.value, emptySet(), emptySet(), badCall
                )
            ),
            emptyList()
        )
        var threw = false
        try {
            ApkPatcher.selectReachablePayloadClasses(
                moduleClasses = mapOf(badRoot.type to badRoot),
                hostClasses = emptySet()
            )
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)
    }
}
