package dev.romagram.patcher

import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MethodImplementationBuilder
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction31i
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.MethodImplementation
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableFieldReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference

object DexPatchPrimitives {
    const val RUNTIME_CLASS = "Ldev/romagram/mod/RomagramRuntime;"
    const val PREFS_CLASS = "Ldev/romagram/mod/RomagramPrefs;"
    const val ON_SET_IMAGE_RESOURCE_SIG = "onSetImageResource"
    const val DOWNLOAD_ICON_RES_ID = 2131234847

    fun isStatic(method: Method): Boolean = (method.accessFlags and AccessFlags.STATIC.value) != 0

    fun parameterRegisterCount(method: Method): Int {
        var count = if (isStatic(method)) 0 else 1
        for (p in method.parameterTypes) {
            count += if (p == "J" || p == "D") 2 else 1
        }
        return count
    }

    fun methodRef(definingClass: String, name: String, params: List<String>, returnType: String): MethodReference =
        ImmutableMethodReference(definingClass, name, params, returnType)

    fun fieldRef(definingClass: String, name: String, type: String): FieldReference =
        ImmutableFieldReference(definingClass, name, type)

    fun renamedMethodRef(method: Method, newName: String = "${method.name}\$romagram"): MethodReference {
        val paramDescs = method.parameterTypes.map { it.toString() }
        return ImmutableMethodReference(method.definingClass, newName, paramDescs, method.returnType)
    }

    /**
     * Splits an existing method into:
     * 1) `<name>$romagram`: private copy retaining the exact original MethodImplementation.
     * 2) `<name>`: original visibility/signature replaced with a tiny wrapper stub.
     */
    fun renameAndStub(
        original: Method,
        localRegisters: Int,
        newName: String = "${original.name}\$romagram",
        buildStub: (builder: MethodImplementationBuilder, origRef: MethodReference, firstParamReg: Int, totalParams: Int) -> Unit
    ): Pair<Method, Method> {
        val origImpl = original.implementation
            ?: throw IllegalStateException("Cannot wrap abstract/native method: ${original.definingClass}->${original.name}")
        val wasStatic = isStatic(original)
        var renamedFlags = original.accessFlags
        renamedFlags = renamedFlags and AccessFlags.PUBLIC.value.inv()
        renamedFlags = renamedFlags and AccessFlags.PROTECTED.value.inv()
        renamedFlags = renamedFlags or AccessFlags.PRIVATE.value
        if (!wasStatic) {
            renamedFlags = renamedFlags or AccessFlags.FINAL.value
        }

        val renamed = ImmutableMethod(
            original.definingClass,
            newName,
            original.parameters,
            original.returnType,
            renamedFlags,
            emptySet(),
            emptySet(),
            origImpl
        )

        val totalParams = parameterRegisterCount(original)
        val totalRegs = localRegisters + totalParams
        val builder = MethodImplementationBuilder(totalRegs)
        val origRef = renamedMethodRef(original, newName)
        buildStub(builder, origRef, localRegisters, totalParams)

        val wrapper = ImmutableMethod(
            original.definingClass,
            original.name,
            original.parameters,
            original.returnType,
            original.accessFlags,
            original.annotations,
            original.hiddenApiRestrictions,
            builder.methodImplementation
        )
        return wrapper to renamed
    }

    fun invokeOriginalOpcode(method: Method): Opcode =
        if (isStatic(method)) Opcode.INVOKE_STATIC_RANGE else Opcode.INVOKE_DIRECT_RANGE

