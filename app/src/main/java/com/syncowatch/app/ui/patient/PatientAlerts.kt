package com.syncowatch.app.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.syncowatch.app.ui.SyncoWatchColors
import com.syncowatch.app.ui.theme.SyncoWatchTheme

enum class PatientAlertType(val titulo: String) {
    RISCO_SINCOPE("Alerta de possível síncope"),
    QUEDA("Possível queda"),
    SOS("Pedido SOS")
}

enum class PatientAlertStatus(val texto: String) {
    ATIVO("Ativo"),
    CONFIRMADO("Confirmado"),
    RESOLVIDO("Resolvido"),
    CANCELADO("Cancelado")
}

enum class PatientAlertResponse(val texto: String) {
    ESTOU_BEM("Estou bem"),
    PRECISO_DE_AJUDA("Preciso de ajuda")
}


data class PatientAlert(
    val id: Long,
    val tipo: PatientAlertType,
    val nivel: Int,
    val dataHora: String,
    val descricao: String,
    val estado: PatientAlertStatus,
    val respostaPaciente: PatientAlertResponse? = null,
    val notificadoEm: String? = null,
    // Preencher apenas quando a localização estiver disponível e autorizada.
    val localizacaoAutorizada: String? = null,
    val motivoResolucao: String? = null
)

private enum class AlertFilter(val texto: String) {
    TODOS("Todos"),
    AUTOMATICOS("Automáticos"),
    SOS("SOS")
}

@Composable
fun PatientAlerts(
    alertas: List<PatientAlert> = emptyList(),
    eventosRelogio: List<String> = emptyList(),
    temCuidadorAtivo: Boolean? = null,
    emCarregamento: Boolean = false,
    mensagemErro: String? = null,
    alertaAResponderId: Long? = null,
    alertaInicialId: Long? = null,
    onTentarNovamente: (() -> Unit)? = null,
    onResponder: ((Long, PatientAlertResponse) -> Unit)? = null
) {
    var filtro by rememberSaveable(alertaInicialId) { mutableStateOf(AlertFilter.TODOS) }
    var alertaExpandidoId by rememberSaveable(alertaInicialId) {
        mutableStateOf(alertaInicialId)
    }

    val alertasFiltrados = when (filtro) {
        AlertFilter.TODOS -> alertas
        AlertFilter.AUTOMATICOS -> alertas.filter { it.tipo != PatientAlertType.SOS }
        AlertFilter.SOS -> alertas.filter { it.tipo == PatientAlertType.SOS }
    }
    val totalSos = alertas.count { it.tipo == PatientAlertType.SOS }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Alertas",
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold,
                color = SyncoWatchColors.AzulPetroleo
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Consulte os alertas do relógio e os pedidos SOS registados.",
                fontSize = 14.sp,
                color = SyncoWatchColors.TextoSecundario
            )
        }
// EVENTOS RECEBIDOS DO RELÓGIO — TESTE BLE

        if (eventosRelogio.isNotEmpty()) {

            item {
                Text(
                    text = "Eventos recebidos do relógio",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = SyncoWatchColors.AzulPetroleo
                )
            }

            items(eventosRelogio) { evento ->

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = SyncoWatchColors.AzulClaro
                ) {
                    Text(
                        text = evento,
                        modifier = Modifier.padding(14.dp),
                        fontSize = 13.sp,
                        color = SyncoWatchColors.TextoPrincipal
                    )
                }
            }
        }
        if (temCuidadorAtivo == false) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = SyncoWatchColors.AzulClaro
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            text = "Contacto de emergência por configurar",
                            fontWeight = FontWeight.SemiBold,
                            color = SyncoWatchColors.AzulPetroleo
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Os alertas do relógio continuam ativos. Associe um cuidador " +
                                    "para que possa receber alertas urgentes e pedidos SOS.",
                            fontSize = 13.sp,
                            color = SyncoWatchColors.TextoSecundario
                        )
                    }
                }
            }
        }

        if (emCarregamento) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = SyncoWatchColors.AzulPetroleo
                    )
                    Text("A carregar alertas…", color = SyncoWatchColors.TextoSecundario)
                }
            }
        }

        if (!mensagemErro.isNullOrBlank()) {
            item {
                Column {
                    Text(mensagemErro, color = MaterialTheme.colorScheme.error)
                    if (onTentarNovamente != null && !emCarregamento) {
                        TextButton(onClick = onTentarNovamente) { Text("Tentar novamente") }
                    }
                }
            }
        }

        if (alertas.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AlertSummaryCard(
                        titulo = "Automáticos",
                        quantidade = alertas.size - totalSos,
                        cor = SyncoWatchColors.LaranjaAlerta,
                        modifier = Modifier.weight(1f)
                    )
                    AlertSummaryCard(
                        titulo = "Pedidos SOS",
                        quantidade = totalSos,
                        cor = SyncoWatchColors.VermelhoSOS,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Column {
                    Text(
                        text = "Registo de alertas",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = SyncoWatchColors.AzulPetroleo
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AlertFilter.entries.forEach { opcao ->
                            FilterChip(
                                selected = filtro == opcao,
                                onClick = { filtro = opcao },
                                label = { Text(opcao.texto, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SyncoWatchColors.AzulPetroleo,
                                    selectedLabelColor = SyncoWatchColors.Branco
                                )
                            )
                        }
                    }
                }
            }
        }

        if (alertasFiltrados.isEmpty() && !emCarregamento && mensagemErro.isNullOrBlank()) {
            item {
                Text(
                    text = if (alertas.isEmpty()) "Ainda não há alertas para apresentar."
                    else "Não existem alertas nesta categoria.",
                    color = SyncoWatchColors.TextoSecundario,
                    fontSize = 14.sp
                )
            }
        }

        items(alertasFiltrados, key = { it.id }) { alerta ->
            val expandido = alertaExpandidoId == alerta.id
            AlertCard(
                alerta = alerta,
                expandido = expandido,
                aResponder = alertaAResponderId == alerta.id,
                onExpandir = { alertaExpandidoId = if (expandido) null else alerta.id },
                onResponder = onResponder
            )
        }
    }
}

