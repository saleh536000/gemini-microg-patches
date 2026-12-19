package app.morphe.patches.google.assistant

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.fingerprint
import app.morphe.patcher.patch.bytecodePatch

private val disableGeminiRobinFingerprint = fingerprint {
    returns("Z")
    strings("assistant_robin_enabled")
}

private val forceEnableOmniFingerprint = fingerprint {
    returns("Z")
    strings("enable_omni")
}

val forceCircleToSearchPatch = bytecodePatch(
    name = "Force Circle to Search (Disable Gemini Overlay)",
    description = "يمنع ظهور واجهة Gemini عند الضغط المطول ويجبر تطبيق Google على فتح دائرة البحث مباشرة",
    default = true
) {
    compatibleWith("com.google.android.googlequicksearchbox")

    execute {
        // 1. تعطيل أهلية واجهة Gemini (Robin) بإرجاع False (0x0)
        disableGeminiRobinFingerprint.methodOrNull?.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """
        )

        // 2. إجبار تفعيل محرك دائرة البحث (Omni) بإرجاع True (0x1)
        forceEnableOmniFingerprint.methodOrNull?.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """
        )
    }
}
