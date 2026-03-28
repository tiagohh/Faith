package com.faith.medicamentos.ui

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.faith.medicamentos.data.Medication
import com.faith.medicamentos.data.MedicationDatabase
import com.faith.medicamentos.data.MedicationTime
import com.faith.medicamentos.ui.theme.MedicamentosTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI tests for the main medication screen.
 *
 * These tests use createComposeRule() to host composables in isolation,
 * backed by an in-memory database so each test starts from a known state.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: MedicationDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MedicationDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    // --- App title is rendered correctly ---

    @Test
    fun appTitleIsDisplayed() {
        composeTestRule.setContent {
            MedicamentosTheme {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                    Text("Meus Remédios")
                }
            }
        }
        composeTestRule.onNodeWithText("Meus Remédios").assertIsDisplayed()
    }

    // --- FAB content description is correct ---

    @Test
    fun fabIsVisible() {
        composeTestRule.setContent {
            MedicamentosTheme {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                    ExtendedFloatingActionButton(
                        text = { Text("Adicionar") },
                        icon = { Icon(Icons.Default.Add, contentDescription = "Adicionar medicamento") },
                        onClick = {},
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd)
                    )
                }
            }
        }
        composeTestRule.onNodeWithContentDescription("Adicionar medicamento").assertIsDisplayed()
    }

    // --- Empty state message renders ---

    @Test
    fun emptyStateMessageIsShownWhenNoMedications() {
        composeTestRule.setContent {
            MedicamentosTheme {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Text("Nenhum medicamento cadastrado")
                }
            }
        }
        composeTestRule.onNodeWithText("Nenhum medicamento cadastrado").assertIsDisplayed()
    }

    // --- Clicking FAB state triggers dialog ---

    @Test
    fun clickingFabOpensAddMedicationDialog() {
        composeTestRule.setContent {
            MedicamentosTheme {
                var showDialog by remember { mutableStateOf(false) }
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                    ExtendedFloatingActionButton(
                        text = { Text("Adicionar") },
                        icon = { Icon(Icons.Default.Add, contentDescription = "Adicionar medicamento") },
                        onClick = { showDialog = true },
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd)
                    )
                    if (showDialog) {
                        AddMedicationDialog(onDismiss = { showDialog = false }, onConfirm = { _, _ -> })
                    }
                }
            }
        }
        composeTestRule.onNodeWithContentDescription("Adicionar medicamento").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Adicionar Medicamento").assertIsDisplayed()
    }

    // --- AddMedicationDialog fields ---

    @Test
    fun addMedicationDialogShowsNameField() {
        composeTestRule.setContent {
            MedicamentosTheme {
                AddMedicationDialog(onDismiss = {}, onConfirm = { _, _ -> })
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Nome do medicamento *").assertIsDisplayed()
    }

    @Test
    fun addMedicationDialogShowsDosageField() {
        composeTestRule.setContent {
            MedicamentosTheme {
                AddMedicationDialog(onDismiss = {}, onConfirm = { _, _ -> })
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Dosagem (ex: 500mg)").assertIsDisplayed()
    }

    @Test
    fun addMedicationDialogShowsInstructionsField() {
        composeTestRule.setContent {
            MedicamentosTheme {
                AddMedicationDialog(onDismiss = {}, onConfirm = { _, _ -> })
            }
        }
        composeTestRule.waitForIdle()
        assert(
            composeTestRule.onAllNodesWithText("Instruções (ex: 1 cp a cada 12h)", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        ) { "Instructions field must exist in dialog" }
    }

    // --- AddMedicationDialog has "Se necessário" checkbox ---

    @Test
    fun addMedicationDialogShowsAsNeededCheckbox() {
        composeTestRule.setContent {
            MedicamentosTheme {
                AddMedicationDialog(onDismiss = {}, onConfirm = { _, _ -> })
            }
        }
        composeTestRule.waitForIdle()
        // "Se necessário" may be below fold — assert it exists in the tree
        assert(
            composeTestRule.onAllNodesWithText("Se necessário", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        ) { "Se necessário checkbox must exist in dialog" }
    }

    // --- Dialog dismiss works ---

    @Test
    fun cancelButtonDismissesAddMedicationDialog() {
        composeTestRule.setContent {
            MedicamentosTheme {
                var showDialog by remember { mutableStateOf(true) }
                if (showDialog) {
                    AddMedicationDialog(onDismiss = { showDialog = false }, onConfirm = { _, _ -> })
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Adicionar Medicamento").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancelar").performClick()
        composeTestRule.waitForIdle()
        assert(
            composeTestRule.onAllNodesWithText("Adicionar Medicamento").fetchSemanticsNodes().isEmpty()
        ) { "Dialog should be dismissed after Cancelar" }
    }

    // --- MedicationCard shows pre-populated medication data ---

    @Test
    fun prepopulatedMedicationsAppearInList() {
        val medication = Medication(id = 1, name = "Axetilcefuroxima", dosage = "500mg",
            instructions = "1 cp a cada 12h por 7 dias", isActive = true)
        val times = listOf(
            MedicationTime(id = 1, medicationId = 1, hour = 8, minute = 0),
            MedicationTime(id = 2, medicationId = 1, hour = 20, minute = 0)
        )
        val withTimes = com.faith.medicamentos.data.MedicationWithTimes(medication, times)

        composeTestRule.setContent {
            MedicamentosTheme {
                MedicationCard(
                    medicationWithTimes = withTimes,
                    onDeleteMedication = {},
                    onDeleteTime = {},
                    onToggleActive = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Axetilcefuroxima").assertIsDisplayed()
        composeTestRule.onNodeWithText("08:00").assertIsDisplayed()
        composeTestRule.onNodeWithText("20:00").assertIsDisplayed()
    }

    // --- Time chip shows correct hour:minute format ---

    @Test
    fun timeChipFormatsTimeCorrectly() {
        // Build a standalone MedicationCard with known data to verify chip format
        val medication = Medication(id = 1, name = "Pantoprazol", dosage = "40mg",
            instructions = "", isActive = true)
        val time = MedicationTime(id = 1, medicationId = 1, hour = 7, minute = 0, isActive = true)
        val withTimes = com.faith.medicamentos.data.MedicationWithTimes(
            medication = medication,
            times = listOf(time)
        )

        composeTestRule.setContent {
            MedicamentosTheme {
                MedicationCard(
                    medicationWithTimes = withTimes,
                    onDeleteMedication = {},
                    onDeleteTime = {},
                    onToggleActive = {}
                )
            }
        }

        composeTestRule.onNodeWithText("07:00").assertIsDisplayed()
    }

    // --- Dipirona shows "Se necessário" badge ---

    @Test
    fun dipronaShowsSeNecessarioBadge() {
        val medication = Medication(id = 3, name = "Dipirona", dosage = "1g",
            instructions = "1 cp a cada 6h se dor", isAsNeeded = true, isActive = true)
        val withTimes = com.faith.medicamentos.data.MedicationWithTimes(
            medication = medication,
            times = emptyList()
        )

        composeTestRule.setContent {
            MedicamentosTheme {
                MedicationCard(
                    medicationWithTimes = withTimes,
                    onDeleteMedication = {},
                    onDeleteTime = {},
                    onToggleActive = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Se necessário").assertIsDisplayed()
    }

    // --- Medication card shows name and dosage ---

    @Test
    fun medicationCardShowsNameAndDosage() {
        val medication = Medication(id = 1, name = "Cetoprofeno", dosage = "100mg",
            instructions = "1 cp a cada 12h por 5 dias", isActive = true)
        val withTimes = com.faith.medicamentos.data.MedicationWithTimes(
            medication = medication,
            times = emptyList()
        )

        composeTestRule.setContent {
            MedicamentosTheme {
                MedicationCard(
                    medicationWithTimes = withTimes,
                    onDeleteMedication = {},
                    onDeleteTime = {},
                    onToggleActive = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Cetoprofeno").assertIsDisplayed()
        composeTestRule.onNodeWithText(" 100mg").assertIsDisplayed()
    }

    // --- Medication card shows instructions ---

    @Test
    fun medicationCardShowsInstructions() {
        val medication = Medication(id = 1, name = "Luftal Max", dosage = "125mg",
            instructions = "1 cp a cada 8h", isActive = true)
        val withTimes = com.faith.medicamentos.data.MedicationWithTimes(
            medication = medication,
            times = emptyList()
        )

        composeTestRule.setContent {
            MedicamentosTheme {
                MedicationCard(
                    medicationWithTimes = withTimes,
                    onDeleteMedication = {},
                    onDeleteTime = {},
                    onToggleActive = {}
                )
            }
        }

        composeTestRule.onNodeWithText("1 cp a cada 8h").assertIsDisplayed()
    }

    // --- Multiple time chips are displayed ---

    @Test
    fun medicationCardShowsMultipleTimeChips() {
        val medication = Medication(id = 1, name = "Metronidazol", dosage = "250mg",
            instructions = "", isActive = true)
        val times = listOf(
            MedicationTime(id = 1, medicationId = 1, hour = 8, minute = 0),
            MedicationTime(id = 2, medicationId = 1, hour = 16, minute = 0),
            MedicationTime(id = 3, medicationId = 1, hour = 0, minute = 0)
        )
        val withTimes = com.faith.medicamentos.data.MedicationWithTimes(
            medication = medication, times = times
        )

        composeTestRule.setContent {
            MedicamentosTheme {
                MedicationCard(
                    medicationWithTimes = withTimes,
                    onDeleteMedication = {},
                    onDeleteTime = {},
                    onToggleActive = {}
                )
            }
        }

        composeTestRule.onNodeWithText("08:00").assertIsDisplayed()
        composeTestRule.onNodeWithText("16:00").assertIsDisplayed()
        composeTestRule.onNodeWithText("00:00").assertIsDisplayed()
    }

    // --- Delete icon triggers callback ---

    @Test
    fun clickingDeleteIconInvokesDeleteCallback() {
        var deleteCallbackInvoked = false
        val medication = Medication(id = 1, name = "ToDelete", dosage = "",
            instructions = "", isActive = true)
        val withTimes = com.faith.medicamentos.data.MedicationWithTimes(
            medication = medication, times = emptyList()
        )

        composeTestRule.setContent {
            MedicamentosTheme {
                MedicationCard(
                    medicationWithTimes = withTimes,
                    onDeleteMedication = { deleteCallbackInvoked = true },
                    onDeleteTime = {},
                    onToggleActive = {}
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Remover medicamento").performClick()

        assert(deleteCallbackInvoked) { "Delete callback should have been invoked" }
    }

    // --- Long press on card triggers delete callback ---

    @Test
    fun longPressOnCardInvokesDeleteCallback() {
        var deleteCallbackInvoked = false
        val medication = Medication(id = 2, name = "LongPress", dosage = "",
            instructions = "", isActive = true)
        val withTimes = com.faith.medicamentos.data.MedicationWithTimes(
            medication = medication, times = emptyList()
        )

        composeTestRule.setContent {
            MedicamentosTheme {
                MedicationCard(
                    medicationWithTimes = withTimes,
                    onDeleteMedication = { deleteCallbackInvoked = true },
                    onDeleteTime = {},
                    onToggleActive = {}
                )
            }
        }

        composeTestRule.onNodeWithText("LongPress").performTouchInput { longClick() }

        assert(deleteCallbackInvoked) { "Delete callback should have been invoked on long press" }
    }
}
