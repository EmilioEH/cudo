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
    }
}
