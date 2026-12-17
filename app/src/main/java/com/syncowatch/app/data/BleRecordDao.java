package com.syncowatch.app.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface BleRecordDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insert(BleRecord record);

    @Query("SELECT * FROM ble_records WHERE ownerScope = 'LOCAL_TEST_UNASSIGNED' ORDER BY receivedAtMs ASC, localId ASC")
    List<BleRecord> getLocalRecords();
}
