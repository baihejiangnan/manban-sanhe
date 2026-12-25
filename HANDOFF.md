# 漫瓣三合（Manban Sanhe）· 项目现状与 Android APK 落地规格

> 更新于 2026-12-16 ｜ 状态：**HTML 交互原型已定稿冻结；Android 原生 Phase 1 Debug APK 已落地并通过单测、Lint 与四路 `pi` 盲审收口（待 M3 真机验收）**

---

## 1. 仓库与项目现状

- **Git 基线**：仓库已初始化并在 `main` 分支建立基线提交（`841e07d`）。`.gitignore` 仅跟踪主原型文件 [漫瓣三合-A探索版.html](./漫瓣三合-A探索版.html)，其余历史对照稿保留本地不入库。
- **HTML 交互原型（已冻结作为视觉与交互参照）**：
  - 主文件：[漫瓣三合-A探索版.html](./漫瓣三合-A探索版.html)（单文件离线原型，0 外部脚本、0 外链请求）。
  - 验收状态：已完成 Codex 盲审 13 项修复、6+1 款阅读器加载动效集成与 `pi` 盲审 6 项收尾修复（独立应用锁存储键 `manban.planA.lock.v1`、损坏/非对象锁 fail-closed 与二次确认恢复、锁定态延迟 URL Hash 导航、跳页全角数字归一化与边界步长文案、`openShelf` 同 Tab 滚动态重绘、切源/分类立即取消下拉刷新、`#sourceDock` 拖拽排除、详情下载按钮区分暂停态与恢复），全部 3 套自动化 E2E 回归通过。
- **下一步交付物**：在当前仓库新建 `android/` 子目录，使用 **Kotlin + Jetpack Compose** 落地可安装实测的 Android APK（Phase 1 完整原生骨架 + 本地 Mock 三源），架构与接口契约文档固定产出为 `android/ARCHITECTURE_CONTRACT.md`。

---

## 2. 本机 Android 构建环境（已核查就绪）

| 项目 | 本机实际状态 |
| --- | --- |
| JDK | OpenJDK 21（`C:\Users\ABD18\dev\jdk\jdk-21.0.12+8`，默认）与 JDK 17 共存 |
| Android SDK | `C:\Users\ABD18\dev\android-sdk`（已装 `platforms/android-36`、`build-tools/36.0.0`、`build-tools/34.0.0`、`platform-tools`、`cmdline-tools/latest`） |
| 模拟器镜像 | `system-images/android-35/google_apis/x86_64` |
| Gradle 缓存 | 用户目录已有 `gradle-8.9-bin` 缓存 |
| 环境配置约定 | 当前 shell 未设全局 `ANDROID_HOME`，工程通过 `android/local.properties` 显式配置 `sdk.dir`（不入 Git） |

---

## 3. 已拍板的 APK 工程边界（2026-12-16 确认）

1. **目录与 SDK 规格**：工程位于 `android/`，包名 / `applicationId` 为 `com.manbansanhe.app`，`minSdk = 26`、`targetSdk = 35`、`compileSdk = 36`。
2. **Phase 1 交付范围（完整原生骨架 + 本地 Mock 三源）**：
   - **真实持久层**：Room（作品/版本/章节/阅读进度/收藏/下载队列/动态标签缓存/排除规则预留表）+ Preferences DataStore（外观/网格/动效/设备专属配置）。
   - **真实安全与隐私层**：Android Keystore + 加密独立应用锁存储（与业务数据彻底解耦）、数字 PIN / 九宫格图案加盐哈希、BiometricPrompt 生物识别、严格 fail-closed 生命周期（冷启动、后台切回、深链 Intent 先锁屏再路由，坏锁配置进受控恢复）、`FLAG_SECURE` + Android 13+ `setRecentsScreenshotEnabled(false)`、默认/木鱼双 `activity-alias` 图标伪装。
   - **胁迫密码策略（已拍板）**：采用**伪装覆盖层模式**——输入胁迫数字密码或绘制胁迫图案后进入「静心木鱼」覆盖层，隐藏真实书架内容并阻断最近任务快照；敲击加功德，长按顶部标题 1.2 秒回到锁屏。
   - **阅读器与长图管线**：条漫纵滑（含超长条漫 `BitmapRegionDecoder` 分片解码防 GPU 纹理上限与 OOM、视口预取与快跳取消）、日漫右翻、普通左翻、无框渐隐跳页刻度尺、护眼暗化、屏幕常亮（`FLAG_KEEP_SCREEN_ON`）、实体音量键翻页拦截（不弹系统音量条）、跨源换源「映射预览态」、6+1 款原生 Canvas 加载动效。
   - **本地下载与备份**：持久化下载任务状态机（WorkManager 扩展口就绪，Phase 1 本地模拟引擎 + 真实 SAF 流式导出 CBZ，详情页区分「下载中」与「已暂停」且支持恢复，清除已下载不复活）；JSON 备份 **v5**（以 `source + remoteId` 为锚点，严格排除锁凭据/Cookie/代理，兼读原型 v4，支持导入预览与按较新进度合并）。
