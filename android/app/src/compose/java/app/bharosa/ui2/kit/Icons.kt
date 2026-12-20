package app.bharosa.ui2.kit

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size

/**
 * Lucide icons (ISC), from the com.composables:icons-lucide-android drawables
 * (MIT). [res] is the drawable's name; the app maps it to R.drawable in
 * app/AndroidIcons.kt and the previews read the same XML files.
 */
enum class Ico(val res: String) {
    MIC("lucide_ic_mic"), STOP("lucide_ic_square"), HOME("lucide_ic_house"), TASKS("lucide_ic_layout_grid"),
    HISTORY("lucide_ic_history"), SETTINGS("lucide_ic_settings"), CHECK("lucide_ic_check"), CIRCLE_CHECK("lucide_ic_circle_check"),
    UNDO("lucide_ic_undo_2"), RIGHT("lucide_ic_chevron_right"), DOWN("lucide_ic_chevron_down"), UP("lucide_ic_chevron_up"),
    BACK("lucide_ic_chevron_left"), SPEAKER("lucide_ic_volume_2"), ADD_PERSON("lucide_ic_user_plus"), ARROW_UP("lucide_ic_arrow_up"),
    ARROW_DOWN("lucide_ic_arrow_down"), CLOSE("lucide_ic_x"), SHIELD("lucide_ic_shield_alert"), SPARKLES("lucide_ic_sparkles"),
    PHONE("lucide_ic_smartphone"), OPEN("lucide_ic_external_link"), LANGUAGES("lucide_ic_languages"), CLOUD("lucide_ic_cloud"),
    CHIP("lucide_ic_cpu"), REMOVE("lucide_ic_trash_2"), LIST("lucide_ic_list_checks"), MESSAGE("lucide_ic_message_circle"),
    IMAGE("lucide_ic_image"), DOWNLOAD("lucide_ic_download"), PEOPLE("lucide_ic_users"), RETRY("lucide_ic_rotate_cw"),
    ARROW_RIGHT("lucide_ic_arrow_right"), PLAY("lucide_ic_play"),
}

/** Turns an [Ico] into a painter on this platform. */
interface IconSource {
    @Composable fun painter(i: Ico): Painter
}

val LocalIcons = staticCompositionLocalOf<IconSource> {
    object : IconSource { @Composable override fun painter(i: Ico): Painter = ColorPainter(Color.Transparent) }
}

/** A decorative icon: the words beside it carry the meaning, so TalkBack skips it. */
@Composable
fun Glyph(i: Ico, tint: Color, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    Icon(painter = LocalIcons.current.painter(i), contentDescription = null, tint = tint, modifier = modifier.size(size))
}
