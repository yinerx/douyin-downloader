# 「视频下载」视觉设计系统规范（影匣 · Material You 动态取色版）

本文档定义了「视频下载」Android 应用（支持抖音与 X 视频保存至相册）的完整界面设计系统，涵盖设计理念、Material You 动态取色架构与组件角色映射、Android 12 以下静态回退方案、语义状态色调和与对比度保障、字体层级、形状与圆角、间距节奏、图标与品牌标识、核心组件规范以及动效语言。

---

## 1. 设计理念

### 1.1 结构锚点：精密编辑风骨架 + 系统壁纸动态着色
本应用定位于高频、轻量、即用即走的个人影像归档工具。视觉系统保留「影匣」的精密工业编辑风结构骨架（小中梯度建筑圆角、1dp 极细结构描边、清晰表面分层、自定义几何线性图标与等宽数字排版），同时全面拥抱 **Material You 动态取色**：

- **始终跟随系统壁纸与深浅模式**：在 Android 12（API 31）及以上设备上，应用直接读取系统 `dynamicLightColorScheme(context)` 与 `dynamicDarkColorScheme(context)`，不提供多余的主题切换开关，打开即自然融入用户的桌面壁纸与系统气质。
- **Android 12 以下优雅回退**：在 API 26 至 30 设备上，平滑回退到源自「影匣」暖纸与暗房基线的静态 Material 3 `ColorScheme`，确保低版本系统同样具备一致的对比度与精致度。
- **表面分层原则**：继续以「表面明度阶梯 + 1dp 极细描边」表达界面层级，不依赖大面积模糊阴影。浅色模式下卡片为最纯净的纸面（`surfaceContainerLowest`），画布微沉（`surfaceContainerLow`），输入凹槽再落一级（`surfaceContainer`）；深色模式下画布最沉（`surface`），卡片抬升一级（`surfaceContainerLow`），凹槽与浮层逐级抬升（`surfaceContainerHigh` / `surfaceContainerHighest`）。
- **状态色永不撞色**：在任意色相的壁纸（含纯绿、纯红、纯蓝或无彩色灰度壁纸）下，「已保存」「下载中」「失败」三种状态均通过独立语义色相锚点、轻度向壁纸主色调和以及对比度自动校验机制保持清晰可辨。

### 1.2 主题架构与可测性拆分
主题实现位于 `Theme.kt`，分为两层：

1. `DouyinSaveTheme(darkTheme = isSystemInDarkTheme(), content)`：对外保持原有函数签名，按 `Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` 选择系统动态色板或静态回退色板，随后委托给 `DouyinSaveThemeWith`。
2. `DouyinSaveThemeWith(colorScheme, darkTheme, content)`：接收任意显式 `ColorScheme` 与 `darkTheme`，通过 `deriveStudioPalette(colorScheme, darkTheme)` 纯函数派生全部 `StudioPalette` 语义令牌并注入 `LocalStudioPalette` 与 `MaterialTheme`。预览与截图测试可直接注入不同模拟壁纸的 `ColorScheme`，验证任意动态配色下的表现。

---

## 2. 色彩系统规范

### 2.1 ColorScheme 角色到组件映射表
界面层（`HomeScreen.kt`、`DownloadDialog.kt`、`VideoPickerSheet.kt`、`StudioComponents.kt`）不写死任何品牌色或表面色值，所有常规表面、描边、文字、按钮与强调色均通过 `StudioPalette` 从当前 `MaterialTheme.colorScheme` 派生：

