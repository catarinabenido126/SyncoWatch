
package com.syncowatch.app.ui.caregiver

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.syncowatch.app.ui.SyncoWatchColors
import com.syncowatch.app.ui.login.ChangePasswordScreen
import com.syncowatch.app.ui.patient.PatientSettings


// =====================================================
// NAVEGAÇÃO PRINCIPAL DO CUIDADOR
// =====================================================

@Composable
fun CaregiverNavigation(
    onTerminarSessao: () -> Unit,
    pacientes: List<CaregiverPatientSummary> = emptyList(),
    monitorizacaoPorPaciente: Map<Int, CaregiverMonitoringData> = emptyMap(),
    historicoPorPaciente: Map<Int, CaregiverHistoryState> = emptyMap(),
    onAtualizarMonitorizacao: ((Int) -> Unit)? = null,
    onPeriodoHistoricoAlterado: ((Int, String) -> Unit)? = null,
    onAtualizarHistorico: ((Int) -> Unit)? = null
) {

    var separadorAtual by rememberSaveable {
        mutableIntStateOf(0)
    }

    // Permite regressar à página principal de Mais
    // ao clicar novamente no separador ativo.

    var reiniciarSeparador by rememberSaveable {
        mutableIntStateOf(0)
    }

    val separadores = listOf(
        "Alertas",
        "Monitorização",
        "Histórico",
        "Pacientes",
        "Mais"
    )

    val icones = listOf(
        "!",
        "♥",
        "▥",
        "♧",
        "☰"
    )

    // O paciente escolhido é partilhado pelos separadores de monitorização e histórico.
    var pacienteMonitorizadoId by rememberSaveable { mutableStateOf<Int?>(null) }
    val pacienteMonitorizado = pacientes.firstOrNull { it.idPaciente == pacienteMonitorizadoId }
        ?: pacientes.singleOrNull()


    Scaffold(
        containerColor = SyncoWatchColors.Fundo,

        bottomBar = {

            NavigationBar(
                containerColor = SyncoWatchColors.Branco
            ) {

                separadores.forEachIndexed { indice, nome ->

                    NavigationBarItem(
                        selected = separadorAtual == indice,

                        onClick = {

                            if (separadorAtual == indice) {

                                // Ao clicar novamente em Mais,
                                // regressa ao menu principal.

                                if (indice == 4) {
                                    reiniciarSeparador++
                                }

                            } else {

                                // Navegação normal entre separadores.

                                separadorAtual = indice
                            }
                        },

                        icon = {
                            Text(
                                text = icones[indice],
                                fontSize = 23.sp
                            )
                        },

                        label = {
                            Text(
                                text = nome,
                                fontSize = 9.sp
                            )
                        },

                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SyncoWatchColors.AzulPetroleo,
                            selectedTextColor = SyncoWatchColors.AzulPetroleo,
                            indicatorColor = SyncoWatchColors.AzulClaro,
                            unselectedIconColor = SyncoWatchColors.TextoSecundario,
                            unselectedTextColor = SyncoWatchColors.TextoSecundario
                        )
                    )
                }
            }
        }

    ) { paddingValues ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {

            when (separadorAtual) {

                // ALERTAS

                0 -> CaregiverAlerts()

                // MONITORIZAÇÃO DO PACIENTE ASSOCIADO
                1 -> CaregiverPatientAccess(
                    titulo = "Monitorização",
                    pacientes = pacientes,
                    pacienteSelecionadoId = pacienteMonitorizado?.idPaciente,
                    onSelecionarPaciente = { pacienteMonitorizadoId = it }
                ) { paciente ->
                    CaregiverMonitoring(
                        paciente = paciente,
                        dados = monitorizacaoPorPaciente[paciente.idPaciente] ?: CaregiverMonitoringData(),
                        onAtualizar = onAtualizarMonitorizacao?.let { acao -> { acao(paciente.idPaciente) } },
                        onVoltar = { separadorAtual = 3 }
                    )
                }

                // HISTÓRICO DE MEDIÇÕES DO PACIENTE ASSOCIADO
                2 -> CaregiverPatientAccess(
                    titulo = "Histórico",
                    pacientes = pacientes,
                    pacienteSelecionadoId = pacienteMonitorizado?.idPaciente,
                    onSelecionarPaciente = { pacienteMonitorizadoId = it }
                ) { paciente ->
                    CaregiverHistory(
                        paciente = paciente,
                        estado = historicoPorPaciente[paciente.idPaciente] ?: CaregiverHistoryState.SemDados,
                        onPeriodoAlterado = { periodo -> onPeriodoHistoricoAlterado?.invoke(paciente.idPaciente, periodo) },
                        onTentarNovamente = onAtualizarHistorico?.let { acao -> { acao(paciente.idPaciente) } },
                        onVoltar = { separadorAtual = 3 }
                    )
                }

                // PACIENTES
                3 -> CaregiverPatients(
                    pacientes = pacientes,
                    monitorizacaoPorPaciente = monitorizacaoPorPaciente,
                    historicoPorPaciente = historicoPorPaciente,
                    onAtualizarMonitorizacao = onAtualizarMonitorizacao,
                    onPeriodoHistoricoAlterado = onPeriodoHistoricoAlterado,
                    onAtualizarHistorico = onAtualizarHistorico
                )

                // MAIS

                4 -> {

                    key(reiniciarSeparador) {

                        CaregiverMore(
                            onTerminarSessao = onTerminarSessao
                        )
                    }
                }
            }
        }
    }
}


