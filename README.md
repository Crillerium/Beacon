# 信标

> 给每样东西，留一个最后出现的坐标。

“信标”是一个本地优先的 Android 水印相机 MVP。每件物品只保存一张当前照片，用于记录它最后一次出现的时间与地点；应用不提供相册、照片历史、账号或云同步。

当前版本：`0.1.0`（versionCode `1`），开发包名：`com.example.beacon`。

## 已实现范围

- 首页、空状态、物品卡片，以及添加物品底部面板。
- 物品类型：自行车、汽车、耳机、行李、钥匙和自定义。
- 添加物品时只填写名称和类型；地点备注统一在拍照后的确认页填写。
- CameraX 后置相机、点击对焦、双指缩放、闪光灯、前后摄像头切换和快门触觉反馈。
- 拍摄时冻结时间、坐标、定位精度和用户时区；地址解析失败、无定位或离线时仍可保存。
- 与最终文件使用同一渲染流程的时间、地点水印；可编辑手动地点备注，并可在设置中隐藏水印坐标。
- 首页只显示每件物品的当前照片和最新记录。
- 再次拍照成功后替换旧照片，并提供 5 秒撤销；撤销窗口结束后删除旧照片。
- 保存失败时保留原记录和原照片；连续保存有防重复提交保护。
- 物品详情、精确时间和相对时间、地点显示优先级、定位精度、地图跳转、分享、改名和删除。
- 系统 `geo:` Intent 地图跳转，不接入地图 SDK。
- 通过 FileProvider 分享缓存目录中的临时 JPEG 副本，并移除复制品的 EXIF GPS 数据。
- 启动时清理未完成拍摄、过期撤销文件、孤立照片和分享导出文件。
- 明暗应用主题、固定暖白亮色相机主题、横屏/宽屏布局、系统栏安全区域、长文本换行、大字体和基础无障碍语义。
- 应用界面仅使用简体中文。

“撤销”只适用于更新已有物品。首次创建没有旧记录可恢复，因此不会显示撤销操作。

## 技术栈与版本

构建环境使用 JDK 17 和 Android SDK 37。

| 项目 | 版本 |
| --- | --- |
| Gradle Wrapper | 9.5.0 |
| Android Gradle Plugin | 9.3.1 |
| Kotlin | 2.3.20 |
| KSP | 2.3.12 |
| Compose BOM | 2026.03.01 |
| Material 3 | 1.4.0 |
| CameraX | 1.5.0 |
| Room | 2.8.5 |
| DataStore Preferences | 1.1.1 |
| Coil Compose | 3.3.0 |
| Kotlin Coroutines | 1.9.0 |
| Navigation Compose | 2.7.7 |
| Activity Compose | 1.13.0 |
| Core KTX | 1.18.0 |
| Lifecycle | 2.10.0 |
| AndroidX ExifInterface | 1.4.1 |
| minSdk | 26 |
| compileSdk / targetSdk | 37 |

主要依赖版本锁定在 [`app/build.gradle.kts`](app/build.gradle.kts)，Gradle 与插件版本分别位于 [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties) 和 [`build.gradle.kts`](build.gradle.kts)。

### Material 3 Expressive 已知偏差

产品规格要求以 `MaterialExpressiveTheme` 作为唯一根主题。Material 3 `1.4.0` 的 `material3-android` 产物虽然包含相关 JVM 字节码，但 `MaterialExpressiveTheme`、`ExperimentalMaterial3ExpressiveApi` 与 `MotionScheme` 在 Kotlin 元数据中仍被标记为 `internal`，应用代码直接引用时无法通过编译。因此当前实现使用稳定的 `MaterialTheme`，统一配置品牌语义色、排版、形状和间距令牌，并在相机页使用固定暖白亮色主题。

品牌色、状态反馈和局部动效按 Expressive 的克制方向实现，但根主题直接调用 `MaterialExpressiveTheme` 的规格项尚未满足。后续 Material 3 公开稳定这些 API 后，应在同一依赖发布通道内迁移并重新完成编译、Lint 和真机验证。

## 构建与运行

在 Windows PowerShell 中，从仓库根目录执行：

```powershell
.\gradlew.bat test
.\gradlew.bat lint
.\gradlew.bat assembleDebug
```

Debug APK 输出路径：

```text
app\build\outputs\apk\debug\app-debug.apk
```

连接已启用 USB 调试的 Android 设备后，可使用 ADB 安装并启动：

```powershell
adb install -r "app\build\outputs\apk\debug\app-debug.apk"
adb shell am start -n "com.example.beacon/.MainActivity"
```

也可以直接用 Android Studio 打开仓库根目录，选择 `app` 运行配置后安装到 API 26 及以上的设备。首次创建或更新照片前需要授予相机权限；拒绝定位权限时仍可拍照保存，但会记录为“未记录地点”。

发布前必须把 `com.example.beacon`、应用签名和相关品牌信息替换为正式值。当前 Debug APK 使用开发签名，不应直接用于上架发布。

## 数据与隐私边界

- Room 只保存物品当前记录和当前照片文件名，不创建照片版本表，也不保存照片历史。
- 照片保存在应用内部私有目录，不写入系统相册；Coil 仅生成界面缩略图缓存。
- 应用只申请相机、精确位置和大致位置权限，不申请媒体库、后台位置、通讯录或账号相关权限。
- 不包含账号、广告、分析 SDK、遥测、上传接口或云服务。
- Manifest 设置 `android:allowBackup="false"`，备份规则同时排除应用文件、数据库、SharedPreferences、外部数据域及换机迁移。
- 分享文件仅生成在应用缓存目录，通过不可导出的 FileProvider 授权给用户选择的目标应用；JPEG 重新编码会移除源文件的 EXIF，并额外清除 GPS 字段。
- 地图打开交给系统或用户选择的地图应用；信标本身不内置地图 SDK。
- 卸载应用会删除本机数据库和照片。MVP 不支持恢复或跨设备迁移。

