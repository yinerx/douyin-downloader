# 「视频下载」视觉设计系统规范（Apple Liquid Glass · 晴空琉璃 / 深海极光）

本文档定义「视频下载」Android 应用（抖音视频、抖音图文、X 视频保存至相册）的界面设计系统：设计理念、双主题色板、液态玻璃材质与 AGSL 折射实现、组件规范、字体、圆角、间距与动效。实现集中在 `Theme.kt`（色板与字体）、`LiquidGlass.kt`（背景画布、背景捕获与折射引擎）和 `GlassComponents.kt`（通用玻璃组件）。

---

## 1. 设计理念

### 1.1 不是毛玻璃
普通毛玻璃是「半透明乳白或灰底 + 均匀高斯模糊 + 1dp 单色白边」，看起来浑浊、发灰。本应用的玻璃遵循 iOS 26 Liquid Glass 的四个光学特征，每一项都在代码里真实绘制：

1. **有色彩的底景**：玻璃下面是一幅流光丝带画布（`LiquidAmbientBackdrop`），玻璃才有东西可以折射。
2. **透镜折射与色散**：Android 13+ 上，每块玻璃把自己正下方的那一片底景重新画一遍，在圆角倒角带里沿法线做非线性位移（透镜弯曲），并把 R / B 通道沿法线错开约 1px（色散）。中心区域原样输出，保持清晰通透。
3. **非均匀镜面高光倒角**：左上最亮、右下次亮、两侧腰部衰减的角度渐变外环，加顶部内反光细线与顶部 35% 区域的斜切晶面高光。禁止使用均匀的 `BorderStroke`。
4. **着色液态玻璃**：主按钮、状态胶囊、进度条是带颜色的玻璃，有上沿弧形高光、底部反光和柔和外发光。

### 1.2 主题策略
- 只有两套手工调校的色板：浅色「晴空琉璃」（`DaylightPalette`）与深色「深海极光」（`ObsidianPalette`），由 `isSystemInDarkTheme()` 自动切换，不提供应用内开关。
- 不再使用 Material You 动态取色。Material 3 组件（开关、下拉菜单、文字选择）所需的 `ColorScheme` 由色板派生（`materialScheme`）。
- 冷启动窗口底色与画布一致，避免闪出旧色：`res/values*/colors.xml` 的 `app_background` 浅色为 `#EEF5FC`，深色为 `#060A14`；`values-v31` / `values-night-v31` 的主题也引用这两个颜色，不再引用 `system_neutral1_*`。
- 品牌图标保持不变：首页与设置、更新弹窗使用 `R.drawable.ic_brand`（短尾矮袋鼠举播放键），外加玻璃高光框与柔和阴影；桌面启动图标（`mipmap-*/ic_launcher*`）不修改。

---

## 2. 色板（`Theme.kt` → `LiquidPalette`）

