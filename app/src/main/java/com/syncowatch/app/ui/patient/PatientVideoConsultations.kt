
package com.syncowatch.app.ui.patient

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.syncowatch.app.ui.SyncoWatchColors
import com.syncowatch.app.ui.theme.SyncoWatchTheme

// =====================================================
// MODELO DE VIDEOCONSULTA
// =====================================================

enum class VideoConsultationStatus(val texto: String) {
    AGENDADA("Agendada"),
    REALIZADA("Realizada"),
    CANCELADA("Cancelada")
}

data class VideoConsultation(
    val id: Long,
    val data: String,
    val hora: String,
    val duracaoMinutos: Int,
    val medico: String,
    val especialidade: String,
    val motivo: String,
    val estado: VideoConsultationStatus,
    val entradaAutorizada: Boolean = false,
    val linkMeet: String? = null
)

// =====================================================
// ECRÃ — VIDEOCONSULTAS
// =====================================================

@Composable
fun PatientVideoConsultations(
    onVoltar: () -> Unit,
    videoconsultas: List<VideoConsultation> = emptyList(),
    emCarregamento: Boolean = false,
    mensagemErro: String? = null,
    onAtualizar: (() -> Unit)? = null
) {

    val consultasOrdenadas = videoconsultas.sortedWith(
        compareBy(
            { it.estado != VideoConsultationStatus.AGENDADA },
            { it.data },
            { it.hora }
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo)
    ) {

        // =============================================
        // CABEÇALHO
        // =============================================

        TextButton(
            onClick = onVoltar,
            modifier = Modifier.padding(
                start = 12.dp,
                top = 12.dp
            )
        ) {
            Text(
                text = "‹ Voltar",
                color = SyncoWatchColors.AzulPetroleo
            )
        }

        Text(
            text = "Videoconsultas",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Consulte as suas consultas online e aceda à reunião quando o médico autorizar.",
            fontSize = 14.sp,
            color = SyncoWatchColors.TextoSecundario,
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(Modifier.height(20.dp))

        // =============================================
        // ATUALIZAÇÃO DO ESTADO
        // =============================================

        if (onAtualizar != null) {

            TextButton(
                onClick = onAtualizar,
                enabled = !emCarregamento,
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                Text(
                    text = "Atualizar estado das consultas",
                    color = SyncoWatchColors.AzulPetroleo
                )
            }
        }

        // =============================================
        // LISTA DE VIDEOCONSULTAS
        // =============================================

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                bottom = 30.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            if (emCarregamento) {

                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = SyncoWatchColors.AzulPetroleo
                        )

                        Text(
                            text = "A carregar videoconsultas...",
                            color = SyncoWatchColors.TextoSecundario
                        )
                    }
                }
            }

            if (!mensagemErro.isNullOrBlank()) {

                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = mensagemErro,
                            modifier = Modifier.padding(14.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            if (
                consultasOrdenadas.isEmpty() &&
                !emCarregamento &&
                mensagemErro.isNullOrBlank()
            ) {

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = SyncoWatchColors.Branco
                        )
                    ) {

                        Column(
                            modifier = Modifier.padding(22.dp)
                        ) {

                            Text(
                                text = "Sem videoconsultas disponíveis",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = SyncoWatchColors.AzulPetroleo
                            )

                            Spacer(Modifier.height(8.dp))

                            Text(
                                text = "Quando o médico agendar uma videoconsulta, poderá consultar os seus dados nesta página.",
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = SyncoWatchColors.TextoSecundario
                            )
                        }
                    }
                }
            }

            items(
                items = consultasOrdenadas,
                key = { it.id }
            ) { consulta ->

                VideoConsultationCard(
                    consulta = consulta
                )
            }
        }
    }
}

// =====================================================
// CARTÃO DE VIDEOCONSULTA
// =====================================================

