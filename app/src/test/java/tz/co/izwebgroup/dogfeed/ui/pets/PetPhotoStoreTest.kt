package tz.co.izwebgroup.dogfeed.ui.pets

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.File

/**
 * T3.4 photo pipeline: the picker's Uri is only readable during the picking
 * session, so [DefaultPetPhotoStore] copies the bytes into the app-private
 * files directory — the part of app data that survives `adb install -r`
 * (a debug reinstall) and is what makes the pet avatar real. The integrator
 * does the on-device reinstall check; here we prove the copy lands under
 * `filesDir` with identical bytes, and that cleanup only ever touches files
 * inside the store's own directory.
 */
@RunWith(RobolectricTestRunner::class)
class PetPhotoStoreTest {

    private lateinit var context: Context
    private lateinit var store: DefaultPetPhotoStore

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        store = DefaultPetPhotoStore(context)
    }

    private fun photoDir(): File = File(context.filesDir, "pet_photos")

    @Test
    fun `persist copies the bytes into app-private storage and returns a file uri`() = runBlocking {
        val source = Uri.parse("content://media/test/photo.jpg")
        shadowOf(context.contentResolver)
            .registerInputStream(source, ByteArrayInputStream("woof".toByteArray()))

        val result = store.persist(source)

        assertNotNull(result)
        assertTrue(result!!.startsWith("file://"))
        val file = File(Uri.parse(result).path!!)
        // App-private: a debug reinstall keeps files under filesDir.
        assertEquals(photoDir().canonicalFile, file.parentFile!!.canonicalFile)
        assertEquals("woof", file.readText())
    }

    @Test
    fun `each persist writes its own file`() = runBlocking {
        val first = Uri.parse("content://media/test/1.jpg")
        val second = Uri.parse("content://media/test/2.jpg")
        shadowOf(context.contentResolver)
            .registerInputStream(first, ByteArrayInputStream("a".toByteArray()))
        shadowOf(context.contentResolver)
            .registerInputStream(second, ByteArrayInputStream("bb".toByteArray()))

        val uriA = store.persist(first)
        val uriB = store.persist(second)

        assertNotNull(uriA)
        assertNotNull(uriB)
        assertFalse(uriA == uriB)
        assertEquals("a", File(Uri.parse(uriA).path!!).readText())
        assertEquals("bb", File(Uri.parse(uriB).path!!).readText())
    }

    @Test
    fun `persist failure returns null instead of throwing`() = runBlocking {
        // No stream registered for this Uri: the copy must fail softly so
        // the sheet simply keeps the initial avatar.
        assertNull(store.persist(Uri.parse("content://media/test/missing.jpg")))
    }

    @Test
    fun `deleteIfOwned removes files inside the photo directory only`() {
        val dir = photoDir().apply { mkdirs() }
        val owned = File(dir, "pet_abc123").apply { writeText("x") }
        val outside = File(context.filesDir, "precious.txt").apply { writeText("y") }

        store.deleteIfOwned(Uri.fromFile(owned).toString())
        assertFalse(owned.exists())

        store.deleteIfOwned(Uri.fromFile(outside).toString())
        assertTrue(outside.exists())
    }

    @Test
    fun `deleteIfOwned ignores nulls, blanks and foreign schemes`() {
        val dir = photoDir().apply { mkdirs() }
        val owned = File(dir, "pet_keep").apply { writeText("x") }

        store.deleteIfOwned(null)
        store.deleteIfOwned("")
        store.deleteIfOwned("   ")
        store.deleteIfOwned("content://media/test/photo.jpg")

        // Nothing above may throw or delete; the owned file survives.
        assertTrue(owned.exists())
    }
}
