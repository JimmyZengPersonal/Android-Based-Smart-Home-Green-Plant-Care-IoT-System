package com.graduationproject.homeplantcare;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private EditText serverUrlEditText;
    private Button connectButton;
    private Button refreshButton;
    private Button autoRefreshButton;
    private Button autoDiscoverButton;
    private TextView temperatureTextView;
    private TextView humidityTextView;
    private TextView tempStatusTextView;
    private TextView humiStatusTextView;
    private TextView serverInfoTextView;
    private TextView updateTimeTextView;
    private TextView statusTextView;
    private CardView dataCard;

    private String currentServerUrl = "";
    private boolean isConnected = false;
    private boolean isAutoRefresh = false;
    private Handler autoRefreshHandler;
    private Runnable autoRefreshRunnable;

    private static final int AUTO_REFRESH_INTERVAL = 5000; // 5秒

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        setupClickListeners();

        // 应用启动时自动尝试连接
        autoConnect();

        // 初始化自动刷新处理器
        autoRefreshHandler = new Handler();
        autoRefreshRunnable = new Runnable() {
            @Override
            public void run() {
                if (isConnected && isAutoRefresh) {
                    fetchSensorData();
                    autoRefreshHandler.postDelayed(this, AUTO_REFRESH_INTERVAL);
                }
            }
        };
    }

    private void autoConnect() {
        // 先尝试ESP32 AP模式固定IP
        String[] commonIPs = {
                "192.168.4.1",        // ESP32 AP模式默认IP
                "192.168.1.100",      // 常见路由器分配IP
                "192.168.1.101",
                "192.168.0.100",
                "192.168.0.101"
        };

        new Thread(() -> {
            for (String ip : commonIPs) {
                if (testIP(ip)) {
                    runOnUiThread(() -> {
                        serverUrlEditText.setText("http://" + ip);  // 添加http://前缀
                        connectToServer();
                    });
                    break;
                }
            }
        }).start();
    }

    private boolean testIP(String ip) {
        try {
            String url = "http://" + ip + "/data";

            okhttp3.OkHttpClient client = new okhttp3.OkHttpClient.Builder()
                    .connectTimeout(1, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(1, java.util.concurrent.TimeUnit.SECONDS)
                    .build();

            okhttp3.Request request = new okhttp3.Request.Builder()
                    .url(url)
                    .get()
                    .addHeader("Connection", "close")
                    .build();

            okhttp3.Response response = client.newCall(request).execute();
            if (response.isSuccessful()) {
                String body = response.body().string();
                response.close();
                return body.contains("temperature") && body.contains("humidity");
            }
            response.close();
        } catch (Exception e) {
            // 连接失败，忽略异常
        }
        return false;
    }

    private void autoDiscoverDevices() {
        statusTextView.setText("正在搜索设备...");
        statusTextView.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));

        new Thread(() -> {
            // 首先尝试AP模式
            if (testIP("192.168.4.1")) {
                connectSuccess("http://192.168.4.1", "AP模式");
                return;
            }

            // 然后扫描常见客户端模式IP段
            String[] ipSegments = {"192.168.1", "192.168.0", "192.168.50"};

            for (String segment : ipSegments) {
                // 只扫描常见IP范围，加速搜索
                for (int i = 1; i <= 256; i++) {
                    String ip = segment + "." + i;
                    if (testIP(ip)) {
                        connectSuccess("http://" + ip, "客户端模式");
                        return;
                    }
                }
            }

            // 如果没找到
            runOnUiThread(() -> {
                statusTextView.setText("未找到设备，请手动输入IP");
                statusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                Toast.makeText(MainActivity.this,
                        "未自动发现设备\n请手动输入ESP32 IP地址",
                        Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    private void connectSuccess(String url, String mode) {
        runOnUiThread(() -> {
            serverUrlEditText.setText(url);
            statusTextView.setText("发现" + mode + "设备");
            Toast.makeText(MainActivity.this, "发现" + mode + "设备", Toast.LENGTH_SHORT).show();
            connectToServer();
        });
    }

    private void initViews() {
        serverUrlEditText = findViewById(R.id.serverUrlEditText);
        connectButton = findViewById(R.id.connectButton);
        refreshButton = findViewById(R.id.refreshButton);
        autoRefreshButton = findViewById(R.id.autoRefreshButton);
        autoDiscoverButton = findViewById(R.id.autoDiscoverButton);
        temperatureTextView = findViewById(R.id.temperatureTextView);
        humidityTextView = findViewById(R.id.humidityTextView);
        tempStatusTextView = findViewById(R.id.tempStatusTextView);
        humiStatusTextView = findViewById(R.id.humiStatusTextView);
        serverInfoTextView = findViewById(R.id.serverInfoTextView);
        updateTimeTextView = findViewById(R.id.updateTimeTextView);
        statusTextView = findViewById(R.id.statusTextView);
        dataCard = findViewById(R.id.dataCard);

        // 初始状态
        dataCard.setAlpha(0.5f);
        refreshButton.setEnabled(false);
        autoRefreshButton.setEnabled(false);
    }

    private void setupClickListeners() {
        connectButton.setOnClickListener(v -> connectToServer());
        refreshButton.setOnClickListener(v -> fetchSensorData());
        autoRefreshButton.setOnClickListener(v -> toggleAutoRefresh());

        // 添加自动发现按钮监听
        if (autoDiscoverButton != null) {
            autoDiscoverButton.setOnClickListener(v -> autoDiscoverDevices());
        }
    }

    private void connectToServer() {
        String serverUrl = serverUrlEditText.getText().toString().trim();

        if (TextUtils.isEmpty(serverUrl)) {
            Toast.makeText(this, "请输入服务器地址", Toast.LENGTH_SHORT).show();
            return;
        }

        // 确保URL格式正确
        if (!serverUrl.startsWith("http://") && !serverUrl.startsWith("https://")) {
            serverUrl = "http://" + serverUrl;
        }

        // 移除末尾的斜杠
        if (serverUrl.endsWith("/")) {
            serverUrl = serverUrl.substring(0, serverUrl.length() - 1);
        }

        currentServerUrl = serverUrl;

        // 测试连接
        testConnection();
    }

    private void testConnection() {
        statusTextView.setText("正在连接服务器...");
        statusTextView.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));

        String apiUrl = currentServerUrl + "/data";

        ApiClient.fetchSensorData(apiUrl, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(PlantData data) {
                runOnUiThread(() -> {
                    isConnected = true;
                    dataCard.setAlpha(1.0f);
                    refreshButton.setEnabled(true);
                    autoRefreshButton.setEnabled(true);
                    serverInfoTextView.setText("服务器: " + data.getIp());
                    statusTextView.setText("连接成功");
                    statusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));

                    // 显示测试数据
                    updateUI(data);

                    Toast.makeText(MainActivity.this, "服务器连接成功", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onFailure(String error) {
                runOnUiThread(() -> {
                    statusTextView.setText("连接失败: " + error);
                    statusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                    Toast.makeText(MainActivity.this, "连接失败: " + error, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void fetchSensorData() {
        if (!isConnected || TextUtils.isEmpty(currentServerUrl)) {
            Toast.makeText(this, "请先连接服务器", Toast.LENGTH_SHORT).show();
            return;
        }

        statusTextView.setText("正在获取数据...");
        statusTextView.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));

        String apiUrl = currentServerUrl + "/data";

        ApiClient.fetchSensorData(apiUrl, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(PlantData data) {
                runOnUiThread(() -> {
                    updateUI(data);
                    statusTextView.setText("数据更新成功");
                    statusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                });
            }

            @Override
            public void onFailure(String error) {
                runOnUiThread(() -> {
                    statusTextView.setText("获取失败: " + error);
                    statusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                    Toast.makeText(MainActivity.this, "获取数据失败: " + error, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void updateUI(PlantData data) {
        // 更新温度
        temperatureTextView.setText(String.format(Locale.getDefault(), "%.1f °C", data.getTemperature()));

        // 更新湿度
        humidityTextView.setText(String.format(Locale.getDefault(), "%.1f %%", data.getHumidity()));

        // 更新状态指示
        updateStatusIndicators(data);

        // 更新服务器信息
        serverInfoTextView.setText("服务器: " + data.getIp());

        // 更新时间
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        String currentTime = sdf.format(new Date());
        updateTimeTextView.setText("最后更新: " + currentTime);
    }

    private void updateStatusIndicators(PlantData data) {
        // 温度状态
        String tempStatus = getTemperatureStatus(data.getTemperature());
        tempStatusTextView.setText(tempStatus);

        // 湿度状态
        String humiStatus = getHumidityStatus(data.getHumidity());
        humiStatusTextView.setText(humiStatus);
    }

    private String getTemperatureStatus(float temperature) {
        if (temperature < 15) {
            tempStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_blue_dark));
            return "偏低";
        } else if (temperature > 30) {
            tempStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
            return "偏高";
        } else {
            tempStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
            return "正常";
        }
    }

    private String getHumidityStatus(float humidity) {
        if (humidity < 30) {
            humiStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
            return "干燥";
        } else if (humidity > 80) {
            humiStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_blue_dark));
            return "潮湿";
        } else {
            humiStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
            return "舒适";
        }
    }

    private void toggleAutoRefresh() {
        isAutoRefresh = !isAutoRefresh;

        if (isAutoRefresh) {
            autoRefreshButton.setText("⏹️ 停止刷新");
            autoRefreshButton.setBackgroundTintList(getResources().getColorStateList(android.R.color.holo_red_light));
            statusTextView.setText("自动刷新已开启");

            // 开始自动刷新
            autoRefreshHandler.postDelayed(autoRefreshRunnable, AUTO_REFRESH_INTERVAL);
            Toast.makeText(this, "自动刷新已开启", Toast.LENGTH_SHORT).show();
        } else {
            autoRefreshButton.setText("⏱️ 自动刷新");
            autoRefreshButton.setBackgroundTintList(getResources().getColorStateList(android.R.color.holo_purple));
            statusTextView.setText("自动刷新已停止");

            // 停止自动刷新
            autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
            Toast.makeText(this, "自动刷新已停止", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // 清理Handler，防止内存泄漏
        if (autoRefreshHandler != null) {
            autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
        }
    }
}
