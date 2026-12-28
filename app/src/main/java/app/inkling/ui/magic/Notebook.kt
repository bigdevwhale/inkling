package app.inkling.ui.magic

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.inkling.container
import app.inkling.data.Note
import app.inkling.domain.Notes
import app.inkling.domain.Timetable
import app.inkling.domain.count
import app.inkling.domain.fmtDayYear
import app.inkling.domain.monthShort
import app.inkling.domain.nowMin
import app.inkling.domain.relDay
import app.inkling.domain.tr
import app.inkling.ui.Data
import app.inkling.ui.Nav
import app.inkling.ui.Screen
import app.inkling.ui.components.Btn
import app.inkling.ui.components.Chip
import app.inkling.ui.components.Empty
import app.inkling.ui.components.Field
import app.inkling.ui.components.Ghost
import app.inkling.ui.components.Icon
import app.inkling.ui.components.Icons
import app.inkling.ui.components.Page
import app.inkling.ui.components.SubjectPicker
import app.inkling.ui.components.parchment
import app.inkling.ui.components.pickDate
import app.inkling.ui.components.subjectColor
import app.inkling.ui.theme.C
import app.inkling.ui.theme.T
import java.time.LocalDate

private val LINE = 25.sp
/** Handwriting height: every line of text sits on a line of the page. */
private val hand: TextStyle get() = T.body.copy(fontSize = 16.sp, lineHeight = LINE, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))

/** The lines of a school notebook under text written in [hand]. */
private fun Modifier.ruled() = drawBehind {
    val step = LINE.toPx(); val ink = C.mana.copy(alpha = .28f); var y = step - 2.dp.toPx()
    while (y < size.height) { drawLine(ink, Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); y += step }
}

/** [text] with the words of the search marked. */
private fun marked(text: String, query: String): AnnotatedString = buildAnnotatedString {
    append(text)
    Notes.hits(text, query).forEach { addStyle(SpanStyle(background = C.gold.copy(alpha = .4f)), it.first, it.last + 1) }
}

/**
 * A leaf of the notebook: the date in the margin behind the red line, the topic, the notes and the photos of the pages.
 * [brief] shows only its beginning; [subject] names the notebook when leaves of several lie together.
 */
