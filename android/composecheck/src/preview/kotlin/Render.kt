// Renders every ui2 screen to PNG with desktop Compose (Skia), so the new UI can be
// looked at on a machine with no Android SDK. Same composables as the phone; sample
// state here. Fonts: Geist from app/src/compose/res/font; Telugu and Devanagari come
// from the system font fallback (install Noto Sans Telugu and Devanagari).
// Icons: the Lucide vector XML from the icons-lucide-android AAR (path in -Dlucide.aar).
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.loadXmlImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import app.bharosa.core.RecipeId
import app.bharosa.core.Stage
import app.bharosa.core.Step
import app.bharosa.core.check.AiCheck
import app.bharosa.core.check.ScamCheck
import app.bharosa.core.flow.Parts
import app.bharosa.core.flow.Readout
import app.bharosa.core.flow.Words
import app.bharosa.core.ui.CheckVerdict
import app.bharosa.core.ui.Phase
import app.bharosa.core.ui.TaskDetails
import app.bharosa.core.ui.TrustedAsk
import app.bharosa.ui2.Frame
import app.bharosa.ui2.contracts.Channel
import app.bharosa.ui2.contracts.DownloadItem
import app.bharosa.ui2.contracts.GuideCard
import app.bharosa.core.setup.ItemState
import app.bharosa.core.setup.OnboardingPlan
import app.bharosa.core.setup.PhoneState
import app.bharosa.core.setup.PlanStep
import app.bharosa.core.setup.PlanWords
import app.bharosa.core.setup.SetupId
import app.bharosa.core.setup.SetupItem
import app.bharosa.core.setup.SetupWords
import app.bharosa.ui2.contracts.DownloadState
import app.bharosa.ui2.contracts.FeedEntry
import app.bharosa.ui2.contracts.PermissionItem
import app.bharosa.ui2.contracts.SetupStep
import app.bharosa.ui2.contracts.TrustedPerson
import app.bharosa.ui2.kit.Ico
import app.bharosa.ui2.kit.IconSource
import app.bharosa.ui2.kit.LocalIcons
import app.bharosa.ui2.kit.Tab
import app.bharosa.ui2.screens.DidTab
import app.bharosa.ui2.screens.HomeTab
import app.bharosa.ui2.screens.SettingsTab
import app.bharosa.ui2.screens.SetupScreen
import app.bharosa.ui2.screens.TasksTab
import app.bharosa.ui2.screens.TrustedScreen
import app.bharosa.ui2.state.AskCard
import app.bharosa.ui2.state.DoneCard
import app.bharosa.ui2.state.ResultCard
import app.bharosa.ui2.state.SettingsState
import app.bharosa.ui2.state.UiActions
import app.bharosa.ui2.state.UiStore
import app.bharosa.ui2.state.taskList
import app.bharosa.ui2.theme.BharosaTheme
import app.bharosa.ui2.theme.Fonts
import org.jetbrains.skia.EncodedImageFormat
import org.xml.sax.InputSource
import java.io.File
import java.util.zip.ZipFile

private val fontDir = File("../app/src/compose/res/font")
private val fonts = Fonts(
    FontFamily(
        Font(File(fontDir, "geist_regular.ttf"), FontWeight.Normal),
        Font(File(fontDir, "geist_medium.ttf"), FontWeight.Medium),
        Font(File(fontDir, "geist_semibold.ttf"), FontWeight.SemiBold),
    ),
    FontFamily(Font(File(fontDir, "geist_mono_regular.ttf"), FontWeight.Normal)),
)

private val aar = ZipFile(System.getProperty("lucide.aar"))

private object XmlIcons : IconSource {
    @Composable override fun painter(i: Ico): Painter {
        val v = remember(i) { aar.getInputStream(aar.getEntry("res/drawable/${i.res}.xml")).use { loadXmlImageVector(InputSource(it), Density(1f)) } }
        return rememberVectorPainter(v)
    }
}

private val noop = object : UiActions {}

