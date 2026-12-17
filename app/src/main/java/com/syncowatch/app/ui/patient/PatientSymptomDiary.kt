
package com.syncowatch.app.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.syncowatch.app.ui.SyncoWatchColors
import kotlin.math.roundToInt

data class SymptomEntry(
    val id: Long,
    val symptoms: String,
    val intensity: Int,
    val activity: String,
    val notes: String,
    val date: String
)

// A API fornece os registos e confirma a gravação/eliminação.
// Não é criada qualquer lista temporária na interface.
@Composable
fun PatientSymptomDiary(
    onVoltar: () -> Unit,
    registos: List<SymptomEntry> = emptyList(),
    onGuardarRegisto: ((String, Int, String, String, () -> Unit) -> Unit)? = null,
    onEliminarRegisto: ((Long) -> Unit)? = null
) {
    var mostrarFormulario by rememberSaveable { mutableStateOf(false) }
    var registoParaEliminar by remember { mutableStateOf<SymptomEntry?>(null) }

    if (mostrarFormulario) {
        SymptomForm(
            onVoltar = { mostrarFormulario = false },
            podeGuardar = onGuardarRegisto != null,
            onGuardar = { sintomas, intensidade, atividade, observacoes ->
                // O callback de sucesso só deve ser chamado após confirmação do servidor.
                onGuardarRegisto?.invoke(
                    sintomas, intensidade, atividade, observacoes
                ) { mostrarFormulario = false }
            }
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SyncoWatchColors.Fundo)
        ) {
            TextButton(
                onClick = onVoltar,
                modifier = Modifier.padding(start = 12.dp, top = 12.dp)
            ) {
                Text("‹ Voltar", color = SyncoWatchColors.AzulPetroleo)
            }
            Text(
                text = "Diário de sintomas",
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                color = SyncoWatchColors.AzulPetroleo,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Registe os sintomas que sentiu e consulte os seus registos.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = SyncoWatchColors.TextoSecundario,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { mostrarFormulario = true },
                enabled = onGuardarRegisto != null,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SyncoWatchColors.AzulPetroleo
                )
            ) { Text("+ Adicionar registo") }
            if (onGuardarRegisto == null) {
                Text(
                    text = "O registo de sintomas ficará disponível após a ligação ao servidor.",
                    fontSize = 12.sp,
                    color = SyncoWatchColors.TextoSecundario,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            if (registos.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SyncoWatchColors.Branco)
                ) {
                    Column(modifier = Modifier.padding(22.dp)) {
                        Text(
                            text = "Ainda não existem registos disponíveis",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = SyncoWatchColors.AzulPetroleo
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Os registos guardados aparecerão aqui.",
                            fontSize = 13.sp,
                            color = SyncoWatchColors.TextoSecundario
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 30.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items = registos, key = { it.id }) { registo ->
                        SymptomCard(
                            registo = registo,
                            podeEliminar = onEliminarRegisto != null,
                            onEliminar = { registoParaEliminar = registo }
                        )
                    }
                }
            }
        }
    }

    registoParaEliminar?.let { registo ->
        AlertDialog(
            onDismissRequest = { registoParaEliminar = null },
            title = { Text("Eliminar registo?") },
            text = { Text("Esta ação elimina o registo do diário. Não é possível desfazê-la.") },
            confirmButton = {
                TextButton(onClick = {
                    onEliminarRegisto?.invoke(registo.id)
                    registoParaEliminar = null
                }) { Text("Eliminar", color = SyncoWatchColors.VermelhoSOS) }
            },
            dismissButton = {
                TextButton(onClick = { registoParaEliminar = null }) { Text("Cancelar") }
            }
        )
    }
}

// =====================================================
// FORMULÁRIO
// =====================================================

