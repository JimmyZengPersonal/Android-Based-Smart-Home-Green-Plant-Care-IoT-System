#include <WiFi.h>
#include <DHT.h>
#include <WebServer.h>
#include <ArduinoJson.h>
#include <Wire.h>
#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>

// Wi-Fi 配置 - 客户端模式
const char* ssid = "YOUR_WIFI_SSID";
const char* password = "YOUR_WIFI_PASSWORD";

// AP模式配置
const char* ap_ssid = "ESP32_Plant";
const char* ap_password = "YOUR_AP_PASSWORD";
const IPAddress ap_ip(192, 168, 4, 1);
const IPAddress ap_gateway(192, 168, 4, 1);
const IPAddress ap_subnet(255, 255, 255, 0);

// DHT 配置
#define DHTPIN 4
#define DHTTYPE DHT11
DHT dht(DHTPIN, DHTTYPE);

// 土壤湿度传感器配置
#define SOIL_MOISTURE_PIN 34  // 使用GPIO34作为模拟输入
#define DRY_VALUE 4095        // 完全干燥时的ADC值（空气中）
#define WET_VALUE 1500        // 完全湿润时的ADC值（水中）

// BH1750 光照传感器配置
#define BH1750_SDA_PIN 21     // I2C SDA引脚
#define BH1750_SCL_PIN 22     // I2C SCL引脚
#define BH1750_ADDR 0x23      // I2C地址（ADDR引脚悬空）

// OLED 显示屏配置
#define SCREEN_WIDTH 128      // OLED显示宽度（像素）
#define SCREEN_HEIGHT 64      // OLED显示高度（像素）
#define OLED_RESET -1         // 复位引脚（-1表示共用Arduino复位引脚）
#define OLED_SDA 21           // OLED SDA引脚（与BH1750共用）
#define OLED_SCL 22           // OLED SCL引脚（与BH1750共用）
Adafruit_SSD1306 display(SCREEN_WIDTH, SCREEN_HEIGHT, &Wire, OLED_RESET);

// 继电器配置
#define RELAY_PIN 27          // 使用GPIO27控制继电器

// Web 服务器
WebServer server(80);

// 传感器数据变量
float temperature = 0;
float humidity = 0;
float lightLevel = 0;          // 光照强度（lux）
int soilMoistureRaw = 0;       // 原始ADC值（0-4095）
int soilMoisturePercent = 0;   // 转换为百分比（0-100%）
unsigned long lastUpdate = 0;

// 连接模式标志
bool isAPMode = false;         // true = AP模式, false = 客户端模式

// 水泵控制变量
bool pumpAutoMode = false;     // 是否自动模式
bool pumpStatus = false;       // 水泵当前状态
int pumpThreshold = 30;        // 自动浇水的阈值（百分比）
unsigned long pumpStartTime = 0;
unsigned long pumpDuration = 5000;     // 每次浇水持续时间（毫秒）
unsigned long lastPumpStop = 0;        // 上次停止时间
unsigned long minPumpInterval = 30000; // 最小间隔时间（毫秒）

// 补光灯控制变量
bool lightAutoMode = false;     // 是否自动模式
bool lightStatus = false;       // 补光灯当前状态
int lightThreshold = 200;       // 自动补光的阈值（lux）
unsigned long lightStartTime = 0;
unsigned long lightDuration = 60000;   // 每次补光持续时间（毫秒）
unsigned long lastLightStop = 0;       // 上次停止时间
unsigned long minLightInterval = 30000; // 最小间隔时间（毫秒）

// 温湿度控制器变量
bool climateAutoMode = false;    // 是否自动模式
bool climateStatus = false;      // 温湿度控制器当前状态
float tempMinThreshold = 18.0;   // 温度最低阈值（℃）
float tempMaxThreshold = 28.0;   // 温度最高阈值（℃）
float humidityMinThreshold = 40.0; // 湿度最低阈值（%）
float humidityMaxThreshold = 70.0; // 湿度最高阈值（%）
unsigned long climateStartTime = 0;
unsigned long climateDuration = 30000;  // 每次控制持续时间（毫秒）
unsigned long lastClimateStop = 0;      // 上次停止时间
unsigned long minClimateInterval = 60000; // 最小间隔时间（毫秒）

// BH1750 操作码
#define BH1750_POWER_DOWN    0x00
#define BH1750_POWER_ON      0x01
#define BH1750_RESET         0x07
#define BH1750_CONT_HIGH_RES 0x10  // 连续高分辨率模式

// 发送带CORS头的JSON响应
void sendJsonWithCors(String jsonResponse) {
  server.sendHeader("Access-Control-Allow-Origin", "*");
  server.sendHeader("Access-Control-Allow-Methods", "GET,POST,OPTIONS");
  server.sendHeader("Access-Control-Allow-Headers", "Content-Type");
  server.send(200, "application/json", jsonResponse);
}

// 获取传感器数据的JSON字符串（供/data接口使用）
String getSensorDataJson() {
  StaticJsonDocument<512> doc;
  
  // 环境传感器数据
  doc["temperature"] = temperature;
  doc["humidity"] = humidity;
  doc["lightLevel"] = lightLevel;
  doc["soilMoistureRaw"] = soilMoistureRaw;
  doc["soilMoisturePercent"] = soilMoisturePercent;
  doc["soilStatus"] = getSoilStatus();
  doc["lightSensorStatus"] = getLightStatus();
  
  // 环境阈值设置
  doc["tempMinThreshold"] = tempMinThreshold;
  doc["tempMaxThreshold"] = tempMaxThreshold;
  doc["humidityMinThreshold"] = humidityMinThreshold;
  doc["humidityMaxThreshold"] = humidityMaxThreshold;
  
  // 设备状态
  doc["pumpStatus"] = pumpStatus ? "ON" : "OFF";
  doc["pumpAutoMode"] = pumpAutoMode;
  doc["pumpThreshold"] = pumpThreshold;
  doc["pumpDuration"] = pumpDuration;
  doc["lightStatus"] = lightStatus ? "ON" : "OFF";
  doc["lightAutoMode"] = lightAutoMode;
  doc["lightThreshold"] = lightThreshold;
  doc["lightDuration"] = lightDuration;
  doc["climateStatus"] = climateStatus ? "ON" : "OFF";
  doc["climateAutoMode"] = climateAutoMode;
  doc["climateDuration"] = climateDuration;
  
  // 添加时间戳和IP信息
  doc["timestamp"] = millis() / 1000;
  doc["ip"] = isAPMode ? WiFi.softAPIP().toString() : WiFi.localIP().toString();
  doc["status"] = "success";
  
  String jsonResponse;
  serializeJson(doc, jsonResponse);
  return jsonResponse;
}

// 初始化BH1750
bool initBH1750() {
  Wire.beginTransmission(BH1750_ADDR);
  Wire.write(BH1750_POWER_ON);
  if (Wire.endTransmission() != 0) return false;
  
  delay(10);
  
  Wire.beginTransmission(BH1750_ADDR);
  Wire.write(BH1750_CONT_HIGH_RES);
  if (Wire.endTransmission() != 0) return false;
  
  delay(180);  // 等待测量完成
  return true;
}

// 读取BH1750光照强度
float readLightLevel() {
  uint16_t value = 0;
  
  Wire.requestFrom(BH1750_ADDR, (uint8_t)2);
  if (Wire.available() == 2) {
    value = Wire.read() << 8;
    value |= Wire.read();
  } else {
    return -1; // 读取失败
  }
  
  delay(180); // 等待下一次测量
  
  // 转换为lux值（分辨率1200/1.2=1000lux）
  return value / 1.2;
}

// 获取光照强度状态文本
String getLightStatusText() {
  int highThreshold = lightThreshold + 1000;
  if (lightLevel < lightThreshold) return "昏暗";
  else if (lightLevel < highThreshold) return "光线充足";
  else return "过亮";
}

// 获取光照强度状态
String getLightStatus() {
  int highThreshold = lightThreshold + 1000;
  if (lightLevel < lightThreshold) return "dim";
  else if (lightLevel < highThreshold) return "light-normal";
  else return "very-bright";
}

// 获取温度状态
String getTempStatus() {
  if (temperature < tempMinThreshold) return "temp-low";
  else if (temperature <= tempMaxThreshold) return "temp-normal";
  else return "temp-high";
}

// 获取温度状态文本
String getTempStatusText() {
  if (temperature < tempMinThreshold) return "偏低";
  else if (temperature <= tempMaxThreshold) return "正常";
  else return "偏高";
}

