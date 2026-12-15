package com.syncowatch.app.ui.patient

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.syncowatch.app.ui.SyncoWatchColors
import com.syncowatch.app.ui.theme.SyncoWatchTheme

// VideoConsultationStatus é partilhado com PatientVideoConsultations.kt.
data class Appointment(
    val id: Long,
    val data: String,
    val hora: String,
    val medico: String,
    val especialidade: String,
    val modalidade: String,
    val local: String,
    val estado: VideoConsultationStatus,
    val duracaoMinutos: Int? = null,
    val motivo: String? = null,
    val entradaAutorizada: Boolean = false
) {
    internal val eVideoconsulta: Boolean
        get() = when (modalidade.trim().lowercase()) {
            "video", "videoconsulta", "videochamada" -> true
            else -> false
        }

    internal val modalidadeApresentada: String
        get() = when {
            eVideoconsulta -> "Videoconsulta"
            modalidade.equals("presencial", ignoreCase = true) -> "Presencial"
            else -> modalidade
        }
}

private enum class AppointmentFilter(val texto: String) {
    TODOS("Todos"),
    PROXIMOS("Próximos"),
    ANTERIORES("Anteriores")
}

@Composable
fun PatientAppointments(onVoltar: () -> Unit) {
    PatientAppointments(onVoltar = onVoltar, consultas = emptyList())
}

@Composable
fun PatientAppointments(
    onVoltar: () -> Unit,
    consultas: List<Appointment>,
    emCarregamento: Boolean = false,
    mensagemErro: String? = null,
    onTentarNovamente: (() -> Unit)? = null,
    onAbrirVideoconsulta: ((Long) -> Unit)? = null
) {
    var filtro by rememberSaveable { mutableStateOf(AppointmentFilter.TODOS) }
    var consultaSelecionadaId by rememberSaveable { mutableStateOf<Long?>(null) }
    val consultaSelecionada = consultas.find { it.id == consultaSelecionadaId }

    BackHandler(enabled = consultaSelecionada != null) { consultaSelecionadaId = null }

    if (consultaSelecionada != null) {
        AppointmentDetails(
            consulta = consultaSelecionada,
            onVoltar = { consultaSelecionadaId = null },
            onAbrirVideoconsulta = onAbrirVideoconsulta
        )
        return
    }

    val consultasFiltradas = when (filtro) {
        AppointmentFilter.TODOS -> consultas
        AppointmentFilter.PROXIMOS -> consultas.filter {
            it.estado == VideoConsultationStatus.AGENDADA
        }
        AppointmentFilter.ANTERIORES -> consultas.filter {
            it.estado == VideoConsultationStatus.REALIZADA ||
                    it.estado == VideoConsultationStatus.CANCELADA
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(SyncoWatchColors.Fundo),
        contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AppointmentBackButton("‹ Voltar", onVoltar)
            Text(
                text = "Agendamentos",
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                color = SyncoWatchColors.AzulPetroleo
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Consulte as suas próximas consultas e o histórico de agendamentos.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = SyncoWatchColors.TextoSecundario
            )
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
                    Text("A carregar agendamentos…", color = SyncoWatchColors.TextoSecundario)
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

        if (consultas.isNotEmpty()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppointmentFilter.values().forEach { opcao ->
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

        if (consultasFiltradas.isEmpty() && !emCarregamento && mensagemErro.isNullOrBlank()) {
            item {
                val texto = when (filtro) {
                    AppointmentFilter.TODOS -> "Ainda não há agendamentos para apresentar."
                    AppointmentFilter.PROXIMOS -> "Não tem consultas agendadas."
                    AppointmentFilter.ANTERIORES -> "Não tem consultas realizadas ou canceladas."
                }
                Text(texto, color = SyncoWatchColors.TextoSecundario, fontSize = 14.sp)
            }
        }

        items(consultasFiltradas, key = { it.id }) { consulta ->
            AppointmentCard(consulta, onClick = { consultaSelecionadaId = consulta.id })
        }
    }
}

@Composable
private fun AppointmentCard(consulta: Appointment, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SyncoWatchColors.Branco),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "${consulta.data} · ${consulta.hora}",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = SyncoWatchColors.AzulPetroleo
            )
            Text(consulta.medico, fontWeight = FontWeight.SemiBold, color = SyncoWatchColors.TextoPrincipal)
            if (consulta.especialidade.isNotBlank()) {
                Text(consulta.especialidade, fontSize = 13.sp, color = SyncoWatchColors.TextoSecundario)
            }
            HorizontalDivider(color = SyncoWatchColors.AzulClaro)
            Text(
                text = consulta.modalidadeApresentada,
                fontSize = 13.sp,
                color = SyncoWatchColors.TextoPrincipal
            )
            Text(
                text = consulta.estado.textoAgendamento,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = when (consulta.estado) {
                    VideoConsultationStatus.AGENDADA -> SyncoWatchColors.VerdeSucesso
                    VideoConsultationStatus.REALIZADA -> SyncoWatchColors.TextoSecundario
                    VideoConsultationStatus.CANCELADA -> MaterialTheme.colorScheme.error
                }
            )
            Text("Ver detalhes ›", fontSize = 13.sp, color = SyncoWatchColors.AzulPetroleo)
        }
    }
}

