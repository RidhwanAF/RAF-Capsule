# RAF Capsule OS

<p align="center">
  <strong>🌐 语言:</strong>
  <a href="README.md">English</a> •
  <a href="README-in.md">Bahasa Indonesia</a> •
  <a href="README-ja.md">日本語</a> •
  <a href="README-ko.md">한국어</a> •
  <a href="README-zh.md"><strong>简体中文</strong></a> •
  <a href="README-es.md">Español</a>
</p>

<p align="center">
  <strong>适用于 Android 13–17 的动态前置摄像头灵动胶囊与交互状态悬浮层</strong><br/>
  基于 Kotlin 2.x • Jetpack Compose • Material 3 Expressive • Navigation 3 • AGSL 着色器 • Shizuku • 整洁架构打造
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v1.10.0-1976D2" alt="版本 v1.10.0" />
  <img src="https://img.shields.io/badge/Min%20SDK-33%20(Android%2013)-3DDC84?logo=android&logoColor=white" alt="Min SDK 33" />
  <img src="https://img.shields.io/badge/Target%20SDK-37%20(Android%2017)-0078D7?logo=android&logoColor=white" alt="Target SDK 37" />
  <img src="https://img.shields.io/badge/Languages-14%20种语言-9C27B0" alt="14 种语言" />
</p>

**RAF Capsule OS** 将手机前置摄像头挖孔变为支持**竖屏与横屏双模式**、1:1 硬件精准对齐的动态交互胶囊，内置 VSYNC 同步弹簧物理引擎、AGSL 实时神经光效着色器、超轻连续触感反馈与纯 Kotlin 状态协调器。

---

## 视觉展示

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/media/media-player.gif" alt="媒体播放器" width="100%" /><br/>
      <strong>媒体播放器与实时秒表时钟</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/media/separated-bubble.gif" alt="独立状态气泡" width="100%" /><br/>
      <strong>独立状态气泡与液态融合动画</strong>
    </td>
  </tr>
  <tr>
    <td align="center" colspan="2">
      <img src="docs/media/volume-mixer.gif" alt="音量混音器" width="50%" /><br/>
      <strong>全新 M3 Expressive 音量混音器</strong>
    </td>
  </tr>
</table>

### 横屏模式特性

| 功能 | 横屏表现 |
|---|---|
| **侧边纵向紧凑胶囊** | 跟随旋转后的摄像头位置，以纵向胶囊贴合侧边显示 |
| **纵向状态气泡** | 配备垂直指示点并支持上下滑动切换活跃状态 |
| **全高展开卡片** | 对称内边距、横向毛玻璃渐变，手电筒保持紧凑方形例外 |
| **自然横屏手势** | 横向滑动展开/收起，纵向滑动切换卡片或媒体会话 |
| **挖孔两侧实时栏** | 展示应用图标名称、带秒数的实时时钟以及点击直达日历的完整日期 |

---

## 核心特性

- **三态动态胶囊（竖屏 & 横屏）**：1:1 挖孔电量环、紧凑状态胶囊（竖屏横向 / 横屏纵向）以及可自定义圆角（`0–56 dp` 或自动贴合屏幕圆角）的毛玻璃展开卡片。
- **完整横屏模式**：跟随旋转后的摄像头位置，提供侧边纵向胶囊、纵向状态气泡与垂直指示点、全高卡片（手电筒保持紧凑方卡）、横向展开收起与纵向滑动切换。
- **挖孔两侧实时信息栏**：在展开卡片顶部左右分别展示应用图标名称，以及带秒数的实时时钟和点击直达日历的完整日期。
- **独立状态气泡**：支持手电筒、热点、实时活动、飞行模式、勿扰模式、省电模式、VPN、静音/振动、流量节省共 9 种状态。
- **待机手势优化、快捷应用直达、专辑光环与动画工作室（v1.8.0）**：待机轻触摄像头圆环即可直接展开 **Now Brief**；短按或滑动进入水平胶囊，依次显示 **电量** → **应用快捷方式**，并按用户设置时间自动收起。空的快捷方式卡片新增 **添加应用** 按钮，可直接跳转到配置页面。专辑光环精准贴合圆角轮廓且无裁切，移除播放器径向波纹，播放/暂停饼干按钮仅在状态切换时改变形状（节拍仅控制旋转速度）。新增 **动画工作室** 页面，支持 4 种风格、更舒缓的默认速度、星点密度、内外亮度、外光晕范围、展开/收起时长及实时 **测试展开** / **测试收起**。
- **丝滑 AGSL 着色器与节拍同步（v1.7.1）**：Android 原生 `Visualizer`（`audioSessionId = 0`）、三频段 FFT、自第 0 帧起持续流动的点阵神经元与色彩流光、展开播放器节拍联动丝绸波浪与径向脉冲波纹及 IGN 抖动。
- **精简设置**：移除光晕预设、节拍灵敏度、点击同步校准器、蓝牙设备独立配置及驾驶模式（保留对 v1.6/v1.7 JSON 备份的兼容导入）。
- **媒体与 Now Brief 优化**：加粗 **`38 dp` 进度条**与实时倒计时**睡眠定时器**（`关闭 → 15分 → 30分 → 60分 → 关闭`）；Now Brief 音量条上方新增**应用快捷方式**按钮及**完整音量混合器**快捷展开按钮；支持按应用通知规则与 Android SAF **JSON 备份恢复**。
- **多资产实时行情（默认关闭，最多 10 个标的）**：分类标签（`全部`、`贵金属`、`加密货币`、`美股`、`指数与外汇`），默认包含**黄金（`GC=F`）与白银（`SI=F`）**，添加前实时校验，左右均衡横向胶囊、State 3 **边缘到边缘可滑动标签**，并强化省电策略（`ConnectivityManager` 离线检测、WS 心跳 `45 秒`、Yahoo 轮询 `30 秒`、`500ms` 刷新节流、快捷面板/锁屏/全屏立即断开及隐藏 `30 秒` 自动断开）。
- **共享元素转场、原生 M3 触感与 `?` 帮助**：Pro 页面支持 `sharedBounds` 共享元素转场；保持原生 Material 3 Expressive 外观并保留按下/松开触感反馈（`VirtualKey`/`GestureEnd`，开关 `ToggleOn`/`ToggleOff`），每个菜单顶栏均配备 **`?` 帮助指南**。
- **可滑动应用快捷卡片**：在摄像头胶囊上滑动（或点击 Now Brief 内按钮）即可呼出快捷方式卡片，展开后最多以 **2 行展示 10 个应用**。
- **应用内自动更新（GitHub Releases）**：下载在悬浮窗服务内执行，关闭应用后仍以 **Live Activity 进度条**继续。具备 HTTPS 白名单、防降级、`SHA-256` 校验、**APK 签名证书固定**与受限 `FileProvider`。
- **媒体播放器、LRC 歌词与全新音量混音器**：多会话切换、实时歌词、音频输出切换、支持点击静音与实时百分比显示的磨砂音量条。
- **独立权限中心 + Shizuku + 小米澎湃 OS 专项兼容**：支持 **Shizuku** 免电脑一键授予 `WRITE_SECURE_SETTINGS`、ADB 命令一键复制，并针对小米 / Redmi / POCO 设备提供防崩溃保护。

