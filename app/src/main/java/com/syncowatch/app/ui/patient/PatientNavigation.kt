
package com.syncowatch.app.ui.patient

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.syncowatch.app.ble.SyncoWatchBleManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Handler
import android.os.Looper
import com.syncowatch.app.ble.SyncoDorsalBleManager
import com.syncowatch.app.ble.SyncoDorsalPacket
import com.syncowatch.app.ble.SyncoWatchEvento
import com.syncowatch.app.data.BleLocalRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import com.syncowatch.app.ui.SyncoWatchColors


@Composable
fun PatientNavigation(
    onTerminarSessao: () -> Unit
) {

    var separadorAtual by rememberSaveable {
        mutableIntStateOf(0)
    }

    // Permite regressar à página principal dos separadores
    // Médico e Mais ao clicar novamente no separador ativo.

    var reiniciarSeparador by rememberSaveable {
        mutableIntStateOf(0)
    }

    val separadores = listOf(
        "Início",
        "Histórico",
        "Alertas",
        "Médico",
        "Mais"
    )

    val icones = listOf(
        "⌂",
        "▥",
        "♧",
        "✚",
        "☰"
    )

    val context = LocalContext.current
    val localRepository = remember(context.applicationContext) {
        BleLocalRepository.get(context.applicationContext)
    }

    var estadoRelogio by remember {
        mutableStateOf("Sem ligação")
    }

    var numeroMedicoes by remember {
        mutableIntStateOf(0)
    }

    var numeroEventos by remember {
        mutableIntStateOf(0)
    }
    var ultimaMedicao by remember {
        mutableStateOf<MedicaoRelogio?>(null)
    }
    val medicoesDaSessao = remember {
        mutableStateListOf<PatientHistoryReading>()
    }
    val handlerPrincipal = remember { Handler(Looper.getMainLooper()) }
    // Alertas e eventos recebidos do relógio

    val alertasBle = remember {
        mutableStateListOf<PatientAlert>()
    }

    val eventosBle = remember {
        mutableStateListOf<String>()
    }
    // Reconstruir e apresentar os eventos guardados, com as mesmas regras dos eventos ao vivo.
    fun apresentarEvento(evento: SyncoWatchEvento, contabilizar: Boolean) {
        if (contabilizar) numeroEventos++
        val tipo = evento.tipo
        val nivel = evento.nivelAlerta
        val dataHora = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
            .format(Date(evento.recebidoEm))
        val descricao = when (tipo) {
            1 -> "Alteração do nível de alerta para $nivel"
            2 -> "Estou bem — botão do relógio"
            3 -> "Sinto-me mal — botão do relógio"
            4 -> "Fim automático do alerta"
            5 -> "Possível queda"
            6 -> "SOS manual" // Só se o firmware enviar este código, ainda a confirmar.
            else -> "Evento desconhecido ($tipo)"
        }
        eventosBle.add(0, "$dataHora · $descricao")
        if (eventosBle.size > 30) eventosBle.removeAt(eventosBle.lastIndex)
        val indiceAberto = alertasBle.indexOfFirst {
            it.estado == PatientAlertStatus.ATIVO || it.estado == PatientAlertStatus.CONFIRMADO
        }
        when (tipo) {
            1 -> if (nivel in 1..3) {
                if (indiceAberto >= 0) {
                    val anterior = alertasBle[indiceAberto]
                    alertasBle[indiceAberto] = anterior.copy(nivel = nivel, estado = PatientAlertStatus.ATIVO)
                } else {
                    alertasBle.add(0, PatientAlert(
                        id = (alertasBle.maxOfOrNull { it.id } ?: 0L) + 1L,
                        tipo = PatientAlertType.RISCO_SINCOPE,
                        nivel = nivel, dataHora = dataHora,
                        descricao = "Alerta gerado pelo relógio.", estado = PatientAlertStatus.ATIVO
                    ))
                }
            }
            2 -> if (indiceAberto >= 0) {
                val anterior = alertasBle[indiceAberto]
                alertasBle[indiceAberto] = anterior.copy(
                    estado = PatientAlertStatus.CONFIRMADO,
                    respostaPaciente = PatientAlertResponse.ESTOU_BEM
                )
            }
            3 -> if (indiceAberto >= 0) {
                val anterior = alertasBle[indiceAberto]
                alertasBle[indiceAberto] = anterior.copy(
                    respostaPaciente = PatientAlertResponse.PRECISO_DE_AJUDA
                )
            }
            4 -> if (indiceAberto >= 0) {
                val anterior = alertasBle[indiceAberto]
                alertasBle[indiceAberto] = anterior.copy(
                    estado = PatientAlertStatus.RESOLVIDO,
                    motivoResolucao = "Fim automático comunicado pelo relógio."
                )
            }
            5, 6 -> alertasBle.add(0, PatientAlert(
                id = (alertasBle.maxOfOrNull { it.id } ?: 0L) + 1L,
                tipo = if (tipo == 5) PatientAlertType.QUEDA else PatientAlertType.SOS,
                nivel = nivel.coerceIn(0, 3), dataHora = dataHora,
                descricao = if (tipo == 5) "Possível queda reportada pelo relógio." else "SOS manual reportado pelo relógio.",
                estado = PatientAlertStatus.ATIVO
            ))
        }
    }

    // Carrega do Room ao abrir a área do paciente. Sem valores fictícios.
    LaunchedEffect(localRepository) {
        localRepository.load { records ->
            medicoesDaSessao.clear()
            alertasBle.clear()
            eventosBle.clear()
            records.forEach { record ->
                when (record.kind) {
                    "WATCH_MEASUREMENT" -> medicoesDaSessao.add(PatientHistoryReading(
                        recebidoEmMs = record.receivedAtMs,
                        fc = record.heartRate?.takeIf { record.validSignal == true }?.toFloat(),
                        spo2 = record.spo2?.takeIf { record.validSignal == true }?.toFloat(),
                        rmssd = record.rmssd?.takeIf { record.validSignal == true }?.toFloat()
                    ))
                    "WATCH_EVENT" -> apresentarEvento(SyncoWatchEvento(
                        sequencia = record.sequence,
                        tipo = record.eventType ?: 0,
                        nivelAlerta = record.alertLevel ?: 0,
                        fcBpm = record.heartRate,
                        spo2 = record.spo2,
                        postura = record.posture,
                        timestampRelogioMs = record.deviceTimestampMs,
                        recebidoEm = record.receivedAtMs
                    ), contabilizar = false)
                }
            }
        }
    }
    val bleManager = remember(context.applicationContext) {
        SyncoWatchBleManager(
            context = context.applicationContext,
            onEstado = { estado ->
                estadoRelogio = estado
            },
            onMedicao = { raw ->
                SyncoWatchBleManager.interpretarMedicao(raw)?.let { medicao ->
                    localRepository.saveWatchMeasurement(medicao, raw)
                }
            },
            onMedicaoInterpretada = { medicao ->
                numeroMedicoes++

                val leitura = MedicaoRelogio(
                    fc = medicao.fcBpm.takeIf { medicao.sinalValido },
                    spo2 = medicao.spo2.takeIf { medicao.sinalValido },
                    rmssd = medicao.rmssdMs.takeIf { medicao.sinalValido },
                    sqi = medicao.sqi,
                    postura = medicao.postura.takeIf { medicao.dorsalConectado }
                )

                ultimaMedicao = leitura

                medicoesDaSessao.add(
                    PatientHistoryReading(
                        recebidoEmMs = System.currentTimeMillis(),
                        fc = leitura.fc?.toFloat(),
                        spo2 = leitura.spo2?.toFloat(),
                        rmssd = leitura.rmssd?.toFloat()
                    )
                )

            },
            onEvento = { raw ->
                SyncoWatchBleManager.interpretarEvento(raw)?.let { evento ->
                    localRepository.saveWatchEvent(evento, raw)
                    handlerPrincipal.post { apresentarEvento(evento, contabilizar = true) }
                }
            }
        )
    }
    // ESTADO DO MÓDULO DORSAL

    var estadoDorsal by remember {
        mutableStateOf("Sem ligação")
    }

    var numeroPacotesDorsal by remember {
        mutableIntStateOf(0)
    }

    var ultimoPacoteDorsal by remember {
        mutableStateOf<SyncoDorsalPacket?>(null)
    }

// GESTOR BLUETOOTH DO DORSAL

    val dorsalManager = remember(context.applicationContext) {
        SyncoDorsalBleManager(
            context = context.applicationContext,
            onEstado = { estado ->
                estadoDorsal = estado
            },
            onPacote = { pacote ->
                numeroPacotesDorsal++
                ultimoPacoteDorsal = pacote
                localRepository.saveDorsal(pacote)
            }
        )
    }

// A ligação mantém-se entre os separadores.
// É libertada quando a área do paciente é destruída.
    DisposableEffect(bleManager, dorsalManager) {
        onDispose {
            bleManager.desligar()
            dorsalManager.desligar()
        }
    }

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

                                // Ao clicar novamente em Médico ou Mais,
                                // regressa à página principal do separador.

                                if (indice == 3 || indice == 4) {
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
                                fontSize = 10.sp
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

                // INÍCIO

                0 -> PatientDashboard(
                    estadoRelogio = estadoRelogio,
                    medicao = ultimaMedicao,
                    estadoDorsal = estadoDorsal,
                    posturaDorsal = ultimoPacoteDorsal?.postura,
                    ultimoAlerta = alertasBle.firstOrNull()
                )

                1 -> PatientHistory(
                    estado = PatientHistoryState.Disponivel(
                        PatientHistoryData(
                            medicoes = medicoesDaSessao.toList()
                        )
                    ),
                    historicoDaSessao = false
                )

                // ALERTAS

                2 -> PatientAlerts(
                    alertas = alertasBle,
                    eventosRelogio = eventosBle
                )
                // MÉDICO

                3 -> {

                    key(reiniciarSeparador) {

                        PatientDoctor()
                    }
                }

                // MAIS

                4 -> {

                    key(reiniciarSeparador) {


                        PatientMore(
                            onTerminarSessao = {
                                bleManager.desligar()
                                dorsalManager.desligar()
                                onTerminarSessao()
                            },
                            bleManager = bleManager,
                            estadoRelogio = estadoRelogio,
                            numeroMedicoes = numeroMedicoes,
                            numeroEventos = numeroEventos,
                            dorsalManager = dorsalManager,
                            estadoDorsal = estadoDorsal,
                            numeroPacotesDorsal = numeroPacotesDorsal,
                            ultimoPacoteDorsal = ultimoPacoteDorsal
                        )
                    }
                }
            }
        }
    }
}
