package com.syncowatch.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/** Pacote da secção 3.1. O timestamp do módulo é relativo ao arranque do ESP32. */
data class SyncoDorsalPacket(
    val sequencia: Int,
    val postura: Int?,
    val evento: Int?,
    val pitchGraus: Double,
    val rollGraus: Double,
    val aceleracaoG: Double?,
    val tempoPosturaSegundos: Int?,
    val timestampModuloMs: Long,
    val recebidoEmMs: Long
) {
    companion object {
        fun descodificar(
            dados: ByteArray,
            recebidoEmMs: Long = System.currentTimeMillis()
        ): SyncoDorsalPacket? {
            if (dados.size != 16) return null

            val pacote = ByteBuffer.wrap(dados).order(ByteOrder.LITTLE_ENDIAN)
            val sequencia = pacote.getShort().toInt() and 0xFFFF
            val postura = pacote.get().toInt() and 0xFF
            val evento = pacote.get().toInt() and 0xFF
            val pitch = pacote.getShort().toInt()
            val roll = pacote.getShort().toInt()
            val aceleracao = pacote.getShort().toInt() and 0xFFFF
            val tempoPostura = pacote.getShort().toInt() and 0xFFFF
            val timestamp = pacote.getInt().toLong() and 0xFFFF_FFFFL

            return SyncoDorsalPacket(
                sequencia = sequencia,
                postura = postura.takeUnless { it == 0xFF },
                evento = evento.takeUnless { it == 0xFF },
                // Ângulos com sinal: 0xFFFF representa -0,1°.
                pitchGraus = pitch / 10.0,
                rollGraus = roll / 10.0,
                aceleracaoG = aceleracao.takeUnless { it == 0xFFFF }?.div(100.0),
                tempoPosturaSegundos = tempoPostura.takeUnless { it == 0xFFFF },
                timestampModuloMs = timestamp,
                recebidoEmMs = recebidoEmMs
            )
        }
    }
}

