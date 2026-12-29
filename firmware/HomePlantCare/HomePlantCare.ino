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

// Wi-Fi重连相关变量
unsigned long lastWiFiCheck = 0;
const unsigned long wifiCheckInterval = 10000;  // 每10秒检查一次Wi-Fi状态
unsigned int wifiReconnectAttempts = 0;
const unsigned int maxReconnectAttempts = 3;    // 最大重连尝试次数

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

// 获取土壤湿度状态（用于JSON）
String getSoilStatus() {
  int wetThreshold = pumpThreshold + 30;
  if (soilMoisturePercent < pumpThreshold) return "dry";
  else if (soilMoisturePercent < wetThreshold) return "normal";
  else return "wet";
}

// 获取光照强度状态（用于JSON）
String getLightStatus() {
  int highThreshold = lightThreshold + 1000;
  if (lightLevel < lightThreshold) return "dim";
  else if (lightLevel < highThreshold) return "light-normal";
  else return "very-bright";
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

// 检查并尝试重连Wi-Fi
void checkAndReconnectWiFi() {
  if (isAPMode) return;  // AP模式下不进行重连检查
  
  if (millis() - lastWiFiCheck > wifiCheckInterval) {
    lastWiFiCheck = millis();
    
    if (WiFi.status() != WL_CONNECTED) {
      Serial.println("❌ Wi-Fi连接断开，尝试重连...");
      
      // 更新OLED显示连接状态
      updateOLEDConnectionStatus("Reconnecting...");
      
      WiFi.disconnect();
      delay(1000);
      WiFi.reconnect();
      
      int attempts = 0;
      while (WiFi.status() != WL_CONNECTED && attempts < 10) {
        delay(500);
        Serial.print(".");
        attempts++;
      }
      
      if (WiFi.status() == WL_CONNECTED) {
        wifiReconnectAttempts = 0; // 重置重连计数
        Serial.println("\n✅ Wi-Fi重连成功");
        Serial.print("📱 IP地址: ");
        Serial.println(WiFi.localIP());
        
        // 更新OLED显示
        updateOLEDConnectionStatus("Connected");
      } else {
        wifiReconnectAttempts++;
        Serial.println("\n❌ Wi-Fi重连失败 (" + String(wifiReconnectAttempts) + "/" + String(maxReconnectAttempts) + ")");
        
        if (wifiReconnectAttempts >= maxReconnectAttempts) {
          Serial.println("🔄 重连次数超过限制，切换到AP模式...");
          switchToAPMode();
        }
      }
    }
  }
}

// 切换到AP模式
void switchToAPMode() {
  isAPMode = true;
  wifiReconnectAttempts = 0;
  
  // 停止Web服务器
  server.stop();
  delay(1000);
  
  // 配置AP模式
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
  
  // 重新启动Web服务器
  server.begin();
  
  // 更新OLED显示
  updateOLEDConnectionStatus("AP Mode");
}

// 更新OLED连接状态显示
void updateOLEDConnectionStatus(const String& status) {
  display.clearDisplay();
  display.setTextSize(1);
  display.setTextColor(SSD1306_WHITE);
  display.setCursor(0, 0);
  
  if (isAPMode) {
    display.println("Mode: AP");
    display.println("----------------");
    display.print("IP: ");
    display.println(WiFi.softAPIP());
    display.println("");
    display.print("AP Name: ");
    display.println(ap_ssid);
    display.print("AP Pwd: ");
    display.println(ap_password);
  } else {
    display.println("Mode: Client");
    display.println("----------------");
    display.print("IP: ");
    display.println(WiFi.localIP());
    display.println("");
    display.print("WiFi: ");
    display.println(ssid);
    display.print("Pwd: ");
    display.println(password);
    display.print("Status: ");
    display.println(status);
  }
  
  display.display();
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
    
    // 使用新函数更新OLED显示
    updateOLEDConnectionStatus("Connected");
  } else {
    // 客户端模式失败，启动AP模式
    switchToAPMode();
  }
  
  // 设置服务器路由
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
  // 检查Wi-Fi连接状态并尝试重连
  checkAndReconnectWiFi();
  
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