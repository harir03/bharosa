package app.bharosa.core.flow

import app.bharosa.core.RecipeId
import app.bharosa.core.fix.Alarm
import app.bharosa.core.fix.Event
import app.bharosa.core.fix.Route
import java.io.File
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** The big-button list must work for every recipe, the two new ones (CALENDAR_ADD, NAVIGATE) included. */
class BigButtonsTest {

    @Test fun tapSlotsGiveARunnablePlanForEveryDoRecipe() {
        val alarm = Alarm.plan(BigButtons.slots(RecipeId.SET_ALARM)).plan
        assertNotNull(alarm)
        assertEquals(6 to 0, alarm.hour to alarm.minute)

        val now = LocalDateTime.of(2026, 12, 17, 9, 0)
        val event = Event.plan(BigButtons.slots(RecipeId.CALENDAR_ADD), now).plan
        assertEquals(Event.DEFAULT_TITLE, event.title)
        assertEquals(LocalDateTime.of(2026, 12, 18, Event.DEFAULT_HOUR, 0), event.begin)

        val route = Route.plan(BigButtons.slots(RecipeId.NAVIGATE))
        assertTrue(route.isHospital)
        for (id in listOf(RecipeId.TORCH_ON, RecipeId.VOLUME_UP, RecipeId.CALLS_SILENT)) assertEquals(emptyMap(), BigButtons.slots(id))
    }

    /** MainActivity draws one button per entry of Recipes.labels; every RecipeId needs one. */
    @Test fun everyRecipeHasABigButtonLabel() {
        val rel = "app/src/main/java/app/bharosa/Recipes.kt"
        val f = listOf(File("../$rel"), File(rel)).firstOrNull { it.isFile } ?: fail("Recipes.kt not found")
        val src = f.readText()
        val block = src.substringAfter("val labels: Map<RecipeId, Say> = mapOf(").substringBefore("\n    )")
        val labelled = Regex("RecipeId\\.(\\w+) to Say\\(").findAll(block).map { RecipeId.valueOf(it.groupValues[1]) }.toSet()
        assertEquals(RecipeId.entries.toSet(), labelled)
    }
}
