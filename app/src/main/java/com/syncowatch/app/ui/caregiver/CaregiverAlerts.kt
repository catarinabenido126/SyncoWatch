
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

// =====================================================
// MODELOS DE ALERTAS
// =====================================================

enum class CaregiverAlertType(val titulo: String) {
    RISCO_SINCOPE("Alerta de possível síncope"),
    QUEDA("Possível queda"),
    SOS("Pedido SOS")
}

enum class CaregiverAlertStatus(val texto: String) {
    ATIVO("Ativo"),
    CONFIRMADO("Confirmado"),
    RESOLVIDO("Resolvido"),
    CANCELADO("Cancelado")
}

data class CaregiverAlert(
    val id: Long,
    val idPaciente: Int,
    val nomePaciente: String,
    val tipo: CaregiverAlertType,
    val nivel: Int,
    val dataHora: String,
    val descricao: String,
    val estado: CaregiverAlertStatus,
    val respostaPaciente: String? = null,
    val motivoResolucao: String? = null,
    val notificadoEm: String? = null,
    val localizacaoAutorizada: String? = null,
    // Recebido da API: confirmação de receção pelo cuidador; não resolve o episódio.
    val rececaoConfirmadaEm: String? = null
)

// =====================================================
// ECRÃ PRINCIPAL
// =====================================================

