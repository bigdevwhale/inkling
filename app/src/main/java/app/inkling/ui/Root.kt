package app.inkling.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.inkling.BuildConfig
import app.inkling.container
import app.inkling.data.Attend
import app.inkling.data.Exam
import app.inkling.data.Grade
import app.inkling.data.Material
import app.inkling.data.Pet
import app.inkling.data.Question
import app.inkling.data.Settings
import app.inkling.data.Slot
import app.inkling.data.Note
import app.inkling.data.Spell
import app.inkling.data.Study
import app.inkling.data.Subject
import app.inkling.data.Task
import app.inkling.data.Ticket
import app.inkling.domain.Engine
import app.inkling.domain.today
import app.inkling.domain.tr
import app.inkling.ui.art.DockArt
import app.inkling.ui.academy.AcademyScreen
import app.inkling.ui.academy.ExamPage
import app.inkling.ui.academy.GradesPage
import app.inkling.ui.academy.MaterialPage
import app.inkling.ui.academy.SubjectPage
import app.inkling.ui.academy.SubjectsPage
import app.inkling.ui.academy.TaskPage
import app.inkling.ui.academy.TimetablePage
import app.inkling.ui.components.Icon
import app.inkling.ui.components.Icons
import app.inkling.ui.home.AddSheet
import app.inkling.ui.home.HomeScreen
import app.inkling.ui.home.Inbox
import app.inkling.ui.magic.CandlePage
import app.inkling.ui.magic.ChestPage
import app.inkling.ui.magic.GrimoirePage
import app.inkling.ui.magic.NotePage
import app.inkling.ui.magic.NotebookPage
import app.inkling.ui.magic.StudyPage
import app.inkling.ui.magic.TeachPage
import app.inkling.ui.magic.WandPage
import app.inkling.ui.pets.PetPage
import app.inkling.ui.pets.PetsScreen
import app.inkling.ui.share.ShareReq
import app.inkling.ui.share.ShareSheet
import app.inkling.ui.stats.StatsScreen
import app.inkling.ui.stats.WrappedPage
import app.inkling.ui.tower.SettingsPage
import app.inkling.ui.tower.ShopPage
import app.inkling.ui.theme.C
import app.inkling.ui.theme.T
import kotlinx.coroutines.delay

/** Where a demo/screenshot launch opens (set from the intent in demo builds only). */
object Start { var tab = 0; var open: String? = null }

/** A page over the tabs. */
sealed class Screen {
    data class PetInfo(val id: Long) : Screen()
    data object Shop : Screen()
    data object Settings : Screen()
    data object Candle : Screen()
    /** A study written by hand ([id] 0) or an existing one. */
    data class StudyEdit(val id: Long = 0, val subjectId: Long = 0) : Screen()
    data class Teach(val subjectId: Long = 0) : Screen()
    data class Grimoire(val quiz: Boolean = false) : Screen()
    data object Chest : Screen()
    /** A subject's notebook; [subjectId] 0 – all of them. */
    data class Notebook(val subjectId: Long = 0) : Screen()
    data class NoteEdit(val id: Long, val subjectId: Long = 0) : Screen()
    data object Wand : Screen()
    data object Subjects : Screen()
    data class SubjectInfo(val id: Long) : Screen()
    data class MaterialInfo(val id: Long, val subjectId: Long = 0) : Screen()
    data class TaskInfo(val id: Long, val subjectId: Long = 0, val kind: String = Task.HW) : Screen()
    data class ExamInfo(val id: Long, val subjectId: Long = 0) : Screen()
    data object Timetable : Screen()
    data object Grades : Screen()
    data class Wrapped(val year: Int) : Screen()
}

class Nav {
    var tab by mutableIntStateOf(0)
    val stack = mutableStateListOf<Screen>()
    var share by mutableStateOf<ShareReq?>(null)
    var add by mutableStateOf(false)
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
}

/** Everything the screens read, collected once. */
class Data(val s: Settings, val subjects: List<Subject>, val slots: List<Slot>, val attends: List<Attend>, val studies: List<Study>, val materials: List<Material>,
           val tasks: List<Task>, val exams: List<Exam>, val tickets: List<Ticket>, val spells: List<Spell>, val questions: List<Question>, val grades: List<Grade>,
           val pets: List<Pet>, val today: Long = today(), val notes: List<Note> = emptyList()) {
    val subById = subjects.associateBy { it.id }
    val active = subjects.filter { !it.archived }
    val team = Engine.team(pets)
    val leader = team.firstOrNull { it.slot == 0 } ?: pets.firstOrNull { it.hatched > 0 }
    val first = studies.minOfOrNull { it.day } ?: today
    fun school(subjectId: Long) = subById[subjectId]?.school ?: "own"
    val due = spells.filter { it.due <= today && !Engine.learned(it) }
    val openTasks = tasks.filter { it.open }.sortedWith(compareBy({ if (it.due == 0L) Long.MAX_VALUE else it.due }, { it.id }))
    val upcoming = exams.filter { !it.done && it.day >= today }.sortedBy { it.day }
    val finished = materials.filter { it.finished > 0 }.sortedBy { it.finished }
}

