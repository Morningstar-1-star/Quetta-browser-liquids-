package app.quetta.patches.debloat

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import app.morphe.patcher.util.returnEarly
import app.quetta.patches.shared.Constants.COMPATIBILITY_QUETTA
import com.android.tools.smali.dexlib2.Opcode

private val EmailMaskPopupFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/chrome/browser/email_mask/EmailMaskBridge;",
    name = "onPopupStateChanged",
    returnType = "V",
)

private val EmailMaskOtpFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/chrome/browser/email_mask/EmailMaskBridge;",
    name = "onOtpAvailable",
    returnType = "V",
)

private val SyncAccountAttachFingerprint = Fingerprint(
    definingClass = "Lcom/safebrowser/cloak/settings/SettingsSyncAccountView;",
    name = "onAttachedToWindow",
    parameters = emptyList(),
    returnType = "V",
)

private val SyncBackupInflateFingerprint = Fingerprint(
    definingClass = "Lcom/safebrowser/cloak/account/view/SyncBackupSettingsView;",
    name = "<init>",
    parameters = listOf("Landroid/content/Context;", "Landroid/util/AttributeSet;"),
    returnType = "V",
)

@Suppress("unused")
val hideEmailMaskAndCloudPatch = patch(
    name = "Hide Quetta Email Mask & Cloud",
    description = "Disables Quetta Email Mask popups/OTP autofill and hides Quetta Cloud / Sync & " +
        "Account views in Settings (toggleable live in Liquid Studio).",
    default = true,
) {
    compatibleWith(COMPATIBILITY_QUETTA)
    extendWith("extensions/extension.mpe")

    execute {
        EmailMaskPopupFingerprint.method.returnEarly()
        EmailMaskOtpFingerprint.method.returnEarly()

        listOf(SyncAccountAttachFingerprint, SyncBackupInflateFingerprint).forEach { fp ->
            val m = fp.method
            val returns = m.implementation!!.instructions
                .mapIndexedNotNull { i, insn -> i.takeIf { insn.opcode == Opcode.RETURN_VOID } }
                .sortedDescending()
            returns.forEach {
                m.addInstructions(
                    it,
                    "invoke-static {p0}, Lapp/quetta/extension/UiVisibilityHelper;->hideIfMatched(Landroid/view/View;)V",
                )
            }
        }
    }
}
