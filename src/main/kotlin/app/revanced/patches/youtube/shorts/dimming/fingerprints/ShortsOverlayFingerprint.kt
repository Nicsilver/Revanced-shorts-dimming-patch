package app.revanced.patches.youtube.shorts.dimming.fingerprints

import app.revanced.patcher.fingerprint.MethodFingerprint

/**
 * Targets the method that initializes the Shorts (Reels) action-buttons overlay.
 *
 * The overlay is a custom ViewGroup that sits on top of the video surface and
 * contains the Like, Dislike, Comment, Share, and Subscribe buttons.  Because
 * these static elements stay on screen for the entire duration of a Short, they
 * are the primary OLED burn-in risk.
 *
 * Fingerprint strategy
 * --------------------
 * YouTube obfuscates class/method names, so we match on:
 *  - No parameters and void return → typical of onFinishInflate / onAttachedToWindow
 *  - Literal strings that YouTube logs or uses as accessibility tags for the
 *    Shorts overlay container.  "reel_player_overlay" appears in at least the
 *    accessibility content-description and internal logging code of the overlay
 *    class across many YouTube versions.
 *
 * If a YouTube update breaks this fingerprint, look for a void/no-param method
 * in the class that also references "reel_dislike_button" or "reel_like_button".
 */
internal object ShortsOverlayFingerprint : MethodFingerprint(
    returnType = "V",
    parameters = emptyList(),
    strings = listOf("reel_player_overlay"),
)
