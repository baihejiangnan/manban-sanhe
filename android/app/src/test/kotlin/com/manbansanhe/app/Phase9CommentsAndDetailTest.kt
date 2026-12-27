package com.manbansanhe.app

import com.manbansanhe.app.contract.Source
import com.manbansanhe.app.data.extras.SourceExtrasService
import com.manbansanhe.app.data.source.eh.RealEhSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase9CommentsAndDetailTest {

    @Test
    fun validateCommentInputRejectsBlankAndTooLong() {
        assertThrows(IllegalArgumentException::class.java) {
            SourceExtrasService.validateCommentInput(Source.JM, "   \n\t ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            SourceExtrasService.validateCommentInput(Source.PICA, "a".repeat(1001))
        }
    }

    @Test
    fun validateCommentInputEnforcesEhMinimumLength() {
        assertThrows(IllegalArgumentException::class.java) {
            SourceExtrasService.validateCommentInput(Source.EH, "太短了")
        }
        assertEquals(
            "这是一条足够长的E站评论",
            SourceExtrasService.validateCommentInput(Source.EH, "  这是一条足够长的E站评论  "),
        )
    }

    @Test
    fun validateCommentInputAllowsShortCommentsOnJmAndPica() {
        assertEquals("好看", SourceExtrasService.validateCommentInput(Source.JM, "  好看 "))
        assertEquals("赞", SourceExtrasService.validateCommentInput(Source.PICA, "赞"))
        assertEquals(
            "a".repeat(1000),
            SourceExtrasService.validateCommentInput(Source.JM, "a".repeat(1000)),
        )
    }

    @Test
    fun parseEhPostCommentErrorExtractsBrMessage() {
        val html = """
            <html><body>
                <p class="br">You must wait before posting again.</p>
            </body></html>
        """.trimIndent()
        val error = RealEhSource.parseEhPostCommentError(html)
        assertNotNull(error)
        assertEquals("You must wait before posting again.", error)
    }

    @Test
    fun parseEhPostCommentErrorDetectsNotLoggedIn() {
        val html1 = "<html><body>You must be logged in to post comments.</body></html>"
        val html2 = "<html><body>Not logged in</body></html>"
        assertNotNull(RealEhSource.parseEhPostCommentError(html1))
        assertNotNull(RealEhSource.parseEhPostCommentError(html2))
    }

    @Test
    fun parseEhPostCommentErrorReturnsNullOnNormalHtml() {
        val html = """
            <html><body>
                <div id="cdiv"><div class="c1">评论已发布</div></div>
            </body></html>
        """.trimIndent()
        assertNull(RealEhSource.parseEhPostCommentError(html))
    }

    @Test
    fun buildShortGalleryPageAnchorsReturnsEmptyForShortGalleries() {
        assertTrue(SourceExtrasService.buildShortGalleryPageAnchors(0).isEmpty())
        assertTrue(SourceExtrasService.buildShortGalleryPageAnchors(40).isEmpty())
    }

    @Test
    fun buildShortGalleryPageAnchorsProducesReasonableAscendingAnchors() {
        for (total in listOf(80, 200, 600)) {
            val anchors = SourceExtrasService.buildShortGalleryPageAnchors(total)
            assertTrue("total=$total anchors=$anchors", anchors.size in 4..10)
            assertEquals("total=$total anchors=$anchors", anchors.first(), 1)
            assertTrue("total=$total anchors=$anchors", anchors.zipWithNext().all { (a, b) -> a < b })
            assertTrue("total=$total anchors=$anchors", anchors.all { it in 1..total })
            assertTrue("total=$total anchors=$anchors", anchors.zipWithNext().all { (a, b) -> b - a >= 20 })
            assertTrue("total=$total anchors=$anchors", anchors.last() >= total - 80)
        }
    }
}
