package com.graduationproject.homeplantcare;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

public class PlantDataDao {
    private static final String TAG = "PlantDataDao";
    private PlantDatabaseHelper dbHelper;

    public PlantDataDao(PlantDatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    public long insertData(PlantData data) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        // 格式化时间戳为年月日小时分钟秒
        String timestamp = new java.text.SimpleDateFormat("yyyyMMddHHmmss").format(new java.util.Date());
        values.put(PlantDatabaseHelper.COLUMN_TIMESTAMP, timestamp);
        values.put(PlantDatabaseHelper.COLUMN_TEMPERATURE, data.getTemperature());
        values.put(PlantDatabaseHelper.COLUMN_HUMIDITY, data.getHumidity());
        values.put(PlantDatabaseHelper.COLUMN_SOIL_MOISTURE, data.getSoilMoisturePercent());
        values.put(PlantDatabaseHelper.COLUMN_SOIL_RAW, data.getSoilMoistureRaw());
        values.put(PlantDatabaseHelper.COLUMN_LIGHT_LEVEL, data.getLightLevel());
        values.put(PlantDatabaseHelper.COLUMN_PUMP_THRESHOLD, data.getPumpThreshold());
        values.put(PlantDatabaseHelper.COLUMN_TEMP_MIN_THRESHOLD, data.getTempMinThreshold());
        values.put(PlantDatabaseHelper.COLUMN_TEMP_MAX_THRESHOLD, data.getTempMaxThreshold());
        values.put(PlantDatabaseHelper.COLUMN_HUMIDITY_MIN_THRESHOLD, data.getHumidityMinThreshold());
        values.put(PlantDatabaseHelper.COLUMN_HUMIDITY_MAX_THRESHOLD, data.getHumidityMaxThreshold());
        values.put(PlantDatabaseHelper.COLUMN_LIGHT_THRESHOLD, data.getLightThreshold());

        long id = db.insert(PlantDatabaseHelper.TABLE_NAME, null, values);
        Log.d(TAG, "Inserted data with id: " + id);
        return id;
    }//