private val labels: Map<RecipeId, Words> = mapOf(
    RecipeId.CALLS_SILENT to Words("Calls not ringing", "कॉल की घंटी नहीं बज रही", "కాల్ మోగట్లేదు"),
    RecipeId.APP_NOTIFICATIONS to Words("WhatsApp messages not coming", "व्हाट्सएप मैसेज नहीं आ रहे", "వాట్సాప్ మెసేజులు రావట్లేదు"),
    RecipeId.MESSAGES_LATE to Words("Messages come late", "मैसेज देर से आते हैं", "మెసేజులు ఆలస్యంగా వస్తున్నాయి"),
    RecipeId.DATA_SAVER to Words("Internet not working", "इंटरनेट नहीं चल रहा", "ఇంటర్నెట్ రావట్లేదు"),
    RecipeId.TEXT_TOO_SMALL to Words("Text too small", "अक्षर छोटे हैं", "అక్షరాలు చిన్నగా ఉన్నాయి"),
    RecipeId.SCREEN_DIM to Words("Screen too dark", "स्क्रीन अंधेरी है", "స్క్రీన్ చీకటిగా ఉంది"),
    RecipeId.PHONE_FULL to Words("Phone is full", "फ़ोन भर गया है", "ఫోన్ నిండిపోయింది"),
    RecipeId.TORCH_ON to Words("Turn on torch", "टॉर्च जलाओ", "టార్చ్ వెయ్యి"),
    RecipeId.SET_ALARM to Words("Alarm at 6 in the morning", "सुबह 6 बजे अलार्म", "ఉదయం 6కి అలారం"),
    RecipeId.VOLUME_UP to Words("Louder", "आवाज़ बढ़ाओ", "వాల్యూమ్ పెంచు"),
    RecipeId.CALENDAR_ADD to Words("Add a doctor's visit", "डॉक्टर की मुलाक़ात जोड़ो", "డాక్టర్ దగ్గరికి వెళ్ళడం చేర్చు"),
    RecipeId.NAVIGATE to Words("Way to the hospital", "अस्पताल का रास्ता", "ఆసుపత్రికి దారి"),
)

private fun store(lang: String) = UiStore().apply {
    this.lang = lang
    name = "Lakshmi"
    tasks = taskList(labels)
    settings = SettingsState(cloud = false, modelLine = "Gemma is ready on this phone. gemma-4-E2B-it.litertlm · ready (GPU)", readAloud = true, showDetails = true)
    trusted = listOf(
        TrustedPerson("1", "Ravi", "Son", Channel.WHATSAPP),
        TrustedPerson("2", "Priya", "Daughter", Channel.WHATSAPP),
        TrustedPerson("3", "Suresh", "Friend", Channel.SMS),
    )
}

private val details = TaskDetails.rows(TaskDetails.Inputs(
    listOf(Step(0, Stage.HEARD, "", 640.0), Step(0, Stage.PICKED, "", 412.0), Step(0, Stage.DETECT, "", 18.0), Step(0, Stage.FIX, "", 220.0), Step(0, Stage.VERIFY, "", 35.0)),
    9_840.0, 82, 82, 31.4, 31.9, Readout.Ram(88_000, 3_100_000_000, 8_000_000_000), 0, "Gemma 4 E2B on this phone", null,
))

private class Frame_(val name: String, val lang: String, val tab: Tab?, val screen: @Composable (UiStore) -> Unit, val fontScale: Float = 1f, val prep: UiStore.() -> Unit = {})

private val home: @Composable (UiStore) -> Unit = { s -> HomeTab(s, noop) }

