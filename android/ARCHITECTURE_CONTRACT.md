# 漫瓣三合 · Android Phase 1 架构与接口契约

**M1 定稿 · 2026-12-16**　|　[项目基线](../HANDOFF.md) · [仓库说明](../README.md)　|　工程根 `android/`

交付目标是可安装、断网可走通的原生 Debug APK。三源内容与下载传输用本地 Mock，进度、队列、图片文件、锁、系统窗口、SAF 与备份走真实实现。真站鉴权、收藏同步、常驻后台下载、标签排除界面留到 M4。本文列出的工程文件均为下一轮施工路径。

## 1　工程与构建

### 1.1　只建一个 `:app`

单 Activity、Kotlin + Compose、手写构造注入。一个 APK、一个 Mock 变体、一套 Room/KSP 生成任务。按包和文件所有权并行，先冻结 `contract/`。轻多模块能让编译器限制依赖，但当前只有一个消费端，额外 Android 插件配置、资源合并和跨模块装配收益有限。单模块的代价是包边界须靠导入检查与代码审查维持。数据方向为 `UI → contract ← presentation → domain ← data/engine`，只有装配根了解具体实现。领域模型文件保持纯 Kotlin，Android 类型限于平台、图片、导出和宿主端口。

| 项 | 定案 |
|---|---|
| namespace / applicationId | `com.manbansanhe.app`，`minSdk = 26`、`targetSdk = 35`、`compileSdk = 36` |
| JVM | Gradle daemon 与 toolchain 均用本机 OpenJDK 21，Java source/target 与 Kotlin `JvmTarget.JVM_17` 一致。运行 JDK 和 APK 字节码目标分开配置 |
| Wrapper | `gradle-8.11.1-bin.zip`，提交四件套和官方发行包 SHA-256 校验值。首次需要下载。缓存的 8.9 仅可用来生成 Wrapper，不用它配置新工程 |
| Android 插件 | AGP 8.10.1，显式 `buildToolsVersion = "36.0.0"`，复用本机已装工具。AGP 默认 35.0.0 本机缺失。勿压制 unsupportedCompileSdk 警告 |
| Kotlin | 2.2.20，Android、Compose Compiler、Serialization 同版，KSP2 2.2.20-2.0.3；`buildFeatures.compose = true`，不配旧 compiler extension |
| 本机 | `JAVA_HOME=C:\Users\ABD18\dev\jdk\jdk-21.0.12+8`；未跟踪的 `android/local.properties` 一行 `sdk.dir=C:/Users/ABD18/dev/android-sdk`。API 35 Google APIs x86_64 用于联调 |
| 仓库与缓存 | 插件用 google、mavenCentral、gradlePluginPortal，依赖用 google、mavenCentral。开启 Gradle build cache、保留增量编译，首轮联网，正常验收不 clean |

