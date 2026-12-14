package org.example.mobile.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsNotEnabled
import org.example.mobile.BuildConfig
import org.example.mobile.MainActivity
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.example.mobile.SecurityApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecurityAppSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun primaryDestinationsRender() {
        openDashboard()
        // Shown as an uppercase label above the device score gauge.
        composeRule.onNodeWithText("Device security", ignoreCase = true).assertIsDisplayed()

        composeRule.onNodeWithText("Protection").performClick()
        composeRule.onNodeWithText("Call protection").assertIsDisplayed()

        composeRule.onNodeWithText("Assistant").performClick()
        composeRule.onNodeWithText("Not sure? Ask first.").assertIsDisplayed()

        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
    }

    @Test
    fun scamMessageIsCriticalAndOffersHelpline() {
        openDashboard()
        composeRule.onNodeWithText("Message").performScrollTo().performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput(
            "URGENT: your bank account blocked, share OTP immediately",
        )
        composeRule.onNodeWithText("Check locally").performScrollTo().performClick()

        waitUntilDisplayed("Critical risk")
        composeRule.onNodeWithText("Do this first").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Highlighted words are the warning signs found.").performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Call 1930").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun cleanLinkIsUnknownAndNeedsConfirmationBeforeOpening() {
        openDashboard()
        composeRule.onNodeWithText("Link").performScrollTo().performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput("https://example.com")
        composeRule.onNodeWithText("Check locally").performScrollTo().performClick()

        composeRule.onAllNodesWithText("Unknown").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("Open link…").performScrollTo().performClick()
        composeRule.onNodeWithText("Open this?").assertIsDisplayed()
        composeRule.onNodeWithText("Don't open").performClick()
        composeRule.onAllNodesWithText("Open this?").fetchSemanticsNodes().let { assert(it.isEmpty()) }
    }

    @Test
    fun deviceReviewListsChecks() {
        openDashboard()
        composeRule.onNodeWithText("Review device").performClick()
        composeRule.onNodeWithText("All checks").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Screen lock").onFirst().performScrollTo().assertIsDisplayed()
    }

    @Test
    fun homeTabLeavesPagesOpenedFromHome() {
        openDashboard()
        composeRule.onNodeWithText("Review device").performClick()
        composeRule.onNodeWithText("All checks").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Home").performClick()
        composeRule.onNodeWithText("Check something").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("All checks").fetchSemanticsNodes().let { assert(it.isEmpty()) }
    }

    @Test
    fun homeShowsHeroActionsAndSafetyTips() {
        openDashboard()
        composeRule.onNodeWithText("Review device").assertIsDisplayed()
        composeRule.onNodeWithText("One-time codes").assertIsDisplayed()
        composeRule.onNodeWithText("Call 1930").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Not sure? Ask first.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Stay one step ahead").performScrollTo().assertIsDisplayed()
        // The tip sits in a horizontal pager, so performScrollTo would scroll the pager, not the
        // page; the section title above it was brought into view instead.
        composeRule.onNodeWithText("Banks never ask for your OTP").assertExists()
    }

    @Test
    fun oneTimeCodeGuideShowsStatusAndSteps() {
        openDashboard()
        composeRule.onNodeWithText("Protection").performClick()
        composeRule.onNodeWithText("One-time codes").performClick()
        composeRule.onNodeWithText("Code privacy on this phone").assertIsDisplayed()
        composeRule.onNodeWithText("Message text on lock screen").assertIsDisplayed()
        composeRule.onNodeWithText("2. Lock your messaging app").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("3. Allow autofill only when you choose").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun incidentCanBeStartedWithChecklist() {
        openDashboard()
        composeRule.onNodeWithText("Protection").performClick()
        composeRule.onNodeWithText("Incident management").performClick()
        composeRule.onNodeWithText("Start recovery steps").performScrollTo().performClick()
        composeRule.onAllNodesWithText("Call 1930 (cybercrime helpline)").onFirst().performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun offlineModePausesSignInAndKeepsChecksWorking() {
        assumeFalse("The offline-only build has no switch", BuildConfig.OFFLINE_ONLY)
        openDashboard()
        try {
            composeRule.onNodeWithText("Settings").performClick()
            composeRule.onNodeWithText("Offline mode").performScrollTo().performClick()
            composeRule.onNodeWithText("Accounts: paused by Offline mode").performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithText("Home").performClick()
            composeRule.onNodeWithText("Offline mode is on").performScrollTo().assertIsDisplayed()

            // On-phone checks still work while offline.
            composeRule.onNodeWithText("Message").performScrollTo().performClick()
            composeRule.onNode(hasSetTextAction()).performTextInput("URGENT: share OTP immediately")
            composeRule.onNodeWithText("Check locally").performScrollTo().performClick()
            waitUntilDisplayed("Critical risk")

            composeRule.onNodeWithText("Settings").performClick()
            composeRule.onNodeWithText("Account and sign-in").performScrollTo().performClick()
            composeRule.onNodeWithText("Turn off Offline mode").performClick()
            composeRule.onAllNodesWithText("Offline mode is on").fetchSemanticsNodes()
                .let { assert(it.isEmpty()) }
        } finally {
            // The choice is saved; never leave it on for other tests or the person's phone.
            composeRule.runOnUiThread {
                (composeRule.activity.application as SecurityApplication).container.offlineMode.set(false)
            }
        }
    }

    @Test
    fun offlineOnlyBuildIsLockedOfflineAndHasNoInternetPermission() {
        assumeTrue("Runs only in the offline-only build", BuildConfig.OFFLINE_ONLY)
        val context = composeRule.activity
        val requested = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()
        assertFalse(Manifest.permission.INTERNET in requested)

        openDashboard()
        composeRule.onNodeWithText("Offline mode is on").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Offline mode").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("Accounts: not in the offline version").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun exampleMessageCanBeTriedFromTheCheckScreen() {
        openDashboard()
        composeRule.onNodeWithText("Message").performScrollTo().performClick()
        composeRule.onNodeWithText("Got a suspicious message?").assertIsDisplayed()
        composeRule.onNodeWithText("Try an example message").performScrollTo().performClick()
        composeRule.onNodeWithText("Check locally").performScrollTo().performClick()
        waitUntilDisplayed("Critical risk")
    }

    /** Waits for a screen change (transition and keyboard closing) to settle, then asserts. */
    private fun waitUntilDisplayed(text: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching { composeRule.onNodeWithText(text).assertIsDisplayed() }.isSuccess
        }
        composeRule.onNodeWithText(text).assertIsDisplayed()
    }

    private fun openDashboard() {
        if (composeRule.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("Skip").performClick()
        }
        composeRule.onNodeWithText("Security overview").assertIsDisplayed()
    }
}