3. **标签体系硬约束（已拍板）**：
   - 原型中的标签仅作演示，**原生端严禁写死固定标签列表**，必须按 JM、哔咔、E 站各自真实接口动态返回的标签渲染与检索，并兼容 E 站 `namespace:tag` 与三站分类体系差异。
   - **标签排除功能首期不做 UI**，仅在 Domain Model 与 Room 层预留零破坏扩展口，待真机实际使用后再按反馈补齐 UI。
4. **多 Agent 协作分工**：
   - **Codex（`high` 深度）**：负责 `android/ARCHITECTURE_CONTRACT.md` 架构设计与接口契约、全部后端/领域/持久层/安全/网络/阅读器引擎/下载与备份 Kotlin 实现、单元测试及独立 Code Review。
   - **主控（Antigravity）**：负责 Jetpack Compose 前端 UI、视觉设计系统、6+1 款原生 Canvas 动效、工程联调与最终编译/测试验收。

---

## 4. 视觉 Design Tokens 与已定稿交互规范

### 4.1 视觉系统基准（取自定稿 HTML 原型）
- **浅 / 深色界面背景**：浅色 `#f3f5f9`（卡片 `rgba(255,255,255,0.86)`、主字 `#0f172a`、次字 `#475569`）；深色 `#0b0f19`（卡片 `rgba(24,30,44,0.88)`、主字 `#f8fafc`、次字 `#94a3b8`），另支持 OLED 纯黑阅读背景与性能降级轻磨砂模式。
- **三源品牌色**：JM 天堂 `#f97316`、哔咔漫画 `#ec4899`、E 站 `#10b981`（里站 Ex `#047857`）。
- **5 套主题强调色**：墨蓝 `#475acf`（默认）、蔷薇 `#d33a75`、松绿 `#087d69`、琥珀 `#b95617`、紫藤 `#8050bd`。
- **3 套图标风格**：磨砂浮雕（默认）、三原色、深岩灰极简（统一 24×24 圆角方框规范）。
- **6+1 款加载动效分场景契约**（全部遵循系统减弱动态效果与空闲暂停）：
  - 固定场景：开屏 = **漫瓣三叶旋**；搜索 = **液态融合水滴**；详情页 / 列表 / 下拉刷新 = **5 根三源色阶电平律动柱（Level Bars，MIT）**。
  - 阅读器翻页可选 6 款 + 随机切换：**电平律动**（默认，纯白 `#fafafa` 5 根）、**漫瓣三叶旋**、**精装翻页册**、**三源引力环**、**漫画分镜波**（三格斜切）、**液态融合水滴**，以及 **随机切换**。

### 4.2 核心页面交互与明确红线（不得回退）

| 区域 | 定稿交互与取舍红线 |
| --- | --- |
| 探索 | 顶部来源切换（全部 / JM / 哔咔 / E 站）+ 分类栏，下滑时分类收合上移为紧凑顶栏（保留搜索与分类快捷下拉），展开后恢复完整顶栏。**无「继续阅读／最近阅读」轮播，无 E 站首页续读卡。** 支持顶部阻尼下拉刷新（`PullToRefreshBox`）。 |
| 导航与翻页 | 底部导航栏（探索 / 书架 / 我的）**始终完整常驻，任何滚动均不收缩**。三个顶层 Tab 各自通过独立 `LazyGridState` 记忆滚动位置（切回不重刷骨架，仅二次点击已激活底栏“回顶部”或切源/翻页才归顶）。翻页控制采用**与漫画网格等宽对齐的 16dp 圆角卡片翻页组 + 居中微进度页码按钮**（探索/书架嵌于列表底端，搜索吸底渐隐承托；4 位数页码自动紧凑）。点击页码拉起**统一数字直达跳页弹窗**（数字直输 + 越界自动夹逼 + 实时位置预览条 + 随总页数自适应 2 槽/4 槽快捷步进锚点），**彻底取消 `1..N` 枚举浮层**；游标源（E 站）自动降级为上下页/游标栈，不假造总页数。 |
| 搜索 | 支持三源聚合流式检索、剪贴板/输入番号直达解析（JM / 哔咔 / E 站 URL）、按源筛选与动态标签筛选抽屉、最近搜索记录。 |
| 书架 | 含「收藏」「历史观看」「已下载」三分区，支持全部/分源筛选、按源分组、封面左上角来源角标、批量选择与防漂移二次确认清空。**收藏页无续读卡。** 「已下载」右上角合并为「下载进度环 + 管理」二合一入口，下载队列弹窗支持全部暂停/继续与清除已完成记录。支持顶部下拉刷新。 |
| 作品详情 | 紧凑首屏（简介 + 动态标签前置，去掉封面重复源标、副标题与跨站找源行）。换源卡严格区分本源真实进度与跨源「映射」进度，未读切换源目录仅标「映射」不误标已读/在读。底栏下载按钮实时同步 `↓ 离线缓存` / `⏳ X%` / `⏸ 已暂停 · X%`（点击可继续）/ `📦 导出 CBZ`。 |
| 沉浸阅读 | 默认条漫纵滑，底部主控为「目录 · 右翻/左翻/条漫分段胶囊 · 设置」。**沉浸阅读时永久隐藏底角状态条。** 支持无框渐隐跳页刻度尺、护眼暗化、屏幕常亮、实体音量键翻页、换源预览（用户真正翻页前不覆写目标版本原进度）与 6+1 翻页动效切换。 |
| 我的与设置 | 首页分「内容与记录」（我的评论；标签排除首期隐藏/延后）与「系统与关于」（设置、关于与致谢）。设置分五组：外观与布局（含首页/收藏/已下载/历史/搜索独立列数与每页数量，按列数整行对齐）、阅读与交互、分源与网络（每源独立分流/画质/原图/并发/代理策略）、隐私与安全（应用锁/胁迫木鱼/防截屏/后台防窥/图标伪装）、数据与存储（备份 v5 导入导出、缓存清理）。**图标伪装仅保留默认与木鱼，严禁恢复其他旧伪装选项。** |

