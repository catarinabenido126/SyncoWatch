
package com.syncowatch.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// =====================================================
// DADOS INTERPRETADOS — BLE V2
// =====================================================

data class SyncoWatchMedicao(
    val sequencia: Int,
    val fcBpm: Int?,
    val spo2: Int?,
    val rmssdMs: Int?,
    val sqi: Int?,
    val postura: Int?,
    val nivelAlerta: Int,
    val sinalValido: Boolean,
    val alteracaoFisiologica: Boolean,
    val dorsalConectado: Boolean,
    val timestampRelogioMs: Long,
    val recebidoEm: Long
)

data class SyncoWatchEvento(
    val sequencia: Int,
    val tipo: Int,
    val nivelAlerta: Int,
    val fcBpm: Int?,
    val spo2: Int?,
    val postura: Int?,
    val timestampRelogioMs: Long,
    val recebidoEm: Long
)

// =====================================================
// GESTOR BLE DO RELÓGIO SYNCOWATCH
// =====================================================

class SyncoWatchBleManager(
    context: Context,
    private val onEstado: (String) -> Unit,
    private val onMedicao: (ByteArray) -> Unit,
    private val onEvento: (ByteArray) -> Unit,
    private val onMedicaoInterpretada: (SyncoWatchMedicao) -> Unit = {},
    private val onEventoInterpretado: (SyncoWatchEvento) -> Unit = {}
) {

    private val appContext = context.applicationContext

    private val bluetoothManager =
        appContext.getSystemService(
            Context.BLUETOOTH_SERVICE
        ) as BluetoothManager

    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager.adapter

    private val handler = Handler(Looper.getMainLooper())

    private var bluetoothGatt: BluetoothGatt? = null
    private var scanCallback: ScanCallback? = null
    private var aPesquisar = false

    private val filaNotificacoes =
        ArrayDeque<BluetoothGattCharacteristic>()

    private var aConfigurarNotificacao = false

    // =================================================
    // UUIDS — DOCUMENTO BLE V2
    // =================================================

    companion object {

        private const val NOME_RELOGIO = "SyncoWatch"

        private val UUID_SERVICO = UUID.fromString(
            "9c1e995b-0874-4e31-9cc7-1ec19435c86f"
        )

        private val UUID_MEDICOES = UUID.fromString(
            "d60768dd-25cb-46f6-9508-0fe7a65dba8e"
        )

        private val UUID_EVENTOS = UUID.fromString(
            "a7453937-5ae2-4495-9fa8-43375de8b2e9"
        )

        private val UUID_HORA = UUID.fromString(
            "8fa5bf2e-27f4-43ab-885a-51d9e29ad281"
        )

        private val UUID_CCCD = UUID.fromString(
            "00002902-0000-1000-8000-00805f9b34fb"
        )

        private const val TEMPO_PESQUISA_MS = 15000L

        // =============================================
        // INTERPRETAR PACOTE DE MEDIÇÕES — 14 BYTES
        // =============================================

        fun interpretarMedicao(
            dados: ByteArray
        ): SyncoWatchMedicao? {

            if (dados.size != 14) return null

            val buffer = ByteBuffer
                .wrap(dados)
                .order(ByteOrder.LITTLE_ENDIAN)

            val sequencia = buffer.short.toInt() and 0xFFFF
            val fc = buffer.get().toInt() and 0xFF
            val spo2 = buffer.get().toInt() and 0xFF
            val rmssd = buffer.short.toInt() and 0xFFFF
            val sqi = buffer.get().toInt() and 0xFF
            val postura = buffer.get().toInt() and 0xFF
            val nivel = buffer.get().toInt() and 0xFF
            val flags = buffer.get().toInt() and 0xFF
            val timestamp = buffer.int.toLong() and 0xFFFFFFFFL

            return SyncoWatchMedicao(
                sequencia = sequencia,
                fcBpm = fc.takeUnless { it == 255 },
                spo2 = spo2.takeUnless { it == 255 },
                rmssdMs = rmssd.takeUnless { it == 65535 },
                sqi = sqi.takeUnless { it == 255 },
                postura = postura.takeUnless { it == 255 },
                nivelAlerta = nivel,
                sinalValido = flags and 0x01 != 0,
                alteracaoFisiologica = flags and 0x02 != 0,
                dorsalConectado = flags and 0x04 != 0,
                timestampRelogioMs = timestamp,
                recebidoEm = System.currentTimeMillis()
            )
        }

        // =============================================
        // INTERPRETAR PACOTE DE EVENTOS — 12 BYTES
        // =============================================

        fun interpretarEvento(
            dados: ByteArray
        ): SyncoWatchEvento? {

            if (dados.size != 12) return null

            val buffer = ByteBuffer
                .wrap(dados)
                .order(ByteOrder.LITTLE_ENDIAN)

            val sequencia = buffer.short.toInt() and 0xFFFF
            val tipo = buffer.get().toInt() and 0xFF
            val nivel = buffer.get().toInt() and 0xFF
            val fc = buffer.get().toInt() and 0xFF
            val spo2 = buffer.get().toInt() and 0xFF
            val postura = buffer.get().toInt() and 0xFF

            buffer.get() // Byte reservado

            val timestamp = buffer.int.toLong() and 0xFFFFFFFFL

            return SyncoWatchEvento(
                sequencia = sequencia,
                tipo = tipo,
                nivelAlerta = nivel,
                fcBpm = fc.takeUnless { it == 255 },
                spo2 = spo2.takeUnless { it == 255 },
                postura = postura.takeUnless { it == 255 },
                timestampRelogioMs = timestamp,
                recebidoEm = System.currentTimeMillis()
            )
        }

        fun descricaoEvento(tipo: Int): String {
            return when (tipo) {
                1 -> "Mudança do nível de alerta"
                2 -> "Estou bem"
                3 -> "Sinto-me mal"
                4 -> "Alerta terminado automaticamente"
                5 -> "Queda"
                else -> "Evento desconhecido"
            }
        }

        fun descricaoPostura(postura: Int?): String {
            return when (postura) {
                0 -> "De pé"
                1 -> "Sentado"
                2 -> "Deitado"
                3 -> "Inclinado"
                null -> "Indisponível"
                else -> "Postura desconhecida"
            }
        }
    }

    // =================================================
    // ESTADO DA LIGAÇÃO
    // =================================================

    private fun atualizarEstado(estado: String) {
        handler.post {
            onEstado(estado)
        }
    }

    // =================================================
    // PERMISSÕES
    // =================================================

    fun temPermissoes(): Boolean {

        return if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {

            appContext.checkSelfPermission(
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED &&
                    appContext.checkSelfPermission(
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) == PackageManager.PERMISSION_GRANTED

        } else {

            appContext.checkSelfPermission(
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    // =================================================
    // PESQUISA BLE
    // =================================================

    @SuppressLint("MissingPermission")
    fun procurarRelogio() {

        if (!temPermissoes()) {
            atualizarEstado("Permissões Bluetooth necessárias")
            return
        }

        val adapter = bluetoothAdapter

        if (adapter == null) {
            atualizarEstado("Bluetooth não suportado")
            return
        }

        if (!adapter.isEnabled) {
            atualizarEstado("Ative o Bluetooth")
            return
        }

        if (aPesquisar) return

        val scanner = adapter.bluetoothLeScanner

        if (scanner == null) {
            atualizarEstado("Pesquisa Bluetooth indisponível")
            return
        }

        atualizarEstado("A procurar SyncoWatch...")

        val callback = object : ScanCallback() {

            override fun onScanResult(
                callbackType: Int,
                result: ScanResult
            ) {

                if (scanCallback !== this) return

                val dispositivo = result.device

                val nome = result.scanRecord?.deviceName
                    ?: dispositivo.name

                val anunciaServico =
                    result.scanRecord?.serviceUuids?.any {
                        it.uuid == UUID_SERVICO
                    } == true

                if (
                    nome == NOME_RELOGIO ||
                    anunciaServico
                ) {
                    pararPesquisa()
                    ligarDispositivo(dispositivo)
                }
            }

            override fun onScanFailed(errorCode: Int) {

                if (scanCallback !== this) return

                pararPesquisa()

                atualizarEstado(
                    "Erro na pesquisa Bluetooth: $errorCode"
                )
            }
        }

        scanCallback = callback
        aPesquisar = true

        try {

            scanner.startScan(callback)

            handler.postDelayed({

                if (
                    aPesquisar &&
                    scanCallback === callback
                ) {
                    pararPesquisa()

                    atualizarEstado(
                        "Relógio SyncoWatch não encontrado"
                    )
                }

            }, TEMPO_PESQUISA_MS)

        } catch (_: SecurityException) {

            aPesquisar = false
            scanCallback = null
            atualizarEstado("Permissão Bluetooth recusada")

        } catch (_: Exception) {

            aPesquisar = false
            scanCallback = null
            atualizarEstado(
                "Não foi possível iniciar a pesquisa"
            )
        }
    }

    // =================================================
    // PARAR PESQUISA
    // =================================================

    @SuppressLint("MissingPermission")
    fun pararPesquisa() {

        val callback = scanCallback ?: return

        scanCallback = null
        aPesquisar = false

        try {
            bluetoothAdapter
                ?.bluetoothLeScanner
                ?.stopScan(callback)
        } catch (_: Exception) {
        }
    }

    // =================================================
    // LIGAR AO RELÓGIO
    // =================================================

    @SuppressLint("MissingPermission")
    private fun ligarDispositivo(
        dispositivo: BluetoothDevice
    ) {

        if (!temPermissoes()) {
            atualizarEstado("Permissões Bluetooth necessárias")
            return
        }

        atualizarEstado("A ligar ao relógio...")

        filaNotificacoes.clear()
        aConfigurarNotificacao = false

        val anterior = bluetoothGatt
        bluetoothGatt = null

        try {
            anterior?.disconnect()
            anterior?.close()
        } catch (_: Exception) {
        }

        try {

            bluetoothGatt = dispositivo.connectGatt(
                appContext,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE
            )

        } catch (_: Exception) {

            atualizarEstado("Erro ao ligar ao relógio")
        }
    }

    // =================================================
    // CALLBACK GATT
    // =================================================

    private val gattCallback = object : BluetoothGattCallback() {

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(
            gatt: BluetoothGatt,
            status: Int,
            newState: Int
        ) {

            if (bluetoothGatt !== gatt) {
                gatt.close()
                return
            }

            if (status != BluetoothGatt.GATT_SUCCESS) {

                atualizarEstado("Falha na ligação Bluetooth")

                bluetoothGatt = null
                gatt.close()
                return
            }

            when (newState) {

                BluetoothProfile.STATE_CONNECTED -> {

                    atualizarEstado(
                        "Relógio ligado. A configurar..."
                    )

                    if (
                        !temPermissoes() ||
                        !gatt.discoverServices()
                    ) {
                        atualizarEstado(
                            "Não foi possível procurar os serviços"
                        )
                    }
                }

                BluetoothProfile.STATE_DISCONNECTED -> {

                    atualizarEstado("Relógio desconectado")

                    bluetoothGatt = null
                    gatt.close()
                }
            }
        }

        // =============================================
        // DESCOBRIR CARACTERÍSTICAS
        // =============================================

        override fun onServicesDiscovered(
            gatt: BluetoothGatt,
            status: Int
        ) {

            if (bluetoothGatt !== gatt) return

            if (status != BluetoothGatt.GATT_SUCCESS) {
                atualizarEstado(
                    "Erro ao identificar serviços BLE"
                )
                return
            }

            val servico = gatt.getService(UUID_SERVICO)

            if (servico == null) {
                atualizarEstado(
                    "Serviço SyncoWatch não encontrado"
                )
                return
            }

            val medicoes =
                servico.getCharacteristic(UUID_MEDICOES)

            val eventos =
                servico.getCharacteristic(UUID_EVENTOS)

            val hora =
                servico.getCharacteristic(UUID_HORA)

            if (
                medicoes == null ||
                eventos == null ||
                hora == null
            ) {
                atualizarEstado(
                    "Características BLE v2 não encontradas"
                )
                return
            }

            filaNotificacoes.clear()

            filaNotificacoes.addLast(medicoes)
            filaNotificacoes.addLast(eventos)

            aConfigurarNotificacao = false

            configurarProximaNotificacao(gatt)
        }

        // =============================================
        // CONFIGURAÇÃO DAS NOTIFICAÇÕES
        // =============================================

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {

            if (bluetoothGatt !== gatt) return
            if (descriptor.uuid != UUID_CCCD) return

            aConfigurarNotificacao = false

            if (status != BluetoothGatt.GATT_SUCCESS) {
                atualizarEstado(
                    "Erro ao ativar notificações BLE"
                )
                return
            }

            configurarProximaNotificacao(gatt)
        }

        // =============================================
        // CONFIRMAR ENVIO DA HORA
        // =============================================

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {

            if (bluetoothGatt !== gatt) return
            if (characteristic.uuid != UUID_HORA) return

            if (status == BluetoothGatt.GATT_SUCCESS) {
                atualizarEstado(
                    "SyncoWatch pronto a receber dados"
                )
            } else {
                atualizarEstado(
                    "Ligado, mas falhou o envio da hora"
                )
            }
        }

        // =============================================
        // RECEÇÃO — ANDROID 13+
        // =============================================

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {

            if (bluetoothGatt !== gatt) return

            processarDados(
                characteristic.uuid,
                value
            )
        }

        // =============================================
        // RECEÇÃO — ANDROID ANTERIOR
        // =============================================

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {

            if (
                Build.VERSION.SDK_INT <
                Build.VERSION_CODES.TIRAMISU
            ) {

                if (bluetoothGatt !== gatt) return

                processarDados(
                    characteristic.uuid,
                    characteristic.value?.copyOf()
                        ?: byteArrayOf()
                )
            }
        }
    }

    // =================================================
    // ATIVAR NOTIFICAÇÕES
    // =================================================

    @SuppressLint("MissingPermission")
    private fun configurarProximaNotificacao(
        gatt: BluetoothGatt
    ) {

        if (
            bluetoothGatt !== gatt ||
            !temPermissoes() ||
            aConfigurarNotificacao
        ) return

        // Depois das duas subscrições, enviar a hora
        if (filaNotificacoes.isEmpty()) {
            enviarHora(gatt)
            return
        }

        val caracteristica =
            filaNotificacoes.removeFirst()

        val propriedades = caracteristica.properties

        val permiteNotify =
            propriedades and
                    BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0

        val permiteIndicate =
            propriedades and
                    BluetoothGattCharacteristic.PROPERTY_INDICATE != 0

        if (!permiteNotify && !permiteIndicate) {
            atualizarEstado(
                "Característica sem notificações BLE"
            )
            return
        }

        val descriptor =
            caracteristica.getDescriptor(UUID_CCCD)

        if (descriptor == null) {
            atualizarEstado(
                "Descritor de notificações não encontrado"
            )
            return
        }

        try {

            val ativado = gatt.setCharacteristicNotification(
                caracteristica,
                true
            )

            if (!ativado) {
                atualizarEstado(
                    "Não foi possível ativar notificações"
                )
                return
            }

            val valor = if (permiteNotify) {
                BluetoothGattDescriptor
                    .ENABLE_NOTIFICATION_VALUE
            } else {
                BluetoothGattDescriptor
                    .ENABLE_INDICATION_VALUE
            }

            aConfigurarNotificacao = true

            val escritaIniciada =
                if (
                    Build.VERSION.SDK_INT >=
                    Build.VERSION_CODES.TIRAMISU
                ) {

                    gatt.writeDescriptor(
                        descriptor,
                        valor
                    ) == android.bluetooth
                        .BluetoothStatusCodes.SUCCESS

                } else {

                    @Suppress("DEPRECATION")
                    descriptor.value = valor

                    @Suppress("DEPRECATION")
                    gatt.writeDescriptor(descriptor)
                }

            if (!escritaIniciada) {
                aConfigurarNotificacao = false

                atualizarEstado(
                    "Não foi possível configurar notificações"
                )
            }

        } catch (_: Exception) {

            aConfigurarNotificacao = false

            atualizarEstado(
                "Erro na configuração das notificações"
            )
        }
    }

    // =================================================
    // ENVIAR HORA AO RELÓGIO — HH:mm
    // =================================================

    @SuppressLint("MissingPermission")
    private fun enviarHora(gatt: BluetoothGatt) {

        if (
            bluetoothGatt !== gatt ||
            !temPermissoes()
        ) return

        val servico = gatt.getService(UUID_SERVICO)

        val caracteristica =
            servico?.getCharacteristic(UUID_HORA)

        if (caracteristica == null) {
            atualizarEstado(
                "Característica da hora não encontrada"
            )
            return
        }

        val propriedades = caracteristica.properties

        val permiteWrite =
            propriedades and
                    BluetoothGattCharacteristic.PROPERTY_WRITE != 0

        val permiteWriteSemResposta =
            propriedades and
                    BluetoothGattCharacteristic
                        .PROPERTY_WRITE_NO_RESPONSE != 0

        if (
            !permiteWrite &&
            !permiteWriteSemResposta
        ) {
            atualizarEstado(
                "Característica da hora sem permissão de escrita"
            )
            return
        }

        val formato = SimpleDateFormat(
            "HH:mm",
            Locale.ROOT
        )

        val horaAtual = formato.format(Date())

        val dadosHora =
            horaAtual.toByteArray(Charsets.UTF_8)

        val tipoEscrita = if (permiteWrite) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else {
            BluetoothGattCharacteristic
                .WRITE_TYPE_NO_RESPONSE
        }

        try {

            val enviada =
                if (
                    Build.VERSION.SDK_INT >=
                    Build.VERSION_CODES.TIRAMISU
                ) {

                    gatt.writeCharacteristic(
                        caracteristica,
                        dadosHora,
                        tipoEscrita
                    ) == android.bluetooth
                        .BluetoothStatusCodes.SUCCESS

                } else {

                    @Suppress("DEPRECATION")
                    caracteristica.writeType = tipoEscrita

                    @Suppress("DEPRECATION")
                    caracteristica.value = dadosHora

                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(caracteristica)
                }

            if (!enviada) {
                atualizarEstado(
                    "Ligado, mas não foi possível enviar a hora"
                )
            } else if (!permiteWrite) {
                // Escrita sem resposta: não há confirmação
                // de receção pelo relógio.
                atualizarEstado(
                    "SyncoWatch ligado. Hora enviada sem confirmação"
                )
            }

        } catch (_: Exception) {

            atualizarEstado(
                "Erro ao enviar a hora ao relógio"
            )
        }
    }

    // =================================================
    // PROCESSAR PACOTES RECEBIDOS
    // =================================================

    private fun processarDados(
        uuid: UUID,
        dados: ByteArray
    ) {

        when (uuid) {

            UUID_MEDICOES -> {

                val medicao = interpretarMedicao(dados)

                if (medicao == null) {
                    atualizarEstado(
                        "Pacote de medição inválido: ${dados.size} bytes"
                    )
                    return
                }

                handler.post {
                    onMedicao(dados.copyOf())
                    onMedicaoInterpretada(medicao)
                }
            }

            UUID_EVENTOS -> {

                val evento = interpretarEvento(dados)

                if (evento == null) {
                    atualizarEstado(
                        "Pacote de evento inválido: ${dados.size} bytes"
                    )
                    return
                }

                handler.post {
                    onEvento(dados.copyOf())
                    onEventoInterpretado(evento)
                }
            }
        }
    }

    // =================================================
    // DESLIGAR
    // =================================================

    @SuppressLint("MissingPermission")
    fun desligar() {

        pararPesquisa()

        filaNotificacoes.clear()
        aConfigurarNotificacao = false

        val gatt = bluetoothGatt
        bluetoothGatt = null

        if (temPermissoes()) {
            try {
                gatt?.disconnect()
            } catch (_: Exception) {
            }
        }

        try {
            gatt?.close()
        } catch (_: Exception) {
        }

        atualizarEstado("Relógio desconectado")
    }
}
