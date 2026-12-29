package com.graduationproject.homeplantcare;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;

import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    private BottomNavigationView bottomNavigation;
    private Fragment currentFragment;

    private DataFragment dataFragment;
    private ControlFragment controlFragment;
    private SettingsFragment settingsFragment;

    private boolean isServerConnected = false;
    private String currentServerUrl = "";

    private Handler handler;
    private Runnable autoFetchRunnable;
    private PlantDataDao plantDataDao;
    private PlantDatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initFragments();
        setupBottomNavigation();

        handler = new Handler();
        dbHelper = new PlantDatabaseHelper(this);
        plantDataDao = new PlantDataDao(dbHelper);

        if (savedInstanceState == null) {
            showFragment(dataFragment);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        startAutoFetch();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopAutoFetch();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopAutoFetch();
        if (dbHelper != null) {
            dbHelper.close();
        }
    }

    private void initFragments() {
        dataFragment = new DataFragment();
        controlFragment = new ControlFragment();
        settingsFragment = new SettingsFragment();
    }

    private void setupBottomNavigation() {
        bottomNavigation = findViewById(R.id.bottomNavigation);

        bottomNavigation.setOnItemSelectedListener(item -> {
            Fragment selectedFragment = null;

            int itemId = item.getItemId();
            if (itemId == R.id.nav_data) {
                selectedFragment = dataFragment;
            } else if (itemId == R.id.nav_control) {
                selectedFragment = controlFragment;
            } else if (itemId == R.id.nav_settings) {
                selectedFragment = settingsFragment;
            }

            if (selectedFragment != null && selectedFragment != currentFragment) {
                showFragment(selectedFragment);
                return true;
            }

            return false;
        });
    }

    private void showFragment(Fragment fragment) {
        if (fragment == null) {
            return;
        }

        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();

        if (fragment == currentFragment) {
            return;
        }

        transaction.replace(R.id.fragmentContainer, fragment);
        transaction.commit();
        currentFragment = fragment;
    }

    public boolean isServerConnected() {
        return isServerConnected;
    }

    public String getCurrentServerUrl() {
        return currentServerUrl;
    }

    public void onServerUrlChanged(String url) {
        if (!TextUtils.isEmpty(url)) {
            currentServerUrl = url;
            isServerConnected = true;
            if (dataFragment != null) {
                dataFragment.setServerUrl(url);
            }
            if (controlFragment != null) {
                controlFragment.setServerUrl(url);
            }
        } else {
            isServerConnected = false;
        }
    }

    private void startAutoFetch() {
        stopAutoFetch();

        autoFetchRunnable = new Runnable() {
            @Override
            public void run() {
                if (!TextUtils.isEmpty(currentServerUrl)) {
                    fetchData();
                }
                handler.postDelayed(this, 5000);
            }
        };
        handler.postDelayed(autoFetchRunnable, 5000);
    }

    private void stopAutoFetch() {
        if (autoFetchRunnable != null) {
            handler.removeCallbacks(autoFetchRunnable);
        }
    }

    private void fetchData() {
        String url = currentServerUrl;
        if (TextUtils.isEmpty(url)) {
            return;
        }

        ApiClient.fetchSensorData(url, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(PlantData data) {
                new Thread(() -> {
                    plantDataDao.insertData(data);
                }).start();
            }

            @Override
            public void onFailure(String error) {
            }
        });
    }
}
