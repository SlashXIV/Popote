package com.gabrielifrim.popote.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

sealed interface BackupCheck {
    data class Ready(val recipes: Int, val photos: Int) : BackupCheck
    data object NotPopote : BackupCheck

    /** Écrite par une version plus récente de Popote. */
    data object TooNew : BackupCheck
}

/**
 * Sauvegarde (`.zip` : la base et les photos) et restauration. Une sauvegarde 1.x (`.zip` avec
 * `recettes.db3`, ou `.db3` seul) se restaure aussi. Rien n'est remplacé avant que [inspect] ait
 * reconstruit et vérifié une base complète à part.
 */
class BackupArchive(private val context: Context, private val db: PopoteDatabase, private val photosDir: File) {
    private val main = context.getDatabasePath(PopoteDatabase.NAME)
    private val staging = File(context.cacheDir, "restauration")
    private val stagedDb = File(staging, PopoteDatabase.NAME)
    private val stagedPhotos = File(staging, "photos")

    suspend fun write(out: OutputStream) = withContext(Dispatchers.IO) {
        val copy = File(context.cacheDir, "sauvegarde.db")
        try {
            snapshot(copy)
            ZipOutputStream(out).use { zip ->
                zip.add(PopoteDatabase.NAME, copy)
                db.recipes().photos().distinct().map { File(photosDir, it) }.filter { it.exists() }.forEach { zip.add(it.name, it) }
            }
        } finally {
            copy.delete()
        }
    }

    private fun ZipOutputStream.add(name: String, file: File) {
        putNextEntry(ZipEntry(name))
        file.inputStream().use { it.copyTo(this) }
        closeEntry()
    }

    /**
     * Copie cohérente de la base : le journal WAL est reversé dans le fichier, puis copié en bloquant les
     * écritures, et seulement si le journal est resté vide entre-temps (repris de Hora).
     */
    private suspend fun snapshot(target: File) {
        val wal = File(main.path + "-wal")
        repeat(10) {
            db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            val copied = db.withTransaction { if (wal.length() > 0) false else { main.copyTo(target, overwrite = true); true } }
            if (copied) return
            delay(200)
        }
        error("base occupée")
    }

    /** Prépare la restauration à part, sans toucher aux recettes actuelles. */
    suspend fun inspect(input: InputStream): BackupCheck = withContext(Dispatchers.IO) {
        staging.deleteRecursively()
        stagedPhotos.mkdirs()
        val source = File(staging, "source")
        val check = runCatching {
            source.outputStream().use { input.copyTo(it) }
            when (source.head()) {
                SQLITE -> fromPopote1(source)
                ZIP -> ZipFile(source).use { extract(it) }
                else -> BackupCheck.NotPopote
            }
        }.getOrElse { BackupCheck.NotPopote } // fichier tronqué ou illisible
        source.delete()
        if (check !is BackupCheck.Ready) staging.deleteRecursively()
        check
    }

    private suspend fun extract(zip: ZipFile): BackupCheck {
        fun copy(entry: ZipEntry, target: File) = zip.getInputStream(entry).use { input -> target.outputStream().use { input.copyTo(it) } }
        // Le nom seul, sans dossier : une entrée « ../recipe_x » ne sort pas de l'app.
        for (entry in zip.entries()) {
            if (entry.name.startsWith(RecipeRepository.PHOTO_PREFIX) && '/' !in entry.name && '\\' !in entry.name) copy(entry, File(stagedPhotos, entry.name))
        }
        zip.getEntry(PopoteDatabase.NAME)?.let { copy(it, stagedDb); return fromPopote2() }
        val old = File(staging, "ancienne")
        zip.getEntry(Popote1Import.OLD_NAME)?.let { copy(it, old); return fromPopote1(old) }
        return BackupCheck.NotPopote
    }

    private suspend fun fromPopote1(old: File): BackupCheck {
        val known = SQLiteDatabase.openDatabase(old.path, null, SQLiteDatabase.OPEN_READWRITE).use { sqlite ->
            sqlite.intact() && sqlite.rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'Recipes'", null).use { it.moveToFirst() }
        }
        return if (known) staged { Popote1Import(context, it, stagedPhotos).importFrom(old) } else BackupCheck.NotPopote
    }

    private suspend fun fromPopote2(): BackupCheck {
        SQLiteDatabase.openDatabase(stagedDb.path, null, SQLiteDatabase.OPEN_READWRITE).use { sqlite ->
            if (sqlite.version > PopoteDatabase.VERSION) return BackupCheck.TooNew
            if (sqlite.version < 1 || !sqlite.intact()) return BackupCheck.NotPopote
        }
        return staged { }
    }

    /** Ouvre la base préparée avec Room, qui la migre et refuse un schéma étranger. */
    private suspend fun staged(fill: suspend (PopoteDatabase) -> Unit): BackupCheck {
        // Sans journal WAL : la base préparée tient en un seul fichier, prêt à être déplacé.
        val room = Room.databaseBuilder(context, PopoteDatabase::class.java, stagedDb.path).setJournalMode(RoomDatabase.JournalMode.TRUNCATE).build()
        return try {
            fill(room)
            BackupCheck.Ready(room.recipes().count(), stagedPhotos.list()?.size ?: 0)
        } finally {
            room.close()
        }
    }

    // Une base tronquée garde un en-tête valable : seule la lecture de chaque page la trahit.
    private fun SQLiteDatabase.intact() = rawQuery("PRAGMA quick_check", null).use { it.moveToFirst() && it.getString(0) == "ok" }

    private fun File.head(): String = inputStream().use { input -> ByteArray(4).also { input.read(it) } }.decodeToString()

    /**
     * Remplace les recettes par la sauvegarde préparée. La base d'avant reste à part ([PREVIOUS]).
     * La base est ensuite fermée : l'appelant doit relancer l'application.
     */
    suspend fun replace() = withContext(Dispatchers.IO) {
        check(stagedDb.exists()) { "aucune sauvegarde préparée" }
        snapshot(File(context.filesDir, PREVIOUS))
        // Base et photos copiées avant de fermer : un stockage plein laisse l'app utilisable.
        stagedPhotos.listFiles()?.forEach { it.copyTo(File(photosDir, it.name), overwrite = true) }
        val incoming = File(main.path + ".restauration")
        stagedDb.copyTo(incoming, overwrite = true)
        db.close()
        for (suffix in listOf("-wal", "-shm", "-journal")) File(main.path + suffix).delete()
        check(incoming.renameTo(main)) { "remplacement refusé" }
        staging.deleteRecursively()
    }

    companion object {
        const val PREVIOUS = "avant-restauration.db"
        private const val SQLITE = "SQLi"
        private const val ZIP = "PK\u0003\u0004"
    }
}
