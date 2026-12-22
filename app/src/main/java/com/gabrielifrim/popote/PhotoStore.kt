package com.gabrielifrim.popote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.gabrielifrim.popote.data.RecipeRepository.Companion.PHOTO_PREFIX
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Les photos des plats, dans le dossier privé de l'app. */
class PhotoStore(private val context: Context) {
    private val shot = File(context.cacheDir, "photo/prise.jpg")

    /** Où l'appareil photo doit écrire ; [add] reprend ensuite ce fichier. */
    fun cameraTarget(): Uri {
        shot.parentFile?.mkdirs()
        return FileProvider.getUriForFile(context, "${context.packageName}.photos", shot)
    }

    /** Copie la photo, redressée et réduite : 2 048 px suffisent à l'écran et la sauvegarde reste légère. @return son nom. */
    suspend fun add(uri: Uri): String = withContext(Dispatchers.IO) {
        val name = "$PHOTO_PREFIX${UUID.randomUUID().toString().replace("-", "")}.jpg"
        val target = File(context.filesDir, name)
        val part = File(context.cacheDir, "$name.part") // jamais une photo à moitié écrite dans une recette
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val scale = MAX_SIDE.toFloat() / max(info.size.width, info.size.height)
                if (scale < 1) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            part.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        } else {
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input -> part.outputStream().use { input.copyTo(it) } }
        }
        part.copyTo(target, overwrite = true)
        part.delete()
        name
    }

    private companion object {
        const val MAX_SIDE = 2048
    }
}
