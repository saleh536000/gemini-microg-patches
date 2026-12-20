package app.morphe.patches.google.assistant

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.fingerprint
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patches.google.common.HookId
import app.morphe.patches.google.common.VersionHookRegistry
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OffsetInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

// بصمة للبحث عن دوال التحقق من أهلية دائرة البحث (Omni / Circle to Search)
internal val omniEligibilityFingerprint = fingerprint {
    returns("Z")
    strings(
        "omni_entry_point",
        "circle_to_search_enabled"
    )
}

val assistantOverlayActivationPatch = bytecodePatch(
    name = "Disable Gemini & Force Circle to Search",
    description = "Disables Gemini assistant overlay (0x0) and forces Circle to Search (Omni) on the Google app clone.",
    default = true
) {
    compatibleWith(*VersionHookRegistry.compatibility(
        "com.google.android.googlequicksearchbox", hook = HookId.GEMINI_ASSISTANT_ACTIVATION
    ))
    execute {
        // --- الجزء الأول: تعطيل واجهة Gemini عبر إجبار الفحص على إرجاع false (0x0) ---
        val spec = VersionHookRegistry.target(HookId.GEMINI_ASSISTANT_ACTIVATION, packageMetadata)
        val anchor = spec.anchorStrings.single()
        val checker = spec.value("checkerClass")
        val clazz = classDefBy(requireNotNull(spec.className))
        val method = mutableClassDefBy(clazz).methods.single { spec.matches(it) && it.implementation != null }
        val instructions = method.instructions.toList()
        val anchorIndex = instructions.indices.single {
            ((instructions[it] as? ReferenceInstruction)?.reference as? StringReference)?.string == anchor
        }
        val reads = instructions.indices.filter {
            val field = (instructions[it] as? ReferenceInstruction)?.reference as? FieldReference
            instructions[it].opcode == Opcode.IGET_BOOLEAN && field != null && field.definingClass == checker &&
                field.name == spec.fieldName && field.type == spec.fieldType
        }
        check(reads.size == spec.expectedMatches) { "Expected one force-enabled read; found ${reads.size}" }
        val read = reads.single()
        val register = (instructions[read] as OneRegisterInstruction).registerA
        val init = instructions[read + 1]
        val branchIndex = read + 2
        val branch = instructions[branchIndex]
        check(init.opcode == Opcode.CONST_4 && (init as OneRegisterInstruction).registerA != register &&
            branch.opcode == Opcode.IF_EQZ && (branch as OneRegisterInstruction).registerA == register &&
            branchIndex < anchorIndex && instructions[anchorIndex + 2].opcode in setOf(Opcode.GOTO, Opcode.RETURN_OBJECT) &&
            (branch as OffsetInstruction).codeOffset ==
                instructions.subList(branchIndex, anchorIndex + 3).sumOf { it.codeUnits }) {
            "Assistant flag must branch past the force-enabled block"
        }

        // التعديل الجوهري: تغيير 0x1 إلى 0x0 لإلغاء جيمني تماماً مع الحفاظ على نفس طول التعليمة
        method.replaceInstruction(read, "const/16 v$register, 0x0")
        VersionHookRegistry.logHook(HookId.GEMINI_ASSISTANT_ACTIVATION, "profile", "Gemini assistant overlay disabled (0x0)")

        // --- الجزء الثاني: إجبار تفعيل دائرة البحث (Omni) ---
        omniEligibilityFingerprint.methodOrNull?.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """
        )
    }
}
