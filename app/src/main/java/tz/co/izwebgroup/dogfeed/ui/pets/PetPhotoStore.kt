package tz.co.izwebgroup.dogfeed.ui.pets

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Copies picked pet photos into the app-private files directory so the
 * avatar (and the reminder's big picture) keeps working after the system
 * photo-picker grant disappears or the picking app goes away. A debug
 * reinstall (`adb install -r`) keeps app-private files; only an uninstall
 * removes them.
 */
interface PetPhotoStore {
    /**
     * Copies [source] into private storage and returns a `file://` Uri
     * string to store on [tz.co.izwebgroup.dogfeed.data.local.entity.Pet.photoUri],
     * or null when the copy failed.
     */
    suspend fun persist(source: Uri): String?

    /**
     * Deletes [uriString] only when it points at a file inside this store's
     * private directory; anything else (null, blank, foreign scheme or path)
     * is ignored.
     */
    fun deleteIfOwned(uriString: String?)
}

@Singleton
class DefaultPetPhotoStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : PetPhotoStore {

    override suspend fun persist(source: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            // No file extension: decoders (Compose avatars, the notification
            // big picture) sniff the bytes, and the picker's display name is
            // opaque behind content:// media URIs anyway.
            val target = File(photosDir(), "pet_${UUID.randomUUID()}")
            val input = context.contentResolver.openInputStream(source)
                ?: error("No stream for $source")
            input.use { it.copyTo(target.outputStream()) }
            Uri.fromFile(target).toString()
        }.getOrNull()
    }

    override fun deleteIfOwned(uriString: String?) {
        val uri = uriString
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: return
        if (uri.scheme != ContentResolver.SCHEME_FILE) return
        val path = uri.path ?: return
        val dir = photosDir().canonicalFile
        val file = runCatching { File(path).canonicalFile }.getOrNull() ?: return
        // Only files directly inside the photo directory are ours to delete.
        if (file.parentFile == dir) runCatching { file.delete() }
    }

    private fun photosDir(): File =
        File(context.filesDir, PHOTO_DIR_NAME).apply { mkdirs() }

    private companion object {
        const val PHOTO_DIR_NAME = "pet_photos"
    }
}

@Module
@InstallIn(SingletonComponent::class)
object PetPhotoStoreModule {
    @Provides
    fun petPhotoStore(@ApplicationContext context: Context): PetPhotoStore =
        DefaultPetPhotoStore(context)
}
