package com.example.wecareto_project.ui
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.wecareto_project.MainActivity
import org.junit.Rule
import org.junit.Test

class AppFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()
    //verify that editing information preserves the intake form
    @Test
    fun editInformationReturnsToFormAndKeepsAnswers() {
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Get Help")
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Get Help")
            .performClick()
        compose.onNodeWithText("Food / Essentials")
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("Continue")
            .performClick()
        compose.onNodeWithText("Name (Optional)")
            .performScrollTo()
            .performTextInput("Alex")
        compose.onNodeWithText("Review Information")
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("← Edit Information")
            .assertIsDisplayed()
            .performClick()
        compose.onNodeWithText("Name (Optional)")
            .performScrollTo()
            .assertTextContains("Alex")
        compose.onNodeWithText("Name (Optional)")
            .performTextReplacement("Taylor")
        compose.onNodeWithText("Review Information")
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("Taylor")
            .assertExists()
        compose.onNodeWithText("Alex")
            .assertDoesNotExist()
    }

    //verify anonymous browsing, map navigation,
    //missing coordinates and activity recreation
    @Test
    fun anonymousBrowsingReachesDetailsAndMapAndSurvivesActivityRecreation() {
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Get Help")
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Get Help")
            .performClick()
        compose.onNodeWithText("Food / Essentials")
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("Continue")
            .performClick()
        compose.onNodeWithText("Review Information")
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("Review Your Information")
            .assertExists()
        compose.onNodeWithText("View Resources Without Saving")
            .performScrollTo()
            .performClick()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText(
                "211 Ontario — Food / Essentials"
            ).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("View Details")
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("Call 211")
            .assertExists()
        //verify the selected resource survives recreation
        compose.activityRule.scenario.recreate()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Call 211")
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Source: 211 Ontario")
            .assertExists()
        compose.onNodeWithText("View Map")
            .performScrollTo()
            .performClick()
        //verify that the new Map screen opens
        compose.onNodeWithText("Resource Location")
            .assertExists()
        //the 211 referral does not have a physical destination
        compose.onNodeWithText(
            "No verified map coordinates are available for this resource."
        )
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("Get Directions")
            .performScrollTo()
            .assertIsNotEnabled()
        //verify map navigation survives activity recreation
        compose.activityRule.scenario.recreate()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Resource Location")
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Get Directions")
            .performScrollTo()
            .assertIsNotEnabled()
        compose.onNodeWithText("Back")
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("Call 211")
            .assertExists()
    }
}