// 获取湿度状态
String getHumidityStatus() {
  if (humidity < humidityMinThreshold) return "humi-dry";
  else if (humidity <= humidityMaxThreshold) return "humi-normal";
  else return "humi-wet";
}

// 获取湿度状态文本
String getHumidityStatusText() {
  if (humidity < humidityMinThreshold) return "干燥";
  else if (humidity <= humidityMaxThreshold) return "正常";
  else return "潮湿";
}

// 自动刷新HTML页面
void handleRoot() {
  // 每次访问页面时更新数据
  updateSensorData();
  
  String html = "<!DOCTYPE html>";
  html += "<html><head>";
  html += "<meta charset='UTF-8'>";
  html += "<meta name='viewport' content='width=device-width, initial-scale=1'>";
  html += "<title>家庭绿植智能养护系统</title>";

  html += "<style>";
  html += "body { font-family: Arial, sans-serif; max-width: 800px; margin: 0 auto; padding: 20px; background: #f5f9fa; }";
  html += "h1 { color: #2c3e50; text-align: center; }";
  html += ".data-box { background: white; padding: 20px; margin: 15px 0; border-radius: 12px; box-shadow: 0 2px 8px rgba(0,0,0,0.1); }";
  html += ".sensor-container { display: flex; flex-wrap: wrap; gap: 15px; margin: 20px 0; }";
  html += ".sensor-row { display: flex; width: 100%; gap: 15px; }";
  html += ".sensor-pair { display: flex; flex: 1; gap: 15px; }";
  html += ".sensor-item { flex: 1; background: white; padding: 15px; border-radius: 10px; text-align: center; box-shadow: 0 2px 5px rgba(0,0,0,0.05); }";
  html += ".temp { color: #e74c3c; font-size: 28px; font-weight: bold; }";
  html += ".humi { color: #3498db; font-size: 28px; font-weight: bold; }";
  html += ".soil { color: #27ae60; font-size: 28px; font-weight: bold; }";
  html += ".light { color: #f39c12; font-size: 28px; font-weight: bold; }";
  html += ".status { display: inline-block; padding: 4px 12px; border-radius: 20px; font-size: 14px; margin-left: 10px; }";
  html += ".dry { background: #ffeaa7; color: #d35400; }";
  html += ".normal { background: #a8e6cf; color: #27ae60; }";
  html += ".wet { background: #81ecec; color: #0984e3; }";
  html += ".light-status { display: inline-block; padding: 4px 12px; border-radius: 20px; font-size: 14px; margin-left: 10px; }";
  html += ".dim { background: #7f8c8d; color: white; }";
  html += ".light-normal { background: #f1c40f; color: #2c3e50; }";
  html += ".very-bright { background: #e74c3c; color: white; }";
  html += ".temp-status { display: inline-block; padding: 4px 12px; border-radius: 20px; font-size: 14px; margin-left: 10px; }";
  html += ".temp-low { background: #74b9ff; color: white; }";
  html += ".temp-normal { background: #00b894; color: white; }";
  html += ".temp-high { background: #ff7675; color: white; }";
  html += ".humi-status { display: inline-block; padding: 4px 12px; border-radius: 20px; font-size: 14px; margin-left: 10px; }";
  html += ".humi-dry { background: #fdcb6e; color: #2c3e50; }";
  html += ".humi-normal { background: #00b894; color: white; }";
  html += ".humi-wet { background: #0984e3; color: white; }";
  html += ".sensor-label { font-size: 16px; color: #7f8c8d; margin-bottom: 8px; display: flex; align-items: center; justify-content: center; gap: 8px; }";
  html += ".btn { background: #2ecc71; color: white; padding: 12px 24px; border: none; border-radius: 6px; cursor: pointer; font-size: 16px; margin: 10px 5px; transition: background 0.3s; }";
  html += ".btn:hover { background: #27ae60; }";
  html += ".btn-small { background: #2ecc71; color: white; padding: 6px 12px; border: none; border-radius: 4px; cursor: pointer; font-size: 14px; transition: background 0.3s; }";
  html += ".btn-small:hover { background: #27ae60; }";
  html += ".btn-pump { background: #e74c3c; }";
  html += ".btn-pump:hover { background: #c0392b; }";
  html += ".btn-auto { background: #3498db; }";
  html += ".btn-auto:hover { background: #2980b9; }";
  html += ".info-box { background: #e3f2fd; padding: 15px; border-radius: 8px; margin: 20px 0; }";
  html += ".control-box { background: #ffffff; padding: 15px; border-radius: 8px; margin: 20px 0; border: 1px solid #e0e0e0; box-shadow: 0 2px 4px rgba(0,0,0,0.05); }";
  html += "footer { text-align: center; margin-top: 30px; color: #95a5a6; font-size: 14px; }";
  html += ".pump-status { font-weight: bold; padding: 4px 8px; border-radius: 4px; }";
  html += ".pump-on { background: #d4edda; color: #155724; }";
  html += ".pump-off { background: #f8d7da; color: #721c24; }";
  // 摇杆开关样式
  html += ".toggle-switch { display: flex; align-items: center; gap: 0; }";
  html += ".toggle-switch input[type='radio'] { display: none; }";
  html += ".toggle-switch input[type='radio'] + label {";
  html += "  padding: 6px 12px;";
  html += "  border: 1px solid #ddd;";
  html += "  cursor: pointer;";
  html += "  font-size: 14px;";
  html += "  transition: all 0.2s;";
  html += "  background: #f8f9fa;";
  html += "  color: #666;";
  html += "}";
  html += ".toggle-switch input[type='radio']:first-child + label {";
  html += "  border-radius: 4px 0 0 4px;";
  html += "  border-right: none;";
  html += "}";
  html += ".toggle-switch input[type='radio']:last-child + label {";
  html += "  border-radius: 0 4px 4px 0;";
  html += "}";
  html += ".toggle-switch input[type='radio']:checked + label {";
  html += "  background: #2ecc71;";
  html += "  color: white;";
  html += "  border-color: #2ecc71;";
  html += "}";
  html += ".toggle-switch input[type='checkbox'] { display: none; }";
  html += ".toggle-switch .toggle-label {";
  html += "  padding: 6px 12px;";
  html += "  border: 1px solid #ddd;";
  html += "  border-radius: 4px;";
  html += "  cursor: pointer;";
  html += "  font-size: 14px;";
  html += "  transition: all 0.2s;";
  html += "  background: #f8f9fa;";
  html += "  color: #666;";
  html += "}";
  html += ".toggle-switch input[type='checkbox']:checked + .toggle-label {";
  html += "  background: #3498db;";
  html += "  color: white;";
  html += "  border-color: #3498db;";
  html += "}";
  html += "</style>";
  html += "<script>";
  // 存储水泵阈值
  html += "var pumpThreshold = 30;";
  // 存储补光灯阈值
  html += "var lightThreshold = 200;";
  html += "function getSoilStatusClass(percent) {";
  html += "  var wetThreshold = pumpThreshold + 30;";
  html += "  if (percent < pumpThreshold) return 'dry';";
  html += "  if (percent < wetThreshold) return 'normal';";
  html += "  return 'wet';";
  html += "}";
  html += "function getSoilStatusText(percent) {";
  html += "  var wetThreshold = pumpThreshold + 30;";
  html += "  if (percent < pumpThreshold) return '干燥';";
  html += "  if (percent < wetThreshold) return '正常';";
  html += "  return '湿润';";
  html += "}";
  html += "function getLightStatusClass(lux) {";
  html += "  var highThreshold = lightThreshold + 1000;";
  html += "  if (lux < lightThreshold) return 'dim';";
  html += "  if (lux < highThreshold) return 'light-normal';";
  html += "  return 'very-bright';";
  html += "}";
  html += "function getLightStatusText(lux) {";
  html += "  var highThreshold = lightThreshold + 1000;";
  html += "  if (lux < lightThreshold) return '昏暗';";
  html += "  if (lux < highThreshold) return '光线充足';";
  html += "  return '过亮';";
  html += "}";
  html += "var tempMinThreshold = 18.0;";
  html += "var tempMaxThreshold = 28.0;";
  html += "var humidityMinThreshold = 40.0;";
  html += "var humidityMaxThreshold = 70.0;";
  html += "function getTempStatusClass(temp) {";
  html += "  if (temp < tempMinThreshold) return 'temp-low';";
  html += "  if (temp <= tempMaxThreshold) return 'temp-normal';";
  html += "  return 'temp-high';";
  html += "}";
  html += "function getTempStatusText(temp) {";
  html += "  if (temp < tempMinThreshold) return '偏低';";
  html += "  if (temp <= tempMaxThreshold) return '正常';";
  html += "  return '偏高';";
  html += "}";
  html += "function getHumidityStatusClass(humi) {";
  html += "  if (humi < humidityMinThreshold) return 'humi-dry';";
  html += "  if (humi <= humidityMaxThreshold) return 'humi-normal';";
  html += "  return 'humi-wet';";
  html += "}";
  html += "function getHumidityStatusText(humi) {";
  html += "  if (humi < humidityMinThreshold) return '干燥';";
  html += "  if (humi <= humidityMaxThreshold) return '正常';";
  html += "  return '潮湿';";
  html += "}";
  html += "function refreshData() {";
  html += "  fetch('/data')";
  html += "    .then(response => response.json())";
  html += "    .then(data => {";
  // 更新阈值变量
  html += "      tempMinThreshold = data.tempMinThreshold;";
  html += "      tempMaxThreshold = data.tempMaxThreshold;";
  html += "      humidityMinThreshold = data.humidityMinThreshold;";
  html += "      humidityMaxThreshold = data.humidityMaxThreshold;";
  html += "      pumpThreshold = data.pumpThreshold;";
  html += "      lightThreshold = data.lightThreshold;";
  html += "      document.getElementById('temp').innerText = data.temperature.toFixed(1);";
  html += "      document.getElementById('temp-status').innerText = getTempStatusText(data.temperature);";
  html += "      document.getElementById('temp-status').className = 'temp-status ' + getTempStatusClass(data.temperature);";
  html += "      document.getElementById('humi').innerText = data.humidity.toFixed(1);";
  html += "      document.getElementById('humi-status').innerText = getHumidityStatusText(data.humidity);";
  html += "      document.getElementById('humi-status').className = 'humi-status ' + getHumidityStatusClass(data.humidity);";
  html += "      document.getElementById('soil-raw').innerText = data.soilMoistureRaw;";
  html += "      document.getElementById('soil-percent').innerText = data.soilMoisturePercent;";
  html += "      document.getElementById('soil-status').innerText = getSoilStatusText(data.soilMoisturePercent);";
  html += "      document.getElementById('soil-status').className = 'status ' + getSoilStatusClass(data.soilMoisturePercent);";
  html += "      document.getElementById('light-value').innerText = data.lightLevel.toFixed(1);";
  html += "      document.getElementById('light-status').innerText = getLightStatusText(data.lightLevel);";
  html += "      document.getElementById('light-status').className = 'light-status ' + getLightStatusClass(data.lightLevel);";
  html += "      document.getElementById('update-time').innerText = new Date().toLocaleTimeString();";
  // 更新水泵状态
  html += "      document.getElementById('pump-status').innerText = data.pumpStatus;";
  html += "      document.getElementById('pump-status').className = 'pump-status ' + (data.pumpStatus === 'ON' ? 'pump-on' : 'pump-off');";
  html += "      document.getElementById('pump-mode').innerText = data.pumpAutoMode ? '自动' : '手动';";
  html += "      document.getElementById('pump-threshold').innerText = data.pumpThreshold;";
  html += "      document.getElementById('pump-duration').innerText = (data.pumpDuration / 1000).toFixed(0);";
  html += "    });";
  html += "}";
  // 控制水泵
  html += "function controlPump(action) {";
  html += "  fetch('/control/pump/' + action)";
  html += "    .then(response => response.json())";
  html += "    .then(data => {";
  html += "      console.log(data.message);";
  html += "      refreshData(); ";
  html += "    });";
  html += "}";
  // 设置阈值
  html += "function setThreshold() {";
  html += "  var threshold = document.getElementById('threshold-input').value;";
  html += "  if (threshold >= 0 && threshold <= 100) {";
  html += "    fetch('/control/pump/threshold?value=' + threshold)";
  html += "      .then(response => response.json())";
  html += "      .then(data => {";
  html += "        console.log(data.message);";
  html += "        refreshData();";
  html += "      });";
  html += "  } else {";
  html += "    alert('请输入0-100之间的数字');";
  html += "  }";
  html += "};";
  html += "</script>";
  html += "</head><body>";
  html += "<h1>🌿 家庭绿植智能养护系统</h1>";
  
  html += "<div class='sensor-container'>";
  
  // 第一行：温度 + 湿度
  html += "<div class='sensor-row'>";
  html += "<div class='sensor-pair'>";
  
  // 温度传感器
  html += "<div class='sensor-item'>";
  html += "<div class='sensor-label'>🌡️ 环境温度</div>";
  html += "<div class='temp' id='temp'>" + String(temperature, 1) + "</div>";
  html += "<div style='color: #666; margin-top: 5px;'>°C ";
  html += "<span id='temp-status' class='temp-status " + getTempStatus() + "'>" + getTempStatusText() + "</span>";
  html += "</div>";
  html += "</div>";
  
  // 湿度传感器
  html += "<div class='sensor-item'>";
  html += "<div class='sensor-label'>💧 空气湿度</div>";
  html += "<div class='humi' id='humi'>" + String(humidity, 1) + "</div>";
  html += "<div style='color: #666; margin-top: 5px;'>% ";
  html += "<span id='humi-status' class='humi-status " + getHumidityStatus() + "'>" + getHumidityStatusText() + "</span>";
  html += "</div>";
  html += "</div>";
  
  html += "</div>";
  html += "</div>";
  
  // 第二行：土壤湿度 + 光照强度
  html += "<div class='sensor-row'>";
  html += "<div class='sensor-pair'>";
  
  // 土壤湿度传感器
  html += "<div class='sensor-item'>";
  html += "<div class='sensor-label'>🌱 土壤湿度</div>";
  html += "<div class='soil' id='soil-percent'>" + String(soilMoisturePercent) + "</div>";
  html += "<div style='color: #666; margin-top: 5px;'>% ";
  html += "<span id='soil-status' class='status " + getSoilStatus() + "'>" + getSoilStatusText() + "</span>";
  html += "</div>";
  html += "<div style='font-size: 12px; color: #999; margin-top: 8px;'>ADC值: <span id='soil-raw'>" + String(soilMoistureRaw) + "</span></div>";
  html += "</div>";
  
  // 光照强度传感器
  html += "<div class='sensor-item'>";
  html += "<div class='sensor-label'>☀️ 光照强度</div>";
  html += "<div class='light' id='light-value'>" + String(lightLevel, 1) + "</div>";
  html += "<div style='color: #666; margin-top: 5px;'>lux ";
  html += "<span id='light-status' class='light-status " + getLightStatus() + "'>" + getLightStatusText() + "</span>";
  html += "</div>";
  html += "</div>";
  
  html += "</div>";
  html += "</div>";
  
  html += "</div>"; // 结束 sensor-container
  
  // 水泵控制面板
  html += "<div class='control-box'>";
  html += "<h3>🚰 水泵控制</h3>";
  
  // 第一行：当前状态 + 摇杆开关
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px;'>";
  html += "<p style='margin: 0;'>当前状态: <span id='pump-status' class='pump-status " + String(pumpStatus ? "pump-on" : "pump-off") + "'>" + String(pumpStatus ? "ON" : "OFF") + "</span></p>";
  // 摇杆开关（单选按钮组）
  html += "<div class='toggle-switch'>";
  html += "<input type='radio' id='pump-on-radio' name='pump-toggle' " + String(pumpStatus ? "checked" : "") + " onchange=\"if(this.checked) sendRequest('/control/pump/on')\">";
  html += "<label for='pump-on-radio'>开启</label>";
  html += "<input type='radio' id='pump-off-radio' name='pump-toggle' " + String(!pumpStatus ? "checked" : "") + " onchange=\"if(this.checked) sendRequest('/control/pump/off')\">";
  html += "<label for='pump-off-radio'>关闭</label>";
  html += "</div>";
  html += "</div>";
  
  // 第二行：控制模式 + 自动模式开关
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px;'>";
  html += "<p style='margin: 0;'>控制模式: <span id='pump-mode'>" + String(pumpAutoMode ? "自动" : "手动") + "</span></p>";
  html += "<div class='toggle-switch'>";
  html += "<input type='checkbox' id='auto-mode-toggle' " + String(pumpAutoMode ? "checked" : "") + " onchange=\"sendRequest(this.checked ? '/control/pump/auto' : '/control/pump/manual')\">";
  html += "<label for='auto-mode-toggle' class='toggle-label'>自动模式</label>";
  html += "</div>";
  html += "</div>";
  
  html += "<p>浇水阈值: <span id='pump-threshold'>" + String(pumpThreshold) + "</span>% (低于此值自动浇水)</p>";
  html += "<p>浇水时长: <span id='pump-duration'>" + String(pumpDuration/1000) + "</span>秒</p>";
  
  // 第三行：设置浇水阈值 + 设置按钮
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-top: 15px;'>";
  html += "<div style='display: flex; align-items: center; gap: 8px;'>";
  html += "<label style='font-size: 16px;'>设置阈值 (%):</label>";
  html += "<input type='number' id='threshold-input' min='0' max='100' value='" + String(pumpThreshold) + "' style='padding: 6px 8px; width: 55px; border: 1px solid #ddd; border-radius: 4px; font-size: 16px;'>";
  html += "</div>";
  html += "<button class='btn btn-small' onclick=\"setThreshold()\">设置</button>";
  html += "</div>";
  
  // 第四行：设置浇水时长 + 设置按钮
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-top: 10px;'>";
  html += "<div style='display: flex; align-items: center; gap: 8px;'>";
  html += "<label style='font-size: 16px;'>浇水时长 (秒):</label>";
  html += "<input type='number' id='duration-input' min='1' max='300' value='" + String(pumpDuration/1000) + "' style='padding: 6px 8px; width: 55px; border: 1px solid #ddd; border-radius: 4px; font-size: 16px;'>";
  html += "</div>";
  html += "<button class='btn btn-small' onclick=\"setDuration()\">设置</button>";
  html += "</div>";
  
  html += "</div>";  // 水泵控制面板结束
  
  // 补光灯控制面板
  html += "<div class='control-box'>";
  html += "<h3>💡 补光灯控制</h3>";
  
  // 第一行：当前状态 + 摇杆开关
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px;'>";
  html += "<p style='margin: 0;'>当前状态: <span id='light-control-status' class='pump-status " + String(lightStatus ? "pump-on" : "pump-off") + "'>" + String(lightStatus ? "ON" : "OFF") + "</span></p>";
  // 摇杆开关（单选按钮组）
  html += "<div class='toggle-switch'>";
  html += "<input type='radio' id='light-on-radio' name='light-toggle' " + String(lightStatus ? "checked" : "") + " onchange=\"if(this.checked) sendRequest('/control/light/on')\">";
  html += "<label for='light-on-radio'>开启</label>";
  html += "<input type='radio' id='light-off-radio' name='light-toggle' " + String(!lightStatus ? "checked" : "") + " onchange=\"if(this.checked) sendRequest('/control/light/off')\">";
  html += "<label for='light-off-radio'>关闭</label>";
  html += "</div>";
  html += "</div>";
  
  // 第二行：控制模式 + 自动模式开关
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px;'>";
  html += "<p style='margin: 0;'>控制模式: <span id='light-mode'>" + String(lightAutoMode ? "自动" : "手动") + "</span></p>";
  html += "<div class='toggle-switch'>";
  html += "<input type='checkbox' id='light-auto-mode-toggle' " + String(lightAutoMode ? "checked" : "") + " onchange=\"sendRequest(this.checked ? '/control/light/auto' : '/control/light/manual')\">";
  html += "<label for='light-auto-mode-toggle' class='toggle-label'>自动模式</label>";
  html += "</div>";
  html += "</div>";
  
  html += "<p>补光阈值: <span id='light-threshold'>" + String(lightThreshold) + "</span>lux (低于此值自动补光)</p>";
  html += "<p>补光时长: <span id='light-duration'>" + String(lightDuration/1000) + "</span>秒</p>";
  
  // 第三行：设置补光阈值 + 设置按钮
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-top: 15px;'>";
  html += "<div style='display: flex; align-items: center; gap: 8px;'>";
  html += "<label style='font-size: 16px;'>设置阈值 (lux):</label>";
  html += "<input type='number' id='light-threshold-input' min='0' max='2000' value='" + String(lightThreshold) + "' style='padding: 6px 8px; width: 70px; border: 1px solid #ddd; border-radius: 4px; font-size: 16px;'>";
  html += "</div>";
  html += "<button class='btn btn-small' onclick=\"setLightThreshold()\">设置</button>";
  html += "</div>";
  
  // 第四行：设置补光时长 + 设置按钮
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-top: 10px;'>";
  html += "<div style='display: flex; align-items: center; gap: 8px;'>";
  html += "<label style='font-size: 16px;'>补光时长 (秒):</label>";
  html += "<input type='number' id='light-duration-input' min='1' max='3600' value='" + String(lightDuration/1000) + "' style='padding: 6px 8px; width: 70px; border: 1px solid #ddd; border-radius: 4px; font-size: 16px;'>";
  html += "</div>";
  html += "<button class='btn btn-small' onclick=\"setLightDuration()\">设置</button>";
  html += "</div>";
  
  html += "</div>";  // 补光灯控制面板结束
  
  // 温湿度控制器面板
  html += "<div class='control-box'>";
  html += "<h3>🌡️ 温湿度控制器</h3>";
  
  // 第一行：当前状态 + 摇杆开关
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px;'>";
  html += "<p style='margin: 0;'>当前状态: <span id='climate-status' class='pump-status " + String(climateStatus ? "pump-on" : "pump-off") + "'>" + String(climateStatus ? "ON" : "OFF") + "</span></p>";
  // 摇杆开关（单选按钮组）
  html += "<div class='toggle-switch'>";
  html += "<input type='radio' id='climate-on-radio' name='climate-toggle' " + String(climateStatus ? "checked" : "") + " onchange=\"if(this.checked) sendRequest('/control/climate/on')\">";
  html += "<label for='climate-on-radio'>开启</label>";
  html += "<input type='radio' id='climate-off-radio' name='climate-toggle' " + String(!climateStatus ? "checked" : "") + " onchange=\"if(this.checked) sendRequest('/control/climate/off')\">";
  html += "<label for='climate-off-radio'>关闭</label>";
  html += "</div>";
  html += "</div>";
  
  // 第二行：控制模式 + 自动模式开关
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px;'>";
  html += "<p style='margin: 0;'>控制模式: <span id='climate-mode'>" + String(climateAutoMode ? "自动" : "手动") + "</span></p>";
  html += "<div class='toggle-switch'>";
  html += "<input type='checkbox' id='climate-auto-mode-toggle' " + String(climateAutoMode ? "checked" : "") + " onchange=\"sendRequest(this.checked ? '/control/climate/auto' : '/control/climate/manual')\">";
  html += "<label for='climate-auto-mode-toggle' class='toggle-label'>自动模式</label>";
  html += "</div>";
  html += "</div>";
  
  html += "<p>温度范围: <span id='temp-min-threshold'>" + String(tempMinThreshold) + "</span>℃ ~ <span id='temp-max-threshold'>" + String(tempMaxThreshold) + "</span>℃</p>";
  html += "<p>湿度范围: <span id='humidity-min-threshold'>" + String(humidityMinThreshold) + "</span>% ~ <span id='humidity-max-threshold'>" + String(humidityMaxThreshold) + "</span>%</p>";
  html += "<p>控制时长: <span id='climate-duration'>" + String(climateDuration/1000) + "</span>秒</p>";
  
  // 第三行：设置温度范围
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-top: 15px;'>";
  html += "<div style='display: flex; align-items: center; gap: 8px;'>";
  html += "<label style='font-size: 16px;'>温度范围 (℃):</label>";
  html += "<input type='number' id='temp-min-input' min='0' max='50' step='0.5' value='" + String(tempMinThreshold) + "' style='padding: 6px 8px; width: 60px; border: 1px solid #ddd; border-radius: 4px; font-size: 16px;'>";
  html += "<span>~</span>";
  html += "<input type='number' id='temp-max-input' min='0' max='50' step='0.5' value='" + String(tempMaxThreshold) + "' style='padding: 6px 8px; width: 60px; border: 1px solid #ddd; border-radius: 4px; font-size: 16px;'>";
  html += "</div>";
  html += "<button class='btn btn-small' onclick=\"setTempRange()\">设置</button>";
  html += "</div>";
  
  // 第四行：设置湿度范围
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-top: 10px;'>";
  html += "<div style='display: flex; align-items: center; gap: 8px;'>";
  html += "<label style='font-size: 16px;'>湿度范围 (%):</label>";
  html += "<input type='number' id='humidity-min-input' min='0' max='100' step='1' value='" + String(humidityMinThreshold) + "' style='padding: 6px 8px; width: 60px; border: 1px solid #ddd; border-radius: 4px; font-size: 16px;'>";
  html += "<span>~</span>";
  html += "<input type='number' id='humidity-max-input' min='0' max='100' step='1' value='" + String(humidityMaxThreshold) + "' style='padding: 6px 8px; width: 60px; border: 1px solid #ddd; border-radius: 4px; font-size: 16px;'>";
  html += "</div>";
  html += "<button class='btn btn-small' onclick=\"setHumidityRange()\">设置</button>";
  html += "</div>";
  
  // 第五行：设置控制时长
  html += "<div style='display: flex; justify-content: space-between; align-items: center; margin-top: 10px;'>";
  html += "<div style='display: flex; align-items: center; gap: 8px;'>";
  html += "<label style='font-size: 16px;'>控制时长 (秒):</label>";
  html += "<input type='number' id='climate-duration-input' min='1' max='3600' value='" + String(climateDuration/1000) + "' style='padding: 6px 8px; width: 70px; border: 1px solid #ddd; border-radius: 4px; font-size: 16px;'>";
  html += "</div>";
  html += "<button class='btn btn-small' onclick=\"setClimateDuration()\">设置</button>";
  html += "</div>";
  
  html += "</div>";  // 温湿度控制器面板结束
  
  // 状态信息框
  html += "<div class='info-box'>";
  html += "<h3>📊 系统状态</h3>";
  html += "<p>当前时间: <span id='update-time'>" + String(__TIME__) + "</span></p>";
  html += "<p>设备IP: " + WiFi.localIP().toString() + "</p>";
  html += "</div>";
  
  html += "<footer>";
  html += "<p><small>🌐 API接口: <a href='/data'>/data</a></small></p>";
  html += "<p><small>🔄 每5秒自动刷新 | 🌿 ESP32 家庭绿植智能养护系统</small></p>";
  html += "</footer>";
  
  html += "<script>";
  // 异步请求函数 - 使用XMLHttpRequest（无状态提醒）
  html += "function sendRequest(url) {";
  html += "  var xhr = new XMLHttpRequest();";
  html += "  xhr.open('GET', url, true);";
  html += "  xhr.onload = function() {";
  html += "    if (xhr.status === 200) {";
  html += "      setTimeout(refreshData, 300);";
  html += "    }";
  html += "  };";
  html += "  xhr.onerror = function() { console.log('网络错误'); };";
  html += "  xhr.send();";
  html += "};";
  html += "function setThreshold() {";
  html += "  var value = document.getElementById('threshold-input').value;";
  html += "  if (value >= 0 && value <= 100) {";
  html += "    sendRequest('/control/pump/threshold?value=' + value);";
  html += "  }";
  html += "};";
  html += "function setDuration() {";
  html += "  var value = document.getElementById('duration-input').value;";
  html += "  if (value >= 1 && value <= 300) {";
  html += "    sendRequest('/control/pump/duration?value=' + value);";
  html += "  } else {";
  html += "    alert('请输入1-300之间的数字');";
  html += "  }";
  html += "};";
  
  // 补光灯控制函数
  html += "function setLightThreshold() {";
  html += "  var value = document.getElementById('light-threshold-input').value;";
  html += "  if (value >= 0 && value <= 2000) {";
  html += "    sendRequest('/control/light/threshold?value=' + value);";
  html += "  } else {";
  html += "    alert('请输入0-2000之间的数字');";
  html += "  }";
  html += "};";
  html += "function setLightDuration() {";
  html += "  var value = document.getElementById('light-duration-input').value;";
  html += "  if (value >= 1 && value <= 3600) {";
  html += "    sendRequest('/control/light/duration?value=' + value);";
  html += "  } else {";
  html += "    alert('请输入1-3600之间的数字');";
  html += "  }";
  html += "};";
  
  // 温湿度控制器函数
  html += "function setTempRange() {";
  html += "  var min = document.getElementById('temp-min-input').value;";
  html += "  var max = document.getElementById('temp-max-input').value;";
  html += "  if (min >= 0 && min <= 50 && max >= 0 && max <= 50 && min < max) {";
  html += "    sendRequest('/control/climate/temp-range?min=' + min + '&max=' + max);";
  html += "  } else {";
  html += "    alert('请输入有效的温度范围（最小值 < 最大值）');";
  html += "  }";
  html += "};";
  html += "function setHumidityRange() {";
  html += "  var min = document.getElementById('humidity-min-input').value;";
  html += "  var max = document.getElementById('humidity-max-input').value;";
  html += "  if (min >= 0 && min <= 100 && max >= 0 && max <= 100 && min < max) {";
  html += "    sendRequest('/control/climate/humidity-range?min=' + min + '&max=' + max);";
  html += "  } else {";
  html += "    alert('请输入有效的湿度范围（最小值 < 最大值）');";
  html += "  }";
  html += "};";
  html += "function setClimateDuration() {";
  html += "  var value = document.getElementById('climate-duration-input').value;";
  html += "  if (value >= 1 && value <= 3600) {";
  html += "    sendRequest('/control/climate/duration?value=' + value);";
  html += "  } else {";
  html += "    alert('请输入1-3600之间的数字');";
  html += "  }";
  html += "};";
  
  // 获取客户端实时时间
  html += "function getCurrentTime() {";
  html += "  var now = new Date();";
  html += "  var hours = String(now.getHours()).padStart(2, '0');";
  html += "  var minutes = String(now.getMinutes()).padStart(2, '0');";
  html += "  var seconds = String(now.getSeconds()).padStart(2, '0');";
  html += "  return hours + ':' + minutes + ':' + seconds;";
  html += "};";
  // 刷新数据函数
  html += "function refreshData() {";
  html += "  var xhr = new XMLHttpRequest();";
  html += "  xhr.open('GET', '/data', true);";
  html += "  xhr.onload = function() {";
  html += "    if (xhr.status === 200) {";
  html += "      try {";
  html += "        var data = JSON.parse(xhr.responseText);";
  // 更新阈值变量
  html += "        tempMinThreshold = data.tempMinThreshold;";
  html += "        tempMaxThreshold = data.tempMaxThreshold;";
  html += "        humidityMinThreshold = data.humidityMinThreshold;";
  html += "        humidityMaxThreshold = data.humidityMaxThreshold;";
  html += "        var isPumpOn = (data.pumpStatus === 'ON');";
  html += "        document.getElementById('temp').textContent = data.temperature;";
  html += "        document.getElementById('humi').textContent = data.humidity;";
  html += "        document.getElementById('soil-percent').textContent = data.soilMoisturePercent;";
  html += "        document.getElementById('soil-raw').textContent = data.soilMoistureRaw;";
  html += "        document.getElementById('light-value').textContent = data.lightLevel.toFixed(1);";
  html += "        document.getElementById('pump-status').textContent = data.pumpStatus;";
  html += "        document.getElementById('pump-status').className = 'pump-status ' + (isPumpOn ? 'pump-on' : 'pump-off');";
  html += "        document.getElementById('pump-mode').textContent = data.pumpAutoMode ? '自动' : '手动';";
  html += "        document.getElementById('pump-threshold').textContent = data.pumpThreshold;";
  html += "        document.getElementById('pump-duration').textContent = (data.pumpDuration / 1000).toFixed(0);";
  html += "        document.getElementById('update-time').textContent = getCurrentTime();";
  html += "        document.getElementById('auto-mode-toggle').checked = data.pumpAutoMode;";
  html += "        document.getElementById('pump-on-radio').checked = isPumpOn;";
  html += "        document.getElementById('pump-off-radio').checked = !isPumpOn;";
  html += "        var soilStatus = document.getElementById('soil-status');";
  html += "        soilStatus.textContent = data.soilStatus === 'dry' ? '干燥' : (data.soilStatus === 'normal' ? '正常' : '湿润');";
  html += "        soilStatus.className = 'status ' + data.soilStatus;";
  html += "        var lightSensorStatus = document.getElementById('light-status');";
  html += "        lightSensorStatus.textContent = data.lightSensorStatus === 'dim' ? '昏暗' : (data.lightSensorStatus === 'light-normal' ? '光线充足' : '过亮');";
  html += "        lightSensorStatus.className = 'light-status ' + data.lightSensorStatus;";
  // 更新温度和湿度状态标签
  html += "        var tempStatus = document.getElementById('temp-status');";
  html += "        tempStatus.textContent = getTempStatusText(data.temperature);";
  html += "        tempStatus.className = 'temp-status ' + getTempStatusClass(data.temperature);";
  html += "        var humidityStatus = document.getElementById('humi-status');";
  html += "        humidityStatus.textContent = getHumidityStatusText(data.humidity);";
  html += "        humidityStatus.className = 'humi-status ' + getHumidityStatusClass(data.humidity);";
  
  // 更新补光灯状态
  html += "        var isLightOn = (data.lightStatus === 'ON');";
  html += "        var lightControlStatus = document.getElementById('light-control-status');";
  html += "        lightControlStatus.textContent = data.lightStatus;";
  html += "        lightControlStatus.className = 'pump-status ' + (isLightOn ? 'pump-on' : 'pump-off');";
  html += "        document.getElementById('light-mode').textContent = data.lightAutoMode ? '自动' : '手动';";
  html += "        document.getElementById('light-threshold').textContent = data.lightThreshold;";
  html += "        document.getElementById('light-duration').textContent = (data.lightDuration / 1000).toFixed(0);";
  html += "        document.getElementById('light-auto-mode-toggle').checked = data.lightAutoMode;";
  html += "        document.getElementById('light-on-radio').checked = isLightOn;";
  html += "        document.getElementById('light-off-radio').checked = !isLightOn;";
  
  // 更新温湿度控制器状态
  html += "        var isClimateOn = (data.climateStatus === 'ON');";
  html += "        var climateControlStatus = document.getElementById('climate-status');";
  html += "        climateControlStatus.textContent = data.climateStatus;";
  html += "        climateControlStatus.className = 'pump-status ' + (isClimateOn ? 'pump-on' : 'pump-off');";
  html += "        document.getElementById('climate-mode').textContent = data.climateAutoMode ? '自动' : '手动';";
  html += "        document.getElementById('temp-min-threshold').textContent = data.tempMinThreshold;";
  html += "        document.getElementById('temp-max-threshold').textContent = data.tempMaxThreshold;";
  html += "        document.getElementById('humidity-min-threshold').textContent = data.humidityMinThreshold;";
  html += "        document.getElementById('humidity-max-threshold').textContent = data.humidityMaxThreshold;";
  html += "        document.getElementById('climate-duration').textContent = (data.climateDuration / 1000).toFixed(0);";
  html += "        document.getElementById('climate-auto-mode-toggle').checked = data.climateAutoMode;";
  html += "        document.getElementById('climate-on-radio').checked = isClimateOn;";
  html += "        document.getElementById('climate-off-radio').checked = !isClimateOn;";
  html += "      } catch(e) { console.log('解析数据失败: ' + e); }";
  html += "    }";
  html += "  };";
  html += "  xhr.send();";
  html += "};";
  html += "function showStatus(msg, type) {";
  html += "  var el = document.getElementById('status-message');";
  html += "  el.textContent = msg;";
  html += "  el.style.display = 'block';";
  html += "  el.style.backgroundColor = type === 'success' ? '#d4edda' : '#f8d7da';";
  html += "  el.style.color = type === 'success' ? '#155724' : '#721c24';";
  html += "  el.style.border = '1px solid ' + (type === 'success' ? '#c3e6cb' : '#f5c6cb');";
  html += "  setTimeout(function() { el.style.display = 'none'; }, 3000);";
  html += "};";
  // 页面加载后自动刷新
  html += "window.onload = function() { refreshData(); setInterval(refreshData, 5000); setInterval(function() { document.getElementById('update-time').textContent = getCurrentTime(); }, 1000); };";
  html += "</script>";
  html += "</body></html>";
  server.send(200, "text/html", html);
}

