package com.graduationproject.homeplantcare;

public class PlantData {
    private float temperature;
    private float humidity;
    private float lightLevel;
    private String lightStatus;
    private String lightSensorStatus;
    private int soilMoistureRaw;
    private int soilMoisturePercent;
    private String soilStatus;
    private String pumpStatus;
    private boolean pumpAutoMode;
    private int pumpThreshold;
    private int pumpDuration;
    private long timestamp;
    private String ip;
    private String status;

    public PlantData() {
    }

    public float getTemperature() {
        return temperature;
    }

    public void setTemperature(float temperature) {
        this.temperature = temperature;
    }

    public float getHumidity() {
        return humidity;
    }

    public void setHumidity(float humidity) {
        this.humidity = humidity;
    }

    public float getLightLevel() {
        return lightLevel;
    }

    public void setLightLevel(float lightLevel) {
        this.lightLevel = lightLevel;
    }

    public String getLightStatus() {
        return lightStatus;
    }

    public void setLightStatus(String lightStatus) {
        this.lightStatus = lightStatus;
    }

    public String getLightSensorStatus() {
        return lightSensorStatus;
    }

    public void setLightSensorStatus(String lightSensorStatus) {
        this.lightSensorStatus = lightSensorStatus;
    }

    public int getSoilMoistureRaw() {
        return soilMoistureRaw;
    }

    public void setSoilMoistureRaw(int soilMoistureRaw) {
        this.soilMoistureRaw = soilMoistureRaw;
    }

    public int getSoilMoisturePercent() {
        return soilMoisturePercent;
    }

    public void setSoilMoisturePercent(int soilMoisturePercent) {
        this.soilMoisturePercent = soilMoisturePercent;
    }

    public String getSoilStatus() {
        return soilStatus;
    }

    public void setSoilStatus(String soilStatus) {
        this.soilStatus = soilStatus;
    }

    public String getPumpStatus() {
        return pumpStatus;
    }

    public void setPumpStatus(String pumpStatus) {
        this.pumpStatus = pumpStatus;
    }

    public boolean isPumpAutoMode() {
        return pumpAutoMode;
    }

    public void setPumpAutoMode(boolean pumpAutoMode) {
        this.pumpAutoMode = pumpAutoMode;
    }

    public int getPumpThreshold() {
        return pumpThreshold;
    }

    public void setPumpThreshold(int pumpThreshold) {
        this.pumpThreshold = pumpThreshold;
    }

    public int getPumpDuration() {
        return pumpDuration;
    }

    public void setPumpDuration(int pumpDuration) {
        this.pumpDuration = pumpDuration;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isPumpOn() {
        return "ON".equals(pumpStatus);
    }
}