| 令牌 | 晴空琉璃（浅色） | 深海极光（深色） | 用途 |
| --- | --- | --- | --- |
| `canvas` | `#F5F9FF → #EAF2FC → #F2F7FF` | `#040710 → #081020 → #050914` | 背景画布纵向渐变 |
| `ribbons[0]` | 天青 `#5CC8FF` α0.46 | 极光青 `#00D8EC` α0.34 | 第一道丝带、右上环境光 |
| `ribbons[1]` | 亮湖蓝 `#4B9BFF` α0.36 | 电光钴蓝 `#1A5BFF` α0.42 | 第二道丝带 |
| `ribbons[2]` | 淡薰衣草紫 `#9E95FF` α0.30 | 深邃靛紫 `#4928D4` α0.30 | 第三道丝带、左下环境光 |
| `silk` | 白 α0.62 | `#8CE8FF` α0.36 | 丝带上的丝光细线 |
| `inkPrimary` / `inkSecondary` / `inkTertiary` | `#0B1526` / `#4E5D73` / `#66768C` | `#F8FAFC` / `#94A3B8` / `#7A8BA3` | 标题、正文辅助、占位与页脚 |
| `glassTop → glassBottom` | 白 α0.40 → 0.24 | `#16203A` α0.46 → `#0C1426` α0.34 | 折射可用时（API 33+）叠在折射底景上的玻璃体 |
| `fallbackTop → fallbackBottom` | 白 α0.58 → 0.36 | `rgba(22,32,52,0.52 → 0.28)` | API 26–32 或折射不可用时的玻璃体 |
| `panelTop → panelBottom` | `#F9FCFF` α0.94 → `#EFF6FF` α0.90 | `#141E34` α0.95 → `#0B1326` α0.93 | 弹窗与底部面板（独立窗口，无法折射） |
| `rimBright` / `rimSide` / `rimSecondary` | 白 α0.96 / 白 α0.22 / `#D8ECFF` α0.78 | `#E8F6FF` α0.82 / `#7AB8FF` α0.14 / `#8CE8FF` α0.55 | 镜面高光外环三个角度停点 |
| `sheen` | 白 α0.14 | `#CFE8FF` α0.08 | 顶部晶面反光 |
| `edgeTint` | `#7DD3FC` α0.16 | `#22D3EE` α0.12 | 倒角内侧的微青蓝色晕 |
| `shadow` | `#1E50A0` α0.11 | 黑 α0.45 | 柔和彩色环境投影 |
| `accent` | `#2F7CF6` | `#38BDF8` | 焦点光线、选中文字、勾选、开关 |
| `ctaTop → ctaBottom` | `#5AA6FF` α0.92 → `#2F7CF6` α0.90 | `#1D86FF` α0.94 → `#0E55E8` α0.92 | 蓝宝石主按钮 |
| `ctaGlow` | `#2F7CF6` α0.30 | `#38BDF8` α0.34 | 主按钮外投影 / 内背光 |
| `progressStart → progressEnd` | `#38BDF8 → #2563EB` | `#22D3EE → #3B82F6` | 液柱渐变 |

### 2.1 状态胶囊与对比度
状态色是三个固定色相，不随任何外部颜色变化，所以永不撞色。`LiquidPaletteTest` 在单元测试里校验：胶囊文字对胶囊底、状态文字与正文对玻璃体，WCAG 对比度均 ≥ 4.5:1。

| 状态 | 浅色胶囊 | 深色胶囊 |
| --- | --- | --- |
| 已保存 | 底 `#0B8052 → #086B45`、白字，光晕色 `#12A86E` | 深透绿 `#0E3B2A → #082A1E`，`#4ADE80` 描边与文字 |
| 下载中 | 底 `#2470E8 → #1A5FD6`、白字，光晕色 `#2D7FF9` | 深透蓝 `#0B3550 → #07253D`，`#0EA5E9` 描边、`#22D3EE` 文字 |
| 失败 | 底 `#D3304A → #C42A3F`、白字，光晕色 `#E53E52` | 深透红 `#4A1420 → #350D17`，`#FB7185` 描边与文字 |

注：视觉稿里的 `#12A86E`、`#2D7FF9`、`#E53E52` 直接做胶囊底时，白色 11.5sp 文字的对比度只有 3.1–4.1。为满足 ≥ 4.5:1，胶囊底色在同色相上加深，原色用作光晕与描边。主按钮文字是 15.5sp Bold（WCAG 大字号，要求 3:1），保持视觉稿的 `#5AA6FF → #2F7CF6`。

---

## 3. 液态玻璃材质与 AGSL 折射（`LiquidGlass.kt`）

### 3.1 分层与背景捕获
```
HomeScreen
 ├─ Box.liquidBackdropSource(scene)          ← 录制「画布 + 列表」
 │   ├─ LiquidAmbientBackdrop.liquidBackdropSource(ambient)   ← 录制「画布」
 │   └─ LazyColumn：卡片 liquidGlass(backdrop = ambient)
 ├─ SnackbarHost：liquidGlass(backdrop = scene)
 └─ FloatingFilterDock：liquidGlass(backdrop = scene)，内部透镜滑块同样采样 scene
```
- `rememberLiquidBackdrop()` 持有一个 Compose 1.7 的 `GraphicsLayer`（`rememberGraphicsLayer()`）。`Modifier.liquidBackdropSource` 在 `drawWithContent` 里先 `layer.record { drawContent() }` 再 `drawLayer(layer)`，并用 `onGloballyPositioned` 记住它的坐标。
- **不会循环录制**：一块玻璃只采样它自己不在其中的那一层。列表卡片在 `scene` 里，所以只采样 `ambient`；悬浮栏与 Snackbar 在 `scene` 之外，所以能采样整个滚动列表——卡片从悬浮栏正后方滚过时，会在胶囊边缘被折射。
- 被采样层是对 RenderNode 的引用：底层内容（如滚动的列表）更新时，引用它的玻璃在下一帧自动跟着更新。