// 获取土壤湿度状态文本（用于HTML初始化）
String getSoilStatusText() {
  int wetThreshold = pumpThreshold + 30;
  if (soilMoisturePercent < pumpThreshold) return "干燥";
  else if (soilMoisturePercent < wetThreshold) return "正常";
  else return "湿润";
}

// 获取土壤湿度状态（用于JSON）
String getSoilStatus() {
  int wetThreshold = pumpThreshold + 30;
  if (soilMoisturePercent < pumpThreshold) return "dry";
  else if (soilMoisturePercent < wetThreshold) return "normal";
  else return "wet";
}

// 控制水泵函数
void controlPump() {
  if (!pumpAutoMode) return;  // 如果不是自动模式，不自动控制
  
  // 安全检查：防止频繁启动
  if (millis() - lastPumpStop < minPumpInterval) return;
  
  // 检查是否需要浇水
  if (soilMoisturePercent < pumpThreshold && !pumpStatus) {
    // 启动水泵
    pumpStatus = true;
    pumpStartTime = millis();
    digitalWrite(RELAY_PIN, LOW);  // 低电平触发，打开水泵
    Serial.println("💧 水泵启动 - 土壤干燥，开始浇水");
  }
  
  // 检查是否需要停止浇水
  if (pumpStatus) {
    // 条件1：达到浇水时间
    if (millis() - pumpStartTime > pumpDuration) {
      stopPump("达到浇水时间");
    }
    // 条件2：土壤湿度已达标（安全保护）
    else if (soilMoisturePercent > pumpThreshold + 10) {
      stopPump("土壤湿度已达标");
    }
  }
}