@Composable
private fun VideoConsultationCard(
    consulta: VideoConsultation
) {

    val context = LocalContext.current

    val linkValido = validarLinkMeet(consulta.linkMeet)

    val podeAceder =
        consulta.estado == VideoConsultationStatus.AGENDADA &&
                consulta.entradaAutorizada &&
                linkValido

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

            // TIPO DE CONSULTA

            Text(
                text = "VIDEOCONSULTA",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = SyncoWatchColors.Turquesa
            )

            Spacer(Modifier.height(12.dp))

            // DATA E HORA

            Text(
                text = "${consulta.data}  •  ${consulta.hora}",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = SyncoWatchColors.AzulPetroleo
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = "Duração prevista: ${consulta.duracaoMinutos} minutos",
                fontSize = 13.sp,
                color = SyncoWatchColors.TextoSecundario
            )

            Spacer(Modifier.height(12.dp))

            // MÉDICO

            Text(
                text = consulta.medico,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = SyncoWatchColors.TextoPrincipal
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = consulta.especialidade,
                fontSize = 13.sp,
                color = SyncoWatchColors.TextoSecundario
            )

            Spacer(Modifier.height(14.dp))

            // MOTIVO

            Text(
                text = "Motivo da consulta",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = SyncoWatchColors.AzulPetroleo
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = consulta.motivo,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = SyncoWatchColors.TextoSecundario
            )

            Spacer(Modifier.height(16.dp))

            HorizontalDivider()

            Spacer(Modifier.height(16.dp))

            // ESTADO

            Text(
                text = "Estado: ${consulta.estado.texto}",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (
                    consulta.estado == VideoConsultationStatus.AGENDADA
                ) {
                    SyncoWatchColors.VerdeSucesso
                } else {
                    SyncoWatchColors.TextoSecundario
                }
            )

            Spacer(Modifier.height(14.dp))

            // =============================================
            // BOTÃO DE ACESSO AO GOOGLE MEET
            // =============================================

            Button(
                onClick = {
                    val link = consulta.linkMeet

                    if (podeAceder && link != null) {

                        try {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(link.trim())
                            )

                            context.startActivity(intent)

                        } catch (_: ActivityNotFoundException) {

                            Toast.makeText(
                                context,
                                "Não existe uma aplicação para abrir a videoconsulta.",
                                Toast.LENGTH_LONG
                            ).show()

                        } catch (_: Exception) {

                            Toast.makeText(
                                context,
                                "Não foi possível abrir a videoconsulta.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                },
                enabled = podeAceder,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SyncoWatchColors.AzulPetroleo
                )
            ) {
                Text("Aceder à videoconsulta")
            }

            Spacer(Modifier.height(10.dp))

            // =============================================
            // INFORMAÇÃO SOBRE A AUTORIZAÇÃO
            // =============================================

            val mensagemAcesso = when {

                consulta.estado == VideoConsultationStatus.CANCELADA ->
                    "Esta videoconsulta foi cancelada. O acesso está indisponível."

                consulta.estado == VideoConsultationStatus.REALIZADA ->
                    "Esta videoconsulta já foi realizada."

                !consulta.entradaAutorizada ->
                    "Aguarde que o médico disponibilize o acesso à videoconsulta."

                !linkValido ->
                    "O link da videoconsulta ainda não está disponível ou é inválido."

                else ->
                    "Acesso disponibilizado pelo médico. A entrada na reunião está sujeita à admissão no Google Meet."
            }

            Text(
                text = mensagemAcesso,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = SyncoWatchColors.TextoSecundario
            )
        }
    }
}

// =====================================================
// VALIDAÇÃO BÁSICA DO LINK GOOGLE MEET
// =====================================================

private fun validarLinkMeet(link: String?): Boolean {

    if (link.isNullOrBlank()) return false

    return try {

        val uri = Uri.parse(link.trim())

        uri.scheme.equals("https", ignoreCase = true) &&
                uri.host.equals(
                    "meet.google.com",
                    ignoreCase = true
                )

    } catch (_: Exception) {
        false
    }
}

// =====================================================
// PREVIEW — DADOS EXCLUSIVAMENTE ILUSTRATIVOS
// =====================================================

@Preview(showBackground = true)
@Composable
fun PatientVideoConsultationsPreview() {

    SyncoWatchTheme {

        PatientVideoConsultations(
            onVoltar = {},
            videoconsultas = listOf(
                VideoConsultation(
                    id = 1,
                    data = "15/12/2026",
                    hora = "14:30",
                    duracaoMinutos = 30,
                    medico = "Dr. Exemplo",
                    especialidade = "Medicina Geral",
                    motivo = "Consulta de acompanhamento",
                    estado = VideoConsultationStatus.AGENDADA,
                    entradaAutorizada = false,
                    linkMeet = null
                )
            )
        )
    }
}
