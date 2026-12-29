package com.graduationproject.homeplantcare;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.Description;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.highlight.Highlight;
import com.google.android.material.button.MaterialButton;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryDataFragment extends Fragment {
    private LineChart tempChart;
    private LineChart humidityChart;
    private LineChart soilChart;
    private LineChart lightChart;
    private TextView emptyTextView;
    private MaterialButton backButton;
    private PlantDatabaseHelper dbHelper;
    private PlantDataDao plantDataDao;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_history_data, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        initViews(view);
        dbHelper = new PlantDatabaseHelper(requireContext());
        plantDataDao = new PlantDataDao(dbHelper);
    }

    @Override
    public void onResume() {
        super.onResume();
        // 每次进入页面时刷新数据
        loadHistoryData();
    }

    private void initViews(View view) {
        tempChart = view.findViewById(R.id.tempChart);
        humidityChart = view.findViewById(R.id.humidityChart);
        soilChart = view.findViewById(R.id.soilChart);
        lightChart = view.findViewById(R.id.lightChart);
        emptyTextView = view.findViewById(R.id.emptyTextView);
        backButton = view.findViewById(R.id.backButton);

        backButton.setOnClickListener(v -> {
            if (getActivity() != null) {
                getActivity().getSupportFragmentManager().popBackStack();
            }
        });
    }

    private void loadHistoryData() {
        List<PlantDataDao.HistoryData> dataList = plantDataDao.getHistoryDataWithTimestamp();

        if (dataList.isEmpty()) {
            emptyTextView.setVisibility(View.VISIBLE);
            tempChart.setVisibility(View.GONE);
            humidityChart.setVisibility(View.GONE);
            soilChart.setVisibility(View.GONE);
            lightChart.setVisibility(View.GONE);
            return;
        }

        emptyTextView.setVisibility(View.GONE);
        tempChart.setVisibility(View.VISIBLE);
        humidityChart.setVisibility(View.VISIBLE);
        soilChart.setVisibility(View.VISIBLE);
        lightChart.setVisibility(View.VISIBLE);

        final List<String> labels = new ArrayList<>();
        for (PlantDataDao.HistoryData data : dataList) {
            labels.add(formatTimestamp(data.getTimestamp()));
        }

        setupTempChart(dataList, labels);
        setupHumidityChart(dataList, labels);
        setupSoilChart(dataList, labels);
        setupLightChart(dataList, labels);
    }

    private void setupTempChart(List<PlantDataDao.HistoryData> dataList, List<String> labels) {
        ArrayList<Entry> entries = new ArrayList<>();
        ArrayList<Entry> minThresholdEntries = new ArrayList<>();
        ArrayList<Entry> maxThresholdEntries = new ArrayList<>();

        for (int i = 0; i < dataList.size(); i++) {
            entries.add(new Entry(i, dataList.get(i).getTemperature()));
            float tempMin = dataList.get(i).getTempMinThreshold();
            float tempMax = dataList.get(i).getTempMaxThreshold();
            if (tempMin > 0) {
                minThresholdEntries.add(new Entry(i, tempMin));
            }
            if (tempMax > 0) {
                maxThresholdEntries.add(new Entry(i, tempMax));
            }
        }

        LineDataSet dataSet = new LineDataSet(entries, "环境温度 (°C)");
        dataSet.setColor(getResources().getColor(android.R.color.holo_red_light));
        dataSet.setLineWidth(2f);
        dataSet.setCircleRadius(1.5f);
        dataSet.setDrawValues(false);

        LineData lineData = new LineData(dataSet);

        if (!minThresholdEntries.isEmpty()) {
            LineDataSet minThresholdSet = new LineDataSet(minThresholdEntries, "适宜温度下限");
            minThresholdSet.setColor(getResources().getColor(android.R.color.holo_blue_dark));
            minThresholdSet.setLineWidth(2f);
            minThresholdSet.setCircleRadius(1f);
            minThresholdSet.setDrawValues(false);
            minThresholdSet.enableDashedLine(10f, 5f, 0f);
            lineData.addDataSet(minThresholdSet);
        }

        if (!maxThresholdEntries.isEmpty()) {
            LineDataSet maxThresholdSet = new LineDataSet(maxThresholdEntries, "适宜温度上限");
            maxThresholdSet.setColor(getResources().getColor(android.R.color.holo_orange_dark));
            maxThresholdSet.setLineWidth(2f);
            maxThresholdSet.setCircleRadius(1f);
            maxThresholdSet.setDrawValues(false);
            maxThresholdSet.enableDashedLine(10f, 5f, 0f);
            lineData.addDataSet(maxThresholdSet);
        }

        tempChart.setData(lineData);
        setupChartAxis(tempChart, labels, "温度 (°C)");
        tempChart.invalidate();
    }

    private void setupHumidityChart(List<PlantDataDao.HistoryData> dataList, List<String> labels) {
        ArrayList<Entry> entries = new ArrayList<>();
        ArrayList<Entry> minThresholdEntries = new ArrayList<>();
        ArrayList<Entry> maxThresholdEntries = new ArrayList<>();

        for (int i = 0; i < dataList.size(); i++) {
            entries.add(new Entry(i, dataList.get(i).getHumidity()));
            float humidityMin = dataList.get(i).getHumidityMinThreshold();
            float humidityMax = dataList.get(i).getHumidityMaxThreshold();
            if (humidityMin > 0) {
                minThresholdEntries.add(new Entry(i, humidityMin));
            }
            if (humidityMax > 0) {
                maxThresholdEntries.add(new Entry(i, humidityMax));
            }
        }

        LineDataSet dataSet = new LineDataSet(entries, "空气湿度 (%)");
        dataSet.setColor(getResources().getColor(android.R.color.holo_blue_light));
        dataSet.setLineWidth(2f);
        dataSet.setCircleRadius(1.5f);
        dataSet.setDrawValues(false);

        LineData lineData = new LineData(dataSet);

        if (!minThresholdEntries.isEmpty()) {
            LineDataSet minThresholdSet = new LineDataSet(minThresholdEntries, "适宜湿度下限");
            minThresholdSet.setColor(getResources().getColor(android.R.color.holo_purple));
            minThresholdSet.setLineWidth(2f);
            minThresholdSet.setCircleRadius(1f);
            minThresholdSet.setDrawValues(false);
            minThresholdSet.enableDashedLine(10f, 5f, 0f);
            lineData.addDataSet(minThresholdSet);
        }

        if (!maxThresholdEntries.isEmpty()) {
            LineDataSet maxThresholdSet = new LineDataSet(maxThresholdEntries, "适宜湿度上限");
            maxThresholdSet.setColor(getResources().getColor(android.R.color.holo_green_dark));
            maxThresholdSet.setLineWidth(2f);
            maxThresholdSet.setCircleRadius(1f);
            maxThresholdSet.setDrawValues(false);
            maxThresholdSet.enableDashedLine(10f, 5f, 0f);
            lineData.addDataSet(maxThresholdSet);
        }

        humidityChart.setData(lineData);
        setupChartAxis(humidityChart, labels, "湿度 (%)");
        humidityChart.invalidate();
    }

    private void setupSoilChart(List<PlantDataDao.HistoryData> dataList, List<String> labels) {
        ArrayList<Entry> entries = new ArrayList<>();
        ArrayList<Entry> minThresholdEntries = new ArrayList<>();
        ArrayList<Entry> maxThresholdEntries = new ArrayList<>();

        for (int i = 0; i < dataList.size(); i++) {
            entries.add(new Entry(i, dataList.get(i).getSoilMoisturePercent()));
            int pumpThreshold = dataList.get(i).getPumpThreshold();
            if (pumpThreshold > 0) {
                minThresholdEntries.add(new Entry(i, pumpThreshold));
                maxThresholdEntries.add(new Entry(i, pumpThreshold + 30));
            }
        }

        LineDataSet dataSet = new LineDataSet(entries, "土壤湿度 (%)");
        dataSet.setColor(getResources().getColor(android.R.color.holo_green_light));
        dataSet.setLineWidth(2f);
        dataSet.setCircleRadius(1.5f);
        dataSet.setDrawValues(false);

        LineData lineData = new LineData(dataSet);

        if (!minThresholdEntries.isEmpty()) {
            LineDataSet minThresholdSet = new LineDataSet(minThresholdEntries, "适宜湿度下限");
            minThresholdSet.setColor(getResources().getColor(android.R.color.holo_orange_dark));
            minThresholdSet.setLineWidth(2f);
            minThresholdSet.setCircleRadius(1f);
            minThresholdSet.setDrawValues(false);
            minThresholdSet.enableDashedLine(10f, 5f, 0f);
            lineData.addDataSet(minThresholdSet);
        }

        if (!maxThresholdEntries.isEmpty()) {
            LineDataSet maxThresholdSet = new LineDataSet(maxThresholdEntries, "适宜湿度上限");
            maxThresholdSet.setColor(getResources().getColor(android.R.color.holo_blue_dark));
            maxThresholdSet.setLineWidth(2f);
            maxThresholdSet.setCircleRadius(1f);
            maxThresholdSet.setDrawValues(false);
            maxThresholdSet.enableDashedLine(10f, 5f, 0f);
            lineData.addDataSet(maxThresholdSet);
        }

        soilChart.setData(lineData);
        setupChartAxis(soilChart, labels, "土壤湿度 (%)");
        soilChart.invalidate();
    }

    private void setupLightChart(List<PlantDataDao.HistoryData> dataList, List<String> labels) {
        ArrayList<Entry> entries = new ArrayList<>();
        ArrayList<Entry> minThresholdEntries = new ArrayList<>();
        ArrayList<Entry> maxThresholdEntries = new ArrayList<>();

        for (int i = 0; i < dataList.size(); i++) {
            entries.add(new Entry(i, dataList.get(i).getLightLevel()));
            int lightThreshold = dataList.get(i).getLightThreshold();
            if (lightThreshold > 0) {
                minThresholdEntries.add(new Entry(i, lightThreshold));
                maxThresholdEntries.add(new Entry(i, lightThreshold + 1000));
            }
        }

        LineDataSet dataSet = new LineDataSet(entries, "光照强度 (lux)");
        dataSet.setColor(getResources().getColor(android.R.color.holo_orange_light));
        dataSet.setLineWidth(2f);
        dataSet.setCircleRadius(1.5f);
        dataSet.setDrawValues(false);

        LineData lineData = new LineData(dataSet);

        if (!minThresholdEntries.isEmpty()) {
            LineDataSet minThresholdSet = new LineDataSet(minThresholdEntries, "适宜光照下限");
            minThresholdSet.setColor(getResources().getColor(android.R.color.holo_purple));
            minThresholdSet.setLineWidth(2f);
            minThresholdSet.setCircleRadius(1f);
            minThresholdSet.setDrawValues(false);
            minThresholdSet.enableDashedLine(10f, 5f, 0f);
            lineData.addDataSet(minThresholdSet);
        }

        if (!maxThresholdEntries.isEmpty()) {
            LineDataSet maxThresholdSet = new LineDataSet(maxThresholdEntries, "适宜光照上限");
            maxThresholdSet.setColor(getResources().getColor(android.R.color.holo_red_dark));
            maxThresholdSet.setLineWidth(2f);
            maxThresholdSet.setCircleRadius(1f);
            maxThresholdSet.setDrawValues(false);
            maxThresholdSet.enableDashedLine(10f, 5f, 0f);
            lineData.addDataSet(maxThresholdSet);
        }

        lightChart.setData(lineData);
        setupChartAxis(lightChart, labels, "光照强度 (lux)");
        lightChart.invalidate();
    }

    private void setupChartAxis(LineChart chart, List<String> labels, String description) {
        Description desc = new Description();
        desc.setText("");
        chart.setDescription(desc);

        XAxis xAxis = chart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setLabelRotationAngle(-45f);
        xAxis.setGranularity(1f);
        xAxis.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int index = (int) value;
                if (index >= 0 && index < labels.size()) {
                    return labels.get(index);
                }
                return "";
            }
        });

        YAxis leftAxis = chart.getAxisLeft();
        YAxis rightAxis = chart.getAxisRight();
        rightAxis.setEnabled(false);

        CustomMarkerView markerView = new CustomMarkerView(requireContext(), R.layout.marker_view);
        markerView.setChartView(chart);
        chart.setMarker(markerView);

        chart.setTouchEnabled(true);
        chart.setDragEnabled(true);
        chart.setScaleEnabled(true);
        chart.setPinchZoom(true);
        chart.getLegend().setEnabled(true);
    }

    private String formatTimestamp(String timestamp) {
        try {
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault());
            SimpleDateFormat outputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
            Date date = inputFormat.parse(timestamp);
            return outputFormat.format(date);
        } catch (ParseException e) {
            e.printStackTrace();
            return timestamp;
        }
    }
}
