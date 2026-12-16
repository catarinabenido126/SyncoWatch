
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

    val handlerPrincipal = remember {
        Handler(Looper.getMainLooper())
    }
    // Alertas e eventos recebidos do relógio

    val alertasBle = remember {
        mutableStateListOf<PatientAlert>()
    }

    val eventosBle = remember {
        mutableStateListOf<String>()
    }
    val bleManager = remember(context.applicationContext) {
        SyncoWatchBleManager(
            context = context.applicationContext,
            onEstado = { estado ->
                estadoRelogio = estado
            },
            onMedicao = { pacote ->
                handlerPrincipal.post {
                    numeroMedicoes++

                    if (pacote.size == 14) {

                        fun u8(i: Int) = pacote[i].toInt() and 0xFF

                        val rmssd = u8(4) or (u8(5) shl 8)

                        ultimaMedicao = MedicaoRelogio(
                            fc = u8(2).takeUnless { it == 255 },
                            spo2 = u8(3).takeUnless { it == 255 },
                            rmssd = rmssd.takeUnless { it == 65535 },
                            sqi = u8(6).takeUnless { it == 255 },
                            postura = u8(7).takeUnless { it == 255 }
                        )
                    }
                }
            },
            onEvento = { pacote ->
                handlerPrincipal.post {
                    numeroEventos++

                    if (pacote.size == 12) {

                        fun u8(i: Int) = pacote[i].toInt() and 0xFF

                        val tipo = u8(2)
                        val nivel = u8(3)

                        val dataHora = SimpleDateFormat(
                            "dd/MM/yyyy HH:mm:ss",
                            Locale.getDefault()
                        ).format(Date())

                        val descricao = when (tipo) {
                            1 -> "Alteração do nível de alerta para $nivel"
                            2 -> "Estou bem — botão do relógio"
                            3 -> "Sinto-me mal — botão do relógio"
                            4 -> "Fim automático do alerta"
                            5 -> "Possível queda"
                            else -> "Evento desconhecido ($tipo)"
                        }

                        // Registar o evento recebido
                        eventosBle.add(0, "$dataHora · $descricao")

                        if (eventosBle.size > 30) {
                            eventosBle.removeAt(eventosBle.lastIndex)
                        }

                        val indiceAberto = alertasBle.indexOfFirst {
                            it.estado == PatientAlertStatus.ATIVO ||
                                    it.estado == PatientAlertStatus.CONFIRMADO
                        }

                        when (tipo) {

                            // Mudança do nível de alerta
                            1 -> if (nivel in 1..3) {
                                if (indiceAberto >= 0) {
                                    val anterior = alertasBle[indiceAberto]

                                    alertasBle[indiceAberto] = anterior.copy(
                                        nivel = nivel,
                                        estado = PatientAlertStatus.ATIVO
                                    )
                                } else {
                                    alertasBle.add(
                                        0,
                                        PatientAlert(
                                            id = (alertasBle.maxOfOrNull { it.id } ?: 0L) + 1L,
                                            tipo = PatientAlertType.RISCO_SINCOPE,
                                            nivel = nivel,
                                            dataHora = dataHora,
                                            descricao = "Alerta gerado pelo relógio.",
                                            estado = PatientAlertStatus.ATIVO
                                        )
                                    )
                                }
                            }

                            // Estou bem
                            2 -> if (indiceAberto >= 0) {
                                val anterior = alertasBle[indiceAberto]

                                alertasBle[indiceAberto] = anterior.copy(
                                    estado = PatientAlertStatus.CONFIRMADO,
                                    respostaPaciente = PatientAlertResponse.ESTOU_BEM
                                )
                            }

                            // Sinto-me mal
                            3 -> if (indiceAberto >= 0) {
                                val anterior = alertasBle[indiceAberto]

                                alertasBle[indiceAberto] = anterior.copy(
                                    respostaPaciente = PatientAlertResponse.PRECISO_DE_AJUDA
                                )
                            }

                            // Fim automático
                            4 -> if (indiceAberto >= 0) {
                                val anterior = alertasBle[indiceAberto]

                                alertasBle[indiceAberto] = anterior.copy(
                                    estado = PatientAlertStatus.RESOLVIDO,
                                    motivoResolucao = "Fim automático comunicado pelo relógio."
                                )
                            }

                            // Possível queda
                            5 -> {
                                alertasBle.add(
                                    0,
                                    PatientAlert(
                                        id = (alertasBle.maxOfOrNull { it.id } ?: 0L) + 1L,
                                        tipo = PatientAlertType.QUEDA,
                                        nivel = nivel.coerceIn(0, 3),
                                        dataHora = dataHora,
                                        descricao = "Possível queda reportada pelo relógio.",
                                        estado = PatientAlertStatus.ATIVO
                                    )
                                )
                            }
                        }
                    }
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
                    medicao = ultimaMedicao
                )

                // HISTÓRICO

                1 -> PatientHistory()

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
