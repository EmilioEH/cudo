package com.emilioeh.cudo.model

import kotlinx.serialization.Serializable

/**
 * One saved board. Items (frames, stickies, photos and the rest) arrive in the next phase;
 * older files without them still open because unknown fields are ignored and new ones have defaults.
 */
@Serializable
data class Board(
    val id: String,
    val name: String,
    val createdAt: Long,
    /** When the board's content or name last changed. Moving around the board doesn't count. */
    val updatedAt: Long,
    val colorIndex: Int = 0,
    val camera: Camera = Camera(),
    val format: Int = 1,
)

object BoardColors {
    const val COUNT = 6
}
