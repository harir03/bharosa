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
        permissions = listOf(
            PermissionItem("mic", Words("Microphone", "माइक", "మైక్"), Words("To hear you.", "आपको सुनने के लिए।", "మీ మాట వినడానికి."), true, false),
            PermissionItem("dnd", Words("Do Not Disturb", "डू नॉट डिस्टर्ब", "డూ నాట్ డిస్టర్బ్"), Words("To make calls ring again.", "कॉल की घंटी वापस लाने के लिए।", "కాల్స్ మళ్ళీ మోగించడానికి."), true, false),
            PermissionItem("write", Words("Change settings", "सेटिंग बदलना", "సెట్టింగ్స్ మార్చడం"), Words("For text size and brightness.", "अक्षर और रोशनी के लिए।", "అక్షరాలు, వెలుతురు కోసం."), false, false),
            PermissionItem("access", Words("Press buttons for you", "आपके लिए बटन दबाना", "మీ కోసం బటన్లు నొక్కడం"), Words("Bharosa presses one switch after your yes.", "आपकी हाँ के बाद एक बटन।", "మీ అవును తర్వాత ఒక స్విచ్."), false, true),
        )
    },
    Frame_("10-setup-downloads", "te-IN", null, { s -> SetupScreen(s, noop) }) {
        setupStep = SetupStep.DOWNLOADS
        downloads = listOf(
            DownloadItem("te", Words("Telugu speech + voice", "तेलुगु बोली + आवाज़", "తెలుగు మాట + గొంతు"), DownloadState.DONE),
            DownloadItem("hi", Words("Hindi speech + voice", "हिंदी बोली + आवाज़", "హిందీ మాట + గొంతు"), DownloadState.RUNNING, 0.62f),
            DownloadItem("en", Words("English speech + voice", "अंग्रेज़ी बोली + आवाज़", "ఇంగ్లీష్ మాట + గొంతు"), DownloadState.DONE),
            DownloadItem("gemma", Words("Offline AI (Gemma)", "ऑफ़लाइन AI (जेम्मा)", "ఆఫ్‌లైన్ AI (జెమ్మా)"), DownloadState.RUNNING, 0.42f, "1.1 / 2.6 GB"),
            DownloadItem("cloud", Words("Cloud AI", "क्लाउड AI", "క్లౌడ్ AI"), DownloadState.DONE, null, "CONNECTED"),
        )
    },
    Frame_("11-trusted-people", "te-IN", null, { s -> TrustedScreen(s, noop) {} }),
    Frame_("12-scam-result", "te-IN", Tab.HOME, home) {
        val msg = "Your KYC expires today. Click bit.ly/kyc-upd or your account will be blocked."
        result = ResultCard(TrustedAsk.About.SCAM, msg, null, true, CheckVerdict.of(ScamCheck.check(msg)))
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
}
