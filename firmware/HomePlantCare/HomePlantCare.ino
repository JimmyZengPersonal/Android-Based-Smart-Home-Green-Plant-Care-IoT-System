#include <WiFi.h>
#include <DHT.h>
#include <WebServer.h>
#include <ArduinoJson.h>
#include <Wire.h>

// Wi-Fi 配置
const char* ssid = "YOUR_WIFI_SSID";
const char* password = "YOUR_WIFI_PASSWORD";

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

// 水泵控制变量
bool pumpAutoMode = false;     // 是否自动模式
bool pumpStatus = false;       // 水泵当前状态
int pumpThreshold = 30;        // 自动浇水的阈值（百分比）
unsigned long pumpStartTime = 0;
unsigned long pumpDuration = 5000;     // 每次浇水持续时间（毫秒）
unsigned long lastPumpStop = 0;        // 上次停止时间
unsigned long minPumpInterval = 30000; // 最小间隔时间（毫秒）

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
  if (lightLevel < 50) return "黑暗";
  else if (lightLevel < 200) return "昏暗";
  else if (lightLevel < 500) return "正常";
  else if (lightLevel < 1000) return "明亮";
  else return "非常明亮";
}

// 获取光照强度状态
String getLightStatus() {
  if (lightLevel < 50) return "dark";
  else if (lightLevel < 200) return "dim";
  else if (lightLevel < 500) return "normal";
  else if (lightLevel < 1000) return "bright";
  else return "very-bright";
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
  html += ".dark { background: #2c3e50; color: white; }";
  html += ".dim { background: #7f8c8d; color: white; }";
  html += ".light-normal { background: #f1c40f; color: #2c3e50; }";
  html += ".bright { background: #f39c12; color: white; }";
  html += ".very-bright { background: #e74c3c; color: white; }";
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
  html += "function getSoilStatusClass(percent) {";
  html += "  if (percent < 30) return 'dry';";
  html += "  if (percent < 70) return 'normal';";
  html += "  return 'wet';";
  html += "}";
  html += "function getSoilStatusText(percent) {";
  html += "  if (percent < 30) return '干燥';";
  html += "  if (percent < 70) return '正常';";
  html += "  return '湿润';";
  html += "}";
  html += "function getLightStatusClass(lux) {";
  html += "  if (lux < 50) return 'dark';";
  html += "  if (lux < 200) return 'dim';";
  html += "  if (lux < 500) return 'light-normal';";
  html += "  if (lux < 1000) return 'bright';";
  html += "  return 'very-bright';";
  html += "}";
  html += "function getLightStatusText(lux) {";
  html += "  if (lux < 50) return '黑暗';";
  html += "  if (lux < 200) return '昏暗';";
  html += "  if (lux < 500) return '正常';";
  html += "  if (lux < 1000) return '明亮';";
  html += "  return '非常明亮';";
  html += "}";
  html += "function refreshData() {";
  html += "  fetch('/data')";
  html += "    .then(response => response.json())";
  html += "    .then(data => {";
  html += "      document.getElementById('temp').innerText = data.temperature.toFixed(1);";
  html += "      document.getElementById('humi').innerText = data.humidity.toFixed(1);";
  html += "      document.getElementById('soil-raw').innerText = data.soilMoistureRaw;";
  html += "      document.getElementById('soil-percent').innerText = data.soilMoisturePercent;";
  html += "      document.getElementById('soil-status').innerText = getSoilStatusText(data.soilMoisturePercent);";
  html += "      document.getElementById('soil-status').className = 'status ' + getSoilStatusClass(data.soilMoisturePercent);";
  html += "      document.getElementById('light-value').innerText = data.lightLevel.toFixed(1);";
  html += "      document.getElementById('light-status').innerText = getLightStatusText(data.lightLevel);";
  html += "      document.getElementById('light-status').className = 'light-status ' + getLightStatusClass(data.lightLevel);";
  html += "      document.getElementById('update-time').innerText = new Date().toLocaleTimeString();";
  html += "      // 更新水泵状态";
  html += "      document.getElementById('pump-status').innerText = data.pumpStatus;";
  html += "      document.getElementById('pump-status').className = 'pump-status ' + (data.pumpStatus === 'ON' ? 'pump-on' : 'pump-off');";
  html += "      document.getElementById('pump-mode').innerText = data.pumpAutoMode ? '自动' : '手动';";
  html += "      document.getElementById('pump-threshold').innerText = data.pumpThreshold;";
  html += "      document.getElementById('pump-duration').innerText = (data.pumpDuration / 1000).toFixed(0);";
  html += "    });";
  html += "}";
  html += "// 控制水泵";
  html += "function controlPump(action) {";
  html += "  fetch('/control/pump/' + action)";
  html += "    .then(response => response.json())";
  html += "    .then(data => {";
  html += "      console.log(data.message);";
  html += "      refreshData(); // 刷新数据";
  html += "    });";
  html += "}";
  html += "// 设置阈值";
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
  html += "<div style='color: #666; margin-top: 5px;'>°C</div>";
  html += "</div>";
  
  // 湿度传感器
  html += "<div class='sensor-item'>";
  html += "<div class='sensor-label'>💧 空气湿度</div>";
  html += "<div class='humi' id='humi'>" + String(humidity, 1) + "</div>";
  html += "<div style='color: #666; margin-top: 5px;'>%</div>";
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
  
  html += "</div>";  // 控制面板结束
  
  // 状态信息框
  html += "<div class='info-box'>";
  html += "<h3>📊 系统状态</h3>";
  html += "<p>当前时间: <span id='update-time'>" + String(__TIME__) + "</span></p>";
  html += "<p>设备IP: " + WiFi.localIP().toString() + "</p>";
  html += "</div>";
  
  html += "<footer>";
  html += "<p><small>🌐 API接口: <a href='/data'>/data</a> | <a href='/api/data'>/api/data</a></small></p>";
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
  html += "        var lightStatus = document.getElementById('light-status');";
  html += "        lightStatus.textContent = data.lightStatus === 'dark' ? '黑暗' : (data.lightStatus === 'dim' ? '昏暗' : (data.lightStatus === 'normal' ? '正常' : (data.lightStatus === 'bright' ? '明亮' : '非常明亮')));";
  html += "        lightStatus.className = 'light-status ' + data.lightStatus;";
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
  if (soilMoisturePercent < 30) return "干燥";
  else if (soilMoisturePercent < 70) return "正常";
  else return "湿润";
}

