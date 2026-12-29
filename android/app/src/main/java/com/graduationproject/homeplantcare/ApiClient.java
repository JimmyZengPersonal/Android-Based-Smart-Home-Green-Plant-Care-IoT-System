package com.graduationproject.homeplantcare;

import android.util.Log;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class ApiClient {
    private static final String TAG = "ApiClient";
    private static final OkHttpClient client = new OkHttpClient();
    private static final Gson gson = new Gson();

    public interface ApiCallback {
        void onSuccess(PlantData data);
        void onFailure(String error);
    }

    public interface ControlCallback {
        void onSuccess(String message);
        void onFailure(String error);
    }

    public static void fetchSensorData(String serverUrl, ApiCallback callback) {
        String url = serverUrl;
        if (!serverUrl.endsWith("/data")) {
            url = serverUrl + "/data";
        }

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "请求失败: " + e.getMessage());
                callback.onFailure("网络请求失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "收到响应: " + jsonData);

                    try {
                        JsonObject jsonObject = gson.fromJson(jsonData, JsonObject.class);
                        PlantData data = parsePlantData(jsonObject);
                        callback.onSuccess(data);
                    } catch (Exception e) {
                        Log.e(TAG, "JSON解析失败: " + e.getMessage());
                        callback.onFailure("数据解析失败: " + e.getMessage());
                    }
                } else {
                    callback.onFailure("HTTP错误: " + response.code());
                }
                response.close();
            }
        });
    }

    private static PlantData parsePlantData(JsonObject jsonObject) {
        PlantData data = new PlantData();
        data.setTemperature(jsonObject.has("temperature") && !jsonObject.get("temperature").isJsonNull() ? jsonObject.get("temperature").getAsFloat() : 0f);
        data.setHumidity(jsonObject.has("humidity") && !jsonObject.get("humidity").isJsonNull() ? jsonObject.get("humidity").getAsFloat() : 0f);
        data.setLightLevel(jsonObject.has("lightLevel") && !jsonObject.get("lightLevel").isJsonNull() ? jsonObject.get("lightLevel").getAsFloat() : 0f);
        data.setLightStatus(jsonObject.has("lightStatus") && !jsonObject.get("lightStatus").isJsonNull() ? jsonObject.get("lightStatus").getAsString() : "OFF");
        data.setLightSensorStatus(jsonObject.has("lightSensorStatus") && !jsonObject.get("lightSensorStatus").isJsonNull() ? jsonObject.get("lightSensorStatus").getAsString() : "normal");
        data.setLightAutoMode(jsonObject.has("lightAutoMode") && !jsonObject.get("lightAutoMode").isJsonNull() && jsonObject.get("lightAutoMode").getAsBoolean());
        data.setLightThreshold(jsonObject.has("lightThreshold") && !jsonObject.get("lightThreshold").isJsonNull() ? jsonObject.get("lightThreshold").getAsInt() : 500);
        data.setLightDuration(jsonObject.has("lightDuration") && !jsonObject.get("lightDuration").isJsonNull() ? jsonObject.get("lightDuration").getAsInt() : 60);
        data.setSoilMoistureRaw(jsonObject.has("soilMoistureRaw") && !jsonObject.get("soilMoistureRaw").isJsonNull() ? jsonObject.get("soilMoistureRaw").getAsInt() : 0);
        data.setSoilMoisturePercent(jsonObject.has("soilMoisturePercent") && !jsonObject.get("soilMoisturePercent").isJsonNull() ? jsonObject.get("soilMoisturePercent").getAsInt() : 0);
        data.setSoilStatus(jsonObject.has("soilStatus") && !jsonObject.get("soilStatus").isJsonNull() ? jsonObject.get("soilStatus").getAsString() : "normal");
        data.setPumpStatus(jsonObject.has("pumpStatus") && !jsonObject.get("pumpStatus").isJsonNull() ? jsonObject.get("pumpStatus").getAsString() : "OFF");
        data.setPumpAutoMode(jsonObject.has("pumpAutoMode") && !jsonObject.get("pumpAutoMode").isJsonNull() && jsonObject.get("pumpAutoMode").getAsBoolean());
        data.setPumpThreshold(jsonObject.has("pumpThreshold") && !jsonObject.get("pumpThreshold").isJsonNull() ? jsonObject.get("pumpThreshold").getAsInt() : 30);
        data.setPumpDuration(jsonObject.has("pumpDuration") && !jsonObject.get("pumpDuration").isJsonNull() ? jsonObject.get("pumpDuration").getAsInt() : 5000);
        data.setClimateStatus(jsonObject.has("climateStatus") && !jsonObject.get("climateStatus").isJsonNull() ? jsonObject.get("climateStatus").getAsString() : "OFF");
        data.setClimateAutoMode(jsonObject.has("climateAutoMode") && !jsonObject.get("climateAutoMode").isJsonNull() && jsonObject.get("climateAutoMode").getAsBoolean());
        data.setTempMinThreshold(jsonObject.has("tempMinThreshold") && !jsonObject.get("tempMinThreshold").isJsonNull() ? jsonObject.get("tempMinThreshold").getAsFloat() : 18.0f);
        data.setTempMaxThreshold(jsonObject.has("tempMaxThreshold") && !jsonObject.get("tempMaxThreshold").isJsonNull() ? jsonObject.get("tempMaxThreshold").getAsFloat() : 28.0f);
        data.setHumidityMinThreshold(jsonObject.has("humidityMinThreshold") && !jsonObject.get("humidityMinThreshold").isJsonNull() ? jsonObject.get("humidityMinThreshold").getAsFloat() : 40.0f);
        data.setHumidityMaxThreshold(jsonObject.has("humidityMaxThreshold") && !jsonObject.get("humidityMaxThreshold").isJsonNull() ? jsonObject.get("humidityMaxThreshold").getAsFloat() : 70.0f);
        data.setClimateDuration(jsonObject.has("climateDuration") && !jsonObject.get("climateDuration").isJsonNull() ? jsonObject.get("climateDuration").getAsInt() : 30000);
        data.setTimestamp(jsonObject.has("timestamp") && !jsonObject.get("timestamp").isJsonNull() ? jsonObject.get("timestamp").getAsLong() : 0);
        data.setIp(jsonObject.has("ip") && !jsonObject.get("ip").isJsonNull() ? jsonObject.get("ip").getAsString() : "未知");
        data.setStatus(jsonObject.has("status") && !jsonObject.get("status").isJsonNull() ? jsonObject.get("status").getAsString() : "success");
        return data;
    }

    public static void controlPump(String serverUrl, String action, ControlCallback callback) {
        String url = serverUrl + "/control/pump/" + action;

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "控制请求失败: " + e.getMessage());
                callback.onFailure("控制请求失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "控制响应: " + jsonData);
                    try {
                        JsonObject jsonObject = gson.fromJson(jsonData, JsonObject.class);
                        String message = jsonObject.has("message") ? jsonObject.get("message").getAsString() : "操作成功";
                        callback.onSuccess(message);
                    } catch (Exception e) {
                        callback.onSuccess("操作成功");
                    }
                } else {
                    callback.onFailure("HTTP错误: " + response.code());
                }
                response.close();
            }
        });
    }

    public static void setPumpThreshold(String serverUrl, int value, ControlCallback callback) {
        String url = serverUrl + "/control/pump/threshold?value=" + value;

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "设置阈值请求失败: " + e.getMessage());
                callback.onFailure("设置失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "设置阈值响应: " + jsonData);
                    try {
                        JsonObject jsonObject = gson.fromJson(jsonData, JsonObject.class);
                        String message = jsonObject.has("message") ? jsonObject.get("message").getAsString() : "设置成功";
                        callback.onSuccess(message);
                    } catch (Exception e) {
                        callback.onSuccess("设置成功");
                    }
                } else {
                    callback.onFailure("HTTP错误: " + response.code());
                }
                response.close();
            }
        });
    }

    public static void setPumpDuration(String serverUrl, int value, ControlCallback callback) {
        String url = serverUrl + "/control/pump/duration?value=" + value;

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "设置时长请求失败: " + e.getMessage());
                callback.onFailure("设置失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "设置时长响应: " + jsonData);
                    try {
                        JsonObject jsonObject = gson.fromJson(jsonData, JsonObject.class);
                        String message = jsonObject.has("message") ? jsonObject.get("message").getAsString() : "设置成功";
                        callback.onSuccess(message);
                    } catch (Exception e) {
                        callback.onSuccess("设置成功");
                    }
                } else {
                    callback.onFailure("HTTP错误: " + response.code());
                }
                response.close();
            }
        });
    }

    public static void turnOnPump(String serverUrl, ControlCallback callback) {
        controlPump(serverUrl, "on", callback);
    }

    public static void turnOffPump(String serverUrl, ControlCallback callback) {
        controlPump(serverUrl, "off", callback);
    }

    public static void enableAutoMode(String serverUrl, ControlCallback callback) {
        controlPump(serverUrl, "auto", callback);
    }

    public static void disableAutoMode(String serverUrl, ControlCallback callback) {
        controlPump(serverUrl, "manual", callback);
    }

    public static void controlLight(String serverUrl, String action, ControlCallback callback) {
        String url = serverUrl + "/control/light/" + action;

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "控制请求失败: " + e.getMessage());
                callback.onFailure("控制请求失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "控制响应: " + jsonData);
                    try {
                        JsonObject jsonObject = gson.fromJson(jsonData, JsonObject.class);
                        String message = jsonObject.has("message") ? jsonObject.get("message").getAsString() : "操作成功";
                        callback.onSuccess(message);
                    } catch (Exception e) {
                        callback.onSuccess("操作成功");
                    }
                } else {
                    callback.onFailure("HTTP错误: " + response.code());
                }
                response.close();
            }
        });
    }

    public static void turnOnLight(String serverUrl, ControlCallback callback) {
        controlLight(serverUrl, "on", callback);
    }

    public static void turnOffLight(String serverUrl, ControlCallback callback) {
        controlLight(serverUrl, "off", callback);
    }

    public static void enableLightAutoMode(String serverUrl, ControlCallback callback) {
        controlLight(serverUrl, "auto", callback);
    }

    public static void disableLightAutoMode(String serverUrl, ControlCallback callback) {
        controlLight(serverUrl, "manual", callback);
    }

    public static void setLightThreshold(String serverUrl, int value, ControlCallback callback) {
        String url = serverUrl + "/control/light/threshold?value=" + value;

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "设置阈值请求失败: " + e.getMessage());
                callback.onFailure("设置失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "设置阈值响应: " + jsonData);
                    try {
                        JsonObject jsonObject = gson.fromJson(jsonData, JsonObject.class);
                        String message = jsonObject.has("message") ? jsonObject.get("message").getAsString() : "设置成功";
                        callback.onSuccess(message);
                    } catch (Exception e) {
                        callback.onSuccess("设置成功");
                    }
                } else {
                    callback.onFailure("HTTP错误: " + response.code());
                }
                response.close();
            }
        });
    }

    public static void setLightDuration(String serverUrl, int value, ControlCallback callback) {
        String url = serverUrl + "/control/light/duration?value=" + value;

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "设置时长请求失败: " + e.getMessage());
                callback.onFailure("设置失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "设置时长响应: " + jsonData);
                    try {
                        JsonObject jsonObject = gson.fromJson(jsonData, JsonObject.class);
                        String message = jsonObject.has("message") ? jsonObject.get("message").getAsString() : "设置成功";
                        callback.onSuccess(message);
                    } catch (Exception e) {
                        callback.onSuccess("设置成功");
                    }
                } else {
                    callback.onFailure("HTTP错误: " + response.code());
                }
                response.close();
            }
        });
    }

    public static void controlClimate(String serverUrl, String action, ControlCallback callback) {
        String url = serverUrl + "/control/climate/" + action;

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "控制请求失败: " + e.getMessage());
                callback.onFailure("控制请求失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "控制响应: " + jsonData);
                    try {
                        JsonObject jsonObject = gson.fromJson(jsonData, JsonObject.class);
                        String message = jsonObject.has("message") ? jsonObject.get("message").getAsString() : "操作成功";
                        callback.onSuccess(message);
                    } catch (Exception e) {
                        callback.onSuccess("操作成功");
                    }
                } else {
                    callback.onFailure("HTTP错误: " + response.code());
                }
                response.close();
            }
        });
    }

    public static void turnOnClimate(String serverUrl, ControlCallback callback) {
        controlClimate(serverUrl, "on", callback);
    }

    public static void turnOffClimate(String serverUrl, ControlCallback callback) {
        controlClimate(serverUrl, "off", callback);
    }

    public static void enableClimateAutoMode(String serverUrl, ControlCallback callback) {
        controlClimate(serverUrl, "auto", callback);
    }

    public static void disableClimateAutoMode(String serverUrl, ControlCallback callback) {
        controlClimate(serverUrl, "manual", callback);
    }

    public static void setTempRange(String serverUrl, float min, float max, ControlCallback callback) {
        String url = serverUrl + "/control/climate/temp-range?min=" + min + "&max=" + max;

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "设置温度范围请求失败: " + e.getMessage());
                callback.onFailure("设置失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "设置温度范围响应: " + jsonData);
                    try {
                        JsonObject jsonObject = gson.fromJson(jsonData, JsonObject.class);
                        String message = jsonObject.has("message") ? jsonObject.get("message").getAsString() : "设置成功";
                        callback.onSuccess(message);
                    } catch (Exception e) {
                        callback.onSuccess("设置成功");
                    }
                } else {
                    callback.onFailure("HTTP错误: " + response.code());
                }
                response.close();
            }
        });
    }

    public static void setHumidityRange(String serverUrl, float min, float max, ControlCallback callback) {
        String url = serverUrl + "/control/climate/humidity-range?min=" + min + "&max=" + max;

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "设置湿度范围请求失败: " + e.getMessage());
                callback.onFailure("设置失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "设置湿度范围响应: " + jsonData);
                    try {
                        JsonObject jsonObject = gson.fromJson(jsonData, JsonObject.class);
                        String message = jsonObject.has("message") ? jsonObject.get("message").getAsString() : "设置成功";
                        callback.onSuccess(message);
                    } catch (Exception e) {
                        callback.onSuccess("设置成功");
                    }
                } else {
                    callback.onFailure("HTTP错误: " + response.code());
                }
                response.close();
            }
        });
    }

    public static void setClimateDuration(String serverUrl, int value, ControlCallback callback) {
        String url = serverUrl + "/control/climate/duration?value=" + value;

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "设置时长请求失败: " + e.getMessage());
                callback.onFailure("设置失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String jsonData = response.body().string();
                    Log.d(TAG, "设置时长响应: " + jsonData);
                    try {
                        JsonObject jsonObject = gson.fromJson(jsonData, JsonObject.class);
                        String message = jsonObject.has("message") ? jsonObject.get("message").getAsString() : "设置成功";
                        callback.onSuccess(message);
                    } catch (Exception e) {
                        callback.onSuccess("设置成功");
                    }
                } else {
                    callback.onFailure("HTTP错误: " + response.code());
                }
                response.close();
            }
        });
    }
}
