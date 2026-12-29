require('dotenv').config();
const express = require('express');
const mysql = require('mysql');
const cors = require('cors');
const axios = require('axios');
const readline = require('readline');

const app = express();
const port = process.env.SERVER_PORT || 3000;

// 中间件
app.use(cors());
app.use(express.json());

// MySQL数据库连接配置
const db = mysql.createConnection({
  host: process.env.DB_HOST || 'localhost',
  port: process.env.DB_PORT || 3306,
  user: process.env.DB_USER || 'esp32',
  password: process.env.DB_PASSWORD,
  database: process.env.DB_NAME || 'homeplantcare'
});

// ESP32连接配置
let esp32Config = {
  ip: null,           // 用户输入的IP
  apModeIp: process.env.ESP32_AP_MODE_IP || '192.168.4.1',  // AP模式固定IP
  currentMode: 'client',    // 'client' 或 'ap'
  isConnected: false
};

// 创建命令行接口
const rl = readline.createInterface({
  input: process.stdin,
  output: process.stdout
});

// 连接数据库
db.connect((err) => {
  if (err) {
    console.error('数据库连接失败:', err);
    return;
  }
  console.log('✅ 数据库连接成功');
  
  // 创建数据表
  createTables();
  
  // 启动HTTP服务器
  startHttpServer();
  
  // 启动ESP32连接流程
  setTimeout(startESP32Connection, 1000);
});

// 创建数据表
function createTables() {
  // 环境数据表（包括传感器数据和阈值设置）
  const createEnvironmentTable = `
    CREATE TABLE IF NOT EXISTS environment_data (
      id INT AUTO_INCREMENT PRIMARY KEY,
      timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
      temperature FLOAT,
      humidity FLOAT,
      lightLevel FLOAT,
      soilMoistureRaw INT,
      soilMoisturePercent INT,
      soilStatus VARCHAR(10),
      lightSensorStatus VARCHAR(20),
      pumpThreshold INT DEFAULT 30,
      lightThreshold INT DEFAULT 200,
      tempMinThreshold FLOAT DEFAULT 18.0,
      tempMaxThreshold FLOAT DEFAULT 28.0,
      humidityMinThreshold FLOAT DEFAULT 40.0,
      humidityMaxThreshold FLOAT DEFAULT 70.0
    )
  `;
  
  // 设备表（设备状态、模式和阈值设置）
  const createDeviceTable = `
    CREATE TABLE IF NOT EXISTS device_data (
      id INT AUTO_INCREMENT PRIMARY KEY,
      timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
      pumpStatus VARCHAR(3) DEFAULT 'OFF',
      pumpAutoMode BOOLEAN DEFAULT FALSE,
      pumpThreshold INT DEFAULT 30,
      pumpDuration INT DEFAULT 5000,
      lightStatus VARCHAR(3) DEFAULT 'OFF',
      lightAutoMode BOOLEAN DEFAULT FALSE,
      lightThreshold INT DEFAULT 200,
      lightDuration INT DEFAULT 60000,
      climateStatus VARCHAR(3) DEFAULT 'OFF',
      climateAutoMode BOOLEAN DEFAULT FALSE,
      climateDuration INT DEFAULT 30000,
      tempMinThreshold FLOAT DEFAULT 18.0,
      tempMaxThreshold FLOAT DEFAULT 28.0,
      humidityMinThreshold FLOAT DEFAULT 40.0,
      humidityMaxThreshold FLOAT DEFAULT 70.0
    )
  `;
  
  // 执行创建表的SQL语句
  db.query(createEnvironmentTable, (err) => {
    if (err) console.error('创建环境数据表失败:', err);
    else console.log('✅ 环境数据表创建成功');
  });
  
  db.query(createDeviceTable, (err) => {
    if (err) console.error('创建设备表失败:', err);
    else console.log('✅ 设备表创建成功');
  });
}

