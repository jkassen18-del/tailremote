package com.jkassen.tailremote

/** Visual treatment of a remote button. */
enum class RemoteRole { KEY, PRIMARY, GHOST }

/** Outline used for a button's touch target and fill. */
enum class RemoteShape { ROUND, PILL }

/**
 * One button of the on-screen remote.
 *
 * Geometry is expressed in [RemoteLayout.WIDTH] x [RemoteLayout.HEIGHT] design units and scaled to
 * the screen by the renderer, so a layout never depends on a specific phone size.
 */
data class RemoteButton(
    val id: String,
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val label: String,
    val keyCode: Int,
    val shape: RemoteShape = RemoteShape.PILL,
    val role: RemoteRole = RemoteRole.KEY,
    val caption: String? = null,
    /** True for the five D-pad hotspots, which touch mode replaces with a touch surface. */
    val dpad: Boolean = false,
)

/** The remote's button layout. Pure data: no Compose or Android types, so it is unit-testable. */
object RemoteLayout {
    const val WIDTH = 220
    const val HEIGHT = 480

    const val RING_X = 35
    const val RING_Y = 75
    const val RING_SIZE = 150

    val buttons: List<RemoteButton> = listOf(
        RemoteButton("search", 24, 24, 44, 44, "Search", Keys.SEARCH, RemoteShape.ROUND),
        RemoteButton("power", 152, 24, 44, 44, "Power", Keys.POWER, RemoteShape.ROUND),

        RemoteButton("up", 80, 80, 60, 40, "Navigate up", Keys.UP, role = RemoteRole.GHOST, dpad = true),
        RemoteButton("down", 80, 180, 60, 40, "Navigate down", Keys.DOWN, role = RemoteRole.GHOST, dpad = true),
        RemoteButton("left", 40, 120, 40, 60, "Navigate left", Keys.LEFT, role = RemoteRole.GHOST, dpad = true),
        RemoteButton("right", 140, 120, 40, 60, "Navigate right", Keys.RIGHT, role = RemoteRole.GHOST, dpad = true),
        RemoteButton("ok", 82, 122, 56, 56, "Select", Keys.CENTER, RemoteShape.ROUND, RemoteRole.PRIMARY, dpad = true),

        RemoteButton("back", 24, 250, 48, 36, "Back", Keys.BACK),
        RemoteButton("home", 86, 250, 48, 36, "Home", Keys.HOME),
        RemoteButton("menu", 148, 250, 48, 36, "Menu", Keys.MENU),

        RemoteButton("volup", 24, 300, 48, 46, "Volume up", Keys.VOL_UP, caption = "VOL"),
        RemoteButton("voldown", 24, 354, 48, 46, "Volume down", Keys.VOL_DOWN, caption = "VOL"),
        RemoteButton("mute", 86, 327, 48, 48, "Mute", Keys.MUTE, RemoteShape.ROUND),
        RemoteButton("settings", 148, 327, 48, 48, "TV settings", Keys.SETTINGS, RemoteShape.ROUND),

        RemoteButton("rew", 24, 420, 48, 36, "Rewind", Keys.REWIND),
        RemoteButton("play", 86, 420, 48, 36, "Play or pause", Keys.PLAY_PAUSE),
        RemoteButton("ff", 148, 420, 48, 36, "Fast forward", Keys.FFWD),
    )
}
