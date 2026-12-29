package com.graduationproject.homeplantcare;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import com.graduationproject.homeplantcare.PlantDatabaseHelper;
import com.graduationproject.homeplantcare.PlantDataDao;

public class DataFragment extends Fragment {
    private TextView temperatureTextView;
    private TextView tempStatusTextView;
    private TextView tempDescTextView;
    private TextView humidityTextView;
    private TextView humiStatusTextView;
    private TextView humiDescTextView;
    private TextView lightLevelTextView;
    private TextView lightStatusTextView;
    private TextView lightDescTextView;
    private TextView soilPercentTextView;
    private TextView soilStatusTextView;
    private TextView soilDescTextView;
    private ProgressBar soilProgressBar;
    private TextView soilRawTextView;
    private TextView updateTimeTextView;
    private Button refreshButton;

    private String serverUrl = "";
    private PlantDatabaseHelper dbHelper;//
    private PlantDataDao plantDataDao;//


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
        dbHelper = new PlantDatabaseHelper(requireContext());//
        plantDataDao = new PlantDataDao(dbHelper);//
        if (!serverUrl.isEmpty()) {
            fetchData();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
    }

    @Override
    public void onPause() {
        super.onPause();
    }

    private void initViews(View view) {
        temperatureTextView = view.findViewById(R.id.temperatureTextView);
        tempStatusTextView = view.findViewById(R.id.tempStatusTextView);
        tempDescTextView = view.findViewById(R.id.tempDescTextView);
        humidityTextView = view.findViewById(R.id.humidityTextView);
        humiStatusTextView = view.findViewById(R.id.humiStatusTextView);
        humiDescTextView = view.findViewById(R.id.humiDescTextView);
        lightLevelTextView = view.findViewById(R.id.lightLevelTextView);
        lightStatusTextView = view.findViewById(R.id.lightStatusTextView);
        lightDescTextView = view.findViewById(R.id.lightDescTextView);
        soilPercentTextView = view.findViewById(R.id.soilPercentTextView);
        soilStatusTextView = view.findViewById(R.id.soilStatusTextView);
        soilDescTextView = view.findViewById(R.id.soilDescTextView);
        soilProgressBar = view.findViewById(R.id.soilProgressBar);
        soilRawTextView = view.findViewById(R.id.soilRawTextView);
        updateTimeTextView = view.findViewById(R.id.updateTimeTextView);
        refreshButton = view.findViewById(R.id.refreshButton);

        // 初始化卡片视图
        View tempCard = view.findViewById(R.id.tempCard);
        View humiCard = view.findViewById(R.id.humiCard);
        View soilCard = view.findViewById(R.id.soilCard);
        View lightCard = view.findViewById(R.id.lightCard);

        // 添加点击事件
        tempCard.setOnClickListener(v -> navigateToHistoryData());
        humiCard.setOnClickListener(v -> navigateToHistoryData());
        soilCard.setOnClickListener(v -> navigateToHistoryData());
        lightCard.setOnClickListener(v -> navigateToHistoryData());

        refreshButton.setOnClickListener(v -> {
            fetchData();
        });
    }

    private void navigateToHistoryData() {
        HistoryDataFragment historyFragment = new HistoryDataFragment();
        if (getActivity() != null) {
            getActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, historyFragment)
                    .addToBackStack(null)
                    .commit();
        }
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

        updateTempDesc(data);
        updateHumiDesc(data);
        updateSoilDesc(data);
        updateLightDesc(data);

        updateTempStatus(data);
        updateHumiStatus(data);
        updateLightStatus(data);
        updateSoilStatus(data);

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
        updateTimeTextView.setText("最后更新: " + sdf.format(new Date()));
    }

    private void updateTempDesc(PlantData data) {
        float min = data.getTempMinThreshold();
        float max = data.getTempMaxThreshold();
        tempDescTextView.setText(String.format(Locale.getDefault(), "适宜环境温度: %.0f-%.0f°C", min, max));
    }

    private void updateHumiDesc(PlantData data) {
        float min = data.getHumidityMinThreshold();
        float max = data.getHumidityMaxThreshold();
        humiDescTextView.setText(String.format(Locale.getDefault(), "适宜空气湿度: %.0f-%.0f%%", min, max));
    }

    private void updateSoilDesc(PlantData data) {
        int threshold = data.getPumpThreshold();
        int wetThreshold = threshold + 30;
        soilDescTextView.setText(String.format(Locale.getDefault(), "适宜土壤湿度: %d-%d%%", threshold, wetThreshold));
    }

    private void updateLightDesc(PlantData data) {
        int threshold = data.getLightThreshold();
        int highThreshold = threshold + 1000;
        lightDescTextView.setText(String.format(Locale.getDefault(), "适宜光照强度: %d-%dlux", threshold, highThreshold));
    }

    private void updateTempStatus(PlantData data) {
        float temp = data.getTemperature();
        float min = data.getTempMinThreshold();
        float max = data.getTempMaxThreshold();

        if (temp > max) {
            tempStatusTextView.setText("偏高");
            tempStatusTextView.setBackgroundResource(R.drawable.status_bg_hot);
            tempStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            temperatureTextView.setTextColor(Color.parseColor("#E74C3C"));
        } else if (temp < min) {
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

    private void updateHumiStatus(PlantData data) {
        float humi = data.getHumidity();
        float min = data.getHumidityMinThreshold();
        float max = data.getHumidityMaxThreshold();

        if (humi < min) {
            humiStatusTextView.setText("干燥");
            humiStatusTextView.setBackgroundResource(R.drawable.status_bg_dry);
            humiStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
            humidityTextView.setTextColor(Color.parseColor("#E74C3C"));
        } else if (humi > max) {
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

    private void updateLightStatus(PlantData data) {
        String lightSensorStatus = data.getLightSensorStatus();
        switch (lightSensorStatus) {
            case "dim":
                lightStatusTextView.setText("昏暗");
                lightStatusTextView.setBackgroundResource(R.drawable.status_bg_dim);
                lightStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                lightLevelTextView.setTextColor(Color.parseColor("#7F8C8D"));
                break;
            case "very-bright":
                lightStatusTextView.setText("过亮");
                lightStatusTextView.setBackgroundResource(R.drawable.status_bg_very_bright);
                lightStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                lightLevelTextView.setTextColor(Color.parseColor("#E74C3C"));
                break;
            default:
                lightStatusTextView.setText("光线充足");
                lightStatusTextView.setBackgroundResource(R.drawable.status_light_bg_normal);
                lightStatusTextView.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white));
                lightLevelTextView.setTextColor(Color.parseColor("#F39C12"));
                break;
        }
    }

    private void updateSoilStatus(PlantData data) {
        String soilStatus = data.getSoilStatus();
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
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
    }
}
