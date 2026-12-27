# 三合一液态玻璃漫画 App — 最终设计蓝图 & M1 执行台词 (v3.0)

> 本文档整理自需求深度访谈共识，作为整个项目的单一事实来源（Single Source of Truth）。

---

## 一、已对齐的 11 项核心产品与架构决策

| 维度 | 最终拍板方案 |
| :--- | :--- |
| **1. 定位与受众** | 个人主力自用 + 小圈子分享（优先把主力机手感、颜值与三源深度聚合做到极致，砍掉大众开源包袱） |
| **2. 主力平台** | **Android 主力机为主**（Windows 本机直接真机热重载开发，代码保持跨平台整洁，后续可扩 iOS/桌面） |
| **3. 三源底层架构** | **纯 Dart 原生 `ComicAdapter` + 外置热更 `SourceConfig` JSON**（域名/版本号/分流节点/密钥参数外置，强类型好调试，无 JS 沙箱包袱） |
| **4. 核心场景重心** | **在线探索、跨源聚合搜看为主（80%）**，偶尔离线下载精品与导出 CBZ |
| **5. 跨源聚合与换源** | 流式增量返回 + 高置信度弱聚合折叠（`LANraragi` 标题剥离 + `OpenCC` 简繁统一 + `Komf` 长度分级阈值，宁漏不误；回车/点击触发搜索防风控）+ 详情页与阅读器内「一键他源重搜 / 手动绑定」兜底 |
| **6. 网络与代理策略** | 三源物理隔离 `Dio + PersistCookieJar + 并发信号量`（E站=1，JM/哔咔=4）；**默认跟随 Android 系统 VPN/TUN**，同时支持按源独立覆盖 HTTP 代理或强制直连 |
| **7. 阅读器刚需体验** | 条漫纵滑 + 日漫从右向左翻页（**按作品记住模式**）；点击区域翻页 + **Android 硬件音量键翻页**（不弹音量条）；**阅读内一键换源并同步大致进度**；护眼暗化遮罩 / 纯黑 OLED 背景 + 极简角标（页码/电量/时间）；全链路走隔离 `SourceImageLoader` 防 OOM 与快速跳页 `CancelToken` |
| **8. 数据与备份策略** | Drift SQLite 4 表（稳定复合主键 `(source, remoteId)` + 独立 `work_links`）；支持本地一键导出/导入备份包（JSON/ZIP），并在表结构预留 `updatedAt` / `isDeleted` 软删除位方便后续接 WebDAV |
| **9. 液态玻璃路线** | **稳健高帧路线**：Flutter 原生 `BackdropFilter` + 精调高光描边/渐变光晕/弹性微动效 + `AdaptiveGlassContainer` 一键降级（60/120Hz 稳健，无 Android GPU 驱动花屏风险） |
| **10. 隐私与防社死** | 一键封面模糊（低开销磨砂遮罩）+ **切到 Android 多任务后台自动防窥遮罩**（可选是否开启 `FLAG_SECURE` 禁截屏）+ **可选指纹/面容应用锁** (`local_auth`) |
| **11. 里程碑推进顺序** | **M1**：纯 Mock 稳通全套架构、液态玻璃 UI、隐私保护与极致阅读器闭环；<br>**M2**：按 **E站（表/里站）→ JM天堂 → 哔咔** 顺序逐个打通真实协议；<br>**M3**：三源流式弱聚合去重（LANraragi + OpenCC + Komf）与阅读内无缝换源实装；<br>**M4**：分源并发下载队列、JM 离线 Isolate 还原落盘、CBZ 导出与本地备份包导入导出 |

---

## 二、可直接保存为 `docs/ARCHITECTURE.md`（供每轮 AI 读取的架构铁律）

````markdown
# Comic Glass App — 架构规范与工程红线 (v3.0)

本应用为「iOS 26 液态玻璃风三合一漫画 App（JM天堂 × 哔咔 × E站/ExHentai）」，面向 Android 主力机自用打造，追求极致阅读手感与视觉精致度。
所有 UI 配色、浅/深色 Token 与交互布局均以 `docs/app_app_store.html` 为准（JM暖橙 `#F97316`、哔咔玫粉 `#EC4899`、E站翡翠绿 `#10B981`、里站深森绿 `#047857`）。