// 停止水泵
void stopPump(String reason) {
  pumpStatus = false;
  digitalWrite(RELAY_PIN, HIGH);  // 高电平，关闭水泵
  lastPumpStop = millis();
  Serial.println("💧 水泵停止 - " + reason);
}

// 控制补光灯函数
void controlLight() {
  if (!lightAutoMode) return;  // 如果不是自动模式，不自动控制
  
  // 安全检查：防止频繁启动
  if (millis() - lastLightStop < minLightInterval) return;
  
  // 检查是否需要补光
  if (lightLevel < lightThreshold && !lightStatus) {
    // 启动补光灯
    lightStatus = true;
    lightStartTime = millis();
    Serial.println("💡 补光灯启动 - 光照不足，开始补光");
  }
  
  // 检查是否需要停止补光
  if (lightStatus) {
    // 条件1：达到补光时间
    if (millis() - lightStartTime > lightDuration) {
      stopLight("达到补光时间");
    }
    // 条件2：光照已达标（安全保护）
    else if (lightLevel > lightThreshold + 50) {
      stopLight("光照已达标");
    }
  }
}

// 停止补光灯
void stopLight(String reason) {
  lightStatus = false;
  lastLightStop = millis();
  Serial.println("💡 补光灯停止 - " + reason);
}

