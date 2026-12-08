package com.pointtracker.online

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick

/** Drives the real UI the way a person would, and reads back what is on the screen. */
object Ui {

    fun clickAnyOf(rule: ComposeTestRule, labels: List<String>): Boolean {
        for (label in labels) {
            val nodes = rule.onAllNodesWithText(label).fetchSemanticsNodes()
            if (nodes.isNotEmpty()) {
                rule.onAllNodesWithText(label).onFirst().performClick()
                rule.waitForIdle()
                return true
            }
        }
        return false
    }

    fun waitForAnyOf(rule: ComposeTestRule, labels: List<String>, timeoutMs: Long = 30_000): Boolean {
        return try {
            rule.waitUntil(timeoutMs) {
                labels.any { label ->
                    rule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
                }
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun textOfTag(rule: ComposeTestRule, tag: String): String {
        return try {
            val node = rule.onNodeWithTag(tag).fetchSemanticsNode()
            val texts = node.config.getOrNull(SemanticsProperties.Text)
            texts?.joinToString(" ") { it.text } ?: ""
        } catch (_: Throwable) {
            ""
        }
    }

    /** The text of the first node carrying this tag, for lists where several share one tag. */
    fun firstTextOfTag(rule: ComposeTestRule, tag: String): String {
        return try {
            val node = rule.onAllNodesWithTag(tag).onFirst().fetchSemanticsNode()
            val texts = node.config.getOrNull(SemanticsProperties.Text)
            texts?.joinToString(" ") { it.text } ?: ""
        } catch (_: Throwable) {
            ""
        }
    }

    fun openTab(rule: ComposeTestRule, index: Int) {
        val tag = when (index) {
            0 -> "tab-map"
            1 -> "tab-places"
            else -> "tab-settings"
        }
        rule.onNodeWithTag(tag).performClick()
        rule.waitForIdle()
    }

    /** Puts the app in English whatever the previous test left behind. */
    fun ensureEnglish(rule: ComposeTestRule) {
        openTab(rule, 2)
        clickAnyOf(rule, listOf("English", "الإنجليزية"))
        openTab(rule, 0)
    }

    fun waitForGps(rule: ComposeTestRule, timeoutMs: Long = 45_000): Boolean {
        return try {
            rule.waitUntil(timeoutMs) {
                val text = textOfTag(rule, "point-a")
                text.isNotBlank() && !text.contains("Waiting") && !text.contains("انتظار")
            }
            true
        } catch (_: Throwable) {
            false
        }
    }
}
