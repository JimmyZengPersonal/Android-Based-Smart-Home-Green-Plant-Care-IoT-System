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

    public static void fetchSensorData(String serverUrl, ApiCallback callback) {
        String url = serverUrl;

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
                        float temperature = jsonObject.get("temperature").getAsFloat();
                        float humidity = jsonObject.get("humidity").getAsFloat();
                        long timestamp = jsonObject.get("timestamp").getAsLong();
                        String ip = jsonObject.has("ip") ? jsonObject.get("ip").getAsString() : "未知";
                        String status = jsonObject.has("status") ? jsonObject.get("status").getAsString() : "success";

                        PlantData data = new PlantData(temperature, humidity, timestamp, ip, status);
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

    // 获取带CORS的API数据
    public static void fetchSensorDataWithCORS(String serverUrl, ApiCallback callback) {
        String url = serverUrl + "/api/data";
        fetchSensorData(url, callback);
    }
}
