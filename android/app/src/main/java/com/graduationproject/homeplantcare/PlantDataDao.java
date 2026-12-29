package com.graduationproject.homeplantcare;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class PlantDataDao {
    private static final String TAG = "PlantDataDao";
    private PlantDatabaseHelper dbHelper;

    public PlantDataDao(PlantDatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    public List<PlantData> getHistoryDataWithTimestamp() {
        List<PlantData> dataList = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(PlantDatabaseHelper.TABLE_NAME, null, null, null, null, null, PlantDatabaseHelper.COLUMN_TIMESTAMP + " ASC");

        if (cursor != null) {
            while (cursor.moveToNext()) {
                PlantData data = new PlantData();
                String timestampStr = cursor.getString(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_TIMESTAMP));
                data.setTimestamp(parseTimestamp(timestampStr));
                data.setTemperature(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_TEMPERATURE)));
                data.setHumidity(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_HUMIDITY)));
                data.setSoilMoisturePercent(cursor.getInt(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_SOIL_MOISTURE)));
                data.setLightLevel(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_LIGHT_LEVEL)));
                data.setPumpThreshold(cursor.getInt(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_PUMP_THRESHOLD)));
                data.setTempMinThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_TEMP_MIN_THRESHOLD)));
                data.setTempMaxThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_TEMP_MAX_THRESHOLD)));
                data.setHumidityMinThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_HUMIDITY_MIN_THRESHOLD)));
                data.setHumidityMaxThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_HUMIDITY_MAX_THRESHOLD)));
                data.setLightThreshold(cursor.getInt(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_LIGHT_THRESHOLD)));
                dataList.add(data);
            }
            cursor.close();
        }
        return dataList;
    }

    //将时间戳字符串统一转为 long 型紧凑格式(yyyyMMddHHmmss)，兼容 ISO 格式 "2026-05-27T14:30:22.000Z" 和紧凑格式 "20260527143022"
    private long parseTimestamp(String timestampStr) {
        if (timestampStr == null || timestampStr.isEmpty()) {
            return 0;
        }
        // 尝试直接解析为数字
        try {
            return Long.parseLong(timestampStr);
        } catch (NumberFormatException e) {
            // 不是纯数字，尝试ISO格式解析
            try {
                SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault());
                isoFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
                Date date = isoFormat.parse(timestampStr);
                if (date != null) {
                    SimpleDateFormat compactFormat = new SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault());
                    return Long.parseLong(compactFormat.format(date));
                }
            } catch (ParseException pe) {
                Log.e(TAG, "Failed to parse timestamp: " + timestampStr, pe);
            }
        }
        return 0;
    }

    public int getDataCount() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM " + PlantDatabaseHelper.TABLE_NAME, null);
        int count = 0;
        if (cursor != null) {
            cursor.moveToFirst();
            count = cursor.getInt(0);
            cursor.close();
        }
        return count;
    }

    public int batchInsertFromServer(List<ApiClient.HistoryDataFromServer> serverDataList) {
        if (serverDataList == null || serverDataList.isEmpty()) {
            Log.d(TAG, "No data to insert");
            return 0;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        int insertedCount = 0;
        try {
            for (ApiClient.HistoryDataFromServer serverData : serverDataList) {
                // 检查数据是否已存在，避免重复插入
                String selection = PlantDatabaseHelper.COLUMN_TIMESTAMP + " = ?";
                String[] selectionArgs = {serverData.getTimestamp()};
                Cursor cursor = db.query(PlantDatabaseHelper.TABLE_NAME, null, selection, selectionArgs, null, null, null);

                if (cursor != null && cursor.getCount() == 0) {
                    // 数据不存在，插入新记录
                    ContentValues values = new ContentValues();
                    values.put(PlantDatabaseHelper.COLUMN_TIMESTAMP, serverData.getTimestamp());
                    values.put(PlantDatabaseHelper.COLUMN_TEMPERATURE, serverData.getTemperature());
                    values.put(PlantDatabaseHelper.COLUMN_HUMIDITY, serverData.getHumidity());
                    values.put(PlantDatabaseHelper.COLUMN_SOIL_MOISTURE, serverData.getSoilMoisturePercent());
                    values.put(PlantDatabaseHelper.COLUMN_SOIL_RAW, serverData.getSoilMoistureRaw());
                    values.put(PlantDatabaseHelper.COLUMN_LIGHT_LEVEL, serverData.getLightLevel());
                    values.put(PlantDatabaseHelper.COLUMN_PUMP_THRESHOLD, serverData.getPumpThreshold());
                    values.put(PlantDatabaseHelper.COLUMN_TEMP_MIN_THRESHOLD, serverData.getTempMinThreshold());
                    values.put(PlantDatabaseHelper.COLUMN_TEMP_MAX_THRESHOLD, serverData.getTempMaxThreshold());
                    values.put(PlantDatabaseHelper.COLUMN_HUMIDITY_MIN_THRESHOLD, serverData.getHumidityMinThreshold());
                    values.put(PlantDatabaseHelper.COLUMN_HUMIDITY_MAX_THRESHOLD, serverData.getHumidityMaxThreshold());
                    values.put(PlantDatabaseHelper.COLUMN_LIGHT_THRESHOLD, serverData.getLightThreshold());
                    db.insert(PlantDatabaseHelper.TABLE_NAME, null, values);
                    insertedCount++;
                }

                if (cursor != null) {
                    cursor.close();
                }
            }
            db.setTransactionSuccessful();
            Log.d(TAG, "Batch inserted " + insertedCount + " new records, skipped " + (serverDataList.size() - insertedCount) + " duplicates");
        } finally {
            db.endTransaction();
        }
        return insertedCount;
    }
}
