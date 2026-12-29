package com.graduationproject.homeplantcare;

public class PlantData {
    private float temperature;
    private float humidity;
    private long timestamp;
    private String ip;
    private String status;

    // 构造函数
    public PlantData(float temperature, float humidity, long timestamp, String ip, String status) {
        this.temperature = temperature;
        this.humidity = humidity;
        this.timestamp = timestamp;
        this.ip = ip;
        this.status = status;
    }

    // Getter和Setter方法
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
}
