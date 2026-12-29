# 基于 Android 的家庭绿植智能养护系统

> 本科毕业设计（论文）项目 · 物联网三端架构（ESP32 硬件端 + Node.js 服务端 + Android 移动端）
> 配套毕业论文《基于 Android 的家庭绿植智能养护系统移动端设计与实现》

**毕业设计题目**

- 中文：基于 Android 的家庭绿植智能养护系统移动端设计与实现
- 英文：Design and Implementation of a Mobile Terminal for Intelligent Home Green Plant Maintenance System Based on Android
- 关键词：家庭绿植；智能养护；Android；ESP32；物联网（英文关键词：Houseplants, Intelligent maintenance, Android, ESP32, IoT）

**作者与仓库**

本项目是本论文作者本人的毕业设计项目，仓库包含毕业论文与硬件端、服务端、移动端三端的全部源代码及迭代历史。

- 作者 GitHub 账号：[@JimmyZengPersonal](https://github.com/JimmyZengPersonal)
- 仓库地址：<https://github.com/JimmyZengPersonal/Android-Based-Smart-Home-Green-Plant-Care-IoT-System>
- 论文原文：[`docs/基于Android的家庭绿植智能养护系统移动端设计与实现.docx`](docs/基于Android的家庭绿植智能养护系统移动端设计与实现.docx)
- 论文结构：绪论、理论基础与关键技术、需求分析、系统设计、详细设计、实现与测试、总结与展望，共七章

## 系统概述（对应论文摘要、1.3 节与第 3 章）

针对家庭绿植养护中普遍存在的遗忘养护、养护不当、生长环境条件不足等问题，系统运用 **“感知—网络—应用”物联网三层架构**，分别在硬件端、服务器端和移动端进行设计与实现：

| 物联网层次 | 论文对应 | 本项目实现 |
| --- | --- | --- |
| 感知层 | 2.2 节、4.1 节 | 集成 DHT11 温湿度传感器、电阻式土壤湿度传感器、BH1750 光照传感器，实时采集温度、湿度、土壤湿度、光照强度四项环境参数 |
| 网络层 | 4.1 节、5.1 节 | 以 ESP32-WROOM-32 微控制器为核心，通过 WiFi 模块完成数据汇聚与传输，提供 RESTful API 接口并执行养护控制逻辑 |
| 应用层 | 2.3、2.4 节、4.1 节 | Node.js 服务器（Express.js + MySQL）负责数据存储与历史查询；Android 移动端（Java + OkHttp + MPAndroidChart + SQLite）负责数据监测、设备控制、历史可视化与系统配置 |

系统支持**自动控制**与**手动干预**两种模式，用户可实时监测环境参数、灵活调整策略并查询历史数据。系统在局域网内完成数据与控制指令的高速传输，与依赖第三方云平台的方案相比减少了网络延迟、降低了对外部服务的依赖，并增强了数据隐私的安全性（论文摘要）。

论文 3.1 节提出的五项功能需求与实现对应如下：

| 功能需求（论文 3.1 节） | 实现要点 |
| --- | --- |
| 3.1.1 多维环境参数实时监测 | 数据监测页以卡片展示四项参数当前数值及状态标签（正常 / 偏高 / 偏低 / 干燥 / 潮湿 / 昏暗 / 过亮），底部显示最后更新时间与刷新按钮；固件每 2 秒采样一次，并在收到 HTTP 请求时同步更新 |
| 3.1.2 自动控制 | 硬件端按用户设定阈值自主控制三路继电器：水泵（土壤湿度阈值，默认 30%）、补光灯（光照阈值，默认 200 lux）、温湿度控制器（温度 18\~28 ℃、湿度 40\~70%）；内置最小间隔保护与单次运行时长，并有安全停止条件（如土壤湿度高于阈值 10% 以上提前停泵）；不依赖外部网络即可运行 |
| 3.1.3 手动控制 | 设备控制页下设水泵、补光灯、温湿度控制三个子页，可直接手动启停，操作后即时反馈设备状态 |
| 3.1.4 历史数据查询与可视化 | 历史页用 MPAndroidChart 绘制温度、湿度、土壤湿度、光照四张折线图，支持拖动、缩放、双指缩放、点击数据点查看数值，并绘出阈值参考线；历史数据保存在服务端 MySQL，移动端以 SQLite 本地缓存并按时间戳去重增量同步，支持离线查询 |
| 3.1.5 设备配置与服务器连接 | 设置页分「设备配置」与「数据存储服务器配置」两块，支持 ESP32 地址、Node.js 服务器地址的手动填写与自动扫描连接，显示连接状态、同步进度条与同步结果；页面底部为「关于」区域（应用名称、版本 v1.0） |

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

上述结构与论文 4.1 节总体架构（图 4.1）一致：感知层负责环境参数采集，网络层由 ESP32 完成数据汇聚、阈值判断与执行器控制，应用层由 Node.js 服务器与 Android 移动端组成。论文 4.2 节的三端模块划分与本仓库代码的对应关系如下：

| 端 | 论文 4.2 节的模块划分 | 对应代码 |
| --- | --- | --- |
| 硬件端 | 数据采集 / 通信 / 控制执行 / 阈值判断 | `firmware/HomePlantCare/HomePlantCare.ino` |
| 服务器端 | API 接口 / 数据访问 / 数据存储 | `server/server.js` |
| 移动端 | 网络通信 / 数据管理 / UI 展示 / 用户交互 | `android/app/src/main/java/com/graduationproject/homeplantcare/`：`ApiClient`、`PlantData`、`PlantDatabaseHelper` / `PlantDataDao`、`MainActivity` 与各 `Fragment` |

技术选型（对应论文 2.2\~2.4 节）：

| 部分 | 论文描述 | 本项目采用 |
| --- | --- | --- |
| 主控 | ESP32-WROOM-32：集成 2.4 GHz WiFi 与蓝牙双模，双核 32 位 LX6 处理器（最高 240 MHz），520 KB SRAM / 448 KB ROM，25 个可编程 GPIO，支持 ADC、I2C、SPI、UART | ESP32（Arduino IDE 开发） |
| 传感器 | DHT11 单总线测温湿度；电阻式土壤湿度传感器经 ADC 读取 0\~4095 并映射为 0\~100%；BH1750 通过 I2C 输出勒克斯值 | 同论文；另配 SSD1306 OLED（I2C 0x3C）本地显示 |
| 执行器 | 水泵、补光灯、温湿度控制器（以风扇电机类比），经 5V 继电器控制，低电平触发 | 三路继电器：水泵 GPIO27、补光灯 GPIO26、温湿度控制器 GPIO25 |
| 服务端 | Node.js + Express.js + MySQL，dotenv 管理配置，CORS 跨域 | Express、mysql2、axios、dotenv、cors |
| 移动端 | Java、OkHttp、Gson / org.json、MPAndroidChart、SQLite，遵循 Material Design | OkHttp 4.11、Gson 2.10.1、MPAndroidChart v3.1.0、SQLite、AppCompat / Material |

两种典型组网方式（对应论文 2.2 节 AP 模式与客户端模式、5.1.3 节初始化流程）：

| 模式 | 说明 | ESP32 地址 | PC 服务端地址 |
| --- | --- | --- | --- |
| AP 直连（默认，无路由器可用） | ESP32 自建热点 `ESP32_Plant`，手机/电脑连上该热点 | `192.168.4.1` | `192.168.4.2:3000` |
| 局域网客户端模式（Client） | ESP32 与手机、电脑连同一台路由器 | 路由器分配 | `<PC 局域网 IP>:3000` |

系统上电后先读取 EEPROM 中保存的 WiFi 配置并尝试连接；无有效配置或连接失败时自动切换到 AP 模式（OLED 显示 `Mode: AP`、热点名称与地址、配网提示），用户连接热点后访问 `http://192.168.4.1` 的配置页面提交 WiFi 名称与密码，配置写入 EEPROM 并重启；连接成功后进入客户端模式（OLED 显示 `Mode: Client` 与分配到的 IP）。该流程与论文 5.1.3 节一致。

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
│   ├── 版本迭代记录.md           # 每个版本改了什么（按提交历史整理）
│   └── 基于Android的家庭绿植智能养护系统移动端设计与实现.docx  # 毕业论文
├── release/                      # 本地留存的 Release APK（已被 .gitignore 忽略，不入库）
├── .gitattributes / .gitignore
└── README.md
```

> 固件放在 `HomePlantCare/HomePlantCare.ino`：Arduino IDE 要求 sketch 目录名与 `.ino` 文件名一致才能直接打开编译。

## 版本迭代总览

> 论文成稿于 2026 年 5 月，描述的是系统的最终形态；下面的总览按 git 提交历史整理，记录三端的实际开发迭代过程。每次迭代对应一个提交与一个 tag，`git log --oneline --decorate` 即可看到完整演进过程。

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
| 毕业论文 | [`docs/`](docs) | 2026-05 | 《基于 Android 的家庭绿植智能养护系统移动端设计与实现》 |

完整的逐版本变更点（含文件级差异）见 [docs/版本迭代记录.md](docs/版本迭代记录.md)。

## 详细设计要点（对应论文 5.1\~5.3 节）

**硬件端（论文 5.1 节）**

- 上电初始化传感器、继电器引脚、OLED 与 EEPROM；传感器数据采用定时更新策略（每 2 秒读取，收到 HTTP 请求时同步更新）
- 内置 `WebServer` 监听 80 端口，按路由注册各 API，统一设置 CORS 响应头，返回 JSON
- 继电器低电平触发：输出低电平吸合启动执行设备并计时，达到设定持续时间或满足安全条件后输出高电平停止；冷却期内不响应新的触发
- 断网重连（论文 5.1.4 节）：每 5 秒检测一次 WiFi 状态；断连后延迟 1 秒重连，在 5 秒内最多尝试 10 次（每次间隔 500 ms）；连续 3 次重连失败则自动切换到 AP 模式，OLED 同步显示状态

**服务端（论文 5.2 节）**

- Express.js 框架，dotenv 从 `.env` 读取数据库连接参数与端口，启用 JSON 解析、URL 编码解析与 CORS
- 启动时初始化 MySQL 连接并自动建表（`environment_data`、`device_data`），以定时轮询方式从 ESP32 获取传感器数据与设备状态并入库
- 历史数据查询接口支持 `limit` 参数按需返回记录数

**移动端（论文 5.3 节）**

- 单 Activity 多 Fragment 架构：`MainActivity` 作为容器 + 底部导航三个主页面（数据监测、设备控制、系统设置），历史数据页由数据监测页卡片点击跳转；设备控制页内再以卡片跳转水泵 / 补光灯 / 温湿度三个子 Fragment，地址经 `Bundle` 传递
- 网络通信：`ApiClient` 以静态共享实例复用 OkHttp 连接池，异步回调处理响应，失败时在主线程以 Toast 提示用户检查网络或设备配置
- 数据管理：实时数据直接用于界面展示；历史数据由服务端同步后按时间戳去重增量写入本地 SQLite，`PlantData` 统一封装环境参数、设备状态与控制参数
- 数据可视化：四张独立折线图（温度、湿度、土壤湿度、光照强度），X 轴标签旋转 45°，支持拖动、缩放、双指缩放，`CustomMarkerView` 显示点选数值，并绘出温湿度上下限等阈值参考线
- 数据刷新：数据监测页在 `onViewCreated` / `onResume` 时自动请求并支持底部刷新按钮手动刷新；设备控制子页用 `Handler` + `Runnable` 每 3 秒自动刷新，页面销毁时移除回调避免内存泄漏

## 接口与数据库（对应论文 5.4、5.5 节）

### 硬件端 API（论文 5.5.1 节、表 5.4）

| 接口功能 | 方法与路径 | 请求参数 |
| --- | --- | --- |
| 获取传感器数据和设备状态 | `GET /data` | 无 |
| 开启 / 关闭水泵 | `GET /control/pump/on`、`/control/pump/off` | 无 |
| 水泵自动 / 手动模式 | `GET /control/pump/auto`、`/control/pump/manual` | 无 |
| 设置水泵阈值 / 浇水时长 | `GET /control/pump/threshold`、`/control/pump/duration` | `value`（整数，阈值 0\~100）；时长单位秒 |
| 开启 / 关闭补光灯 | `GET /control/light/on`、`/control/light/off` | 无 |
| 补光灯自动 / 手动模式 | `GET /control/light/auto`、`/control/light/manual` | 无 |
| 设置补光灯阈值 / 补光时长 | `GET /control/light/threshold`、`/control/light/duration` | `value`（整数，阈值 0\~1000 lux）；时长单位秒 |
| 温湿度控制器（论文正文 4.3.1 / 4.5.1 节所述温湿度调节设备，表 5.4 未逐一列出） | `GET /control/climate/{on,off,auto,manual}`、`/control/climate/{temp-range,humidity-range,duration}` | 温度/湿度区间与时长参数，见固件源码 |
| WiFi 配置页面 | `GET /`（HTML） | 无 |
| 保存 / 重置 / 查询 WiFi 配置 | `POST /config/save`（`ssid`、`password`）、`GET /config/reset`、`GET /config/status` | — |

> 以上为最终版固件（V5）的接口。V1\~V3 的 `/` 是内置 HTML 控制面板（V4 移除了网页）。

### 服务端 API（论文 5.5.2 节、表 5.5）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/status` | 服务端与 ESP32 的连接状态、当前模式、设备 IP |
| GET | `/api/environment` | `environment_data` 全量历史（按时间倒序），App 历史页使用 |
| GET | `/health` | 健康检查（论文表 5.5 记作 `/api/health`，实际代码路由为 `/health`） |

### 数据库（论文 5.4 节、表 5.1\~5.3）

| 数据库 | 表 | 字段说明 |
| --- | --- | --- |
| SQLite（移动端缓存） | `environment_data` | `_id`、`timestamp`（`yyyyMMddHHmmss`）、`temperature`、`humidity`、`soil_moisture`、`soil_raw`、`light_level`，以及 `pump_threshold`、`temp_min_threshold`、`temp_max_threshold`、`humidity_min_threshold`、`humidity_max_threshold`、`light_threshold` 六个阈值字段（与表 5.1 一致） |
| MySQL（服务端） | `environment_data` | 传感器历史：温度、湿度、光照、土壤原始 ADC 值与百分比、水泵/补光阈值、温湿度上下限阈值等（论文表 5.2） |
| MySQL（服务端） | `device_data` | 设备配置历史：三路执行设备开关状态与自动模式、各路运行时长等（论文表 5.3） |

> 实际代码中 MySQL 字段采用驼峰命名，并额外保存了 `soilStatus` / `lightSensorStatus` 与设备阈值列，完整字段定义见 `server/server.js`。

## 硬件清单与引脚

| 模块 | ESP32 引脚 | 说明 |
| --- | --- | --- |
| DHT11 温湿度传感器 | GPIO4 | 单总线；测量范围 0\~50 ℃ / 20\~90 %RH，精度 ±2 ℃ / ±5 %RH |
| 土壤湿度传感器（模拟量） | GPIO34 | 电阻式；空气中约 4095（干），水中约 1500（湿），代码内做线性换算为 0\~100% |
| BH1750 光照传感器 | I2C：SDA=21 / SCL=22 | 地址 `0x23`，量程 1\~65535 lux，代码内实现 BH1750 读写时序（无需第三方库） |
| SSD1306 OLED 128×64 | I2C：SDA=21 / SCL=22 | 地址 `0x3C`，与 BH1750 共用 I2C 总线 |
| 水泵继电器 | GPIO27 | 低电平触发；V1–V4 中为 `RELAY_PIN`，V5 改名 `PUMP_RELAY_PIN` |
| 补光灯继电器 | GPIO26 | **仅最终版 V5 接入物理引脚**；V1–V4 只有软件状态与阈值逻辑 |
| 温湿度控制器继电器 | GPIO25 | 同上（论文中以风扇电机类比） |

- ESP32 AP 热点：`ESP32_Plant`，固定地址 `192.168.4.1`
- 默认阈值与时长：水泵 30% / 5 s、补光灯 200 lux / 60 s、温湿度 18\~28 ℃ 与 40\~70% / 30 s（均可在 App 或接口中修改）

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

启动后按提示输入 ESP32 的 IP（AP 模式直接回车）；服务端连上设备后开始轮询入库，并监听 `3000` 端口（接口见上文「服务端 API」）。

### 3. 编译运行 Android 端

用 Android Studio 打开 `android/`（当前即最终版 V6；要编译历史版本先 `git checkout android-v3` 等），等待 Gradle 同步后运行。

- Gradle 8.0 / Android Gradle Plugin 8.1.0，`compileSdk 34`、`minSdk 21`、`targetSdk 33`，Java 8 语法级别（`sourceCompatibility = 1.8`）
- 依赖：OkHttp 4.11、Gson 2.10.1、MPAndroidChart v3.1.0（jitpack）、AndroidX AppCompat / Material / ConstraintLayout
- 首次运行后到「设置」页点**自动扫描**并连接：
  - 设备地址：AP 模式为 `http://192.168.4.1`
  - 服务端地址：`http://192.168.4.2:3000`（或局域网内 PC 的 IP:3000）
- 所有迭代版本的 `applicationId` 都是 `com.graduationproject.homeplantcare`，同一台手机上只能装一个版本，切换版本请先卸载旧版本

> AP 模式下手机需要连 ESP32 的热点 `ESP32_Plant`；此时手机无法上网，属正常现象。

## 测试结果摘要（对应论文第 6 章）

测试环境为家庭 WiFi 局域网，ESP32 与移动端处于同一网段，服务器运行于本地 PC。

- **功能测试（6.1 节）**：采用黑盒测试，对硬件端 12 项、服务器端 3 项、移动端 7 项共 22 项用例逐项验证（传感器采集、三路手动/自动控制、AP 模式配网与 EEPROM 连接、数据入库与查询、历史同步与曲线交互等），全部通过，通过率 100%
- **响应时间（表 6.4）**：传感器数据获取预期 < 1000 ms，设备控制指令与历史数据查询预期 < 500 ms，实测均符合预期
- **网络通信稳定性（表 6.5）**：硬件端 24 小时连续运行稳定；断网后自动重连、连续失败后切换 AP 模式；移动端请求成功率无隔挡 100%、隔一堵墙 95%、隔两堵墙 95%；服务器数据同步成功率 95%
- **运行稳定性（表 6.6）**：硬件端连续运行 24 小时无死机、无自动重启；两台手机同时刷新 `/data` 响应正常；移动端连续切换页面、控制、查询无卡顿

## 安全说明

论文 3.2.4 节的安全性设计：数据不经过第三方云平台，传感器数据保存在用户本地 MySQL，移动端历史缓存保存在本机 SQLite，数据交互仅在家庭局域网内进行。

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

## 后续工作（对应论文第 7 章展望）

- **多设备管理**：支持连接多个 ESP32 节点，分别监测不同位置的绿植
- **零配置接入**：在现有自动扫描基础上集成局域网自动连接，减少手动配置服务器与设备的步骤
- **数据可视化扩展**：在折线图之外增加柱状图、雷达图，并加入支持照片与文字备注的植物生长日志
- **智能化服务**：由固定阈值触发升级为基于历史养护数据的机器学习自适应策略，并可构建生成式 AI 智能问答助手提供养护建议