    /**
     * Injects `invoke-static/range {p0 .. p0}, targetMethod` immediately before
     * every `return-void` in a constructor (zero extra registers needed).
     */
    fun injectBeforeConstructorReturn(ctor: Method, targetMethod: MethodReference): Method {
        val impl = ctor.implementation
            ?: throw IllegalStateException("Constructor has no implementation: ${ctor.definingClass}->${ctor.name}")
        val mutable = MutableMethodImplementation(impl)
        val p0 = impl.registerCount - parameterRegisterCount(ctor)
        val instructions = mutable.instructions
        var inserted = 0
        for (i in instructions.size - 1 downTo 0) {
            if (instructions[i].opcode == Opcode.RETURN_VOID) {
                mutable.addInstruction(i, BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 1, targetMethod))
                inserted++
            }
        }
        if (inserted == 0) {
            throw IllegalStateException("No return-void found in constructor ${ctor.definingClass}->${ctor.name}")
        }
        return ImmutableMethod(
            ctor.definingClass,
            ctor.name,
            ctor.parameters,
            ctor.returnType,
            ctor.accessFlags,
            ctor.annotations,
            ctor.hiddenApiRestrictions,
            mutable
        )
    }

    /**
     * Ensures `classDef` intercepts `setImageResource(int)` to substitute the
     * Romagram download icon when resId == 2131234847.
     */
    fun addOrWrapSetImageResource(classDef: ClassDef): ClassDef {
        val existing = classDef.virtualMethods.firstOrNull {
            it.name == "setImageResource" && it.parameterTypes.size == 1 && it.parameterTypes[0] == "I" && it.returnType == "V"
        }
        val hookRef = methodRef(
            RUNTIME_CLASS,
            ON_SET_IMAGE_RESOURCE_SIG,
            listOf("Landroid/widget/ImageView;", "I"),
            "Z"
        )
        if (existing != null) {
            val (wrapper, renamed) = renameAndStub(existing, localRegisters = 1) { b, origRef, p0, totalParams ->
                val callOrig = "call_orig"
                b.addInstruction(BuilderInstruction31i(Opcode.CONST, 0, DOWNLOAD_ICON_RES_ID))
                b.addInstruction(BuilderInstruction22t(Opcode.IF_NE, p0 + 1, 0, b.getLabel(callOrig)))
                b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, p0, 2, hookRef))
                b.addInstruction(com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
                b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel(callOrig)))
                b.addInstruction(com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x(Opcode.RETURN_VOID))
                b.addLabel(callOrig)
                b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_DIRECT_RANGE, p0, totalParams, origRef))
                b.addInstruction(com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x(Opcode.RETURN_VOID))
            }
            return replaceMethods(classDef, replaceVirtual = mapOf(methodKey(existing) to wrapper), addDirect = listOf(renamed))
        }

        val superClass = classDef.superclass
            ?: throw IllegalStateException("Class ${classDef.type} has no superclass")
        val superRef = methodRef(superClass, "setImageResource", listOf("I"), "V")
        // p0 = v1 (this), p1 = v2 (resId), local v0 = icon const / boolean result
        val b = MethodImplementationBuilder(3)
        b.addInstruction(BuilderInstruction31i(Opcode.CONST, 0, DOWNLOAD_ICON_RES_ID))
        b.addInstruction(BuilderInstruction22t(Opcode.IF_NE, 2, 0, b.getLabel("call_super")))
        b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, 1, 2, hookRef))
        b.addInstruction(com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x(Opcode.MOVE_RESULT, 0))
        b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 0, b.getLabel("call_super")))
        b.addInstruction(com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x(Opcode.RETURN_VOID))
        b.addLabel("call_super")
        b.addInstruction(BuilderInstruction3rc(Opcode.INVOKE_SUPER_RANGE, 1, 2, superRef))
        b.addInstruction(com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x(Opcode.RETURN_VOID))

        val override = ImmutableMethod(
            classDef.type,
            "setImageResource",
            listOf(com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter("I", emptySet(), null)),
            "V",
            AccessFlags.PUBLIC.value,
            emptySet(),
            emptySet(),
            b.methodImplementation
        )
        return replaceMethods(classDef, addVirtual = listOf(override))
    }

    fun methodKey(method: Method): String =
        "${method.name}(${method.parameterTypes.joinToString("")})${method.returnType}"

    fun replaceMethods(
        cls: ClassDef,
        replaceDirect: Map<String, Method> = emptyMap(),
        replaceVirtual: Map<String, Method> = emptyMap(),
        addDirect: List<Method> = emptyList(),
        addVirtual: List<Method> = emptyList()
    ): ClassDef {
        val direct = cls.directMethods.map { replaceDirect[methodKey(it)] ?: it } + addDirect
        val virtual = cls.virtualMethods.map { replaceVirtual[methodKey(it)] ?: it } + addVirtual
        return ImmutableClassDef(
            cls.type,
            cls.accessFlags,
            cls.superclass,
            cls.interfaces,
            cls.sourceFile,
            cls.annotations,
            cls.staticFields,
            cls.instanceFields,
            direct,
            virtual
        )
    }

    fun buildCanaryClass(descriptor: String = "Lsecondary/dex32/Canary;"): ClassDef =
        ImmutableClassDef(
            descriptor,
            AccessFlags.PUBLIC.value or AccessFlags.INTERFACE.value or AccessFlags.ABSTRACT.value,
            "Ljava/lang/Object;",
            emptyList(),
            null,
            emptySet(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList()
        )
}
