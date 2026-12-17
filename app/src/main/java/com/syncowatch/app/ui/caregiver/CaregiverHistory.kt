
package com.syncowatch.app.ui.caregiver

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.syncowatch.app.ui.SyncoWatchColors
import com.syncowatch.app.ui.patient.HistoryChart


// =====================================================
// DADOS DO HISTÓRICO DO CUIDADOR
// =====================================================

data class CaregiverHistoryReading(
    val recebidoEmMs: Long,
    val fc: Float? = null,
    val spo2: Float? = null,
    val rmssd: Float? = null,
    val inclinacao: Float? = null,
    val postura: String? = null
)

data class CaregiverHistoryData(
    // Registos individuais, com data/hora, para filtragem local correta.
    val medicoes: List<CaregiverHistoryReading> = emptyList(),
    val labels: List<String> = emptyList(),
    val heartRate: List<Float> = emptyList(),
    val spo2: List<Float> = emptyList(),
    val rmssd: List<Float> = emptyList(),
    val inclinacao: List<Float> = emptyList(),
    val postura: String? = null
)


// =====================================================
// ESTADOS DO HISTÓRICO
// =====================================================

sealed interface CaregiverHistoryState {

    object ACarregar : CaregiverHistoryState

    object SemDados : CaregiverHistoryState

    data class Erro(
        val mensagem: String =
            "Não foi possível carregar o histórico."
    ) : CaregiverHistoryState

    data class Disponivel(
        val dados: CaregiverHistoryData
    ) : CaregiverHistoryState
}


// =====================================================
// HISTÓRICO DO PACIENTE — ÁREA DO CUIDADOR
// =====================================================

@Composable
fun CaregiverHistory(
    paciente: CaregiverPatientSummary,
    onVoltar: () -> Unit,
    estado: CaregiverHistoryState = CaregiverHistoryState.SemDados,
    onPeriodoAlterado: (String) -> Unit = {},
    onTentarNovamente: (() -> Unit)? = null
) {

    var periodoSelecionado by rememberSaveable(paciente.idPaciente) {
        mutableStateOf("24 horas")
    }

    val periodos = listOf(
        "1 hora",
        "24 horas",
        "7 dias"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {

        Spacer(Modifier.height(20.dp))

        // =================================================
        // VOLTAR
        // =================================================

        TextButton(
            onClick = onVoltar
        ) {
            Text(
                text = "‹ Voltar",
                color = SyncoWatchColors.AzulPetroleo
            )
        }

        Spacer(Modifier.height(15.dp))

        // =================================================
        // CABEÇALHO
        // =================================================

        Text(
            text = "Histórico",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = paciente.nome,
            fontSize = 15.sp,
            color = SyncoWatchColors.TextoSecundario
        )

        Spacer(Modifier.height(28.dp))

        // =================================================
        // SELEÇÃO DO PERÍODO
        // =================================================

        Text(
            text = "Período de consulta",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            periodos.forEach { periodo ->

                FilterChip(
                    selected = periodoSelecionado == periodo,

                    onClick = {

                        if (periodoSelecionado != periodo) {

                            periodoSelecionado = periodo

                            // A API será chamada futuramente
                            // através deste callback.
                            onPeriodoAlterado(periodo)
                        }
                    },

                    label = {
                        Text(
                            text = periodo,
                            fontSize = 12.sp
                        )
                    },

                    modifier = Modifier.weight(1f),

                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor =
                            SyncoWatchColors.AzulPetroleo,
                        selectedLabelColor =
                            SyncoWatchColors.Branco
                    )
                )
            }
        }

        Spacer(Modifier.height(30.dp))

        // =================================================
        // CONTEÚDO DO HISTÓRICO
        // =================================================

        when (estado) {

            is CaregiverHistoryState.ACarregar -> {

                CaregiverHistoryStatusCard(
                    titulo = "A carregar histórico",
                    mensagem =
                        "A obter as medições do período selecionado.",
                    aCarregar = true
                )
            }

            is CaregiverHistoryState.SemDados -> {

                CaregiverHistoryStatusCard(
                    titulo = "Sem medições",
                    mensagem =
                        "Ainda não existem medições disponíveis " +
                                "para este paciente neste período."
                )
            }

            is CaregiverHistoryState.Erro -> {

                CaregiverHistoryStatusCard(
                    titulo = "Não foi possível carregar o histórico",
                    mensagem = estado.mensagem,
                    onTentarNovamente = onTentarNovamente
                )
            }

            is CaregiverHistoryState.Disponivel -> {

                val dadosRecebidos = estado.dados
                val duracaoMs = when (periodoSelecionado) {
                    "1 hora" -> 60L * 60L * 1000L
                    "7 dias" -> 7L * 24L * 60L * 60L * 1000L
                    else -> 24L * 60L * 60L * 1000L
                }
                val agoraMs = System.currentTimeMillis()
                val filtradas = dadosRecebidos.medicoes
                    .filter { it.recebidoEmMs in (agoraMs - duracaoMs)..agoraMs }
                    .sortedBy { it.recebidoEmMs }
                val formato = java.text.SimpleDateFormat(
                    if (periodoSelecionado == "1 hora") "HH:mm" else "dd/MM HH:mm",
                    java.util.Locale.getDefault()
                )
                // Não atribuir o mesmo rótulo temporal a séries com nulos diferentes.
                fun pontos(extrair: (CaregiverHistoryReading) -> Float?): Pair<List<Float>, List<String>> {
                    val validos = filtradas.mapNotNull { m ->
                        extrair(m)?.takeIf { it.isFinite() }?.let { m.recebidoEmMs to it }
                    }
                    return validos.map { it.second } to validos.map {
                        formato.format(java.util.Date(it.first))
                    }
                }
                val fc = pontos { it.fc }
                val ox = pontos { it.spo2 }
                val hr = pontos { it.rmssd }
                val inc = pontos { it.inclinacao }
                val dados = if (dadosRecebidos.medicoes.isNotEmpty()) {
                    CaregiverHistoryData(
                        labels = emptyList(),
                        heartRate = fc.first,
                        spo2 = ox.first,
                        rmssd = hr.first,
                        inclinacao = inc.first,
                        postura = filtradas.lastOrNull { !it.postura.isNullOrBlank() }?.postura,
                        medicoes = filtradas
                    )
                } else dadosRecebidos

                val temMedicoes =
                    dados.heartRate.isNotEmpty() ||
                            dados.spo2.isNotEmpty() ||
                            dados.rmssd.isNotEmpty() ||
                            dados.inclinacao.isNotEmpty() ||
                            !dados.postura.isNullOrBlank()

                if (!temMedicoes) {

                    CaregiverHistoryStatusCard(
                        titulo = "Sem medições",
                        mensagem =
                            "Ainda não existem medições disponíveis " +
                                    "para este paciente neste período."
                    )

                } else {

                    // =====================================
                    // PARÂMETROS FISIOLÓGICOS
                    // =====================================

                    HistorySectionTitle(
                        "Parâmetros fisiológicos"
                    )

                    CaregiverHistoryGraphCard(
                        titulo = "Frequência cardíaca",
                        unidade = "bpm",
                        valores = dados.heartRate,
                        etiquetas = if (dadosRecebidos.medicoes.isNotEmpty()) fc.second else dados.labels
                    )

                    Spacer(Modifier.height(14.dp))

                    CaregiverHistoryGraphCard(
                        titulo = "SpO₂",
                        unidade = "%",
                        valores = dados.spo2,
                        etiquetas = if (dadosRecebidos.medicoes.isNotEmpty()) ox.second else dados.labels
                    )

                    Spacer(Modifier.height(14.dp))

                    CaregiverHistoryGraphCard(
                        titulo = "RMSSD",
                        unidade = "ms",
                        valores = dados.rmssd,
                        etiquetas = if (dadosRecebidos.medicoes.isNotEmpty()) hr.second else dados.labels
                    )

                    Spacer(Modifier.height(30.dp))

                    // =====================================
                    // PARÂMETROS POSTURAIS
                    // =====================================

                    HistorySectionTitle(
                        "Parâmetros posturais"
                    )

                    CaregiverHistoryGraphCard(
                        titulo = "Inclinação do tronco",
                        unidade = "°",
                        valores = dados.inclinacao,
                        etiquetas = if (dadosRecebidos.medicoes.isNotEmpty()) inc.second else dados.labels
                    )

                    Spacer(Modifier.height(18.dp))

                    CaregiverPostureCard(
                        postura = dados.postura
                    )
                }
            }
        }

        Spacer(Modifier.height(30.dp))
    }
}


