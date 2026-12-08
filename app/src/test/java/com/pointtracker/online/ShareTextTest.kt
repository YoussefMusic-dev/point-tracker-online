package com.pointtracker.online

import com.pointtracker.online.data.share.ShareText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the share sheet carries has to be enough for the person receiving it to find the place. */
class ShareTextTest {

    @Test
    fun theMessageCarriesTheNameTheCoordinatesAndALinkThatOpensThere() {
        val text = ShareText.message("Zamalek Club gate", 30.06004, 31.22009)
        val lines = text.split("\n")
        assertEquals(3, lines.size)
        assertEquals("Zamalek Club gate", lines[0])
        assertEquals("30.06004, 31.22009", lines[1])
        assertTrue("the link must open at the point: " + lines[2], lines[2].startsWith("https://www.openstreetmap.org/"))
        assertTrue(lines[2].contains("mlat=30.06004"))
        assertTrue(lines[2].contains("mlon=31.22009"))
        assertTrue("the link must name the zoom and the point", lines[2].contains("#map=18/30.06004/31.22009"))
    }

    @Test
    fun aPointWithNoNameDoesNotLeaveABlankLine() {
        val text = ShareText.message("", 30.0444, 31.2357)
        val lines = text.split("\n")
        assertEquals(2, lines.size)
        assertEquals("30.04440, 31.23570", lines[0])
        assertFalse("a nameless point must not start with an empty line", text.startsWith("\n"))
        assertEquals(ShareText.message(null, 30.0444, 31.2357), text)
    }

    @Test
    fun theNameIsTrimmedAndTheCoordinatesKeepFiveDecimals() {
        val text = ShareText.message("   Khan el-Khalili  ", 30.04777, 31.26222)
        assertEquals("Khan el-Khalili", text.split("\n")[0])
        assertEquals("30.04777, 31.26222", text.split("\n")[1])
    }

    @Test
    fun aSouthernAndWesternPointKeepsItsSigns() {
        val text = ShareText.message(null, -33.92487, -18.42406)
        assertTrue(text.contains("-33.92487, -18.42406"))
        assertTrue(text.contains("mlat=-33.92487"))
        assertTrue(text.contains("mlon=-18.42406"))
    }
}
