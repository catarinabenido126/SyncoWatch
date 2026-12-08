
package com.syncowatch.app.ui.patient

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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.syncowatch.app.ui.SyncoWatchColors
import com.syncowatch.app.ui.theme.SyncoWatchTheme


// =====================================================
// ESTRUTURA DOS DADOS DO HISTÓRICO
// =====================================================

data class PatientHistoryData(
    val labels: List<String>,
    val heartRate: List<Float>,
    val spo2: List<Float>,
    val rmssd: List<Float>
)


// =====================================================
// ESTADOS POSSÍVEIS DO HISTÓRICO
// =====================================================

sealed interface PatientHistoryState {

    // Dados fictícios para demonstração
    object Demonstracao : PatientHistoryState

    // Pedido ao servidor em curso
    object ACarregar : PatientHistoryState

    // Pedido concluído, mas sem medições
    object SemDados : PatientHistoryState

    // Erro durante o pedido
    data class Erro(
        val mensagem: String = "Não foi possível carregar o histórico."
    ) : PatientHistoryState

    // Dados reais recebidos
    data class Disponivel(
        val dados: PatientHistoryData
    ) : PatientHistoryState
}


// =====================================================
// DADOS EXCLUSIVAMENTE SIMULADOS
// =====================================================

private fun getDemoHistoryData(
    period: Int
): PatientHistoryData {

    return when (period) {

        // ÚLTIMAS 24 HORAS

        0 -> PatientHistoryData(
            labels = listOf(
                "00h", "06h", "12h", "18h", "24h"
            ),

            heartRate = listOf(
                68f, 72f, 75f, 73f, 78f,
                82f, 77f, 74f, 71f, 76f,
                80f, 75f
            ),

            spo2 = listOf(
                98f, 98f, 97f, 98f, 99f,
                98f, 97f, 98f, 98f, 99f,
                98f, 98f
            ),

            rmssd = listOf(
                42f, 45f, 40f, 38f, 43f,
                47f, 44f, 41f, 39f, 42f,
                46f, 43f
            )
        )

        // ÚLTIMOS 7 DIAS

        1 -> PatientHistoryData(
            labels = listOf(
                "Seg", "Ter", "Qua", "Qui",
                "Sex", "Sáb", "Dom"
            ),

            heartRate = listOf(
                72f, 74f, 71f, 76f,
                78f, 73f, 75f
            ),

            spo2 = listOf(
                98f, 97f, 98f, 98f,
                99f, 98f, 97f
            ),

            rmssd = listOf(
                43f, 41f, 46f, 40f,
                38f, 44f, 42f
            )
        )

        // ÚLTIMOS 30 DIAS

        else -> PatientHistoryData(
            labels = listOf(
                "Dia 1", "Dia 10", "Dia 20", "Dia 30"
            ),

            heartRate = listOf(
                70f, 72f, 75f, 73f, 77f,
                74f, 79f, 76f, 72f, 75f,
                78f, 74f
            ),

            spo2 = listOf(
                98f, 98f, 97f, 98f, 99f,
                98f, 97f, 98f, 98f, 99f,
                98f, 98f
            ),

            rmssd = listOf(
                45f, 43f, 42f, 40f, 44f,
                39f, 41f, 46f, 43f, 40f,
                42f, 44f
            )
        )
    }
}


// =====================================================
// ECRÃ PRINCIPAL DO HISTÓRICO
// =====================================================

