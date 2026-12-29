package com.graduationproject.homeplantcare;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.List;

public class SettingsFragment extends Fragment {

    private EditText serverUrlEditText;
    private Button autoDiscoverButton;
    private Button connectButton;
    private TextView statusTextView;

    private EditText nodeServerUrlEditText;
    private Button autoDiscoverNodeServerButton;
    private Button saveNodeServerButton;
    private TextView nodeServerStatusTextView;
    private ProgressBar syncProgressBar;

    private String currentServerUrl = "";
    private String currentNodeServerUrl = "";
    private boolean isConnected = false;
    private boolean isFragmentActive = false;

    private PlantDatabaseHelper dbHelper;
    private PlantDataDao plantDataDao;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        dbHelper = new PlantDatabaseHelper(requireContext());
        plantDataDao = new PlantDataDao(dbHelper);

        initViews(view);
        setupListeners();
        loadSavedServerUrl();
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
        String savedNodeUrl = prefs.getString("node_server_url", "");

        // 检查设备连接状态
        if (!savedUrl.isEmpty()) {
            if (isConnected) {
                // 验证连接是否仍然有效
                verifyConnectionStatus();
            } else {
                statusTextView.setText("连接断开");
                statusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
            }
        } else {
            statusTextView.setText("请连接设备");
            statusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
        }

