package com.graduationproject.homeplantcare;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.slider.Slider;
import com.google.android.material.switchmaterial.SwitchMaterial;

public class PumpFragment extends Fragment {
    private TextView pumpStatusTextView;
    private TextView pumpModeTextView;
    private ImageView pumpIconImageView;
    private MaterialButton pumpOnButton;
    private MaterialButton pumpOffButton;
    private MaterialButton backButton;
    private SwitchMaterial autoModeSwitch;
    private Slider thresholdSlider;
    private TextView thresholdValueTextView;
    private TextView durationValueTextView;
    private MaterialButton durationMinusButton;
    private MaterialButton durationPlusButton;
    private TextView currentSoilPercentTextView;
    private TextView thresholdSoilPercentTextView;
    private TextView pumpSuggestionTextView;

    private String serverUrl = "";
    private PlantData currentData;
    private int pumpDuration = 5;
    private boolean isThresholdRequestInProgress = false;
    private boolean isDurationRequestInProgress = false;
    private boolean isAutoRefresh = false;
    private android.os.Handler autoRefreshHandler;
    private Runnable autoRefreshRunnable;
    private static final int AUTO_REFRESH_INTERVAL = 3000;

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
                if (isAutoRefresh && !getServerUrl().isEmpty()) {
                    fetchData();
                    autoRefreshHandler.postDelayed(this, AUTO_REFRESH_INTERVAL);
                }
            }
        };
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_pump, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        initViews(view);
        setupListeners();
        if (!serverUrl.isEmpty()) {
            fetchData();
        }
    }

    private void initViews(View view) {
        pumpStatusTextView = view.findViewById(R.id.pumpStatusTextView);
        pumpModeTextView = view.findViewById(R.id.pumpModeTextView);
        pumpIconImageView = view.findViewById(R.id.pumpIconImageView);
        pumpOnButton = view.findViewById(R.id.pumpOnButton);
        pumpOffButton = view.findViewById(R.id.pumpOffButton);
        backButton = view.findViewById(R.id.backButton);
        autoModeSwitch = view.findViewById(R.id.autoModeSwitch);
        thresholdSlider = view.findViewById(R.id.thresholdSlider);
        thresholdValueTextView = view.findViewById(R.id.thresholdValueTextView);
        durationValueTextView = view.findViewById(R.id.durationValueTextView);
        durationMinusButton = view.findViewById(R.id.durationMinusButton);
        durationPlusButton = view.findViewById(R.id.durationPlusButton);
        currentSoilPercentTextView = view.findViewById(R.id.currentSoilPercentTextView);
        thresholdSoilPercentTextView = view.findViewById(R.id.thresholdSoilPercentTextView);
        pumpSuggestionTextView = view.findViewById(R.id.pumpSuggestionTextView);
    }

    private void setupListeners() {
        pumpOnButton.setOnClickListener(v -> turnOnPump());
        pumpOffButton.setOnClickListener(v -> turnOffPump());
        backButton.setOnClickListener(v -> navigateBack());

        autoModeSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                enableAutoMode();
            } else {
                disableAutoMode();
            }
        });

        thresholdSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (fromUser) {
                int threshold = (int) value;
                thresholdValueTextView.setText(threshold + "%");
                setPumpThreshold(threshold);
            }
        });

        durationMinusButton.setOnClickListener(v -> {
            if (pumpDuration > 1 && !isDurationRequestInProgress) {
                pumpDuration--;
                durationValueTextView.setText(pumpDuration + " 秒");
                setPumpDuration(pumpDuration);
            }
        });

        durationPlusButton.setOnClickListener(v -> {
            if (pumpDuration < 30 && !isDurationRequestInProgress) {
                pumpDuration++;
                durationValueTextView.setText(pumpDuration + " 秒");
                setPumpDuration(pumpDuration);
            }
        });
    }

    public void setServerUrl(String url) {
        this.serverUrl = url;
        if (isAdded() && getView() != null) {
            fetchData();
        }
    }

    public void refreshData() {
        fetchData();
    }

    private void fetchData() {
        String url = getServerUrl();
        if (url.isEmpty()) {
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    pumpSuggestionTextView.setText("请先在设置页面连接设备");
                    pumpSuggestionTextView.setBackgroundColor(Color.parseColor("#FFEBEE"));
                    pumpSuggestionTextView.setTextColor(Color.parseColor("#C62828"));
                });
            }
            return;
        }

        ApiClient.fetchSensorData(url, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(PlantData data) {
                if (getActivity() != null) {
                    currentData = data;
                    getActivity().runOnUiThread(() -> updateUI(data));
                }
            }

            @Override
            public void onFailure(String error) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        pumpSuggestionTextView.setText("获取数据失败: " + error);
                        pumpSuggestionTextView.setBackgroundColor(Color.parseColor("#FFEBEE"));
                        pumpSuggestionTextView.setTextColor(Color.parseColor("#C62828"));
                    });
                }
            }
        });
    }

    private void updateUI(PlantData data) {
        updatePumpStatus(data.isPumpOn());
        pumpModeTextView.setText(data.isPumpAutoMode() ? "自动模式" : "手动模式");
        autoModeSwitch.setChecked(data.isPumpAutoMode());

        thresholdSlider.setValue(data.getPumpThreshold());
        thresholdValueTextView.setText(data.getPumpThreshold() + "%");
        pumpDuration = data.getPumpDuration() / 1000;
        durationValueTextView.setText(pumpDuration + " 秒");

        currentSoilPercentTextView.setText(data.getSoilMoisturePercent() + "%");
        thresholdSoilPercentTextView.setText(data.getPumpThreshold() + "%");

        updateSuggestion(data);

        // 始终启用自动刷新，确保土壤湿度数据和阈值设置数据实时更新
        if (!isAutoRefresh) {
            isAutoRefresh = true;
            autoRefreshHandler.post(autoRefreshRunnable);
        }
    }

    private void updatePumpStatus(boolean isOn) {
        if (isOn) {
            pumpStatusTextView.setText("ON");
            pumpStatusTextView.setTextColor(Color.parseColor("#27AE60"));
            pumpIconImageView.setColorFilter(Color.parseColor("#27AE60"));
            pumpSuggestionTextView.setText("水泵正在运行");
            pumpSuggestionTextView.setBackgroundColor(Color.parseColor("#E8F5E9"));
            pumpSuggestionTextView.setTextColor(Color.parseColor("#2E7D32"));
        } else {
            pumpStatusTextView.setText("OFF");
            pumpStatusTextView.setTextColor(Color.parseColor("#E74C3C"));
            pumpIconImageView.setColorFilter(Color.parseColor("#E74C3C"));
        }
    }

    private void updateSuggestion(PlantData data) {
        if (data.isPumpOn()) {
            pumpSuggestionTextView.setText("水泵正在运行");
            pumpSuggestionTextView.setBackgroundColor(Color.parseColor("#E8F5E9"));
            pumpSuggestionTextView.setTextColor(Color.parseColor("#2E7D32"));
        } else if (data.isPumpAutoMode()) {
            if (data.getSoilMoisturePercent() < data.getPumpThreshold()) {
                pumpSuggestionTextView.setText("土壤干燥，即将自动浇水");
                pumpSuggestionTextView.setBackgroundColor(Color.parseColor("#FFF3E0"));
                pumpSuggestionTextView.setTextColor(Color.parseColor("#E65100"));
            } else {
                pumpSuggestionTextView.setText("土壤湿度正常，无需浇水");
                pumpSuggestionTextView.setBackgroundColor(Color.parseColor("#E8F5E9"));
                pumpSuggestionTextView.setTextColor(Color.parseColor("#2E7D32"));
            }
        } else {
            if (data.getSoilMoisturePercent() < data.getPumpThreshold()) {
                pumpSuggestionTextView.setText("建议手动开启水泵浇水");
                pumpSuggestionTextView.setBackgroundColor(Color.parseColor("#FFF3E0"));
                pumpSuggestionTextView.setTextColor(Color.parseColor("#E65100"));
            } else {
                pumpSuggestionTextView.setText("土壤湿度正常");
                pumpSuggestionTextView.setBackgroundColor(Color.parseColor("#E8F5E9"));
                pumpSuggestionTextView.setTextColor(Color.parseColor("#2E7D32"));
            }
        }
    }

    private void turnOnPump() {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        ApiClient.turnOnPump(url, new ApiClient.ControlCallback() {
            @Override
            public void onSuccess(String message) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        fetchData();
                    });
                }
            }

            @Override
            public void onFailure(String error) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), "开启失败: " + error, Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    private void turnOffPump() {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        ApiClient.turnOffPump(url, new ApiClient.ControlCallback() {
            @Override
            public void onSuccess(String message) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        fetchData();
                    });
                }
            }

            @Override
            public void onFailure(String error) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), "关闭失败: " + error, Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    private void enableAutoMode() {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            autoModeSwitch.setChecked(false);
            return;
        }

        ApiClient.enableAutoMode(url, new ApiClient.ControlCallback() {
            @Override
            public void onSuccess(String message) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        fetchData();
                    });
                }
            }

            @Override
            public void onFailure(String error) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), "设置失败: " + error, Toast.LENGTH_SHORT).show();
                        autoModeSwitch.setChecked(false);
                    });
                }
            }
        });
    }

    private void disableAutoMode() {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            autoModeSwitch.setChecked(true);
            return;
        }

        ApiClient.disableAutoMode(url, new ApiClient.ControlCallback() {
            @Override
            public void onSuccess(String message) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        fetchData();
                    });
                }
            }

            @Override
            public void onFailure(String error) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), "设置失败: " + error, Toast.LENGTH_SHORT).show();
                        autoModeSwitch.setChecked(true);
                    });
                }
            }
        });
    }

    private void setPumpThreshold(int value) {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        isThresholdRequestInProgress = true;
        ApiClient.setPumpThreshold(url, value, new ApiClient.ControlCallback() {
            @Override
            public void onSuccess(String message) {
                isThresholdRequestInProgress = false;
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    });
                }
            }

            @Override
            public void onFailure(String error) {
                isThresholdRequestInProgress = false;
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), "设置失败: " + error, Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    private void setPumpDuration(int value) {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        isDurationRequestInProgress = true;
        ApiClient.setPumpDuration(url, value, new ApiClient.ControlCallback() {
            @Override
            public void onSuccess(String message) {
                isDurationRequestInProgress = false;
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    });
                }
            }

            @Override
            public void onFailure(String error) {
                isDurationRequestInProgress = false;
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), "设置失败: " + error, Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        isAutoRefresh = false;
        if (autoRefreshHandler != null) {
            autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
        }
    }

    private void navigateBack() {
        if (getActivity() != null) {
            getActivity().getSupportFragmentManager().popBackStack();
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        isAutoRefresh = false;
        if (autoRefreshHandler != null) {
            autoRefreshHandler.removeCallbacks(autoRefreshRunnable);
        }
    }
}
