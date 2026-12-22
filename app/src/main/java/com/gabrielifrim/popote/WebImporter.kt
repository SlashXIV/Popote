package com.gabrielifrim.popote

import com.gabrielifrim.popote.domain.Recipe
import com.gabrielifrim.popote.domain.WebRecipe
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.Charset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface WebResult {
    data class Found(val recipe: Recipe, val host: String) : WebResult

    /** La page s'est ouverte, sans recette lisible. */
    data class NoRecipe(val host: String) : WebResult
    data object Unreachable : WebResult
}

/** Le seul usage du réseau dans Popote : lire la page que l'utilisateur vient de partager. */
object WebImporter {
    private val LINK = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private const val MAX_BYTES = 6 * 1024 * 1024

    /** Le premier lien d'un texte partagé (« Regarde cette recette https://… »). Toujours en HTTPS. */
    fun linkIn(text: String): String? = LINK.find(text)?.value?.trimEnd('.', ',', ')', '»')?.replaceFirst(Regex("^http:", RegexOption.IGNORE_CASE), "https:")

    suspend fun read(link: String): WebResult = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL(link).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 20_000
                connection.setRequestProperty("Accept", "text/html,application/xhtml+xml")
                connection.setRequestProperty("Accept-Language", "fr")
                connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Android; Mobile) Popote") // certains sites refusent un client sans nom
                if (connection.responseCode !in 200..299) return@runCatching WebResult.Unreachable
                val bytes = connection.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(64 * 1024)
                    while (out.size() < MAX_BYTES) { val n = input.read(buffer); if (n < 0) break; out.write(buffer, 0, n) }
                    out.toByteArray()
                }
                val host = connection.url.host.removePrefix("www.")
                WebRecipe.parse(bytes.toString(charset(connection.contentType, bytes)))?.let { WebResult.Found(it, host) } ?: WebResult.NoRecipe(host)
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(WebResult.Unreachable)
    }

    private val CHARSET = Regex("""charset=["']?([\w-]+)""", RegexOption.IGNORE_CASE)

    private fun charset(contentType: String?, bytes: ByteArray): Charset {
        val name = contentType?.let { CHARSET.find(it) } ?: CHARSET.find(bytes.decodeToString(0, minOf(bytes.size, 2_048)))
        return name?.let { runCatching { Charset.forName(it.groupValues[1]) }.getOrNull() } ?: Charsets.UTF_8
    }
}