// Só permite escolher pacientes recebidos do backend; nunca cria pacientes fictícios.
@Composable
private fun CaregiverPatientAccess(
    titulo: String,
    pacientes: List<CaregiverPatientSummary>,
    pacienteSelecionadoId: Int?,
    onSelecionarPaciente: (Int) -> Unit,
    conteudo: @Composable (CaregiverPatientSummary) -> Unit
) {
    if (pacientes.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().background(SyncoWatchColors.Fundo)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(titulo, fontSize = 25.sp, fontWeight = FontWeight.Bold,
                color = SyncoWatchColors.AzulPetroleo)
            Spacer(Modifier.height(16.dp))
            Text("Ainda não existem pacientes associados disponíveis nesta sessão.",
                color = SyncoWatchColors.TextoSecundario)
            Spacer(Modifier.height(8.dp))
            Text("As medições serão apresentadas após carregar as associações reais pela API.",
                color = SyncoWatchColors.TextoSecundario)
        }
        return
    }

    val paciente = pacientes.firstOrNull { it.idPaciente == pacienteSelecionadoId }
        ?: pacientes.first()
    Column(modifier = Modifier.fillMaxSize()) {
        if (pacientes.size > 1) {
            var menuAberto by remember { mutableStateOf(false) }
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                OutlinedButton(onClick = { menuAberto = true }) {
                    Text("Paciente: ${paciente.nome}")
                }
                DropdownMenu(expanded = menuAberto, onDismissRequest = { menuAberto = false }) {
                    pacientes.forEach { opcao ->
                        DropdownMenuItem(
                            text = { Text(opcao.nome) },
                            onClick = {
                                onSelecionarPaciente(opcao.idPaciente)
                                menuAberto = false
                            }
                        )
                    }
                }
            }
        }
        Box(modifier = Modifier.weight(1f)) { conteudo(paciente) }
    }
}

// =====================================================
// MENU MAIS DO CUIDADOR
// =====================================================

@Composable
private fun CaregiverMore(
    onTerminarSessao: () -> Unit
) {

    var ecraAtual by rememberSaveable {
        mutableStateOf("principal")
    }

    when (ecraAtual) {

        // PÁGINA PRINCIPAL

        "principal" -> {

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SyncoWatchColors.Fundo)
                    .padding(horizontal = 20.dp)
            ) {

                Spacer(Modifier.height(30.dp))

                Text(
                    text = "Mais",
                    fontSize = 29.sp,
                    fontWeight = FontWeight.Bold,
                    color = SyncoWatchColors.AzulPetroleo
                )

                Spacer(Modifier.height(25.dp))

                CaregiverMenuButton(
                    texto = "O meu perfil",
                    onClick = {
                        ecraAtual = "perfil"
                    }
                )

                Spacer(Modifier.height(12.dp))

                CaregiverMenuButton(
                    texto = "Alterar palavra-passe",
                    onClick = {
                        ecraAtual = "password"
                    }
                )

                Spacer(Modifier.height(12.dp))

                CaregiverMenuButton(
                    texto = "Definições",
                    onClick = {
                        ecraAtual = "definicoes"
                    }
                )

                Spacer(Modifier.height(30.dp))

                OutlinedButton(
                    onClick = onTerminarSessao,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = SyncoWatchColors.VermelhoSOS
                    )
                ) {

                    Text(
                        text = "Terminar sessão",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // PERFIL DO CUIDADOR

        "perfil" -> {

            CaregiverProfile(
                onVoltar = {
                    ecraAtual = "principal"
                }
            )
        }

        // ALTERAR PALAVRA-PASSE

        "password" -> {

            ChangePasswordScreen(
                primeiroAcesso = false,
                onGuardar = {},
                onVoltar = {
                    ecraAtual = "principal"
                }
            )
        }

        // DEFINIÇÕES DO CUIDADOR

        "definicoes" -> {

            PatientSettings(
                onVoltar = {
                    ecraAtual = "principal"
                },
                tipoUtilizador = "cuidador"
            )
        }
    }
}


// =====================================================
// BOTÃO DO MENU MAIS
// =====================================================

@Composable
private fun CaregiverMenuButton(
    texto: String,
    onClick: () -> Unit
) {

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = SyncoWatchColors.Branco
        )
    ) {

        Text(
            text = "$texto  ›",
            modifier = Modifier.padding(20.dp),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = SyncoWatchColors.AzulPetroleo
        )
    }
}