### 3.2 `Modifier.liquidGlass(palette, cornerRadius, backdrop, style)`
实现为 `Modifier.Node`（`DrawModifierNode` + `GlobalPositionAwareModifierNode`）。每次位置变化（滚动、动画）都会 `invalidateDraw()`，绘制时用 `backdrop.coordinates.localPositionOf(自身)` 取实时偏移，不会落后一帧。每次绘制依次：

1. **环境投影**：在形状外（`ClipOp.Difference`）用 `BlurMaskFilter` 画一块下沉的圆角矩形，颜色取 `shadow`。投影不会透进半透明玻璃体内部。Android 8.x 的硬件渲染不支持 `BlurMaskFilter`（会画成硬边实心块），所以 API 26–27 改画 4 层逐渐外扩的淡色圆角矩形来模拟柔和衰减。
2. **折射底景**（仅 API 33+、硬件加速、提供了 `backdrop` 且 `style.refraction > 0`）：向自己的 `GraphicsLayer`（`clip = true`，离屏缓冲只有卡片大小）录制平移后的底景，挂上 `RenderEffect.createChainEffect(lens, blur)`，再裁剪到圆角形状绘制。`LiquidBackdrop.coordinates` 是快照状态：玻璃若先于背景源完成定位、首帧只画了降级玻璃，背景源定位后会自动重绘出折射。
3. **玻璃体**：上下渐变（折射可用时用较淡的 `glassTop/Bottom`，否则用较厚的 `fallbackTop/Bottom`，弹窗用 `panelTop/Bottom`）。
4. **晶面反光**：顶部 38% 区域斜向线性渐变 `sheen → 透明`。
5. **边缘色晕**：沿外形内侧两道柔和 `edgeTint` 描边。
6. **镜面高光外环**（`drawSpecularRim`）：1.25dp 的 `sweepGradient`。扫描角从 3 点钟方向顺时针：45°（右下）= `rimSecondary`，225°（左上）= `rimBright`，两侧腰部 = `rimSide`。外环内再画一道只在顶部可见的 0.75dp 内反光线。

`GlassStyle` 控制投影与折射强度：

| 样式 | 投影模糊 / 下沉 | 折射倍率 | 倒角宽 | 用途 |
| --- | --- | --- | --- | --- |
| `Surface` | 18dp / 6dp | 1.0 | 16dp | 输入卡、记录卡、悬浮栏、Snackbar、后台下载条 |
| `Clear` | 10dp / 3dp | 0.8 | 10dp | 胶囊芯片、圆形设置按钮、次按钮、计数徽章 |
| `Lens` | 8dp / 2dp | 1.5 | 12dp | 悬浮栏内的选中透镜滑块（玻璃体很淡，弯曲更强） |
| `Panel` | 26dp / 10dp | 0 | — | 弹窗、底部面板 |

### 3.3 AGSL 透镜着色器（`LiquidLens.LENS_AGSL`）
- 输入：`content`（底景）、`size`、`radius`、`edge`（倒角带宽，像素）、`strength`（最大位移，`7dp × 折射倍率`）、`dispersion`（约 `1.3dp`，钳制在 0.8–4.5px）。
- 用圆角矩形 SDF 求像素到边缘的距离 `inside`；`inside ≥ edge` 的中心区域直接 `content.eval(coord)`，不做任何处理。
- 倒角带内，用 SDF 的中心差分求外法线 `n`，`t = 1 - inside / edge`，位移 `strength × (1 - √(1 - t²))`（圆弧倒角轮廓，越靠边越陡），采样点向内移动，底景在边缘处弯曲、放大。
- 色散：R 与 B 分别在位移点两侧沿法线错开 `dispersion × t²` 采样，G 取位移点本身。
- 着色器之前先做一次小半径模糊（卡片 5dp，滑块 2dp，`TileMode.CLAMP`），只柔化底景，不把画面糊成一团。