// =====================================================
// CARTÃO DE ESTADO
// =====================================================

@Composable
private fun CaregiverHistoryStatusCard(
    titulo: String,
    mensagem: String,
    aCarregar: Boolean = false,
    onTentarNovamente: (() -> Unit)? = null
) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        shape = RoundedCornerShape(18.dp),

        colors = CardDefaults.cardColors(
            containerColor = SyncoWatchColors.Branco
        ),

        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),

            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            if (aCarregar) {

                CircularProgressIndicator(
                    color = SyncoWatchColors.AzulPetroleo
                )

                Spacer(Modifier.height(16.dp))
            }

            Text(
                text = titulo,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = SyncoWatchColors.AzulPetroleo
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = mensagem,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = SyncoWatchColors.TextoSecundario
            )

            if (onTentarNovamente != null) {

                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = onTentarNovamente,

                    colors = ButtonDefaults.buttonColors(
                        containerColor =
                            SyncoWatchColors.AzulPetroleo
                    )
                ) {
                    Text("Tentar novamente")
                }
            }
        }
    }
}


// =====================================================
// TÍTULOS DAS SECÇÕES
// =====================================================

@Composable
private fun HistorySectionTitle(
    titulo: String
) {

    Text(
        text = titulo,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        color = SyncoWatchColors.AzulPetroleo
    )

    Spacer(Modifier.height(15.dp))
}


// =====================================================
// CARTÃO COM GRÁFICO
// =====================================================

@Composable
private fun CaregiverHistoryGraphCard(
    titulo: String,
    unidade: String,
    valores: List<Float>,
    etiquetas: List<String>
) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        shape = RoundedCornerShape(18.dp),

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
                text = titulo,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = SyncoWatchColors.AzulPetroleo
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Unidade: $unidade",
                fontSize = 12.sp,
                color = SyncoWatchColors.TextoSecundario
            )

            Spacer(Modifier.height(18.dp))

            if (valores.isEmpty()) {

                Text(
                    text = "Sem registos deste parâmetro.",
                    fontSize = 13.sp,
                    color = SyncoWatchColors.TextoSecundario
                )

            } else {

                HistoryChart(
                    values = valores,
                    labels = etiquetas,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}


// =====================================================
// CARTÃO DE POSTURA
// =====================================================

@Composable
private fun CaregiverPostureCard(
    postura: String?
) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        shape = RoundedCornerShape(18.dp),

        colors = CardDefaults.cardColors(
            containerColor = SyncoWatchColors.Branco
        )
    ) {

        Column(
            modifier = Modifier.padding(18.dp)
        ) {

            Text(
                text = "Postura",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = SyncoWatchColors.AzulPetroleo
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = postura?.takeIf { it.isNotBlank() }
                    ?: "Sem dados disponíveis",
                fontSize = 13.sp,
                color = SyncoWatchColors.TextoSecundario
            )
        }
    }
}
