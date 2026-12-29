package com.graduationproject.homeplantcare;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class DataFragment extends Fragment {
    private TextView temperatureTextView;
    private TextView tempStatusTextView;
    private TextView humidityTextView;
    private TextView humiStatusTextView;
    private TextView lightLevelTextView;
    private TextView lightStatusTextView;
    private TextView soilPercentTextView;
    private TextView soilStatusTextView;
    private ProgressBar soilProgressBar;
    private TextView soilRawTextView;
    private TextView updateTimeTextView;

    private String serverUrl = "";
    private boolean isAutoRefresh = false;
    private android.os.Handler autoRefreshHandler;
    private Runnable autoRefreshRunnable;
    private static final int AUTO_REFRESH_INTERVAL = 5000;

    private String getServerUrl() {
        if (getActivity() != null && getActivity() instanceof MainActivity) {
            MainActivity mainActivity = (MainActivity) getActivity();
            String url = mainActivity.getCurrentServerUrl();
            if (!url.isEmpty()) {
                return url;
            }
        }
        return serverUrl;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            serverUrl = getArguments().getString("server_url", "");
        }
        autoRefreshHandler = new android.os.Handler();
        autoRefreshRunnable = new Runnable() {
            @Override
            public void run() {
                if (isAutoRefresh && !serverUrl.isEmpty()) {
                    fetchData();
                    autoRefreshHandler.postDelayed(this, AUTO_REFRESH_INTERVAL);
                }
            }
        };
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_data, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        initViews(view);
        if (!serverUrl.isEmpty()) {
            fetchData();
        }
    }

    private void initViews(View view) {
        temperatureTextView = view.findViewById(R.id.temperatureTextView);
        tempStatusTextView = view.findViewById(R.id.tempStatusTextView);
        humidityTextView = view.findViewById(R.id.humidityTextView);
        humiStatusTextView = view.findViewById(R.id.humiStatusTextView);
        lightLevelTextView = view.findViewById(R.id.lightLevelTextView);
        lightStatusTextView = view.findViewById(R.id.lightStatusTextView);
        soilPercentTextView = view.findViewById(R.id.soilPercentTextView);
        soilStatusTextView = view.findViewById(R.id.soilStatusTextView);
        soilProgressBar = view.findViewById(R.id.soilProgressBar);
        soilRawTextView = view.findViewById(R.id.soilRawTextView);
        updateTimeTextView = view.findViewById(R.id.updateTimeTextView);
    }

    public void setServerUrl(String url) {
        this.serverUrl = url;
        if (isAdded() && getView() != null) {
            if (url.isEmpty()) {
                updateTimeTextView.setText("请先在设置页面连接设备");
            } else {
                fetchData();
            }
        }
    }

    public void stopAutoRefresh() {
        isAutoRefresh = false;
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
    }

    private void fetchData() {
        String url = getServerUrl();
        if (url.isEmpty()) {
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    updateTimeTextView.setText("请先在设置页面连接设备");
                });
            }
            return;
        }

        ApiClient.fetchSensorData(url, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(PlantData data) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> updateUI(data));
                }
            }

            @Override
            public void onFailure(String error) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        updateTimeTextView.setText("获取失败: " + error);
                    });
                }
            }
        });
    }

    private void updateUI(PlantData data) {
        temperatureTextView.setText(String.format(Locale.getDefault(), "%.1f °C", data.getTemperature()));
        humidityTextView.setText(String.format(Locale.getDefault(), "%.1f %%", data.getHumidity()));
        lightLevelTextView.setText(String.format(Locale.getDefault(), "%.0f lux", data.getLightLevel()));
        soilPercentTextView.setText(String.format(Locale.getDefault(), "%d %%", data.getSoilMoisturePercent()));
        soilRawTextView.setText("ADC值: " + data.getSoilMoistureRaw());
        soilProgressBar.setProgress(data.getSoilMoisturePercent());

        updateTempStatus(data.getTemperature());
        updateHumiStatus(data.getHumidity());
        updateLightStatus(data.getLightSensorStatus());
        updateSoilStatus(data.getSoilStatus());

        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        updateTimeTextView.setText("最后更新: " + sdf.format(new Date()));
    }

    private void updateTempStatus(float temp) {
        if (temp > 28) {
            tempStatusTextView.setText("偏高");
            tempStatusTextView.setBackgroundResource(R.drawable.status_bg_hot);
            tempStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            temperatureTextView.setTextColor(Color.parseColor("#E74C3C"));
        } else if (temp < 18) {
            tempStatusTextView.setText("偏低");
            tempStatusTextView.setBackgroundResource(R.drawable.status_bg_cold);
            tempStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            temperatureTextView.setTextColor(Color.parseColor("#3F51B5"));
        } else {
            tempStatusTextView.setText("正常");
            tempStatusTextView.setBackgroundResource(R.drawable.status_temp_bg_normal);
            tempStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            temperatureTextView.setTextColor(Color.parseColor("#FF9800"));
        }
    }

    private void updateHumiStatus(float humi) {
        if (humi < 40) {
            humiStatusTextView.setText("干燥");
            humiStatusTextView.setBackgroundResource(R.drawable.status_bg_dry);
            humiStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            humidityTextView.setTextColor(Color.parseColor("#E74C3C"));
        } else if (humi > 70) {
            humiStatusTextView.setText("潮湿");
            humiStatusTextView.setBackgroundResource(R.drawable.status_bg_wet);
            humiStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            humidityTextView.setTextColor(Color.parseColor("#3F51B5"));
        } else {
            humiStatusTextView.setText("正常");
            humiStatusTextView.setBackgroundResource(R.drawable.status_bg_normal);
            humiStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            humidityTextView.setTextColor(Color.parseColor("#3498DB"));
        }
    }

    private void updateLightStatus(String lightSensorStatus) {
        switch (lightSensorStatus) {
            case "dark":
                lightStatusTextView.setText("黑暗");
                lightStatusTextView.setBackgroundResource(R.drawable.status_bg_dark);
                lightStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                lightLevelTextView.setTextColor(Color.parseColor("#2C3E50"));
                break;
            case "dim":
                lightStatusTextView.setText("昏暗");
                lightStatusTextView.setBackgroundResource(R.drawable.status_bg_dim);
                lightStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                lightLevelTextView.setTextColor(Color.parseColor("#7F8C8D"));
                break;
            case "bright":
                lightStatusTextView.setText("明亮");
                lightStatusTextView.setBackgroundResource(R.drawable.status_bg_bright);
                lightStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                lightLevelTextView.setTextColor(Color.parseColor("#F39C12"));
                break;
            case "very-bright":
                lightStatusTextView.setText("过亮");
                lightStatusTextView.setBackgroundResource(R.drawable.status_bg_very_bright);
                lightStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                lightLevelTextView.setTextColor(Color.parseColor("#E74C3C"));
                break;
            default:
                lightStatusTextView.setText("正常");
                lightStatusTextView.setBackgroundResource(R.drawable.status_bg_normal);
                lightStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                lightLevelTextView.setTextColor(Color.parseColor("#F39C12"));
                break;
        }
    }

    private void updateSoilStatus(String soilStatus) {
        switch (soilStatus) {
            case "dry":
                soilStatusTextView.setText("干燥");
                soilStatusTextView.setBackgroundResource(R.drawable.status_bg_dry);
                soilStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                soilPercentTextView.setTextColor(Color.parseColor("#E74C3C"));
                break;
            case "wet":
                soilStatusTextView.setText("潮湿");
                soilStatusTextView.setBackgroundResource(R.drawable.status_bg_wet);
                soilStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                soilPercentTextView.setTextColor(Color.parseColor("#3F51B5"));
                break;
            default:
                soilStatusTextView.setText("正常");
                soilStatusTextView.setBackgroundResource(R.drawable.status_solid_bg_normal);
                soilStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                soilPercentTextView.setTextColor(Color.parseColor("#27AE60"));
                break;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        stopAutoRefresh();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopAutoRefresh();
    }
}