@Composable
fun NoteLeaf(n: Note, d: Data, brief: Boolean = false, subject: Boolean = false, query: String = "", onCast: (() -> Unit)? = null, onClick: () -> Unit) {
    val date = LocalDate.ofEpochDay(n.day)
    val red = C.bad.copy(alpha = .45f)
    Row(Modifier.fillMaxWidth().parchment(14.dp).clickable(onClick = onClick).height(IntrinsicSize.Min)) {
        Column(Modifier.width(46.dp).padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${date.dayOfMonth}", style = T.numS)
            Text(monthShort(date.monthValue), style = T.tiny)
            if (date.year != LocalDate.ofEpochDay(d.today).year) Text("${date.year}", style = T.tiny)
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(red))
        Column(Modifier.weight(1f).padding(start = 10.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
            if (subject) d.subById[n.subjectId]?.let { Text(it.name, style = T.tiny.copy(color = subjectColor(it)), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (n.title.isNotBlank()) Text(marked(n.title, query), style = T.h3, modifier = Modifier.padding(bottom = 2.dp), maxLines = if (brief) 1 else 4, overflow = TextOverflow.Ellipsis)
            if (n.text.isNotBlank()) Text(marked(n.text, query), style = hand, modifier = Modifier.fillMaxWidth().ruled(), maxLines = if (brief) 3 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
            if (brief) { if (n.photos.isNotEmpty()) Text(count(n.photos.size, "фото", "фото", "фото", "photo", "photos"), style = T.tiny, modifier = Modifier.padding(top = 4.dp)) }
            else PhotoStrip(n.photos, Modifier.padding(top = 8.dp))
            if (onCast != null && Notes.spell(n) != null) {
                val known = d.spells.any { it.id == n.spellId }
                Row(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).then(if (known) Modifier else Modifier.background(C.accSoft).clickable(onClick = onCast)).padding(horizontal = if (known) 0.dp else 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (known) Icons.CHECK else Icons.SPARK, if (known) C.mute else C.acc, 14.dp); Spacer(Modifier.width(6.dp))
                    Text(if (known) tr("Есть в гримуаре", "In the grimoire") else tr("В гримуар", "Into the grimoire"), style = T.smallB.copy(color = if (known) C.mute else C.acc))
                }
            }
        }
    }
}

/** A subject's notebook, leaf after leaf (#12); [subjectId] 0 – the notes of all subjects. */
@Composable
fun NotebookPage(subjectId: Long, d: Data, nav: Nav) {
    val c = LocalContext.current.container
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableLongStateOf(subjectId) }
    var oldFirst by remember { mutableStateOf(false) }
    val all = d.notes.filter { subjectId == 0L || it.subjectId == subjectId }
    val list = remember(d.notes, query, filter, oldFirst) {
        all.filter { (filter == 0L || it.subjectId == filter) && Notes.found(it, query) }
            .sortedWith(compareBy({ it.day }, { it.id })).let { if (oldFirst) it else it.reversed() } }
    val add = tr("Новая запись", "New entry")
    Page(d.subById[subjectId]?.name ?: tr("Конспекты", "Notes"), nav::pop, scroll = false, action = {
        Box(Modifier.size(40.dp).clip(CircleShape).clickable { nav.push(Screen.NoteEdit(0, filter)) }.semantics { contentDescription = add }, contentAlignment = Alignment.Center) { Icon(Icons.PLUS, C.ink, 22.dp) } }) {
        if (all.isEmpty()) {
            Empty(tr("Тетрадь пока чистая. Запишите, что было на уроке, – или сфотографируйте страницу.", "The notebook is blank. Write down what the lesson was about – or take a photo of the page."))
            Btn(tr("Первая запись", "The first entry"), Modifier.fillMaxWidth()) { nav.push(Screen.NoteEdit(0, filter)) }
            return@Page
        }
        Field(query, { query = it }, tr("Найти в конспектах", "Search the notes"), Modifier.fillMaxWidth())
        val subs = all.map { it.subjectId }.distinct().mapNotNull { d.subById[it] }
        if (subjectId == 0L && subs.size > 1) SubjectPicker(subs, filter, Modifier.padding(top = 8.dp)) { filter = if (filter == it) 0 else it }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(count(list.size, "запись", "записи", "записей", "entry", "entries"), style = T.small, modifier = Modifier.weight(1f))
            if (list.size > 1) Text(if (oldFirst) tr("сначала старые", "oldest first") else tr("сначала новые", "newest first"), style = T.smallB.copy(color = C.acc),
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { oldFirst = !oldFirst }.padding(6.dp))
        }
        if (list.isEmpty()) Empty(tr("Ничего не нашлось", "Nothing found"))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp)) {
            items(list, key = { it.id }) { n ->
                NoteLeaf(n, d, subject = subjectId == 0L && filter == 0L, query = query, onCast = { c.write { castNote(n.id); say(tr("Сфинкс спросит об этом завтра", "The sphinx will ask about it tomorrow")) } }) { nav.push(Screen.NoteEdit(n.id)) }
            }
        }
    }
}