private val frames = listOf(
    Frame_("01-home", "te-IN", Tab.HOME, home),
    Frame_("02-listening", "te-IN", Tab.HOME, home) { phase = Phase.LISTENING; live = "నా ఫోన్ మోగడం లేదు"; liveEnglish = "My phone is not ringing"; level = 0.7f },
    Frame_("03-ask", "te-IN", Tab.HOME, home) {
        phase = Phase.ASKING
        ask = AskCard("మీ ఫోన్ నిశ్శబ్దంలో ఉంది, అందుకే కాల్స్ మోగట్లేదు. రింగ్ ఆన్ చేయనా?", Parts.NAMES.getValue(RecipeId.CALLS_SILENT).te, true)
    },
    Frame_("04-done", "te-IN", Tab.HOME, home) { phase = Phase.DONE; done = DoneCard("అయిపోయింది. ఇప్పుడు కాల్స్ మోగుతాయి. రింగ్ వాల్యూమ్ 5/7 అని చూశాను.", true, true, details) },
    Frame_("05-all-tasks", "te-IN", Tab.TASKS, { s -> TasksTab(s, noop) }),
    Frame_("06-what-i-did", "te-IN", Tab.DID, { s -> DidTab(s, noop) }) {
        feed = listOf(
            FeedEntry("a", 1766228400000, Parts.NAMES.getValue(RecipeId.CALLS_SILENT), "నా ఫోన్ మోగడం లేదు", Words("Done", "हो गया", "అయిపోయింది"), true, true, true),
            FeedEntry("b", 1766224800000, Parts.NAMES.getValue(RecipeId.TORCH_ON), "torch on karo", Words("You said no", "आपने मना किया", "మీరు వద్దన్నారు"), false, false, false),
            FeedEntry("c", 1766142000000, Parts.NAMES.getValue(RecipeId.SET_ALARM), "ఉదయం 6కి అలారం", Words("Done", "हो गया", "అయిపోయింది"), true, false, true),
        )
    },
    Frame_("07-settings", "te-IN", Tab.SETTINGS, { s -> SettingsTab(s, noop) {} }),
    Frame_("08-setup-language", "te-IN", null, { s -> SetupScreen(s, noop) }) { setupStep = SetupStep.LANGUAGE },
    Frame_("09-setup-permissions", "te-IN", null, { s -> SetupScreen(s, noop) }) {
        setupStep = SetupStep.PERMISSIONS
        fun w(t: app.bharosa.core.fix.Tri) = Words(t.en, t.hi, t.te)
        val p = OnboardingPlan()
        val granted = setOf(PlanStep.ACCESSIBILITY, PlanStep.MIC, PlanStep.NOTIFICATIONS)
        permissions = PlanStep.entries.filter { it.perm != null }.take(7).map {
            PermissionItem(it.name, w(PlanWords.title(it)), w(PlanWords.why(it)), it in granted, it.optional)
        }
        val v = p.view(PhoneState(granted = granted.mapNotNull { it.perm }.toSet(), cursorReady = true))
        guide = GuideCard(PlanStep.CALENDAR.name, w(PlanWords.title(PlanStep.CALENDAR)),
            w(PlanWords.instruction(PlanStep.CALENDAR, true, true, "Bharosa")), w(PlanWords.ALLOW), v.showAgain, true)
    },
    Frame_("10-setup-downloads", "te-IN", null, { s -> SetupScreen(s, noop) }) {
        setupStep = SetupStep.DOWNLOADS
        downloadsStarted = true
        fun w(t: app.bharosa.core.fix.Tri) = Words(t.en, t.hi, t.te)
        fun item(id: SetupId, state: DownloadState, i: SetupItem, note: Boolean = false) =
            DownloadItem(id.name, w(SetupWords.label(id)), state, i.progress, null, if (note) w(SetupWords.line(i)) else null)
        downloads = listOf(
            item(SetupId.SPEECH_TE, DownloadState.DONE, SetupItem(SetupId.SPEECH_TE, ItemState.READY)),
            item(SetupId.SPEECH_HI, DownloadState.RUNNING, SetupItem(SetupId.SPEECH_HI, ItemState.WORKING, 0.62f)),
            item(SetupId.SPEECH_EN, DownloadState.DONE, SetupItem(SetupId.SPEECH_EN, ItemState.DONE)),
            item(SetupId.VOICE_TE, DownloadState.RUNNING, SetupItem(SetupId.VOICE_TE, ItemState.WORKING), note = true),
            item(SetupId.VOICE_HI, DownloadState.WAITING, SetupItem(SetupId.VOICE_HI, ItemState.NEEDED), note = true),
            item(SetupId.VOICE_EN, DownloadState.DONE, SetupItem(SetupId.VOICE_EN, ItemState.READY)),
            item(SetupId.GEMMA, DownloadState.RUNNING, SetupItem(SetupId.GEMMA, ItemState.WORKING, 0.42f)),
            item(SetupId.CLOUD_AI, DownloadState.NOT_ON_PHONE, SetupItem(SetupId.CLOUD_AI, ItemState.NOT_POSSIBLE), note = true),
        )
    },
    Frame_("11-trusted-people", "te-IN", null, { s -> TrustedScreen(s, noop) {} }),
    Frame_("12-scam-result", "te-IN", Tab.HOME, home) {
        val msg = "Your KYC expires today. Click bit.ly/kyc-upd or your account will be blocked."
        // What "Check my screen" shows: the screen check's verdict (core/check/ScreenJudge) on the words read.
        result = ResultCard(TrustedAsk.About.SCAM, msg, null, true,
            CheckVerdict.of(app.bharosa.core.check.ScreenJudge.judge("com.whatsapp", app.bharosa.core.check.ScreenAsk.SCAM, msg, null, null, null)))
    },
    Frame_("13-ai-result", "te-IN", Tab.HOME, home) {
        result = ResultCard(TrustedAsk.About.AI_PHOTO, null, null, true, CheckVerdict.of(AiCheck.Result(AiCheck.Verdict.MADE_BY_AI, null, listOf("trainedAlgorithmicMedia"))))
    },
    Frame_("14-home-hindi-cloud", "hi-IN", Tab.HOME, home) { cloud = true },
    Frame_("16-home-big-text", "te-IN", Tab.HOME, home, fontScale = 1.3f),
    Frame_("17-ask-big-text", "te-IN", Tab.HOME, home, fontScale = 1.3f) {
        phase = Phase.ASKING
        ask = AskCard("మీ ఫోన్ నిశ్శబ్దంలో ఉంది, అందుకే కాల్స్ మోగట్లేదు. రింగ్ ఆన్ చేయనా?", Parts.NAMES.getValue(RecipeId.CALLS_SILENT).te, true)
    },
    Frame_("15-ask-english", "en-IN", Tab.HOME, home) {
        phase = Phase.ASKING
        ask = AskCard("Your phone is on silent, so calls don't ring. Shall I turn ringing on?", "Call ringing", true)
    },
)

