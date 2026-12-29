# 服务端（Node.js + Express + MySQL）

ESP32 与 Android 之间的中间层：启动时连接 MySQL、自动建表，按间隔轮询 ESP32 的 `/data` 写入数据库，
并向 App 提供历史数据接口。

## 目录

| 文件 | 说明 |
| --- | --- |
| `server.js` | 入口：命令交互连接 ESP32、定时轮询入库、HTTP 接口 |
| `package.json` / `package-lock.json` | 依赖：express 5、mysql、cors、axios、dotenv |
| `.env.example` | 环境变量模板（复制为 `.env` 后填写真实值） |
| `start-server.bat` | Windows 下双击启动（等价于 `node server.js`） |

## 运行

```bash
# 1) 建库（表由服务端自动创建，库需要先建好）
mysql -u root -p -e "CREATE DATABASE homeplantcare DEFAULT CHARSET utf8mb4;"

# 2) 安装依赖
npm install

# 3) 配置环境变量
cp .env.example .env     # 修改 DB_USER / DB_PASSWORD / DB_NAME 等

# 4) 启动
node server.js           # 或 npm start
```

启动后终端会提示输入 ESP32 的 IP：

- Client 模式：输入路由器给 ESP32 分配的 IP，如 `192.168.1.100`
- AP 模式：直接回车，使用 `.env` 中 `ESP32_AP_MODE_IP`（默认 `192.168.4.1`）

连接成功后每 60 秒轮询一次 `/data`，把环境数据写入 `environment_data`、设备状态写入 `device_data`。

## 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/status` | 与 ESP32 的连接状态、当前模式、设备 IP |
| GET | `/api/environment` | `environment_data` 全量历史，按时间倒序（App 历史页使用） |
| GET | `/health` | 健康检查 |

## 环境变量

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DB_HOST` / `DB_PORT` | `localhost` / `3306` | MySQL 地址与端口 |
| `DB_USER` / `DB_PASSWORD` / `DB_NAME` | `esp32` / 无 / `homeplantcare` | 数据库账号、密码、库名 |
| `SERVER_PORT` | `3000` | HTTP 监听端口 |
| `ESP32_AP_MODE_IP` | `192.168.4.1` | AP 模式下 ESP32 的固定地址 |

## 已知问题

- `storeSensorData()` 中字段名写成 `data.soistureRaw`（应为 `soilMoistureRaw`），入库的 `soil_moisture_raw` 恒为 0
- 轮询间隔注释写「每 10 秒」，实际 `pollInterval = 60000`（60 秒）
- 数据库连接失败时直接 `return`，不会重试
- 单设备设计，不支持多设备并发；接口一次返回全量历史，未分页
