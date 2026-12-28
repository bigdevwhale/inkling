package app.inkling

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import app.inkling.data.Db
import app.inkling.data.Material
import app.inkling.data.Photos
import app.inkling.data.Task
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Issues #10 and #11: pictures from the gallery, for tasks and for materials. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PhotosTest {
    private val app get() = ApplicationProvider.getApplicationContext<InklingApp>()
    private val dir get() = File(app.filesDir, "photos")

    /** A picture lying in the "gallery". */
    private fun shot(name: String, w: Int, h: Int): Uri {
        val f = File(app.cacheDir, name)
        f.outputStream().use { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return Uri.fromFile(f)
    }

    @Test fun aPictureIsCopiedAndABigOneMadeSmaller() = runBlocking {
        val from = shot("big.jpg", 4000, 3000)
        val kept = Photos.keep(app, from)
        assertNotNull(kept)
        File(from.path!!).delete()   // gone from the gallery, still here
        val b = Photos.small(app, kept!!, 5000)!!
        assertEquals(2560, b.width); assertEquals(1920, b.height)
    }

    @Test fun whatIsNotAPictureLeavesNothingBehind() = runBlocking {
        val f = File(app.cacheDir, "notes.jpg").apply { writeText("not a picture") }
        val before = dir.list().orEmpty().size
        assertNull(Photos.keep(app, Uri.fromFile(f)))
        assertEquals(before, dir.list().orEmpty().size)
    }

    @Test fun picturesTakenAwayAreDeletedAndTheRestStay() = runBlocking {
        val c = app.container
        val (a, b, x) = List(3) { Photos.keep(app, shot("$it.jpg", 40, 30))!! }
        fun there(u: String) = File(dir, u.substringAfterLast('/')).exists()
        val mat = c.saveMaterial(Material(subjectId = 1, title = "Шпаргалка", created = 1, photo = "$a\n$b"))
        val task = c.saveTask(Task(subjectId = 1, title = "№ 5", created = 1, photo = x))
        val m = c.dao.materialList().single { it.id == mat }
        assertEquals(listOf(a, b), m.photos)
        c.saveMaterial(m.copy(photo = b))
        assertTrue(!there(a) && there(b) && there(x))
        c.deleteMaterial(mat); c.deleteTask(task)
        assertTrue(!there(b) && !there(x))
    }

    @Test fun aTowerOfTheFirstVersionOpensWithItsMaterials() = runBlocking {
        val name = "inkling.db"
        val ctx: Context = app.createConfigurationContext(app.resources.configuration)
        app.container.db.close(); ctx.deleteDatabase(name)
        val path = ctx.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        val schema = JSONObject(File("schemas/app.inkling.data.Db/1.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            val es = schema.getJSONArray("entities")
            for (i in 0 until es.length()) { val e = es.getJSONObject(i); val t = e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", t))
                e.optJSONArray("indices")?.let { ix -> for (k in 0 until ix.length()) db.execSQL(ix.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", t)) } }
            val q = schema.getJSONArray("setupQueries"); for (i in 0 until q.length()) db.execSQL(q.getString(i))
            db.execSQL("INSERT INTO Material (id, subjectId, title, unit, total, done, created, finished, archived) VALUES (7, 1, 'Демидович', 'tasks', 220, 34, 1, 0, 0)")
            db.version = 1
        }
        val db = Db.create(ctx)
        val m = db.dao().materialList().single()
        assertEquals("Демидович", m.title); assertEquals(34, m.done); assertEquals(emptyList<String>(), m.photos)
        assertEquals(0, db.dao().noteList().size)   // the notebook is there, blank
        db.close()
    }
}