fun main(args: Array<String>) {
    val out = File("build/previews").apply { mkdirs() }
    val w = 412; val h = 892; val scale = 2f
    for (f in frames) {
        if (args.isNotEmpty() && args.none { f.name.startsWith(it) }) continue
        val s = store(f.lang).apply(f.prep)
        val scene = ImageComposeScene((w * scale).toInt(), (h * scale).toInt(), Density(scale, f.fontScale)) {
            CompositionLocalProvider(LocalIcons provides XmlIcons) {
                BharosaTheme(fonts) { Frame(s, noop, f.tab, {}, showBar = f.tab != null) { f.screen(s) } }
            }
        }
        val img = scene.render(500_000_000L)
        File(out, "${f.name}.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
        println("rendered ${f.name}")
    }
    if (args.isEmpty()) contactSheet(out)
}

/** 00-all-screens.png: every frame, half size, six to a row, each under its name. */
private fun contactSheet(dir: File) {
    val files = dir.listFiles { f -> f.name.endsWith(".png") && !f.name.startsWith("00-") }!!.sortedBy { it.name }
    val cols = 6; val tw = 412; val th = 892; val cw = 440; val ch = 964; val top = 64
    val rows = (files.size + cols - 1) / cols
    val sheet = java.awt.image.BufferedImage(cols * cw, rows * ch, java.awt.image.BufferedImage.TYPE_INT_RGB)
    val g = sheet.createGraphics()
    g.color = java.awt.Color(10, 10, 10); g.fillRect(0, 0, sheet.width, sheet.height)
    g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC)
    g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    g.font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, File("../app/src/compose/res/font/geist_mono_regular.ttf")).deriveFont(20f)
    files.forEachIndexed { i, f ->
        val x = (i % cols) * cw + 24; val y = (i / cols) * ch + top
        g.drawImage(javax.imageio.ImageIO.read(f), x, y, tw, th, null)
        g.color = java.awt.Color(160, 160, 160)
        g.drawString(f.nameWithoutExtension.uppercase(), x, y - 14)
    }
    g.dispose()
    javax.imageio.ImageIO.write(sheet, "png", File(dir, "00-all-screens.png"))
    println("rendered 00-all-screens")
}
