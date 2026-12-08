package edu.bu.terriertrade.testing

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo

/*
 * Shared ways to find and tap things in the Compose UI tests, so each test reads like the steps a student takes.
 * Screens load from repositories in the background, so the wait helpers give them up to 5 seconds.
 */

private const val WAIT_MILLIS = 5_000L

/** A real button (filled, outlined, text or icon button), not a tab or chip with the same text. */
fun isButton(): SemanticsMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

/** A tab, like Sign in and Create account at the top of the auth screen. */
fun isTab(): SemanticsMatcher = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

/** Any piece of text on screen, including error lines under fields. */
fun ComposeContentTestRule.text(value: String): SemanticsNodeInteraction =
    onNodeWithText(value, useUnmergedTree = true)

/** The button with this label. */
fun ComposeContentTestRule.button(label: String): SemanticsNodeInteraction =
    onNode(isButton() and hasText(label))

/** The button with this label inside the dialog titled [dialogTitle], even when the screen behind has the same label. */
fun ComposeContentTestRule.dialogButton(dialogTitle: String, label: String): SemanticsNodeInteraction =
    onNode(isButton() and hasText(label) and hasAnyAncestor(hasAnyDescendant(hasText(dialogTitle))))

/** An icon or image found by what TalkBack reads out, like "Edit Desk lamp". */
fun ComposeContentTestRule.described(description: String): SemanticsNodeInteraction =
    onNodeWithContentDescription(description)

/** The text field with this label. */
fun ComposeContentTestRule.field(label: String): SemanticsNodeInteraction =
    onNode(hasSetTextAction() and hasText(label))

/** Scrolls to the button with this label (when it's in a scrolling area) and taps it. */
fun ComposeContentTestRule.tapButton(label: String) {
    button(label).scrollIntoView().performClick()
    waitForIdle()
}

/** Scrolls to the chip, tile, row or bar showing this text (when it's in a scrolling area) and taps it. */
fun ComposeContentTestRule.tapText(value: String) {
    onNodeWithText(value).scrollIntoView().performClick()
    waitForIdle()
}

/**
 * Scrolls the node into view when it sits in a scrolling area.
 * Buttons pinned at the bottom of a screen aren't in one, so they're left as they are.
 */
fun SemanticsNodeInteraction.scrollIntoView(): SemanticsNodeInteraction {
    var parent = fetchSemanticsNode().parent
    while (parent != null) {
        if (hasScrollAction().matches(parent)) return performScrollTo()
        parent = parent.parent
    }
    return this
}

/** Waits until this text shows up. */
fun ComposeContentTestRule.waitForText(value: String) =
    waitUntil(WAIT_MILLIS) { onAllNodesWithText(value, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

/** Waits until this text is gone, like a dialog title after the dialog closes. */
fun ComposeContentTestRule.waitForNoText(value: String) =
    waitUntil(WAIT_MILLIS) { onAllNodesWithText(value, useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }

/** Waits until something with this TalkBack description shows up. */
fun ComposeContentTestRule.waitForDescribed(description: String) =
    waitUntil(WAIT_MILLIS) { onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() }

/** Waits until nothing with this TalkBack description is on screen. */
fun ComposeContentTestRule.waitForNoDescribed(description: String) =
    waitUntil(WAIT_MILLIS) { onAllNodesWithContentDescription(description).fetchSemanticsNodes().isEmpty() }

/** Waits until [condition] is true, usually something saved in a fake repository. */
fun ComposeContentTestRule.waitFor(condition: () -> Boolean) = waitUntil(WAIT_MILLIS, condition)