/** Writing in the notebook: one leaf the size of the screen. It saves itself – on the way back and whenever the app is left. */
@Composable
fun NotePage(scr: Screen.NoteEdit, d: Data, nav: Nav) {
    if (scr.id != 0L && d.notes.none { it.id == scr.id }) return   // still loading, or just deleted
    val c = LocalContext.current.container
    val ctx = LocalContext.current
    val start = remember { d.notes.firstOrNull { it.id == scr.id }
        // the id is known from the start, so a leaf saved twice is still one leaf
        ?: Note(id = System.currentTimeMillis(), created = d.today, day = d.today, subjectId = scr.subjectId.takeIf { it != 0L }
            ?: Timetable.on(d.s, d.slots, d.today).lastOrNull { it.start <= nowMin() }?.subjectId ?: d.active.firstOrNull()?.id ?: 0) }
    var sub by remember { mutableLongStateOf(start.subjectId) }
    LaunchedEffect(d.active.size) { if (sub == 0L) sub = d.active.firstOrNull()?.id ?: 0L }
    var day by remember { mutableLongStateOf(start.day) }
    var title by remember { mutableStateOf(start.title) }
    var text by remember { mutableStateOf(start.text) }
    val photos = remember { PhotoState(start.photos) }
    var pick by remember { mutableStateOf(scr.id == 0L && scr.subjectId == 0L) }
    var sure by remember { mutableStateOf(false) }
    fun leaf() = start.copy(subjectId = sub, day = day, title = title.trim(), text = text.trimEnd(), photo = photos.text)
    fun save() { val n = leaf(); if (n != start || d.notes.any { it.id == n.id && it.copy(spellId = start.spellId) != n }) c.write { saveNote(n) } }
    fun close() { if (!photos.busy) { save(); nav.pop() } }
    val stop by rememberUpdatedState(::save)
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) stop() }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
    val saved = d.notes.firstOrNull { it.id == start.id }
    Page(if (scr.id == 0L) tr("Новая запись", "New entry") else tr("Конспект", "Notes"), ::close, scroll = false, action = {
        Text(tr("Готово", "Done"), style = T.bodyB.copy(color = if (photos.busy) C.mute else C.acc), modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { close() }.padding(horizontal = 12.dp, vertical = 9.dp)) }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(d.subById[sub]?.name ?: tr("Предмет", "Subject"), pick, Modifier.weight(1f, fill = false), subjectColor(d.subById[sub])) { pick = !pick }
                Chip(if (d.today - day in 0..1) relDay(day, d.today) else fmtDayYear(day), false) { pickDate(ctx, day) { day = it } }
            }
            if (pick) SubjectPicker(d.active, sub, Modifier.padding(top = 8.dp)) { sub = it; pick = false }
            Column(Modifier.padding(top = 10.dp, bottom = 2.dp).fillMaxWidth().parchment(14.dp).padding(horizontal = 14.dp, vertical = 12.dp)) {
                Blank(title, { title = it }, tr("Тема урока", "What it was about"), T.h2, single = true)
                Spacer(Modifier.height(6.dp))
                // a tall leaf from the start: there is room for more than a line
                Blank(text, { text = it }, tr("Что было, что важно, примеры…", "What happened, what matters, examples…"), hand, Modifier.heightIn(min = 300.dp).ruled())
            }
            PhotoField(photos, tr("Снять страницу", "Shoot the page"), Modifier.padding(top = 10.dp))
            val n = leaf()
            if (saved != null && d.spells.any { it.id == saved.spellId }) Text(tr("Есть в гримуаре: сфинкс спросит", "In the grimoire: the sphinx will ask"), style = T.small, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
            else if (Notes.spell(n) != null) Ghost(tr("В гримуар – сфинкс спросит завтра", "Into the grimoire – the sphinx asks tomorrow"), Modifier.fillMaxWidth().padding(top = 14.dp)) {
                c.write { saveNote(n); castNote(n.id) } }
            if (saved != null) Ghost(if (sure) tr("Точно удалить?", "Delete for good?") else tr("Удалить", "Delete"), Modifier.fillMaxWidth().padding(top = 8.dp), color = C.bad) {
                if (sure) { c.write { deleteNote(start.id) }; nav.pop() } else sure = true }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** A field without a frame, right on the paper. The line being written stays above the keyboard however long the notes grow. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Blank(value: String, onChange: (String) -> Unit, hint: String, style: TextStyle, modifier: Modifier = Modifier, single: Boolean = false) {
    var tv by remember { mutableStateOf(TextFieldValue(value)) }
    var focused by remember { mutableStateOf(false) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val view = remember { BringIntoViewRequester() }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(layout, tv.selection, focused, keyboard) {
        val l = layout
        if (focused && l != null) { val r = l.getCursorRect(tv.selection.end.coerceAtMost(l.layoutInput.text.length)); view.bringIntoView(r.copy(bottom = r.bottom + r.height)) }
    }
    BasicTextField(tv, { tv = it; if (it.text != value) onChange(it.text) }, modifier.fillMaxWidth().bringIntoViewRequester(view).onFocusChanged { focused = it.isFocused }, textStyle = style, singleLine = single,
        onTextLayout = { layout = it }, cursorBrush = SolidColor(C.acc), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)) { inner ->
        Box { if (value.isEmpty()) Text(hint, style = style.copy(color = C.mute)); inner() } }
}
