package com.uwu.animex.ui.tv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.uwu.animex.ui.player.MiniPlayerController

/**
 * Root-level state controller for the AnimeX TV (Nobar) mini player,
 * mirroring [MiniPlayerController] so TV playback can minimize to a
 * docked or floating mini player across the app.
 */
object NobarMiniController {
    var active: Boolean by mutableStateOf(false)
        private set

    var expanded: Boolean by mutableStateOf(false)
        private set

    val isActive: Boolean
        get() = active

    val isMinimized: Boolean
        get() = active && !expanded

    fun open() {
        MiniPlayerController.close()
        active = true
        expanded = true
    }

    fun minimize() {
        if (active) {
            expanded = false
        }
    }

    fun expand() {
        if (active) {
            expanded = true
        }
    }

    fun close() {
        active = false
        expanded = false
    }
}
