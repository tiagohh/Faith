package com.faith.medicamentos.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.faith.medicamentos.data.Medication

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddMedicationDialog(
    onDismiss: () -> Unit,
    onConfirm: (Medication, List<Pair<Int, Int>>) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var isAsNeeded by remember { mutableStateOf(false) }
    val times = remember { mutableStateListOf<Pair<Int, Int>>() }

    var nameError by remember { mutableStateOf(false) }

    fun showTimePicker() {
        val currentHour = 8
        val currentMinute = 0
        TimePickerDialog(
            context,
            { _, hour, minute ->
                val pair = Pair(hour, minute)
                if (!times.contains(pair)) {
                    times.add(pair)
                }
            },
            currentHour,
            currentMinute,
            true
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar Medicamento") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = false
                    },
                    label = { Text("Nome do medicamento *") },
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text("Nome é obrigatório") }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = dosage,
                    onValueChange = { dosage = it },
                    label = { Text("Dosagem (ex: 500mg)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Instruções (ex: 1 cp a cada 12h)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isAsNeeded,
                        onCheckedChange = { isAsNeeded = it }
                    )
                    Text(
                        text = "Se necessário",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Horários",
                    style = MaterialTheme.typography.titleSmall
                )

                if (times.isEmpty()) {
                    Text(
                        text = "Nenhum horário adicionado",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        times.sortedWith(compareBy({ it.first }, { it.second }))
                            .forEach { (hour, minute) ->
                                AssistChip(
                                    onClick = {},
                                    label = {
                                        Text(String.format("%02d:%02d", hour, minute))
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { times.remove(Pair(hour, minute)) },
                                            modifier = Modifier.padding(0.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remover horário",
                                            )
                                        }
                                    }
                                )
                            }
                    }
                }

                TextButton(
                    onClick = { showTimePicker() },
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    Text("Adicionar horário")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                        return@TextButton
                    }
                    val medication = Medication(
                        name = name.trim(),
                        dosage = dosage.trim(),
                        instructions = instructions.trim(),
                        isAsNeeded = isAsNeeded,
                        isActive = true
                    )
                    onConfirm(medication, times.toList())
                }
            ) {
                Text("Adicionar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