@Composable
fun PatientHistory(
    estado: PatientHistoryState = PatientHistoryState.Demonstracao,
    onTentarNovamente: (() -> Unit)? = null,
    onPeriodoAlterado: (Int) -> Unit = {}
) {

    var periodoSelecionado by rememberSaveable {
        mutableIntStateOf(0)
    }

    val periodos = listOf(
        "24 horas",
        "7 dias",
        "30 dias"
    )

    // Os dados fictícios só são usados
    // quando o estado é Demonstração.

    val dados = when (estado) {

        is PatientHistoryState.Demonstracao ->
            getDemoHistoryData(periodoSelecionado)

        is PatientHistoryState.Disponivel ->
            estado.dados

        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {

        Spacer(Modifier.height(35.dp))

        // =================================================
        // CABEÇALHO
        // =================================================

        Text(
            text = "Histórico",
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = "Acompanhe a evolução da sua monitorização.",
            fontSize = 14.sp,
            color = SyncoWatchColors.TextoSecundario
        )

        Spacer(Modifier.height(15.dp))

        // =================================================
        // AVISO DE DEMONSTRAÇÃO
        // =================================================

        if (estado is PatientHistoryState.Demonstracao) {

            Surface(
                color = SyncoWatchColors.AzulClaro,
                shape = RoundedCornerShape(12.dp)
            ) {

                Text(
                    text = "DEMONSTRAÇÃO — Dados fictícios, não clínicos",
                    modifier = Modifier.padding(12.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SyncoWatchColors.AzulPetroleo
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // =================================================
        // FILTROS TEMPORAIS
        // =================================================

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            periodos.forEachIndexed { indice, periodo ->

                FilterChip(
                    selected = periodoSelecionado == indice,

                    onClick = {
                        if (periodoSelecionado != indice) {

                            periodoSelecionado = indice

                            // Quando existir API, o ecrã superior
                            // poderá pedir os dados deste período.
                            onPeriodoAlterado(indice)
                        }
                    },

                    label = {
                        Text(
                            text = periodo,
                            fontSize = 12.sp
                        )
                    },

                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SyncoWatchColors.AzulPetroleo,
                        selectedLabelColor = SyncoWatchColors.Branco
                    ),

                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(25.dp))

        // =================================================
        // CONTEÚDO CONFORME O ESTADO
        // =================================================

        when (estado) {

            is PatientHistoryState.ACarregar -> {

                HistoryStatusCard(
                    titulo = "A carregar histórico",
                    mensagem = "A obter as medições do período selecionado.",
                    aCarregar = true
                )
            }

            is PatientHistoryState.SemDados -> {

                HistoryStatusCard(
                    titulo = "Sem medições",
                    mensagem = "Ainda não existem medições registadas para este período."
                )
            }

            is PatientHistoryState.Erro -> {

                HistoryStatusCard(
                    titulo = "Não foi possível carregar o histórico",
                    mensagem = estado.mensagem,
                    onTentarNovamente = onTentarNovamente
                )
            }

            is PatientHistoryState.Demonstracao,
            is PatientHistoryState.Disponivel -> {

                if (dados != null) {

                    val temMedicoes =
                        dados.heartRate.isNotEmpty() ||
                                dados.spo2.isNotEmpty() ||
                                dados.rmssd.isNotEmpty()

                    if (!temMedicoes) {

                        HistoryStatusCard(
                            titulo = "Sem medições",
                            mensagem = "Ainda não existem medições registadas para este período."
                        )

                    } else {

                        // FREQUÊNCIA CARDÍACA

                        HistoryGraphCard(
                            title = "Frequência cardíaca",
                            subtitle = "Evolução da frequência cardíaca",
                            values = dados.heartRate,
                            labels = dados.labels,
                            unit = "bpm"
                        )

                        Spacer(Modifier.height(16.dp))

                        // SATURAÇÃO DE OXIGÉNIO

                        HistoryGraphCard(
                            title = "Saturação de oxigénio",
                            subtitle = "Evolução da SpO₂",
                            values = dados.spo2,
                            labels = dados.labels,
                            unit = "%"
                        )

                        Spacer(Modifier.height(16.dp))

                        // VARIABILIDADE CARDÍACA

                        HistoryGraphCard(
                            title = "Variabilidade cardíaca",
                            subtitle = "Evolução do RMSSD",
                            values = dados.rmssd,
                            labels = dados.labels,
                            unit = "ms"
                        )
                    }
                }

                // A cronologia atual também contém
                // acontecimentos fictícios.
                // Não aparece como informação real.

                if (estado is PatientHistoryState.Demonstracao) {

                    Spacer(Modifier.height(28.dp))

                    PatientTimeline()
                }
            }
        }

        Spacer(Modifier.height(35.dp))
    }
}


// =====================================================
// CARTÃO DE ESTADO
// =====================================================

@Composable
private fun HistoryStatusCard(
    titulo: String,
    mensagem: String,
    aCarregar: Boolean = false,
    onTentarNovamente: (() -> Unit)? = null
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),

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
                .padding(24.dp),

            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            if (aCarregar) {

                CircularProgressIndicator(
                    color = SyncoWatchColors.AzulPetroleo
                )

                Spacer(Modifier.height(18.dp))
            }

            Text(
                text = titulo,
                fontSize = 17.sp,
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

                Spacer(Modifier.height(20.dp))

                Button(
                    onClick = onTentarNovamente,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SyncoWatchColors.AzulPetroleo
                    )
                ) {

                    Text("Tentar novamente")
                }
            }
        }
    }
}


// =====================================================
// CARTÃO COM GRÁFICO E ESTATÍSTICAS
// =====================================================

@Composable
private fun HistoryGraphCard(
    title: String,
    subtitle: String,
    values: List<Float>,
    labels: List<String>,
    unit: String
) {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),

        colors = CardDefaults.cardColors(
            containerColor = SyncoWatchColors.Branco
        ),

        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {

        Column(
            modifier = Modifier.padding(20.dp)
        ) {

            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = SyncoWatchColors.AzulPetroleo
            )

            Spacer(Modifier.height(5.dp))

            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = SyncoWatchColors.TextoSecundario
            )

            Spacer(Modifier.height(22.dp))

            if (values.isEmpty()) {

                Text(
                    text = "Sem registos deste parâmetro.",
                    fontSize = 13.sp,
                    color = SyncoWatchColors.TextoSecundario
                )

            } else {

                // GRÁFICO

                HistoryChart(
                    values = values,
                    labels = labels,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(18.dp))

                HorizontalDivider(
                    color = SyncoWatchColors.AzulClaro
                )

                Spacer(Modifier.height(15.dp))

                // ESTATÍSTICAS

                val media = values.average()
                val minimo = values.minOrNull() ?: 0f
                val maximo = values.maxOrNull() ?: 0f

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {

                    StatisticValue(
                        label = "Média",
                        value = "%.1f".format(media),
                        unit = unit
                    )

                    StatisticValue(
                        label = "Mínimo",
                        value = "%.0f".format(minimo),
                        unit = unit
                    )

                    StatisticValue(
                        label = "Máximo",
                        value = "%.0f".format(maximo),
                        unit = unit
                    )
                }
            }
        }
    }
}


