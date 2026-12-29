package com.graduationproject.homeplantcare;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.slider.Slider;
import com.google.android.material.switchmaterial.SwitchMaterial;

public class LightFragment extends Fragment {
    private TextView lightStatusTextView;
    private TextView lightModeTextView;
    private ImageView lightIconImageView;
    private MaterialButton lightOnButton;
    private MaterialButton lightOffButton;
    private MaterialButton backButton;
    private SwitchMaterial autoModeSwitch;
    private TextView lightSuggestionTextView;
    private TextView currentLightLevelTextView;
    private TextView thresholdLightLevelTextView;
    private Slider thresholdSlider;
    private TextView thresholdValueTextView;
    private TextView durationValueTextView;
    private MaterialButton durationMinusButton;
    private MaterialButton durationPlusButton;

    private String serverUrl = "";
    private PlantData currentData;
    private int lightThreshold = 500;
    private int lightDuration = 5;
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
        return inflater.inflate(R.layout.fragment_light, container, false);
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
        lightStatusTextView = view.findViewById(R.id.lightStatusTextView);
        lightModeTextView = view.findViewById(R.id.lightModeTextView);
        lightIconImageView = view.findViewById(R.id.lightIconImageView);
        lightOnButton = view.findViewById(R.id.lightOnButton);
        lightOffButton = view.findViewById(R.id.lightOffButton);
        backButton = view.findViewById(R.id.backButton);
        autoModeSwitch = view.findViewById(R.id.autoModeSwitch);
        lightSuggestionTextView = view.findViewById(R.id.lightSuggestionTextView);
        currentLightLevelTextView = view.findViewById(R.id.currentLightLevelTextView);
        thresholdLightLevelTextView = view.findViewById(R.id.thresholdLightLevelTextView);
        thresholdSlider = view.findViewById(R.id.thresholdSlider);
        thresholdValueTextView = view.findViewById(R.id.thresholdValueTextView);
        durationValueTextView = view.findViewById(R.id.durationValueTextView);
        durationMinusButton = view.findViewById(R.id.durationMinusButton);
        durationPlusButton = view.findViewById(R.id.durationPlusButton);
    }

    private void setupListeners() {
        lightOnButton.setOnClickListener(v -> turnOnLight());
        lightOffButton.setOnClickListener(v -> turnOffLight());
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
                thresholdValueTextView.setText(threshold + " lux");
                setLightThreshold(threshold);
            }
        });

        durationMinusButton.setOnClickListener(v -> {
            if (lightDuration > 10 && !isDurationRequestInProgress) {
                lightDuration -= 10;
                durationValueTextView.setText(lightDuration + " 秒");
                setLightDuration(lightDuration);
            }
        });

        durationPlusButton.setOnClickListener(v -> {
            if (lightDuration < 600 && !isDurationRequestInProgress) {
                lightDuration += 10;
                durationValueTextView.setText(lightDuration + " 秒");
                setLightDuration(lightDuration);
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
                    lightSuggestionTextView.setText("请先在设置页面连接设备");
                    lightSuggestionTextView.setBackgroundColor(Color.parseColor("#FFEBEE"));
                    lightSuggestionTextView.setTextColor(Color.parseColor("#C62828"));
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
                        lightSuggestionTextView.setText("获取数据失败: " + error);
                        lightSuggestionTextView.setBackgroundColor(Color.parseColor("#FFEBEE"));
                        lightSuggestionTextView.setTextColor(Color.parseColor("#C62828"));
                    });
                }
            }
        });
    }

    private void updateUI(PlantData data) {
        updateLightStatus(data.isLightOn());
        lightModeTextView.setText(data.isLightAutoMode() ? "自动模式" : "手动模式");
        autoModeSwitch.setChecked(data.isLightAutoMode());

        // 实时更新光照强度数据，使用指定格式
        currentLightLevelTextView.setText(String.format(Locale.getDefault(), "%.0f lux", data.getLightLevel()));
        lightThreshold = data.getLightThreshold();
        // 服务器端返回的是毫秒，转换为秒
        lightDuration = data.getLightDuration() / 1000;

        thresholdLightLevelTextView.setText(lightThreshold + " lux");
        thresholdSlider.setValue(lightThreshold);
        thresholdValueTextView.setText(lightThreshold + " lux");
        durationValueTextView.setText(lightDuration + " 秒");

        updateSuggestion(data);

        // 始终启用自动刷新，确保光照强度数据实时更新
        if (!isAutoRefresh) {
            isAutoRefresh = true;
            autoRefreshHandler.post(autoRefreshRunnable);
        }
    }

    private void updateLightStatus(boolean isOn) {
        if (isOn) {
            lightStatusTextView.setText("ON");
            lightStatusTextView.setTextColor(Color.parseColor("#27AE60"));
            lightIconImageView.setColorFilter(Color.parseColor("#27AE60"));
            lightSuggestionTextView.setText("补光灯正在运行");
            lightSuggestionTextView.setBackgroundColor(Color.parseColor("#E8F5E9"));
            lightSuggestionTextView.setTextColor(Color.parseColor("#2E7D32"));
        } else {
            lightStatusTextView.setText("OFF");
            lightStatusTextView.setTextColor(Color.parseColor("#E74C3C"));
            lightIconImageView.setColorFilter(Color.parseColor("#E74C3C"));
        }
    }

    private void updateSuggestion(PlantData data) {
        if (data.isLightOn()) {
            lightSuggestionTextView.setText("补光灯正在运行");
            lightSuggestionTextView.setBackgroundColor(Color.parseColor("#E8F5E9"));
            lightSuggestionTextView.setTextColor(Color.parseColor("#2E7D32"));
        } else if (data.isLightAutoMode()) {
            if (data.getLightLevel() < lightThreshold) {
                lightSuggestionTextView.setText("光照不足，即将自动开启补光灯");
                lightSuggestionTextView.setBackgroundColor(Color.parseColor("#FFF3E0"));
                lightSuggestionTextView.setTextColor(Color.parseColor("#E65100"));
            } else {
                lightSuggestionTextView.setText("光照充足，无需补光");
                lightSuggestionTextView.setBackgroundColor(Color.parseColor("#E8F5E9"));
                lightSuggestionTextView.setTextColor(Color.parseColor("#2E7D32"));
            }
        } else {
            if (data.getLightLevel() < lightThreshold) {
                lightSuggestionTextView.setText("建议手动开启补光灯");
                lightSuggestionTextView.setBackgroundColor(Color.parseColor("#FFF3E0"));
                lightSuggestionTextView.setTextColor(Color.parseColor("#E65100"));
            } else {
                lightSuggestionTextView.setText("光照充足");
                lightSuggestionTextView.setBackgroundColor(Color.parseColor("#E8F5E9"));
                lightSuggestionTextView.setTextColor(Color.parseColor("#2E7D32"));
            }
        }
    }

    private void turnOnLight() {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        ApiClient.turnOnLight(url, new ApiClient.ControlCallback() {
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

    private void turnOffLight() {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        ApiClient.turnOffLight(url, new ApiClient.ControlCallback() {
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

        ApiClient.enableLightAutoMode(url, new ApiClient.ControlCallback() {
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

        ApiClient.disableLightAutoMode(url, new ApiClient.ControlCallback() {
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

    private void setLightThreshold(int value) {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        isThresholdRequestInProgress = true;
        ApiClient.setLightThreshold(url, value, new ApiClient.ControlCallback() {
            @Override
            public void onSuccess(String message) {
                isThresholdRequestInProgress = false;
                lightThreshold = value;
                if (getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        thresholdLightLevelTextView.setText(value + " lux");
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

    private void setLightDuration(int value) {
        String url = getServerUrl();
        if (url.isEmpty()) {
            Toast.makeText(requireContext(), "请先连接设备", Toast.LENGTH_SHORT).show();
            return;
        }

        // 直接发送秒数给服务器，因为服务器端期望的是秒数
        isDurationRequestInProgress = true;
        ApiClient.setLightDuration(url, value, new ApiClient.ControlCallback() {
            @Override
            public void onSuccess(String message) {
                isDurationRequestInProgress = false;
                lightDuration = value;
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
