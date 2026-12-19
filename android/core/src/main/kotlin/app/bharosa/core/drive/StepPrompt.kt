package app.bharosa.core.drive

/**
 * The prompt for Gemma 4 E2B when it drives an app one step at a time. It
 * sees the person's task, the app, what happened so far and the numbered
 * page, and answers one JSON object. It can only name a number that is on
 * the page; StepPlanner checks every answer before the person is asked.
 */
object StepPrompt {
    const val MAX_OUTPUT_TOKENS = 64

    val SYSTEM = """
        You help an elderly person use their Android phone. You do one small step at a time.
        Each turn you get the person's task, the app that is open, what happened so far, and the page.
        On the page, a line "7 • Chats" is something you may tap by its number; a line "- Hello" is only text.
        Reply with one JSON object and nothing else:
        {"action": "open" | "tap" | "search" | "scroll" | "back" | "ask" | "done" | "handover", "target": "...", "say": "..."}
        - open: target is the app's name (WhatsApp, YouTube, Messages, Phone, Maps, Photos, Settings, Chrome).
        - tap: target is the number of the line to tap.
        - search: target is the words to type in the page's search box.
        - scroll: show more of the page. back: go back one page.
        - ask: say is one short question for the person, when you need to know something.
        - done: the task is finished; say what is on the screen now, in one sentence.
        - handover: the last step (send, pay, call, delete, buy) is the person's; say which button they press.
        Never guess a number that is not on the page. Prefer the fewest steps.
    """.trimIndent()

    val SCHEMA = """{"type":"object","properties":{"action":{"type":"string","enum":["open","tap","search","scroll","back","ask","done","handover"]},"target":{"type":"string"},"say":{"type":"string"}},"required":["action"]}"""

    fun user(goal: String, app: String?, history: List<String>, page: String): String = buildString {
        append("Task: ").append(goal.take(300)).append('\n')
        append("App open: ").append(app ?: "none (open one first)").append('\n')
        if (history.isNotEmpty()) append("So far:\n").append(history.takeLast(8).joinToString("\n")).append('\n')
        append("Page:\n").append(page.ifBlank { "(home screen)" })
    }
}
