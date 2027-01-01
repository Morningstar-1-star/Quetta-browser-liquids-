package app.quetta.patches.ui

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.quetta.patches.shared.Constants.COMPATIBILITY_QUETTA
import com.android.tools.smali.dexlib2.Opcode

private const val CONTROLLER = "Lapp/quetta/extension/LiquidGlassController;"

private val ToolbarAttachFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/chrome/browser/toolbar/top/CloakToolbarPhone;",
    name = "onAttachedToWindow",
    parameters = emptyList(),
    returnType = "V",
)

private val ToolbarInflateFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/chrome/browser/toolbar/top/CloakToolbarPhone;",
    name = "onFinishInflate",
    parameters = emptyList(),
    returnType = "V",
)

private val SettingsResumeFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/chrome/browser/settings/SettingsActivity;",
    name = "onResume",
    parameters = emptyList(),
    returnType = "V",
)

private val MainSettingsViewCreatedFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/chrome/browser/settings/MainSettings;",
    name = "onViewCreated",
    parameters = listOf("Landroid/view/View;", "Landroid/os/Bundle;"),
    returnType = "V",
)

private val CloakMenuViewCreatedFingerprint = Fingerprint(
    definingClass = "Lld5;",
    name = "onViewCreated",
    parameters = listOf("Landroid/view/View;", "Landroid/os/Bundle;"),
    returnType = "V",
)

private fun MutableMethod.injectBeforeReturns(smaliCall: String) {
    val indices = implementation!!.instructions
        .mapIndexedNotNull { index, insn -> index.takeIf { insn.opcode == Opcode.RETURN_VOID } }
        .sortedDescending()
    check(indices.isNotEmpty()) { "No return-void found in $definingClass->$name" }
    indices.forEach { addInstructions(it, smaliCall) }
}

@Suppress("unused")
val liquidGlassUiPatch = patch(
    name = "Liquid Glass UI & Studio",
    description = "Adds a Safari-style floating Liquid Glass search/address bar pill (AGSL RuntimeShader " +
        "squircle refraction, RGB chromatic dispersion, specular rim, jello touch physics, and hybrid " +
        "PixelCopy live backdrop on Android 13+ with frosted fallbacks on Android 10–12), matching glass " +
        "menus/sheets/settings, and the in-app Quetta Liquid Studio control panel (long-press the pill " +
        "or tap Liquid Studio in Settings).",
    default = true,
) {
    compatibleWith(COMPATIBILITY_QUETTA)
    extendWith("extensions/extension.mpe")

    execute {
        ToolbarAttachFingerprint.method.injectBeforeReturns(
            "invoke-static {p0}, $CONTROLLER->attachToolbar(Landroid/view/View;)V"
        )
        ToolbarInflateFingerprint.method.injectBeforeReturns(
            "invoke-static {p0}, $CONTROLLER->refreshToolbar(Landroid/view/View;)V"
        )
        SettingsResumeFingerprint.method.injectBeforeReturns(
            "invoke-static {p0}, $CONTROLLER->onSettingsResumed(Landroid/app/Activity;)V"
        )
        MainSettingsViewCreatedFingerprint.method.injectBeforeReturns(
            "invoke-static {p1}, $CONTROLLER->onFragmentViewCreated(Landroid/view/View;)V"
        )
        CloakMenuViewCreatedFingerprint.method.injectBeforeReturns(
            "invoke-static {p1}, $CONTROLLER->styleSheetOrMenu(Landroid/view/View;)V"
        )
    }
}