// 控制温湿度控制器函数
void controlClimate() {
  if (!climateAutoMode) return;  // 如果不是自动模式，不自动控制
  
  // 安全检查：防止频繁启动
  if (millis() - lastClimateStop < minClimateInterval) return;
  
  // 检查是否需要控制温湿度
  bool needControl = false;
  String reason = "";
  
  // 检查温度是否超出范围
  if (temperature < tempMinThreshold) {
    needControl = true;
    reason = "温度过低";
  } else if (temperature > tempMaxThreshold) {
    needControl = true;
    reason = "温度过高";
  }
  
  // 检查湿度是否超出范围
  if (humidity < humidityMinThreshold) {
    needControl = true;
    reason = "湿度过低";
  } else if (humidity > humidityMaxThreshold) {
    needControl = true;
    reason = "湿度过高";
  }
  
  // 如果需要控制且当前未运行
  if (needControl && !climateStatus) {
    // 启动温湿度控制器
    climateStatus = true;
    climateStartTime = millis();
    Serial.println("🌡️ 温湿度控制器启动 - " + reason);
  }
  
  // 检查是否需要停止控制
  if (climateStatus) {
    // 条件1：达到控制时间
    if (millis() - climateStartTime > climateDuration) {
      stopClimate("达到控制时间");
    }
    // 条件2：温湿度已达标（安全保护）
    else if ((temperature >= tempMinThreshold && temperature <= tempMaxThreshold) &&
             (humidity >= humidityMinThreshold && humidity <= humidityMaxThreshold)) {
      stopClimate("温湿度已达标");
    }
  }
}