/** Gere a ligação direta ao dorsal. Os callbacks são entregues na thread principal. */
@SuppressLint("MissingPermission")
class SyncoDorsalBleManager(
    context: Context,
    private val onEstado: (String) -> Unit = {},
    private val onPacote: (SyncoDorsalPacket) -> Unit = {}
) {
    private companion object {
        const val NOME = "SyncoDorsal"
        const val LIMITE_PESQUISA_MS = 15_000L
        const val LIMITE_LIGACAO_MS = 20_000L
        val SERVICO = UUID.fromString("be4adb6b-50bc-46fc-8748-0d4328d392cd")
        val DADOS = UUID.fromString("ee8ef144-d6dd-441b-932b-76ed9b18b485")
        val CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val bluetooth = appContext.getSystemService(BluetoothManager::class.java)

    private var scanner: BluetoothLeScanner? = null
    private var pesquisa: ScanCallback? = null
    private var ligacao: BluetoothGatt? = null
    private var notificacoesAtivas = false

    private val tempoPesquisa = Runnable { terminarLigacao("Módulo dorsal não encontrado.") }
    private val tempoLigacao = Runnable { terminarLigacao("O módulo dorsal não respondeu a tempo.") }

    fun permissoesNecessarias(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        else -> emptyArray()
    }

    fun temPermissoes(): Boolean = permissoesNecessarias().all {
        appContext.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }

    fun procurarDorsal() {
        handler.post { iniciarPesquisa() }
    }

    fun desligar() {
        handler.post { terminarLigacao("Módulo dorsal desligado.") }
    }

    private fun iniciarPesquisa() {
        if (pesquisa != null || ligacao != null) return
        if (!temPermissoes()) {
            onEstado("Autorize as permissões de Bluetooth para procurar o módulo dorsal.")
            return
        }

        executarBle {
            val adaptador = bluetooth?.adapter
            if (adaptador == null) {
                onEstado("Bluetooth indisponível neste telemóvel.")
                return@executarBle
            }
            if (!adaptador.isEnabled) {
                onEstado("Ative o Bluetooth para ligar ao módulo dorsal.")
                return@executarBle
            }
            val scannerAtual = adaptador.bluetoothLeScanner
            if (scannerAtual == null) {
                onEstado("Não foi possível iniciar a pesquisa BLE.")
                return@executarBle
            }

            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    handler.post { verificarResultado(this, result) }
                }

                override fun onBatchScanResults(results: MutableList<ScanResult>) {
                    handler.post { results.forEach { verificarResultado(this, it) } }
                }

                override fun onScanFailed(errorCode: Int) {
                    handler.post {
                        if (pesquisa === this) terminarLigacao("Pesquisa BLE falhou ($errorCode).")
                    }
                }
            }

            scanner = scannerAtual
            pesquisa = callback
            val definicoes = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            scannerAtual.startScan(null, definicoes, callback)
            handler.postDelayed(tempoPesquisa, LIMITE_PESQUISA_MS)
            onEstado("A procurar o módulo dorsal…")
        }
    }

    private fun verificarResultado(callback: ScanCallback, resultado: ScanResult) {
        if (pesquisa !== callback) return
        executarBle {
            val anuncio = resultado.scanRecord
            val servicoAnunciado = anuncio?.serviceUuids?.any { it.uuid == SERVICO } == true
            val nomeAnunciado = anuncio?.deviceName ?: resultado.device.name
            if (!servicoAnunciado && nomeAnunciado != NOME) return@executarBle

            pararPesquisa()
            ligacao = resultado.device.connectGatt(appContext, false, callbackGatt, BluetoothDevice.TRANSPORT_LE)
            if (ligacao == null) {
                terminarLigacao("Não foi possível ligar ao módulo dorsal.")
            } else {
                handler.postDelayed(tempoLigacao, LIMITE_LIGACAO_MS)
                onEstado("A ligar ao módulo dorsal…")
            }
        }
    }

    private val callbackGatt = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            processarGatt(gatt) {
                when {
                    status != BluetoothGatt.GATT_SUCCESS -> terminarLigacao("Ligação ao módulo dorsal interrompida ($status).")
                    newState == BluetoothProfile.STATE_DISCONNECTED -> terminarLigacao("Módulo dorsal desligado.")
                    newState == BluetoothProfile.STATE_CONNECTED && !gatt.discoverServices() ->
                        terminarLigacao("Não foi possível descobrir os serviços do módulo dorsal.")
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            processarGatt(gatt) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    ativarNotificacoes(gatt)
                } else {
                    terminarLigacao("A descoberta dos serviços BLE falhou ($status).")
                }
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            processarGatt(gatt) {
                if (descriptor.uuid != CCCD || descriptor.characteristic.uuid != DADOS) return@processarGatt
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    terminarLigacao("A ativação das notificações BLE falhou ($status).")
                    return@processarGatt
                }
                notificacoesAtivas = true
                handler.removeCallbacks(tempoLigacao)
                onEstado("Módulo dorsal ligado.")
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            receberDados(gatt, characteristic, value)
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                val valor = characteristic.value?.copyOf() ?: return
                receberDados(gatt, characteristic, valor)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun ativarNotificacoes(gatt: BluetoothGatt) {
        val caracteristica = gatt.getService(SERVICO)?.getCharacteristic(DADOS)
        val descritor = caracteristica?.getDescriptor(CCCD)
        if (caracteristica == null || descritor == null ||
            (caracteristica.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) == 0
        ) {
            terminarLigacao("A característica Notify do módulo dorsal não foi encontrada.")
            return
        }
        if (!gatt.setCharacteristicNotification(caracteristica, true)) {
            terminarLigacao("Não foi possível subscrever os dados do módulo dorsal.")
            return
        }

        val ativar = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        val escritaIniciada = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descritor, ativar) == BluetoothStatusCodes.SUCCESS
        } else {
            descritor.setValue(ativar) && gatt.writeDescriptor(descritor)
        }
        if (!escritaIniciada) terminarLigacao("Não foi possível escrever o descritor de notificações.")
    }

    private fun receberDados(gatt: BluetoothGatt, caracteristica: BluetoothGattCharacteristic, dados: ByteArray) {
        if (caracteristica.uuid != DADOS) return
        val recebidoEmMs = System.currentTimeMillis()
        val pacote = SyncoDorsalPacket.descodificar(dados, recebidoEmMs) ?: return
        handler.post {
            if (ligacao === gatt && notificacoesAtivas) onPacote(pacote)
        }
    }

    private fun processarGatt(gatt: BluetoothGatt, acao: () -> Unit) {
        handler.post {
            if (ligacao === gatt) executarBle(acao)
        }
    }

    private inline fun executarBle(acao: () -> Unit) {
        try {
            acao()
        } catch (_: SecurityException) {
            terminarLigacao("Permissões de Bluetooth indisponíveis.")
        } catch (_: IllegalStateException) {
            terminarLigacao("Bluetooth indisponível. Confirme se continua ativo.")
        }
    }

    private fun pararPesquisa() {
        handler.removeCallbacks(tempoPesquisa)
        val callback = pesquisa
        val scannerAtual = scanner
        pesquisa = null
        scanner = null
        if (callback != null) runCatching { scannerAtual?.stopScan(callback) }
    }

    private fun terminarLigacao(estado: String) {
        pararPesquisa()
        handler.removeCallbacks(tempoLigacao)
        notificacoesAtivas = false
        val gatt = ligacao
        ligacao = null
        if (gatt != null) {
            runCatching { gatt.disconnect() }
            runCatching { gatt.close() }
        }
        onEstado(estado)
    }
}