// 启动ESP32连接流程
function startESP32Connection() {
  console.log('\n========================================');
  console.log('🌱 ESP32 连接配置');
  console.log('========================================');
  console.log('请输入ESP32的IP地址:');
  console.log('  - 客户端模式: 输入ESP32的IP (如: 192.168.1.100)');
  console.log('  - AP模式: 直接按回车使用默认 192.168.4.1');
  console.log('========================================\n');
  
  rl.question('ESP32 IP地址: ', (input) => {
    const ip = input.trim();
    
    if (ip) {
      // 用户输入了IP，尝试客户端模式
      esp32Config.ip = ip;
      esp32Config.currentMode = 'client';
      console.log(`\n🔄 尝试连接ESP32客户端模式 (IP: ${ip})...`);
      tryConnectESP32(ip);
    } else {
      // 用户直接回车，使用AP模式
      esp32Config.ip = esp32Config.apModeIp;
      esp32Config.currentMode = 'ap';
      console.log(`\n🔄 使用AP模式连接 (IP: ${esp32Config.apModeIp})...`);
      tryConnectESP32(esp32Config.apModeIp);
    }
  });
}

// 尝试连接ESP32
async function tryConnectESP32(ip) {
  const url = `http://${ip}/data`;
  
  try {
    console.log(`📡 正在连接: ${url}`);
    const response = await axios.get(url, { timeout: 5000 });
    
    if (response.status === 200 && response.data) {
      console.log('✅ ESP32连接成功!');
      console.log(`📱 当前模式: ${esp32Config.currentMode === 'client' ? '客户端模式' : 'AP模式'}`);
      console.log(`🌐 ESP32 IP: ${ip}`);
      esp32Config.isConnected = true;
      
      // 存储首次获取的数据
      storeSensorData(response.data);
      
      // 启动定时轮询
      startPolling();
      
      // 启动HTTP服务器
      startHttpServer();
    }
  } catch (error) {
    console.error(`❌ 连接失败: ${error.message}`);
    
    if (esp32Config.currentMode === 'client') {
      // 客户端模式失败，尝试AP模式
      console.log('\n🔄 客户端模式连接失败，尝试AP模式...');
      esp32Config.currentMode = 'ap';
      esp32Config.ip = esp32Config.apModeIp;
      tryConnectESP32(esp32Config.apModeIp);
    } else {
      // AP模式也失败
      console.log('\n❌ AP模式也连接失败，请检查:');
      console.log('   1. ESP32是否已启动');
      console.log('   2. 电脑是否连接到ESP32的WiFi热点 (ESP32_Plant)');
      console.log('   3. IP地址是否正确');
      
      rl.question('\n按回车键重新输入IP，或输入 "exit" 退出: ', (answer) => {
        if (answer.trim().toLowerCase() === 'exit') {
          process.exit(0);
        } else {
          startESP32Connection();
        }
      });
    }
  }
}

// 定时轮询ESP32数据
function startPolling() {
  const pollInterval = 60000; // 每10秒轮询一次
  
  console.log(`\n📡 启动数据轮询 (间隔: ${pollInterval/1000}秒)`);
  
  setInterval(async () => {
    if (!esp32Config.isConnected) return;
    
    const url = `http://${esp32Config.ip}/data`;
    
    try {
      const response = await axios.get(url, { timeout: 5000 });
      
      if (response.status === 200 && response.data) {
        console.log('\n📡 接收到传感器数据:', JSON.stringify(response.data, null, 2));
        storeSensorData(response.data);
      }
    } catch (error) {
      console.error(`❌ 轮询失败: ${error.message}`);
      
      // 如果连接断开，尝试重新连接
      if (error.code === 'ECONNREFUSED' || error.code === 'ETIMEDOUT') {
        console.log('🔄 连接断开，尝试重新连接...');
        esp32Config.isConnected = false;
        tryConnectESP32(esp32Config.ip);
      }
    }
  }, pollInterval);
}

