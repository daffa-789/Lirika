package com.music.bitchord.data.lyrics

import com.music.bitchord.data.innertube.Innertube
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import java.util.Collections

/** Lyrics exposed by YouTube Music's Lyrics tab for the exact playing video. */
object YouTubeMusicLyrics {
    suspend fun lyrics(videoId: String): List<LyricLine>? = withContext(Dispatchers.IO) {
        if (!YOUTUBE_ID.matches(videoId)) return@withContext null
        val next = runCatching { Innertube.next(videoId) }.getOrNull() ?: return@withContext null
        val endpoint = next.objectsNamed("tabRenderer")
            .firstOrNull { it.youtubeStrings().any { text -> text.equals("Lyrics", ignoreCase = true) } }
            ?.objectsNamed("browseEndpoint")?.firstOrNull()
            ?: next.objectsNamed("tabRenderer").drop(1).firstNotNullOfOrNull {
                it.objectsNamed("browseEndpoint").firstOrNull()
            }
            ?: return@withContext null
        val browseId = (endpoint["browseId"] as? JsonPrimitive)?.contentOrNull
            ?: return@withContext null
        val params = (endpoint["params"] as? JsonPrimitive)?.contentOrNull
        val page = runCatching { Innertube.browse(browseId, params) }.getOrNull() ?: return@withContext null
        val shelf = page.objectsNamed("musicDescriptionShelfRenderer").firstOrNull()
            ?: return@withContext null
        val text = shelf["description"]?.youtubeStrings()?.joinToString("").orEmpty().trim()
        text.lineSequence().map(String::trim).filter(String::isNotEmpty)
            .map { LyricLine(0L, it) }.toList().takeIf { it.isNotEmpty() }
    }
}

/**
 * Timed YouTube transcript/captions for the exact playing video.
 *
 * Both the Music and regular Web transcript endpoints are asked in parallel.
 * YouTube's captions are cue-synced rather than word-synced, and auto-captions
 * on fast/sped-up tracks routinely pack several sung lines into one 2–5 second
 * cue. To keep those usable without inventing word-level timings the app does
 * not actually have, [parseTranscriptLines] keeps the cue's own duration, the
 * two responses are merged without overlapping lines, and over-dense cues are
 * split into shorter timed lines inside the cue's original window.
 */
object YouTubeTranscriptLyrics {
    suspend fun lyrics(videoId: String): List<LyricLine>? = withContext(Dispatchers.IO) {
        if (!YOUTUBE_ID.matches(videoId)) return@withContext null
        synchronized(cached) { cached[videoId] }?.let { return@withContext it }

        val parsed = coroutineScope {
            val music = async { fetchCues { Innertube.transcript(videoId) } }
            val web = async { fetchCues { Innertube.transcriptWeb(videoId) } }
            val primary = music.await()
            // Do not hold up a ready transcript for a slow second endpoint; if
            // Web answers within the grace window its cues are merged in too.
            val secondary = withTimeoutOrNull(WEB_GRACE_MS) { web.await() }.orEmpty()
            mergeTranscriptLines(primary, secondary)
        }
        val refined = refineTranscriptLines(parsed).takeIf { it.isNotEmpty() }
        if (refined != null) synchronized(cached) { cached[videoId] = refined }
        refined
    }

    private suspend fun fetchCues(call: suspend () -> JsonObject): List<LyricLine> =
        runCatching { withTimeoutOrNull(TRANSCRIPT_TIMEOUT_MS) { call() } }
            .getOrNull()
            ?.let(::parseTranscriptLines)
            .orEmpty()

    /** Bound on a single transcript request; the app has a lyrics clock to fill. */
    private const val TRANSCRIPT_TIMEOUT_MS = 4_000L

    /** How long to wait for the parallel Web transcript once Music has answered. */
    private const val WEB_GRACE_MS = 800L

    /** Transcripts kept per video id, so replaying a track costs no network call. */
    private const val REMEMBERED = 120

    private val cached: MutableMap<String, List<LyricLine>> = Collections.synchronizedMap(
        object : LinkedHashMap<String, List<LyricLine>>(REMEMBERED, 0.75f, true) {
            override fun removeEldestEntry(eldest: Map.Entry<String, List<LyricLine>>) = size > REMEMBERED
        },
    )
}

/** Parses timed transcript cues from either the Music or regular YouTube response. */
internal fun parseTranscriptLines(response: JsonObject): List<LyricLine> =
    response.objectsNamed("transcriptCueRenderer").mapNotNull { cue ->
        val start = (cue["startOffsetMs"] as? JsonPrimitive)?.longOrNull
            ?: return@mapNotNull null
        val text = cue["cue"]?.youtubeStrings()?.joinToString("").orEmpty()
            .trim(' ', '\n', '♪')
        val duration = (cue["durationMs"] as? JsonPrimitive)?.longOrNull
            ?.takeIf { it > 0L && it <= MAX_CUE_DURATION_MS }
        text.takeIf { it.isNotEmpty() }?.let {
            LyricLine(start, it, sungUntilMs = duration?.let { d -> start + d })
        }
    }.sortedBy { it.timeMs }.toList()

private const val MAX_CUE_DURATION_MS = 30_000L

/**
 * Combines two transcript responses without producing two copies of the same
 * sung phrase. The denser one is the base; cues from the other are added only
 * where they do not collide with an existing cue, which is how a gap in one
 * client's captions gets filled by the other's.
 */