@Composable
private fun SymptomForm(
    onVoltar: () -> Unit,
    onGuardar: (String, Int, String, String) -> Unit,
    podeGuardar: Boolean
) {

    val sintomasDisponiveis = listOf(
        "Tonturas",
        "Náuseas",
        "Fraqueza",
        "Visão turva",
        "Suores frios",
        "Palpitações",
        "Sensação de desmaio",
        "Desmaio",
        "Outro"
    )

    val sintomasSelecionados = remember {
        mutableStateListOf<String>()
    }

    var intensidade by rememberSaveable {
        mutableFloatStateOf(5f)
    }

    var atividade by rememberSaveable {
        mutableStateOf("")
    }

    var observacoes by rememberSaveable {
        mutableStateOf("")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {

        Spacer(Modifier.height(16.dp))

        TextButton(onClick = onVoltar) {
            Text(
                text = "‹ Voltar",
                color = SyncoWatchColors.AzulPetroleo
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Novo registo",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Selecione os sintomas que sentiu.",
            fontSize = 14.sp,
            color = SyncoWatchColors.TextoSecundario
        )

        Spacer(Modifier.height(22.dp))

        // SINTOMAS

        Text(
            text = "Sintomas",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(12.dp))

        sintomasDisponiveis.forEach { sintoma ->

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {

                Checkbox(
                    checked = sintoma in sintomasSelecionados,
                    onCheckedChange = { selecionado ->

                        if (selecionado) {
                            sintomasSelecionados.add(sintoma)
                        } else {
                            sintomasSelecionados.remove(sintoma)
                        }
                    }
                )

                Text(
                    text = sintoma,
                    fontSize = 14.sp,
                    color = SyncoWatchColors.TextoPrincipal
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // INTENSIDADE

        Text(
            text = "Intensidade",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "${intensidade.roundToInt()} / 10",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.Turquesa
        )

        Spacer(Modifier.height(6.dp))

        Slider(
            value = intensidade,
            onValueChange = {
                intensidade = it.roundToInt().toFloat()
            },
            valueRange = 1f..10f,
            steps = 8,
            colors = SliderDefaults.colors(
                thumbColor = SyncoWatchColors.AzulPetroleo,
                activeTrackColor = SyncoWatchColors.Turquesa
            )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "1 - Muito ligeira",
                fontSize = 12.sp,
                color = SyncoWatchColors.TextoSecundario
            )

            Text(
                text = "10 - Muito intensa",
                fontSize = 12.sp,
                color = SyncoWatchColors.TextoSecundario
            )
        }

        Spacer(Modifier.height(24.dp))

        // ATIVIDADE

        Text(
            text = "Atividade",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = atividade,
            onValueChange = {
                atividade = it
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = "Ex.: A caminhar, em repouso..."
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )

        Spacer(Modifier.height(24.dp))

        // OBSERVAÇÕES

        Text(
            text = "Observações",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = observacoes,
            onValueChange = {
                observacoes = it
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp),
            placeholder = {
                Text(
                    "Ex.: Senti tonturas ao levantar-me."
                )
            },
            shape = RoundedCornerShape(14.dp),
            maxLines = 5
        )

        Spacer(Modifier.height(25.dp))

        Button(
            onClick = {

                onGuardar(
                    sintomasSelecionados.joinToString(", "),
                    intensidade.roundToInt(),
                    atividade.trim(),
                    observacoes.trim()
                )
            },
            enabled = sintomasSelecionados.isNotEmpty() && podeGuardar,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SyncoWatchColors.AzulPetroleo
            )
        ) {
            Text("Guardar registo")
        }

        Spacer(Modifier.height(35.dp))
    }
}

// =====================================================
// CARTÃO DE REGISTO
// =====================================================

@Composable
private fun SymptomCard(
    registo: SymptomEntry,
    onEliminar: () -> Unit,
    podeEliminar: Boolean
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = SyncoWatchColors.Branco
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {

        Column(
            modifier = Modifier.padding(18.dp)
        ) {

            Text(
                text = registo.date,
                fontSize = 12.sp,
                color = SyncoWatchColors.Turquesa
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = registo.symptoms,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SyncoWatchColors.AzulPetroleo
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Intensidade: ${registo.intensity}/10",
                fontSize = 13.sp,
                color = SyncoWatchColors.TextoPrincipal
            )

            if (registo.activity.isNotBlank()) {

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Atividade: ${registo.activity}",
                    fontSize = 13.sp,
                    color = SyncoWatchColors.TextoPrincipal
                )
            }

            if (registo.notes.isNotBlank()) {

                Spacer(Modifier.height(10.dp))

                Text(
                    text = registo.notes,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = SyncoWatchColors.TextoSecundario
                )
            }

            Spacer(Modifier.height(12.dp))

            TextButton(
                onClick = onEliminar,
                enabled = podeEliminar
            ) {

                Text(
                    text = "Eliminar registo",
                    color = SyncoWatchColors.VermelhoSOS
                )
            }
        }
    }
}
