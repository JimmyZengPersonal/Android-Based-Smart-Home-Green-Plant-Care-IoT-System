package com.graduationproject.homeplantcare;

public class PlantData {
    private float temperature;
    private float humidity;
    private float lightLevel;
    private String lightStatus;
    private String lightSensorStatus;
    private boolean lightAutoMode;
    private int lightThreshold;
    private int lightDuration;
    private int soilMoistureRaw;
    private int soilMoisturePercent;
    private String soilStatus;
    private String pumpStatus;
    private boolean pumpAutoMode;
    private int pumpThreshold;
    private int pumpDuration;
    private String climateStatus;
    private boolean climateAutoMode;
    private float tempMinThreshold;
    private float tempMaxThreshold;
    private float humidityMinThreshold;
    private float humidityMaxThreshold;
    private int climateDuration;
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

    public boolean isLightAutoMode() {
        return lightAutoMode;
    }

    public void setLightAutoMode(boolean lightAutoMode) {
        this.lightAutoMode = lightAutoMode;
    }

    public int getLightThreshold() {
        return lightThreshold;
    }

    public void setLightThreshold(int lightThreshold) {
        this.lightThreshold = lightThreshold;
    }

    public int getLightDuration() {
        return lightDuration;
    }

    public void setLightDuration(int lightDuration) {
        this.lightDuration = lightDuration;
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

    public boolean isLightOn() {
        return "ON".equals(lightStatus);
    }

    public String getClimateStatus() {
        return climateStatus;
    }

    public void setClimateStatus(String climateStatus) {
        this.climateStatus = climateStatus;
    }

    public boolean isClimateAutoMode() {
        return climateAutoMode;
    }

    public void setClimateAutoMode(boolean climateAutoMode) {
        this.climateAutoMode = climateAutoMode;
    }

    public float getTempMinThreshold() {
        return tempMinThreshold;
    }

    public void setTempMinThreshold(float tempMinThreshold) {
        this.tempMinThreshold = tempMinThreshold;
    }

    public float getTempMaxThreshold() {
        return tempMaxThreshold;
    }

    public void setTempMaxThreshold(float tempMaxThreshold) {
        this.tempMaxThreshold = tempMaxThreshold;
    }

    public float getHumidityMinThreshold() {
        return humidityMinThreshold;
    }

    public void setHumidityMinThreshold(float humidityMinThreshold) {
        this.humidityMinThreshold = humidityMinThreshold;
    }

    public float getHumidityMaxThreshold() {
        return humidityMaxThreshold;
    }

    public void setHumidityMaxThreshold(float humidityMaxThreshold) {
        this.humidityMaxThreshold = humidityMaxThreshold;
    }

    public int getClimateDuration() {
        return climateDuration;
    }

    public void setClimateDuration(int climateDuration) {
        this.climateDuration = climateDuration;
    }

    public boolean isClimateOn() {
        return "ON".equals(climateStatus);
    }
}