@Composable
fun Root(s: Settings) {
    val c = LocalContext.current.container
    val subjects by c.dao.subjects().collectAsState(initial = emptyList())
    val slots by c.dao.slots().collectAsState(initial = emptyList())
    val attends by c.dao.attends().collectAsState(initial = emptyList())
    val studies by c.dao.studies().collectAsState(initial = emptyList())
    val materials by c.dao.materials().collectAsState(initial = emptyList())
    val tasks by c.dao.tasks().collectAsState(initial = emptyList())
    val exams by c.dao.exams().collectAsState(initial = emptyList())
    val tickets by c.dao.tickets().collectAsState(initial = emptyList())
    val spells by c.dao.spells().collectAsState(initial = emptyList())
    val notes by c.dao.notes().collectAsState(initial = emptyList())
    val questions by c.dao.questions().collectAsState(initial = emptyList())
    val grades by c.dao.grades().collectAsState(initial = emptyList())
    val pets by c.dao.pets().collectAsState(initial = emptyList())
    val data = remember(s, subjects, slots, attends, studies, materials, tasks, exams, tickets, spells, questions, grades, pets, notes) {
        Data(s, subjects, slots, attends, studies, materials, tasks, exams, tickets, spells, questions, grades, pets, c.clock(), notes) }
    val nav = remember { Nav().apply { tab = Start.tab } }
    var note by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { c.news.collect { note = it; delay(2600); note = null } }
    LaunchedEffect(Unit) { c.tick() }
    LaunchedEffect(Unit) { if (!BuildConfig.SHOTS) while (true) { c.refreshOutside(); delay(30 * 60_000L) } }
    // a candle burning when the app opens: straight to it
    LaunchedEffect(Unit) { if (s.candle.start > 0 || s.candle.restUntil > 0) nav.push(Screen.Candle) }
    LaunchedEffect(Unit) {
        when (val o = Start.open) {
            null -> {}
            "shop" -> nav.push(Screen.Shop); "settings" -> nav.push(Screen.Settings); "candle" -> nav.push(Screen.Candle); "teach" -> nav.push(Screen.Teach())
            "grimoire" -> nav.push(Screen.Grimoire()); "quiz" -> nav.push(Screen.Grimoire(true)); "chest" -> nav.push(Screen.Chest); "wand" -> nav.push(Screen.Wand)
            "subjects" -> nav.push(Screen.Subjects); "timetable" -> nav.push(Screen.Timetable); "grades" -> nav.push(Screen.Grades); "add" -> nav.add = true
            "study" -> nav.push(Screen.StudyEdit()); "notes" -> nav.push(Screen.Notebook()); "note" -> nav.push(Screen.NoteEdit(0))
            "wrapped" -> nav.push(Screen.Wrapped(java.time.LocalDate.now().year))
            else -> {
                val id = o.substringAfter(':').toLongOrNull() ?: -1
                when {
                    o.startsWith("pet:") -> nav.push(Screen.PetInfo(id))
                    o.startsWith("subject:") -> nav.push(Screen.SubjectInfo(id))
                    o.startsWith("notebook:") -> nav.push(Screen.Notebook(id))
                    o.startsWith("note:") -> nav.push(Screen.NoteEdit(id))
                    o.startsWith("material:") -> nav.push(Screen.MaterialInfo(id))
                    o.startsWith("task:") -> nav.push(Screen.TaskInfo(id))
                    o.startsWith("exam:") -> nav.push(Screen.ExamInfo(id))
                    o.startsWith("share:") -> nav.share = ShareReq(app.inkling.ui.share.CardKind.valueOf(o.drop(6).substringBefore(':')), o.drop(6).substringAfter(':', "0").toLong())
                }
            }
        }
        Start.open = null
    }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).statusBarsPadding()) {
                when (nav.tab) {
                    0 -> HomeScreen(data, nav)
                    1 -> AcademyScreen(data, nav)
                    2 -> PetsScreen(data, nav)
                    else -> StatsScreen(data, nav)
                }
            }
            Dock(s, nav.tab, { nav.tab = it }) { nav.add = true }
        }
        for (scr in nav.stack) Box(Modifier.fillMaxSize()) {
            when (scr) {
                is Screen.PetInfo -> PetPage(scr.id, data, nav)
                Screen.Shop -> ShopPage(data, nav)
                Screen.Settings -> SettingsPage(data, nav)
                Screen.Candle -> CandlePage(data, nav)
                is Screen.StudyEdit -> StudyPage(scr, data, nav)
                is Screen.Teach -> TeachPage(scr.subjectId, data, nav)
                is Screen.Grimoire -> GrimoirePage(scr.quiz, data, nav)
                Screen.Chest -> ChestPage(data, nav)
                is Screen.Notebook -> NotebookPage(scr.subjectId, data, nav)
                is Screen.NoteEdit -> NotePage(scr, data, nav)
                Screen.Wand -> WandPage(data, nav)
                Screen.Subjects -> SubjectsPage(data, nav)
                is Screen.SubjectInfo -> SubjectPage(scr.id, data, nav)
                is Screen.MaterialInfo -> MaterialPage(scr, data, nav)
                is Screen.TaskInfo -> TaskPage(scr, data, nav)
                is Screen.ExamInfo -> ExamPage(scr, data, nav)
                Screen.Timetable -> TimetablePage(data, nav)
                Screen.Grades -> GradesPage(data, nav)
                is Screen.Wrapped -> WrappedPage(scr.year, data, nav)
            }
        }
        if (nav.add) AddSheet(data, nav) { nav.add = false }
        if (nav.stack.isEmpty() && !nav.add && !BuildConfig.SHOTS) Inbox(data, nav)
        // a first-visit introduction to whatever is on top (after any news)
        if (!BuildConfig.SHOTS && s.inbox.isEmpty() && nav.share == null && !nav.add) introFor(nav.stack.lastOrNull(), nav.tab, s)?.takeIf { it.id !in s.seen }?.let { IntroSheet(it) }
        nav.share?.let { ShareSheet(it, data) { nav.share = null } }
        AnimatedVisibility(note != null, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp, start = 18.dp, end = 18.dp), enter = fadeIn(), exit = fadeOut()) {
            Text(note ?: "", style = T.bodyB.copy(color = C.bg), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.ink).padding(horizontal = 16.dp, vertical = 11.dp))
        }
    }
}

