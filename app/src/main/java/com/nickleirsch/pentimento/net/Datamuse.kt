package com.nickleirsch.pentimento.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Word lookups for the alternates sheet. Online only, by design. A miss is a shrug in
 * the UI, never an error the poet has to deal with mid-line.
 */
object Datamuse {

    data class Word(val text: String, val syllables: Int?, val score: Int)

    enum class Lens(val label: String, private val param: String) {
        SYNONYM("Synonyms", "rel_syn"),
        MEANING("Means like", "ml"),
        RHYME("Rhymes", "rel_rhy"),
        NEAR_RHYME("Near rhymes", "rel_nry"),
        SOUNDS_LIKE("Sounds like", "sl"),
        ;

        fun query(word: String): String {
            val encoded = URLEncoder.encode(word, "UTF-8")
            return "https://api.datamuse.com/words?$param=$encoded&md=s&max=$MAX_RESULTS"
        }
    }

    sealed interface Result {
        data class Found(val words: List<Word>) : Result
        data object Empty : Result
        data class Offline(val reason: String) : Result
    }

    suspend fun lookup(word: String, lens: Lens): Result = withContext(Dispatchers.IO) {
        val cleaned = word.trim().trim { !it.isLetterOrDigit() && it != '\'' && it != '-' }
        if (cleaned.isEmpty()) return@withContext Result.Empty
        try {
            val body = fetch(lens.query(cleaned))
            val words = parse(body).filter { !it.text.equals(cleaned, ignoreCase = true) }
            if (words.isEmpty()) Result.Empty else Result.Found(words)
        } catch (e: IOException) {
            Result.Offline(e.message ?: "No connection")
        } catch (e: Exception) {
            Result.Offline("Couldn't reach the word list")
        }
    }

    private fun fetch(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IOException("HTTP ${connection.responseCode}")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(body: String): List<Word> {
        val array = JSONArray(body)
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val text = item.optString("word").takeIf { it.isNotBlank() } ?: continue
                val syllables = item.optInt("numSyllables", -1).takeIf { it > 0 }
                add(Word(text, syllables, item.optInt("score")))
            }
        }
    }

    private const val MAX_RESULTS = 24
    private const val CONNECT_TIMEOUT_MS = 4000
    private const val READ_TIMEOUT_MS = 6000
}