// 停止温湿度控制器
void stopClimate(String reason) {
  climateStatus = false;
  lastClimateStop = millis();
  Serial.println("🌡️ 温湿度控制器停止 - " + reason);
}

// JSON数据接口
void handleData() {
  // 更新所有传感器数据
  updateSensorData();
  // 控制水泵（如果是自动模式）
  controlPump();
  // 控制补光灯（如果是自动模式）
  controlLight();
  // 控制温湿度控制器（如果是自动模式）
  controlClimate();
  
  // 使用统一的JSON生成函数
  String jsonResponse = getSensorDataJson();
  
  // 添加CORS头
  server.sendHeader("Access-Control-Allow-Origin", "*");
  server.sendHeader("Access-Control-Allow-Methods", "GET,POST,OPTIONS");
  server.sendHeader("Access-Control-Allow-Headers", "Content-Type");
  server.send(200, "application/json", jsonResponse);
}



// 读取土壤湿度并转换为百分比
int readSoilMoisturePercent() {
  int rawValue = analogRead(SOIL_MOISTURE_PIN);
  
  // 确保值在有效范围内
  rawValue = constrain(rawValue, WET_VALUE, DRY_VALUE);
  
  // 映射到百分比（注意：干燥时ADC值高，湿润时ADC值低）
  // 所以需要反转映射：干燥(高值)→0%，湿润(低值)→100%
  int percent = map(rawValue, DRY_VALUE, WET_VALUE, 0, 100);
  
  // 确保百分比在0-100范围内
  percent = constrain(percent, 0, 100);
  
  return percent;
}