@Composable
private fun AlertSummaryCard(
    titulo: String,
    quantidade: Int,
    cor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SyncoWatchColors.Branco)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = quantidade.toString(),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = cor
            )
            Text(titulo, fontSize = 13.sp, color = SyncoWatchColors.TextoSecundario)
        }
    }
}

@Composable
private fun AlertCard(
    alerta: PatientAlert,
    expandido: Boolean,
    aResponder: Boolean,
    onExpandir: () -> Unit,
    onResponder: ((Long, PatientAlertResponse) -> Unit)?
) {
    val cor = when {
        alerta.tipo == PatientAlertType.SOS || alerta.nivel == 3 -> SyncoWatchColors.VermelhoSOS
        else -> SyncoWatchColors.LaranjaAlerta
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SyncoWatchColors.Branco),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(alerta.tipo.titulo, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = cor)
            Text(
                text = "${alerta.dataHora} · Nível ${alerta.nivel} · ${alerta.estado.texto}",
                fontSize = 13.sp,
                color = SyncoWatchColors.TextoSecundario
            )

            if (expandido) {
                Text(
                    text = alerta.descricao,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = SyncoWatchColors.TextoPrincipal
                )
                alerta.respostaPaciente?.let {
                    Text("Resposta registada — ${it.texto}", fontSize = 13.sp)
                }

                alerta.motivoResolucao?.let {
                    Text(
                        text = "Motivo da resolução — $it",
                        fontSize = 13.sp,
                        color = SyncoWatchColors.TextoSecundario
                    )
                }

                alerta.notificadoEm?.let {
                    Text("Envio de notificação registado em $it", fontSize = 13.sp)
                }
                alerta.localizacaoAutorizada?.takeIf { it.isNotBlank() }?.let {
                    Text("Localização partilhada — $it", fontSize = 13.sp)
                }

                if (alerta.estado == PatientAlertStatus.ATIVO && alerta.respostaPaciente == null) {
                    when {
                        aResponder -> Text("A registar a sua resposta…", fontSize = 13.sp)
                        onResponder != null -> {
                            OutlinedButton(
                                onClick = { onResponder(alerta.id, PatientAlertResponse.ESTOU_BEM) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Estou bem") }
                            Button(
                                onClick = {
                                    onResponder(alerta.id, PatientAlertResponse.PRECISO_DE_AJUDA)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = cor)
                            ) { Text("Preciso de ajuda") }
                        }
                    }
                }
            }

            TextButton(onClick = onExpandir) {
                Text(
                    text = if (expandido) "Ocultar detalhes" else "Ver detalhes",
                    color = SyncoWatchColors.AzulPetroleo
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PatientAlertsPreview() {
    SyncoWatchTheme {
        PatientAlerts(
            alertas = listOf(
                PatientAlert(
                    id = 1,
                    tipo = PatientAlertType.RISCO_SINCOPE,
                    nivel = 2,
                    dataHora = "15/12/2026 · 09:20",
                    descricao = "Alteração fisiológica detetada pelo relógio.",
                    estado = PatientAlertStatus.ATIVO
                ),
                PatientAlert(
                    id = 2,
                    tipo = PatientAlertType.SOS,
                    nivel = 3,
                    dataHora = "14/12/2026 · 16:40",
                    descricao = "Pedido de ajuda registado pelo sistema.",
                    estado = PatientAlertStatus.RESOLVIDO
                )
            ),
            temCuidadorAtivo = false,
            alertaInicialId = 1,
            onResponder = { _, _ -> }

        )
    }
}