| `StudioPalette` 语义令牌 | 浅色模式 `ColorScheme` 来源 | 深色模式 `ColorScheme` 来源 | 适用组件与界面元素 |
| --- | --- | --- | --- |
| `canvas` | `surfaceContainerLow` | `surface` | 主页 `Scaffold` 画布背景 |
| `surfaceCard` | `surfaceContainerLowest` | `surfaceContainerLow` | 输入卡、下载记录卡、弹窗主体、底部面板主体、下拉菜单背景、设置页 URL 输入盒 |
| `surfaceWell` | `surfaceContainer` | `surfaceContainerHigh` | 链接输入凹槽、剪贴板链接预览盒、更新日志滚框、设置分组底板、全选栏、平台微标签、次按钮底色 |
| `surfaceElevated` | `surfaceContainerHigh` | `surfaceContainerHighest` | 下载记录总数徽章 |
| `surfaceDisabled` | `surfaceContainerHighest` | `surfaceContainerHighest` | 禁用状态主按钮背景 |
| `inkPrimary` | `onSurface` | `onSurface` | 主标题、记录标题、输入框文本、弹窗正文、次按钮主文字 |
| `inkSecondary` | `onSurfaceVariant` | `onSurfaceVariant` | 副标题、作者与时间元信息、平台微标签文字、辅助图标、轻边框按钮文字 |
| `inkTertiary` | `onSurfaceVariant`（72% 透明度） | `onSurfaceVariant`（72% 透明度） | 输入占位提示、空态「暂无下载记录」、页脚信息、禁用按钮文字、序号角标 |
| `borderSubtle` | `outlineVariant` | `outlineVariant` | 常规卡片 1dp 描边、输入框默认边框、分隔线、次按钮边框 |
| `borderStrong` | `outline` | `outline` | 居中弹窗外框、下拉菜单外框、空态虚线框、未选复选框、底部面板拖条 |
| `actionPrimary` / `onActionPrimary` | `primary` / `onPrimary` | `primary` / `onPrimary` | 开始下载、后台下载、播放、重试、下载所选、检查更新等主操作按钮 |
| `brandAccent` / `onBrandAccent` | `primary` / `onPrimary` | `primary` / `onPrimary` | 顶部微氛围渐变、输入框聚焦边框与光标、复选框激活态、开关激活轨、剪贴板「立即下载」、更新弹窗「下载并安装」与更新进度条 |
| `brandSoft` / `onBrandSoft` | `primaryContainer` / `onPrimaryContainer` | `primaryContainer` / `onPrimaryContainer` | 输入卡「粘贴」芯片、剪贴板与更新弹窗图标徽章、新版本高亮徽章、多视频选中行微底色 |
| `brandBorder` | `primary`（30%）叠合 `primaryContainer` | `primary`（40%）叠合 `primaryContainer` | 品牌浅底芯片、图标徽章与高亮版本徽章的 1dp 边框 |
| `brandMarkContainer` | `inverseSurface` | `surfaceContainerHigh` | 应用内 `BrandMark` 哑光深色取景框底板 |
| `brandMarkRim` | `inverseOnSurface`（14%）叠合 `inverseSurface` | `outlineVariant` | 应用内 `BrandMark` 1dp 外框线 |
| `brandMarkInk` | `inverseOnSurface` | `onSurface` | 应用内 `BrandMark` 取景角标与向下捕获箭头 |
| `brandMarkTally` | `inversePrimary` | `primary` | 应用内 `BrandMark` 右上角录制指示红点（随壁纸主色发光） |
| Snackbar 令牌 | `inverseSurface` / `inverseOnSurface` / `inversePrimary` | `inverseSurface` / `inverseOnSurface` / `inversePrimary` | 删除记录后的「撤销」Snackbar |
| `scrim` | `scrim` | `scrim` | 底部面板遮罩基色（55% 透明度） |

注：多视频选择面板缩略图左下角序号角标叠加在任意视频画面之上，使用非色板用途的半透明黑底（`Color.Black.copy(alpha = 0.68f)`）与纯白字（`Color.White`）保障画面可读性。

### 2.2 Android 12+ 启动窗口动态底色（`values-v31`）
为避免 Android 12 及以上设备冷启动瞬间闪现静态回退色，资源层新增了 API 31 专属主题，窗口背景与系统强调色直接绑定系统动态色资源：

- `res/values-v31/themes.xml`（浅色）：`windowBackground` / `colorBackground` 使用 `@android:color/system_neutral1_50`，`colorAccent` 使用 `@android:color/system_accent1_600`。
- `res/values-night-v31/themes.xml`（深色）：`windowBackground` / `colorBackground` 使用 `@android:color/system_neutral1_900`，`colorAccent` 使用 `@android:color/system_accent1_200`。

