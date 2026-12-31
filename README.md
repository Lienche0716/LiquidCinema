# 液态影院 / LiquidCinema

一款基于 **Jetpack Compose + Material 3 + iOS 26 Liquid Glass 液态玻璃语言** 打造的商业级 Android 影视聚合播放器。采用海报墙优先设计，支持用户自行导入 TVBox JSON 配置或苹果 CMS（MacCMS v10 JSON/XML）采集站接口，提供并发多源聚合搜索、繁简归一化去重、多线路/剧集整合与 Media3 ExoPlayer 沉浸式播放体验。

> **合规与纯净声明**
> - 本项目 **不内置、不硬编码** 任何第三方影视站点或接口地址，所有片源均由用户自行导入与管理。
> - 本项目 **不做任何 DRM 破解或加密流绕过**，播放器仅支持标准直链媒体流（HLS `.m3u8`、`.mp4` 及常规外挂字幕）。

---

## 核心特性

### 1. Liquid Glass 液态玻璃视觉体系
- **深海（Deep Sea）/ 暮色（Twilight）双主题** + 动态模糊海报背景，正文内容保持 60%–80% 深色实底满足 WCAG AA 对比度。
- **克制使用玻璃**：仅用于浮层交互元素（底部导航胶囊 / 平板侧边导航栏、搜索框、分类胶囊、详情信息卡、播放器控制栏、弹窗与提示条）；全局 **零投影（`shadow = null`）**，通过镜面边缘高光与折射区分层次。
- **三级硬件/无障碍自适应降级**：
  - **API 33+（Android 13+）**：完整 RenderEffect 模糊 + AGSL SDF 透镜折射 + 色散 + 镜面高光。
  - **API 31–32（Android 12）**：RenderEffect 实时背景模糊 + 镜面高光。
  - **API 26–30（Android 8–11）**：高质感半透明深色磨砂 + 渐变高光描边。
  - **无障碍与省电**：自动遵循系统「移除动画 / 高对比度 / 省电模式」，并支持设置页一键开启「强制高对比不透明降级」。
- **全形态适配**：Edge-to-Edge 全屏、刘海屏（`displayCutoutPadding`）、横竖屏切换，以及手机（底部 `LiquidBottomTabs` + 触觉震动反馈 + 2 列）与平板/折叠屏（左侧悬浮玻璃 `NavigationRail` + 3–5 列）自适应布局。
- **GitHub Release 应用内更新检测**：启动后延迟静默检查 GitHub 最新 Release（不阻塞冷启动），亦可在「设置 → 关于与版本更新」手动触发检查；检测到新版本时弹出液态玻璃更新提示，支持应用内流式下载 APK（含进度条与 Android 8+ 安装权限引导）、浏览器直达或忽略该版本。

### 2. 片源导入与采集站协议
- **四种导入方式**：粘贴配置 URL / JSON 原文、添加单条苹果 CMS API、CameraX + ZXing 离线扫码、启动/聚焦自动检测剪贴板配置链接。
- **TVBox 配置兼容**：解析 `{"sites":[{"key","name","type","api","ext","searchable","jar"}]}`，支持 `type=0`（XML）、`type=1`（JSON / MacCMS v10）、`type=4`，自动容错处理字段缺失、重复 `key` 与禁用站点，预览勾选后给出统计反馈。
- **定时后台刷新**：WorkManager 默认每 12 小时自动刷新订阅配置（可在设置中切换 6h / 12h / 24h），刷新后严格保留用户的手动启停状态与排序优先级。
- **苹果 CMS v10 兼容**：支持 `ac=videolist` / `ac=list` / `ac=detail`，兼容 `$$$` 与 `,` 多线路、`$` 与 `¥` 剧集分隔、缺省集名、URL 含 `#` 片段，自动补全相对封面路径且**不强制 HTTP→HTTPS**。

### 3. 聚合搜索、去重与双层缓存
- **并发聚合**：`Semaphore(6)` 并发查询全部已启用源，单源严格 **8 秒协程可取消超时**（OkHttp 异步回调绑定协程取消），失败静默计入失败源数并持续流式更新结果。
- **归一化去重合并**：对标题去除空格与标点、繁体转简体后结合年份合并，同名多源整合为「源 → 线路 → 集」三级结构，优先保留带有效海报的结果，并在海报卡显示来源数徽标。
- **海报占位与可选 TMDB**：缺失封面时按标题哈希生成稳定的几何渐变占位卡（零外网依赖）；设置页支持可选填写 TMDB API Key 补全缺失评分/海报/简介（默认留空不启用，失败永不阻塞）。
- **双层缓存与故障隔离**：内存 LRU + Room 持久化缓存，瞬时失败自动重试 1 次；单源连续失败 ≥ 3 次自动标记「不可用」并在首页及片源管理页提示，支持一键恢复检测。