// 更新所有传感器数据
void updateSensorData() {
  // 防止读取太频繁（DHT11最小间隔2秒）
  if (millis() - lastUpdate > 2000) {
    // 读取DHT11
    float h = dht.readHumidity();
    float t = dht.readTemperature();
    
    if (!isnan(h) && !isnan(t)) {
      humidity = h;
      temperature = t;
    }
    
    // 读取土壤湿度
    soilMoistureRaw = analogRead(SOIL_MOISTURE_PIN);
    soilMoisturePercent = readSoilMoisturePercent();
    
    // 读取光照强度
    float light = readLightLevel();
    if (light >= 0) {
      lightLevel = light;
    }
    
    lastUpdate = millis();
  }
}

void setup() {
  Serial.begin(115200);
  delay(1000);
  
  Serial.println("\n====== 🌱 家庭绿植智能养护系统 ======");
  
  // 初始化I2C总线（使用指定引脚）
  Wire.begin(BH1750_SDA_PIN, BH1750_SCL_PIN);
  
  // 初始化BH1750光照传感器
  if (initBH1750()) {
    Serial.println("✅ BH1750光照传感器初始化完成");
  } else {
    Serial.println("❌ BH1750光照传感器初始化失败");
  }
  
  // 初始化DHT11
  dht.begin();
  Serial.println("✅ DHT11传感器初始化完成");
  
  // 初始化土壤湿度传感器引脚
  pinMode(SOIL_MOISTURE_PIN, INPUT);
  Serial.println("✅ 土壤湿度传感器初始化完成");
  
  // 初始化继电器引脚
  pinMode(RELAY_PIN, OUTPUT);
  digitalWrite(RELAY_PIN, HIGH);  // 初始关闭水泵（高电平）
  Serial.println("✅ 继电器初始化完成");
  
  // 初始化OLED显示屏
  if (!display.begin(SSD1306_SWITCHCAPVCC, 0x3C)) {
    Serial.println("❌ OLED显示屏初始化失败");
  } else {
    Serial.println("✅ OLED显示屏初始化完成");
    display.clearDisplay();
    display.setTextSize(1);
    display.setTextColor(SSD1306_WHITE);
    display.setCursor(0, 0);
    display.println("HomePlantCare");
    display.println("Initializing...");
    display.display();
  }
  
  // 尝试连接Wi-Fi（客户端模式）
  Serial.println("\n📡 尝试连接Wi-Fi...");
  WiFi.mode(WIFI_STA);
  WiFi.begin(ssid, password);
  
  Serial.print("连接Wi-Fi: ");
  Serial.println(ssid);
  
  int attempts = 0;
  while (WiFi.status() != WL_CONNECTED && attempts < 20) {
    delay(500);
    Serial.print(".");
    attempts++;
  }
  
  Serial.println();
  if (WiFi.status() == WL_CONNECTED) {
    // 客户端模式连接成功
    isAPMode = false;
    Serial.println("✅ Wi-Fi连接成功（客户端模式）");
    Serial.print("📱 IP地址: ");
    Serial.println(WiFi.localIP());
    Serial.print("📶 信号强度: ");
    Serial.print(WiFi.RSSI());
    Serial.println(" dBm");
    
    // 更新OLED显示屏 - 客户端模式
    display.clearDisplay();
    display.setTextSize(1);
    display.setTextColor(SSD1306_WHITE);
    display.setCursor(0, 0);
    display.println("Mode: Client");
    display.println("----------------");
    display.print("IP: ");
    display.println(WiFi.localIP());
    display.println("");
    display.print("WiFi: ");
    display.println(ssid);
    display.print("Pwd: ");
    display.println(password);
    display.display();
  } else {
    // 客户端模式失败，启动AP模式
    isAPMode = true;
    Serial.println("❌ Wi-Fi连接失败");
    Serial.println("🔄 启动AP模式...");
    
    WiFi.mode(WIFI_AP);
    WiFi.softAPConfig(ap_ip, ap_gateway, ap_subnet);
    WiFi.softAP(ap_ssid, ap_password);
    
    Serial.println("✅ AP模式启动成功");
    Serial.print("📱 AP名称: ");
    Serial.println(ap_ssid);
    Serial.print("🔑 AP密码: ");
    Serial.println(ap_password);
    Serial.print("🌐 AP IP地址: ");
    Serial.println(WiFi.softAPIP());
    
    // 更新OLED显示屏 - AP模式
    display.clearDisplay();
    display.setTextSize(1);
    display.setTextColor(SSD1306_WHITE);
    display.setCursor(0, 0);
    display.println("Mode: AP");
    display.println("----------------");
    display.print("IP: ");
    display.println(WiFi.softAPIP());
    display.println("");
    display.print("AP Name: ");
    display.println(ap_ssid);
    display.print("AP Pwd: ");
    display.println(ap_password);
    display.display();
  }
  
  // 设置服务器路由
  server.on("/", handleRoot);
  server.on("/data", handleData);
  
  // 添加控制接口（全部添加CORS支持）
  server.on("/control/pump/on", []() {
    pumpAutoMode = false;  // 切换到手动模式
    pumpStatus = true;
    digitalWrite(RELAY_PIN, LOW);
    Serial.println("💧 手动开启水泵");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"水泵已开启\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/pump/off", []() {
    pumpAutoMode = false;  // 切换到手动模式
    pumpStatus = false;
    digitalWrite(RELAY_PIN, HIGH);
    Serial.println("💧 手动关闭水泵");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"水泵已关闭\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/pump/auto", []() {
    pumpAutoMode = true;
    Serial.println("🤖 切换到自动模式");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"已切换到自动模式\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/pump/manual", []() {
    pumpAutoMode = false;
    Serial.println("👤 切换到手动模式");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"已切换到手动模式\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/pump/threshold", []() {
    if (server.hasArg("value")) {
      pumpThreshold = server.arg("value").toInt();
      Serial.println("📊 浇水阈值更新为: " + String(pumpThreshold) + "%");
      String jsonResponse = "{\"status\":\"success\",\"message\":\"阈值已更新为 " + String(pumpThreshold) + "%\",\"threshold\":" + String(pumpThreshold) + "}";
      server.send(200, "application/json", jsonResponse);
    } else {
      String jsonResponse = "{\"status\":\"error\",\"message\":\"缺少参数\"}";
      server.send(400, "application/json", jsonResponse);
    }
  });

  // 设置浇水时长
  server.on("/control/pump/duration", []() {
    if (server.hasArg("value")) {
      int durationSec = server.arg("value").toInt();
      pumpDuration = durationSec * 1000; // 转换为毫秒
      Serial.println("⏱️ 浇水时长更新为: " + String(durationSec) + "秒");
      String jsonResponse = "{\"status\":\"success\",\"message\":\"浇水时长已更新为 " + String(durationSec) + "秒\",\"duration\":" + String(durationSec) + "}";
      server.send(200, "application/json", jsonResponse);
    } else {
      String jsonResponse = "{\"status\":\"error\",\"message\":\"缺少参数\"}";
      server.send(400, "application/json", jsonResponse);
    }
  });
  
  // 补光灯控制接口
  server.on("/control/light/on", []() {
    lightAutoMode = false;  // 切换到手动模式
    lightStatus = true;
    Serial.println("💡 手动开启补光灯");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"补光灯已开启\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/light/off", []() {
    lightAutoMode = false;  // 切换到手动模式
    lightStatus = false;
    Serial.println("💡 手动关闭补光灯");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"补光灯已关闭\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/light/auto", []() {
    lightAutoMode = true;
    Serial.println("🤖 补光灯切换到自动模式");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"已切换到自动模式\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/light/manual", []() {
    lightAutoMode = false;
    Serial.println("👤 补光灯切换到手动模式");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"已切换到手动模式\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/light/threshold", []() {
    if (server.hasArg("value")) {
      lightThreshold = server.arg("value").toInt();
      Serial.println("📊 补光阈值更新为: " + String(lightThreshold) + "lux");
      String jsonResponse = "{\"status\":\"success\",\"message\":\"阈值已更新为 " + String(lightThreshold) + "lux\",\"threshold\":" + String(lightThreshold) + "}";
      server.send(200, "application/json", jsonResponse);
    } else {
      String jsonResponse = "{\"status\":\"error\",\"message\":\"缺少参数\"}";
      server.send(400, "application/json", jsonResponse);
    }
  });

  // 设置补光时长
  server.on("/control/light/duration", []() {
    if (server.hasArg("value")) {
      int durationSec = server.arg("value").toInt();
      lightDuration = durationSec * 1000; // 转换为毫秒
      Serial.println("⏱️ 补光时长更新为: " + String(durationSec) + "秒");
      String jsonResponse = "{\"status\":\"success\",\"message\":\"补光时长已更新为 " + String(durationSec) + "秒\",\"duration\":" + String(durationSec) + "}";
      server.send(200, "application/json", jsonResponse);
    } else {
      String jsonResponse = "{\"status\":\"error\",\"message\":\"缺少参数\"}";
      server.send(400, "application/json", jsonResponse);
    }
  });
  
  // 温湿度控制器控制接口
  server.on("/control/climate/on", []() {
    climateAutoMode = false;  // 切换到手动模式
    climateStatus = true;
    Serial.println("🌡️ 手动开启温湿度控制器");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"温湿度控制器已开启\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/climate/off", []() {
    climateAutoMode = false;  // 切换到手动模式
    climateStatus = false;
    Serial.println("🌡️ 手动关闭温湿度控制器");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"温湿度控制器已关闭\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/climate/auto", []() {
    climateAutoMode = true;
    Serial.println("🤖 温湿度控制器切换到自动模式");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"已切换到自动模式\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/climate/manual", []() {
    climateAutoMode = false;
    Serial.println("👤 温湿度控制器切换到手动模式");
    String jsonResponse = "{\"status\":\"success\",\"message\":\"已切换到手动模式\"}";
    server.send(200, "application/json", jsonResponse);
  });
  
  server.on("/control/climate/temp-range", []() {
    if (server.hasArg("min") && server.hasArg("max")) {
      float min = server.arg("min").toFloat();
      float max = server.arg("max").toFloat();
      if (min < max) {
        tempMinThreshold = min;
        tempMaxThreshold = max;
        Serial.println("📊 温度范围更新为: " + String(min) + "℃ ~ " + String(max) + "℃");
        String jsonResponse = "{\"status\":\"success\",\"message\":\"温度范围已更新为 " + String(min) + "℃ ~ " + String(max) + "℃\",\"min\":" + String(min) + ",\"max\":" + String(max) + "}";
        server.send(200, "application/json", jsonResponse);
      } else {
        String jsonResponse = "{\"status\":\"error\",\"message\":\"最小值必须小于最大值\"}";
        server.send(400, "application/json", jsonResponse);
      }
    } else {
      String jsonResponse = "{\"status\":\"error\",\"message\":\"缺少参数\"}";
      server.send(400, "application/json", jsonResponse);
    }
  });
  
  server.on("/control/climate/humidity-range", []() {
    if (server.hasArg("min") && server.hasArg("max")) {
      float min = server.arg("min").toFloat();
      float max = server.arg("max").toFloat();
      if (min < max) {
        humidityMinThreshold = min;
        humidityMaxThreshold = max;
        Serial.println("📊 湿度范围更新为: " + String(min) + "% ~ " + String(max) + "%");
        String jsonResponse = "{\"status\":\"success\",\"message\":\"湿度范围已更新为 " + String(min) + "% ~ " + String(max) + "%\",\"min\":" + String(min) + ",\"max\":" + String(max) + "}";
        server.send(200, "application/json", jsonResponse);
      } else {
        String jsonResponse = "{\"status\":\"error\",\"message\":\"最小值必须小于最大值\"}";
        server.send(400, "application/json", jsonResponse);
      }
    } else {
      String jsonResponse = "{\"status\":\"error\",\"message\":\"缺少参数\"}";
      server.send(400, "application/json", jsonResponse);
    }
  });

  // 设置控制时长
  server.on("/control/climate/duration", []() {
    if (server.hasArg("value")) {
      int durationSec = server.arg("value").toInt();
      climateDuration = durationSec * 1000; // 转换为毫秒
      Serial.println("⏱️ 控制时长更新为: " + String(durationSec) + "秒");
      String jsonResponse = "{\"status\":\"success\",\"message\":\"控制时长已更新为 " + String(durationSec) + "秒\",\"duration\":" + String(durationSec) + "}";
      server.send(200, "application/json", jsonResponse);
    } else {
      String jsonResponse = "{\"status\":\"error\",\"message\":\"缺少参数\"}";
      server.send(400, "application/json", jsonResponse);
    }
  });
  
  // 添加favicon.ico处理，避免404错误
  server.on("/favicon.ico", []() {
    server.send(404, "text/plain", "Not Found");
  });
  
  // 添加CORS预检请求处理
  server.onNotFound([]() {
    if (server.method() == HTTP_OPTIONS) {
      server.sendHeader("Access-Control-Allow-Origin", "*");
      server.sendHeader("Access-Control-Allow-Methods", "GET,POST,OPTIONS");
      server.sendHeader("Access-Control-Allow-Headers", "Content-Type");
      server.send(204);
    } else {
      server.send(404, "text/plain", "Not Found");
    }
  });
  
  server.begin();
  Serial.println("✅ HTTP服务器已启动");
  Serial.println("🌐 访问地址:");
  if (WiFi.status() == WL_CONNECTED) {
    Serial.print("   http://");
    Serial.println(WiFi.localIP());
  } else {
    Serial.print("   http://");
    Serial.println(WiFi.softAPIP());
  }
  
  // 初始读取一次数据
  updateSensorData();
  
  // 打印传感器校准信息
  Serial.println("\n📏 土壤湿度传感器校准值:");
  Serial.print("   完全干燥值(空气中): ");
  Serial.println(DRY_VALUE);
  Serial.print("   完全湿润值(水中): ");
  Serial.println(WET_VALUE);
  Serial.println("================================\n");
}

void loop() {
  // 处理客户端请求
  server.handleClient();
  
  // 控制水泵
  controlPump();
  // 控制补光灯
  controlLight();
  // 控制温湿度控制器
  controlClimate();
  
  // 定期输出传感器数值（每10秒）
  static unsigned long lastSensorPrint = 0;
  if (millis() - lastSensorPrint > 10000) {  // 每10秒输出一次
    // 更新传感器数据
    updateSensorData();
    
    Serial.print("["); 
    Serial.print(millis() / 1000);
    Serial.print("s] ");
    Serial.print("温度: ");
    Serial.print(temperature, 1);
    Serial.print("°C, ");
    Serial.print("湿度: ");
    Serial.print(humidity, 1);
    Serial.print("%, ");
    Serial.print("土壤: ");
    Serial.print(soilMoisturePercent);
    Serial.print("%, 光照: ");
    Serial.print(lightLevel, 1);
    Serial.print(" lux | 水泵: ");
    Serial.print(pumpStatus ? "ON" : "OFF");
    Serial.print(" | 补光灯: ");
    Serial.print(lightStatus ? "ON" : "OFF");
    Serial.print(" | 温湿度控制: ");
    Serial.print(climateStatus ? "ON" : "OFF");
    Serial.print(" | 模式: ");
    Serial.print(isAPMode ? "AP" : "STA");
    Serial.print(" | IP: ");
    Serial.println(isAPMode ? WiFi.softAPIP().toString() : WiFi.localIP().toString());
    
    lastSensorPrint = millis();
  }
  
  delay(10);  // 短暂延迟
}