package com.music.bitchord.data.lyrics

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class YouTubeTranscriptLyricsTest {
    @Test
    fun parsesAndOrdersNonemptyTimedCaptionCues() {
        val response = Json.parseToJsonElement(
            """
            {
              "transcript": {"cueGroups": [
                {"transcriptCueRenderer": {"startOffsetMs": "3000", "cue": {"simpleText": "♪"}}},
                {"transcriptCueRenderer": {"startOffsetMs": "2000", "cue": {"simpleText": " second "}}},
                {"transcriptCueRenderer": {"startOffsetMs": "1000", "cue": {"runs": [{"text": "first"}]}}}
              ]}
            }
            """.trimIndent(),
        ) as JsonObject

        assertEquals(
            listOf(LyricLine(1_000, "first"), LyricLine(2_000, "second")),
            parseTranscriptLines(response),
        )
    }

    @Test
    fun keepsCueDurationAsSungUntilMs() {
        val response = Json.parseToJsonElement(
            """
            {"transcriptCueRenderer": {
              "startOffsetMs": "1500", "durationMs": "2200",
              "cue": {"simpleText": "running through the night"}
            }}
            """.trimIndent(),
        ) as JsonObject

        assertEquals(
            listOf(LyricLine(1_500, "running through the night", sungUntilMs = 3_700)),
            parseTranscriptLines(response),
        )
    }

    @Test
    fun mergesNonOverlappingCuesWithoutDuplicatingPhrases() {
        val music = listOf(
            LyricLine(1_000, "first line", sungUntilMs = 3_000),
            LyricLine(4_000, "third line", sungUntilMs = 6_000),
        )
        val web = listOf(
            LyricLine(1_000, "first line", sungUntilMs = 3_000),
            LyricLine(3_200, "second line", sungUntilMs = 3_900),
            LyricLine(4_000, "third line", sungUntilMs = 6_000),
        )

        assertEquals(
            listOf(
                LyricLine(1_000, "first line", sungUntilMs = 3_000),
                LyricLine(3_200, "second line", sungUntilMs = 3_900),
                LyricLine(4_000, "third line", sungUntilMs = 6_000),
            ),
            mergeTranscriptLines(music, web),
        )
    }

    @Test
    fun prefersDenserResponseWhenOneHasMoreCues() {
        val sparse = listOf(LyricLine(1_000, "one big block of words", sungUntilMs = 4_000))
        val dense = listOf(
            LyricLine(1_000, "one big", sungUntilMs = 2_500),
            LyricLine(2_500, "block of", sungUntilMs = 3_200),
            LyricLine(3_200, "words", sungUntilMs = 4_000),
        )

        assertEquals(dense, mergeTranscriptLines(dense, sparse))
    }

    @Test
    fun splitsDenseCuesInsideOriginalWindowWithoutClaimingWordSync() {
        val cues = listOf(
            LyricLine(
                1_000,
                "faster than the speed of light tonight",
                sungUntilMs = 2_500,
            ),
        )

        val refined = refineTranscriptLines(cues)

        assertTrue(refined.size > 1, "a dense cue should be split")
        assertEquals(1_000, refined.first().timeMs)
        assertEquals(2_500, refined.last().sungUntilMs)
        assertEquals(
            "faster than the speed of light tonight",
            refined.joinToString(" ") { it.text },
        )
        refined.forEach { line ->
            assertFalse(line.isWordSynced, "estimated sub-cue timings are not word sync")
            assertTrue(line.sungUntilMs!! > line.timeMs)
        }
        refined.zipWithNext().forEach { (left, right) ->
            assertTrue(left.sungUntilMs!! <= right.timeMs, "pieces must stay ordered")
        }
    }

    @Test
    fun leavesSlowCuesWholeButStillStampsTheirEnd() {
        val cues = listOf(
            LyricLine(0, "one slow sung line", sungUntilMs = 5_000),
        )

        val refined = refineTranscriptLines(cues)

        assertEquals(1, refined.size)
        assertEquals(5_000, refined.single().sungUntilMs)
    }
}
