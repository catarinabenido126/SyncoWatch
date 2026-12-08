
package com.syncowatch.app.ui.patient

import android.Manifest
import android.os.Build

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext

import com.syncowatch.app.ble.SyncoWatchBleManager
import com.syncowatch.app.ui.SyncoWatchColors


// =====================================================
// PÁGINA DOS DISPOSITIVOS
// =====================================================

@Composable
fun PatientDevices(
    onVoltar: () -> Unit
) {

    val context = LocalContext.current

    // ESTADO DO RELÓGIO

    var estadoRelogio by remember {
        mutableStateOf("Desligado")
    }

    var numeroMedicoes by remember {
        mutableIntStateOf(0)
    }

    var numeroEventos by remember {
        mutableIntStateOf(0)
    }

    // GESTOR BLUETOOTH DO RELÓGIO

    val bleManager = remember(context) {
        SyncoWatchBleManager(
            context = context,

            onEstado = { estado ->
                estadoRelogio = estado
            },

            onMedicao = { _ ->
                numeroMedicoes++
            },

            onEvento = { _ ->
                numeroEventos++
            }
        )
    }

    // PERMISSÕES NECESSÁRIAS

    val permissoesBluetooth = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )

        } else {

            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    // PEDIR PERMISSÕES AO UTILIZADOR

    val pedirPermissoes = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { resultado ->

        if (resultado.values.all { it } && bleManager.temPermissoes()) {

            bleManager.procurarRelogio()

        } else {

            estadoRelogio = "Permissão Bluetooth não concedida"
        }
    }

    // DESLIGAR QUANDO A PÁGINA É DESTRUÍDA

    DisposableEffect(bleManager) {

        onDispose {
            bleManager.desligar()
        }
    }

    val relogioLigado =
        estadoRelogio.startsWith("Relógio ligado") ||
                estadoRelogio == "SyncoWatch pronto a receber dados"

    val aLigar =
        estadoRelogio.startsWith("A procurar") ||
                estadoRelogio.startsWith("A ligar") ||
                estadoRelogio.startsWith("Relógio ligado. A configurar")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SyncoWatchColors.Fundo)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {

        Spacer(Modifier.height(20.dp))

        // VOLTAR

        TextButton(
            onClick = onVoltar
        ) {
            Text(
                text = "‹ Voltar",
                color = SyncoWatchColors.AzulPetroleo
            )
        }

        Spacer(Modifier.height(15.dp))

        // CABEÇALHO

        Text(
            text = "Os meus dispositivos",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = SyncoWatchColors.AzulPetroleo
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Gira a ligação dos seus dispositivos.",
            fontSize = 14.sp,
            color = SyncoWatchColors.TextoSecundario
        )

        Spacer(Modifier.height(30.dp))

        // =================================================
        // RELÓGIO SYNCOWATCH
        // =================================================

        DeviceConnectionCard(
            icon = "⌚",
            nome = "Relógio SyncoWatch",
            estado = estadoRelogio,
            ligado = relogioLigado,
            aLigar = aLigar,
            botaoAtivo = true,
            textoBotao = if (relogioLigado) {
                "Desligar dispositivo"
            } else {
                "Procurar e ligar"
            },
            onClick = {

                if (relogioLigado) {

                    bleManager.desligar()

                } else {

                    if (bleManager.temPermissoes()) {

                        bleManager.procurarRelogio()

                    } else {

                        pedirPermissoes.launch(
                            permissoesBluetooth
                        )
                    }
                }
            }
        )

        Spacer(Modifier.height(14.dp))

        // PACOTES RECEBIDOS

        if (numeroMedicoes > 0 || numeroEventos > 0) {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = SyncoWatchColors.AzulClaro
                )
            ) {

                Column(
                    modifier = Modifier.padding(16.dp)
                ) {

                    Text(
                        text = "Dados recebidos nesta ligação",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SyncoWatchColors.AzulPetroleo
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Pacotes de medições: $numeroMedicoes",
                        fontSize = 13.sp,
                        color = SyncoWatchColors.TextoPrincipal
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = "Pacotes de eventos: $numeroEventos",
                        fontSize = 13.sp,
                        color = SyncoWatchColors.TextoPrincipal
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // =================================================
        // MÓDULO DORSAL
        // =================================================

        DeviceConnectionCard(
            icon = "◈",
            nome = "Módulo dorsal",
            estado = "Desligado",
            ligado = false,
            aLigar = false,
            botaoAtivo = false,
            textoBotao = "Ligar dispositivo",
            onClick = {}
        )

        Spacer(Modifier.height(25.dp))

        // INFORMAÇÃO

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = SyncoWatchColors.AzulClaro
        ) {

            Text(
                text = "A ligação ao relógio está em fase de testes. " +
                        "A receção dos dados ainda não está integrada " +
                        "na monitorização nem no servidor. " +
                        "A ligação ao módulo dorsal será implementada posteriormente.",
                modifier = Modifier.padding(16.dp),
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = SyncoWatchColors.AzulPetroleo
            )
        }

        Spacer(Modifier.height(30.dp))
    }
}


// =====================================================
// CARTÃO DE DISPOSITIVO
// =====================================================

@Composable
private fun DeviceConnectionCard(
    icon: String,
    nome: String,
    estado: String,
    ligado: Boolean,
    aLigar: Boolean,
    botaoAtivo: Boolean,
    textoBotao: String,
    onClick: () -> Unit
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

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                Surface(
                    color = SyncoWatchColors.AzulClaro,
                    shape = RoundedCornerShape(12.dp)
                ) {

                    Box(
                        modifier = Modifier.size(50.dp),
                        contentAlignment = Alignment.Center
                    ) {

                        Text(
                            text = icon,
                            fontSize = 25.sp,
                            color = SyncoWatchColors.Turquesa
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = nome,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SyncoWatchColors.TextoPrincipal
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = estado,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = if (ligado) {
                            SyncoWatchColors.Turquesa
                        } else {
                            SyncoWatchColors.TextoSecundario
                        }
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // BOTÃO DE LIGAÇÃO

            Button(
                onClick = onClick,
                enabled = botaoAtivo && !aLigar,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SyncoWatchColors.AzulPetroleo
                )
            ) {

                if (aLigar) {

                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = SyncoWatchColors.Branco
                    )

                } else {

                    Text(
                        text = textoBotao,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
