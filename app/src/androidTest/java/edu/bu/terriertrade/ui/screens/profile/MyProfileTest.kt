package edu.bu.terriertrade.ui.screens.profile

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import edu.bu.terriertrade.data.fake.FakeListingRepository
import edu.bu.terriertrade.data.fake.FakeReviewRepository
import edu.bu.terriertrade.data.fake.FakeSavedListingsRepository
import edu.bu.terriertrade.data.fake.FakeUserRepository
import edu.bu.terriertrade.data.model.ListingStatus
import edu.bu.terriertrade.data.settings.ThemeMode
import edu.bu.terriertrade.testing.UiTestAuthRepository
import edu.bu.terriertrade.testing.UiTestThemeSettings
import edu.bu.terriertrade.testing.button
import edu.bu.terriertrade.testing.described
import edu.bu.terriertrade.testing.dialogButton
import edu.bu.terriertrade.testing.latest
import edu.bu.terriertrade.testing.waitFor
import edu.bu.terriertrade.testing.waitForDescribed
import edu.bu.terriertrade.testing.waitForNoDescribed
import edu.bu.terriertrade.testing.waitForNoText
import edu.bu.terriertrade.testing.waitForText
import edu.bu.terriertrade.ui.theme.TerrierTradeTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI test for the Profile tab: managing your own listings (edit, mark sold, remove),
 * the Appearance setting, and signing out. Uses the in-memory repositories from data/fake,
 * signed in as Alex, whose Desk lamp (m1) is live.
 */
@RunWith(AndroidJUnit4::class)
class MyProfileTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val auth = UiTestAuthRepository()
    private val listings = FakeListingRepository(auth)
    private val theme = UiTestThemeSettings()
    private var editedId: String? = null

    @Before
    fun showTheScreen() {
        val viewModel = MyProfileViewModel(
            authRepository = auth,
            userRepository = FakeUserRepository(),
            listingRepository = listings,
            savedRepository = FakeSavedListingsRepository(),
            reviewRepository = FakeReviewRepository(auth),
            themeSettings = theme,
        )
        composeRule.setContent {
            TerrierTradeTheme {
                MyProfileRoute(
                    onListingClick = {},
                    onEditListingClick = { id -> editedId = id },
                    viewModel = viewModel,
                )
            }
        }
        composeRule.waitForText("Alex Morgan")
        profileList().performScrollToNode(hasContentDescription("Edit Desk lamp"))
        composeRule.waitForDescribed("Edit Desk lamp")
    }

    /** The profile's long vertical list. The tabs are a horizontal list too, so they're left out. */
    private fun profileList() =
        composeRule.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))

    /** The profile is one long list, so rows further down only exist once they're scrolled to. */
    private fun scrollTo(text: String) {
        profileList().performScrollToNode(hasText(text))
        composeRule.waitForIdle()
    }

    @Test
    fun editPencil_opensThatListing() {
        composeRule.described("Edit Desk lamp").performClick()

        assertEquals("m1", editedId)
    }

    @Test
    fun markSold_marksItSold_andHidesEdit() {
        composeRule.described("Mark Desk lamp as sold").performClick()

        composeRule.waitFor { listings.observeListing("m1").latest()?.status == ListingStatus.SOLD }
        composeRule.waitForText("Marked as sold. It's off Browse now.")
        composeRule.waitForNoDescribed("Edit Desk lamp")
    }

    @Test
    fun remove_asksFirst() {
        // Keep it leaves the listing alone
        composeRule.described("Remove Desk lamp").performClick()
        composeRule.waitForText("Remove this listing?")
        composeRule.dialogButton("Remove this listing?", "Keep it").performClick()
        composeRule.waitForNoText("Remove this listing?")
        assertEquals(ListingStatus.ACTIVE, listings.observeListing("m1").latest()?.status)

        // Remove takes it off the profile, but never deletes it
        composeRule.described("Remove Desk lamp").performClick()
        composeRule.waitForText("Remove this listing?")
        composeRule.dialogButton("Remove this listing?", "Remove").performClick()
        composeRule.waitFor { listings.observeListing("m1").latest()?.status == ListingStatus.REMOVED }
        composeRule.waitForNoDescribed("Remove Desk lamp")
    }

    @Test
    fun appearance_pickingDark_savesIt() {
        scrollTo("Dark")
        composeRule.onNodeWithText("System").assertIsSelected()

        composeRule.onNodeWithText("Dark").performClick()

        composeRule.waitFor { theme.current == ThemeMode.DARK }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dark").assertIsSelected()
        composeRule.onNodeWithText("System").assertIsNotSelected()
    }

    @Test
    fun signOut_asksFirst_thenSignsOut() {
        scrollTo("Sign out")
        composeRule.button("Sign out").performClick()
        composeRule.waitForText("Sign out?")

        composeRule.dialogButton("Sign out?", "Sign out").performClick()

        composeRule.waitFor { auth.currentUserId.value == null }
        composeRule.waitForText("You're signed out")
    }
}