- **v1.10.0 更新 — 更新提示气泡、主题应用图标、滑块同步与快捷方式/自定义视图修复**：在独立状态气泡中展示可用更新（含 **下载更新** / **稍后** 展开卡片，默认开启）；新增 **主题应用图标** 开关（默认关闭），为胶囊内所有应用图标着色 Material You 颜色（不影响专辑封面）；修复音量、亮度、手电筒、媒体进度条与 Now Brief 滑块的回弹延迟跳变；修复快捷分类丢失/重置、拖拽卡片阴影形状、去除图标多余背景框、行顶部对齐及分类标签 1:1 跟手拖拽；为自定义视图所有输入框添加清除（`X`）按钮并修复打字乱序问题；展开卡片右上角日期跟随应用语言；优化 Pro 页面横屏顶部边距。
- **v1.9.0 更新 — 单次触感反馈、多分类快捷方式、24 小时通知历史、自定义视图与澎湃 OS/国产 ROM 适配**：修复按钮/开关双次震动与播放饼干按钮旋转裁切；支持最多 **8 个分类 × 10 个应用** 的长按拖拽排序，多分类时展开卡片显示 YouTube 风格液态玻璃标签栏（`HorizontalPager`）；新增本地可搜索、按应用分组的 **24 小时通知历史**；新增 1 个 **自定义视图**（图标、文字、可选横幅图及最多 3 个快捷操作按钮）；针对澎湃 OS/国产 ROM 启用 `WindowManager.addView` 直挂宿主与实时兼容性检测；新增省电 **行情横向轮播周期**（`始终`/`10 秒`/`15 秒`/`30 秒`/`1 分钟`，非展示期立即断开 WebSocket）；并加入加载指示、更高预览容器、Pro 页面横屏双栏、统一顶部滚动渐变阴影及首页配置卡片纯右箭头跳转。

**技术栈更新 (v1.9.0)**：Gradle `9.9.4` • AGP `9.5.3` • Kotlin `2.4.21` • KSP `2.3.16` • Compose BOM `2026.12.00` • Material 3 `1.5.0` • Hilt `2.61` • Navigation 3 `1.2.2` • OkHttp `5.5.1` • `kotlinx-serialization-json:1.13.0`

---

## 安装与授权

1. 前往 [GitHub Releases](https://github.com/RidhwanAF/RAF-Capsule/releases/latest) 下载最新 `app-release.apk` 并安装（推荐使用 `adb install -r app-release.apk`）。
2. 打开 **RAF Capsule OS → 权限与设置**，授予无障碍服务和通知使用权。
3. 额外可选权限：**`REQUEST_INSTALL_PACKAGES`**（仅用于应用内更新调用系统安装器，配合受限 `FileProvider`）。
4. 授予 `WRITE_SECURE_SETTINGS`（隐藏系统重复悬浮通知）与 `RECORD_AUDIO`（音频节拍可视化）：
   - **Shizuku（无需电脑）**：通过无线调试启动 [Shizuku](https://shizuku.rikka.app/)，在应用内点击 **通过 Shizuku 授权**。
   - **ADB**：
     ```bash
     adb shell pm grant com.raf.capsuleos android.permission.WRITE_SECURE_SETTINGS
     adb shell pm grant com.raf.capsuleos android.permission.RECORD_AUDIO
     adb shell appops set com.raf.capsuleos RECORD_AUDIO allow
     adb shell appops set com.raf.capsuleos SYSTEM_ALERT_WINDOW allow
     ```

---

### 卸载前恢复 Android 默认设置（ADB）

RAF Capsule OS 运行时可抑制 Android 系统原生悬浮横幅通知（`heads_up_notifications_enabled = 0`），使通知集中显示在灵动胶囊内。如需卸载本应用（或卸载后发现系统横幅通知仍未弹出），请运行以下 ADB 命令恢复系统默认设置：

```bash
# 重新启用系统原生悬浮横幅通知弹窗
adb shell settings put global heads_up_notifications_enabled 1

# （可选）如曾修改状态栏图标隐藏列表，可恢复默认
adb shell settings delete secure icon_blacklist
```

*（提示：卸载前在应用内关闭**隐藏系统横幅通知**或暂停/关闭无障碍服务，系统也会自动恢复该设置。）*