        // 检查存储服务器连接状态
        if (!savedNodeUrl.isEmpty()) {
            int count = plantDataDao.getDataCount();
            // 验证存储服务器是否仍然可达
            verifyNodeServerConnectionStatus(savedNodeUrl, count);
        } else {
            nodeServerStatusTextView.setText("请配置服务器地址");
            nodeServerStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
        }
    }

    private void verifyConnectionStatus() {
        if (!isFragmentActive || getActivity() == null || TextUtils.isEmpty(currentServerUrl)) {
            return;
        }

        new Thread(() -> {
            try {
                String apiUrl = currentServerUrl + "/data";
                okhttp3.OkHttpClient client = new okhttp3.OkHttpClient.Builder()
                        .connectTimeout(2, java.util.concurrent.TimeUnit.SECONDS)
                        .readTimeout(2, java.util.concurrent.TimeUnit.SECONDS)
                        .build();

                okhttp3.Request request = new okhttp3.Request.Builder()
                        .url(apiUrl)
                        .get()
                        .addHeader("Connection", "close")
                        .build();

                okhttp3.Response response = client.newCall(request).execute();
                if (response.isSuccessful()) {
                    String body = response.body().string();
                    response.close();
                    if (body.contains("temperature") && body.contains("humidity")) {
                        // 连接仍然有效
                        if (isFragmentActive && getActivity() != null) {
                            requireActivity().runOnUiThread(() -> {
                                statusTextView.setText("连接成功");
                                statusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                            });
                        }
                        return;
                    }
                }
                response.close();
            } catch (Exception e) {
                // 连接失败
            }

            // 连接失败，更新状态
            if (isFragmentActive && getActivity() != null) {
                requireActivity().runOnUiThread(() -> {
                    isConnected = false;
                    statusTextView.setText("连接断开");
                    statusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                });
            }
        }).start();
    }

    private void verifyNodeServerConnectionStatus(String serverUrl, int localDataCount) {
        if (!isFragmentActive || getActivity() == null || TextUtils.isEmpty(serverUrl)) {
            return;
        }

        new Thread(() -> {
            try {
                String apiUrl = serverUrl + "/health";
                okhttp3.OkHttpClient client = new okhttp3.OkHttpClient.Builder()
                        .connectTimeout(2, java.util.concurrent.TimeUnit.SECONDS)
                        .readTimeout(2, java.util.concurrent.TimeUnit.SECONDS)
                        .build();

                okhttp3.Request request = new okhttp3.Request.Builder()
                        .url(apiUrl)
                        .get()
                        .addHeader("Connection", "close")
                        .build();

                okhttp3.Response response = client.newCall(request).execute();
                if (response.isSuccessful()) {
                    String body = response.body().string();
                    response.close();
                    if (body.contains("status") && body.contains("ok")) {
                        // 存储服务器仍然可达
                        if (isFragmentActive && getActivity() != null) {
                            requireActivity().runOnUiThread(() -> {
                                nodeServerStatusTextView.setText("已配置: " + serverUrl + " (本地数据: " + localDataCount + " 条)");
                                nodeServerStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                            });
                        }
                        return;
                    }
                }
                response.close();
            } catch (Exception e) {
                // 连接失败
            }

            // 存储服务器不可达，更新状态
            if (isFragmentActive && getActivity() != null) {
                requireActivity().runOnUiThread(() -> {
                    nodeServerStatusTextView.setText("服务器连接中断: " + serverUrl + " (本地数据: " + localDataCount + " 条)");
                    nodeServerStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                });
            }
        }).start();
    }

    private void initViews(View view) {
        serverUrlEditText = view.findViewById(R.id.serverUrlEditText);
        autoDiscoverButton = view.findViewById(R.id.autoDiscoverButton);
        connectButton = view.findViewById(R.id.connectButton);
        statusTextView = view.findViewById(R.id.statusTextView);

        nodeServerUrlEditText = view.findViewById(R.id.nodeServerUrlEditText);
        autoDiscoverNodeServerButton = view.findViewById(R.id.autoDiscoverNodeServerButton);
        saveNodeServerButton = view.findViewById(R.id.saveNodeServerButton);
        nodeServerStatusTextView = view.findViewById(R.id.nodeServerStatusTextView);
        syncProgressBar = view.findViewById(R.id.syncProgressBar);
    }

    private void setupListeners() {
        autoDiscoverButton.setOnClickListener(v -> autoDiscoverDevices());
        connectButton.setOnClickListener(v -> connectToServer());
        autoDiscoverNodeServerButton.setOnClickListener(v -> autoDiscoverNodeServer());
        saveNodeServerButton.setOnClickListener(v -> connectAndSyncNodeServer());
    }

    private void loadSavedServerUrl() {
        SharedPreferences prefs = requireActivity().getSharedPreferences("PlantCarePrefs", requireActivity().MODE_PRIVATE);
        String savedUrl = prefs.getString("server_url", "");
        String savedNodeUrl = prefs.getString("node_server_url", "");

        serverUrlEditText.setText(savedUrl);
        nodeServerUrlEditText.setText(savedNodeUrl);

        if (!savedUrl.isEmpty()) {
            currentServerUrl = savedUrl;
        }
        if (!savedNodeUrl.isEmpty()) {
            currentNodeServerUrl = savedNodeUrl;
            notifyNodeServerUrlChanged(savedNodeUrl);
            autoSyncFromNodeServer();
        }
    }

    private void autoSyncFromNodeServer() {
        if (TextUtils.isEmpty(currentNodeServerUrl)) {
            return;
        }

        nodeServerStatusTextView.setText("正在自动同步数据...");
        nodeServerStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));

        ApiClient.fetchHistoryData(currentNodeServerUrl, 0, new ApiClient.HistoryDataCallback() {
            @Override
            public void onSuccess(List<ApiClient.HistoryDataFromServer> dataList) {
                if (!isFragmentActive || getActivity() == null) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    // 智能同步：只插入新数据，不清理旧数据
                    int insertedCount = plantDataDao.batchInsertFromServer(dataList);
                    int count = plantDataDao.getDataCount();

                    nodeServerStatusTextView.setText("已配置: " + currentNodeServerUrl + " (本地数据: " + count + " 条)");
                    nodeServerStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                    if (insertedCount > 0) {
                        Toast.makeText(requireContext(), "数据已自动同步，新增 " + insertedCount + " 条记录", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(requireContext(), "数据已同步，无新增记录", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onFailure(String error) {
                if (!isFragmentActive || getActivity() == null) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    int count = plantDataDao.getDataCount();
                    nodeServerStatusTextView.setText("已配置: " + currentNodeServerUrl + " (本地数据: " + count + " 条)");
                    nodeServerStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                });
            }
        });
    }

    private void saveServerUrl(String url) {
        requireActivity().getSharedPreferences("PlantCarePrefs", requireActivity().MODE_PRIVATE)
                .edit()
                .putString("server_url", url)
                .apply();
    }

    private void saveNodeServerUrlToPrefs(String url) {
        requireActivity().getSharedPreferences("PlantCarePrefs", requireActivity().MODE_PRIVATE)
                .edit()
                .putString("node_server_url", url)
                .apply();
    }

    private void notifyServerUrlChanged(String url) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).onServerUrlChanged(url);
        }
    }

    private void notifyNodeServerUrlChanged(String url) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).onNodeServerUrlChanged(url);
        }
    }

    private void autoDiscoverDevices() {
        statusTextView.setText("正在搜索设备...");
        statusTextView.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));
        Toast.makeText(requireContext(), "正在搜索设备...", Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            // 首先测试AP模式默认IP
            if (testIPFast("192.168.4.1")) {
                connectSuccess("http://192.168.4.1", "AP模式");
                return;
            }

            // 并行搜索所有网段的所有IP
            String[] ipSegments = {"192.168.43", "192.168.1", "192.168.0", "192.168.4"};
            java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(ipSegments.length * 256);
            java.util.concurrent.atomic.AtomicReference<String> foundIp = new java.util.concurrent.atomic.AtomicReference<>();

            for (String segment : ipSegments) {
                for (int i = 1; i <= 256; i++) {
                    final String ip = segment + "." + i;
                    new Thread(() -> {
                        try {
                            if (!isFragmentActive || foundIp.get() != null) {
                                latch.countDown();
                                return;
                            }
                            if (testIPFast(ip)) {
                                foundIp.set(ip);
                            }
                        } finally {
                            latch.countDown();
                        }
                    }).start();
                }
            }

            try {
                // 等待所有搜索线程完成，最多等待15秒
                latch.await(15, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            String ip = foundIp.get();
            if (ip != null && isFragmentActive && getActivity() != null) {
                requireActivity().runOnUiThread(() -> {
                    connectSuccess("http://" + ip, "客户端模式");
                });
                return;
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

    private boolean testIPFast(String ip) {
        try {
            String url = "http://" + ip + "/data";

            okhttp3.OkHttpClient client = new okhttp3.OkHttpClient.Builder()
                    .connectTimeout(500, java.util.concurrent.TimeUnit.MILLISECONDS)  // 减少超时时间
                    .readTimeout(500, java.util.concurrent.TimeUnit.MILLISECONDS)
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
        }
        return false;
    }

    private void autoDiscoverNodeServer() {
        nodeServerStatusTextView.setText("正在搜索存储服务器...");
        nodeServerStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));
        Toast.makeText(requireContext(), "正在搜索存储服务器...", Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            // 测试AP模式默认IP
            if (testNodeServerIPFast("192.168.4.2")) {
                connectNodeServerSuccess("http://192.168.4.2:3000");
                return;
            }

            // 并行搜索所有网段的所有IP
            String[] ipSegments = {"192.168.43", "192.168.1", "192.168.0", "192.168.4"};
            java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(ipSegments.length * 256);
            java.util.concurrent.atomic.AtomicReference<String> foundIp = new java.util.concurrent.atomic.AtomicReference<>();

            for (String segment : ipSegments) {
                for (int i = 1; i <= 256; i++) {
                    final String ip = segment + "." + i;
                    new Thread(() -> {
                        try {
                            if (!isFragmentActive || foundIp.get() != null) {
                                latch.countDown();
                                return;
                            }
                            if (testNodeServerIPFast(ip)) {
                                foundIp.set(ip);
                            }
                        } finally {
                            latch.countDown();
                        }
                    }).start();
                }
            }

            try {
                // 等待所有搜索线程完成，最多等待15秒
                latch.await(15, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            String ip = foundIp.get();
            if (ip != null && isFragmentActive && getActivity() != null) {
                requireActivity().runOnUiThread(() -> {
                    connectNodeServerSuccess("http://" + ip + ":3000");
                });
                return;
            }

            if (!isFragmentActive || getActivity() == null) {
                return;
            }

            requireActivity().runOnUiThread(() -> {
                nodeServerStatusTextView.setText("未找到存储服务器，请手动输入地址");
                nodeServerStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                Toast.makeText(requireContext(),
                        "未自动发现存储服务器\n请手动输入服务器地址",
                        Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    private boolean testNodeServerIPFast(String ip) {
        try {
            String url = "http://" + ip + ":3000/health";  // 使用服务器健康检查接口

            okhttp3.OkHttpClient client = new okhttp3.OkHttpClient.Builder()
                    .connectTimeout(500, java.util.concurrent.TimeUnit.MILLISECONDS)  // 减少超时时间
                    .readTimeout(500, java.util.concurrent.TimeUnit.MILLISECONDS)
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
                return body.contains("status") && body.contains("ok");
            }
            response.close();
        } catch (Exception e) {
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

    private void connectNodeServerSuccess(String url) {
        if (!isFragmentActive || getActivity() == null) {
            return;
        }
        requireActivity().runOnUiThread(() -> {
            nodeServerUrlEditText.setText(url);
            nodeServerStatusTextView.setText("发现存储服务器");
            Toast.makeText(requireContext(), "发现存储服务器", Toast.LENGTH_SHORT).show();
            connectAndSyncNodeServer();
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
                    isConnected = false;
                    statusTextView.setText("连接失败: " + error);
                    statusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                    Toast.makeText(requireContext(), "连接失败: " + error, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void connectAndSyncNodeServer() {
        String nodeUrl = nodeServerUrlEditText.getText().toString().trim();

        if (TextUtils.isEmpty(nodeUrl)) {
            Toast.makeText(requireContext(), "请输入服务器地址", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!nodeUrl.startsWith("http://") && !nodeUrl.startsWith("https://")) {
            nodeUrl = "http://" + nodeUrl;
        }

        if (nodeUrl.endsWith("/")) {
            nodeUrl = nodeUrl.substring(0, nodeUrl.length() - 1);
        }

        if (!nodeUrl.matches(".*:\\d+.*")) {
            nodeUrl = nodeUrl + ":3000";
        }

        currentNodeServerUrl = nodeUrl;

        saveNodeServerButton.setEnabled(false);
        syncProgressBar.setVisibility(View.VISIBLE);
        nodeServerStatusTextView.setText("正在连接服务器并同步数据...");
        nodeServerStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_orange_dark));

        ApiClient.fetchHistoryData(currentNodeServerUrl, 0, new ApiClient.HistoryDataCallback() {
            @Override
            public void onSuccess(List<ApiClient.HistoryDataFromServer> dataList) {
                if (!isFragmentActive || getActivity() == null) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    saveNodeServerUrlToPrefs(currentNodeServerUrl);
                    notifyNodeServerUrlChanged(currentNodeServerUrl);

                    // 智能同步：只插入新数据，不清理旧数据
                    int insertedCount = plantDataDao.batchInsertFromServer(dataList);
                    int count = plantDataDao.getDataCount();

                    saveNodeServerButton.setEnabled(true);
                    syncProgressBar.setVisibility(View.GONE);
                    nodeServerStatusTextView.setText("配置成功! 本地数据: " + count + " 条");
                    nodeServerStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
                    if (insertedCount > 0) {
                        Toast.makeText(requireContext(), "配置成功，新增 " + insertedCount + " 条记录", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(requireContext(), "配置成功，无新增记录", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onFailure(String error) {
                if (!isFragmentActive || getActivity() == null) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    saveNodeServerButton.setEnabled(true);
                    syncProgressBar.setVisibility(View.GONE);
                    nodeServerStatusTextView.setText("配置失败: " + error);
                    nodeServerStatusTextView.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
                    Toast.makeText(requireContext(), "配置失败: " + error, Toast.LENGTH_LONG).show();
                });
            }
        });
    }
}
