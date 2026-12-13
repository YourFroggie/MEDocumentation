package com.example.medocumentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medocumentation.data.model.AnonymizedSystemStats
import com.example.medocumentation.ui.admin.AdminScreen
import com.example.medocumentation.ui.auth.AuthScreen
import com.example.medocumentation.ui.theme.MEDocumentationTheme
import com.example.medocumentation.ui.viewmodel.MainUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MedUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun authScreen_displaysTitleAndFourDemoRoles() {
        composeRule.setContent {
            MEDocumentationTheme {
                AuthScreen(
                    uiState = MainUiState(isReady = true),
                    onLogin = { _, _ -> },
                    onBiometricLogin = {},
                    onRegisterPatient = { _, _, _, _, _ -> },
                    onShowMessage = {}
                )
            }
        }

        composeRule.onNodeWithText("MEDocumentation").assertIsDisplayed()
        composeRule.onNodeWithText("Pacjent").assertIsDisplayed()
        composeRule.onNodeWithText("Lekarz").assertIsDisplayed()
        composeRule.onNodeWithText("Recepcja").assertIsDisplayed()
        composeRule.onNodeWithText("Admin").assertIsDisplayed()

        // Sprawdzenie przycisku szybkiego wypełniania
        composeRule.onNodeWithText("Pacjent").performClick()
        composeRule.onNodeWithText("pacjent@med.pl").assertIsDisplayed()
    }

    @Test
    fun authScreen_switchToRegister_showsPatientRegistrationForm() {
        composeRule.setContent {
            MEDocumentationTheme {
                AuthScreen(
                    uiState = MainUiState(isReady = true),
                    onLogin = { _, _ -> },
                    onBiometricLogin = {},
                    onRegisterPatient = { _, _, _, _, _ -> },
                    onShowMessage = {}
                )
            }
        }

        composeRule.onNodeWithText("Rejestracja").performClick()
        composeRule.onNodeWithText("Utwórz konto pacjenta").assertIsDisplayed()
    }

    @Test
    fun adminScreen_displaysGdprNoticeAndAnonymizedStats() {
        val sampleState = MainUiState(
            isReady = true,
            adminStats = AnonymizedSystemStats(
                patientCount = 3,
                doctorCount = 2,
                receptionistCount = 1,
                documentCount = 5,
                activeAppointmentCount = 4
            )
        )

        composeRule.setContent {
            MEDocumentationTheme {
                AdminScreen(
                    uiState = sampleState,
                    onAddStaff = { _, _, _, _, _ -> },
                    onToggleActive = { _, _ -> },
                    onDeleteUser = {}
                )
            }
        }

        composeRule.onNodeWithText("Konta użytkowników").assertIsDisplayed()
        composeRule.onNodeWithText("Ograniczona widoczność (RODO — art. 5 ust. 1 lit. c i art. 9)")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Pacjenci").assertIsDisplayed()
        composeRule.onNodeWithText("Pliki .enc").assertIsDisplayed()
    }
}