## 1. 核心技术选型
- **状态管理 & 路由**：`flutter_riverpod` + `go_router`
- **网络与物理隔离**：`dio` + `cookie_jar` + `dio_cookie_manager`
- **本地数据库 & 安全存储**：`drift` + `drift_flutter` (+ `dev_dependencies: drift_dev, build_runner`) + `flutter_secure_storage`
- **图片与双模式阅读**：`extended_image` + `scrollable_positioned_list` + `battery_plus`
- **隐私安全**：`local_auth`（生物识别应用锁）+ 生命周期后台防窥遮罩
- **原生增强（Android）**：`MainActivity.kt` 暴露轻量 `EventChannel`/`MethodChannel`，拦截硬件音量键（消费事件不弹系统音量条）与可选 `FLAG_SECURE` 开关

## 2. 必须遵守的 8 条工程红线（严禁违反）

1. **禁止图片请求绕过隔离网络层**
   - 严禁在阅读器或封面直接使用 `ExtendedNetworkImageProvider` / `ExtendedImage.network`（其底层走默认 `HttpClient`，会绕过三源隔离 Dio、CookieJar、代理、信号量与 `CancelToken`）。
   - 所有漫画图片统一走 `SourceImageLoader`：查源隔离磁盘缓存 → 未命中走对应源 `Dio`（含 `CancelToken`）拉取并原子落盘返回 `File` → UI 层仅用 `ExtendedImage.file(file, cacheWidth: ...)` 或解码 `ui.Image` 绘制。
2. **三源网络物理隔离 + 跟随系统代理优先**
   - `jm`、`pica`、`eh` 各自持有独立 `Dio`、独立 `PersistCookieJar`、独立并发限流信号量（E站严格 `1`，JM/哔咔 `4`）。
   - 代理策略默认为 `followSystem`（直接跟随 Android 系统 VPN/TUN），同时支持按源切换为 `customHttpProxy(host:port)` 或 `direct`。
   - `main()` 启动前先 `await getApplicationSupportDirectory()`，通过 `ProviderScope(overrides: [...])` 同步注入目录，禁止 `PersistCookieJar` 异步初始化污染 Provider 树。
3. **E站两级懒加载取图契约（为 M2 首个打通源铺路）**
   - `ComicPage` 必须包含可空 `pageUrl`（单页跳转链接）、可空 `imageUrl`、`reloadToken`（E站 `nl` 重载）、`scramblePhotoId` & `fileName`（JM 切图判断）。
   - `ComicAdapter` 必须提供 `Future<ComicPage> resolvePageImage(ComicPage page, {CancelToken? cancelToken})`：JM/哔咔直接透传，E站在阅读器渲染/预加载时按需解析单页 HTML。
4. **数据库稳定主键 + 同步字段预留**
   - `favorites`、`reading_history`、`download_tasks` 严禁以动态聚合的 `workId` 作主键，统一采用不可变复合唯一键 `(source, remoteId)`。
   - 所有核心用户表必须包含 `updatedAt` 与 `isDeleted`（软删除墓碑位），同时兼容本地 JSON 备份与未来 WebDAV 增量同步。
   - `reading_history` 必须包含 `readerMode`（按作品记住条漫/日漫模式）与 `totalPages`（支持阅读内换源按百分比对齐进度）。
   - 独立建 `work_links(groupId, source, remoteId, matchType, updatedAt, isDeleted)` 承载跨源聚合与手动绑定。
5. **纯 Dart 三源 + 外置热更配置 + 流式搜索**
   - 域名列表、API 版本号、分流节点抽离至 `SourceConfigManager`（内置兜底 JSON，预留远端 JSON 热更新与并发探活）。
   - 搜索聚合层暴露 `Stream<List<ComicWork>> searchAllSources(keyword)`；搜索框仅在回车或点击搜索时触发联网（不边敲边搜，保护 E站 防风控）。