坐标显示设置保存在 DataStore。关闭坐标水印只影响新生成的水印，不会删除已经记录的定位数据。

## 已执行验证

验证日期：2026-11-28。

- `.\gradlew.bat test`：通过，23 个 JVM 单元测试全部成功。
  - `BeaconRepositoryTest`：10
  - `LocationPresentationTest`：4
  - `MapLocationUriTest`：2
  - `RelativeTimeFormatterTest`：4
  - `WatermarkContentTest`：3
- `.\gradlew.bat lint`：通过，`0 errors, 5 warnings`。
- `.\gradlew.bat assembleDebug`：通过。
- Debug APK：23,142,317 字节，构建时间 `2026-10-29 23:25:46 +08:00`。
- Debug APK SHA-256：`4BCB866286EBD62E0FE2B16E25591B73E0BFBE493639C322344B8B2E2156AB04`。

Lint 的 5 条警告均为非阻断项：4 条依赖更新提示（Gradle、Coil、Coroutines），以及 `mipmap-anydpi-v26` 的冗余目录提示。后者不能直接合并：当前 AAPT 资源解析需要保留 `mipmap-anydpi` 与 `mipmap-anydpi-v26` 两套启动图标资源。

单元测试报告位于 [`app/build/reports/tests/testDebugUnitTest/index.html`](app/build/reports/tests/testDebugUnitTest/index.html)，Lint 报告位于 [`app/build/reports/lint-results-debug.txt`](app/build/reports/lint-results-debug.txt)。

### 设备验收状态

已在 Android 17（API 37，x86_64）模拟器 `emulator-5554` 上安装本次 Debug APK，并实际完成：

- 设置页“隐私与数据”内容纵向排列，标题、说明和分隔线无重叠。
- 添加物品面板只提供名称和类型，不再在拍照前要求填写地点备注。
- 添加物品面板默认直接完整展开，首屏同时显示“去拍第一张照片”和“取消”。
- 进入相机后正常显示 CameraX 预览，未再出现相机初始化错误；定位就绪后可拍照。
- 拍照确认页可填写地点备注；填写 `LivingRoom` 后保存，首页正确显示该备注。
- 物品详情以完整边界显示当前照片，照片底部的时间、地点和坐标水印无裁切。
- 物品详情照片卡片按图片实际宽高比自适应，照片上下不再出现多余卡片背景；横屏双栏布局下竖拍照片会按可用高度缩窄，水印保持完整。
- 首次拍照后的“确认照片”和更新照片时的“确认更新”共用比例自适应卡片，竖拍照片两侧不再出现多余背景条，水印与底部操作按钮均完整可见。
- 详情页通过标准 `geo:<纬度>,<经度>?z=18` Intent 打开已安装地图，地图中心与记录坐标一致，不再把 URI 编码后的物品名称显示为乱码地点名。

本轮按用户设备验收反馈明确调整了交互：地点备注只在拍照后的确认页录入。这与产品规格 6.2 节原有的“添加物品时可选地点备注”字段不同，后续同步规格时应以本轮交互为准。

以下仍需在真实 Android 设备上验收：相机方向、对焦、缩放、闪光灯和前后摄像头切换，触觉反馈，精确定位/大致定位差异，系统分享目标选择、地图应用跳转、撤销超时、前后台切换，以及横屏、分屏、折叠屏、大字体、刘海和系统栏图标。

## 实现假设

- 照片渲染最长边上限为 2048 px、JPEG 质量为 88，以控制本地存储和内存占用；分享副本使用质量 92 重新编码。
- 任意时刻最多保留一个撤销令牌。窗口内再次更新时，上一次撤销备用照片会被最终删除，新的更新成为当前可撤销操作。
- 撤销依赖当前进程内的临时状态。应用进程结束后，旧照片不再可恢复，并在下次启动时由清理流程删除。
- 定位使用 Android 系统 `LocationManager`，逆地理编码使用系统 `Geocoder`，不绑定 Google Play Services 或地图厂商。
- 发布包名和签名不在 MVP 范围内，发布前必须单独完成。

## 后续建议

1. 连接真机走通更新、撤销、地图跳转、分享和删除全流程，并补做横屏、大字及真实相机体验验收。
2. 增加 Compose UI 和 instrumentation 测试，覆盖无定位、保存失败、撤销超时、权限拒绝以及返回栈恢复。
3. 发布前替换包名并配置正式签名，同时评估已稳定的 Coil 和 Coroutines 新版本；Material 3 公开稳定 Expressive 根主题 API 后补齐主题偏差。

## 项目结构

```text
app/src/main/java/com/example/beacon/
├── data/        Room、仓库、撤销状态机
├── domain/      物品模型、地点显示、相对时间、水印内容
├── location/    系统定位与地址解析接口
├── photo/       私有照片文件、分享清理、水印渲染
└── ui/          Compose 导航、页面、组件和主题
```

产品规格与实施约束分别见 [`docs/beacon-product-spec.md`](docs/beacon-product-spec.md) 和 [`docs/host-codex-prompt.md`](docs/host-codex-prompt.md)。
