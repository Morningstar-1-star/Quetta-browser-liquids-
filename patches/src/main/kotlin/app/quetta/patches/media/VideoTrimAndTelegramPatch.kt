package app.quetta.patches.media

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.patch
import app.morphe.patcher.string
import app.morphe.patcher.util.smali.ExternalLabel
import app.quetta.patches.shared.Constants.COMPATIBILITY_QUETTA

private val OpenMediaFingerprint = Fingerprint(
    definingClass = "Lorg/chromium/chrome/browser/CloakBridgeImpl;",
    name = "openMedia",
    parameters = listOf(
        "Landroid/content/Context;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
    ),
    returnType = "Z",
    filters = listOf(string("m3u8")),
)

@Suppress("unused")
val videoTrimAndTelegramPatch = patch(
    name = "Video trim downloader & Telegram storage",
    description = "Intercepts media streams (m3u8/mp4/mkv/webm) to offer a WhatsApp-style Trim & Download " +
        "studio powered by Quetta's built-in FFmpegBridge (-ss/-to stream copy without downloading the full " +
        "movie) and direct Telegram Channel uploads via your own Bot Token & Chat ID configured in Liquid Studio.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_QUETTA)
    extendWith("extensions/extension.mpe")

    execute {
        val method = OpenMediaFingerprint.method
        val impl = method.implementation ?: error("openMedia has no implementation")
        // 8 parameter registers (p0..p7); need at least 1 local register (v0) for move-result.
        check(impl.registerCount > 8) {
            "Expected at least 1 local register in CloakBridgeImpl.openMedia (registerCount=${impl.registerCount})."
        }
        val firstInsn = impl.instructions.first()
        method.addInstructionsWithLabels(
            0,
            """
                invoke-static/range {p0 .. p7}, Lapp/quetta/extension/MediaActionInterceptor;->maybeIntercept(Ljava/lang/Object;Landroid/content/Context;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Z
                move-result v0
                if-eqz v0, :proceed_open_media
                return v0
            """.trimIndent(),
            ExternalLabel("proceed_open_media", firstInsn),
        )
    }
}