internal fun mergeTranscriptLines(
    music: List<LyricLine>,
    web: List<LyricLine>,
): List<LyricLine> {
    if (music.isEmpty()) return web
    if (web.isEmpty()) return music
    val (base, extra) = if (web.size > music.size * 4 / 3) web to music else music to web
    val combined = base.toMutableList()
    for (cue in extra) {
        val cueEnd = cue.sungUntilMs ?: (cue.timeMs + DEFAULT_CUE_DURATION_MS)
        val collides = combined.any { existing ->
            val existingEnd = existing.sungUntilMs ?: (existing.timeMs + DEFAULT_CUE_DURATION_MS)
            cue.timeMs < existingEnd + CUE_MERGE_GAP_MS &&
                existing.timeMs < cueEnd + CUE_MERGE_GAP_MS
        }
        if (!collides) combined.add(cue)
    }
    return combined.sortedBy { it.timeMs }
}

private const val DEFAULT_CUE_DURATION_MS = 1_200L
private const val CUE_MERGE_GAP_MS = 150L

/**
 * Splits cues that are too dense for their own duration — the usual shape of
 * auto-captions on nightcore and other sped-up uploads — into shorter timed
 * lines spread proportionally across the cue's original window.
 *
 * [LyricLine.words] is deliberately left empty: these are estimated sub-cue
 * boundaries, not word timings YouTube supplied, so the line remains
 * line-synced and never outranks a genuinely word-synced lyric source.
 */
internal fun refineTranscriptLines(lines: List<LyricLine>): List<LyricLine> {
    if (lines.isEmpty()) return lines
    val result = ArrayList<LyricLine>(lines.size)
    for (index in lines.indices) {
        val line = lines[index]
        val start = line.timeMs
        val end = line.sungUntilMs
            ?: lines.getOrNull(index + 1)?.timeMs?.takeIf { it - start <= MAX_INFERRED_SPAN_MS }
        if (end == null || end <= start) {
            result.add(line)
            continue
        }
        val words = line.text.split(WHITESPACE).filter { it.isNotEmpty() }
        val span = end - start
        if (words.size < MIN_SPLIT_WORDS ||
            span < MIN_SPLIT_SPAN_MS ||
            span / words.size > MAX_MS_PER_WORD
        ) {
            result.add(line.copy(sungUntilMs = end))
            continue
        }
        val desired = minOf(
            (words.size + TARGET_WORDS_PER_CHUNK - 1) / TARGET_WORDS_PER_CHUNK,
            (span / TARGET_CHUNK_SPAN_MS).toInt().coerceAtLeast(1),
            MAX_CHUNKS,
        ).coerceAtLeast(2)
        val chunks = minOf(desired, (span / MIN_CHUNK_SPAN_MS).toInt().coerceAtLeast(1), words.size)
        val chunkWords = splitWordsEvenly(words, chunks)
        val weights = chunkWords.map { it.sumOf { word -> word.length + 1 } }
        val totalWeight = weights.sum().coerceAtLeast(1)
        var weighted = 0
        chunkWords.forEachIndexed { chunkIndex, chunk ->
            val from = start + span * weighted / totalWeight
            weighted += weights[chunkIndex]
            val to = if (chunkIndex == chunkWords.lastIndex) end else start + span * weighted / totalWeight
            result.add(LyricLine(from, chunk.joinToString(" "), sungUntilMs = to))
        }
    }
    return result
}

private fun splitWordsEvenly(words: List<String>, chunks: Int): List<List<String>> {
    val base = words.size / chunks
    val remainder = words.size % chunks
    var cursor = 0
    return (0 until chunks).map { index ->
        val size = base + if (index < remainder) 1 else 0
        words.subList(cursor, cursor + size).also { cursor += size }
    }
}

private val WHITESPACE = Regex("\\s+")
private const val MAX_INFERRED_SPAN_MS = 4_000L
private const val MIN_SPLIT_WORDS = 4
private const val MIN_SPLIT_SPAN_MS = 900L
private const val MAX_MS_PER_WORD = 420L
private const val TARGET_WORDS_PER_CHUNK = 3
private const val TARGET_CHUNK_SPAN_MS = 700L
private const val MIN_CHUNK_SPAN_MS = 320L
private const val MAX_CHUNKS = 5

private val YOUTUBE_ID = Regex("""[A-Za-z0-9_-]{11}""")

private fun JsonElement.objectsNamed(name: String): Sequence<JsonObject> = sequence {
    when (this@objectsNamed) {
        is JsonObject -> for ((key, value) in this@objectsNamed) {
            if (key == name && value is JsonObject) yield(value)
            yieldAll(value.objectsNamed(name))
        }
        is JsonArray -> for (value in this@objectsNamed) yieldAll(value.objectsNamed(name))
        else -> Unit
    }
}

fun JsonElement.youtubeStrings(): List<String> = when (this) {
    is JsonPrimitive -> contentOrNull?.let(::listOf).orEmpty()
    is JsonArray -> flatMap { it.youtubeStrings() }
    is JsonObject -> {
        val direct = (this["text"] as? JsonPrimitive)?.contentOrNull
            ?: (this["simpleText"] as? JsonPrimitive)?.contentOrNull
        direct?.let(::listOf) ?: values.flatMap { it.youtubeStrings() }
    }
}
