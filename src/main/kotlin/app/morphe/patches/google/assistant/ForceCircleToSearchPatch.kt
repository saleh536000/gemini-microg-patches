package app.morphe.patches.google.assistant

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.fingerprint
import app.morphe.patcher.patch.bytecodePatch

// 1. بصمة البحث عن دالة التحقق من أهلية دائرة البحث (Omni)
internal val omniEligibilityFingerprint = fingerprint {
    returns("Z")
    strings(
        "omni_entry_point",
        "is_omni_eligible",
        "circle_to_search_enabled"
    )
}

// 2. بصمة منع تحويل الضغط المطول إلى واجهة Gemini
internal val disableGeminiTriggerFingerprint = fingerprint {
    returns("Z")
    strings(
        "Not enabled to connect",
        "ENTRYPOINT_SESSION"
    )
}

@Suppress("unused")
val forceCircleToSearchPatch = bytecodePatch(
    name = "Force Circle to Search",
    description = "Disables Gemini assistant trigger and forces Circle to Search (Omni) on long press.",
    default = true
) {
    compatibleWith("com.google.android.googlequicksearchbox"("17.82.19.ve.arm64"))

    execute {
        // إجبار النظام على اعتبار دائرة البحث مدعومة ومفعلة دائماً
        omniEligibilityFingerprint.methodOrNull?.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """
        )

        // تعطيل جلسة استدعاء جيمني عند الضغط المطول
        disableGeminiTriggerFingerprint.methodOrNull?.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """
        )
    }
}
