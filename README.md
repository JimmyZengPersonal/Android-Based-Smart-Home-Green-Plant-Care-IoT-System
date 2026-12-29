# 基于 Android 的家庭绿植智能养护系统

> 本科毕业设计项目 · IoT 三端架构（ESP32 硬件端 + Node.js 服务端 + Android 移动端）
> 配套毕业论文《基于 Android 的家庭绿植智能养护系统移动端设计与实现》

**毕业设计题目**

- 中文：基于 Android 的家庭绿植智能养护系统移动端设计与实现
- 英文：Design and Implementation of a Mobile Terminal for Intelligent Home Green Plant Maintenance System Based on Android

**作者与仓库**

本项目是本论文作者本人的毕业设计项目，仓库包含毕业论文与硬件端、服务端、移动端三端的全部源代码及迭代历史。

- 作者 GitHub 账号：[@JimmyZengPersonal](https://github.com/JimmyZengPersonal)
- 仓库地址：<https://github.com/JimmyZengPersonal/Android-Based-Smart-Home-Green-Plant-Care-IoT-System>
- 论文原文：[`docs/基于Android的家庭绿植智能养护系统移动端设计与实现.docx`](docs/基于Android的家庭绿植智能养护系统移动端设计与实现.docx)

系统通过 ESP32 采集家庭绿植环境的**温度、湿度、土壤湿度、光照强度**，在本地 OLED 屏幕上实时显示，并通过 HTTP 提供数据与控制接口；Node.js 服务端定时轮询设备、把数据写入 MySQL 并提供历史数据接口；Android 客户端负责数据展示、远程手动控制与阈值设置，并能在设备 AP 直连与家庭局域网两种模式下工作。

## 系统架构

```mermaid
flowchart LR
    subgraph HW["硬件端 ESP32（固件）"]
        S["传感器<br/>DHT11 / 土壤湿度 / BH1750"] --> M["主控逻辑<br/>自动/手动控制"]
        M --> R["继电器<br/>水泵 / 补光灯 / 温湿度控制器"]
        M --> O["SSD1306 OLED<br/>本地状态显示"]
        M --> W["WebServer :80<br/>/data、/control/*"]
    end

    subgraph SV["服务端 Node.js + Express（:3000）"]
        P["定时轮询 /data<br/>（60s）"] --> DB[("MySQL<br/>environment_data / device_data")]
        API["/api/environment<br/>/api/status /health"]
        DB --> API
    end

    subgraph APP["Android 客户端"]
        A1["数据页 / 历史曲线"]
        A2["控制页<br/>水泵 · 补光灯 · 温湿度"]
        A3["设置页<br/>设备地址 / 服务器地址"]
    end

    W -- "HTTP JSON" --> P
    API -- "历史数据" --> A1
    APP -- "控制指令 /control/*" --> W
```

两种典型组网方式：

| 模式 | 说明 | ESP32 地址 | PC 服务端地址 |
| --- | --- | --- | --- |
| AP 直连（默认，无路由器可用） | ESP32 自建热点 `ESP32_Plant`，手机/电脑连上该热点 | `192.168.4.1` | `192.168.4.2:3000` |
| 局域网 Client 模式 | ESP32 与手机、电脑连同一台路由器 | 路由器分配 | `<PC 局域网 IP>:3000` |

App 的「设置」页对两种模式都做了自动扫描（`192.168.4.1`、`192.168.43.x`、`192.168.1.x`、`192.168.0.x` 等网段）。

## 仓库结构

仓库里只保存**当前最新版本**的代码：三端各只有一份工程，历史版本不另存文件夹，而是体现在 git 提交历史里，并用 tag 标注（`android-v1` … `android-v6`、`firmware-v1` … `firmware-v5`）。回看某一版执行 `git checkout android-v3` 即可。

```
.
├── android/                      # 安卓端（Android Studio 工程，当前为最终版 V6）
│   ├── app/                      # 13 个 Java 源文件 + 布局、资源
│   ├── build.gradle.kts / settings.gradle.kts / gradle.properties
│   └── gradle/ gradlew gradlew.bat
├── firmware/
│   └── HomePlantCare/HomePlantCare.ino   # 硬件端（Arduino sketch，当前为最终版 V5）
├── server/                       # 服务端（Node.js + Express + MySQL）
│   ├── server.js
│   ├── package.json / package-lock.json
│   ├── .env.example              # 环境变量模板（复制为 .env 后填写）
│   └── start-server.bat
├── docs/
│   ├── 版本迭代记录.md           # 每个版本改了什么
│   └── 基于Android的家庭绿植智能养护系统移动端设计与实现.docx  # 毕业论文
├── release/                      # 本地留存的 Release APK（已被 .gitignore 忽略，不入库）
├── .gitattributes / .gitignore
└── README.md
```

> 固件放在 `HomePlantCare/HomePlantCare.ino`：Arduino IDE 要求 sketch 目录名与 `.ino` 文件名一致才能直接打开编译。

## 版本迭代总览

每次迭代对应一个提交与一个 tag，`git log --oneline --decorate` 即可看到完整演进过程。

### 安卓端（6 个版本）

| 阶段 | 标签 | 时间 | 关键进展 |
| --- | --- | --- | --- |
| V1 | `android-v1` | 2025-12 | 单 Activity 起步：设备自动发现 / 连接、温湿度实时显示、自动刷新；水泵控制此时由固件内置网页完成 |
| V2 | `android-v2` | 2026-03-11 | 引入 `BottomNavigationView` + Fragment 三页（数据 / 控制 / 设置），App 内可开关水泵、设阈值与浇水时长、切换自动模式 |
| V3 | `android-v3` | 2026-03-23 | 功能铺开：气候、补光、水泵三个控制页 + 数据页 + 历史页；接入 MPAndroidChart 折线图；本地 SQLite 落库（`PlantDatabaseHelper` / `PlantDataDao`） |
| V4 | `android-v4` | 2026-04-11 | 按传统 MVC 重构：Activity 只做调度与视图，数据统一经 `ApiClient`；接入 Node 服务端历史接口（`/api/environment?limit=`），历史页先从服务端增量同步进本地 SQLite 再出图，同步失败只用本地已有数据 |
| V5 | `android-v5` | 2026-05-31 | 功能补齐后的「完整但冗余」版本：设置页的连接状态由静态显示改为主动探测（`verifyConnectionStatus` / `verifyNodeServerConnectionStatus`），控制页细节调整；同时残留了被 `//` 标记的旧数据库代码（DataFragment 中未使用的 `dbHelper` / `plantDataDao`、DAO 里的 `insertData` / `getAllData` / `getRecentData` 等不再调用的方法） |
| V6 | `android-v6` | 2026-06-15 | 定稿清理：删除 V5 残留的冗余字段与 DAO 旧方法，去掉 `PlantDataDao.HistoryData` 包装类统一复用 `PlantData`（时间戳由字符串改为 `long`），功能保持不变。最终 13 个 Java 源文件、约 4200 行 |

### 硬件端（5 个版本）

| 阶段 | 标签 | 时间 | 关键进展 |
| --- | --- | --- | --- |
| V1 | `firmware-v1` | 2026-03-11 | DHT11 + 土壤湿度 + BH1750 采集，继电器控制水泵，自动/手动浇水与阈值、时长配置；自带 HTML 控制面板（`/`）与 `/api/data`；先连路由器 STA，失败则自动开热点 `ESP32_Plant` 兜底 |
| V2 | `firmware-v2` | 2026-03-20 | 扩展到三路：新增补光灯（阈值/时长/自动）、温湿度控制器（温度区间、湿度区间/时长/自动）；内置网页同步扩展 |
| V3 | `firmware-v3` | 2026-03-26 | 增加 SSD1306 OLED 状态显示；联网状态显式管理：`isAPMode` 标记 + AP 固定地址 `192.168.4.1` + 重试次数 10→20，`/data` 的 `ip` 字段按 STA/AP 模式分别返回，顺带修掉 V2 在 AP 模式下返回 `0.0.0.0` 的问题 |
| V4 | `firmware-v4` | 2026-04-14 | 精简重构：删掉内置 HTML 控制面板（约 500 行），设备专注 JSON API（`/data` + 三路 `/control/*`），配合 Android 客户端与 Node 服务端使用 |
| V5 | `firmware-v5` | 2026-04-20 | 定稿：WiFi 配置写入 EEPROM，未配网时进 AP 模式提供配网页面（`/`、`/config/save`、`/config/reset`、`/config/status`）；补光灯、温湿度控制器改为独立继电器（GPIO26 / GPIO25）物理输出 |

### 服务端与文档

| 模块 | 位置 | 时间 | 说明 |
| --- | --- | --- | --- |
| 服务端 | [`server/`](server) | 2026-04-11 | Node.js + Express + MySQL：启动时交互输入 ESP32 IP（AP 模式回车用 `192.168.4.1`），每 60 s 轮询 `/data` 写入 `environment_data` / `device_data`，对外提供 `/api/environment`、`/api/status`、`/health` |
| 毕业论文 | [`docs/`](docs) | 2026-06 | 《基于 Android 的家庭绿植智能养护系统移动端设计与实现》 |

完整的逐版本变更点（含文件级差异）见 [docs/版本迭代记录.md](docs/版本迭代记录.md)。

## 硬件清单与引脚

| 模块 | ESP32 引脚 | 说明 |
| --- | --- | --- |
| DHT11 温湿度传感器 | GPIO4 | 单总线 |
| 土壤湿度传感器（模拟量） | GPIO34 | 空气中约 4095（干），水中约 1500（湿），代码内做线性换算 |
| BH1750 光照传感器 | I2C：SDA=21 / SCL=22 | 地址 `0x23`，代码内实现 BH1750 读写时序（无需第三方库） |
| SSD1306 OLED 128×64 | I2C：SDA=21 / SCL=22 | 地址 `0x3C`，与 BH1750 共用 I2C 总线 |
| 水泵继电器 | GPIO27 | 低电平触发；V1–V4 中为 `RELAY_PIN`，V5 改名 `PUMP_RELAY_PIN` |
| 补光灯继电器 | GPIO26 | **仅最终版 V5 接入物理引脚**；V1–V4 只有软件状态与阈值逻辑 |
| 温湿度控制器继电器 | GPIO25 | 同上 |

ESP32 AP 热点：`ESP32_Plant`，固定地址 `192.168.4.1`。

## 快速开始

### 1. 烧录硬件端固件

用 Arduino IDE 打开 `firmware/HomePlantCare/HomePlantCare.ino`（sketch 目录名与文件名一致，可直接打开），开发板选 ESP32 系列。当前工作树即最终版 V5；要烧录历史版本先 `git checkout firmware-v3` 之类的标签再打开。

需要安装的库：

- `DHT sensor library`（Adafruit，依赖 Adafruit Unified Sensor）
- `Adafruit GFX Library`、`Adafruit SSD1306`（V3 起启用 OLED 显示）
- `ArduinoJson`（V6.x 的 `StaticJsonDocument` 写法）

WiFi 配置（**已脱敏，烧录前请改回自己的值**）：

- 当前 V5：只需把 `ap_password`（`YOUR_AP_PASSWORD`）改成自己的热点密码；烧录后设备因 EEPROM 无配置而进入 AP 模式，连接热点 `ESP32_Plant`、浏览器打开 `http://192.168.4.1`，在配网页填入 WiFi 名称与密码提交，配置写入 EEPROM 掉电保存（`/config/reset` 可清除）
- 历史版本 V1–V4（`git checkout firmware-v1` 等）：修改文件顶部的 `ssid` / `password`；AP 热点密码为 `ap_password`（V1/V2 写在 `WiFi.softAP(...)` 调用里）

### 2. 启动服务端

```bash
# 1) 准备数据库（服务端只会自动建表，库需先建好）
mysql -u root -p -e "CREATE DATABASE homeplantcare DEFAULT CHARSET utf8mb4;"

# 2) 安装依赖并配置环境变量
cd server
npm install
cp .env.example .env        # 修改 .env 里的 DB_USER / DB_PASSWORD / DB_NAME

# 3) 启动
node server.js              # 或 npm start / 双击 start-server.bat
```

启动后按提示输入 ESP32 的 IP（AP 模式直接回车）；服务端连上设备后开始轮询入库，并监听 `3000` 端口。

对外接口：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/status` | 服务端与 ESP32 的连接状态、当前模式、设备 IP |
| GET | `/api/environment` | `environment_data` 全量历史（按时间倒序），App 历史页使用 |
| GET | `/health` | 健康检查 |

### 3. 编译运行 Android 端

用 Android Studio 打开 `android/`（当前即最终版 V6；要编译历史版本先 `git checkout android-v3` 等），等待 Gradle 同步后运行。

- Gradle 8.0 / Android Gradle Plugin 8.1.0，`compileSdk 34`、`minSdk 21`、`targetSdk 33`，Java 8 语法级别（`sourceCompatibility = 1.8`）
- 依赖：OkHttp 4.11、Gson 2.10.1、MPAndroidChart v3.1.0（jitpack）、AndroidX AppCompat / Material / ConstraintLayout
- 首次运行后到「设置」页点**自动扫描**并连接：
  - 设备地址：AP 模式为 `http://192.168.4.1`
  - 服务端地址：`http://192.168.4.2:3000`（或局域网内 PC 的 IP:3000）
- 所有迭代版本的 `applicationId` 都是 `com.graduationproject.homeplantcare`，同一台手机上只能装一个版本，切换版本请先卸载旧版本

> AP 模式下手机需要连 ESP32 的热点 `ESP32_Plant`；此时手机无法上网，属正常现象。

## 安全说明

出于公开仓库的安全考虑，上传前已做脱敏处理：

- 固件中的 WiFi 名称、WiFi 密码、AP 热点密码统一替换为占位符 `YOUR_WIFI_SSID` / `YOUR_WIFI_PASSWORD` / `YOUR_AP_PASSWORD`（每个固件迭代版本在提交入库前都已完成脱敏）
- `server/server.js` 中原先写死的数据库密码默认值已删除（改为必须由 `.env` 提供）
- `server/.env.example` 中的密码改为占位符 `your_password`，并已对齐真实的库名、用户名
- `server/.env`（含真实密码）保留在本地，已被 `.gitignore` 忽略，**不会**进入仓库
- 历史版本快照的本地暂存目录 `_archive/`、Release APK 目录 `release/`、`local.properties`（含本机 Android SDK 路径）同样被忽略

如需在本地实际运行，请自行在对应位置填回真实凭据。

## 已知限制

- 固件 V1–V4 的补光灯、温湿度控制器只有逻辑状态与阈值判断，没有接物理继电器；只有 V5 同时驱动 GPIO26 / GPIO25
- 服务端为单设备设计，启动时通过命令行交互指定 ESP32 IP，不支持多设备并发
- 服务端轮询间隔实际为 60 秒（`pollInterval = 60000` 毫秒，旁边注释写的是 10 秒，以代码为准）
- 通信为局域网明文 HTTP（`usesCleartextTraffic=true`），无鉴权，仅适用于家庭内网场景
- 历史数据查询接口一次返回全量记录，未做分页