API 36 的 [AGP 最低版本](https://developer.android.com/build/releases/about-agp) 为 8.9.1，Kotlin 2.2 的 [D8/R8 要求](https://developer.android.com/build/kotlin-support) 又将 AGP 下限提高至 8.10。[AGP 8.10 系列](https://developer.android.com/build/releases/agp-8-10-0-release-notes) 要求 Gradle ≥ 8.11.1，所选组合在 [KGP 兼容区间](https://kotlinlang.org/docs/gradle-configure-project.html) 内，且 [Gradle 可运行在 JDK 21](https://docs.gradle.org/current/userguide/compatibility.html)。[KSP 插件坐标](https://central.sonatype.com/artifact/com.google.devtools.ksp/symbol-processing-gradle-plugin/2.2.20-2.0.3)与编译器对齐。以上为选型依据，实际依赖解析以批次一为准。

### 1.2　`gradle/libs.versions.toml` 全量直接依赖

```toml
[versions]
agp = "8.10.1"
kotlin = "2.2.20"
ksp = "2.2.20-2.0.3"
compose = "2025.06.01"
core = "1.16.0"
activity = "1.10.1"
fragment = "1.8.8"
lifecycle = "2.9.2"
navigation = "2.9.2"
room = "2.7.2"
datastore = "1.1.7"
coil = "3.2.0"
okhttp = "4.12.0"
work = "2.10.2"
biometric = "1.1.0"
serialization = "1.9.0"
coroutines = "1.10.2"
junit = "4.13.2"
androidJunit = "1.2.1"
runner = "1.6.2"

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
room = { id = "androidx.room", version.ref = "room" }

[libraries]
core-ktx = { module = "androidx.core:core-ktx", version.ref = "core" }
activity-compose = { module = "androidx.activity:activity-compose", version.ref = "activity" }
fragment-ktx = { module = "androidx.fragment:fragment-ktx", version.ref = "fragment" }
lifecycle-compose = { module = "androidx.lifecycle:lifecycle-runtime-compose", version.ref = "lifecycle" }
lifecycle-vm = { module = "androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "lifecycle" }
lifecycle-vmktx = { module = "androidx.lifecycle:lifecycle-viewmodel-ktx", version.ref = "lifecycle" }
navigation-compose = { module = "androidx.navigation:navigation-compose", version.ref = "navigation" }
compose-bom = { module = "androidx.compose:compose-bom", version.ref = "compose" }
compose-ui = { module = "androidx.compose.ui:ui" }
compose-foundation = { module = "androidx.compose.foundation:foundation" }
compose-material3 = { module = "androidx.compose.material3:material3" }
compose-preview = { module = "androidx.compose.ui:ui-tooling-preview" }
compose-tooling = { module = "androidx.compose.ui:ui-tooling" }
compose-test = { module = "androidx.compose.ui:ui-test-junit4" }
compose-manifest = { module = "androidx.compose.ui:ui-test-manifest" }
room-runtime = { module = "androidx.room:room-runtime", version.ref = "room" }
room-ktx = { module = "androidx.room:room-ktx", version.ref = "room" }
room-compiler = { module = "androidx.room:room-compiler", version.ref = "room" }
room-test = { module = "androidx.room:room-testing", version.ref = "room" }
datastore-preferences = { module = "androidx.datastore:datastore-preferences", version.ref = "datastore" }
coil-compose = { module = "io.coil-kt.coil3:coil-compose", version.ref = "coil" }
coil-okhttp = { module = "io.coil-kt.coil3:coil-network-okhttp", version.ref = "coil" }
okhttp = { module = "com.squareup.okhttp3:okhttp", version.ref = "okhttp" }
work-runtime = { module = "androidx.work:work-runtime-ktx", version.ref = "work" }
biometric = { module = "androidx.biometric:biometric", version.ref = "biometric" }
serialization-json = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "serialization" }
coroutines-android = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-android", version.ref = "coroutines" }
coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }
junit = { module = "junit:junit", version.ref = "junit" }
android-junit = { module = "androidx.test.ext:junit", version.ref = "androidJunit" }
android-runner = { module = "androidx.test:runner", version.ref = "runner" }
```

根脚本 alias 全部 `apply false`，app 应用六个插件。`implementation(platform(libs.compose.bom))` 与 `androidTestImplementation(platform(libs.compose.bom))` 同步。`ksp(libs.room.compiler)`，`room { schemaDirectory("$projectDir/schemas") }`。`testImplementation` 用 junit、coroutines-test；`androidTestImplementation` 用 android-junit、android-runner、room-test、compose-test，runner 为 `androidx.test.runner.AndroidJUnitRunner`。compose-tooling / compose-manifest 只进 debug，其余进 implementation。BOM 只管 Compose 库。[Navigation](https://developer.android.com/jetpack/androidx/releases/navigation)、[Room](https://developer.android.com/jetpack/androidx/releases/room)、[DataStore](https://developer.android.com/jetpack/androidx/releases/datastore)、[WorkManager](https://developer.android.com/jetpack/androidx/releases/work) 单独锁版。Phase 1 不注册真实下载 Worker。

## 2　目录和文件所有权

```text
android/
├── ARCHITECTURE_CONTRACT.md
├── .gitignore                         # local.properties、.gradle、.kotlin、**/build、签名材料
├── local.properties                   # 仅本机
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/{gradle-wrapper.jar,gradle-wrapper.properties}
└── app/
    ├── build.gradle.kts
    ├── schemas/com.manbansanhe.app.data.db.AppDatabase/1.json
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── assets/mock/{jm,pica,eh,legacy-v4,images}/
        │   ├── res/{xml,values,drawable,mipmap-anydpi-v26}/
        │   └── kotlin/com/manbansanhe/app/
        │       ├── ManbanApp.kt
        │       ├── MainActivity.kt
        │       ├── contract/{Models,Source,Network,Reader,Security,Downloads,Backup,Settings,Host,Screens}.kt
        │       ├── domain/{catalog,library,reading,mapping}/
        │       ├── data/
        │       │   ├── db/{AppDatabase.kt,entity/,dao/}
        │       │   ├── prefs/
        │       │   ├── source/mock/
        │       │   ├── network/
        │       │   └── repository/
        │       ├── engine/{reader,download,backup}/
        │       ├── security/{lock,window,disguise}/
        │       ├── di/AppGraph.kt
        │       ├── presentation/{Shell,Explore,Search,Detail,Reader,Bookshelf,Mine}ViewModel.kt
        │       └── ui/
        │           ├── AppRoot.kt
        │           ├── navigation/
        │           ├── designsystem/{theme,icons,components,motion}/
        │           └── screen/{lock,explore,search,detail,reader,bookshelf,mine}/
        ├── test/kotlin/com/manbansanhe/app/{domain,data,engine,security,presentation}/
        └── androidTest/kotlin/com/manbansanhe/app/{data,engine,security,ui}/
```

| 唯一写入方 | 文件边界 | 对另一方交付 |
|---|---|---|
| 后端 Codex | 本文、工程根、Gradle、app 脚本、Manifest、`res/xml/**`、`res/values/platform.xml`、`assets/mock/**`、schemas | 可编译工程、系统主题、备份排除规则、启动与深链声明 |
| 后端 Codex | `contract/**`、ManbanApp、MainActivity、di、domain、data、engine、security、presentation、全部 test、androidTest 下 data/engine/security | 构造注入、七组 VM、生命周期与按键转发、系统授权、Mock、单测与技术审查 |
| 前端主控 | `ui/**`、`res/values/ui*.xml`、drawable、mipmap*、androidTest 下 ui | `AppRoot`、NavHost、页面、所有 Canvas 与手势、SAF 选择器、图标、联调、最终编译验收 |

唯一共享面是 `com.manbansanhe.app.contract`。下文 Kotlin 块除特别注明均在该包，省略 import，按目录中文件主题拆分。外部类型取 `kotlinx.serialization.{Serializable,SerialName}`、`kotlinx.coroutines.flow.{Flow,StateFlow}`、`java.io.{File,Closeable}`、`android.graphics.{Bitmap,Rect}`、`android.net.Uri`、`android.view.KeyEvent`、`android.app.Activity`、`androidx.fragment.app.FragmentActivity`、`androidx.lifecycle.ViewModelStoreOwner`、`okhttp3.OkHttpClient`、`coil3.ImageLoader`。业务 UI 只收不可变 state、事件函数和受限宿主端口。前端不导入 DAO、具体 VM、AppGraph 或引擎，后端仅 MainActivity 调用前端固定入口 `@Composable fun AppRoot(host: AppHost)`。前端提供 `@mipmap/ic_default`、`@mipmap/ic_woodfish`、`@string/app_name`、`@string/woodfish_name`。签名变更先由 Codex 同批修改契约及调用约定，双方各改自己的调用方。预览数据只在前端 preview/test 中。

## 3　领域模型、源与运行时端口

### 3.1　聚合、章节与阅读进度

```kotlin
@Serializable enum class Source { @SerialName("jm") JM, @SerialName("pica") PICA, @SerialName("eh") EH }
@Serializable data class EditionKey(val source: Source, val remoteId: String)
data class Work(val id: Long, val title: String, val author: String?, val edited: Boolean)
data class Edition(val id: Long, val key: EditionKey, val title: String,
                   val cover: String?, val synopsis: String?)
data class WorkEditionLink(val workId: Long, val editionId: Long, val manual: Boolean)
data class Chapter(val editionId: Long, val chapterId: String, val ordinal: Int,
                   val title: String, val pageCount: Int?)
data class PageRef(val editionId: Long, val chapterId: String?, val pageIndex: Int,
                   val locator: String, val width: Int?, val height: Int?, val revision: String)
data class ReadingAnchor(val editionId: Long, val chapterId: String?, val pageIndex: Int,
                         val normalizedOffset: Double)
data class Progress(val anchor: ReadingAnchor, val mode: ReadingMode,
                    val updatedAt: Long, val finished: Boolean)
enum class MappingBasis { SAME_CHAPTER, KNOWN_PAGE_ORDER, UNRESOLVED }
data class SourceMappingResult(val from: ReadingAnchor, val targetId: Long,
    val candidate: ReadingAnchor?, val confidence: Double, val basis: MappingBasis,
    val targetProgress: Progress?)
interface Library {
    suspend fun rename(workId: Long, title: String)
    suspend fun move(editionId: Long, toWorkId: Long?): Long
    fun progress(editionId: Long): Flow<Progress?>
    suspend fun map(from: ReadingAnchor, targetId: Long): SourceMappingResult
    suspend fun commit(progress: Progress)
}
```

- Work 是可改名、合并、拆分的本地容器，1:N Edition，单个 Edition 恰属一个 Work。`move(..., null)` 拆到新 Work，事务换链、清空孤立 Work，收藏、下载和历史跟随版本。按 EditionKey 幂等 upsert，首次独立建组或用已核实的 Mock 关联，标题相同不自动合并，不覆盖手改。
- 本地 Long 仅限本库。remoteId、chapterId 都是源内不透明非空字符串，保留前导零。所有 ordinal、pageIndex 从 0 开始，后者为章内页，`chapterId=null` 专指无分章的整本流。页数未知用 null，按返回清单确定边界。禁止总页数除以章数。offset 是页内纵向比例，有限且 `0 ≤ x < 1`，横翻为 0。时间统一 UTC epoch 毫秒，ID 不从时间推算。locator 是可重新解析的资源标识，不存带授权信息的地址。
- 映射只读。同一已核实章节对应且目标页有效为 1.0；两边有完整有序页表才按真实前缀和换算整书相对位置，标 0.6；无法定位给 null / 0，提示选章。不同源恰好同名 ID 不算对应。confidence ∈ [0,1] 仅解释依据，绝不触发自动写入。
- 切源保留目标真实进度 `targetProgress`，候选另标「映射」。选预览后只移动视口，进入、预取、重排、切模式、回前台、退出均不提交。用户首次翻到不同页、主动跳至不同位置或实际滚动并停稳后，原子写目标锚点并解除预览；未读目录不提前点亮。连续预览始终从最近真实锚点计算。手动「继续本源」使用本源进度。普通阅读停稳后合并频繁写，离页只冲刷已有真实变更，旧会话不得回写。

### 3.2　动态标签、分类与分页 SPI

```kotlin
data class TagRef(val source: Source, val namespace: String?, val rawName: String, val displayName: String)
data class CategoryRef(val source: Source, val id: String, val name: String, val kind: String)
data class ExcludeRule(val id: Long, val source: Source?, val namespace: String?,
                       val rawName: String, val enabled: Boolean)
interface ExcludeRules {
    fun observe(): Flow<List<ExcludeRule>>
    suspend fun put(rule: ExcludeRule)
    suspend fun remove(id: Long)
}
data class SearchFilter(val sources: Set<Source>, val categories: Set<CategoryRef>,
                        val tags: Set<TagRef>, val sort: String?)
data class Query(val text: String, val filter: SearchFilter)
enum class PaginationMode { INDEXED, CURSOR }
data class SourceCapabilities(val pagination: PaginationMode, val namespaces: Boolean,
    val sorts: List<String>, val maxParallel: Int, val categoryKinds: Set<String>)
sealed interface PageRequest {
    val size: Int
    data class Indexed(val page: Int, override val size: Int) : PageRequest
    data class Cursor(val token: String?, override val size: Int) : PageRequest
}
sealed interface PageResult<out T> {
    val items: List<T>
    data class Indexed<T>(override val items: List<T>, val page: Int,
                          val totalPages: Int) : PageResult<T>
    data class Cursor<T>(override val items: List<T>, val next: String?,
                         val prev: String?) : PageResult<T>
}
data class SourceItem(val key: EditionKey, val title: String, val author: String?,
    val cover: String?, val synopsis: String?, val tags: List<TagRef>,
    val categories: List<CategoryRef>)
data class ChapterInfo(val id: String, val title: String, val pageCount: Int?)
data class PageInfo(val locator: String, val width: Int?, val height: Int?, val revision: String)
interface MangaSource {
    val source: Source
    val capabilities: SourceCapabilities
    fun parse(input: String): EditionKey?
    suspend fun categories(): List<CategoryRef>
    suspend fun tags(prefix: String): List<TagRef>
    suspend fun browse(query: Query, request: PageRequest): PageResult<SourceItem>
    suspend fun detail(remoteId: String): SourceItem
    suspend fun chapters(remoteId: String): List<ChapterInfo>
    suspend fun pages(remoteId: String, chapterId: String?): List<PageInfo>
}
```

Repository 分配本地 ID，将 SPI 有序列表映成 Chapter / PageRef。无章节返回空目录，`pages(id,null)` 提供整本。Mock 三份独立资源，用本地合法示例图片，至少覆盖不同章长、未知页数、无章节、长图、同作异版及多页。JM、哔咔为 INDEXED，E 站为 CURSOR（含双向 token、末页、命名空间）。请求类型必须匹配能力，size > 0。索引页从 1 起，空结果约定 page=1、totalPages=0，隐藏跳页。游标 null 起始，next/prev 为可直接请求的方向性令牌，缺失即无该方向，历史栈可返回原页。

分类键 `(source,kind,id)`，标签键 `(source,namespace,rawName)`，显示名可变。E 站首个冒号拆 namespace，保留 rawName，展示、检索分离。动态词表来自当次源响应、建议与缓存，Mock 也只从响应提取。禁止静态标签菜单。筛选先选源，再各自投影本源条件，同源分类取并、标签取交，有显式标签或分类的维度只保留有对应条件的源。sort 仅取参与源支持的交集，null 为源默认。ExcludeRule 的 null source 表示跨源精确匹配，Phase 1 只存取，不启用过滤或 UI。

**聚合分页算法**　单源原样透传。多源统一前后页，不伪造总数。每个查询代次持有每源下一请求、剩余条目、耗尽标志和已呈现页快照。按 JM → PICA → EH 轮转预分当页名额，按源并发，先完成者先显示到自己的槽；耗尽时把空位顺次分给仍可用源，超出条目留给下一页。按 EditionKey 去重，页稳定后再开放下一页，上一页直接还原快照。单源失败保留其他源，展示分源重试，不把错误当末页；重复游标无进展报错。切条件、页大小或刷新即取消旧代次，旧回包不得改新状态。拉同页刷新用该页起始请求快照，失效游标明确提示重开。取消传播 `CancellationException`，网络、格式、权限、存储错误由 VM 分类到可见状态。

### 3.3　分源网络与图片

```kotlin
sealed interface ProxyPolicy {
    data object FollowSystem : ProxyPolicy
    data class Http(val host: String, val port: Int) : ProxyPolicy
    data object Direct : ProxyPolicy
}
enum class Realm { STANDARD, EX }
data class ChannelKey(val source: Source, val realm: Realm)
enum class Quality { LOW, STANDARD, HIGH, ORIGINAL }
data class SourcePrefs(val included: Boolean, val apiRoute: String, val imageRoute: String,
    val quality: Quality, val original: Boolean, val parallel: Int, val proxy: ProxyPolicy)
interface ImageTransform {
    val version: String
    suspend fun apply(page: PageRef, input: File, output: File)
}
interface SourceImageLoaderFactory {
    fun create(key: ChannelKey, client: OkHttpClient, directory: File): ImageLoader
}
interface SourceNetworkRegistry {
    fun client(key: ChannelKey): OkHttpClient
    fun loader(key: ChannelKey): ImageLoader
    fun transform(key: ChannelKey): ImageTransform?
    suspend fun <T> limited(key: ChannelKey, block: suspend () -> T): T
    suspend fun configure(key: ChannelKey, prefs: SourcePrefs)
    suspend fun clear(key: ChannelKey)
}
```

- 每个 ChannelKey 单独构造 OkHttpClient、Dispatcher、池、内存 CookieJar、并发信号量与限速时钟；EX 只允许 EH。账号变更先取消旧请求，清 Cookie 和对应缓存，换代后重建。JM 可分 API/图床，哔咔画质，EH 表里分区、优先原图且并发 1，另两源 1–4。数据、图片、下载共享该分区额度，每次实际 I/O 只取一次，取消释放。Mock 禁止开真实连接。
- FollowSystem 使用系统 ProxySelector，Http 只接受无凭据 host 和 1–65535 端口，Direct 用 `Proxy.NO_PROXY`，不承诺绕过系统 VPN。配置变更持久化成功后仅替换对应通道，拒绝旧代次结果。请求仅去源允许的主机，跨域跳转重新验证，不转发凭证。
- 按 [Coil 网络配置](https://coil-kt.github.io/coil/network/) 为每个 [ImageLoader](https://coil-kt.github.io/coil/image_loaders/) 注入绑定该 client 的 `OkHttpNetworkFetcherFactory`，用独立内存缓存和磁盘目录，UI 显式传 loader。键含分区、版本、页、revision、画质、变换版本。源文件流入私有临时文件 → 可选 ImageTransform → 校验后原子发布 → 普通图按显示尺寸用 Coil，长图走 §3.4。Phase 1 transform 为 null，Phase 2 JM 在此接切片处理，导出也读同一处理结果。失败或取消删半成品，清缓存不能动离线库。

### 3.4　阅读引擎、分片与动效

```kotlin
@Serializable enum class ReadingMode { WEBTOON, MANGA_RTL, MANGA_LTR }
@Serializable enum class ReaderLoadStyle { LEVEL_BARS, TREFOIL, BOOK, ORBIT, PANELS, DROPS, RANDOM }
enum class LoadScene { SPLASH, SEARCH, DETAIL, LIST, REFRESH, READER }
data class ReaderPrefs(val mode: ReadingMode, val style: ReaderLoadStyle, val dim: Float,
    val oled: Boolean, val keepOn: Boolean, val volumeKeys: Boolean)
data class TileSpec(val page: PageRef, val left: Int, val top: Int, val right: Int,
                    val bottom: Int, val sample: Int)
data class Tile(val spec: TileSpec, val bitmap: Bitmap, val generation: Long)
interface LongImageTileDecoder : Closeable {
    val width: Int
    val height: Int
    suspend fun decode(spec: TileSpec): Bitmap
}
fun interface DecoderFactory { suspend fun open(file: File): LongImageTileDecoder }
data class Viewport(val visible: List<TileSpec>, val ahead: List<TileSpec>, val generation: Long)
interface ReaderEngine : Closeable {
    val tiles: StateFlow<List<Tile>>
    fun viewport(value: Viewport)
    suspend fun resolve(anchor: ReadingAnchor): List<PageRef>
    fun cancel()
}
enum class Turn { PREVIOUS, NEXT }
data class VolumeState(val resumed: Boolean, val unlocked: Boolean, val readerVisible: Boolean,
    val dialogOpen: Boolean, val enabled: Boolean)
interface VolumeInterceptor {
    fun update(state: VolumeState)
    fun dispatch(event: KeyEvent, turn: (Turn) -> Unit): Boolean
}
```

1. 默认 WEBTOON。MANGA_RTL 从右向左阅读，MANGA_LTR 相反，逻辑页序均递增。刻度尺先预览，松手提交跳转。dim ∈ [0,1] 为遮罩强度，常亮只在解锁且前台阅读期间加 `FLAG_KEEP_SCREEN_ON`，离开即撤。沉浸态永不显示底角状态条，底控「目录 · 右翻/左翻/条漫 · 设置」。
2. 先读尺寸，显示所需解码边长超过 2048 px 或位图超单块预算即分片，绝不先解整图。以私有可寻址文件打开 [BitmapRegionDecoder](https://developer.android.com/reference/android/graphics/BitmapRegionDecoder)，API 31+ 用单参数路径，26–30 用 `newInstance(path,false)`。每页一个会话，串行 decodeRegion，IO 调度，矩形为原图像素左闭右开，非空且不越界。sample 为按缩放选择的 2 的幂，ARGB_8888 软件位图，输出两边 ≤ 2048、每块 ≤ 4 MiB，必要时横纵再切。
3. 初始分片总预算 `min(Runtime.maxMemory()/8, 32 MiB)`，涵盖可见、缓存和在途，先按向上取整后宽×高×4 预留，返回按 allocationByteCount 记账。可见优先，最多前后一屏，先逐出不可见 LRU，放不下则减预取、提高 sample。UI 不留跨帧历史列表，仍在绘制的 Bitmap 禁止 recycle。内存压力清预取。数值为 M3 真机校准起点。
4. UI 报可见源图区域与缩放，VM 切出 TileSpec。快跳、换章、换源递增 generation，取消旧 Job、清旧画面；原生解码可能无法中断，前后检查取消与代次，迟到结果释放且不发布。close 等在途解码退出临界区再关闭 decoder、文件，离开 Reader 释放引擎。解码失败显式提供该页重试。
5. Activity 在 `dispatchKeyEvent` 先问拦截器。仅 resumed ∧ unlocked ∧ readerVisible ∧ !dialogOpen ∧ enabled 才接管音量键，DOWN 首次触发一次，音量减下一页、加上一页，条漫步进一视口。已接管的重复 DOWN 与配对 UP 均消费，边界也不弹音量条。焦点丢失清按下记录，其他按键交系统。

| 场景 | Canvas 输出 |
|---|---|
| SPLASH / SEARCH | 固定 TREFOIL 漫瓣三叶旋 / DROPS 液态融合水滴 |
| DETAIL、LIST、REFRESH | 固定 LEVEL_BARS 五根三源色阶电平律动柱，保留 MIT 许可与致谢 |
| READER | LEVEL_BARS 默认五根 `#fafafa`；TREFOIL、BOOK 精装翻页册、ORBIT 三源引力环、PANELS 三格斜切漫画分镜波、DROPS；RANDOM 每次加载开始抽一次前六款，重组不重抽 |

所有动效原生 Canvas。系统减弱动态时显示静帧，加载结束、不可见、后台时停止帧循环。读屏提供加载语义。

### 3.5　安全、生命周期与伪装

```kotlin
enum class LockMethod { PIN, PATTERN }
enum class Disguise { DEFAULT, WOODFISH }
sealed interface Gate {
    data object Checking : Gate
    data class Locked(val method: LockMethod, val biometric: Boolean,
                      val retryAfterMs: Long, val failed: Boolean) : Gate
    data object Open : Gate
    data class Woodfish(val merit: Long) : Gate
    data class Recovery(val reason: String, val step: Int) : Gate
}
data class PendingDeepLink(val id: Long, val key: EditionKey)
data class LockInfo(val method: LockMethod?, val duress: Boolean, val biometric: Boolean)
class LockChange(val current: CharArray?, val method: LockMethod?, val primary: CharArray?,
                 val duress: CharArray?, val biometric: Boolean)
interface AppLockManager {
    val gate: StateFlow<Gate>
    val info: StateFlow<LockInfo?>
    fun background()
    suspend fun foreground()
    fun enqueue(link: PendingDeepLink)
    fun peek(): PendingDeepLink?
    fun acknowledge(id: Long)
    suspend fun verify(value: CharArray)
    suspend fun configure(change: LockChange)
    fun authenticate(host: FragmentActivity)
    fun tapWoodfish()
    fun leaveWoodfish(heldMs: Long)
    fun startRecovery()
    fun confirmRecovery(host: FragmentActivity)
}
data class Privacy(val preventScreenshots: Boolean, val hideRecents: Boolean)
interface ScreenSecurityPolicy {
    fun apply(activity: Activity, gate: Gate, foreground: Boolean, prefs: Privacy?)
}
interface AppDisguiseManager {
    val desired: StateFlow<Disguise>
    suspend fun switchTo(value: Disguise)
    suspend fun reconcile()
}
```

**根门禁是唯一放行者**。ManbanApp 只装配服务，MainActivity 继承 FragmentActivity，应用无内容的启动主题，在首帧前开启保护。AppLockGate 在 NavHost 外。仅 Open 且前台才挂载业务树、投递导航、显示文件结果或启用剪贴板。不可依赖半透明浮层遮住旧内容。业务 VM 只在已解锁时绑定，切锁清除弹窗、语义树和预览图。禁止系统自动恢复深链直接导航，业务路由不进锁屏 saved state。

| 事件 | 原子迁移与副作用 |
|---|---|
| 冷启动 / 进程重建 | Checking → 验证 §4.3 的封套。已启用 → Locked，已验证关闭或全新初始化成功 → Open，异常 → Recovery。不得把上次 Open 持久化 |
| 暂停 / 后台 / 恢复 | onPause 同步遮挡并收回敏感窗口，onStop 真实离开前台时同步 background、失效旧认证代次，返回先 foreground 重验。配置重建沿用内存会话但先遮挡。系统认证短暂失焦不露内容，已过期回调不得开门。SAF 返回也经过门禁 |
| 初始 Intent / onNewIntent | 先遮挡，校验 action、URI scheme/host 和编号，转为最小 EditionKey 排入内存 FIFO，启锁时即使原来 Open 也须重新验证。处于 Woodfish/Recovery 保持原态。禁用 NavController 自动处理原始 Intent。重复 intent 用请求 id 去重，Open 后逐个 peek，导航成功再 acknowledge；旋转不重放，进程死亡丢弃，不落盘 |
| 正常输入 / 生物认证 | 主凭证成功或当前会话 [BiometricPrompt](https://developer.android.com/identity/sign-in/biometric-auth) 强生物识别 CryptoObject 校验成功 → Open。取消、失败、不可用均保留主凭证入口。并发验证串行，失败节流。更改、停用或设置胁迫需先验证原主凭证 |
| 胁迫输入 | 与主凭证同种、不同值。匹配 → Woodfish(0)，撤销生物提示，隐藏真实内容、阻止快照和队列消费。敲击 +1；返回键不穿透，仅连续长按顶部标题 ≥1200 ms 回 Locked，松手/移出取消。前后台往返保留木鱼，进程重建重新上锁，绝不自动打开业务 |
| 损坏恢复 | Recovery(0) 显示原因与后果，第一次确认进入步骤 1，第二次确认后由系统重新验证设备凭据，成功才可原子重置独立锁并重验。不可用、取消或写失败留在恢复页。无设备凭据时不提供绕过，明确说明系统清除应用数据会丢失本地数据。恢复不消费旧路由，不自动删业务库 |

安全变更是完整替换。method=null 表示关闭，首次启用无 current；前端两次新输入一致才提交。明文仅作一次性 CharArray，验证结束 finally 清零，禁日志、可保存状态、重放流。生物 Key 失效只禁用该入口，不能代替主凭证。门禁检查与认证回调按会话号串行，后台事件优先。

- `forced = gate != Open || !foreground || prefs == null`。`FLAG_SECURE = forced || preventScreenshots`，API 26–32 开 hideRecents 时额外保守启用 FLAG_SECURE；API 33+ 调 `setRecentsScreenshotEnabled(!(forced || hideRecents || preventScreenshots))`。独立 Dialog Window 继承保护。参考 [窗口安全](https://developer.android.com/security/fraud-prevention/activities) 和 [最近任务开关](https://developer.android.com/reference/android/app/Activity#setRecentsScreenshotEnabled(boolean))。厂商快照行为列入真机验收。
- Manifest 声明 USE_BIOMETRIC，Mock 不需要存储全盘权限。先声明 MainActivity（exported、singleTop，无 LAUNCHER），再声明仅 `.DefaultAlias`、`.WoodfishAlias` 两个 [activity-alias](https://developer.android.com/guide/topics/manifest/activity-alias-element)，各自 exported、MAIN/LAUNCHER，默认一开一关。深链独立直达受门禁保护的 Activity，Phase 1 仅注册 `manban://detail/{jm|pica|eh}/{remoteId}` 的 VIEW + DEFAULT + BROWSABLE，严格校验两段路径，禁止 query、fragment 和额外跳转参数。切换前持久化目标并冲刷已提交业务状态，API 33+ 用 [批量切换](https://developer.android.com/reference/android/content/pm/PackageManager#setComponentEnabledSettings(java.util.List))，旧版先启新再禁旧。启动按实际组件状态对账，失败保住可启动入口并报错，容忍进程被终止和桌面延迟。图标与木鱼门禁彼此独立。

### 3.6　下载与 CBZ

```kotlin
enum class DownloadStatus { QUEUED, RUNNING, PAUSED, COMPLETED, FAILED, REMOVING }
data class DownloadTask(val id: String, val editionId: Long, val generation: Long,
    val status: DownloadStatus, val done: Int, val total: Int?, val error: String?)
data class RunKey(val taskId: String, val generation: Long)
interface DownloadScheduler {
    suspend fun schedule(key: RunKey)
    suspend fun cancel(taskId: String)
}
interface DownloadEngine {
    val queue: Flow<List<DownloadTask>>
    fun task(editionId: Long): Flow<DownloadTask?>
    suspend fun enqueue(editionId: Long)
    suspend fun pause(taskId: String)
    suspend fun resume(taskId: String)
    suspend fun pauseAll()
    suspend fun resumeAll()
    suspend fun clearCompleted()
    suspend fun remove(editionIds: Set<Long>)
    suspend fun exportCbz(editionId: Long, target: Uri)
}
```

| 命令 | Room 为准的状态变更 |
|---|---|
| 下载 | 每版本至多一任务，随机新 taskId。QUEUED → RUNNING，解析真实目录和页清单，逐页复制 Mock 图片至私有文件。total 未知时用不定进度；完成数取已校验页。全页齐备才同事务写 offline 与 COMPLETED |
| 暂停、继续、失败 | QUEUED/RUNNING → PAUSED；PAUSED/FAILED → QUEUED，跳过校验通过的页。先变更代次再撤销旧作业。批量暂停覆盖待执行和运行，全部继续仅恢复暂停；失败显示原因，单项显式重试。进程重启只重排 QUEUED 和中断的 RUNNING |
| 清除已完成记录 | 只删 COMPLETED 队列行，offline 和文件保留，详情仍可导出 |
| 删除已下载 / 清空 | 事务移除选中 offline、标任务 REMOVING 并增代次，停止调度，清理该批私有文件和清单，再删任务。没有队列行时用 offline 原 taskId 补建清理行。清理失败保留 REMOVING 待续清，绝不续传；不得遍历目录或用 Mock 初值重建 offline |

每个写回均校验 `taskId + generation + RUNNING`，只条件更新，禁止旧回调 upsert。文件以 taskId 隔离，临时名含代次，发布与删除按版本串行。Phase 1 用应用协程执行，扩展实现可将 RunKey 放入 WorkManager 唯一工作 `download/<taskId>`，Worker 复用检查点与取消逻辑，不另存队列真相。

前端通过 [ACTION_CREATE_DOCUMENT](https://developer.android.com/training/data-storage/shared/documents-files) 选 `application/vnd.comicbook+zip`、后缀 .cbz。仅完整离线版本可导出。持读租约，与删除互斥。按章序和页序流写 `ContentResolver.openOutputStream → BufferedOutputStream → ZipOutputStream`，按全书顺序命名 `000001.jpg` 等，保留实际格式。逐项小缓冲复制、检查取消、closeEntry，finish/close 成功后才报完成。禁止把整本装入内存。撤销选择无副作用，缺页、无权限、空间不足时报告失败，尝试删除本次新建残件，无法删除告知用户。

### 3.7　备份 v5 与 v4 兼容

下列 DTO 是 UTF-8 JSON 唯一导出白名单。枚举按声明名，Source 用小写线名。`encodeDefaults=true`，显式写 null。BackupV5 与数据库版本独立。

```kotlin
@Serializable data class FavoriteV5(val key: EditionKey, val title: String, val addedAt: Long)
@Serializable data class HistoryV5(val key: EditionKey, val chapterId: String?,
    val pageIndex: Int, val normalizedOffset: Double, val mode: ReadingMode,
    val updatedAt: Long, val finished: Boolean)
@Serializable data class MarkV5(val key: EditionKey, val chapterId: String,
    val read: Boolean, val updatedAt: Long)
@Serializable data class PortablePrefs(val theme: Theme, val palette: Palette,
    val icons: Icons, val splash: Boolean, val style: ReaderLoadStyle,
    val grids: Map<Grid, GridPrefs>)
@Serializable data class BackupV5(val schemaVersion: Int = 5, val exportedAt: Long,
    val favorites: List<FavoriteV5>, val readingHistory: List<HistoryV5>,
    val readChapters: List<MarkV5>, val preferences: PortablePrefs)
data class ImportPreview(val token: String, val version: Int, val addFavorites: Int,
    val updateHistory: Int, val updateMarks: Int, val kept: Int,
    val skipped: List<String>, val preferences: PortablePrefs?)
interface BackupService {
    suspend fun export(target: Uri)
    suspend fun preview(input: Uri): ImportPreview
    suspend fun merge(token: String, applyPreferences: Boolean)
    fun discard(token: String)
}
```

- 明文文件，导出前提醒。只含收藏、历史、章节标记和白名单外观布局。严禁锁及其开关、胁迫、生物、密钥、Cookie、账号、代理、分流、令牌、剪贴板、隐私、图标伪装、设备路径、下载、缓存或排除规则随文件迁移。禁直接序列化实体、完整 Settings 或应用目录。
- SAF 打开后限流读取，首期限 5 MiB，导出同限，超限明确失败。先校验根对象与显式 schemaVersion=4/5，再分派严格 DTO。检查字段类型、枚举、来源、非空键、时间、有限 offset、页/章边界、网格范围和重复键。结构损坏拒绝整份，合法但本地无法定位的条目单列跳过原因与数量。不可静默替成空数据。
- preview **零写入**。token 绑定本次已验证的内存快照及本地冲突基线，不重读可变 URI。取消、进程死亡或过期即作废。确认时重新核对受影响记录，变化则重做预览。Room 单事务按 EditionKey 解析本地 ID，收藏并集，历史按版本、标记按版本和章分别比较 updatedAt，严格较新才替换，平手本机优先，禁止按页数取大。重复导入幂等。偏好由用户勾选同意后再独立 DataStore.edit；失败明确报告业务已合并、偏好未应用，可重新导入，不能承诺跨存储原子性。

**原型 v4 适配**（按脱敏 A 探索版 `portablePrefs / validateBackup / persistReaderProgress`）

| 输入 | 转换 |
|---|---|
| `schemaVersion:4`，exportedAt 为 ISO 字符串；favorites 为 `{source,remoteId,title,user,isDeleted?}[]` | 忽略 user，导入当前本地书架，预览提示不迁移账号；已删除跳过，不删除本地收藏。保留 `jm_…`、`pica_…`、`eh_…` 原型 ID，用同一 Mock 别名表归一化，addedAt 取导出时间 |
| readingHistory 为 `{[vid]:{vid,source?,remoteId?,page,totalPages?,offset,mode,updatedAt?,finished?}}` | 内外 vid 一致。优先用完整源键，缺失才查 legacy-v4 的 vid 对照，冲突拒绝。page 是从 1 起的整书页，按真实页表前缀和定位，单流用 page−1；未知边界跳过并说明。webtoon/mangaRtl/mangaLtr 对应 WEBTOON/MANGA_RTL/MANGA_LTR。缺时间记 0，缺 finished 记 false |
| `readChapters?[vid][零基序号]="read"或"unread"` | 用历史中已验证的 vid 对照或版本化 Mock 对照表找到源键，再按旧目录序号对照稳定 chapterId。无时间按 0，只补缺。无法可靠对应不猜测 |
| preferences | 浅色/深色/跟随系统、五色、三图标、splash、motion 按 §5.5 与动效表按顺序映射。旧「漫瓣翻书」→ BOOK，「三色跃点」→ RANDOM，缺 palette/iconStyle 取墨蓝/磨砂浮雕。columns、limits 的 explore/all/downloaded/recent/search 对应五网格。blocks、filterSearch 不激活不写入，预览明示忽略 |

## 4　存储契约

### 4.1　Room `manban.db`，version 1

每行一个 Entity，类名按表名转 PascalCase 加 Entity。I=INTEGER/Long，计数、序号为 Int，布尔为 0/1；T=TEXT，R=REAL。? 才可空。P 主键，U 唯一索引，X 普通索引，未列即无额外索引。`e` 代表 `edition.id`，`w` 代表 `work.id`；箭头为外键，除特别注明均 ON DELETE CASCADE。启用外键、导出 schema，不使用破坏性迁移。

| 表与列 | P / U | X 与关系 |
|---|---|---|
| work(id I, title T, author T?, edited I) | P id 自增 | X(title) |
| edition(id I, source T, remoteId T, title T, cover T?, synopsis T?) | P id 自增，U(source,remoteId) | 由 link 反查 Work |
| work_edition_link(workId I, editionId I, manual I) | P editionId | X(workId)，workId→w，editionId→e |
| chapter(editionId I, chapterId T, ordinal I, title T, pageCount I?) | P(editionId,chapterId)，U(editionId,ordinal) | editionId→e |
| page_ref(editionId I, chapterKey T, pageIndex I, locator T, width I?, height I?, revision T) | P(editionId,chapterKey,pageIndex) | editionId→e；chapterKey 见下 |
| reading_progress(editionId I, chapterId T?, pageIndex I, normalizedOffset R, mode T, updatedAt I, finished I) | P editionId | X(updatedAt)，editionId→e，章为软引用，目录过期仍保留锚点 |
| chapter_mark(editionId I, chapterId T, read I, updatedAt I) | P(editionId,chapterId) | editionId→e，章软引用 |
| favorite(editionId I, addedAt I) | P editionId | X(addedAt)，editionId→e |
| tag(id I, source T, nsKey T, rawName T, displayName T, fetchedAt I) | P id 自增，U(source,nsKey,rawName) | X(source,displayName) |
| edition_tag(editionId I, tagId I) | P(editionId,tagId) | X(tagId)，editionId→e，tagId→tag.id |
| category(id I, source T, kind T, remoteId T, name T, fetchedAt I) | P id 自增，U(source,kind,remoteId) | category.remoteId 对应 CategoryRef.id |
| edition_category(editionId I, categoryId I) | P(editionId,categoryId) | X(categoryId)，editionId→e，categoryId→category.id |
| exclude_rule(id I, sourceKey T, nsKey T, rawName T, enabled I) | P id 自增，U(sourceKey,nsKey,rawName) | X(enabled,sourceKey)，独立于缓存 |
| search_recent(query T, usedAt I) | P query | X(usedAt)，只存主动提交的非敏感查询 |
| download_task(id T, editionId I, generation I, status T, done I, total I?, error T?, updatedAt I) | P id，U(editionId) | X(status,updatedAt)，editionId→e RESTRICT |
| download_page(editionId I, chapterKey T, pageIndex I, taskId T, ordinal I, relativePath T, bytes I, digest T) | P(editionId,chapterKey,pageIndex)，U(taskId,ordinal)，U(relativePath) | editionId→e RESTRICT，taskId 是文件批次，非队列外键 |
| offline(editionId I, taskId T, pageCount I, completedAt I) | P editionId，U(taskId) | X(completedAt)，editionId→e RESTRICT；清队列不级联 |
| comment(id I, editionId I, body T, createdAt I) | P id 自增 | X(editionId)，X(createdAt)，editionId→e，限本地「我的评论」 |

空字符串只用作 chapterKey 的无章节、nsKey 的无命名空间、sourceKey 的全源哨兵，边界禁止空真实键，防 SQLite 可空唯一键重复。page_ref 是可失效缓存；更新清单先验证章归属及源一致性，再按版本事务替换，禁止 REPLACE 父行引发级联。download_page 按离线批次独立保存页序，路径只允许私有根下相对路径。历史取 reading_progress 按时间倒序，书架清历史同事务清对应 chapter_mark。书架各分区以 editionId 作稳定次排序。目录丢失的进度提示重定位，不擅自覆盖。

### 4.2　Preferences DataStore `settings.preferences_pb`

```kotlin
@Serializable enum class Theme { LIGHT, DARK, SYSTEM }
@Serializable enum class Palette { INK, ROSE, PINE, AMBER, WISTERIA }
@Serializable enum class Icons { FROST, TRI_COLOR, BASALT }
@Serializable enum class Grid { EXPLORE, FAVORITES, DOWNLOADED, HISTORY, SEARCH }
@Serializable data class GridPrefs(val columns: Int, val limit: Int)
data class Settings(val portable: PortablePrefs, val reader: ReaderPrefs,
    val lightFrost: Boolean, val clipboard: Boolean, val grouped: Boolean,
    val sources: Map<Source, SourcePrefs>, val realm: Realm, val privacy: Privacy,
    val disguise: Disguise)
```

单例，枚举按 name 存 String，键中 g 为 Grid 小写，s 为 jm/pica/eh。下表花括号逐项展开，B=Boolean，I=Int，F=Float，S=String。只对首次缺省键使用默认值。损坏报错，隐私未知按最严保护。ReaderPrefs.style 与 PortablePrefs.style 同读一个键，disguise 由伪装管理器独占写入。

| 键 | 类型和初值 / 范围 |
|---|---|
| `ui.{theme,palette,icons}`，`ui.{splash,light_frost}` | S LIGHT / INK / FROST，B false / false |
| `grid.<g>.columns`，`grid.<g>.limit` | I 0 自动或 1–6；I 首页和搜索 40，其他 24，可选 12/24/36/40 |
| `reader.{mode,style}`，`reader.dim`，`reader.{oled,keep_on,volume_keys}` | S WEBTOON / LEVEL_BARS，F 0，B 均 false |
| `search.clipboard`，`shelf.grouped` | B false / false |
| `source.<s>.{included,original}`，`source.<s>.{api_route,image_route,quality}` | B true / false，S AUTO / AUTO / HIGH，仅展示源支持项，至少一个 included |
| `source.<s>.parallel`，`source.eh.realm` | I 4/4/1，EH 固定 1；S STANDARD |
| `source.<s>.proxy.{mode,host,port}` | S SYSTEM/HTTP/DIRECT，默认 SYSTEM；S host 与 I port 仅 HTTP 一起写入，切走删除 |
| `privacy.{prevent_screenshots,hide_recents}`，`launcher.desired` | B true / true，S DEFAULT |

### 4.3　独立锁仓

[Android Keystore](https://developer.android.com/privacy-and-security/keystore) 中 `manban.lock.wrap.v1` 为不可导出 AES-256 GCM 密钥，`manban.lock.bio.v1` 独立、每次强生物认证授权。`noBackupFilesDir/lock.v1` 用 AtomicFile 写入，独立于 Room、DataStore 和缓存。每次写入新随机 12 B IV，128 bit GCM tag，AAD 绑定包名与版本。禁止 Auto Backup 与设备迁移恢复这些本地状态，Manifest `allowBackup=false` 并为旧版 fullBackupContent 与 31+ dataExtractionRules 显式排除私有数据，参照 [系统备份边界](https://developer.android.com/guide/topics/data/autobackup)。

| 区域 | 精确字段 |
|---|---|
| 外层 | magic=MBLK，version=1，iv[12]，ciphertextAndTag，长度及版本严格校验 |
| 密文 | enabled:Boolean，method:PIN/PATTERN?，primary:Verifier?，duress:Verifier?，biometric:Boolean，bioIv:Bytes?，bioCiphertext:Bytes?，failures:Int，retryAtMs:Long |
| Verifier | kdf=PBKDF2WithHmacSHA256，iterations=600000，salt[16]，hash[32]，各凭证独立 SecureRandom 盐；[迭代依据](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html) |
| 生物认证 | 启用时生成受认证密钥保护的校验串，解锁时仅接受当前 prompt 返回的 Cipher 成功解密并验证该串；关闭删除该密钥与字段 |

PIN 为 4–8 个 ASCII 数字，保留前导零；图案按九宫格行优先 0–8 序列，跨过未选中点自动补入，4–9 个不同点。KDF 离开主线程，主与胁迫都计算后恒时比较。连续五次错误起等待 30 秒，后续翻倍至 5 分钟，成功清计数，持久化失败保持关门。节流与迭代为首期参数，真机校准。

先检查文件、Keystore alias 与已有安装数据，再初始化业务库。仅文件、密钥与既有安装痕迹均不存在时允许生成首个加密 disabled 记录。关闭锁保留可验封套。已存在安装的缺文件、缺主密钥、解密失败、非对象、字段矛盾、未知版本都进入 Recovery，禁止自动重建覆盖。enabled=true 必有 method 和 primary，关闭时清凭证及生物字段。设置写入验证成功后才发布状态，敏感值不进崩溃报告。应用锁保护入口，业务库本身未做整库加密。

## 5　Screen ↔ ViewModel

### 5.1　宿主、路由和公共状态

```kotlin
interface Screen<S, I> {
    val state: StateFlow<S>
    fun dispatch(intent: I)
}
enum class Tab { EXPLORE, BOOKSHELF, MINE }
enum class Shelf { FAVORITES, HISTORY, DOWNLOADED }
sealed interface Route {
    data class Home(val tab: Tab) : Route
    data object Search : Route
    data class Detail(val editionId: Long) : Route
    data class Reader(val editionId: Long, val from: ReadingAnchor?) : Route
    data object Settings : Route
    data object Comments : Route
    data object About : Route
}
data class Navigation(val id: Long, val route: Route)
data class Problem(val message: String, val retryable: Boolean, val source: Source? = null)
data class ShellState(val gate: Gate, val tab: Tab, val reselect: Long,
    val navigation: Navigation?, val settings: Settings?, val error: Problem?)
sealed interface ShellIntent {
    data class Select(val tab: Tab) : ShellIntent
    data class Go(val route: Route) : ShellIntent
    data class Navigated(val id: Long) : ShellIntent
    class Verify(val secret: CharArray) : ShellIntent
    data object Biometric : ShellIntent
    data object Tap : ShellIntent
    data class HoldTitle(val durationMs: Long) : ShellIntent
    data object Recover : ShellIntent
    data object ConfirmRecovery : ShellIntent
}
interface AppHost {
    val shell: Screen<ShellState, ShellIntent>
    fun explore(): Screen<ExploreState, ExploreIntent>
    fun bookshelf(): Screen<BookshelfState, BookshelfIntent>
    fun mine(): Screen<MineState, MineIntent>
    fun search(owner: ViewModelStoreOwner): Screen<SearchState, SearchIntent>
    fun detail(owner: ViewModelStoreOwner, id: Long): Screen<DetailState, DetailIntent>
    fun reader(owner: ViewModelStoreOwner, route: Route.Reader): Screen<ReaderState, ReaderIntent>
    fun images(key: ChannelKey): ImageLoader
    fun bindVolume(dialogOpen: Boolean, turn: ((Turn) -> Unit)?)
}
```

MainActivity 每次重建提供当前宿主，VM 经 ViewModelProvider 从对应 owner 获取，禁止 VM 持 Activity。shell 和三 Tab 为 Activity 作用域，二级页用 NavBackStackEntry。生物提示、恢复系统验证由宿主处理相应 intent，回调关联门禁代次。各具体 VM 实现表中同名 `Screen<S,I>`，例 `ExploreViewModel : ViewModel(), Screen<ExploreState, ExploreIntent>`。Compose Route 层 `collectAsStateWithLifecycle()`，Screen 函数只接 state、onIntent 与必要的导航/图片回调。所有 I/O 异步，状态单向不可变，空、首次加载、保留旧数据刷新、局部失败分开显示。

点击卡片发 ShellIntent.Go，VM 解析直达结果也通过同一 shell 导航队列。仅 Open 暴露队首 Navigation，NavHost 成功后回 Navigated(id)，对应深链才 acknowledge；退栈由 NavHost 处理，关门不响应 Go。Reader.from 非空表示以此锚点创建映射预览。前端在 Reader 的 DisposableEffect 注册 bindVolume，离开传 null，弹窗同步更新，宿主补全其他 VolumeState 字段。SAF launchers 按事件直接启动，不由重放的 state 反复启动；回调绑定原 editionId 或备份动作，取消不 dispatch。

```kotlin
data class Card(val work: Work, val edition: Edition, val progress: Progress?,
                val favorite: Boolean, val offline: Boolean)
sealed interface Pager {
    data class Indexed(val page: Int, val total: Int) : Pager
    data class Cursor(val canPrev: Boolean, val canNext: Boolean) : Pager
}
sealed interface PageAction {
    data object Prev : PageAction
    data object Next : PageAction
    data class Jump(val page: Int) : PageAction
}
data class Feed(val cards: List<Card>, val pager: Pager?, val loading: Boolean,
    val isRefreshing: Boolean, val failures: List<Problem>, val scrollTopId: Long)
sealed interface FeedAction {
    data class Page(val action: PageAction) : FeedAction
    data class Columns(val effective: Int) : FeedAction
    data class Retry(val source: Source?) : FeedAction
    data object Refresh : FeedAction
}
```

**滚动和刷新**　根 Home 用 SaveableStateHolder 以 Tab 为键保留三个独立 `rememberLazyGridState()`，我的用单列。每个 Tab 的已消费 scrollTopId 与 reselect 一同保存，首次恢复不当作新指令。切 Tab 不重取、不闪骨架、不回顶。重复点击当前底栏只让当前列表 animateScrollToItem(0)。切源、分类或分区重置其查询，成功翻页才递增 scrollTopId；同 Tab 重开书架若筛选实际变化须即时重绘。顶层底栏滚动时始终完整常驻。

探索、书架各用 `PullToRefreshBox(isRefreshing=feed.isRefreshing, onRefresh=…)`（局部 opt-in），仅在列表顶端受理阻尼手势，来源浮条拖拽、弹层、批选拖动不参与。请求由 VM 去重并保留 cards，成功、失败均结束本代刷新；切源、分类、分区、翻页立即取消并清刷新标记，旧 finally 不得覆盖新代。刷新不主动归顶。首次空加载才显示整页骨架。

**分页组件**　自动列数按可用宽度 `max(1,floor((可用宽度dp+10)/104))`，历史自动为单列，左右各留 16dp。前端回传 effective，VM 取 `max(1,limit/cols) * cols`（整除），例 40/3 → 39，分组标题另占整行。探索、书架置列表底端，搜索吸底渐隐，16dp 圆角、等网格宽、中间微进度页码，四位紧凑。Indexed 才能点数字直达，转换全角、去空白与中英文逗号，拒绝空或非数字，超长数按上限饱和，实时预览并夹到 [1,total]。≤12 页仅首末，13–100 加 ±5，101–500 加 ±10，>500 加 ±50。边界显示实际可移动数，无法移动禁用。关闭恢复焦点，禁用 1..N 枚举。Cursor 仅上/下，VM 拒绝 Jump。

### 5.2　探索与搜索

```kotlin
data class ExploreState(val feed: Feed, val source: Source?, val categories: List<CategoryRef>,
                        val selected: CategoryRef?)
sealed interface ExploreIntent {
    data class Browse(val action: FeedAction) : ExploreIntent
    data class Switch(val source: Source?) : ExploreIntent
    data class Category(val value: CategoryRef?) : ExploreIntent
}
data class SearchState(val feed: Feed, val draft: String, val filter: SearchFilter,
    val tags: List<TagRef>, val categories: List<CategoryRef>, val sorts: List<String>,
    val recent: List<String>, val direct: List<EditionKey>, val pending: Set<Source>)
sealed interface SearchIntent {
    data class Edit(val text: String) : SearchIntent
    data class Submit(val text: String) : SearchIntent
    data class Clipboard(val text: String) : SearchIntent
    data class Apply(val filter: SearchFilter) : SearchIntent
    data class Suggest(val prefix: String) : SearchIntent
    data class Direct(val key: EditionKey) : SearchIntent
    data class Browse(val action: FeedAction) : SearchIntent
    data object ClearRecent : SearchIntent
}
```

探索 source=null 为全部，关闭聚合的源仍可单独浏览。下滑收合分类，紧凑栏保留搜索与分类快捷入口，展开还原。禁止续读轮播与 E 站首页续读卡。搜索提交后按 §3.2 流式更新 pending/失败项；筛选抽屉用来源、动态分类与标签，最近搜索可清。剪贴板只在开关允许且解锁前台时由用户触发，解析 JM 番号、哔咔 ID、E 站画廊及对应 URL。歧义展示候选，用户选定后解析到本地 Edition 再进入详情。剪贴板原文、含令牌 URL 不记历史。

### 5.3　详情与阅读器

```kotlin
data class VersionRow(val edition: Edition, val actual: Progress?, val mapped: SourceMappingResult?)
data class DetailState(val card: Card?, val versions: List<VersionRow>, val tags: List<TagRef>,
    val chapters: List<Chapter>, val marks: Map<String, Boolean>, val task: DownloadTask?,
    val loading: Boolean, val exporting: Boolean, val error: Problem?)
sealed interface DetailIntent {
    data class Select(val editionId: Long) : DetailIntent
    data class Favorite(val value: Boolean) : DetailIntent
    data class Mark(val chapterId: String, val read: Boolean) : DetailIntent
    data class Read(val chapterId: String?, val preview: Boolean) : DetailIntent
    data object Download : DetailIntent
    data class Export(val editionId: Long, val target: Uri) : DetailIntent
    data object Retry : DetailIntent
}
data class Region(val page: PageRef, val bounds: Rect, val scale: Float)
data class ReaderState(val anchor: ReadingAnchor?, val channel: ChannelKey?, val chapters: List<Chapter>,
    val pages: List<PageRef>, val tiles: List<Tile>, val versions: List<VersionRow>,
    val mapping: SourceMappingResult?, val prefs: ReaderPrefs, val loading: Boolean,
    val loadId: Long, val error: Problem?)
sealed interface ReaderIntent {
    data class Visible(val regions: List<Region>) : ReaderIntent
    data class Settled(val at: ReadingAnchor, val userMoved: Boolean) : ReaderIntent
    data class Step(val turn: Turn) : ReaderIntent
    data class Jump(val at: ReadingAnchor) : ReaderIntent
    data class Switch(val editionId: Long, val preview: Boolean) : ReaderIntent
    data class Preferences(val value: ReaderPrefs) : ReaderIntent
    data object Retry : ReaderIntent
    data object Exit : ReaderIntent
}
```

详情首屏前置简介与动态标签，不加重复源标、副标题、跨站找源行。切换只读目录与 actual/mapped，Read 绑定选中的版本，显式选章优先定位该章。下载按钮由同一 Room 流驱动，无任务「↓ 离线缓存」，运行「⏳ X%」，暂停「⏸ 已暂停 · X%」点按继续，offline 优先「📦 导出 CBZ」，失败重试，清理中禁用。导出中锁定目标，不能因切版导出另一份。

Reader 的 channel 随当前版本切换，普通页以 PageRef 为 Coil 自定义 model，由对应 loader 解析，禁止把 locator 当外部 URL。Region.bounds 是原图坐标的不可变快照，VM 计算分片。Visible 只驱动资源调度。拖动刻度只更新局部预览，Jump/Step 成功定位后才发 Settled；userMoved 仅来自手势、音量或明确用户跳转，程序 restore 为 false。VM 校验当前代次、版本及实际位移后按 §3.1 落库。loadId 标记一次加载，绑定随机动效。Exit 或 onCleared 释放资源。

### 5.4　书架

```kotlin
data class ClearPlan(val token: String, val shelf: Shelf, val source: Source?,
                     val editionIds: Set<Long>)
data class BookshelfState(val feed: Feed, val shelf: Shelf, val source: Source?,
    val grouped: Boolean, val selected: Set<Long>, val confirm: ClearPlan?,
    val queue: List<DownloadTask>, val managing: Boolean)
sealed interface BookshelfIntent {
    data class Scope(val shelf: Shelf, val source: Source?) : BookshelfIntent
    data class Browse(val action: FeedAction) : BookshelfIntent
    data class Group(val enabled: Boolean) : BookshelfIntent
    data class Select(val ids: Set<Long>) : BookshelfIntent
    data class RequestClear(val selectionOnly: Boolean) : BookshelfIntent
    data class Confirm(val token: String) : BookshelfIntent
    data object CancelClear : BookshelfIntent
    data class Manage(val open: Boolean) : BookshelfIntent
    data class Pause(val taskId: String) : BookshelfIntent
    data class Resume(val taskId: String) : BookshelfIntent
    data object PauseAll : BookshelfIntent
    data object ResumeAll : BookshelfIntent
    data object ClearCompleted : BookshelfIntent
}
```

收藏、历史观看、已下载均支持全部/分源、按源分组、封面左上源标。收藏无续读卡。批选只操作明确 ID，全清针对当前筛选全量，不限当前页。第一次生成冻结的 ClearPlan，弹窗展示分区、源、数量；确认须再次比对范围、选择与数据版本，变更则令牌作废，重新确认。按分区分别删收藏、历史与章标、离线内容。已下载右上进度环与管理共用入口，队列暂停/继续/清完成记录遵循 §3.6。

### 5.5　我的、设置与视觉交付

```kotlin
data class Comment(val id: Long, val editionId: Long, val body: String, val createdAt: Long)
data class MineState(val settings: Settings?, val lock: LockInfo?, val comments: List<Comment>,
    val preview: ImportPreview?, val cacheBytes: Long?, val busy: Boolean,
    val message: String?, val error: Problem?)
sealed interface MineIntent {
    data class Appearance(val theme: Theme, val palette: Palette, val icons: Icons,
                          val splash: Boolean, val lightFrost: Boolean) : MineIntent
    data class Layout(val grid: Grid, val prefs: GridPrefs) : MineIntent
    data class Reading(val prefs: ReaderPrefs) : MineIntent
    data class Clipboard(val enabled: Boolean) : MineIntent
    data class Network(val source: Source, val prefs: SourcePrefs) : MineIntent
    data class EhRealm(val value: Realm) : MineIntent
    data class Protect(val value: Privacy) : MineIntent
    class ConfigureLock(val change: LockChange) : MineIntent
    data class Icon(val value: Disguise) : MineIntent
    data class Export(val target: Uri) : MineIntent
    data class Preview(val input: Uri) : MineIntent
    data class Merge(val token: String, val prefs: Boolean) : MineIntent
    data object Discard : MineIntent
    data object ClearCache : MineIntent
    data object DismissMessage : MineIntent
}
```

首页「内容与记录」只列我的评论，「系统与关于」列设置、关于与致谢。设置按外观与布局、阅读与交互、分源与网络、隐私与安全、数据与存储五组组织。禁止标签排除入口、其他伪装及真实登录同步承诺。配置验证成功才发布，业务清缓存不触及锁、备份、下载。全局偏好与阅读器即时设置共用同一数据流。

| DesignSystem 令牌 | 值 |
|---|---|
| 浅色背景 / 卡片 / 主字 / 次字 | #f3f5f9 / rgba(255,255,255,0.86) / #0f172a / #475569 |
| 深色背景 / 卡片 / 主字 / 次字 | #0b0f19 / rgba(24,30,44,0.88) / #f8fafc / #94a3b8 |
| 品牌 | JM #f97316，哔咔 #ec4899，EH #10b981，Ex #047857 |
| 强调色，按 Palette 顺序 | 墨蓝 #475acf，蔷薇 #d33a75，松绿 #087d69，琥珀 #b95617，紫藤 #8050bd |
| 图标，按 Icons 顺序 | 磨砂浮雕、磨砂浮雕三原色、深岩灰极简，24×24 圆角方框。与桌面 alias 分离 |
| 阅读与性能 | OLED 阅读背景 #000000；轻磨砂减弱模糊。target 35 布局处理系统栏、刘海与 IME insets，避免遮住分页及底控 |

## 6　Phase 1 四批施工与验收

以下从 `android/` 执行。命令用 Wrapper 的 POSIX 写法，Windows PowerShell 将 `./gradlew` 换为 `.\gradlew.bat`。先设置上述 JAVA_HOME、local.properties；首次引导可在空工程使用缓存 8.9 的 `gradle wrapper --gradle-version 8.11.1 --distribution-type bin`，再用新 Wrapper 重生成脚本与 jar，配置官方校验值。批次四先启动 API 35 模拟器并确保 adb 仅连接目标设备。以下为 M2 施工验收项，本次 M1 不执行 Android 构建。

### 批次一　冻结编译面

**Codex** 建 Gradle 根、app 脚本、最小 Manifest、platform.xml、contract 全包与分页/锚点小测试。**主控** 同时交付两套 launcher 资源、ui_strings.xml 和 AppRoot 入口。此批不连接真实启动 Activity，先保证纯接口可编译。缺失版本、插件、AAR 元数据或 JVM target 冲突必须在此消除。

```sh
./gradlew --version
./gradlew :app:checkDebugAarMetadata :app:compileDebugKotlin :app:testDebugUnitTest
```

### 批次二　后端纵向跑通，前端并行接状态

**Codex** 实现 domain、data、assets/mock、schemas、engine、security、presentation、di 和 test。**主控** 依 §5 开发 designsystem、各 screen 与导航，可用预览状态独立编译。验收要求覆盖双模分页与旧请求取消、不等章长及预览零写入、损坏门禁与胁迫、清空后迟到写、v4 导入和 v5 白名单/较新合并。Room 产出 1.json 并入库。

```sh
./gradlew :app:kspDebugKotlin :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

### 批次三　系统接线与完整 UI

**Codex** 完成 ManbanApp、MainActivity、Manifest 入口与双 alias、res/xml、AppHost 绑定和设备测试。**主控** 接 AppRoot、导航、七组页面、SAF、Canvas、ui 设备测试。检查断网三源首屏，3 Tab 切回位置、下拉切源取消、E 站无数字跳页、详情与队列联动、阅读器无底角条。确认 UI 无实现层导入。

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
git grep -nE '^import com\.manbansanhe\.app\.(data|di|domain|engine|presentation|security)\.' -- app/src/main/kotlin/com/manbansanhe/app/ui/
```

最后一条在已跟踪的 UI 源码上预期无匹配（退出码 1）。未跟踪文件先纳入检查范围，不能把空目录当通过。

### 批次四　APK 验收

**主控** 执行联调和最终构建，**Codex** 按 §2 复核实际变更与安全、进度、下载边界，只修验收缺陷。交付 `app/build/outputs/apk/debug/app-debug.apk`。

```sh
./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest :app:assembleDebug
./gradlew :app:installDebug
```

设备用例至少验证 Room 重开后状态、冷启动/后台深链无内容闪现、坏锁与生物取消不放行、木鱼长按退锁、切图标重启、快跳丢弃旧瓦片、暂停重启、删除不复活。手动从 SAF 导出可解压且顺序正确的 CBZ，验证取消、拒绝或写失败不报成功；预览 v4、导出 v5 再重复导入，核对隐私字段缺席与较新进度保留。M3 另在真机验证 120 Hz、长图峰值与纹理、音量键无系统条、厂商快照、桌面切换、生物及 KDF 延迟；模拟器结果不能替代真机结论。