---

## 5. 从原型到原生 APK 的架构红线（防 Phase 2 返工）

1. **三层作品聚合模型**：真实三站无全局 `work.id` 且每话页数不固定，原生端必须拆分为 `Work`（本地可编辑聚合实体）→ `Edition(source, remoteId)` → `Chapter(chapterId, pageCount?)`，禁止用 `pages / chapters` 均分推导章节。进度以 `(editionId, chapterId?, pageIndex, normalizedOffset)` 为锚点。
2. **双模分页能力（`INDEXED` vs `CURSOR`）**：定义 `SourceCapabilities` 与 sealed `PageRequest` / `PageResult`，Phase 1 本地 Mock 就同时提供索引源（JM、哔咔）与游标源（E 站 `next/prev`），在首期即验证两种分页 UI 行为。
3. **动态标签与分类分离**：标签抽象为 `TagRef(source, namespace?, rawName, displayName)`，分类抽象为 `CategoryRef(source, id, name, kind)`，排除规则抽象为 `ExcludeRule`（首期预留表与接口、无 UI）。
4. **三源网络与图片管线严格隔离**：每源独立 `OkHttpClient`、`CookieJar`、`ProxyPolicy (FollowSystem | Http | Direct)`、限流器与 Coil 图片请求通道；为 Phase 2 JM 切片反混淆预留 `ImageTransform` 扩展口。
5. **原生安全与系统边界**：应用锁凭证存 Android Keystore 保护存储；冷启动/后台/深链统一经过根级 `AppLockGate`（深链暂存为 `pendingRoute`，解锁后再路由）；`activity-alias` 切默认/木鱼图标前先持久化状态并处理重启，不把最近任务快照安全寄托在换图标上。

---

## 6. 里程碑规划

- [x] **M0 · HTML 原型定稿（2026-12-16）**：定稿 [漫瓣三合-A探索版.html](./漫瓣三合-A探索版.html)，三轮审查与回归全绿。
- [x] **M1 · 架构与接口契约定稿（2026-12-16）**：Codex（`high` 深度）产出 [ARCHITECTURE_CONTRACT.md](./android/ARCHITECTURE_CONTRACT.md) 与 10 份冻结 `contract/*.kt`。
- [x] **M2 · Phase 1 原生 APK 落地（2026-12-16）**：完成 `android/` Gradle 工程、Room 18 表 + DataStore + Android Keystore 应用锁/静心木鱼伪装 + 本地 Mock 三源（JM/哔咔索引 + E 站游标与动态 `namespace:tag`）+ 长图 `BitmapRegionDecoder` 分片阅读引擎 + 下载队列/SAF CBZ 导出 + 备份 v5/v4 + 全套 Jetpack Compose UI 与 6+1 原生 Canvas 加载动效；产出 `android/app/build/outputs/apk/debug/app-debug.apk`，通过 27 项 JVM 单测、Android Lint（0 Error）、UI 边界零越界检查及 `pi`（DeepSeek V4.1 Flash `high`）四路独立盲审全量修复。
- [ ] **M3 · 真机验收**：在 Android 真机实测 120Hz 滚动、超长条漫内存、快速跳页、音量键无系统音量条、后台遮挡/防截屏与原生应用锁/木鱼伪装。
- [ ] **M4 · Phase 2 真源逐个接入（后续按用户安排）**：依次接入 JM（接口/图床线路分离 + 切片反混淆）、哔咔（分流/画质）、E 站（表里站隔离/游标/低并发），以及真实收藏同步、后台真下载与按实机反馈补齐标签排除 UI。

> 既往设计参考：[UI Moments](https://guanmo-ai.github.io/ui-moments/)、[jmcomic-next](https://github.com/HongShi2333/jmcomic-next)、[PicaComic-Mod](https://github.com/MoeArchive/PicaComic-Mod)、[PicaX](https://github.com/youshen2/PicaX)、[Venera 配置](https://github.com/venera-app/venera-configs)、EhViewer、Mihon。
