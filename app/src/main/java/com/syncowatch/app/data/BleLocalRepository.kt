package com.syncowatch.app.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.syncowatch.app.ble.SyncoDorsalPacket
import com.syncowatch.app.ble.SyncoWatchEvento
import com.syncowatch.app.ble.SyncoWatchMedicao
import java.util.UUID
import java.util.concurrent.Executors

/** Persistencia real em Room, independente da sessao visual de Compose.
 * Sem autenticacao: ownerScope=LOCAL_TEST_UNASSIGNED e syncState=LOCAL_ONLY.
 * Nao enviar estes registos para a API como se pertencessem a um paciente.
 */
class BleLocalRepository private constructor(context: Context) {
    private val dao = SyncoLocalDatabase.get(context).records()
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    companion object {
        @Volatile private var instance: BleLocalRepository? = null
        fun get(context: Context): BleLocalRepository =
            instance ?: synchronized(this) {
                instance ?: BleLocalRepository(context.applicationContext).also { instance = it }
            }
    }

    private fun base(kind: String, sequence: Int, timestamp: Long, received: Long): BleRecord =
        BleRecord().apply {
            localId = UUID.randomUUID().toString()
            this.kind = kind
            deviceName = if (kind.startsWith("WATCH")) "SyncoWatch" else "SyncoDorsal"
            this.sequence = sequence
            deviceTimestampMs = timestamp
            receivedAtMs = received
        }

    private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it.toInt() and 255) }

    fun saveWatchMeasurement(packet: SyncoWatchMedicao, raw: ByteArray? = null) {
        val record = base("WATCH_MEASUREMENT", packet.sequencia, packet.timestampRelogioMs, packet.recebidoEm).apply {
            payloadHex = raw?.hex()
            heartRate = packet.fcBpm
            spo2 = packet.spo2
            rmssd = packet.rmssdMs
            sqi = packet.sqi
            posture = packet.postura
            alertLevel = packet.nivelAlerta
            validSignal = packet.sinalValido
            physiologicalChange = packet.alteracaoFisiologica
            dorsalConnected = packet.dorsalConectado
        }
        executor.execute { dao.insert(record) }
    }

    fun saveWatchEvent(packet: SyncoWatchEvento, raw: ByteArray? = null) {
        val record = base("WATCH_EVENT", packet.sequencia, packet.timestampRelogioMs, packet.recebidoEm).apply {
            payloadHex = raw?.hex()
            heartRate = packet.fcBpm
            spo2 = packet.spo2
            posture = packet.postura
            alertLevel = packet.nivelAlerta
            eventType = packet.tipo
        }
        executor.execute { dao.insert(record) }
    }

    fun saveDorsal(packet: SyncoDorsalPacket) {
        val record = base("DORSAL_MEASUREMENT", packet.sequencia, packet.timestampModuloMs, packet.recebidoEmMs).apply {
            posture = packet.postura
            eventType = packet.evento
            pitchDegrees = packet.pitchGraus
            rollDegrees = packet.rollGraus
            accelerationG = packet.aceleracaoG
            postureSeconds = packet.tempoPosturaSegundos
        }
        executor.execute { dao.insert(record) }
    }

    fun load(onResult: (List<BleRecord>) -> Unit) {
        executor.execute {
            try {
                val result = dao.localRecords
                main.post { onResult(result) }
            } catch (e: Exception) {
                android.util.Log.e("SyncoWatchRoom", "Erro ao ler histórico local", e)
            }
        }
    }
}