### 3.4 安全兜底
- `LiquidLens.supported` 为假（API < 33、Robolectric、或着色器曾经失败）时，`liquidBackdropSource` 不录制，`liquidGlass` 不折射，直接画较厚的玻璃体；高光外环、晶面、色晕和投影照常绘制，低版本同样通透。
- `RuntimeShader` 构造或 `RenderEffect` 创建抛出任何异常时记录日志、永久关闭折射，界面回退到上面的样式，不会崩溃。
- 非硬件加速画布（`isHardwareAccelerated == false`）跳过折射。
- 同一块玻璃的尺寸与参数不变时复用 `RenderEffect`；外形 `Path`、投影的 `BlurMaskFilter`、玻璃体与晶面渐变、高光外环的两支渐变（`SpecularRimCache`）都按尺寸与色板缓存。高光外环用 `drawRoundRect` 描边，不构建 `Path`。滚动时每帧不再新建原生 Path 或 Shader。
- `LiquidAmbientBackdrop` 在尺寸为 0 时什么都不画（径向渐变不接受 0 半径）。

### 3.5 背景画布（`LiquidAmbientBackdrop`）
- 纵向三段渐变底色，加右上与左下两团径向环境光。
- 三道斜穿全屏的三次贝塞尔丝带，宽度为屏宽的 40–46%。用 7 层逐渐变窄、每层 α0.24 的描边叠出羽化边缘；每道丝带上下各有一根 1.4dp / 0.9dp 的丝光细线。
- 画布是静态的：只录制一次显示列表，没有逐帧动画，不额外耗电。玻璃的「流动感」来自列表滚动时折射位置的变化。

### 3.6 独立窗口里的玻璃
`Dialog` 与 `ModalBottomSheet` 是单独的窗口，拿不到主窗口的 `GraphicsLayer`，因此：
- 弹窗（`GlassDialog`）在 Android 12+ 打开窗口跨窗模糊（`FLAG_BLUR_BEHIND`，`blurBehindRadius = 22dp`），再叠 `Panel` 样式玻璃。系统关闭跨窗模糊时只剩变暗，玻璃体足够厚，文字照样清楚。遮罩深浅随深浅色实时更新（应用自己处理 `uiMode`，弹窗不会重建）。弹窗窗口在玻璃上方留 20dp、下方留 36dp，`Panel` 的 26dp 投影不被窗口边界裁掉。
- 底部面板（`GlassSheet`）做成悬浮卡：距屏幕左右与底部 10dp、顶部留 20dp 给投影，四角 32dp 全圆角，同样是 `Panel` 玻璃。
- 下拉菜单使用不透明的 `panelTop` 底、`rimSecondary` 描边。

---

## 4. 字体层级

正文与标题用系统无衬线字体；数字与链接用系统等宽字体并开启 `tnum`。

| 层级 | 字号 / 行高 | 字重 | 场景 |
| --- | --- | --- | --- |
| `displaySmall` | 23sp / 29sp | Bold | 首页标题「视频下载」 |
| `titleLarge` | 19sp / 25sp | Bold | 弹窗与面板标题 |
| `titleMedium` | 16.5sp / 22sp | SemiBold | 「粘贴分享链接」；「下载记录」放大到 17.5sp Bold |
| `titleSmall` | 15.5sp / 21sp | SemiBold | 记录卡标题、设置项、选择面板条目 |
| `bodyMedium` | 14sp / 21sp | Normal | 输入框、弹窗说明、空状态 |
| `bodySmall` | 12.5sp / 17sp | Normal（`tnum`） | 副标题、失败原因、作者与时间（12sp） |
| `labelLarge` | 15.5sp / 20sp | Bold | 胶囊按钮 |
| `labelMedium` | 13sp / 17sp | SemiBold | 芯片、筛选栏、清空 |
| `labelSmall` | 11.5sp / 15sp | SemiBold | 状态胶囊、平台与媒体微标签 |
| `LiquidType.monoLabel` | 12sp / 16sp | SemiBold | 计数徽章、百分比、版本号 |
| `LiquidType.monoCaption` | 11.5sp / 16sp | Normal | 缩略图序号、页脚 |
| `LiquidType.monoUrl` | 12.5sp / 18sp | Normal | 剪贴板链接预览、更新地址 |

