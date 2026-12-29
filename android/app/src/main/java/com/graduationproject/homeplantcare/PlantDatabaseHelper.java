package com.graduationproject.homeplantcare;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class PlantDatabaseHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "plant_care.db";
    private static final int DATABASE_VERSION = 1;

    public static final String TABLE_NAME = "environment_data";
    public static final String COLUMN_ID = "_id";
    public static final String COLUMN_TIMESTAMP = "timestamp";
    public static final String COLUMN_TEMPERATURE = "temperature";
    public static final String COLUMN_HUMIDITY = "humidity";
    public static final String COLUMN_SOIL_MOISTURE = "soil_moisture";
    public static final String COLUMN_SOIL_RAW = "soil_raw";
    public static final String COLUMN_LIGHT_LEVEL = "light_level";
    public static final String COLUMN_PUMP_THRESHOLD = "pump_threshold";
    public static final String COLUMN_TEMP_MIN_THRESHOLD = "temp_min_threshold";
    public static final String COLUMN_TEMP_MAX_THRESHOLD = "temp_max_threshold";
    public static final String COLUMN_HUMIDITY_MIN_THRESHOLD = "humidity_min_threshold";
    public static final String COLUMN_HUMIDITY_MAX_THRESHOLD = "humidity_max_threshold";
    public static final String COLUMN_LIGHT_THRESHOLD = "light_threshold";

    private static final String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + " (" +
            COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
            COLUMN_TIMESTAMP + " TEXT NOT NULL, " +
            COLUMN_TEMPERATURE + " REAL NOT NULL, " +
            COLUMN_HUMIDITY + " REAL NOT NULL, " +
            COLUMN_SOIL_MOISTURE + " INTEGER NOT NULL, " +
            COLUMN_SOIL_RAW + " INTEGER NOT NULL, " +
            COLUMN_LIGHT_LEVEL + " REAL NOT NULL, " +
            COLUMN_PUMP_THRESHOLD + " INTEGER, " +
            COLUMN_TEMP_MIN_THRESHOLD + " REAL, " +
            COLUMN_TEMP_MAX_THRESHOLD + " REAL, " +
            COLUMN_HUMIDITY_MIN_THRESHOLD + " REAL, " +
            COLUMN_HUMIDITY_MAX_THRESHOLD + " REAL, " +
            COLUMN_LIGHT_THRESHOLD + " INTEGER" +
            ");";

    public PlantDatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_TABLE);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_NAME);
        onCreate(db);
    }
}
