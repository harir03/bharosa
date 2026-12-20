package app.bharosa.ui2.state

import app.bharosa.core.RecipeId
import app.bharosa.core.flow.Words
import app.bharosa.core.ui.ScreenWords

/** Keys of the "Check my screen" buttons (not recipes). */
object CheckKeys {
    const val SCAM = "SCAM_CHECK"
    const val AI = "AI_CHECK"
    const val EXPLAIN = "EXPLAIN_SCREEN"
    const val CAMERA = "CAMERA"
}

/**
 * The All tasks list: every recipe's big-button label (Recipes.labels), fixes
 * first, then everyday tasks, then the screen checks.
 */
fun taskList(labels: Map<RecipeId, Words>): List<TaskItem> =
    labels.map { (id, w) -> TaskItem(id.name, w, if (id.kind == RecipeId.Kind.FIX) TaskGroup.FIX else TaskGroup.EVERYDAY) } +
        listOf(
            TaskItem(CheckKeys.SCAM, ScreenWords.OFTEN_SCAM, TaskGroup.CHECK),
            TaskItem(CheckKeys.AI, ScreenWords.OFTEN_AI, TaskGroup.CHECK),
            TaskItem(CheckKeys.EXPLAIN, ScreenWords.EXPLAIN_SCREEN, TaskGroup.CHECK),
            TaskItem(CheckKeys.CAMERA, ScreenWords.CAMERA_EXPLAIN, TaskGroup.CHECK),
        )
