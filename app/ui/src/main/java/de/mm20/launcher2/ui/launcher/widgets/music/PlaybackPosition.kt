package de.mm20.launcher2.ui.launcher.widgets.music

internal fun boundedPlaybackPosition(position: Long?, duration: Long?): Long? {
    if (position == null || duration == null || duration <= 0) return position
    return position.coerceIn(0L, duration)
}