// =====================================================
// COMPONENTE DAS ESTATÍSTICAS
// =====================================================

@Composable
private fun StatisticValue(
    label: String,
    value: String,
    unit: String
) {

    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            text = label,
            fontSize = 12.sp,
            color = SyncoWatchColors.TextoSecundario
        )

        Spacer(Modifier.height(5.dp))

        Text(
            text = "$value $unit",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )
    }
}


// =====================================================
// PREVIEWS PARA VERIFICAR OS ESTADOS
// =====================================================

@Preview(showBackground = true, name = "Demonstração")
@Composable
fun PatientHistoryPreview() {

    SyncoWatchTheme {
        PatientHistory()
    }
}


@Preview(showBackground = true, name = "A carregar")
@Composable
private fun PatientHistoryLoadingPreview() {

    SyncoWatchTheme {
        PatientHistory(
            estado = PatientHistoryState.ACarregar
        )
    }
}


@Preview(showBackground = true, name = "Sem dados")
@Composable
private fun PatientHistoryEmptyPreview() {

    SyncoWatchTheme {
        PatientHistory(
            estado = PatientHistoryState.SemDados
        )
    }
}


@Preview(showBackground = true, name = "Erro")
@Composable
private fun PatientHistoryErrorPreview() {

    SyncoWatchTheme {
        PatientHistory(
            estado = PatientHistoryState.Erro(
                "Não foi possível contactar o servidor."
            ),
            onTentarNovamente = {}
        )
    }
}
