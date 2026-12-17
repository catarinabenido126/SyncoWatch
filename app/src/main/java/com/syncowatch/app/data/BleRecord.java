package com.syncowatch.app.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

// Envelope local de rececao BLE: mantem campos originais para futura sincronizacao.
// Nunca atribuir estes dados a um paciente ate existir login real.
@Entity(tableName = "ble_records", indices = {@Index(value = {"kind", "receivedAtMs"})})
public class BleRecord {
    @PrimaryKey @NonNull public String localId = "";
    @NonNull public String kind = ""; // WATCH_MEASUREMENT / WATCH_EVENT / DORSAL_MEASUREMENT
    @NonNull public String ownerScope = "LOCAL_TEST_UNASSIGNED";
    @NonNull public String deviceName = "";
    public int sequence;
    public long deviceTimestampMs;
    public long receivedAtMs;
    // Dados originais exatos do relogio; dorsal tem campos descodificados.
    public String payloadHex;
    public Integer heartRate;
    public Integer spo2;
    public Integer rmssd;
    public Integer sqi;
    public Integer posture;
    public Integer alertLevel;
    public Boolean validSignal;
    public Boolean physiologicalChange;
    public Boolean dorsalConnected;
    public Integer eventType;
    public Double pitchDegrees;
    public Double rollDegrees;
    public Double accelerationG;
    public Integer postureSeconds;
    @NonNull public String syncState = "LOCAL_ONLY"; // Sem autenticacao/API nao enviar
}
