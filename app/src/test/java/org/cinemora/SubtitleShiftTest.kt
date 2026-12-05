package org.cinemora
import org.cinemora.core.data.SubtitleShift
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleShiftTest {
    @Test fun srtMovesLater() {
        val src = "1\n00:00:01,000 --> 00:00:03,500\nHello\n\n2\n01:59:59,900 --> 02:00:01,000\nBye\n"
        val out = "1\n00:00:02,500 --> 00:00:05,000\nHello\n\n2\n02:00:01,400 --> 02:00:02,500\nBye\n"
        assertEquals(out, SubtitleShift.shift(src, "srt", 1500))
    }
    @Test fun srtMovesEarlierAndStopsAtZero() {
        val src = "1\n00:00:01,000 --> 00:00:03,000\nA\n"
        assertEquals("1\n00:00:00,000 --> 00:00:01,500\nA\n", SubtitleShift.shift(src, "srt", -1500))
    }
    @Test fun textLinesAreNotTouched() {
        val src = "1\n00:00:01,000 --> 00:00:02,000\nAt 10:20:30,400 we meet\n"
        assertEquals("1\n00:00:02,000 --> 00:00:03,000\nAt 10:20:30,400 we meet\n", SubtitleShift.shift(src, "srt", 1000))
    }
    @Test fun vttKeepsDotAndCueSettings() {
        val src = "WEBVTT\n\n01:02.500 --> 01:04.000 align:start position:10%\nHi\n"
        assertEquals("WEBVTT\n\n00:01:03.500 --> 00:01:05.000 align:start position:10%\nHi\n", SubtitleShift.shift(src, "vtt", 1000))
    }
    @Test fun assShiftsOnlyStartAndEnd() {
        val src = "[Events]\nDialogue: 0,0:00:01.00,0:00:03.50,Default,,0,0,0,,Hello, world\n"
        assertEquals("[Events]\nDialogue: 0,0:00:02.00,0:00:04.50,Default,,0,0,0,,Hello, world\n", SubtitleShift.shift(src, "ass", 1000))
    }
    @Test fun zeroDelayAndUnknownFormatAreUnchanged() {
        assertEquals("abc", SubtitleShift.shift("abc", "srt", 0))
        assertEquals("00:00:01,000 --> 00:00:02,000", SubtitleShift.shift("00:00:01,000 --> 00:00:02,000", "ttml", 5000))
    }
}
