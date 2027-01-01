package app.quetta.patches.debloat

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.patch
import app.morphe.patcher.string
import app.morphe.patcher.util.returnEarly
import app.quetta.patches.shared.Constants.COMPATIBILITY_QUETTA

private val BundledCrxLoaderFingerprint = Fingerprint(
    definingClass = "Ltv4;",
    name = "run",
    parameters = emptyList(),
    returnType = "V",
    filters = listOf(string("q30_from_quetta.crx"), string("q30_from_translator.crx")),
)

@Suppress("unused")
val blockBundledExtensionsPatch = patch(
    name = "Block Quetta bundled extensions",
    description = "Prevents Quetta's bundled q30_from_quetta.crx and q30_from_translator.crx from " +
        "auto-installing on clean installs, cutting background scripts running on <all_urls>.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_QUETTA)

    execute {
        BundledCrxLoaderFingerprint.method.returnEarly()
    }
}
