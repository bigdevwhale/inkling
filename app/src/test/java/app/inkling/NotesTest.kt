package app.inkling

import androidx.test.core.app.ApplicationProvider
import app.inkling.data.Note
import app.inkling.data.Photos
import app.inkling.domain.Notes
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Issue #12: a notebook for each subject. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotesTest {
    private val app get() = ApplicationProvider.getApplicationContext<InklingApp>()
    private fun note(title: String = "", text: String = "", photo: String = "") = Note(id = 1, subjectId = 1, day = 10, title = title, text = text, photo = photo, created = 10)

    @Test fun aLeafSavedTwiceIsStillOne() = runBlocking {
        val c = app.container
        c.saveNote(note("Дроби", "Начало")); c.saveNote(note("Дроби", "Начало\nи конец"))
        assertEquals("Начало\nи конец", c.dao.noteList().single().text)
        c.deleteNote(1)
        assertEquals(0, c.dao.noteList().size)
    }

    @Test fun aBlankLeafIsNotKept() = runBlocking {
        val c = app.container
        c.saveNote(note("  ", "\n")); assertEquals(0, c.dao.noteList().size)
    }

    @Test fun aLeafBecomesOneSpellThatFollowsIt() = runBlocking {
        val c = app.container
        c.saveNote(note("Дроби", "Общий знаменатель")); c.castNote(1); c.castNote(1)
        val sp = c.dao.spellList().single()
        assertEquals("Дроби" to "Общий знаменатель", sp.title to sp.text)
        c.saveNote(note("Дроби", "Общий знаменатель и числитель"))
        assertEquals("Общий знаменатель и числитель", c.dao.spellList().single().text)
        assertEquals(sp.id, c.dao.note(1)!!.spellId)
        // rewritten in the grimoire: the notebook no longer touches it
        c.saveSpell(c.dao.spellList().single().copy(text = "Своё")); c.saveNote(note("Дроби", "Другое"))
        assertEquals("Своё", c.dao.spellList().single().text)
        // a spell thrown away can be made again
        c.deleteSpell(sp.id); c.castNote(1)
        assertEquals("Другое", c.dao.spellList().single().text)
    }

    @Test fun photosGoWithTheLeaf() = runBlocking {
        val c = app.container
        val dir = File(app.filesDir, "photos").apply { mkdirs() }
        val (a, b) = List(2) { Photos.blank(app).also { u -> File(dir, u.lastPathSegment!!).writeBytes(byteArrayOf(1)) }.toString() }
        fun there(u: String) = File(dir, u.substringAfterLast('/')).exists()
        c.saveNote(note(photo = "$a\n$b")); c.saveNote(note(photo = b))
        assertTrue(!there(a) && there(b))
        c.deleteNote(1); assertFalse(there(b))
    }

    @Test fun searchFindsWordsInAnyOrder() {
        val n = note("Ёмкость", "Конденсатор хранит заряд")
        assertTrue(Notes.found(n, "заряд емк")); assertTrue(Notes.found(n, " ")); assertFalse(Notes.found(n, "заряд ток"))
        assertEquals(listOf(0..3), Notes.hits("Ёмкость", "ЕМКО"))
    }

    @Test fun theSpellTakesTheTopicOrTheFirstLine() {
        assertEquals("Тема" to "Текст", Notes.spell(note("Тема", "Текст")))
        assertEquals("Закон Ома" to "I = U / R", Notes.spell(note(text = "Закон Ома\nI = U / R")))
        assertEquals("Закон Ома" to "", Notes.spell(note(text = "Закон Ома")))
        assertNull(Notes.spell(note(photo = "x")))
    }
}