### 4. Media3 沉浸式播放器
- 横屏沉浸式播放，支持 HLS（`.m3u8`）、`.mp4`、多音轨切换、内嵌字幕与本地外挂字幕（SRT / VTT / ASS）。
- 自动隐藏的液态玻璃控制层：播放/暂停、带拖动时间预览的 `LiquidSlider` 进度条、0.5x–2.0x 倍速、选集抽屉、线路切换抽屉、左侧亮度与右侧音量手势、双击快进/快退 10 秒。
- **自动切源续播**：遇到流媒体错误或缓冲超时（12 秒）时，`AutoFailoverManager` 自动切换同片其他可用线路/来源并保持当前播放进度续播。
- **观看历史与收藏**：播放进度自动持久化至 Room，首页「继续观看」横排展示进度条，详情页高亮已看剧集。

---

## 液态玻璃库选型说明

本项目采用 **`io.github.kyant0:backdrop:1.0.6`** 搭配 **`io.github.kyant0:shapes:1.2.0`**（来源：[Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)，API 文档：[kyant.gitbook.io/backdrop](https://kyant.gitbook.io/backdrop)）。

### 选型原因与版本兼容说明
1. **原生 Compose 体系与真物理折射**：`backdrop:1.0.6` 直接基于 Compose `Modifier.Node` 与 Android 13+ AGSL `RuntimeShader` 实现圆角超椭圆 SDF 透镜折射、色散及高光，无需 `AndroidView` 桥接，可无缝与 `SharedTransitionLayout` 及 `LazyVerticalGrid` 组合。
2. **工具链兼容配置**：`backdrop:1.0.6` AAR 要求 `compileSdk = 36`、Compose `1.10.x` 与 Kotlin `2.3.x` 元数据，因此工程采用以下实测通过的依赖矩阵：
   - AGP `8.13.2` + Gradle `8.14.3` + `compileSdk/targetSdk = 36` + `minSdk = 26`
   - Kotlin `2.3.10` + KSP `2.3.6` + Compose BOM `2026.02.01`（Compose `1.10.4`）
   - Hilt `2.58`（通过 `resolutionStrategy.force("org.jetbrains.kotlin:kotlin-metadata-jvm:2.3.10")` 解决 Hilt javac 处理器解析 Kotlin 2.3 元数据问题）
   - 应用目标字节码为 **JVM 17**（`JvmTarget.JVM_17`），Gradle 守护进程建议使用 JDK 21 运行以兼容 `backdrop:1.0.6` 类文件版本。
3. **防止 RenderThread 递归与重绘开销**：严格执行 DAG 分层规范——`Modifier.layerBackdrop(backdrop)` 仅包裹底层内容，所有 `drawBackdrop` 玻璃浮层作为其兄弟节点绘制；嵌套玻璃控件通过父级 `exportedBackdrop` 采样，杜绝整屏每帧重绘与循环采样风险。

---

## 如何导入片源配置

1. 打开 App，在首页点击右上角 **「导入片源」**（或空态卡片中的 **「去导入片源」**）进入「片源管理」页。
2. 选择以下任意一种方式导入：
   - **粘贴配置**：输入您的 TVBox JSON 订阅链接（例如 `https://example.invalid/tvbox.json`）或直接粘贴 JSON 内容，点击「解析预览」勾选需要的站点并确认导入。
   - **添加单站**：直接填写站点名称、采集接口 URL（如 `https://example.invalid/api.php/provide/vod/`）及协议类型（JSON / XML）。
   - **扫码导入**：点击二维码图标扫描配置链接二维码。
   - **剪贴板自动识别**：复制配置 URL 后切换到液态影院，底部将自动弹出液态玻璃导入提示条。

### 兼容的 TVBox JSON 示例格式（占位示例）

```json
{
  "sites": [
    {
      "key": "demo_json_site",
      "name": "示例 JSON 采集站",
      "type": 1,
      "api": "https://example.invalid/api.php/provide/vod/",
      "searchable": 1
    },
    {
      "key": "demo_xml_site",
      "name": "示例 XML 采集站",
      "type": 0,
      "api": "https://example.invalid/api.php/provide/vod/at/xml/",
      "searchable": 1
    }
  ]
}
```

---

## 工程结构

```text
app/src/main/java/com/liquidcinema/
├── data/
│   ├── local/
│   │   ├── cache/       # MemoryLruCache, VideoCacheDto
│   │   ├── datastore/   # SettingsDataStore (主题/无障碍/倍速/刷新周期/TMDB Key)
│   │   └── db/          # LiquidCinemaDatabase (Room: sources/watch_history/favorites/search_history/cached_payloads)
│   ├── parser/          # TvBoxConfigParser, MacCmsJsonParser, MacCmsXmlParser, EpisodeUrlParser, UrlResolver
│   ├── remote/          # ConfigUrlFetcher, MacCmsRemoteDataSource, TmdbRemoteDataSource, NetworkConnectivityChecker
│   ├── repository/      # SourceRepositoryImpl, RealCatalogRepositoryImpl, UserRepositoriesImpl
│   └── worker/          # SourceRefreshWorker (WorkManager 12h 定时刷新)
├── domain/
│   ├── model/           # SourceConfig, Video, PlayRoute, Episode, WatchHistory, FavoriteItem, AppSettings
│   ├── repository/      # 仓库接口与 VideoSelectionStore
│   └── util/            # ChineseConverter, TitleNormalizer, VideoAggregator, ProceduralPoster
├── player/              # LiquidPlayerController, AutoFailoverManager, TrackSelectorHelper, BrightnessVolumeHelper
├── di/                  # NetworkModule, DatabaseModule, RepositoryModule
└── ui/
    ├── theme/           # Color, Typography, LiquidGlassPolicy, Theme (深海/暮色)
    ├── components/      # PosterCard, DynamicBackdropBackground, StateViews, glass/* (LiquidButton/Chip/Slider/Toggle/BottomTabs/Dialog/ProgressiveEdgeBlur)
    ├── navigation/      # AppRoutes (@Serializable 类型安全路由), LiquidCinemaRoot
    └── feature/         # home/, search/, detail/, player/, sources/, profile/, demo/
```

---

## 构建与测试

### 环境要求
- Android SDK `platforms;android-36` 与 `build-tools;36.0.0`
- Gradle 运行时推荐 **JDK 21**（编译目标字节码为 **JVM 17**）

### 常用命令

```bash
# 运行全部单元测试（含解析器 16 个边界用例、聚合去重 4 用例、自动切源 2 用例，共 22 项）
./gradlew testDebugUnitTest

# 构建 Debug APK
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk

# 构建 Release APK（已开启 R8 代码压缩与资源缩减，使用 debug 签名方便直接安装验证）
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

---

## 已知限制

1. **无内置内容源**：首次安装启动后默认展示空态引导页，必须由用户自行导入合法可用的配置链接或采集站 API。
2. **仅限直链媒体流**：不支持 DRM 加密流，也不包含 TVBox 的自定义 JAR 爬虫执行器（`type=3` / spider jar）或 WebView 嗅探器；对于 JSON 中 `type=3` 等非直链采集站点会在导入预览统计中自动标记为「不支持」并安全跳过。
3. **低版本系统视觉差异**：Android 13+（API 33+）提供完整 AGSL 透镜折射与色散；Android 12（API 31–32）提供 RenderEffect 模糊；Android 8–11（API 26–30）降级为半透明磨砂描边，确保功能与可读性不受影响。
4. **播放器控制层材质**：为保证 Media3 `SurfaceView` 硬件零拷贝 60fps 播放性能、避免逐帧复制视频纹理，播放器浮层采用轻量级影院环境折射 Backdrop 驱动 AGSL 液态玻璃控件，而非每帧采样解码视频像素。
5. **剪贴板自动检测**：受 Android 10+ 隐私机制限制，仅在应用窗口获得前台焦点时读取一次剪贴板，且忽略相同链接的重复提醒。
6. **TMDB 元数据补全**：纯可选项，设置页留空时不会发出任何 TMDB 网络请求；若填写 Key 但网络不可达，静默跳过且不阻塞影片详情加载。