---

## 5. 形状与间距

| 令牌 | 圆角 | 用途 |
| --- | --- | --- |
| `LiquidRadii.chip` | 10dp | 小标签 |
| `LiquidRadii.thumb` | 14dp | 记录卡缩略图、视频选择缩略图 |
| `LiquidRadii.well` | 16dp | 内凹输入槽、链接预览、日志盒 |
| `LiquidRadii.tile` | 18dp | 图片网格、视频选择行、下拉菜单 |
| `LiquidRadii.row` | 22dp | 下载记录卡、后台下载条、空状态、设置分组 |
| `LiquidRadii.card` | 26dp | 主输入卡 |
| `LiquidRadii.dialog` | 28dp | 弹窗 |
| `LiquidRadii.sheet` | 32dp | 悬浮底部面板 |
| 胶囊 | 高度的一半 | 主按钮、次按钮、芯片、状态胶囊、悬浮栏、Snackbar |

- 页面左右边距 18dp；卡片纵向间距 12dp；「下载记录」区块上方多留 10dp。
- 输入卡内边距 18dp、元素间距 14dp；记录卡内边距 12dp，缩略图与文字间距 12dp。
- 列表底部留白 = 导航栏 + 14dp 浮空 + 52dp 悬浮栏 + 38dp ≈ 104dp，最后一张卡也能完整滚出悬浮栏。
- 触控：主按钮 52dp，弹窗按钮 46–50dp，设置按钮 44dp 正圆，芯片 34dp。

---

## 6. 组件规范

### 6.1 页头
左侧 48dp、圆角 13dp 的袋鼠图标（玻璃高光框 + 投影）；中间「视频下载」（23sp Bold）与「抖音视频 · 图文 · X」；右侧 44dp 正圆 `GlassIconButton`（齿轮，`contentDescription = "设置与更新"`）。

### 6.2 主输入卡
- 26dp 液态玻璃卡，采样 `ambient`。
- 顶行：「粘贴分享链接」+ 右侧胶囊芯片，输入为空时是强调色「粘贴」，非空时淡入「清空」，处理中禁用。
- 内凹输入槽（`Modifier.glassWell`）：最小 68dp，2–5 行；顶部内阴影、底部亮唇、上暗下亮的细边；聚焦时 200ms 渐亮出一圈天蓝角度渐变光线和外发光。占位文字「粘贴抖音或 X 链接（支持视频与图文）」。
- 主按钮：全宽 52dp 蓝宝石液态胶囊「开始下载」；处理中显示转圈与「处理中…」；空输入时淡化为透亮的禁用玻璃。

### 6.3 后台下载条
下载弹窗隐藏后出现在输入卡下方：22dp 玻璃条叠一层淡蓝渐变，左侧呼吸光点、状态文案（如「正在下载第 4/9 张 (38%)」）、右侧「查看」芯片，底部 4dp 液态进度条。

### 6.4 下载记录
- 区块头：「下载记录」+ 玻璃计数徽章（显示当前筛选结果数量）+「清空」（筛选为全部时清空全部，否则只删除当前筛选出的记录；都可以撤销）。
- 记录卡（22dp 玻璃）：
  - 左侧 66dp 缩略图（14dp 圆角，顶部更亮的高光内框）。图文用 Coil 加载 `thumbnailUri`（首张图的本地 URI），多图右下角叠半透明堆叠角标；视频在 IO 线程取本地帧（API 29+ `loadThumbnail(uri, 192×192)`，低版本 `MediaMetadataRetriever`），结果放进 LRU 缓存，取不到时用封面地址，再不行显示渐变胶片占位，中间叠播放三角；失败项显示链接图标占位，下载中显示下载图标。
  - 第 1 行：单行标题 + 低调「更多」按钮。长按整卡也弹出菜单。
  - 第 2 行：微标签（`抖音 · 视频`、`X · 视频`，或 `抖音` + `图文 · 9张`；失败项只标平台）+ 右侧状态胶囊（已保存 / 下载中 68% / 失败）。
  - 第 3 行：下载中是发光进度条；失败是最多两行失败原因；已保存是作者 · 时间。
  - 菜单：已保存为「查看图片」或「打开视频」、「分享」、「删除」；失败为「复制链接」、「重新下载」、「删除」。
