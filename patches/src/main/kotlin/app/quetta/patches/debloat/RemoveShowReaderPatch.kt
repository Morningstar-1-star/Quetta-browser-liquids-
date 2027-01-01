package app.quetta.patches.debloat

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch
import app.morphe.patcher.string
import app.morphe.patcher.util.returnEarly
import app.quetta.patches.shared.Constants.COMPATIBILITY_QUETTA

private val ShowReaderPrefSetFingerprint = Fingerprint(
    definingClass = "Lxi0;",
    name = "c",
    parameters = listOf("Ljava/lang/String;", "Z"),
    returnType = "V",
    filters = listOf(string("CustomizeMenuShowReaderSwitch")),
)

private val HasReaderModeFingerprint = Fingerprint(
    definingClass = "Lpg6;",
    name = "run",
    parameters = emptyList(),
    returnType = "V",
    filters = listOf(string("has_reader_mode")),
)

@Suppress("unused")
val removeShowReaderPatch = patch(
    name = "Remove Show Reader feature",
    description = "Disables the Show Reader / reader-mode toggle and probe so pages and menus stay " +
        "lighter. Paired with Liquid Glass UI, reader menu items (cmShowReader, autoReaderContainer) " +
        "are hidden automatically.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_QUETTA)
    extendWith("extensions/extension.mpe")

    execute {
        ShowReaderPrefSetFingerprint.method.addInstructions(
            0,
            """
                invoke-static {p0, p1}, Lapp/quetta/extension/UiVisibilityHelper;->maskShowReader(Ljava/lang/String;Z)Z
                move-result p1
            """.trimIndent(),
        )
        HasReaderModeFingerprint.method.returnEarly()
    }
}