// 存储传感器数据到数据库
function storeSensorData(data) {
  // 存储环境数据
  const envSql = `INSERT INTO environment_data 
    (temperature, humidity, lightLevel, soilMoistureRaw, soilMoisturePercent, soilStatus, lightSensorStatus,
     pumpThreshold, lightThreshold, tempMinThreshold, tempMaxThreshold, humidityMinThreshold, humidityMaxThreshold)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`;
  
  const envValues = [
    data.temperature || 0,
    data.humidity || 0,
    data.lightLevel || 0,
    data.soistureRaw || 0,
    data.soilMoisturePercent || 0,
    data.soilStatus || 'dry',
    data.lightSensorStatus || 'dim',
    data.pumpThreshold || 30,
    data.lightThreshold || 200,
    data.tempMinThreshold || 18.0,
    data.tempMaxThreshold || 28.0,
    data.humidityMinThreshold || 40.0,
    data.humidityMaxThreshold || 70.0
  ];
  
  db.query(envSql, envValues, (err) => {
    if (err) console.error('存储环境数据失败:', err);
    else console.log('✅ 环境数据存储成功');
  });
  
  // 存储设备数据
  const deviceSql = `INSERT INTO device_data 
    (pumpStatus, pumpAutoMode, pumpThreshold, pumpDuration,
     lightStatus, lightAutoMode, lightThreshold, lightDuration,
     climateStatus, climateAutoMode, climateDuration,
     tempMinThreshold, tempMaxThreshold, humidityMinThreshold, humidityMaxThreshold)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`;
  
  const deviceValues = [
    data.pumpStatus || 'OFF',
    data.pumpAutoMode || false,
    data.pumpThreshold || 30,
    data.pumpDuration || 5000,
    data.lightStatus || 'OFF',
    data.lightAutoMode || false,
    data.lightThreshold || 200,
    data.lightDuration || 60000,
    data.climateStatus || 'OFF',
    data.climateAutoMode || false,
    data.climateDuration || 30000,
    data.tempMinThreshold || 18.0,
    data.tempMaxThreshold || 28.0,
    data.humidityMinThreshold || 40.0,
    data.humidityMaxThreshold || 70.0
  ];
  
  db.query(deviceSql, deviceValues, (err) => {
    if (err) console.error('存储设备数据失败:', err);
    else console.log('✅ 设备数据存储成功');
  });
}

// 启动HTTP服务器
function startHttpServer() {
  // API路由 - 查看ESP32连接状态
  app.get('/api/status', (req, res) => {
    res.json({
      esp32Connected: esp32Config.isConnected,
      esp32Mode: esp32Config.currentMode,
      esp32Ip: esp32Config.ip
    });
  });
  
  // API路由 - 获取环境数据历史记录（App同步使用）
  app.get('/api/environment', (req, res) => {
    const sql = `SELECT * FROM environment_data ORDER BY timestamp DESC`;
    
    db.query(sql, (err, results) => {
      if (err) {
        console.error('查询环境数据失败:', err);
        res.status(500).json({ status: 'error', message: '查询失败' });
        return;
      }
      res.json({ status: 'success', data: results });
    });
  });
  
  // 健康检查接口
  app.get('/health', (req, res) => {
    res.status(200).json({ status: 'ok', message: '服务器运行正常' });
  });
  
  app.listen(port, () => {
    console.log(`\n🚀 HTTP服务器运行在 http://localhost:${port}`);
    console.log('📊 可用接口:');
    console.log(`   - GET http://localhost:${port}/api/status      - 查看ESP32连接状态`);
    console.log(`   - GET http://localhost:${port}/api/environment - 获取环境历史数据`);
    console.log(`   - GET http://localhost:${port}/health          - 服务器健康检查`);
    console.log('\n💡 提示: 按 Ctrl+C 停止服务器\n');
  });
}

// 处理程序退出
process.on('SIGINT', () => {
  console.log('\n👋 正在关闭服务器...');
  db.end();
  rl.close();
  process.exit(0);
});