@Composable
fun CaregiverAlerts(
    alertas: List<CaregiverAlert> = emptyList(),
    emCarregamento: Boolean = false,
    mensagemErro: String? = null,
    onTentarNovamente: (() -> Unit)? = null,
    // Só a camada da API pode confirmar uma ação e devolver o alerta atualizado.
    onConfirmarRececao: ((Long) -> Unit)? = null,
    idAlertaAConfirmar: Long? = null
) {

    var alertaExpandidoId by rememberSaveable {
        mutableStateOf<Long?>(null)
    }

    val alertasAtivos = alertas.filter {
        it.estado == CaregiverAlertStatus.ATIVO ||
                it.estado == CaregiverAlertStatus.CONFIRMADO
    }

    val historico = alertas.filter {
        it.estado == CaregiverAlertStatus.RESOLVIDO ||
                it.estado == CaregiverAlertStatus.CANCELADO
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {

        Spacer(Modifier.height(30.dp))

        Text(
            text = "Alertas",
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Acompanhe os alertas dos pacientes associados.",
            fontSize = 14.sp,
            color = SyncoWatchColors.TextoSecundario
        )

        Spacer(Modifier.height(30.dp))

        // =================================================
        // CARREGAMENTO
        // =================================================

        if (emCarregamento) {

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = SyncoWatchColors.AzulPetroleo
                )

                Text(
                    text = "A carregar alertas...",
                    fontSize = 13.sp,
                    color = SyncoWatchColors.TextoSecundario
                )
            }

            Spacer(Modifier.height(20.dp))
        }

        // =================================================
        // ERRO
        // =================================================

        if (!mensagemErro.isNullOrBlank()) {

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {

                Column(
                    modifier = Modifier.padding(16.dp)
                ) {

                    Text(
                        text = mensagemErro,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )

                    if (onTentarNovamente != null && !emCarregamento) {

                        Spacer(Modifier.height(8.dp))

                        TextButton(onClick = onTentarNovamente) {
                            Text("Tentar novamente")
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }

        // =================================================
        // ALERTAS ATIVOS
        // =================================================

        Text(
            text = "Alertas ativos",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(14.dp))

        if (alertasAtivos.isEmpty()) {

            if (!emCarregamento && mensagemErro.isNullOrBlank()) {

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

                        Text(
                            text = "Nenhum alerta ativo",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SyncoWatchColors.AzulPetroleo
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = "Não existem alertas ativos para apresentar.",
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = SyncoWatchColors.TextoSecundario
                        )
                    }
                }
            }

        } else {

            alertasAtivos.forEach { alerta ->

                CaregiverAlertCard(
                    alerta = alerta,
                    onConfirmarRececao = onConfirmarRececao,
                    aConfirmar = idAlertaAConfirmar == alerta.id,
                    expandido = alertaExpandidoId == alerta.id,
                    onExpandir = {
                        alertaExpandidoId =
                            if (alertaExpandidoId == alerta.id) {
                                null
                            } else {
                                alerta.id
                            }
                    }
                )

                Spacer(Modifier.height(12.dp))
            }
        }

        Spacer(Modifier.height(32.dp))

        // =================================================
        // HISTÓRICO
        // =================================================

        Text(
            text = "Histórico de alertas",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(12.dp))

        HorizontalDivider(
            color = SyncoWatchColors.AzulClaro
        )

        Spacer(Modifier.height(18.dp))

        if (historico.isEmpty()) {

            if (!emCarregamento && mensagemErro.isNullOrBlank()) {

                Text(
                    text = "Sem histórico disponível.",
                    fontSize = 13.sp,
                    color = SyncoWatchColors.TextoSecundario
                )
            }

        } else {

            historico.forEach { alerta ->

                CaregiverAlertCard(
                    alerta = alerta,
                    onConfirmarRececao = onConfirmarRececao,
                    aConfirmar = idAlertaAConfirmar == alerta.id,
                    expandido = alertaExpandidoId == alerta.id,
                    onExpandir = {
                        alertaExpandidoId =
                            if (alertaExpandidoId == alerta.id) {
                                null
                            } else {
                                alerta.id
                            }
                    }
                )

                Spacer(Modifier.height(12.dp))
            }
        }

        Spacer(Modifier.height(30.dp))
    }
}

// =====================================================
// CARTÃO DE ALERTA
// =====================================================

@Composable
private fun CaregiverAlertCard(
    alerta: CaregiverAlert,
    expandido: Boolean,
    onExpandir: () -> Unit,
    onConfirmarRececao: ((Long) -> Unit)?,
    aConfirmar: Boolean
) {

    val cor = when {
        alerta.tipo == CaregiverAlertType.SOS ||
                alerta.nivel == 3 -> SyncoWatchColors.VermelhoSOS

        else -> SyncoWatchColors.LaranjaAlerta
    }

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
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Text(
                text = alerta.nomePaciente,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SyncoWatchColors.AzulPetroleo
            )

            Text(
                text = alerta.tipo.titulo,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = cor
            )

            Text(
                text = "${alerta.dataHora} · Nível ${alerta.nivel}",
                fontSize = 12.sp,
                color = SyncoWatchColors.TextoSecundario
            )

            Text(
                text = "Estado: ${alerta.estado.texto}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = SyncoWatchColors.TextoSecundario
            )

            // Confirmar receção não altera o estado nem resolve o episódio.
            // Só mostramos confirmação após resposta efetiva da API.
            if (alerta.rececaoConfirmadaEm != null) {
                Text(
                    text = "Receção confirmada em ${alerta.rececaoConfirmadaEm}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = SyncoWatchColors.AzulPetroleo
                )
            } else if (
                (alerta.estado == CaregiverAlertStatus.ATIVO ||
                        alerta.estado == CaregiverAlertStatus.CONFIRMADO) &&
                onConfirmarRececao != null
            ) {
                Button(
                    onClick = { onConfirmarRececao?.invoke(alerta.id) },
                    enabled = !aConfirmar,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SyncoWatchColors.AzulPetroleo
                    )
                ) {
                    if (aConfirmar) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = SyncoWatchColors.Branco
                        )
                    } else {
                        Text("Confirmar receção")
                    }
                }
            }

            if (expandido) {

                HorizontalDivider(
                    color = SyncoWatchColors.AzulClaro
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = alerta.descricao,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = SyncoWatchColors.TextoPrincipal
                )

                alerta.respostaPaciente
                    ?.takeIf { it.isNotBlank() }
                    ?.let {
                        Text(
                            text = "Resposta do paciente — $it",
                            fontSize = 13.sp,
                            color = SyncoWatchColors.TextoSecundario
                        )
                    }

                alerta.motivoResolucao
                    ?.takeIf { it.isNotBlank() }
                    ?.let {
                        Text(
                            text = "Motivo da resolução — $it",
                            fontSize = 13.sp,
                            color = SyncoWatchColors.TextoSecundario
                        )
                    }

                alerta.notificadoEm
                    ?.takeIf { it.isNotBlank() }
                    ?.let {
                        Text(
                            text = "Envio de notificação registado em $it",
                            fontSize = 13.sp,
                            color = SyncoWatchColors.TextoSecundario
                        )
                    }

                alerta.localizacaoAutorizada
                    ?.takeIf { it.isNotBlank() }
                    ?.let {
                        Text(
                            text = "Localização partilhada — $it",
                            fontSize = 13.sp,
                            color = SyncoWatchColors.TextoSecundario
                        )
                    }
            }

            TextButton(onClick = onExpandir) {
                Text(
                    text = if (expandido) {
                        "Ocultar detalhes"
                    } else {
                        "Ver detalhes"
                    },
                    color = SyncoWatchColors.AzulPetroleo
                )
            }
        }
    }
}
