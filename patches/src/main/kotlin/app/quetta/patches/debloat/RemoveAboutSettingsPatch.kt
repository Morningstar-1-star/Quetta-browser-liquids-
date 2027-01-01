package app.quetta.patches.debloat

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.patch
import app.morphe.patcher.string
import app.morphe.patcher.util.returnEarly
import app.quetta.patches.shared.Constants.COMPATIBILITY_QUETTA

private val AboutFragmentCreateFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/chrome/browser/about_settings/AboutChromeSettings;",
    name = "R0",
    parameters = listOf("Ljava/lang/String;", "Landroid/os/Bundle;"),
    returnType = "V",
    filters = listOf(string("application_version")),
)

@Suppress("unused")
val removeAboutSettingsPatch = patch(
    name = "Remove About settings",
    description = "Prevents AboutChromeSettings from populating and pairs with Liquid Glass UI to hide " +
        "R.id.about and R.id.aboutPageLayout in Quetta Settings.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_QUETTA)

    execute {
        AboutFragmentCreateFingerprint.method.returnEarly()
    }
}
