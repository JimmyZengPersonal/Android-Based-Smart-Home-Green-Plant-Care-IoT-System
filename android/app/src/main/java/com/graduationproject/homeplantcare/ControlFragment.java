package com.graduationproject.homeplantcare;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.android.material.card.MaterialCardView;

public class ControlFragment extends Fragment {

    private String serverUrl = "";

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
        return inflater.inflate(R.layout.fragment_control, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupListeners(view);
    }

    private void setupListeners(View view) {
        // 水泵控制模块
        MaterialCardView pumpControlCard = view.findViewById(R.id.pumpControlCard);
        pumpControlCard.setOnClickListener(v -> {
            PumpFragment pumpFragment = new PumpFragment();
            Bundle bundle = new Bundle();
            bundle.putString("server_url", getServerUrl());
            pumpFragment.setArguments(bundle);
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragmentContainer, pumpFragment)
                    .addToBackStack(null)
                    .commit();
        });

        // 补光灯控制模块
        MaterialCardView lightControlCard = view.findViewById(R.id.lightControlCard);
        lightControlCard.setOnClickListener(v -> {
            LightFragment lightFragment = new LightFragment();
            Bundle bundle = new Bundle();
            bundle.putString("server_url", getServerUrl());
            lightFragment.setArguments(bundle);
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragmentContainer, lightFragment)
                    .addToBackStack(null)
                    .commit();
        });

        // 温湿度控制器模块
        MaterialCardView climateControlCard = view.findViewById(R.id.climateControlCard);
        climateControlCard.setOnClickListener(v -> {
            ClimateFragment climateFragment = new ClimateFragment();
            Bundle bundle = new Bundle();
            bundle.putString("server_url", getServerUrl());
            climateFragment.setArguments(bundle);
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragmentContainer, climateFragment)
                    .addToBackStack(null)
                    .commit();
        });
    }

    public void setServerUrl(String url) {
        this.serverUrl = url;
    }
}