@Composable
private fun AppointmentDetails(
    consulta: Appointment,
    onVoltar: () -> Unit,
    onAbrirVideoconsulta: ((Long) -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AppointmentBackButton("‹ Voltar aos agendamentos", onVoltar)
        Text(
            text = "Detalhes do agendamento",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SyncoWatchColors.Branco)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppointmentDetail("Estado", consulta.estado.textoAgendamento)
                AppointmentDetail("Data", consulta.data)
                AppointmentDetail("Hora", consulta.hora)
                AppointmentDetail("Médico", consulta.medico)
                AppointmentDetail("Especialidade", consulta.especialidade)
                AppointmentDetail("Modalidade", consulta.modalidadeApresentada)
                AppointmentDetail("Local", consulta.local)
                consulta.duracaoMinutos?.let { AppointmentDetail("Duração prevista", "$it min") }
                consulta.motivo?.let { AppointmentDetail("Motivo", it) }
            }
        }

        if (consulta.eVideoconsulta && consulta.estado == VideoConsultationStatus.AGENDADA) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = SyncoWatchColors.AzulClaro
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Videoconsulta",
                        fontWeight = FontWeight.Bold,
                        color = SyncoWatchColors.AzulPetroleo
                    )
                    Text(
                        text = if (consulta.entradaAutorizada) {
                            "O médico autorizou a entrada. Consulte o acesso à sessão na área Videoconsultas."
                        } else {
                            "O acesso pelo Google Meet fica disponível quando o médico autorizar a entrada."
                        },
                        fontSize = 14.sp,
                        color = SyncoWatchColors.TextoPrincipal
                    )
                    if (onAbrirVideoconsulta != null) {
                        TextButton(onClick = { onAbrirVideoconsulta(consulta.id) }) {
                            Text("Ver na área Videoconsultas", color = SyncoWatchColors.AzulPetroleo)
                        }
                    }
                }
            }
        }
    }
}

private val VideoConsultationStatus.textoAgendamento: String
    get() = when (this) {
        VideoConsultationStatus.AGENDADA -> "Agendada"
        VideoConsultationStatus.REALIZADA -> "Realizada"
        VideoConsultationStatus.CANCELADA -> "Cancelada"
    }

@Composable
private fun AppointmentBackButton(texto: String, onVoltar: () -> Unit) {
    TextButton(onClick = onVoltar) { Text(texto, color = SyncoWatchColors.AzulPetroleo) }
}

@Composable
private fun AppointmentDetail(titulo: String, valor: String) {
    if (valor.isNotBlank()) {
        Column {
            Text(titulo, fontSize = 12.sp, color = SyncoWatchColors.TextoSecundario)
            Text(valor, fontWeight = FontWeight.Medium, color = SyncoWatchColors.TextoPrincipal)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PatientAppointmentsPreview() {
    SyncoWatchTheme {
        PatientAppointments(
            onVoltar = {},
            consultas = listOf(
                Appointment(
                    id = 1,
                    data = "18/12/2026",
                    hora = "10:30",
                    medico = "Médico responsável",
                    especialidade = "Cardiologia",
                    modalidade = "Videoconsulta",
                    local = "Online",
                    estado = VideoConsultationStatus.AGENDADA,
                    duracaoMinutos = 30,
                    motivo = "Consulta de acompanhamento"
                ),
                Appointment(
                    id = 2,
                    data = "04/12/2026",
                    hora = "15:00",
                    medico = "Médico responsável",
                    especialidade = "Cardiologia",
                    modalidade = "Presencial",
                    local = "Unidade de saúde",
                    estado = VideoConsultationStatus.REALIZADA
                )
            ),
            onAbrirVideoconsulta = {}
        )
    }
}