6. **双模式阅读器手势隔离、音量键与阅读内换源**
   - **日漫翻页模式**：`ExtendedImageGesturePageView`（默认从右向左，支持单页双指/双击缩放）。
   - **条漫纵向模式**：`ScrollablePositionedList`（带合理占位宽高比，精准跳页/续读不抖动）+ 外层 `InteractiveViewer` 整体缩放；**严禁对条漫单图单独开启 `ExtendedImageMode.gesture`**。
   - 支持点击屏幕左/中/右（或上/中/下）区域翻页与唤出 HUD，阅读页激活时接管 Android 硬件音量键翻页。
   - 支持阅读器顶栏**一键「换源」**，切换候选源后按章节号或页码百分比（`pageIndex / totalPages`）无缝定位继续阅读。
   - 支持护眼暗化遮罩（`IgnorePointer` 叠层）+ 纯黑 OLED 背景 + 底部极简状态角标（当前页/总页、电量、时间）。
   - 严格通过 `cacheWidth` 控内存，向后静默预加载 3 页，滑出窗口 `[i-1, i+3]` 的在途请求立即 `CancelToken.cancel()`；预留 `JmScrambledImagePainter`（`CustomPainter` + `canvas.drawImageRect` 零重编码绘制）。
7. **稳健高帧液态玻璃 & 全套隐私防护**
   - 统一经 `AdaptiveGlassContainer` 封装（Flutter 原生 `BackdropFilter` + 精调高光内描边/光晕；提供全局一键降级为无模糊拟态玻璃开关）。
   - `PrivacyCoverImage` 开启防社死时采用低开销半透明磨砂遮罩（严禁对列表高清图做实时 `ImageFilter.blur`）。
   - 根部挂 `PrivacyGuardOverlay`：监听 `WidgetsBindingObserver` 在进入 `inactive/paused` 时瞬间盖全屏磨砂防窥遮罩；提供设置项开关可选 `FLAG_SECURE` 与生物识别应用锁（`local_auth`）。
8. **M1 纯 Mock 闭环纪律**
   - M1 阶段三源均使用纯 Mock 数据与本地生成的区分度测试图（配合 `SourceImageLoader` 的 800ms 可调模拟延时），零网络依赖即可完整验证所有 UI、换源、音量键、防社死、后台防窥、Drift 续读与 `CancelToken` 取消日志。

## 3. 目标目录结构 (`lib/`)
- `lib/core/theme/`: `app_theme.dart`, `adaptive_glass.dart`, `privacy_cover_image.dart`
- `lib/core/privacy/`: `privacy_guard_overlay.dart`, `biometric_lock_service.dart`, `android_platform_bridge.dart`（音量键 + `FLAG_SECURE`）
- `lib/core/models/`: `platform_type.dart`, `comic_work.dart`, `source_version.dart`, `chapter.dart`, `comic_page.dart`, `reader_mode.dart`
- `lib/core/config/`: `source_config_manager.dart`
- `lib/core/network/`: `network_manager.dart`, `rate_limiter.dart`, `source_image_loader.dart`
- `lib/core/sources/`: `base_comic_source.dart`, `search_aggregator.dart`, `mock_data_factory.dart`, `eh_source.dart`, `jm_source.dart`, `pica_source.dart`
- `lib/core/database/`: `app_database.dart` (+ generated `.g.dart`), `backup_service.dart`（本地 JSON 导出/导入骨架）
- `lib/features/shell/`: `main_shell_page.dart`（分离式液态玻璃悬浮 Dock + 横 T 型搜索浮层）
- `lib/features/explore/`: 探索页（JM/哔咔画报网格 + E站翡翠绿标签列表）
- `lib/features/bookshelf/`: 书架页（状态 × 分源二维筛选）
- `lib/features/detail/`: 作品详情页（收藏、「换源 (N)」与「他源重搜」兜底）
- `lib/features/reader/`: 双模式沉浸式阅读器、`comic_page_view.dart`、`jm_scrambled_image_painter.dart`、`reader_source_switcher.dart`
- `lib/features/settings/`: 设置页（含 1/4 圆弧三花瓣账号中心、隐私与指纹锁、玻璃性能档位、分源代理设置、本地备份入口）
````

---

## 三、M1 分步执行台词（3 步法 · 逐轮发送验收）

### 准备动作
1. `flutter create comic_glass_app`
2. 放入 `docs/app_app_store.html` 与上面保存好的 `docs/ARCHITECTURE.md`
3. 依次发送以下 3 步台词：

### Step 1：骨架、自适应玻璃、隐私桥接、跨源模型与隔离图片加载层

