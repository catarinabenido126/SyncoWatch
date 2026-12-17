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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Uma medição mantém todos os parâmetros associados à mesma hora de receção.
// Valores nulos significam que esse parâmetro não estava disponível.
data class PatientHistoryReading(
    val recebidoEmMs: Long,
    val fc: Float?,
    val spo2: Float?,
    val rmssd: Float?
)

data class PatientHistoryData(
    val medicoes: List<PatientHistoryReading>
)

sealed interface PatientHistoryState {
    object ACarregar : PatientHistoryState
    object SemDados : PatientHistoryState
    data class Erro(
        val mensagem: String = "Não foi possível carregar o histórico."
    ) : PatientHistoryState
    data class Disponivel(val dados: PatientHistoryData) : PatientHistoryState
}

@Composable
fun PatientHistory(
    estado: PatientHistoryState = PatientHistoryState.SemDados,
    onTentarNovamente: (() -> Unit)? = null,
    onPeriodoAlterado: (Int) -> Unit = {},
    historicoDaSessao: Boolean = false
) {
    var periodoSelecionado by rememberSaveable { mutableIntStateOf(1) }
    val periodos = listOf("1 hora", "24 horas", "7 dias")

    val agoraMs = System.currentTimeMillis()
    val duracaoMs = when (periodoSelecionado) {
        0 -> 60L * 60 * 1000
        1 -> 24L * 60 * 60 * 1000
        else -> 7L * 24 * 60 * 60 * 1000
    }
    val medicoesFiltradas = (estado as? PatientHistoryState.Disponivel)
        ?.dados?.medicoes
        ?.filter { it.recebidoEmMs in (agoraMs - duracaoMs)..agoraMs }
        ?.sortedBy { it.recebidoEmMs }
        .orEmpty()

    val formato = SimpleDateFormat(
        if (periodoSelecionado <= 1) "HH:mm" else "dd/MM HH:mm",
        Locale.getDefault()
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(35.dp))

        Text(
            text = "Histórico",
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (historicoDaSessao) {
                "Medições recebidas do relógio nesta sessão da aplicação."
            } else {
                "Acompanhe a evolução da sua monitorização."
            },
            fontSize = 14.sp,
            color = SyncoWatchColors.TextoSecundario
        )
        Spacer(Modifier.height(22.dp))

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
                            onPeriodoAlterado(indice)
                        }
                    },
                    label = { Text(periodo, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SyncoWatchColors.AzulPetroleo,
                        selectedLabelColor = SyncoWatchColors.Branco
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(25.dp))

        when (estado) {
            PatientHistoryState.ACarregar -> HistoryStatusCard(
                titulo = "A carregar histórico",
                mensagem = "A obter as medições do período selecionado.",
                aCarregar = true
            )
            PatientHistoryState.SemDados -> HistoryStatusCard(
                titulo = "Sem medições",
                mensagem = "Ainda não existem medições registadas para este período."
            )
            is PatientHistoryState.Erro -> HistoryStatusCard(
                titulo = "Não foi possível carregar o histórico",
                mensagem = estado.mensagem,
                onTentarNovamente = onTentarNovamente
            )
            is PatientHistoryState.Disponivel -> {
                if (medicoesFiltradas.isEmpty()) {
                    HistoryStatusCard(
                        titulo = "Sem medições",
                        mensagem = "Ainda não existem medições recebidas para este período."
                    )
                } else {
                    // Os valores e os respetivos rótulos são filtrados em conjunto.
                    // Nunca se usam índices de uma série para rotular outra série.
                    val fcPontos = medicoesFiltradas.mapNotNull { medicao ->
                        medicao.fc?.let { medicao.recebidoEmMs to it }
                    }
                    val spo2Pontos = medicoesFiltradas.mapNotNull { medicao ->
                        medicao.spo2?.let { medicao.recebidoEmMs to it }
                    }
                    val rmssdPontos = medicoesFiltradas.mapNotNull { medicao ->
                        medicao.rmssd?.let { medicao.recebidoEmMs to it }
                    }

                    HistoryGraphCard(
                        title = "Frequência cardíaca",
                        subtitle = "Evolução da frequência cardíaca",
                        values = fcPontos.map { it.second },
                        labels = fcPontos.map { formato.format(Date(it.first)) },
                        unit = "bpm"
                    )
                    Spacer(Modifier.height(16.dp))
                    HistoryGraphCard(
                        title = "Saturação de oxigénio",
                        subtitle = "Evolução da SpO₂",
                        values = spo2Pontos.map { it.second },
                        labels = spo2Pontos.map { formato.format(Date(it.first)) },
                        unit = "%"
                    )
                    Spacer(Modifier.height(16.dp))
                    HistoryGraphCard(
                        title = "Variabilidade cardíaca",
                        subtitle = "Evolução do RMSSD",
                        values = rmssdPontos.map { it.second },
                        labels = rmssdPontos.map { formato.format(Date(it.first)) },
                        unit = "ms"
                    )
                }
            }
        }
        Spacer(Modifier.height(35.dp))
    }
}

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
        colors = CardDefaults.cardColors(containerColor = SyncoWatchColors.Branco),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (aCarregar) {
                CircularProgressIndicator(color = SyncoWatchColors.AzulPetroleo)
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
                ) { Text("Tentar novamente") }
            }
        }
    }
}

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
        colors = CardDefaults.cardColors(containerColor = SyncoWatchColors.Branco),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = SyncoWatchColors.AzulPetroleo
            )
            Spacer(Modifier.height(5.dp))
            Text(text = subtitle, fontSize = 13.sp, color = SyncoWatchColors.TextoSecundario)
            Spacer(Modifier.height(22.dp))

            if (values.isEmpty()) {
                Text(
                    text = "Sem registos deste parâmetro.",
                    fontSize = 13.sp,
                    color = SyncoWatchColors.TextoSecundario
                )
            } else {
                // Usa o componente de gráfico existente no projeto.
                HistoryChart(
                    values = values,
                    labels = labels,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = SyncoWatchColors.AzulClaro)
                Spacer(Modifier.height(15.dp))

                val media = values.average()
                val minimo = values.minOrNull() ?: 0f
                val maximo = values.maxOrNull() ?: 0f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatisticValue("Média", "%.1f".format(media), unit)
                    StatisticValue("Mínimo", "%.0f".format(minimo), unit)
                    StatisticValue("Máximo", "%.0f".format(maximo), unit)
                }
            }
        }
    }
}

@Composable
private fun StatisticValue(label: String, value: String, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, fontSize = 12.sp, color = SyncoWatchColors.TextoSecundario)
        Spacer(Modifier.height(5.dp))
        Text(
            text = "$value $unit",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )
    }
}

@Preview(showBackground = true, name = "Sem dados")
@Composable
fun PatientHistoryPreview() {
    SyncoWatchTheme { PatientHistory() }
}

@Preview(showBackground = true, name = "A carregar")
@Composable
private fun PatientHistoryLoadingPreview() {
    SyncoWatchTheme { PatientHistory(estado = PatientHistoryState.ACarregar) }
}

@Preview(showBackground = true, name = "Erro")
@Composable
private fun PatientHistoryErrorPreview() {
    SyncoWatchTheme {
        PatientHistory(
            estado = PatientHistoryState.Erro("Não foi possível contactar o servidor."),
            onTentarNovamente = {}
        )
    }
}