### 2.3 Android 12 以下静态回退方案（API 26 至 30）
在不支持 Material You 动态取色的旧版 Android 上，`DouyinSaveTheme` 回退至由「影匣」暖纸与暗房美学推导的标准 Material 3 `ColorScheme`（`FallbackLightColorScheme` / `FallbackDarkColorScheme`），并与 `res/values/colors.xml`、`res/values-night/colors.xml`、`res/values/themes.xml`、`res/values-night/themes.xml` 保持一致：

| M3 核心角色 | 浅色回退（暖宣纸） | 深色回退（暗房台） |
| --- | --- | --- |
| `primary` / `onPrimary` | `#D94E1F` / `#FFFFFF` | `#FF8256` / `#3A1102` |
| `primaryContainer` / `onPrimaryContainer` | `#FCECE5` / `#8F2D0B` | `#4D1E0E` / `#FFD8C8` |
| `secondary` / `secondaryContainer` | `#6B5B53` / `#EBE4D9` | `#D5C4BA` / `#4A3F38` |
| `tertiary` / `tertiaryContainer` | `#1C5CC9` / `#E5EFFD` | `#7CB2FF` / `#13233D` |
| `background` / `surface` | `#F4F1EA` | `#0E0E0D` |
| `surfaceContainerLowest` | `#FFFFFF` | `#0A0A09` |
| `surfaceContainerLow` | `#F4F1EA` | `#171715` |
| `surfaceContainer` | `#ECE8DF` | `#1D1C19` |
| `surfaceContainerHigh` | `#E6E1D6` | `#23221F` |
| `surfaceContainerHighest` | `#DDD8CC` | `#2E2D29` |
| `onSurface` / `onSurfaceVariant` | `#161513` / `#635F56` | `#F2EFE9` / `#9D988E` |
| `outline` / `outlineVariant` | `#C4BDB0` / `#E3DDD1` | `#4E4B44` / `#2A2925` |
| `error` / `errorContainer` | `#C42838` / `#FCE8EA` | `#FF828E` / `#36151B` |
| `inverseSurface` / `inverseOnSurface` / `inversePrimary` | `#1E1D1A` / `#F5F2EB` / `#FF8A61` | `#EDEAE3` / `#171614` / `#D94E1F` |

### 2.4 状态色策略与对比度保证
下载记录与下载弹窗存在「已保存」「下载中」「失败」三种强语义状态。若直接将「下载中」绑定到 `primary`，在用户使用绿色或红色壁纸时会与「已保存」或「失败」撞色。为此本系统采用**三锚点固定语义色 + 轻度壁纸调和 + 数学对比度兜底**策略（实现于 `Theme.kt` 的 `deriveStatusColors`）：

1. **独立语义色相锚点（防撞色）**：
   - **已保存（`saved`）**：松墨绿锚点 `152°`。
   - **下载中（`working`）**：工作蓝锚点 `218°`。
   - **失败（`failed`）**：优先取当前 `colorScheme.error` 的色相（当其落在红区 `340°..20°` 且具备足够饱和度时），否则回退至玫瑰红锚点 `356°`。
2. **向壁纸主色轻度调和（Harmonization）**：
   - 当 `colorScheme.primary` 饱和度不低于 `0.12` 时，将每个状态色相沿色环最短弧向 `primary` 色相偏移 `25%`，且最大偏移量严格限制在 `±10°` 以内（无彩色灰度壁纸不偏移）。
   - 调和后的色相范围严格收敛在：`已保存 ∈ [142°, 162°]`、`下载中 ∈ [208°, 228°]`、`失败 ∈ [346°, 6°]`。任意两态最小色相间隔仍大于 `46°`，在任何壁纸下都能一眼区分，同时微带壁纸氛围不突兀。
   - 状态浅底（`container`）与描边（`border`）通过将调和后的色相按固定不透明度（浅色底 13% / 框 30%，深色底 18% / 框 38%）直接叠合在当前 `surfaceCard` 上生成，使徽章底色自然承接动态纸面色温。