```text
请先完整阅读 `docs/ARCHITECTURE.md` 与 `docs/app_app_store.html`，严格遵守全部 8 条工程红线，完成 M1 第一步：

1. **配置 `pubspec.yaml`**：
   - `dependencies`：`flutter_riverpod`, `go_router`, `dio`, `cookie_jar`, `dio_cookie_manager`, `drift`, `drift_flutter`, `path_provider`, `flutter_secure_storage`, `extended_image`, `scrollable_positioned_list`, `battery_plus`, `local_auth`, `html`
   - `dev_dependencies`：`drift_dev`, `build_runner`
   - 运行 `flutter pub get`。

2. **入口异步注入 (`lib/main.dart`)**：
   - 启动前先 `await getApplicationSupportDirectory()`，通过 `ProviderScope(overrides: [appSupportDirProvider.overrideWithValue(dir)])` 注入，避免 `PersistCookieJar` 异步初始化污染 Provider 树。

3. **Android 原生桥接 (`android/.../MainActivity.kt` + `lib/core/privacy/android_platform_bridge.dart`)**：
   - 使用 `MethodChannel` + `EventChannel` 实现两个极简原生能力：
     - 硬件音量键按需拦截开关（阅读页开启时拦截 `KEYCODE_VOLUME_UP` / `KEYCODE_VOLUME_DOWN` 并消费事件不弹系统音量条，向 Flutter 发送 `up`/`down` 事件；离开阅读页自动释放）。
     - `setSecureFlag(bool enabled)` 动态控制 Android `WindowManager.LayoutParams.FLAG_SECURE`。

4. **主题、稳健液态玻璃与隐私守护 (`lib/core/theme/` & `lib/core/privacy/`)**：
   - `app_theme.dart`：提取 `docs/app_app_store.html` 的浅/深色 Token 与三平台品牌色。
   - `adaptive_glass.dart`：封装 `AdaptiveGlassContainer`（原生 `BackdropFilter` + 高光描边/渐变光晕；支持 Riverpod 开关一键降级为无模糊高光拟态卡片）。
   - `privacy_cover_image.dart`：防社死封面组件（开启时用低开销半透明磨砂遮罩，禁止列表实时大图 blur）。
   - `privacy_guard_overlay.dart` & `biometric_lock_service.dart`：监听 `AppLifecycleState` 在切多任务后台时瞬间盖全屏毛玻璃防窥遮罩；封装可选生物识别应用锁（无生物硬件/模拟器环境优雅降级放行）。

5. **跨源模型、热配置与隔离网络层 (`lib/core/models/`, `config/`, `network/`, `sources/`)**：
   - 实现 `PlatformType`, `ReaderMode (webtoon, mangaRtl, mangaLtl)`, `ComicWork`, `SourceVersion`, `Chapter`, `ComicPage`（含可空 `pageUrl`, `imageUrl`, `reloadToken`, `scramblePhotoId`, `fileName`）。
   - 实现 `SourceConfigManager`（外置默认 JSON 配置，预留远端热更与探活）。
   - 实现 `RateLimiter` 与 `NetworkManager`（3 个物理隔离 `Dio` + `PersistCookieJar` + 独立信号量 E站=1 / JM与哔咔=4；代理默认跟随系统，支持按源独立覆盖 HTTP 代理或直连）。
   - 实现 `SourceImageLoader`：查源隔离磁盘缓存 → 走对应源 `Dio` + 信号量 + `CancelToken` 拉取落盘返回 `File`；**内置纯本地 Mock 模式**（动态生成带页码、源标识和不同配色的本地测试 PNG 写入缓存，并带可调 `mockDelayMs = 800` 延时，监听 `cancelToken.whenCancel` 打印明确取消日志）。
   - 定义 `ComicAdapter`（含 `resolvePageImage` 与 `reloadPageUrl`）及流式聚合搜索接口 `Stream<List<ComicWork>> searchAllSources(keyword)`。

完成后执行 `flutter analyze` 确保零错误，并汇报新建文件清单。
```

---

### Step 2：Drift 数据库（稳定键 + 同步位）、Mock 三源、液态玻璃主壳与核心页面

