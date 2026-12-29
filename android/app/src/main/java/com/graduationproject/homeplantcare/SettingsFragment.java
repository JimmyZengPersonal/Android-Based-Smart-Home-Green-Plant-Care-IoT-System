package com.graduationproject.homeplantcare;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

public class SettingsFragment extends Fragment {

    private EditText serverUrlEditText;
    private Button autoDiscoverButton;
    private Button connectButton;
    private TextView statusTextView;

    private String currentServerUrl = "";
    private boolean isConnected = false;
    private boolean isAutoRefresh = false;
    private boolean isFragmentActive = false;
    private Handler autoRefreshHandler;
    private Runnable autoRefreshRunnable;

    private static final int AUTO_REFRESH_INTERVAL = 5000;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initViews(view);
        setupListeners();
        loadSavedServerUrl();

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

    @Override
    public void onResume() {
        super.onResume();
        isFragmentActive = true;
        updateConnectionStatusDisplay();
    }

    @Override
    public void onPause() {
        super.onPause();
        isFragmentActive = false;
    }

    private void updateConnectionStatusDisplay() {
        if (!isFragmentActive || getActivity() == null) {
            return;
        }
        SharedPreferences prefs = requireActivity().getSharedPreferences("PlantCarePrefs", requireActivity().MODE_PRIVATE);
        String savedUrl = prefs.getString("server_url", "");

        if (!savedUrl.isEmpty() && isConnected) {
            statusTextView.setText("连接成功");
            statusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
        } else if (savedUrl.isEmpty()) {
            statusTextView.setText("请连接设备");
            statusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
        }
    }

    private void initViews(View view) {
        serverUrlEditText = view.findViewById(R.id.serverUrlEditText);
        autoDiscoverButton = view.findViewById(R.id.autoDiscoverButton);
        connectButton = view.findViewById(R.id.connectButton);
        statusTextView = view.findViewById(R.id.statusTextView);
    }

    private void setupListeners() {
        autoDiscoverButton.setOnClickListener(v -> autoDiscoverDevices());
        connectButton.setOnClickListener(v -> connectToServer());
    }

    private void loadSavedServerUrl() {
        SharedPreferences prefs = requireActivity().getSharedPreferences("PlantCarePrefs", requireActivity().MODE_PRIVATE);
        String savedUrl = prefs.getString("server_url", "");
        serverUrlEditText.setText(savedUrl);

        if (!savedUrl.isEmpty()) {
            currentServerUrl = savedUrl;
        }
    }

    private void saveServerUrl(String url) {
        requireActivity().getSharedPreferences("PlantCarePrefs", requireActivity().MODE_PRIVATE)
                .edit()
                .putString("server_url", url)
                .apply();
    }

    private void notifyServerUrlChanged(String url) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).onServerUrlChanged(url);
        }
    }

    private void autoDiscoverDevices() {
        statusTextView.setText("正在搜索设备...");
        statusTextView.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));
        Toast.makeText(requireContext(), "正在搜索设备...", Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            if (testIP("192.168.4.1")) {
                connectSuccess("http://192.168.4.1", "AP模式");
                return;
            }

            String[] ipSegments = {"192.168.1", "192.168.0", "192.168.50"};

            for (String segment : ipSegments) {
                for (int i = 1; i <= 256; i++) {
                    if (!isFragmentActive) {
                        return;
                    }
                    String ip = segment + "." + i;
                    if (testIP(ip)) {
                        connectSuccess("http://" + ip, "客户端模式");
                        return;
                    }
                }
            }

            if (!isFragmentActive || getActivity() == null) {
                return;
            }

            requireActivity().runOnUiThread(() -> {
                statusTextView.setText("未找到设备，请手动输入IP");
                statusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                Toast.makeText(requireContext(),
                        "未自动发现设备\n请手动输入ESP32 IP地址",
                        Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    private boolean testIP(String ip) {
        try {
            String url = "http://" + ip + "/data";

            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(1, TimeUnit.SECONDS)
                    .readTimeout(1, TimeUnit.SECONDS)
                    .build();

            Request request = new Request.Builder()
                    .url(url)
                    .get()
                    .addHeader("Connection", "close")
                    .build();

            Response response = client.newCall(request).execute();
            if (response.isSuccessful()) {
                String body = response.body().string();
                response.close();
                return body.contains("temperature") && body.contains("humidity");
            }
            response.close();
        } catch (IOException | RuntimeException e) {
        }
        return false;
    }

    private void connectSuccess(String url, String mode) {
        if (!isFragmentActive || getActivity() == null) {
            return;
        }
        requireActivity().runOnUiThread(() -> {
            serverUrlEditText.setText(url);
            statusTextView.setText("发现" + mode + "设备");
            Toast.makeText(requireContext(), "发现" + mode + "设备", Toast.LENGTH_SHORT).show();
            connectToServer();
        });
    }

    private void connectToServer() {
        String serverUrl = serverUrlEditText.getText().toString().trim();

        if (TextUtils.isEmpty(serverUrl)) {
            Toast.makeText(requireContext(), "请输入设备地址", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!serverUrl.startsWith("http://") && !serverUrl.startsWith("https://")) {
            serverUrl = "http://" + serverUrl;
        }

        if (serverUrl.endsWith("/")) {
            serverUrl = serverUrl.substring(0, serverUrl.length() - 1);
        }

        currentServerUrl = serverUrl;
        saveServerUrl(serverUrl);
        notifyServerUrlChanged(serverUrl);

        testConnection();
    }

    private void testConnection() {
        if (!isFragmentActive || getActivity() == null) {
            return;
        }
        statusTextView.setText("正在连接设备...");
        statusTextView.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));

        String apiUrl = currentServerUrl + "/data";

        ApiClient.fetchSensorData(apiUrl, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(PlantData data) {
                if (!isFragmentActive || getActivity() == null) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    isConnected = true;
                    statusTextView.setText("连接成功");
                    statusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                    Toast.makeText(requireContext(), "设备连接成功", Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onFailure(String error) {
                if (!isFragmentActive || getActivity() == null) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    statusTextView.setText("连接失败: " + error);
                    statusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                    Toast.makeText(requireContext(), "连接失败: " + error, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void fetchSensorData() {
        if (!isFragmentActive || getActivity() == null) {
            return;
        }
        if (TextUtils.isEmpty(currentServerUrl)) {
            return;
        }

        String apiUrl = currentServerUrl + "/data";

        ApiClient.fetchSensorData(apiUrl, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(PlantData data) {
                if (!isFragmentActive || getActivity() == null) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    statusTextView.setText("数据更新成功");
                    statusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                });
            }

            @Override
            public void onFailure(String error) {
                if (!isFragmentActive || getActivity() == null) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    statusTextView.setText("获取失败: " + error);
                    statusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                });
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (autoRefreshHandler != null) {
            autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
        }
    }
}