3. **WCAG 对比度硬保障（≥ 4.5:1）**：
   - 状态前景字色与强调色（`accent`）在生成后执行迭代明度校正：持续计算前景对 `container` 与对 `surfaceCard` 的 WCAG 2.1 相对亮度对比度，直至两者同时达到至少 `5.0:1`（严格高于 AA 级 `4.5:1` 标准，浅色模式逐步压暗，深色模式逐步提亮）。
   - 借此保证状态标签文字在徽章底色上、失败原因或下载进度文案在卡片底面上、以及后台下载条内的「查看」微按钮均在所有壁纸与深浅模式下清晰易读。

---

## 3. 字体层级

正文与标题采用系统默认无衬线字体，确保中文在不同 Android 厂商系统下具备原生清晰度；技术信息与数值类字段采用系统等宽字体（`FontFamily.Monospace`）并开启 `fontFeatureSettings = "tnum"`。

| 层级名称 | 字号 / 行高 | 字重 | 字距 | 适用场景 |
| --- | --- | --- | --- | --- |
| `displaySmall` | 22sp / 28sp | Bold (700) | -0.4sp | 顶部应用名称「视频下载」 |
| `titleLarge` | 19sp / 25sp | Bold (700) | -0.25sp | 弹窗标题、底部面板主标题 |
| `titleMedium` | 15.5sp / 21sp | SemiBold (600) | -0.15sp | 输入卡标题「粘贴分享链接」、区块标题「下载记录」 |
| `titleSmall` | 14.5sp / 20sp | SemiBold (600) | 0sp | 记录卡标题、设置项主文案、视频选择项标题 |
| `bodyLarge` | 15.5sp / 23sp | Normal (400) | 0sp | 常规大号正文 |
| `bodyMedium` | 14sp / 21sp | Normal (400) | 0sp | 链接输入框文本、弹窗说明、空状态文案、菜单项 |
| `bodySmall` | 12.5sp / 18sp | Normal (400) | 0sp（`tnum`） | 副标题、作者与时间元信息、失败原因、设置项说明 |
| `labelLarge` | 14.5sp / 18sp | SemiBold (600) | 0.1sp | 主按钮与次按钮文案 |
| `labelMedium` | 12.5sp / 16sp | SemiBold (600) | 0.15sp | 粘贴/清空芯片、清空记录按钮、区块辅助标签 |
| `labelSmall` | 11.5sp / 15sp | SemiBold (600) | 0.2sp | 状态标签（已保存、失败、下载中）、平台微标签（抖音、X） |
| `StudioType.monoLabel` | 12sp / 16sp | SemiBold (600) | `tnum` | 记录总数、百分比读数、选中计数、版本号徽章 |
| `StudioType.monoCaption` | 11.5sp / 16sp | Normal (400) | `tnum` | 缩略图编号（01、02）、多视频列表序号、页脚版本信息 |
| `StudioType.monoUrl` | 12.5sp / 18sp | Normal (400) | 0sp | 剪贴板链接预览、设置页更新地址输入框 |

---

## 4. 形状与圆角规范

采用偏建筑几何感的小中梯度圆角体系，并通过统一的 1dp 描边形成清晰的嵌套比例关系（外层圆角减去内边距约等于内层圆角）。

| 令牌 | 圆角值 | 典型应用 |
| --- | --- | --- |
| `StudioRadii.xs` | `6.dp` | 平台微标签（抖音/X）、数量计数标签、版本号徽章、复选框、后台查看微按钮 |
| `StudioRadii.sm` | `8.dp` | 状态标签（已保存/失败/下载中）、输入卡粘贴/清空快捷芯片 |
| `StudioRadii.md` | `12.dp` | 链接输入凹槽、链接预览框、更新日志滚框、图标徽章、设置按钮、全选栏 |
| `StudioRadii.lg` | `14.dp` | 主按钮、次按钮、下拉菜单、视频选择卡片、Snackbar |
| `StudioRadii.card` | `18.dp` | 主输入卡、下载记录卡、后台下载横条、空状态虚线框、设置分组卡 |
| `StudioRadii.dialog` | `22.dp` | 剪贴板弹窗、下载状态弹窗、发现新版本弹窗 |
| `StudioRadii.sheet` | `24.dp` | 顶部圆角：设置与更新底部面板、多视频选择底部面板 |
| 结构描边 | `1.dp` | 所有卡片、凹槽、标签与浮层的常规轮廓线；输入框聚焦态升为 `1.5.dp` |

