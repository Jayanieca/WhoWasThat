package com.whowasthat.app

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotebookShareTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun sharedTextOffersCandidatesAndOpensAnUnsavedDraft() {
        send("Office +1 202 555 0101 or +44 20 7946 0958.")
        awaitText("Review shared numbers")
        compose.onNodeWithText("+1 202-555-0101").assertIsDisplayed()
        compose.onNodeWithText("+44 20 7946 0958").performClick()
        compose.onNodeWithText("Phone number").assertTextContains("+442079460958")
        compose.onNodeWithText("Back to notebook").performClick()
        compose.onNodeWithText("WhoWasThat").assertIsDisplayed()
    }

    @Test
    fun sharedTextWithNoPhoneNumberShowsARecoverableMessage() {
        send("Bring the notebook tomorrow.")
        awaitText("No phone number found")
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithText("WhoWasThat").assertIsDisplayed()
    }

    private fun send(text: String) {
        compose.activityRule.scenario.onActivity { activity ->
            activity.startActivity(
                Intent(activity, MainActivity::class.java).apply {
                    action = Intent.ACTION_SEND
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                },
            )
        }
    }

    private fun awaitText(text: String) {
        compose.waitUntil(8_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
}
