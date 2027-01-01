package app.quetta.patches.adblock

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.morphe.patcher.string
import app.morphe.patcher.util.returnEarly
import app.quetta.patches.shared.Constants.COMPATIBILITY_QUETTA
import com.android.tools.smali.dexlib2.Opcode
import java.util.logging.Logger

private val logger = Logger.getLogger("QuettaLiquid")

private val BundledCrxLoaderFingerprint = Fingerprint(
    definingClass = "Ltv4;",
    name = "run",
    parameters = emptyList(),
    returnType = "V",
    filters = listOf(string("q30_from_quetta.crx"), string("q30_from_translator.crx")),
)

private val BuiltinAdBlockSwitchFingerprint = Fingerprint(
    definingClass = "Lhql;",
    name = "onCheckedChanged",
    parameters = listOf("Landroid/widget/CompoundButton;", "Z"),
    returnType = "V",
    filters = listOf(string("ad_blocker")),
)

private val ToolbarAttachUBlockFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/chrome/browser/toolbar/top/CloakToolbarPhone;",
    name = "onAttachedToWindow",
    parameters = emptyList(),
    returnType = "V",
)

@Suppress("unused")
val replaceAdBlockerWithUBlockPatch = patch(
    name = "Replace ad blocker with uBlock Origin",
    description = "Disables Quetta's bundled extensions and built-in ad-blocker switch, bundles the " +
        "official gorhill/uBlock v1.78.2 CRX (downloaded & SHA-256 verified during CI build), and queues " +
        "it for installation via Quetta's native extension loader on launch. Can also be re-triggered " +
        "from Liquid Studio.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_QUETTA)
    extendWith("extensions/extension.mpe")

    execute {
        // 1. Stop Quetta from installing q30_from_quetta.crx & q30_from_translator.crx.
        BundledCrxLoaderFingerprint.method.returnEarly()

        // 2. Neutralize Quetta's built-in ad-blocker toggle so uBlock Origin runs solo.
        BuiltinAdBlockSwitchFingerprint.method.returnEarly()

        // 3. Copy official uBlock Origin CRX from patch resources into APK assets.
        val crxBytes = object {}.javaClass.getResourceAsStream("/ublock_origin.crx")?.readBytes()
        if (crxBytes != null && crxBytes.size > 1024) {
            val entries = listApkEntries("assets/").toSet()
            // Overwrite bundled slot if present; write dedicated assets/ublock_origin.crx for UBlockInstaller.
            if ("assets/q30_from_quetta.crx" in entries) {
                resourceFile("assets/q30_from_quetta.crx", false).writeBytes(crxBytes)
            }
            resourceFile("assets/ublock_origin.crx", false).writeBytes(crxBytes)
            logger.info("Bundled uBlock Origin CRX (${crxBytes.size} bytes).")
        } else {
            logger.warning(
                "ublock_origin.crx not found in patch bundle resources — UBlockInstaller will skip " +
                    "until built via GitHub Actions or placed in patches/src/main/resources/."
            )
        }

        // 4. Trigger UBlockInstaller once when CloakToolbarPhone attaches (guaranteed Activity Context).
        val m = ToolbarAttachUBlockFingerprint.method
        val returns = m.implementation!!.instructions
            .mapIndexedNotNull { i, insn -> i.takeIf { insn.opcode == Opcode.RETURN_VOID } }
            .sortedDescending()
        returns.forEach {
            m.addInstructions(
                it,
                "invoke-static {p0}, Lapp/quetta/extension/UiVisibilityHelper;->triggerUBlockFromView(Landroid/view/View;)V",
            )
        }
    }
}