---

## 5. 间距与版式规范

全套布局遵循 4dp 基础网格，强调纵向节奏清晰与单手拇指操作区舒适度：

- **页面水平边距**：主页主列表 `18.dp`，底部面板 `20.dp`，居中弹窗距屏幕左右 `22.dp`。
- **主页纵向间距**：顶部安全区额外留白 `10.dp`，底部安全区额外留白 `28.dp`；卡片与记录行间距 `12.dp`；「下载记录」区块标题顶部额外增加 `10.dp` 呼吸间隔。
- **卡片内边距**：输入卡四周 `16.dp`，内部元素纵向间距 `12.dp`；记录卡文字区左 `13.dp`、上下 `13.dp`，行内元素间距 `6.dp`。
- **弹窗与面板内边距**：弹窗主体四周 `22.dp`，内部模块间距 `16.dp`；按钮并排间距 `10.dp`。
- **触控热区**：主按钮高度 `50.dp` 至 `52.dp`，弹窗操作按钮高度 `46.dp` 至 `48.dp`，顶部设置按钮 `42.dp × 42.dp`，记录行更多操作按钮 `40.dp × 40.dp`。

---

## 6. 图标与品牌标识规范

### 6.1 自定义线性图标语言（`AppIcons.kt`）
全应用使用统一手工绘制的 `ImageVector` 几何线性图标，无需额外图标依赖：

- 画板网格：`24dp × 24dp`，常规线宽 `1.85f`（复选框勾选与半选横杠采用 `2.2f`，缩略图占位胶片框采用 `1.65f`）。
- 端帽与转角：`StrokeCap.Round` 与 `StrokeJoin.Round`。
- 涵盖：下载、粘贴、清空、链接、历史、滑杆式设置、复制、重试、删除、播放、分享、三点更多、勾选、半选、成功圆圈、警示圆圈、右箭头、版本更新、视频胶片占位共 19 枚图标。

### 6.2 品牌标识与启动图标
- **应用内 `BrandMark`**：由矢量 `Canvas` 绘制，保持哑光深底取景框构图（三枚取景角标 + 向下捕获箭头 + 右上角录制指示灯），颜色完全取自当前 `ColorScheme`（浅色模式用 `inverseSurface` 底盘配 `inverseOnSurface` 线条与 `inversePrimary` 指示灯，深色模式用 `surfaceContainerHigh` 底盘配 `onSurface` 线条与 `primary` 指示灯），随壁纸动态融为一体。
- **系统启动图标**：沿用原版袋鼠图标（`mipmap-anydpi-v26` 自适应图标及 `drawable-*/ic_launcher_foreground.png`、`ic_launcher_background.xml`），本次重设计不修改启动图标。

---

## 7. 组件规范

### 7.1 顶部页头与背景氛围
- 页面顶部叠一层高度 `220.dp` 的极淡动态主色纵向氛围渐变（`primary` 在浅色 4.5% 透明度，深色 8% 透明度），柔和承托页头。
- 页头左侧为 `42.dp` `BrandMark` + 标题「视频下载」与副标题「抖音和 X · 分享即存」，右侧为 `42.dp` 圆角方形设置按钮（`contentDescription = "设置与更新"`）。

