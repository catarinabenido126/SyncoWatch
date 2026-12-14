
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
import java.util.UUID


// =====================================================
// GESTOR BLE DO RELÓGIO SYNCOWATCH
// =====================================================

class SyncoWatchBleManager(
    context: Context,
    private val onEstado: (String) -> Unit,
    private val onMedicao: (ByteArray) -> Unit,
    private val onEvento: (ByteArray) -> Unit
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

    // Características que aguardam ativação
    private val filaNotificacoes =
        ArrayDeque<BluetoothGattCharacteristic>()

    private var aConfigurarNotificacao = false

    // =================================================
    // IDENTIFICAÇÃO DO RELÓGIO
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

        private val UUID_CCCD = UUID.fromString(
            "00002902-0000-1000-8000-00805f9b34fb"
        )

        private const val TEMPO_PESQUISA_MS = 15000L
    }

    // =================================================
    // ATUALIZAR O ESTADO NA INTERFACE
    // =================================================

    private fun atualizarEstado(estado: String) {
        handler.post {
            onEstado(estado)
        }
    }

    // =================================================
    // VERIFICAR PERMISSÕES
    // =================================================

    fun temPermissoes(): Boolean {

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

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
    // PROCURAR O RELÓGIO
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

        if (aPesquisar) {
            return
        }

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

                if (aPesquisar && scanCallback === callback) {

                    pararPesquisa()

                    atualizarEstado(
                        "Relógio SyncoWatch não encontrado"
                    )
                }

            }, TEMPO_PESQUISA_MS)

        } catch (e: SecurityException) {

            aPesquisar = false
            scanCallback = null

            atualizarEstado("Permissão Bluetooth recusada")

        } catch (e: Exception) {

            aPesquisar = false
            scanCallback = null

            atualizarEstado("Não foi possível iniciar a pesquisa")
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

        } catch (_: SecurityException) {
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

        bluetoothGatt?.close()
        bluetoothGatt = null

        try {

            bluetoothGatt = dispositivo.connectGatt(
                appContext,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE
            )

        } catch (e: Exception) {

            atualizarEstado("Erro ao ligar ao relógio")
        }
    }

    // =================================================
    // CALLBACK DA LIGAÇÃO GATT
    // =================================================

    private val gattCallback = object : BluetoothGattCallback() {

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(
            gatt: BluetoothGatt,
            status: Int,
            newState: Int
        ) {

            if (status != BluetoothGatt.GATT_SUCCESS) {

                atualizarEstado("Falha na ligação Bluetooth")

                gatt.close()

                if (bluetoothGatt === gatt) {
                    bluetoothGatt = null
                }

                return
            }

            when (newState) {

                BluetoothProfile.STATE_CONNECTED -> {

                    atualizarEstado("Relógio ligado. A configurar...")

                    if (!temPermissoes() ||
                        !gatt.discoverServices()
                    ) {
                        atualizarEstado(
                            "Não foi possível procurar os serviços"
                        )
                    }
                }

                BluetoothProfile.STATE_DISCONNECTED -> {

                    atualizarEstado("Relógio desligado")

                    gatt.close()

                    if (bluetoothGatt === gatt) {
                        bluetoothGatt = null
                    }
                }
            }
        }

        // =============================================
        // DESCOBRIR SERVIÇO E CARACTERÍSTICAS
        // =============================================

        override fun onServicesDiscovered(
            gatt: BluetoothGatt,
            status: Int
        ) {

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

            if (medicoes == null || eventos == null) {

                atualizarEstado(
                    "Características BLE não encontradas"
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
        // CONFIRMAR CONFIGURAÇÃO DE NOTIFICAÇÃO
        // =============================================

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {

            if (descriptor.uuid != UUID_CCCD) {
                return
            }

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
        // RECEBER DADOS — ANDROID 13+
        // =============================================

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {

            processarDados(
                characteristic.uuid,
                value
            )
        }

        // =============================================
        // RECEBER DADOS — ANDROID ANTERIOR
        // =============================================

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {

                processarDados(
                    characteristic.uuid,
                    characteristic.value?.copyOf()
                        ?: byteArrayOf()
                )
            }
        }
    }

    // =================================================
    // ATIVAR NOTIFICAÇÕES, UMA DE CADA VEZ
    // =================================================

    @SuppressLint("MissingPermission")
    private fun configurarProximaNotificacao(
        gatt: BluetoothGatt
    ) {

        if (!temPermissoes() || aConfigurarNotificacao) {
            return
        }

        if (filaNotificacoes.isEmpty()) {

            atualizarEstado("SyncoWatch pronto a receber dados")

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

                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE

            } else {

                BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            }

            aConfigurarNotificacao = true

            val escritaIniciada =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {

                    gatt.writeDescriptor(
                        descriptor,
                        valor
                    ) == android.bluetooth.BluetoothStatusCodes.SUCCESS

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

        } catch (e: Exception) {

            aConfigurarNotificacao = false

            atualizarEstado(
                "Erro na configuração das notificações"
            )
        }
    }

    // =================================================
    // IDENTIFICAR DADOS RECEBIDOS
    // =================================================

    private fun processarDados(
        uuid: UUID,
        dados: ByteArray
    ) {

        when (uuid) {

            UUID_MEDICOES -> {

                handler.post {
                    onMedicao(dados.copyOf())
                }
            }

            UUID_EVENTOS -> {

                handler.post {
                    onEvento(dados.copyOf())
                }
            }
        }
    }

    // =================================================
    // DESLIGAR O RELÓGIO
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

        gatt?.close()

        atualizarEstado("Relógio desconectado")
    }
}