```text
继续遵循 `docs/ARCHITECTURE.md` 完成 M1 第二步：

1. **Drift 数据库与本地备份骨架 (`lib/core/database/`)**：
   - `app_database.dart` 建立 4 张表并运行 `dart run build_runner build --delete-conflicting-outputs`：
     - `favorites`：复合唯一键 `(source, remoteId)`，含 `title`, `author`, `coverUrl`, `updatedAt`, `isDeleted`。
     - `reading_history`：复合唯一键 `(source, remoteId)`，含 `chapterId`, `chapterIndex`, `pageIndex`, `totalPages`, `readerMode`, `updatedAt`, `isDeleted`。
     - `download_tasks`：复合唯一键 `(source, remoteId)`，含 `versionTag`, `localDir`, `isDescrambled`, `status`, `progress`, `updatedAt`, `isDeleted`。
     - `work_links`：`groupId`, `source`, `remoteId`, `matchType`, `updatedAt`, `isDeleted`。
   - `backup_service.dart`：实现将上述 4 张表导出为规范 JSON 字符串/文件及从 JSON 合并导入的基础方法（供设置页调用）。

2. **纯 Mock 三源适配 (`lib/core/sources/`)**：
   - `mock_data_factory.dart`：构造覆盖 JM / 哔咔 / E站 的多部测试作品，其中多部作品故意具备跨 2~3 个源的不同版本（含单本画廊 vs 多话连载、中文无修 vs 生肉原图，以及标记 `scramblePhotoId` 用于测试 JM 切图绘制）。
   - `eh_source.dart` / `jm_source.dart` / `pica_source.dart`：M1 阶段先纯走 Mock 实现完整 `ComicAdapter` 契约（其中 `eh_source` 的 `fetchChapterPages` 故意返回仅含 `pageUrl`、`imageUrl == null` 的 `ComicPage`，由 `resolvePageImage` 模拟 200ms 懒解析出图址，提前实战验证两级懒取图链路！）。
   - `search_aggregator.dart`：实现流式增量返回（模拟三源不同返回耗时 150ms / 400ms / 700ms）与基础弱聚合分组。

3. **液态玻璃主壳与页面 (`lib/features/`)**：
   - `shell/main_shell_page.dart`：还原 `docs/app_app_store.html` 的分离式液态玻璃悬浮底栏（左侧探索/书架/设置胶囊 + 右侧独立圆形搜索钮）与横 T 型磨砂搜索浮层（回车/点搜索触发 `searchAllSources` 流式展示与同作折叠展开）。
   - `explore/`：实现三源切换（JM/哔咔 Today 横滑卡片 + 3 列网格；E站 翡翠绿标签栏 + 画廊列表）。
   - `bookshelf/`：连接 Drift，实现「全部 / 最近阅读 / 本地已下载」×「全部分源 / JM / 哔咔 / E站」二维筛选。
   - `detail/`：展示作品详情、收藏按钮（读写 Drift）、**「换源 (N)」切换面板**（含「按标题去他源重搜」兜底）、「开始阅读 / 继续阅读 (第X话 第Y页)」。
   - `settings/`：还原左上角 1/4 圆弧展开的三片椭圆液态玻璃花瓣账号中心（Mock 登录状态切换），并提供：深色模式、防社死封面模糊、后台防窥/禁截屏开关、指纹锁开关、玻璃性能降级开关、分源代理设置、本地 JSON 备份导出/导入入口。

完成后执行 `flutter analyze` 确保零错误，验证冷启动可完整体验探索 → 流式搜索 → 书架 → 详情换源 → 设置全部交互。
```

---

### Step 3：极致双模式阅读器（音量键 + 阅读内换源 + 护眼角标 + 防 OOM + CancelToken 取消）