// 获取土壤湿度状态（用于JSON）
String getSoilStatus() {
  if (soilMoisturePercent < 30) return "dry";
  else if (soilMoisturePercent < 70) return "normal";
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

// JSON数据接口
void handleData() {
  // 更新所有传感器数据
  updateSensorData();
  // 控制水泵（如果是自动模式）
  controlPump();
  
  // 使用ArduinoJson库创建JSON响应
  StaticJsonDocument<512> doc;
  doc["temperature"] = temperature;
  doc["humidity"] = humidity;
  doc["lightLevel"] = lightLevel;
  doc["soilMoistureRaw"] = soilMoistureRaw;
  doc["soilMoisturePercent"] = soilMoisturePercent;
  doc["soilStatus"] = getSoilStatus();
  doc["lightStatus"] = getLightStatus();
  doc["pumpStatus"] = pumpStatus ? "ON" : "OFF";
  doc["pumpAutoMode"] = pumpAutoMode;
  doc["pumpThreshold"] = pumpThreshold;
  doc["pumpDuration"] = pumpDuration;
  doc["timestamp"] = millis() / 1000;
  doc["ip"] = WiFi.localIP().toString();
  doc["status"] = "success";
  
  String jsonResponse;
  serializeJson(doc, jsonResponse);
  
  // 添加CORS头
  server.sendHeader("Access-Control-Allow-Origin", "*");
  server.send(200, "application/json", jsonResponse);
}

// 带CORS的API接口
void handleDataWithCORS() {
  updateSensorData();
  
  StaticJsonDocument<300> doc;
  doc["temperature"] = temperature;
  doc["humidity"] = humidity;
  doc["lightLevel"] = lightLevel;
  doc["soilMoisture"] = soilMoisturePercent;
  doc["pumpStatus"] = pumpStatus ? "ON" : "OFF";
  doc["timestamp"] = millis() / 1000;
  
  String jsonResponse;
  serializeJson(doc, jsonResponse);
  
  sendJsonWithCors(jsonResponse);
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
  
  // 连接Wi-Fi
  WiFi.mode(WIFI_STA);  // 设置为客户端模式
  WiFi.begin(ssid, password);
  
  Serial.print("连接Wi-Fi: ");
  Serial.println(ssid);
  
  int attempts = 0;
  while (WiFi.status() != WL_CONNECTED && attempts < 10) {
    delay(500);
    Serial.print(".");
    attempts++;
  }
  
  Serial.println();
  if (WiFi.status() == WL_CONNECTED) {
    Serial.println("✅ Wi-Fi连接成功");
    Serial.print("📱 IP地址: ");
    Serial.println(WiFi.localIP());
    Serial.print("📶 信号强度: ");
    Serial.print(WiFi.RSSI());
    Serial.println(" dBm");
  } else {
    Serial.println("❌ Wi-Fi连接失败");
    // 尝试使用AP模式
    Serial.println("启动AP模式...");
    WiFi.softAP("ESP32_Plant", "YOUR_AP_PASSWORD");
    Serial.print("AP IP地址: ");
    Serial.println(WiFi.softAPIP());
  }
  
  // 设置服务器路由
  server.on("/", handleRoot);
  server.on("/data", handleData);
  server.on("/api/data", handleDataWithCORS);  // 带CORS的API
  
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
  
  // 定期输出传感器数值（每10秒）
  static unsigned long lastSensorPrint = 0;
  if (millis() - lastSensorPrint > 10000) {  // 每10秒输出一次
    // 更新传感器数据
    updateSensorData();
    
    Serial.print("传感器更新: ");
    Serial.print("["); 
    Serial.print(millis() / 1000);
    Serial.print("s] ");
    Serial.print("温度: ");
    Serial.print(temperature, 1);
    Serial.print("°C, ");
    Serial.print("湿度: ");
    Serial.print(humidity, 1);
    Serial.print("%, ");
    Serial.print("土壤湿度: ");
    Serial.print(soilMoistureRaw);
    Serial.print(" (");
    Serial.print(soilMoisturePercent);
    Serial.print("%) - ");
    Serial.print(getSoilStatus());
    Serial.print(", 光照: ");
    Serial.print(lightLevel, 1);
    Serial.print(" lux - ");
    Serial.print(getLightStatus());
    Serial.print(" | 水泵: ");
    Serial.print(pumpStatus ? "ON" : "OFF");
    Serial.print(" | 模式: ");
    Serial.println(pumpAutoMode ? "自动" : "手动");
    
    lastSensorPrint = millis();
  }
  
  delay(10);  // 短暂延迟
}