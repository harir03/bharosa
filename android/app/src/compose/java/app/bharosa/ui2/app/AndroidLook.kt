package app.bharosa.ui2.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.bharosa.R
import app.bharosa.ui2.kit.Ico
import app.bharosa.ui2.kit.IconSource
import app.bharosa.ui2.theme.Fonts
import com.composables.icons.lucide.R as Lucide

/**
 * Inter Tight (headlines), Inter (words) and JetBrains Mono (labels) from res/font
 * (app/src/compose/res, OFL-1.1). Telugu and Hindi fall back to the phone's own fonts.
 */
val PaperFonts = Fonts(
    display = FontFamily(
        Font(R.font.inter_tight_bold, FontWeight.Bold),
        Font(R.font.inter_tight_extrabold, FontWeight.ExtraBold),
    ),
    sans = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
    ),
    mono = FontFamily(Font(R.font.jetbrains_mono_medium, FontWeight.Medium)),
)

/** Lucide icons from the com.composables:icons-lucide-android drawables. */
object LucideIcons : IconSource {
    @Composable override fun painter(i: Ico): Painter = painterResource(id(i))

    fun id(i: Ico): Int = when (i) {
        Ico.MIC -> Lucide.drawable.lucide_ic_mic
        Ico.STOP -> Lucide.drawable.lucide_ic_square
        Ico.HOME -> Lucide.drawable.lucide_ic_house
        Ico.TASKS -> Lucide.drawable.lucide_ic_layout_grid
        Ico.HISTORY -> Lucide.drawable.lucide_ic_history
        Ico.SETTINGS -> Lucide.drawable.lucide_ic_settings
        Ico.CHECK -> Lucide.drawable.lucide_ic_check
        Ico.CIRCLE_CHECK -> Lucide.drawable.lucide_ic_circle_check
        Ico.UNDO -> Lucide.drawable.lucide_ic_undo_2
        Ico.RIGHT -> Lucide.drawable.lucide_ic_chevron_right
        Ico.DOWN -> Lucide.drawable.lucide_ic_chevron_down
        Ico.UP -> Lucide.drawable.lucide_ic_chevron_up
        Ico.BACK -> Lucide.drawable.lucide_ic_chevron_left
        Ico.SPEAKER -> Lucide.drawable.lucide_ic_volume_2
        Ico.ADD_PERSON -> Lucide.drawable.lucide_ic_user_plus
        Ico.ARROW_UP -> Lucide.drawable.lucide_ic_arrow_up
        Ico.ARROW_DOWN -> Lucide.drawable.lucide_ic_arrow_down
        Ico.CLOSE -> Lucide.drawable.lucide_ic_x
        Ico.SHIELD -> Lucide.drawable.lucide_ic_shield_alert
        Ico.SPARKLES -> Lucide.drawable.lucide_ic_sparkles
        Ico.PHONE -> Lucide.drawable.lucide_ic_smartphone
        Ico.OPEN -> Lucide.drawable.lucide_ic_external_link
        Ico.LANGUAGES -> Lucide.drawable.lucide_ic_languages
        Ico.CLOUD -> Lucide.drawable.lucide_ic_cloud
        Ico.CHIP -> Lucide.drawable.lucide_ic_cpu
        Ico.REMOVE -> Lucide.drawable.lucide_ic_trash_2
        Ico.LIST -> Lucide.drawable.lucide_ic_list_checks
        Ico.MESSAGE -> Lucide.drawable.lucide_ic_message_circle
        Ico.IMAGE -> Lucide.drawable.lucide_ic_image
        Ico.DOWNLOAD -> Lucide.drawable.lucide_ic_download
        Ico.PEOPLE -> Lucide.drawable.lucide_ic_users
        Ico.RETRY -> Lucide.drawable.lucide_ic_rotate_cw
        Ico.ARROW_RIGHT -> Lucide.drawable.lucide_ic_arrow_right
        Ico.PLAY -> Lucide.drawable.lucide_ic_play
    }
}
