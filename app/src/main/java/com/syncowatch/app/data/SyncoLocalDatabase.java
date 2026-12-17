package com.syncowatch.app.data;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {BleRecord.class}, version = 1, exportSchema = false)
public abstract class SyncoLocalDatabase extends RoomDatabase {
    public abstract BleRecordDao records();

    private static volatile SyncoLocalDatabase instance;

    public static SyncoLocalDatabase get(Context context) {
        if (instance == null) {
            synchronized (SyncoLocalDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(context.getApplicationContext(),
                            SyncoLocalDatabase.class, "syncowatch_local_v1.db").build();
                }
            }
        }
        return instance;
    }
}
