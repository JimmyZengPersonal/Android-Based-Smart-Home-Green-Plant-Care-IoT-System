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
import java.util.Locale;

public class ClimateFragment extends Fragment {
    private TextView currentTempTextView;
    private TextView tempRangeTextView;
    private TextView tempStatusTextView;
    private TextView currentHumidityTextView;
    private TextView humidityRangeTextView;
    private TextView humidityStatusTextView;
    private TextView climateStatusTextView;
    private TextView climateModeTextView;
    private ImageView climateIconImageView;
    private MaterialButton climateOnButton;
    private MaterialButton climateOffButton;
    private MaterialButton backButton;
    private SwitchMaterial autoModeSwitch;
    private Slider tempMinSlider;
    private Slider tempMaxSlider;
    private Slider humidityMinSlider;
    private Slider humidityMaxSlider;
    private TextView tempMinValueTextView;
    private TextView tempMaxValueTextView;
    private TextView humidityMinValueTextView;
    private TextView humidityMaxValueTextView;
    private TextView durationValueTextView;
    private MaterialButton durationMinusButton;
    private MaterialButton durationPlusButton;

    private String serverUrl = "";
    private PlantData currentData;
    private float tempMinThreshold = 18.0f;
    private float tempMaxThreshold = 28.0f;
    private float humidityMinThreshold = 40.0f;
    private float humidityMaxThreshold = 70.0f;
    private int climateDuration = 30;
    private boolean isTempRangeRequestInProgress = false;
    private boolean isHumidityRangeRequestInProgress = false;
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
        return inflater.inflate(R.layout.fragment_climate, container, false);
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
        currentTempTextView = view.findViewById(R.id.currentTempTextView);
        tempRangeTextView = view.findViewById(R.id.tempRangeTextView);
        tempStatusTextView = view.findViewById(R.id.tempStatusTextView);
        currentHumidityTextView = view.findViewById(R.id.currentHumidityTextView);
        humidityRangeTextView = view.findViewById(R.id.humidityRangeTextView);
        humidityStatusTextView = view.findViewById(R.id.humidityStatusTextView);
        climateStatusTextView = view.findViewById(R.id.climateStatusTextView);
        climateModeTextView = view.findViewById(R.id.climateModeTextView);
        climateIconImageView = view.findViewById(R.id.climateIconImageView);
        climateOnButton = view.findViewById(R.id.climateOnButton);
        climateOffButton = view.findViewById(R.id.climateOffButton);
        backButton = view.findViewById(R.id.backButton);
        autoModeSwitch = view.findViewById(R.id.autoModeSwitch);
        tempMinSlider = view.findViewById(R.id.tempMinSlider);
        tempMaxSlider = view.findViewById(R.id.tempMaxSlider);
        humidityMinSlider = view.findViewById(R.id.humidityMinSlider);
        humidityMaxSlider = view.findViewById(R.id.humidityMaxSlider);
        tempMinValueTextView = view.findViewById(R.id.tempMinValueTextView);
        tempMaxValueTextView = view.findViewById(R.id.tempMaxValueTextView);
        humidityMinValueTextView = view.findViewById(R.id.humidityMinValueTextView);
        humidityMaxValueTextView = view.findViewById(R.id.humidityMaxValueTextView);
        durationValueTextView = view.findViewById(R.id.durationValueTextView);
        durationMinusButton = view.findViewById(R.id.durationMinusButton);
        durationPlusButton = view.findViewById(R.id.durationPlusButton);
    }

    private void setupListeners() {
        climateOnButton.setOnClickListener(v -> turnOnClimate());
        climateOffButton.setOnClickListener(v -> turnOffClimate());
        backButton.setOnClickListener(v -> navigateBack());

        autoModeSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                enableAutoMode();
            } else {
                disableAutoMode();
            }
        });

        tempMinSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (fromUser) {
                float min = value;
                float max = tempMaxSlider.getValue();
                if (min < max) {
                    tempMinValueTextView.setText(String.format(Locale.getDefault(), "%.0f℃", min));
                    setTempRange(min, max);
                } else {
                    tempMinSlider.setValue(tempMinThreshold);
                }
            }
        });

        tempMaxSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (fromUser) {
                float min = tempMinSlider.getValue();
                float max = value;
                if (min < max) {
                    tempMaxValueTextView.setText(String.format(Locale.getDefault(), "%.0f℃", max));
                    setTempRange(min, max);
                } else {
                    tempMaxSlider.setValue(tempMaxThreshold);
                }
            }
        });

        humidityMinSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (fromUser) {
                float min = value;
                float max = humidityMaxSlider.getValue();
                if (min < max) {
                    humidityMinValueTextView.setText(String.format(Locale.getDefault(), "%.0f%%", min));
                    setHumidityRange(min, max);
                } else {
                    humidityMinSlider.setValue(humidityMinThreshold);
                }
            }
        });

        humidityMaxSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (fromUser) {
                float min = humidityMinSlider.getValue();
                float max = value;
                if (min < max) {
                    humidityMaxValueTextView.setText(String.format(Locale.getDefault(), "%.0f%%", max));
                    setHumidityRange(min, max);
                } else {
                    humidityMaxSlider.setValue(humidityMaxThreshold);
                }
            }
        });

        durationMinusButton.setOnClickListener(v -> {
            if (climateDuration > 10 && !isDurationRequestInProgress) {
                climateDuration -= 10;
                durationValueTextView.setText(climateDuration + " 秒");
                setClimateDuration(climateDuration);
            }
        });

        durationPlusButton.setOnClickListener(v -> {
            if (climateDuration < 600 && !isDurationRequestInProgress) {
                climateDuration += 10;
                durationValueTextView.setText(climateDuration + " 秒");
                setClimateDuration(climateDuration);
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
                    tempStatusTextView.setText("请先在设置页面连接设备");
                    tempStatusTextView.setBackgroundColor(Color.parseColor("#FFEBEE"));
                    tempStatusTextView.setTextColor(Color.parseColor("#C62828"));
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
                        tempStatusTextView.setText("获取数据失败: " + error);
                        tempStatusTextView.setBackgroundColor(Color.parseColor("#FFEBEE"));
                        tempStatusTextView.setTextColor(Color.parseColor("#C62828"));
                    });
                }
            }
        });
    }

    private void updateUI(PlantData data) {
        updateClimateStatus(data.isClimateOn());
        climateModeTextView.setText(data.isClimateAutoMode() ? "自动模式" : "手动模式");
        autoModeSwitch.setChecked(data.isClimateAutoMode());

        currentTempTextView.setText(String.format(Locale.getDefault(), "%.1f℃", data.getTemperature()));
        currentHumidityTextView.setText(String.format(Locale.getDefault(), "%.1f%%", data.getHumidity()));

        tempMinThreshold = data.getTempMinThreshold();
        tempMaxThreshold = data.getTempMaxThreshold();
        humidityMinThreshold = data.getHumidityMinThreshold();
        humidityMaxThreshold = data.getHumidityMaxThreshold();
        climateDuration = data.getClimateDuration() / 1000;

        tempRangeTextView.setText(String.format(Locale.getDefault(), "%.0f-%.0f℃", tempMinThreshold, tempMaxThreshold));
        humidityRangeTextView.setText(String.format(Locale.getDefault(), "%.0f-%.0f%%", humidityMinThreshold, humidityMaxThreshold));

        tempMinSlider.setValue(tempMinThreshold);
        tempMaxSlider.setValue(tempMaxThreshold);
        humidityMinSlider.setValue(humidityMinThreshold);
        humidityMaxSlider.setValue(humidityMaxThreshold);

        tempMinValueTextView.setText(String.format(Locale.getDefault(), "%.0f℃", tempMinThreshold));
        tempMaxValueTextView.setText(String.format(Locale.getDefault(), "%.0f℃", tempMaxThreshold));
        humidityMinValueTextView.setText(String.format(Locale.getDefault(), "%.0f%%", humidityMinThreshold));
        humidityMaxValueTextView.setText(String.format(Locale.getDefault(), "%.0f%%", humidityMaxThreshold));
        durationValueTextView.setText(climateDuration + " 秒");

        updateTempStatus(data);
        updateHumidityStatus(data);

        if (!isAutoRefresh) {
            isAutoRefresh = true;
            autoRefreshHandler.post(autoRefreshRunnable);
        }
    }

    private void updateClimateStatus(boolean isOn) {
        if (isOn) {
            climateStatusTextView.setText("ON");
            climateStatusTextView.setTextColor(Color.parseColor("#27AE60"));
            climateIconImageView.setColorFilter(Color.parseColor("#27AE60"));
        } else {
            climateStatusTextView.setText("OFF");
            climateStatusTextView.setTextColor(Color.parseColor("#E74C3C"));
            climateIconImageView.setColorFilter(Color.parseColor("#E74C3C"));
        }
    }

    private void updateTempStatus(PlantData data) {
        float temp = data.getTemperature();
        if (temp < tempMinThreshold) {
            tempStatusTextView.setText("偏低");
            tempStatusTextView.setBackgroundColor(Color.parseColor("#74B9FF"));
            tempStatusTextView.setTextColor(Color.parseColor("#FFFFFF"));
        } else if (temp > tempMaxThreshold) {
            tempStatusTextView.setText("偏高");
            tempStatusTextView.setBackgroundColor(Color.parseColor("#FF7675"));
            tempStatusTextView.setTextColor(Color.parseColor("#FFFFFF"));
        } else {
            tempStatusTextView.setText("正常");
            tempStatusTextView.setBackgroundColor(Color.parseColor("#00B894"));
            tempStatusTextView.setTextColor(Color.parseColor("#FFFFFF"));
        }
    }

    private void updateHumidityStatus(PlantData data) {
        float humidity = data.getHumidity();
        if (humidity < humidityMinThreshold) {
            humidityStatusTextView.setText("干燥");
            humidityStatusTextView.setBackgroundColor(Color.parseColor("#FDCB6E"));
            humidityStatusTextView.setTextColor(Color.parseColor("#2C3E50"));
        } else if (humidity > humidityMaxThreshold) {
            humidityStatusTextView.setText("潮湿");
            humidityStatusTextView.setBackgroundColor(Color.parseColor("#0984E3"));
            humidityStatusTextView.setTextColor(Color.parseColor("#FFFFFF"));
        } else {
            humidityStatusTextView.setText("正常");
            humidityStatusTextView.setBackgroundColor(Color.parseColor("#00B894"));
            humidityStatusTextView.setTextColor(Color.parseColor("#FFFFFF"));
        }
    }

    private void turnOnClimate() {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        ApiClient.turnOnClimate(url, new ApiClient.ControlCallback() {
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

    private void turnOffClimate() {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        ApiClient.turnOffClimate(url, new ApiClient.ControlCallback() {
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

        ApiClient.enableClimateAutoMode(url, new ApiClient.ControlCallback() {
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

        ApiClient.disableClimateAutoMode(url, new ApiClient.ControlCallback() {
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

    private void setTempRange(float min, float max) {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        isTempRangeRequestInProgress = true;
        ApiClient.setTempRange(url, min, max, new ApiClient.ControlCallback() {
            @Override
            public void onSuccess(String message) {
                isTempRangeRequestInProgress = false;
                tempMinThreshold = min;
                tempMaxThreshold = max;
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        tempRangeTextView.setText(String.format(Locale.getDefault(), "%.0f-%.0f℃", min, max));
                    });
                }
            }

            @Override
            public void onFailure(String error) {
                isTempRangeRequestInProgress = false;
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), "设置失败: " + error, Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    private void setHumidityRange(float min, float max) {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        isHumidityRangeRequestInProgress = true;
        ApiClient.setHumidityRange(url, min, max, new ApiClient.ControlCallback() {
            @Override
            public void onSuccess(String message) {
                isHumidityRangeRequestInProgress = false;
                humidityMinThreshold = min;
                humidityMaxThreshold = max;
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        humidityRangeTextView.setText(String.format(Locale.getDefault(), "%.0f-%.0f%%", min, max));
                    });
                }
            }

            @Override
            public void onFailure(String error) {
                isHumidityRangeRequestInProgress = false;
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), "设置失败: " + error, Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    private void setClimateDuration(int value) {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        isDurationRequestInProgress = true;
        ApiClient.setClimateDuration(url, value, new ApiClient.ControlCallback() {
            @Override
            public void onSuccess(String message) {
                isDurationRequestInProgress = false;
                climateDuration = value;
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