### 7.2 输入卡与后台下载横条
- **卡片外壳**：`surfaceCard` + `1.dp borderSubtle` + `18.dp` 圆角。
- **标题栏**：左侧 `7.dp` 动态主色微方点 + 「粘贴分享链接」；右侧通过淡入淡出切换快捷芯片，输入为空时显示 `primaryContainer` 浅底「粘贴」芯片，非空时显示中性浅底「清空」芯片，处理中自动禁用。
- **凹槽输入区**：最小高度 `98.dp`，`surfaceWell` 底色，`12.dp` 圆角，支持 3 至 6 行文本。未聚焦为 `1.dp borderSubtle`，聚焦时平滑过渡为 `1.5.dp primary` 边框与动态主色光标。
- **主操作按钮**：通栏 `52.dp` 高度，`14.dp` 圆角。输入非空且空闲时为 `primary` / `onPrimary` 高对比色块，配下载图标与「开始下载」；处理中切换为进度圈与「处理中…」；禁用态平滑过渡为 `surfaceDisabled`。
- **后台下载横条**：当下载任务隐藏至后台（`phase == Working && dialogHidden`）时出现在输入卡下方。采用调和工作蓝浅底（`workingContainer`）与描边（`workingBorder`），左侧呼吸脉冲点，中间单行状态文本，右侧微型「查看」标签，底部贴边嵌一条 `3.dp` 实时进度条。

### 7.3 下载记录区与三种状态卡片
- **区块头**：历史图标 + 「下载记录」 + 等宽数量徽章（仅在有记录时显示）+ 右侧「清空」操作。
- **空状态**：记录为空时呈现圆角 `18.dp`、1dp 等距虚线边框的留白容器，居中**仅显示「暂无下载记录」一句话**，不附加任何图标、插画或额外说明文字。
- **记录卡结构**：`surfaceCard` 外壳、`18.dp` 圆角、左侧 `3.dp` 纵向状态色条、右上角带状态圆点的标签（`8.dp` 圆角 + `1.dp` 描边）、第二行「平台微标签（抖音 / X）+ 作者 + 等宽时间」、右侧 `更多操作` 菜单按钮。三种状态区分如下：
  1. **已保存**：左侧色条、状态点与右上角「已保存」标签使用调和松墨绿（`saved` / `savedContainer` / `savedBorder`），卡片外框为常规 `borderSubtle`。点击整卡直接打开视频；菜单依次为「打开视频」、「删除」。
  2. **下载中**：左侧色条、脉冲状态点与右上角「下载中」标签使用调和工作蓝（`working` / `workingContainer` / `workingBorder`），卡片外框高亮为 `workingBorder`，下方实时展示当前进度文案（如「正在下载 45%」）。
  3. **失败**：左侧色条、状态点与右上角「失败」标签使用调和玫瑰红（`failed` / `failedContainer` / `failedBorder`），卡片外框高亮为 `failedBorder`，下方展示最多两行错误原因。点击卡片或更多按钮弹出菜单，菜单项顺序严格保持为：**复制链接、重新下载、删除**（其中「删除」以失败警示色呈现）。

### 7.4 剪贴板弹窗
- 检测到剪贴板抖音或 X 链接时，在屏幕正中弹出 `StudioDialog`（`22.dp` 圆角、`borderStrong` 描边），顶部带有 `3.dp` 动态主色横条。
- 头部为 `primaryContainer` 链接图标徽章 + 平台识别标题（「发现剪贴板里的抖音链接」或「发现剪贴板里的 X 链接」）。
- 中部为 `surfaceWell` 等宽字体链接预览盒（最多两行省略）。
- 底部并排双按钮：左侧轻量边框按钮「忽略」（占比 `1f`），右侧动态主色按钮「立即下载」（占比 `1.45f`，带下载图标）。点击弹窗外部遮罩或系统返回键等同于忽略。

### 7.5 下载弹窗（三态）
所有下载状态弹窗均采用统一的 `StudioDialog` 外壳，并以顶部 `3.dp` 语义横条与头部 `40.dp` 图标徽章区分状态：

- **正在处理**：顶部调和工作蓝横条，头部为蓝色微循环进度徽章 + 「正在处理」，有确定进度时在右上角显示等宽百分比徽章（如 `64%`）。中部为状态文案与 `7.dp` 蓝色进度条（支持不定态扫光与定态平滑增长）。底部左侧「取消」，右侧主按钮「后台下载」。
- **下载完成**：顶部调和松墨绿横条，头部为绿色对勾徽章 + 「下载完成」。中部展示保存路径状态；多视频时额外展示提示句与可滚动凹槽列表（含等宽序号 `01`、`02` 与视频标题）。底部采用防挤压分层操作区：上方通栏主按钮「播放」，下方等宽双按钮「分享」与「完成」。
- **下载失败**：顶部调和玫瑰红横条，头部为红色警示徽章 + 「下载失败」。中部以浅红提示框清晰呈现失败原因。底部左侧「关闭」，右侧主按钮「重试」。

