package app.revanced.patches.youtube.shorts.dimming

import app.revanced.patcher.data.BytecodeContext
import app.revanced.patcher.extensions.InstructionExtensions.addInstructions
import app.revanced.patcher.extensions.InstructionExtensions.instructions
import app.revanced.patcher.patch.BytecodePatch
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.annotation.CompatiblePackage
import app.revanced.patcher.patch.annotation.Patch
import app.revanced.patcher.patch.options.PatchOption.PatchExtensions.floatPatchOption
import app.revanced.patches.youtube.shorts.dimming.fingerprints.ShortsOverlayFingerprint
import com.android.tools.smali.dexlib2.Opcode

/**
 * Dims the Shorts action-buttons overlay so static UI elements (Like, Dislike,
 * Comment, Share, Subscribe) are far less likely to cause OLED burn-in during
 * long Shorts sessions.
 *
 * How it works
 * ------------
 * The patch hooks into the Shorts overlay ViewGroup's initialisation method
 * (identified by [ShortsOverlayFingerprint]) and injects two Dalvik instructions
 * at the end of that method:
 *
 *   const   v0, <alpha-bits>          ; load dim opacity as IEEE-754 float bits
 *   invoke-virtual {p0, v0}, View->setAlpha(F)V
 *
 * Because the method belongs to the overlay ViewGroup itself, `p0` (this) IS the
 * overlay.  Calling setAlpha on it dims every child (all the buttons) without
 * touching the video surface, which lives in a sibling view, not a child.
 *
 * Opacity option
 * --------------
 * The default of 0.15 (15 %) provides heavy dimming that still lets users
 * identify which button is which.  Values closer to 0 are darker; values closer
 * to 1.0 are brighter (1.0 = no change).
 */
@Patch(
    name = "Dim Shorts buttons (OLED)",
    description = "Dims the action-buttons overlay in YouTube Shorts to reduce OLED burn-in.",
    use = true,
    compatiblePackages = [
        CompatiblePackage(
            "com.google.android.youtube",
            [
                "19.16.39",
                "19.25.37",
                "19.34.42",
                "19.43.41",
                "19.45.38",
                "19.47.53",
                "19.49.29",
                "19.50.40",
            ],
        ),
    ],
)
@Suppress("unused")
object ShortsDimmingPatch : BytecodePatch(
    setOf(ShortsOverlayFingerprint),
) {
    /**
     * Opacity (alpha) applied to the Shorts overlay.
     *
     * Range: 0.0 (invisible) – 1.0 (fully opaque / no change).
     * Preset map shown in compatible patch managers.
     */
    private val dimAlpha by floatPatchOption(
        key = "dim-alpha",
        default = 0.15f,
        values = mapOf(
            "10 % — very dark"  to 0.10f,
            "15 % — default"    to 0.15f,
            "20 %"              to 0.20f,
            "30 %"              to 0.30f,
            "40 %"              to 0.40f,
            "50 % — subtle dim" to 0.50f,
        ),
        title = "Button opacity",
        description = "How opaque the Shorts action buttons appear (lower = more dimmed for OLED protection).",
        required = true,
    )

    override fun execute(context: BytecodeContext) {
        val result = ShortsOverlayFingerprint.resultOrThrow()
        val method = result.mutableMethod
        val implementation = method.implementation
            ?: throw PatchException("ShortsOverlayFingerprint matched a method with no implementation.")

        // Ensure there is at least one local register (v0) for the float constant.
        // Parameter registers sit at the top of the register file; locals are below.
        // Most non-trivial overlay methods already have locals, but we guard anyway.
        val paramCount = 1 + method.parameterTypes.size  // +1 for implicit 'this'
        if (implementation.registerCount < paramCount + 1) {
            implementation.registerCount = paramCount + 1
        }

        val alpha = dimAlpha ?: 0.15f
        // Convert the float to its IEEE-754 bit pattern so smali `const` can load it.
        val alphaBits = java.lang.Float.floatToRawIntBits(alpha)
        val alphaHex = "0x${Integer.toHexString(alphaBits).uppercase().padStart(8, '0')}"

        // Insert just before the final return-void so all child views already exist.
        val insertIndex = implementation.instructions.indexOfLast {
            it.opcode == Opcode.RETURN_VOID
        }.takeIf { it >= 0 }
            ?: throw PatchException("No RETURN_VOID found in matched method.")

        method.addInstructions(
            insertIndex,
            """
                const v0, $alphaHex
                invoke-virtual {p0, v0}, Landroid/view/View;->setAlpha(F)V
            """,
        )
    }
}
