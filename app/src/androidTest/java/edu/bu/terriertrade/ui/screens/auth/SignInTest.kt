package edu.bu.terriertrade.ui.screens.auth

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import edu.bu.terriertrade.data.repository.DataError
import edu.bu.terriertrade.testing.UiTestAuthRepository
import edu.bu.terriertrade.testing.button
import edu.bu.terriertrade.testing.field
import edu.bu.terriertrade.testing.isTab
import edu.bu.terriertrade.testing.tapButton
import edu.bu.terriertrade.testing.text
import edu.bu.terriertrade.testing.waitFor
import edu.bu.terriertrade.testing.waitForText
import edu.bu.terriertrade.ui.theme.TerrierTradeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI test for signing in: only @bu.edu emails get through, and mistakes show under the field.
 * Runs the real auth screen and ViewModels. Firebase Auth is swapped for [UiTestAuthRepository].
 */
@RunWith(AndroidJUnit4::class)
class SignInTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val auth = UiTestAuthRepository(startAs = null)
    private var signedIn: Boolean? = null

    @Before
    fun showTheScreen() {
        val loginViewModel = LoginViewModel(auth)
        val signUpViewModel = SignUpViewModel(auth)
        composeRule.setContent {
            TerrierTradeTheme {
                AuthRoute(
                    onSignedIn = { isVerified -> signedIn = isVerified },
                    loginViewModel = loginViewModel,
                    signUpViewModel = signUpViewModel,
                )
            }
        }
    }

    @Test
    fun emptyForm_showsWhatsMissing_andDoesNotSignIn() {
        composeRule.tapButton("Sign in")

        composeRule.text("Enter your BU email").assertExists()
        composeRule.text(AuthMessages.ENTER_PASSWORD).assertExists()
        assertEquals(0, auth.signInCalls)
        assertNull(signedIn)
    }

    @Test
    fun nonBuEmail_isRefusedBeforeSigningIn() {
        composeRule.field("BU email").performTextInput("alex@gmail.com")
        composeRule.field("Password").performTextInput("secret123")

        composeRule.tapButton("Sign in")

        composeRule.text("Use your @bu.edu email").assertExists()
        assertEquals(0, auth.signInCalls)
        assertNull(signedIn)
    }

    @Test
    fun buEmail_signsIn() {
        composeRule.field("BU email").performTextInput("alex@bu.edu")
        composeRule.field("Password").performTextInput("secret123")

        composeRule.tapButton("Sign in")

        composeRule.waitFor { signedIn != null }
        assertEquals(true, signedIn)
        assertEquals(1, auth.signInCalls)
    }

    @Test
    fun wrongPassword_showsWhy_andStaysOnTheScreen() {
        auth.signInResult = Result.failure(DataError("Wrong email or password."))
        composeRule.field("BU email").performTextInput("alex@bu.edu")
        composeRule.field("Password").performTextInput("not-my-password")

        composeRule.tapButton("Sign in")

        composeRule.waitForText("Wrong email or password.")
        assertNull(signedIn)
    }

    @Test
    fun createAccountTab_showsTheSignUpForm() {
        composeRule.onNode(isTab() and hasText("Create account")).performClick()
        composeRule.waitForIdle()

        composeRule.field("Full name").assertExists()
        composeRule.field("Confirm password").assertExists()
        composeRule.button("Create account").assertExists()
        composeRule.button("Sign in").assertDoesNotExist()
    }
}