### 7.6 多视频选择面板
- 使用 `ModalBottomSheet`（顶部 `24.dp` 圆角、`surfaceCard` 背景、居中 `36.dp × 4.dp` 精简拖条）。
- 顶部为标题「选择要保存的视频」与说明句，下方紧跟 `surfaceWell` 全选条，包含自定义圆角三态复选框、「全选」与右侧等宽比例计数（如 `2/4`）。
- 中部视频列表配置 `weight(1f, fill = false)` 可滚动容器，确保视频数量较多时头部与底部操作栏始终固定可见。每个视频行包含 `68.dp × 68.dp` 缩略图框（带胶片占位与左下角等宽序号）、标题与详情、右侧自定义 `22.dp` 复选框；选中行平滑切换为 `primaryContainer`（55% 透明度）微底色与 `primary` 外框。
- 底部以 `1.dp` 细线分隔，固定双按钮：左侧「取消」（`1f`），右侧主按钮「下载所选」或「下载所选（N）」（`1.6f`）。

### 7.7 设置面板与更新弹窗
- **设置与更新面板**：`ModalBottomSheet`（支持纵向滚动防小屏裁切）。顶部为 `42.dp` `BrandMark` + 「设置与更新」 + 当前版本号；中部为 `surfaceWell` 组合卡片，上半区为「启动时自动检查」整行开关项（激活轨为 `primary`），下半区为「更新地址」等宽单行聚焦输入盒；下方通栏「检查更新」主按钮；检查结果以调和状态浅底横幅平滑展开（最新为绿，失败为红，其余中性）。
- **发现新版本弹窗**：顶部动态主色横条，头部为升级图标徽章 + 「发现新版本」 + 等宽版本号对比（旧版中性徽章 -> 右箭头 -> 新版 `primaryContainer` 徽章）。中部为「更新说明」与最高 `200.dp` 的可滚动凹槽日志盒；下载安装包期间显示动态主色进度条与实时百分比。底部左侧「以后再说」，右侧动态主色主按钮「下载并安装」。

---

## 8. 动效规范

所有动效克制、迅速、功能优先，与上一版保持完全一致：

| 动效类型 | 参数与实现 | 作用位置 |
| --- | --- | --- |
| 按压实体缩放（`pressScale`） | 目标缩放 `0.975f`，弹簧 `DampingRatioNoBouncy` + `StiffnessMedium`，配合原生水波纹 | 主按钮、次按钮、设置按钮、快捷芯片、后台下载横条 |
| 焦点与选中色彩过渡 | `animateColorAsState`，`tween(150ms 至 180ms)` | 链接输入框边框、更新地址边框、按钮启禁用切换、视频选择行与复选框 |
| 活跃状态脉冲灯（`PulsingDot`） | 透明度 `0.35f` 与 `1.0f` 往返，`tween(850ms, LinearEasing)` 无限循环 | 「下载中」记录卡状态圆点、后台下载横条左侧指示灯 |
| 确定进度平滑插值 | `animateFloatAsState`，`tween(220ms, FastOutSlowInEasing)` | 下载弹窗进度条、后台下载底边进度条、更新下载进度条 |
| 不定进度扫光动画 | 宽度 `36%` 胶囊滑块，`tween(1250ms, FastOutSlowInEasing)` 循环扫过 | 解析短链、选择清晰度等未知总字节阶段 |
| 列表与区域编排 | `LazyColumn` 子项 `animateItem()`；`AnimatedContent`（`140ms` 淡入淡出）；`AnimatedVisibility`（淡入 + 纵向展开） | 下载记录增删与撤销恢复、粘贴与清空按钮切换、设置页检查结果提示 |