    public List<PlantData> getAllData() {
        List<PlantData> dataList = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(PlantDatabaseHelper.TABLE_NAME, null, null, null, null, null, PlantDatabaseHelper.COLUMN_TIMESTAMP + " DESC");

        if (cursor != null) {
            while (cursor.moveToNext()) {
                PlantData data = new PlantData();
                data.setTemperature(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_TEMPERATURE)));
                data.setHumidity(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_HUMIDITY)));
                data.setSoilMoisturePercent(cursor.getInt(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_SOIL_MOISTURE)));
                data.setSoilMoistureRaw(cursor.getInt(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_SOIL_RAW)));
                data.setLightLevel(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_LIGHT_LEVEL)));
                data.setPumpThreshold(cursor.getInt(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_PUMP_THRESHOLD)));
                data.setTempMinThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_TEMP_MIN_THRESHOLD)));
                data.setTempMaxThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_TEMP_MAX_THRESHOLD)));
                data.setHumidityMinThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_HUMIDITY_MIN_THRESHOLD)));
                data.setHumidityMaxThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_HUMIDITY_MAX_THRESHOLD)));
                data.setLightThreshold(cursor.getInt(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_LIGHT_THRESHOLD)));
                // 时间戳现在是文本类型，设置为0
                data.setTimestamp(0);
                dataList.add(data);
            }
            cursor.close();
        }
        return dataList;
    }//

    public List<PlantData> getRecentData(int limit) {
        List<PlantData> dataList = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(PlantDatabaseHelper.TABLE_NAME, null, null, null, null, null, PlantDatabaseHelper.COLUMN_TIMESTAMP + " DESC", String.valueOf(limit));

        if (cursor != null) {
            while (cursor.moveToNext()) {
                PlantData data = new PlantData();
                data.setTemperature(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_TEMPERATURE)));
                data.setHumidity(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_HUMIDITY)));
                data.setSoilMoisturePercent(cursor.getInt(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_SOIL_MOISTURE)));
                data.setSoilMoistureRaw(cursor.getInt(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_SOIL_RAW)));
                data.setLightLevel(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_LIGHT_LEVEL)));
                data.setPumpThreshold(cursor.getInt(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_PUMP_THRESHOLD)));
                data.setTempMinThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_TEMP_MIN_THRESHOLD)));
                data.setTempMaxThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_TEMP_MAX_THRESHOLD)));
                data.setHumidityMinThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_HUMIDITY_MIN_THRESHOLD)));
                data.setHumidityMaxThreshold(cursor.getFloat(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_HUMIDITY_MAX_THRESHOLD)));
                data.setLightThreshold(cursor.getInt(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_LIGHT_THRESHOLD)));
                // 时间戳现在是文本类型，设置为0
                data.setTimestamp(0);
                dataList.add(data);
            }
            cursor.close();
        }
        return dataList;
    }//

    public List<HistoryData> getHistoryDataWithTimestamp() {
        List<HistoryData> dataList = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(PlantDatabaseHelper.TABLE_NAME, null, null, null, null, null, PlantDatabaseHelper.COLUMN_TIMESTAMP + " ASC");

        if (cursor != null) {
            while (cursor.moveToNext()) {
                HistoryData data = new HistoryData();
                data.setTimestamp(cursor.getString(cursor.getColumnIndexOrThrow(PlantDatabaseHelper.COLUMN_TIMESTAMP)));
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

    public static class HistoryData {
        private String timestamp;
        private float temperature;
        private float humidity;
        private int soilMoisturePercent;
        private float lightLevel;
        private int pumpThreshold;
        private float tempMinThreshold;
        private float tempMaxThreshold;
        private float humidityMinThreshold;
        private float humidityMaxThreshold;
        private int lightThreshold;

        public String getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(String timestamp) {
            this.timestamp = timestamp;
        }

        public float getTemperature() {
            return temperature;
        }

        public void setTemperature(float temperature) {
            this.temperature = temperature;
        }

        public float getHumidity() {
            return humidity;
        }

        public void setHumidity(float humidity) {
            this.humidity = humidity;
        }

        public int getSoilMoisturePercent() {
            return soilMoisturePercent;
        }

        public void setSoilMoisturePercent(int soilMoisturePercent) {
            this.soilMoisturePercent = soilMoisturePercent;
        }

        public float getLightLevel() {
            return lightLevel;
        }

        public void setLightLevel(float lightLevel) {
            this.lightLevel = lightLevel;
        }

        public int getPumpThreshold() {
            return pumpThreshold;
        }

        public void setPumpThreshold(int pumpThreshold) {
            this.pumpThreshold = pumpThreshold;
        }

        public float getTempMinThreshold() {
            return tempMinThreshold;
        }

        public void setTempMinThreshold(float tempMinThreshold) {
            this.tempMinThreshold = tempMinThreshold;
        }

        public float getTempMaxThreshold() {
            return tempMaxThreshold;
        }

        public void setTempMaxThreshold(float tempMaxThreshold) {
            this.tempMaxThreshold = tempMaxThreshold;
        }

        public float getHumidityMinThreshold() {
            return humidityMinThreshold;
        }

        public void setHumidityMinThreshold(float humidityMinThreshold) {
            this.humidityMinThreshold = humidityMinThreshold;
        }

        public float getHumidityMaxThreshold() {
            return humidityMaxThreshold;
        }

        public void setHumidityMaxThreshold(float humidityMaxThreshold) {
            this.humidityMaxThreshold = humidityMaxThreshold;
        }

        public int getLightThreshold() {
            return lightThreshold;
        }

        public void setLightThreshold(int lightThreshold) {
            this.lightThreshold = lightThreshold;
        }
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