- 空状态：玻璃卡内一圈虚线，只写「暂无下载记录」（筛选后为空时写「暂无视频记录」或「暂无图文记录」）。

### 6.5 底部悬浮筛选栏（`FloatingFilterDock`）
底部居中，导航栏之上浮空 14dp，260dp × 52dp 胶囊，采样 `scene`。三个选项「全部 / 视频 / 图文」平分；选中项下面是一块 `Lens` 样式的透镜滑块，用 `animateDpAsState` + `Spring.DampingRatioMediumBouncy` 弹性滑动。选项使用 `selectableGroup` / `Role.Tab` 语义。

### 6.6 Snackbar
删除后的撤销提示是悬浮在筛选栏上方的玻璃胶囊（采样 `scene`），右侧是蓝宝石小胶囊「撤销」，6 秒后自动消失。

### 6.7 弹窗与面板
- **剪贴板弹窗**：链接图标徽章 + 平台标题；内凹等宽链接预览盒；「忽略」（透亮玻璃）与「立即下载」（蓝宝石）。
- **下载弹窗**：处理中显示转圈徽章、百分比胶囊、状态文案、发光进度条、「取消」/「后台下载」；完成时图文显示「已保存 9 张图片到相册（DCIM/Douyin）」和「查看图片」「分享」「完成」，视频为「播放」「分享」「完成」；失败时内凹框写原因，「关闭」/「重试」。
- **多选面板**（`MediaPickerSheet`）：
  - 抖音图文：「选择要保存的图片」「这条图文共有 N 张图片」，**默认全选**；全选条含三态勾选（`triStateToggleable`，读屏会念出全选 / 部分选中 / 未选）、计数和「反选」；3 列图片网格，选中项发光蓝边 + 液态勾选徽章，未选项轻微压暗；底部「取消」/「保存所选（M）」。
  - X 多视频：「选择要保存的视频」，默认一个都不选，列表行带缩略图、序号与时长；底部「下载所选（N）」。
  - 抖音缩略图的 Coil 请求带手机 UA 与 `Referer: https://m.douyin.com/`，避免防盗链裂图。
- **设置面板**与**更新弹窗**：同一套玻璃表面、高光分隔线（`GlassDivider`）与胶囊按钮。

### 6.8 液态进度条
内凹玻璃管（深色内阴影 + 下沿亮线）里是 `progressStart → progressEnd` 渐变液柱，外面一层 α0.22 的辉光，顶部一条白色高光，前沿有一颗白到青的径向光点。未知进度时一段 38% 宽的液柱循环扫过。

---

## 7. 动效

| 动效 | 参数 | 位置 |
| --- | --- | --- |
| 液态按压（`pressScale`） | 缩放到 `0.965f`，`Spring.DampingRatioMediumBouncy` + `StiffnessMedium`；同时玻璃上方渐亮一层上强下弱的白色反光（按下 90ms 亮起、松开 260ms 退去），再加水波纹 | 所有按钮、芯片、圆形设置按钮、后台下载条 |
| 筛选透镜滑块 | `animateDpAsState`，`DampingRatioMediumBouncy` + `StiffnessMediumLow` | 底部悬浮栏 |
| 主按钮启用 / 禁用 | 着色量与文字颜色 160–180ms 过渡 | 开始下载、保存所选等 |
| 聚焦光线 | 200ms 渐亮 | 链接输入槽、更新地址 |
| 呼吸光点 | α 0.35 ↔ 1.0，850ms 往返 | 下载中状态胶囊、后台下载条 |
| 确定进度 | `tween(220ms, FastOutSlowInEasing)` | 所有进度条 |
| 未知进度 | 38% 宽液柱，1300ms 循环 | 解析短链、打开分享页 |
| 列表编排 | `animateItem()`；芯片切换 `AnimatedContent`（160ms 淡入淡出）；设置结果 `AnimatedVisibility` | 记录增删与撤销、粘贴 / 清空、检查更新结果 |
| 折射跟随 | 位置变化即重绘，无额外动画 | 滚动时卡片与悬浮栏的折射 |
