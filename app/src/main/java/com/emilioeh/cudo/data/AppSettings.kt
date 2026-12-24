package com.emilioeh.cudo.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emilioeh.cudo.model.Palette

/** How sharp photos are kept on the board. The photo as taken is always kept too, for exports. */
enum class PhotoSharpness(val label: String, val edge: Int) {
    Standard("Standard", 2048),
    Sharp("Sharp", 4096),
}

/** How JPG exports are compressed: smaller files or more detail. */
enum class JpgQuality(val label: String, val value: Int) {
    Smaller("Smaller", 80),
    Standard("Standard", 92),
    Best("Best", 100),
}

/** How far apart the board's dots are, in points at 100%. Items snap to them. */
enum class GridSpacing(val label: String, val step: Float) {
    Fine("8", 8f),
    Standard("16", 16f),
    Wide("24", 24f),
    Widest("32", 32f),
}

/** The colors new items start in, as ARGB. */
data class NewColors(
    val note: Long = Palette.argb[Palette.YELLOW],
    val shape: Long = Palette.argb[Palette.RED],
    val text: Long = Palette.argb[Palette.BLACK],
    val line: Long = Palette.argb[Palette.BLACK],
    val pen: Long = Palette.argb[Palette.BLACK],
)

/** The app's own settings, kept on the phone and read by every board. */
@Stable
class AppSettings(private val prefs: SharedPreferences) {
    private val start = NewColors()
    private var colorsState by mutableStateOf(
        NewColors(
            note = prefs.getLong(K_NOTE, start.note),
            shape = prefs.getLong(K_SHAPE, start.shape),
            text = prefs.getLong(K_TEXT, start.text),
            line = prefs.getLong(K_LINE, start.line),
            pen = prefs.getLong(K_PEN, start.pen),
        ),
    )
    private var sharpnessState by mutableIntStateOf(prefs.getInt(K_SHARP, PhotoSharpness.Standard.ordinal))
    private var jpgState by mutableIntStateOf(prefs.getInt(K_JPG, JpgQuality.Standard.ordinal))
    private var gridState by mutableIntStateOf(prefs.getInt(K_GRID, GridSpacing.Standard.ordinal))
    private var arcLeftState by mutableStateOf(prefs.getBoolean(K_ARC_LEFT, false))
    private var snapState by mutableStateOf(prefs.getBoolean(K_SNAP, true))
    private var wifiOnlyState by mutableStateOf(prefs.getBoolean(K_HELPER_WIFI, true))
    private var sparkleState by mutableStateOf(prefs.getBoolean(K_HELPER_SPARKLE, true))
    private var autoNameState by mutableStateOf(prefs.getBoolean(K_HELPER_AUTONAME, true))

    /** The helper names frames and photos that still have a stock name. */
    var helperAutoName: Boolean
        get() = autoNameState
        set(v) {
            autoNameState = v
            prefs.edit().putBoolean(K_HELPER_AUTONAME, v).apply()
        }

    /** The helper downloads only over Wi-Fi. */
    var helperWifiOnly: Boolean
        get() = wifiOnlyState
        set(v) {
            wifiOnlyState = v
            prefs.edit().putBoolean(K_HELPER_WIFI, v).apply()
        }

    /** The sparkle shows in the bottom bar while something is picked. */
    var helperSparkle: Boolean
        get() = sparkleState
        set(v) {
            sparkleState = v
            prefs.edit().putBoolean(K_HELPER_SPARKLE, v).apply()
        }

    /** How far apart the dots on every board are. */
    var gridSpacing: GridSpacing
        get() = GridSpacing.entries.getOrElse(gridState) { GridSpacing.Standard }
        set(v) {
            gridState = v.ordinal
            prefs.edit().putInt(K_GRID, v.ordinal).apply()
        }

    /** Whether moved and resized items snap to the dots and to each other: the magnet button. */
    var snapping: Boolean
        get() = snapState
        set(v) {
            snapState = v
            prefs.edit().putBoolean(K_SNAP, v).apply()
        }

    /** Whether the corner menu sits at the bottom left, for the left hand. */
    var arcLeft: Boolean
        get() = arcLeftState
        set(v) {
            arcLeftState = v
            prefs.edit().putBoolean(K_ARC_LEFT, v).apply()
        }

    /** The colors new notes, shapes, text, lines and pencil strokes start in. */
    var newColors: NewColors
        get() = colorsState
        set(v) {
            colorsState = v
            prefs.edit()
                .putLong(K_NOTE, v.note).putLong(K_SHAPE, v.shape).putLong(K_TEXT, v.text)
                .putLong(K_LINE, v.line).putLong(K_PEN, v.pen)
                .apply()
        }

    var photoSharpness: PhotoSharpness
        get() = PhotoSharpness.entries.getOrElse(sharpnessState) { PhotoSharpness.Standard }
        set(v) {
            sharpnessState = v.ordinal
            prefs.edit().putInt(K_SHARP, v.ordinal).apply()
        }

    var jpgQuality: JpgQuality
        get() = JpgQuality.entries.getOrElse(jpgState) { JpgQuality.Standard }
        set(v) {
            jpgState = v.ordinal
            prefs.edit().putInt(K_JPG, v.ordinal).apply()
        }

    companion object {
        fun from(context: Context) = AppSettings(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE))

        private const val PREFS = "cudo_prefs"
        private const val K_NOTE = "new_color_note"
        private const val K_SHAPE = "new_color_shape"
        private const val K_TEXT = "new_color_text"
        private const val K_LINE = "new_color_line"
        private const val K_PEN = "new_color_pen"
        private const val K_SHARP = "photo_sharpness"
        private const val K_JPG = "jpg_quality"
        private const val K_GRID = "grid_spacing"
        private const val K_SNAP = "snapping"
        private const val K_ARC_LEFT = "arc_left"
        private const val K_HELPER_WIFI = "helper_wifi_only"
        private const val K_HELPER_SPARKLE = "helper_sparkle"
        private const val K_HELPER_AUTONAME = "helper_auto_name"
    }
}