```text
继续遵循 `docs/ARCHITECTURE.md` 完成 M1 第三步，在 `lib/features/reader/` 落地高性能沉浸式阅读器，打通 M1 完整闭环：

1. **全链路隔离加载与 E站两级懒取图**：
   - 严禁使用 `ExtendedImage.network`。每页严格执行：`adapter.resolvePageImage(page, cancelToken: token)` → `SourceImageLoader.loadImageFile(...)` → 本地 `File` 渲染。
   - 根据 `MediaQuery.size.width * devicePixelRatio` 动态计算 `cacheWidth` 上限（≤ 1.5 倍屏幕像素宽），防止高清全彩长图 OOM。

2. **双模式手势隔离 & 按作品记忆模式**：
   - **日漫模式**（默认从右向左 `mangaRtl`，也支持 `mangaLtl`）：`ExtendedImageGesturePageView`，支持单页双指/双击缩放。
   - **条漫模式** (`webtoon`)：`ScrollablePositionedList`（未加载页用 3:4.2 合理占位宽高比防跳动）+ 外层 `InteractiveViewer` 整体缩放；**严禁对条漫单图开 `ExtendedImageMode.gesture`**。
   - 点击屏幕左/右 30%（或条漫上/下 25%）实现平滑翻页/滚屏，点击中央 40% 呼出或隐藏液态玻璃悬浮 HUD。
   - 进入阅读器时自动读取 Drift `reading_history` 恢复该作品上次的 `readerMode` 与精确页码；切换模式或翻页（300ms 防抖）自动持久化。

3. **Android 硬件音量键翻页**：
   - 进入阅读页时通过 `AndroidPlatformBridge` 开启音量键拦截（消费事件不弹系统音量条），`up` 上一页 / `down` 下一页；页面 `dispose` 或切后台时自动释放拦截。

4. **阅读内一键「换源并同步大致进度」(`reader_source_switcher.dart`)**：
   - 悬浮顶栏放置「换源」胶囊按钮，点击弹出当前作品的候选源/版本面板（附「他源重搜」入口）。
   - 切换目标源后，自动计算进度映射（同为连载优先映射 `chapterIndex`，单本画廊或跨形态按 `pageIndex / totalPages` 百分比映射至目标页码），无缝原地加载新源继续阅读并记录历史。

5. **护眼暗化、纯黑 OLED 背景与极简状态角标**：
   - HUD 底部控制面板提供「背景模式（纯黑 OLED / 深灰）」与「护眼暗化遮罩滑块（0%~70%，使用 `IgnorePointer` 叠加纯黑透明层，不影响手势）」。
   - 屏幕底角常驻极简半透明状态角标，显示：`当前页/总页` · `手机电量% (battery_plus)` · `当前时间`。

6. **智能预加载 + 快速跳页立即取消 (`CancelToken`) + JM 零拷贝拼图预留**：
   - 维护活跃 `Map<int, CancelToken>`；当前在页 `i` 时仅允许窗口 `[i - 1, i + 3]` 存活（向后预加载 3 页），跳至 `j` 时立刻 `cancel()` 窗口外所有在途请求并打印 `[ReaderCancel] cancelled page #X`。
   - `ComicPageView` 检测到 `page.scramblePhotoId != null` 时，解码本地 `File` 为 `ui.Image`（在 `dispose` 释放避免显存泄漏），由 `JmScrambledImagePainter`（`CustomPainter` + `canvas.drawImageRect`）按分块倒序零重编码绘制（Mock 模式下可直观验证无闪烁正确拼接）。
   - 单页加载失败局部显示「加载失败 · 点击重试」，触发 `adapter.reloadPageUrl(page)` 重拉。

完成后执行 `flutter analyze` 确保零错误，并在总结中给出在 Android 真机/模拟器上的逐项自测指南。
```

---

## 四、M1 过关验收清单（v3.0 实战自检）

- [ ] **工程干净**：`flutter analyze` 与 Android 真机 `flutter run` 零报错；全局搜不到 `ExtendedImage.network` / `Image.network`。
- [ ] **三源隔离与代理**：3 个独立 `Dio` + `PersistCookieJar` + 信号量（E站=1，JM/哔咔=4）；默认跟随系统 VPN，可按源独立覆盖 HTTP 代理。
- [ ] **隐私三件套**：封面防社死切换滑屏不掉帧；划到 Android 多任务后台瞬间隐藏预览图；指纹/生物识别锁可开关生效。
- [ ] **视觉与动效**：底部悬浮分体 Dock、横 T 型流式搜索浮层、设置页 1/4 圆弧三花瓣在 Android 上流畅顺滑，支持性能降级一键切换。
- [ ] **阅读器核心闭环**：
  - E站 Mock 项成功跑通 `pageUrl` → `resolvePageImage` 两级懒加载；
  - JM Mock 项成功跑通 `JmScrambledImagePainter` 零拷贝切块绘制；
  - 条漫纵滑不抢手势 + 整体缩放正常；日漫右翻 + 单页缩放正常；按作品记住模式与页码；
  - 硬件音量键可翻页且**不弹出系统音量条**；
  - 阅读内点「换源」可按百分比/章节号无缝切源续读；
  - 护眼暗化滑块、纯黑 OLED 背景与底部页码/电量/时间角标显示正常；
  - 800ms Mock 延时下把进度条从第 1 页拖到第 15 页，控制台立刻打印第 2~4 页的 `[ReaderCancel]` 日志。
- [ ] **数据防断链与备份**：Drift 4 表采用 `(source, remoteId)` 复合键并含 `updatedAt`/`isDeleted`；本地 JSON 备份导出与导入跑通。
