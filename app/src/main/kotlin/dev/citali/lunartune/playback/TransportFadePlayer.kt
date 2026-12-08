/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.playback

import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

/**
 * Sends the play and pause that the media session asks for through the service instead
 * of straight to the player.
 *
 * The session is the one place where a transport command can arrive from outside the
 * app - the notification, the lock screen, a headset button, a car head unit - and the
 * player would cut the audio the moment it acted on one. Handing the request to the
 * service lets the gain ease down to silence first and the player pause afterwards.
 */
@UnstableApi
internal class TransportFadePlayer(
    delegate: Player,
    private val onPlayRequested: () -> Unit,
    private val onPauseRequested: () -> Unit,
) : ForwardingPlayer(delegate) {
    override fun play() {
        onPlayRequested()
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (playWhenReady) onPlayRequested() else onPauseRequested()
    }

    override fun pause() {
        onPauseRequested()
    }
}