/**
 * The dock: a shelf floating over the page with four drawn things – the tower, the book, the paw and the chronicle –
 * and the wand in a gold ring in the middle. A lit patch slides under the place chosen, whose picture grows and comes into colour.
 */
@Composable
private fun Dock(s: Settings, sel: Int, onSel: (Int) -> Unit, onAdd: () -> Unit) {
    val tabs = listOf(Triple(tr("Башня", "Tower"), "tower", Icons.TOWER), Triple(if (s.self) tr("Учёба", "Study") else tr("Академия", "Academy"), "academy", Icons.BOOK),
        Triple(tr("Существа", "Creatures"), "pets", Icons.PAW), Triple(tr("Летопись", "Chronicle"), "chronicle", Icons.STATS))
    val still = BuildConfig.SHOTS
    val shelf = RoundedCornerShape(26.dp)
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, top = 18.dp, bottom = 8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(64.dp).shadow(14.dp, shelf, ambientColor = C.shadow, spotColor = C.shadow).clip(shelf).background(C.nav).border(1.dp, C.line, shelf)) {
            // four places of 1 and the gap of 1.1 for the wand between the second and the third
            val unit = maxWidth / 5.1f
            val x by animateDpAsState(unit * (sel + if (sel >= 2) 1.1f else 0f), if (still) spring(stiffness = Spring.StiffnessHigh) else spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow), label = "lit")
            Box(Modifier.offset(x = x).width(unit).height(64.dp).padding(horizontal = 5.dp, vertical = 6.dp).clip(RoundedCornerShape(19.dp)).background(Brush.verticalGradient(listOf(C.accSoft, C.accSoft.copy(alpha = .35f)))))
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEachIndexed { i, (label, art, ic) ->
                    if (i == 2) Box(Modifier.weight(1.1f))
                    val on by animateFloatAsState(if (i == sel) 1f else 0f, if (still) spring(stiffness = Spring.StiffnessHigh) else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "on")
                    val col = lerp(C.mute, C.acc, on.coerceIn(0f, 1f))
                    Column(Modifier.weight(1f).clickable(remember { MutableInteractionSource() }, null) { onSel(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(32.dp).offset(y = (-2).dp * on).scale(.86f + .22f * on), contentAlignment = Alignment.Center) {
                            if (!DockArt(art, 32.dp, vivid = on.coerceIn(0f, 1f))) Icon(ic, col, 24.dp) }
                        Text(label, style = T.tiny.copy(color = col, fontWeight = if (i == sel) androidx.compose.ui.text.font.FontWeight.ExtraBold else T.tiny.fontWeight), maxLines = 1)
                    }
                }
            }
        }
        // the wand: everything that can be added; it stands out of the shelf
        val src = remember { MutableInteractionSource() }
        val pressed by src.collectIsPressedAsState()
        val push by animateFloatAsState(if (pressed) .9f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "push")
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-16).dp).scale(push).size(64.dp).shadow(10.dp, CircleShape, ambientColor = C.acc, spotColor = C.acc)
            .clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFFF3CF7A), Color(0xFFB9811E)))).padding(3.dp)
            .clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFF6A5BD0), Color(0xFF2E2470)))).clickable(src, null, onClick = onAdd), contentAlignment = Alignment.Center) {
            if (!DockArt("wand", 40.dp)) Icon(Icons.WAND, Color.White, 28.dp)
        }
    }
}
