# v4.7 → v5.6.49 重排版验收报告（规则引擎，统一排版风格）

同一份冻结 RSS 原文（eval/corpus）分别跑 v4.7 基线代码与 v5.6.49 当前代码（仅规则方案）。

## 一、汇总对比

| 源 | 版本 | 空正文/危险残留 | 文本保留(默认/规则) | 图片 原文→默认/规则 | 噪音 原文→清理后 | 方案类型 |
|---|---|---|---|---|---|---|
| gcores | v4.7 | — | 96% / 96% | 132 → 132/107 | 1 → 0 | 规则
| gcores | **v5.6.49** | 0 / 0 | 96% / 96% | 132 → 132/132 | 1 → 0 | 规则 + article
| sspai | v4.7 | — | 90% / 90% | 0 → 0/0 | 11 → 1 | 规则
| sspai | **v5.6.49** | 0 / 0 | 77% / 77% | 0 → 0/0 | 11 → 0 | 规则 + news
| engadget | v4.7 | — | 100% / 100% | 20 → 19/0 | 0 → 0 | 规则
| engadget | **v5.6.49** | 0 / 0 | 100% / 100% | 20 → 19/19 | 0 → 0 | 规则 + news
| sspai_full | v4.7 | — | 94% | 13 → 13/13 | 4 → 0 | 规则
| sspai_full | **v5.6.49** | 0 | 94% / 94% | 14 → 14/14 | 4 → 0 | 规则 + article


> sspai 有 2 条为纯平台导语摘要（整条 description 即 Matrix 平台固定导语，RSS 未提供正文）；裁掉导语句并保留剩余摘要文本（不白屏、无导语噪音）。剔除这 2 条后文本保留率：默认 89% / 规则 89%。空正文=0。

## 二、确定性（两次运行字节一致）

- 两次独立解析 + 清理 + 渲染：字节完全一致 ✅

## 三、方案 JSON 兼容（规则方案 round-trip / 旧 AI 方案忽略）

| 检查 | 结果 | 说明 |
|---|---|---|
| 规则方案 toJson → parsePlan | 一致 ✅ | mask/contentType/intro/排版字段完整往返 |
| 旧 AI 方案（source=ai） | 忽略 → 默认规则方案 ✅ | 旧库升级不沿用 AI 结论 |
| 规则方案 JSON 不含 AI 字段 | ✅ | 仅 ver/fontSize/…/cleanup/intro/source/analyzedAt/contentType |

## 四、验收对照

| 指标 | 目标 | v5.6.49 实测 | 结论 |
|---|---|---|---|
| gcores 图片保全 | 132/132 | 132 | ✅ |
| sspai_full 图片保全 | 13/13 | 14 | ✅ |
| 噪音命中（规则方案） | 0 | 0 | ✅ |
| 空正文条目（规则方案） | 0 | 0 | ✅ |
| 两次运行字节一致 | 一致 | 一致 | ✅ |

## 五、分源明细

### gcores
- 规则方案：source=rule，类型=article，字号=1，密度=1，标题样式=standard，intro=规则方案：统一排版 · 保留标题、作者与正文图文 · 清理推广/相关推荐/导航/作者卡片/标签/署名行/占位内容/阅读全文链接
- 图片完整条目：默认 20/20，规则 20/20（v4.7 规则 107 张 / 原文 132 张）
- 标签字符（清理后 / 原文）：99%（不新增包裹标签、不膨胀 HTML）
- HTML 修复：懒加载/ srcset 归一 0 篇，相对地址归一 0 篇，危险内容清除 0 篇，表格横滚容器 0 篇，代码块横滚容器 0 篇
- 图注净增（清理后 − 原文）：0

### sspai
- 规则方案：source=rule，类型=news，字号=1，密度=1，标题样式=standard，intro=规则方案：统一排版 · 保留标题、作者与正文图文 · 清理推广/相关推荐/导航/作者卡片/标签/署名行/链接列表/占位内容/阅读全文链接
- 图片完整条目：默认 10/10，规则 10/10（v4.7 规则 0 张 / 原文 0 张）
- 标签字符（清理后 / 原文）：10%（不新增包裹标签、不膨胀 HTML）
- HTML 修复：懒加载/ srcset 归一 0 篇，相对地址归一 0 篇，危险内容清除 0 篇，表格横滚容器 0 篇，代码块横滚容器 0 篇
- 图注净增（清理后 − 原文）：0

### engadget
- 规则方案：source=rule，类型=news，字号=1，密度=1，标题样式=standard，intro=规则方案：统一排版 · 保留标题、作者与正文图文 · 清理推广/相关推荐/导航/作者卡片/标签/署名行/占位内容/阅读全文链接
- 图片完整条目：默认 19/20，规则 19/20（v4.7 规则 0 张 / 原文 20 张）
- 标签字符（清理后 / 原文）：105%（不新增包裹标签、不膨胀 HTML）
- HTML 修复：懒加载/ srcset 归一 0 篇，相对地址归一 0 篇，危险内容清除 0 篇，表格横滚容器 0 篇，代码块横滚容器 0 篇
- 图注净增（清理后 − 原文）：0

### sspai_full（extractArticle 全文 + 单篇 apply）
- 原文 plain=4623 → v5.6.49 默认 4352 / 规则 4352（v4.7 默认 4298 / 规则 4298）
- 图片 14 → 默认 14 / 规则 14；图注 0 → 0
- 开头残留分隔线：否；表格横滚容器：无；代码块横滚容器：无
- 内容类型识别：article（普通文章）

## 六、原始数据

- `v50/<feed>.jsonl`：v5.6.49 逐条结果（与 baseline 同结构，便于逐篇 diff）


### 改了什么

| 层面 | v5.2 及之前 | v5.3 |
|---|---|---|
| 样式表 | `css()` 按 `Plan` 的 `fontSize/density/headingStyle/quoteStyle/imageStyle/tableStyle/dividerStyle` 与 8 种 `contentType` 分支（强调色标题、衬线标题、柔和引用、斑马表格、整幅图片、紧凑段落…） | `css()` 忽略全部旧方案样式字段与内容类型，只保留一套规范：16px/26px、段距 14px、列表 7px、统一标题层级、左细线透明引用、极简横线表格、圆角 10px 图片、11.5px 居中图注；仅受字号档位、夜间、字体/字重、Latin 段距影响 |
| 规则分析 | `analyzeRule` 按样本统计和内容类型改写排版字段 | 不再改写任何样式字段（仅保留清理 mask 与 `contentType` 描述），旧库里的方案 JSON 渲染结果也一致 |
| 正文骨架 | 各源清理后结构不同：残留 `<h1>`、裸 `<img>`、`<p><img></p>`、`<div><img></div>`、`<a><img></a>`、图注散落在图外 | `canonicalizeHtml()`：`h1 → h2`；图片块一律包成 `<figure>`（表格/代码/行内图文里的图片除外）；紧邻图片的 `.rss-cap` 图注并入同一 `<figure>` |
| 源站表现属性 | `style/align/bgcolor/face/color/size/width/height` 部分保留 | `sanitizeHtml()` 一律移除（`img` 仅保留 `width/height` 供等比缩放） |
| 夜间模式 | 引用为 `#222` 底色、表头 `#2a2a2a` 底色 | 引用透明底 + 细线、表头透明底，与日间同一套版式，仅换配色 |

### 统一后的版式（所有订阅源一致）

- 标题：居中 21px/30px；副标题 17px 居中、下方 1px 细线
- 正文：16px/26px，`#525252`，段距 14px（英文 20px + 1px 行距 + 词距 0.6px）
- 小标题：h2 18/26（上 24 下 10）、h3 16.5/24（20/8）、h4 16/24（16/6）、h5-h6 15/22（14/6）
- 引用：2px 左细线、透明底、`padding:2px 0 2px 14px`、上下 18px、15px/24px `#6b6b6b`
- 表格：仅横向细线（`#ececec`，表头 `#d0d0d0`），无竖线无斑马底
- 图片：统一圆角 10px 居中；图注 11.5px/17px 居中于图下 6px

### 回归结果（与 v5.2 持平）

| 指标 | v5.2 | v5.3 | 结论 |
|---|---|---|---|
| gcores 图片保全 | 132/132 | 132/132 | ✅ |
| sspai_full 图片保全 | 13/13 | 13/13 | ✅ |
| 噪音命中（规则方案） | 0 | 0 | ✅ |
| 空正文条目（规则方案） | 0 | 0 | ✅ |
| 两次运行字节一致 | 一致 | 一致 | ✅ |
| 标签字符（清理后/原文） | 99% / 10% / 105% | 99% / 10% / 105% | ✅ 无膨胀 |
| 语料骨架（gcores/sspai/engadget） | 残留 `<h1>` 4、图外 `<img>` 若干 | `<h1>` 0、图外 `<img>` 0；gcores 132 图全部 `<figure>`，engadget 19 图全部 `<figure>` | ✅ |

桌面单测（`Unit50`）：203 项全部通过（新增 v5.3 断言 19 项：样式表与旧方案/内容类型无关、`analyzeRule` 不改样式、`h1→h2`、四类图片块入 `<figure>`、图注并入 `<figure>`、表现属性清除、行内图片与图外正文不被误包）。

## 八、v5.3.1 小标题层级强化（2026-12-18）

### 改了什么

- **正文小标题（h2–h6）更突出**：统一加大字号、加粗、加左侧强调色竖条，并拉开上下留白：
  - h2：20px/28px（原 18/26），上下 30/12px，左侧 3px 竖条，700 字重
  - h3：18px/26px（原 16.5/24），上下 24/10px，左侧 2.5px 竖条，700 字重
  - h4：16.5px/24px（原 16/24），上下 20/8px，左侧 2px 竖条，700 字重（原 600）
  - h5/h6：15.5px/23px（原 15/22），上下 18/8px，左侧 2px 竖条，700 字重（原 600）
  - 强调色竖条：日间 `#4c75da`，夜间 `#7fa3f0`；h1 页面标题仍居中无竖条
- **加粗小标题段落**：`canonicalizeHtml` 新增识别——整段仅由 `<strong>/<b>` 组成、长度 ≤48 字且不以句末标点结尾的短段落，标记 `p.rss-subhead`，样式 17px/26px、600 字重、`#343434`、上下 22/10px，呈现为小节引导行（带句末标点的加粗句与普通加粗段落不受影响）。
- 夜间模式同步：标题竖条保持 `#7fa3f0`，`p.rss-subhead` 为 `#ededed`。

### 回归结果（与 v5.3 持平）

| 指标 | 结果 | 结论 |
|---|---|---|
| gcores 图片保全 | 132/132 | ✅ |
| sspai_full 图片保全 | 13/13 | ✅ |
| 噪音命中（规则方案） | 0 | ✅ |
| 空正文条目（规则方案） | 0 | ✅ |
| 两次运行字节一致 | 一致 | ✅ |
| 桌面单测 Unit50 | 209/209 通过（新增 6 项：标题竖条/字号/夜间、加粗小标题识别与误判保护） | ✅ |

## 九、v5.3.2 分类面包屑与图片 credit 修复（2026-12-18）

### 改了什么

- **过滤「Big Tech」类分类面包屑**：`RssParser` 白名单保留 `ul/ol` 的 `class`（`breadcrumbs` 不再被剥掉）；`RssLayout` 新增 `isCategoryCrumb()`——仅含 1 个链接、文本 ≤40 字、链接占比 ≥0.85 且 href 指向 `/category|/tag|/topic|/section/...` 或 `?cat=/tag=/topic=` 的 `ul/ol/dl`，在 4d deep scan 中作为导航删除。正文里普通单条列表不受影响（语料 gcores 1 条无链接 `ul` 保留）。
- **图片 credit 变图注**：`CAPTION_TOKENS` 增加 `gallery-image-credit` 等 credit 类；`markImageCaptions` 把 `<span class="gallery-image-credit">LinkedIn</span>` 标为 `rss-cap`；4d2 中 credit 容器里的 credit 锚点（`<a class="gallery-image-credit">…</a>`）不再直接删除，而是转成 `<span>` 图注（无 credit 类的裸锚点仍删除）；`canonicalizeHtml` 的图片包裹判断改用 `textWithoutCaptions()` 忽略 `.rss-cap` 文本，于是「图片 + credit」的包裹 `div` 能整体包成 `<figure>`，credit 留在图下作为小号居中图注；CSS 图注选择器补充 `.gallery-image-credit/.image-credit`。
- **懒加载图源修复**：`RssParser.sanitize` 与白名单支持 `data-lazy-src`（及 `data-original-src/data-echo/data-url`），Engadget 正文内嵌图的 `src` 不再停留在 1×1 base64 占位图，归一为真实图片地址。

### 验证（实时 Engadget 两篇文章）

| 检查 | 结果 | 结论 |
|---|---|---|
| NVIDIA 文章输出含 `Big Tech` | 否（`ul.breadcrumbs` 已删除） | ✅ |
| NVIDIA 头图 credit（`favoritesphoto/Shutterstock` 锚点） | 未作为孤立文本残留 | ✅ |
| LinkedIn 头图 credit | `<figure>` 内 `<span class="gallery-image-credit rss-cap">LinkedIn</span>`，11.5px 居中 | ✅ |
| LinkedIn 内嵌图 src | 由 base64 占位图归一为 `…/it-R1k478-1797460910.jpg`，图下带 `LinkedIn` 图注 | ✅ |
| 桌面单测 Unit50 | 223/223 通过（新增 14 项：面包屑删除、普通列表保留、两链接分类列表由导航规则删除、credit 锚点转图注、credit span 入 figure、lazy-src 归一、CSS 契约） | ✅ |
| Compare 回归 | gcores 132/132、sspai_full 13/13、噪音 0、空正文 0、字节一致 | ✅ |

## 十、v5.3.3 设置界面层级优化（2026-12-18）

### 改了什么

- **分组卡片 + 浅灰画布**：页面背景由纯白改为浅灰 `#f2f3f5`（夜间 `#121212`），每个模块（主题 / 字体设置 / AI 总结）各自放在白色圆角卡片（`#ffffff` / 夜间 `#232323`，圆角 12dp，内边距 16dp，左右外边距 16dp）里；卡片内用 1px 细线分隔各子项，卡片与卡片之间用留白 + 分组标题区隔。
- **三级文字层级**：
  1. 分组标题（一级）：14.5px 加粗 `#000000cc`，左侧 3dp 强调色竖条（与正文小标题风格一致）；
  2. 设置项名称（二级）：15px 深色（AI 行）/ 14px 深色（字体项标签）；
  3. 选项与值（三级）：分段控件轨道改为浅灰 `#f0f1f4`（夜间 `#333333`），选中项保持强调色实心胶囊；预览面板为卡片内浅灰内嵌面板，与白色卡片形成层次。
- **AI 总结模块**：可折叠标题与「主题」「字体设置」统一为一级分组标题样式；展开后的 5 个设置行放进同一张白色卡片，行间细线分隔，行高 50dp，值右对齐。
- **RssColors** 新增 `settingsBg / cardBg / divider / segmentBg`（日/夜双套）。

### 验证

| 检查 | 结果 | 结论 |
|---|---|---|
| 桌面单测 Unit50 | 223/223 通过（设置页改动不涉及规则引擎） | ✅ |
| Compare 回归 | 与 v5.3.2 一致（gcores 132/132、sspai_full 13/13、噪音 0、空正文 0、字节一致） | ✅ |
| 模拟器实测 | 设置页分组标题竖条、白色卡片、细线分隔、分段控件轨道、AI 展开卡片与预览面板层级清晰；日间/夜间配色正常 | ✅ |

## 十一、v5.3.4 设置页间距修正、列表配图圆角与 T1 示例预览（2026-12-18）

### 改了什么

- **设置页间距**：
  - 「文章页面字号」与上方分隔线之间加宽：分隔线上边距 16dp，其后「文章页面字号」上边距 16dp（合计 32dp，原为 16dp）；
  - 去掉「文章字体」上方的分隔线（字体卡内仅保留「主页列表字号预览」与「文章页面字号」之间一条细线）。
- **主页列表配图圆角**：
  - `ImgLoader.round(view, radius)` 记录 10dp 圆角半径；`ImgLoader.setBitmap(view, bmp)`（改为 public static）把位图包进 `RoundedDrawable`（`Canvas.clipPath(addRoundRect)`，并重写 `setBounds` 转发给内部 drawable）后设置，加载前后圆角一致；
  - 新增 `ImgLoader.roundPlaceholder(view, radius, color)` 用圆角 `GradientDrawable` 替换原 9-patch 方形占位；`RssColors.thumbPlaceholder()` 提供日/夜占位色（`#e5e5e5` / `#333333`）；
  - `RssAdapter.buildView` 对缩略图设置 `CENTER_CROP` + 10dp 圆角 + 圆角占位。
- **列表预览改为真实列表行样式**：`RssSettingsActivity.buildListPreview()` 按 `RssAdapter` 行结构搭建（圆角描边容器、右侧 104×72 圆角缩略图、左侧标题/摘要/元信息），采编「锤子手机 T1 正式发布」：标题「锤子手机 T1 正式发布」、摘要「5 月 20 日，锤子科技在北京国家会议中心发布 Smartisan T1，搭载 4.95 英寸屏幕与 Smartisan OS。」、元信息「锤子科技 · 刚刚」；配图新增 `assets/img/preview_t1.png`（416×288 手机插画）；字号随「主页列表字号」档位缩放（标题 18sp / 摘要 13.5sp / 元信息 12sp）。
- **文章预览采编 T1 正文**：`RssSettingsActivity.buildArticlePreview()` 输出标题「锤子手机 T1 正式发布」、作者「锤子科技 · 2014-05-20」、导语「Smartisan OS 与硬件工艺的全面亮相」、两段 T1 正文（16sp/26sp），按「文章页面字号 / 文章字体 / 文章字重」实时刷新；面板宽度变化时按 `width/360dp` 因子（0.4–1.6）等比缩放各层字号，避免窄屏预览溢出。

### 验证

| 检查 | 结果 | 结论 |
|---|---|---|
| 桌面单测 Unit50 | 223/223 通过（UI 改动不涉及规则引擎） | ✅ |
| Compare 回归 | 与 v5.3.3 一致（gcores 132/132、sspai_full 13/13、噪音 0、空正文 0、字节一致） | ✅ |
| 设置页列表预览 | 列表行样式，T1 标题/摘要/元信息 + 右侧圆角 T1 缩略图正常显示 | ✅ |
| 设置页文章预览 | T1 标题/作者/导语/正文按面板宽度缩放显示正常；字号/字体/字重切换实时生效 | ✅ |
| 间距 | 「文章页面字号」与分隔线间距加宽；「文章字体」上方无分隔线 | ✅ |
| 主页列表配图 | 缩略图占位与加载后图片均为 10dp 圆角（`#e5e5e5` 占位左上角弧线像素确认） | ✅ |

## 十二、v5.3.5 列表缩略图圆角优化与 AI 重排版残留清理（2026-12-18）

### 改了什么

- **缩略图圆角（根因修复）**：
  - v5.3.4 的 `RoundedDrawable` 包装 `BitmapDrawable`，在**位图原始像素坐标**里用 `Canvas.clipPath(addRoundRect)` 裁圆角；ImageView 的 `CENTER_CROP` 随后把整个 drawable 缩放到 view 尺寸，圆角半径被缩放比（如 286px 宽 / 800px 原图 ≈ 0.36）压到几个像素，且 `clipPath` 硬边无抗锯齿，真机/大图上看起来就是直角。
  - v5.3.5 重写 `ImgLoader.RoundedDrawable`：直接持有 `Bitmap`，`getIntrinsicWidth/Height()` 返回 -1（ImageView 直接把 bounds 设为 view bounds，跳过自身 matrix）；`draw()` 内用 `BitmapShader(CLAMP)` + `Matrix` 按 `CENTER_CROP` 缩放平移（在 bounds 内缩 `border/2` 的 rect 内），`canvas.drawRoundRect(rect, r, r, paint)` 以 `ANTI_ALIAS_FLAG|FILTER_BITMAP_FLAG` 抗锯齿绘制；再以 `STROKE` 画 `max(1px, 0.5dp)` 发丝描边。
  - 新增 `RssColors.thumbBorder(ctx)`（日间 `#14000000`、夜间 `#1affffff`），亮色照片边缘也清晰可辨。
  - `setBitmap()` 设置 drawable 前清掉占位背景（`setBackgroundDrawable(null)`），占位态仍用 `GradientDrawable` 圆角。
- **AI 重排版残留清理**（AI 重排版本已在 v5.1 移除，v5.2 删设置页「方案详情」，本轮清掉剩余死代码/资源/命名）：
  - 删除 `rss_src/.../RssSettingsPanel.java`（431 行，无任何引用，页脚仍写旧版本）。
  - 删除 `RssDialog.showInfo(...)` 与内部类 `CappedScrollView`（v5.0「方案详情」滚动对话框，全仓零调用）及不再使用的 `ScrollView` import。
  - 删除 AI 重排版图标资源：`res/drawable/rss_ic_relayout_selector.xml`、`drawable-xxhdpi/rss_ic_relayout_{normal,pressed}.png`、`drawable-night-xxhdpi/rss_ic_relayout_{normal,pressed}.png`（零引用；`public.xml` 无条目）。
  - 删除 `RssLayout` 零引用旧常量：`RULE_KEYS`、`FONT_NAMES`、`DENSITY_NAMES`、`HEADING_LABELS`、`QUOTE_LABELS`、`IMAGE_LABELS`、`TABLE_LABELS`、`DIVIDER_LABELS`；**保留** `*_STYLES` 与 `Plan` 样式字段（旧方案 JSON 兼容与 Unit50/Compare 断言依赖）。
  - 注释清理：`RssFeed.hasLayoutPlan`、`RssService.buildLayoutPlan`、`RssArticleActivity`、`RssLayout` 头注释/`Plan`、`RssStore` 的 "relayout / AI relayout" 改为「规则排版方案 / layout plan」。
  - **保留**（非残留）：`RssAi` 与文章页/设置页「AI 总结」；`RssPrefs.cleanupLegacy()` 与 `RssStore` 的 `ai_rf*/ui_rf*/article_plans` 清理逻辑（升级时清理旧偏好/旧表）；`eval/ai_relayout_review.md` 与 `docs/` 历史评估文档。
- 版本升到 5.3.5 / 3016（`apktool.yml`、`AndroidManifest.xml`、设置页页脚、Compare 报告标签）。

### 验证

| 检查 | 结果 | 结论 |
|---|---|---|
| 桌面单测 Unit50 | 223/223 通过 | ✅ |
| Compare 回归 | 与 v5.3.4 一致（gcores 132/132、sspai_full 13/13、噪音 0、空正文 0、字节一致） | ✅ |
| 主页列表缩略图 | 已加载图（`pic1.png`）左上/右上/左下/右下四角像素对称（22×22 区域 297 个非背景像素），圆弧平滑过渡 + 1px 发丝描边；中心 (90,142,214) 正常 | ✅ |
| 主页列表占位态 | 占位灰块圆角保持正常（229 灰块圆弧过渡） | ✅ |
| 设置页 T1 列表预览缩略图 | 角部像素平滑圆弧（255→219→231 过渡），中心 (250,251,253) | ✅ |
| 设置页布局与 AI 总结卡片 | 滚动到底部文本/卡片正常，页脚「锤子阅读 · RSS 版 5.3.5」，无崩溃日志 | ✅ |
| 安装包 | `build/rss_signed_v53_5.apk`，19,211,463 字节，versionCode 3016 / versionName 5.3.5 | ✅ |

## 十三、v5.4.0 订阅分类文件夹、AI 翻译与预览图比例修复（2026-12-18）

### 13.1 订阅管理：分类文件夹

- `RssStore` 数据库升级到 **v7**：新增 `categories(name TEXT PRIMARY KEY, position INTEGER)` 表，用于持久化"空文件夹"及其顺序；`onCreate`/`onUpgrade` 均兼容旧库。
- `getCategories()`：先按订阅 `MIN(id)` 收集在用分类，再追加 `categories` 表中尚无订阅的文件夹（`position ASC, name ASC`），所以空文件夹在重启后仍保留。
- 新增 `addCategory / renameCategory / deleteCategory / countFeedsInCategory / unreadCountInCategory`；`addFeed / updateFeedInfo / setFeedCategory` 会同步写入文件夹行（`ensureCategoryRow`），重命名时保留原 `position`。
- `RssManageActivity` 重写为"文件夹 + 订阅"两级列表（`TYPE_FOLDER / TYPE_FEED / TYPE_EMPTY_FOLDER`）：
  - 文件夹头：accent 着色文件夹图标（新增 `rss_ic_folder.png`）、名称、`N 个订阅 · 未读 M 篇`、未读圆点、`⋯` 操作、`▾/▸` 折叠箭头；点击整行折叠/展开（`collapsed` 集合，默认展开）。
  - 订阅行缩进显示，标题 + 未读圆点 + URL（失败时红字显示错误）+ 未读/更新时间/上次刷新失败摘要；右侧 `⋯` 与整行点击均打开订阅菜单。
  - 文件夹 `⋯` / 长按菜单：`添加订阅到此文件夹`、`重命名文件夹`、`删除文件夹`（未分类仅第一项）；删除前二次确认，订阅移回「未分类」而不删除订阅。
  - 空文件夹显示提示行"这个文件夹还没有订阅，点击文件夹菜单添加"。
  - 修复：列表项内 `⋯` 按钮原先 `setFocusable(true)` 会拦截整行点击，改为 `setClickable(true)` + `ListView.setItemsCanFocus(true)` 后文件夹折叠/订阅菜单恢复正常。
- 入口补齐：`RssDialogs.showAddFeedDialog(activity, category, onDone)` 支持指定目标文件夹；`showCategoryManager` 末尾增加「＋ 新建文件夹…」；分类选择器末尾改为「＋ 新建文件夹…」。
- 主页标签仍由订阅推导（`RssFragment.collectCategories()`），空文件夹只在订阅管理页出现，避免主页出现无内容标签。

### 13.2 AI 翻译模块（设置 + 文章页逐段译文）

- **设置页**：在「AI 总结」下方新增可折叠的「AI 翻译」卡片（折叠状态持久化 `ui_ai_tr_expanded`，默认折叠），标题右侧摘要 `已开启/已关闭 · 模型`；展开后 5 行：
  1. 在文章页启用 AI 翻译（开关，写 `ai_tr_enabled`，即时更新开关文案与折叠头摘要；文章页新开文章按此设置自动开启翻译）
  2. 接口地址（`ai_tr_url`，留空自动沿用 AI 总结；值行直接显示所沿用的地址，不加任何前缀，与「AI 总结」行样式一致）
  3. API Key（`ai_tr_key`，留空自动沿用 AI 总结，值行直接显示所沿用的掩码 Key；保存后自动拉取模型列表）
  4. 模型（`ai_tr_model`，值行直接显示当前生效模型；点击可选「沿用 AI 总结（模型名）」、拉取到的模型列表或手动输入）
  5. 翻译提示词（`ai_tr_prompt`，长文本输入，支持"恢复默认"；默认"请将下面这段文字翻译成简体中文；如果原文已经是简体中文，则翻译成英文。只输出译文本身，不要解释，不要加引号或任何前缀。"）
  底部说明文字与「AI 总结」一致（OpenAI 兼容 /chat/completions，Key 仅存本机），文案为"接口、API Key、模型留空时自动使用「AI 总结」的配置"。
- **文章页顶栏**：原转发图标替换为「AI 翻译」图标（`rss_ic_translate_selector` / `rss_ic_translate_on_selector`，108×108，锤子风格圆角方框 + 竖分隔线 + 左「文」右「A」；日/夜主题分别提供 normal/pressed 资源，开启态使用 accent 色 `#4c75da`/`#5b86e5`，修复了早期白色开启态在浅色主题下不可见的问题）。**描边加粗**：按反馈重绘全部 8 个变体，方框描边 3.0→4.3px、分隔线 2.5→3.0px、字形笔画约 1.2→3.0–3.2px（总墨量约 1.8 倍），与同栏 `standard_icon_*`/`ic_more` 的笔画粗细观感一致。点击开启/关闭；未配置 Key 时提示"请先在设置中配置 AI 翻译"。
- **逐段翻译**：`RssTranslate.prepare()` 用 jsoup 给可译块（`p/h2-h6/blockquote/ul/ol`）按文档顺序打 `data-tr="i"` 并收集纯文本；跳过代码/表格/图注/`.rss-cap`、列表与引用内部的子段落、嵌套列表/引用、纯标点块。`RssAi.translateAll()` 顺序逐段请求（每段最多 3 次重试，`max_tokens=1200`，`temperature=0.2`，system 为翻译提示词，user 为原文），成功一段立即通过 `TranslateCallback.onParagraph(i, 译文)` 回调到主线程，由 `RssArticleActivity.buildInjectJs()` 在原文块 `nextSibling` 位置插入/更新 `.rss-tr` 块（`data-tr-for="i"`），实现"原文 → 译文 → 下一段原文"的逐段输出。
- **译文样式**（`RssLayout.css` + `buildHtml` 夜间覆盖）：浅色 `#f3f6fc` 底、`#4a4a4a` 字、左侧 2px `#4c75da` 竖线、圆角 6px、`::before` 显示 10.5px 蓝色「AI 译文」标签；夜间 `#22262e` 底、`#c2c2c2` 字、`#4b6cb0` 竖线、`#7fa3f0` 标签；字号随正文字号缩放（正文 -1px、行高 -2px），段距收紧为 `-4px 0 14px 0`，与原文形成明确区分。
- **状态与缓存**：未译段落先显示「正在翻译…」占位（`.rss-tr-pending`）；失败段落显示红色「翻译失败，点击右上角按钮重试」（`.rss-tr-error`）；译文按文章缓存在 `trMap`，关闭翻译仅重渲染原文，再次开启直接恢复缓存不再请求；切换字号/字体/主题触发 `reload()` 后在 `onPageFinished` 重新注入译文；`onDestroy()` 取消进行中的翻译请求。
- 修复：注入 JS 选择器字符串拼接错误导致的 `Uncaught SyntaxError: missing ) after argument list`（`'[data-tr="'+idx+'"]'` 拼接成非法引号）；`RssTranslate.inject()` 生成 `class=" rss-tr"` 前导空格的问题（改为 `attr("class", ...)`）。
- 修复（反馈）：AI 翻译设置行值原先显示"沿用 AI 总结：…"前缀，不符合"沿用样式"的本意。`trUrlLabel/trKeyLabel/trModelLabel` 改为留空时直接返回所沿用的值（地址原文 / `maskKey` 掩码 / 模型名），与「AI 总结」行同样式；底部说明同步改为"接口、API Key、模型留空时自动使用「AI 总结」的配置"。模型选择菜单中的「沿用 AI 总结（模型名）」作为菜单项保留。

### 13.3 设置页预览图修复

- 第一版：`assets/img/preview_t1.png` 重绘为 1040×720（手机示意 280×560，1:2），修复旧图手机轮廓被纵向拉伸。
- 第二版（反馈"手机看起来不规整，画个简洁规整点的"）：改为 520×360 矢量风扁平手机（与缩略图 104×72 槽位同比例 13:9），对称构图：圆角机身上下等宽边框、居中听筒、屏幕内规整的标题/摘要/配图占位条、底部三颗等距按键点、淡灰底 `#E9EDF4` + 柔和底部投影；彻底替换旧位图插画，设置页缩略图区域显示居中、对称、无畸变。

### 13.4 验证

- 桌面单元测试 `Unit50`：新增 `testTranslate()`（prepare 段落数量/顺序/跳过规则、inject 顺序与转义、日/夜 CSS 契约），**250 项全部通过（fail=0）**。
- 模拟器（emulator-5556，1080×2160，Android 11 / API 30，5.4.0 / versionCode 3017）实测：
  - 文章页（id 6，含标题/多段/列表/表格/引用/代码/图注/长链接）：点击顶栏翻译按钮后 mock 收到 11 次顺序请求（`/v1/chat/completions`、`Authorization: Bearer test-key`、`model=rf-model-a`、`max_tokens=1200`、`temperature=0.2`、system=翻译提示词），页面在 11 个可译块下方依次出现「AI 译文」+ 译文，表格/代码/图注未翻译；关闭后恢复纯原文（背景 `#ffffff`），再次开启走缓存请求数 0；失败模式（HTTP 500）重试 3 次后显示红色失败提示；浅色像素校验译文块底 `#f3f6fc`、竖线 `#4c75da`、正文 `#4a4a4a`、标签 `#4c75da`、开启图标 accent 蓝；深色像素校验底 `#22262e`、竖线 `#4b6cb0`、正文 `#c2c2c2`、标签 `#7fa3f0`、页面底 `#1b1b1b`。
  - 设置页：AI 翻译卡片展开显示 5 行配置；开关切换写 `ai_tr_enabled` 并即时更新摘要（`已关闭 · rf-model-a` → `已开启 · rf-model-a`）；填写独立 Key `tr-key-12345` 后自动拉取模型列表并弹出选择菜单，选择 `rf-model-b` 后摘要/模型行同步更新；独立接口地址、自定义提示词持久化，恢复默认后移除 `ai_tr_prompt` 键；重启后配置保留。
  - 订阅管理：文件夹 `Tech`（1 个订阅 · 未读 2 篇）与 `未分类` 正常显示，点击文件夹头折叠（`▾`→`▸`）再展开；长按/`⋯` 打开文件夹菜单；重命名 `Tech`→`TechNews` 同步更新 feeds 与 categories；删除含订阅的文件夹后 2 个订阅移回「未分类」且订阅保留；新建空文件夹 `News` 持久化并显示空提示行，向其中添加订阅成功后计数更新为 1；删除空文件夹正常；`emptyView` 与主页标签联动正常（空文件夹不出现在主页标签）。
- 构建产物：`build/v50test/signed.apk`（19,245,277 字节，sha1 `d9bfc92ea7f20c17d54dbfad8a3160ada481a3fc`），versionCode 3017 / versionName 5.4.0。
- 二次验证（反馈修复后）：Unit50 重跑 **250 pass / 0 fail**；模拟器设置页 AI 翻译三行值直接显示 `http://10.0.2.2:8770/v1`、`已设置`、`rf-model-a`（无"沿用 AI 总结："前缀），底部说明为"接口、API Key、模型留空时自动使用「AI 总结」的配置"；折叠头摘要 `已开启 · rf-model-a` 正常；文章页顶栏新图标渲染为加粗圆角方框 + 竖线 + 文/A（像素核对笔画宽度 4–5px），逐段翻译仍自动运行（mock 收到 22 次请求，页面 11 段译文正常）；设置页字号示例缩略图显示新扁平手机示意图（深色机身 bbox 766,1043–853,1204，居中对称）。

## 十四、v5.4.1 反馈修复与版本号更新（2026-12-18）

版本号自 v5.4.0 / 3017 升至 **v5.4.1 / versionCode 3018**（`apktool_full/apktool.yml`、`apktool_full/AndroidManifest.xml` 的 `platformBuildVersionCode/Name`、设置页页脚「锤子阅读 · RSS 版 5.4.1」、`eval/Compare.java` 报告标签同步为 v5.4.1）。前三轮反馈修复均纳入本版：

1. **设置页 AI 翻译值行去掉"沿用 AI 总结："前缀**：`trUrlLabel/trKeyLabel/trModelLabel` 留空时直接显示所沿用的值（接口地址原文 / `maskKey` 掩码 / 模型名），与「AI 总结」行同样式；底部说明改为"接口、API Key、模型留空时自动使用「AI 总结」的配置"；模型选择菜单中「沿用 AI 总结（模型名）」作为菜单项保留。
2. **文章页顶栏翻译图标加粗**：8 个变体（日/夜 × normal/pressed × 关/开）全部重绘（SDF 4× 超采样），方框描边 3.0→4.3px、分隔线 2.5→3.0px、字形笔画约 1.2→3.0–3.2px，总墨量约 1.8 倍，与同栏 `standard_icon_*`/`ic_more` 观感一致；开启态 accent 蓝不变（日 `#4c75da`、夜 `#5b86e5`）。
3. **字号示例图重画**：`assets/img/preview_t1.png` 改为 520×360 扁平矢量风手机（与缩略图 104×72 槽位同比例 13:9），对称圆角机身、居中听筒、规整占位条、底部三颗等距按键点、淡灰底 + 柔和投影，替换旧位图插画。

验证：Unit50 250 pass / 0 fail；Compare 重跑前六节标签为 v5.4.1，回归结果与 v5.4.0 一致（见第一至六节）；模拟器（emulator-5556）实测设置页三行值、底部说明、折叠头摘要、文章页加粗图标与 11 段自动翻译、浅/深色下新缩略图均正常。构建产物：`build/v50test/signed.apk` → `build/rss_signed_v541.apk` 与 `../锤子阅读-RSS版.apk`（19,245,277 字节，sha1 `21e53e844c059315aa2cf7148da4d9af9c8e299c`，versionCode 3018 / versionName 5.4.1；`aapt dump badging` 与模拟器 `dumpsys package com.gao.reader` 均确认 3018 / 5.4.1，设置页页脚显示「锤子阅读 · RSS 版 5.4.1」）。13.4 节中的 v5.4.0 修复版（sha1 `d9bfc92e…`）已被本版取代。

## 十五、v5.5.0 添加订阅弹窗搜索 RSS 与 AI 翻译默认关闭（2026-12-18）

版本号自 v5.4.1 / 3018 升至 **v5.5.0 / versionCode 3019**（`apktool_full/apktool.yml`、`apktool_full/AndroidManifest.xml` 的 `platformBuildVersionCode/Name`、设置页页脚「锤子阅读 · RSS 版 5.5.0」、`eval/Compare.java` 报告标签同步为 v5.5.0）。

### 15.1 添加订阅弹窗：搜索订阅源

- **弹窗改版**（`RssDialogs.showAddFeedDialog`）：单卡片内双模式。默认仍为「输入 RSS / Atom 链接，或网站地址自动发现」；点左下角「搜索订阅源」切换为搜索模式——输入框提示「输入关键词搜索订阅源」，右下按钮变「搜索」，左侧按钮变「输入链接」可切回。标题、目标文件夹（「添加到「文件夹」」）与回调逻辑不变，主页 `+`、订阅管理页 `+`、文件夹头 `+`、空状态/刷新空列表等所有入口统一生效。
- **搜索服务**（新增 `RssFeedSearch`）：调用 Feedly 公共订阅源检索接口 `GET https://cloud.feedly.com/v3/search/feeds?query=<关键词>&count=20`（应用 UA，`RssFetcher.fetch` 走既有重定向/gzip/超时逻辑）。解析 `results[]`：`feedId` 去掉 `feed/` 前缀即订阅地址，仅保留 http(s)，按地址去重，标题为空时回退为域名；`website`/`description`/`subscribers` 用于副标题。纯函数 `parse()`/`hostOf()`/`formatSubscribers()`/`subtitle()` 可在桌面单测。
- **结果列表**：卡片内 220dp 高 `ScrollView`，每行标题（15sp，单行省略）+ 副标题「域名 · 订阅数（4.2 万订阅 / 1.2 千订阅 / 58 订阅）· 描述（40 字截断）」，行间发丝分隔线、按下态 `pressBg`；状态行显示「正在搜索「关键词」…」「找到 N 个订阅源，点击直接订阅」「没有找到相关订阅源，换个关键词试试」「搜索失败：…」；键盘搜索键（IME_ACTION_SEARCH 映射到 onEditorAction）与「搜索」按钮均可触发，连续搜索用序号丢弃过期回调。
- **一键订阅**：点击结果行即以该 `url` 调用 `RssService.addFeed(ctx, url, category)`（沿用已有的地址归一化、重复订阅检测、发现与入库逻辑），成功 Toast「订阅成功：标题」并关闭弹窗、执行 `onDone`、`RssBus.notifyFeedsChanged()`；失败 Toast「订阅失败：已经订阅过该地址」等，弹窗保留可继续选择。订阅期间行点击防重入。
- **RssDialog 辅助开放**：`dp/pressBg/card/titleView/inputView/buttonRow/button/divider/show/wrapInMargin` 由 `private` 改为包内可见，供 `RssDialogs` 复用同一套锤子风格卡片与按钮。

### 15.2 AI 翻译默认关闭、点击启用

- **默认关闭**：`RssArticleActivity.load()` 中新文章初始化由「读取 `ai_tr_enabled` 偏好 && 已配置 Key」改为恒定 `trOn = false`；旧偏好值不再影响文章页，打开任何文章都不会自动翻译，必须点顶栏翻译按钮才启用（未配置 Key 时仍提示「请先在设置中配置 AI 翻译」）。`trMap` 缓存、关闭后重渲染、再开启走缓存等既有逻辑不变。
- **设置页**：「AI 翻译」折叠头摘要改为 `默认关闭 · 模型`；原「在文章页启用 AI 翻译」可点击开关改为只读提示行「在文章页点击右上角翻译按钮启用 / 默认关闭」；底部说明补充「默认关闭，在文章页点击右上角翻译按钮即可启用」。
- **图标再加粗**：`/tmp/gen_tr_icon.py` 重绘 8 个变体（日/夜 × normal/pressed × 关/开）：方框外沿 29→30、圆角 13→13.5、描边 4.3→5.0px，分隔线 3.0→3.6px，文 3.2→3.7px（横向 3.7px、点 3.4px），A 3.0→3.5px（横杠 3.3px），字形略收窄避免与边框拥挤；normal 墨量 178,885→205,626（+15%），bbox 23–84（旧 24–83），颜色与 alpha 峰值不变（日 off 黑 136/183、on `#4c75da` 136 / `#3d62c4` 183；夜 off 白、on `#5b86e5` / `#7a9ff0`）。屏幕实测笔画由 4–5px 增至约 6px（1080p，顶栏图标显示 54px）。

### 15.3 验证

- 桌面单元测试 `Unit50`：新增 `testFeedSearch()`（Feedly 响应解析/去重/前缀剥离/空标题回退/非法 scheme 过滤/坏 JSON、订阅数格式化、host 提取、副标题截断、空关键词异常、在线检索「少数派」命中 sspai），**274 项全部通过（fail=0）**。
- 模拟器（emulator-5556，1080×2160，Android 11 / API 30，5.5.0 / 3019）：
  - 订阅管理页 `+` → 弹窗默认链接模式（标题「添加订阅」、输入框提示、按钮「搜索订阅源 / 取消 / 确定」）；点「搜索订阅源」→ 提示行「输入关键词后点「搜索」查找订阅源」、按钮变「输入链接 / 取消 / 搜索」；输入 `sspai` 搜索 → 「找到 4 个订阅源，点击直接订阅」+ 4 行结果（少数派 4.2 万订阅、少数派 -- Matrix 147 订阅、少数派播客 SSPAI Podcast 278 订阅、少数派 [expanded by feedex.net] 18 订阅）；点第一行 → Toast 订阅成功、弹窗关闭、列表新增「少数派 https://sspai.com/feed · 未读 10 篇 · 更新于 刚刚」；再次搜索点同一行 → 提示「订阅失败：已经订阅过该地址」且弹窗保留；搜索 `github` → 20 个结果（The GitHub Blog 4.9 万订阅等）；搜索 `zzzzzznotexist` → 「没有找到相关订阅源，换个关键词试试」；点「输入链接」切回链接模式正常。
  - AI 翻译：写入 `ai_tr_enabled=true` + mock 配置后打开文章 id 6，mock 请求计数为 0、页面无「AI 译文」；点顶栏翻译按钮后 mock 收到 11 次 `/v1/chat/completions`（Bearer test-key、rf-model-a、max_tokens 1200、temperature 0.2），页面出现「AI 译文」；开启态图标为 accent 蓝 bbox 987,106–1041,160；设置页折叠头显示「默认关闭 · rf-model-a」，展开后首行为只读提示「在文章页点击右上角翻译按钮启用 / 默认关闭」，底部说明含「默认关闭，在文章页点击右上角翻译按钮即可启用」。
- 构建产物：`build/v50test/signed.apk` → `build/rss_signed_v550.apk` 与 `../锤子阅读-RSS版.apk`（19,249,373 字节，sha1 `e38f24ef8636ea5209c330f7dd048166aba8fc37`，versionCode 3019 / versionName 5.5.0）。

## 十六、v5.5.1 添加订阅弹窗空内容收窄（2026-12-18）

版本号自 v5.5.0 / 3019 升至 **v5.5.1 / versionCode 3020**（`apktool_full/apktool.yml`、`apktool_full/AndroidManifest.xml` 的 `platformBuildVersionCode/Name`、设置页页脚「锤子阅读 · RSS 版 5.5.1」、`eval/Compare.java` 报告标签同步为 v5.5.1）。

### 16.1 问题与修复

- **现象**：v5.5.0 弹窗内结果区 `ScrollView` 固定 220dp 且默认 VISIBLE，链接模式、搜索初始态、无结果/失败态都会预留 220dp 空白，标题在上、按钮在下，中间大片空窗。
- **修复**（`RssDialogs.showAddFeedDialog`）：
  - `scroll` 初始 `setVisibility(View.GONE)`；
  - `renderResults`：结果为空时 `resultBox` 与 `scroll` 均 `GONE`；有结果时两者 `VISIBLE`，并在 `resultBox.post(...)` 中把 `lpScroll.height` 设为 `min(dp(220), resultBox.getHeight())` 后 `scroll.setLayoutParams(lpScroll)`——少量结果（如 4 条）高度贴合内容，大量结果（20 条）封顶 220dp 可滚动；
  - `applyMode` 链接模式分支、`runSearch` 开始搜索与失败分支、`modeBtn` 切入搜索模式分支均将 `scroll` 置 `GONE`。

### 16.2 验证

- 桌面单元测试 `Unit50`：**274 项全部通过（fail=0）**。
- 模拟器（emulator-5556，1080×2160，Android 11 / API 30，5.5.1 / 3020）：
  - 链接模式弹窗：卡片 `[66,470][1014,954]`（高 484px），标题「添加订阅」`[110,514][970,605]`、输入框 `[132,638][948,754]`、按钮行 y 793–899（v5.5.0 时卡片高约 1100px、标题 y 154–245、按钮 y 1137–1149）。
  - 搜索模式初始（无结果）：卡片 `[66,330][1014,940]`（高 610px），标题 y 418–509、输入框 y 542–658、提示行「输入关键词后点「搜索」查找订阅源」y 658–740、按钮行 y 779–885，无空白占位。
  - 搜索 `sspai`（4 条）：结果区 `ScrollView [132,493][948,1098]`（高 605px），4 行结果 y 493–1098，卡片 `[66,110][1014,1204]`，底部紧贴按钮，无多余空白。
  - 搜索 `github`（20 条）：`ScrollView [132,493][948,1098]` 封顶 220dp（605px），上滑后列表正常滚动（可见「GitHub Istio Security Advisories」→「GitHub Public Timeline Feed」等）；点结果行成功订阅「GitHub Public Timeline Feed · https://github.com/byt3bl33d3r.atom · 未读 30 篇 · 更新于 刚刚」，弹窗关闭。
  - 搜索 `zzzzzznotexist`：卡片 `[66,330][1014,940]`，仅标题/输入框/提示行「没有找到相关订阅源，换个关键词试试」/按钮，无空白。
  - 切回「输入链接」模式后弹窗恢复紧凑链接布局。
- 构建产物：`build/v50test/signed.apk` → `build/rss_signed_v551.apk` 与 `../锤子阅读-RSS版.apk`（19,249,373 字节，sha1 `e7e288c38c1d0795af5cef4eb4eb2c951b74964e`，versionCode 3020 / versionName 5.5.1）。

## 十七、v5.5.2 订阅管理条目右侧操作区优化（2026-12-18）

版本号自 v5.5.1 / 3020 升至 **v5.5.2 / versionCode 3021**（`apktool_full/apktool.yml`、`apktool_full/AndroidManifest.xml` 的 `platformBuildVersionCode/Name`、设置页页脚「锤子阅读 · RSS 版 5.5.2」、`eval/Compare.java` 报告标签同步为 v5.5.2）。

### 17.1 问题

- 订阅管理页每行右侧把「未读圆点 + ⋯ 操作按钮 +（文件夹行的）折叠箭头」挤在同一水平带：圆点紧贴标题尾部、⋯ 的点击区只有约 24dp 宽且与箭头间距很小，文件夹行右侧三个元素横向排布显得紧凑，订阅行与文件夹行的 ⋯ 也不在同一竖列。

### 17.2 修改（`RssManageActivity`）

- **文件夹头 `buildFolderItem`**：
  - 未读圆点移到文件夹名称**前**（7dp 圆点 + 7dp 间距），作为状态标记而非操作项；
  - 右侧只保留两个控件：折叠箭头（28×40dp 居中）与「⋯」菜单（40×40dp 圆形按压目标 `RssDialog.pressBg(…, 20)`，两者间距 4dp）；
  - 行右内边距 12dp，文字列 `rightMargin 4dp`；「⋯」中心距屏幕右边缘 32dp。
- **订阅行 `buildFeedItem`**：
  - 未读圆点同样移到标题**前**（与文件夹头一致），标题/地址/元信息合并为一条 `titleLine`（`R.id.title` 仍保留供 `content`/`author` 的 `BELOW` 引用）；
  - 「⋯」改为 40×40dp 圆形按压目标，`body` 右内边距 12dp、居中竖排，中心距屏幕右边缘 32dp，与上方文件夹头的「⋯」**同列对齐**；
  - 标题行、URL 行、元信息行右侧留白统一 `rightMargin 48dp`，文字不再顶到操作按钮。
- **保留行为**：文件夹头整行点击折叠/展开、长按弹菜单、⋯ 弹文件夹菜单；订阅行整行点击弹订阅菜单、长按删除、⋯ 弹订阅菜单。

### 17.3 验证

- 桌面单元测试 `Unit50`：**274 项全部通过（fail=0）**。
- 模拟器（emulator-5556，1080×2160，Android 11 / API 30，5.5.2 / 3021）：
  - 文件夹头「Tech」：未读点 x 133–152（标题前）、折叠箭头「▾」x 849–926（中心 887）、「⋯」x 937–1047（中心 991）；订阅行「测试订阅源」：未读点 x 121–140、标题 x 159–915、「⋯」x 937–1047（中心 991）——文件夹头与订阅行的「⋯」中心同为 991px，形成一条操作列。
  - 点击文件夹「⋯」（991,329）弹出「文件夹「Tech」/ 添加订阅到此文件夹 / 重命名文件夹 / 删除文件夹」；点击折叠箭头（887,329）切换为「▸」并收起订阅行，再点恢复展开；点击订阅行「⋯」（991,990）弹出「编辑订阅 / 分类管理 / 删除订阅 / 复制订阅地址 / 打开网站」。
  - 像素测量：圆点与标题间距 7dp，箭头与 ⋯ 间距 4dp，⋯ 中心距右边缘 32dp，文字列右边界与 ⋯ 左边界之间留白约 22px。
- 构建产物：`build/v50test/signed.apk` → `build/rss_signed_v552.apk` 与 `../锤子阅读-RSS版.apk`（19,249,373 字节，sha1 `ff67cdb337bcd8d2542ef7b16996905a5832522a`，versionCode 3021 / versionName 5.5.2）。

## 十八、v5.5.3 分类管理迁移、搜索订阅编辑、分类排序与面板误触修复（2026-12-18）

### 18.1 需求与问题

1. **分类管理入口迁移**：订阅条目菜单里的「分类管理」挪到文件夹菜单。
2. **搜索订阅流程**：搜索结果不再点击即订阅，改为弹出「订阅编辑」（名称 / 订阅地址 / 分类），编辑确认后才真正订阅。
3. **分类排序**：订阅管理页可对分类排序，顺序持久化并同步到首页分类标签。
4. **设置页折叠回顶**：点击「AI 总结」/「AI 翻译」折叠头后页面弹回最上方。
5. **AI 总结面板误触收起**：文章页「AI 总结」展开后点击面板内容会收起，改为仅通过「收起」按钮或拖动面板顶部收起。

### 18.2 修改

- **`RssDialogs.showFeedMenu`**：移除「分类管理」项与 `hasNamedCategory` 分支，菜单固定为「编辑订阅 / 删除订阅 / 复制订阅地址 / 打开网站」（危险项索引 1）。
- **`RssManageActivity.showFolderMenu`**：菜单改为「添加订阅到此文件夹 / 分类管理 / 上移分类 / 下移分类 / 重命名文件夹 / 删除文件夹」；首项不可上移、末项不可下移（未分类文件夹仅显示「添加订阅到此文件夹 / 分类管理 / 下移分类」）；「分类管理」调用 `RssDialogs.showCategoryManager`。
- **`RssDialogs.showSubscribeEditDialog`**（新增）：搜索结果行点击后弹出三字段表单（名称 / 订阅地址 / 分类），分类行复用 `showCategoryPickerFor`；点「订阅」后后台 `RssService.addFeed`，若名称被修改再 `RssService.updateFeed` 应用自定义名称与分类；成功关闭搜索弹窗并刷新，取消/失败保留搜索弹窗可重试。搜索结果状态文案改为「点击可编辑后订阅」。
- **`RssStore`**：`DB_VERSION` 7→8；`categories` 表新增统一排序语义——`getCategories()` 先按 `position ASC` 输出持久化顺序、再追加无行分类（按首个订阅顺序）、`未分类` 仅在有订阅时显示；新增 `setCategoryOrder(List<String>)` 与 `moveCategory(cat, delta)`；`ensureCategoryRow` 允许 `未分类` 落行；`renameCategory` 保留原 position，删除分类时把 `未分类` 落在被删分类的位置；`onUpgrade(oldVersion < 8)` 按旧显示顺序回填 position。
- **`RssManageActivity.moveCategory`**：调用 `store.moveCategory(cat, ±1)` 后 `load()` 并 `RssBus.notifyFeedsChanged()`。
- **`RssFragment.collectCategories`**：改为按 `RssStore.getCategories()` 的持久化顺序过滤当前有订阅的分类，首页标签顺序随分类排序同步（`reloadFeeds`/`onResume` 时重建）。
- **`RssSettingsActivity`**：新增 `scrollRef` 与静态 `sRestoreScrollY`，所有 `recreate()`（AI 总结/翻译折叠、提示词保存/恢复默认、主题切换）前调用 `rememberScroll()`，`onCreate` 末尾 `restoreScroll()` 在内容测量完成后恢复滚动位置。
- **`RssArticleActivity`**：AI 卡片与正文不再注册点击监听；卡片头部成为拖动手柄（下滑超过阈值收起、回弹），折叠态点击头部展开；右上角按钮在展开态按状态显示「收起 / 停止 / 重试」，加载文案同步改为「点击右上角「停止」…」。
- 版本号：5.5.2 / 3021 → **5.5.3 / 3022**（`apktool.yml`、`AndroidManifest.xml` 第 2 行、设置页页脚、`Compare.java` 标签）。

### 18.3 验证

- 桌面单元测试 `Unit50`：**280 项全部通过（fail=0）**（新增 `testCategoryOrder` 6 项：排序移动与越界拒绝）。
- 模拟器（emulator-5556，1080×2160，Android 11 / API 30，5.5.3 / 3022）：
  - 设置页：上滑后点「AI 总结」折叠头（y≈362），recreate 后页面仍停留在原位置（「AI 总结」y≈511，未回到顶部）；再点「AI 翻译」折叠头（y≈720）位置同样保持（AI 翻译 y≈1744）。
  - 订阅管理：文件夹「Tech」菜单为「添加订阅到此文件夹 / 分类管理 / 下移分类 / 重命名文件夹 / 删除文件夹」；点「下移分类」后列表顺序由「Tech → 未分类」变为「未分类 → Tech」；文件夹「未分类」菜单为「添加订阅到此文件夹 / 分类管理 / 下移分类」；「分类管理」菜单列出「未分类 / Tech / ＋ 新建文件夹…」。
  - 订阅条目菜单（少数派）为「编辑订阅 / 删除订阅 / 复制订阅地址 / 打开网站」，不再含「分类管理」。
  - 搜索订阅：搜索 github → 点「The GitHub Blog」→ 弹出「订阅编辑」预填名称「The GitHub Blog」、地址 `http://githubengineering.com/atom.xml`、分类「未分类」；分类选择器选「Tech」后显示「Tech」，点「订阅」后成功入库（`feeds` 新增 id=4 `The GitHub Blog`，`categories` 中 `Tech` 行保留）。
  - 首页标签：分类排序后为「全部 / 未分类 / Tech」，与订阅管理顺序一致。
  - 文章页 AI 总结：展开后点击正文区域不收起；点击「收起」折叠为「已生成 · 点击展开」；折叠态点击头部重新展开；在头部下滑（100,1185 → 100,1420）收起面板。
- 构建产物：`build/v50test/signed.apk` → `build/rss_signed_v553.apk` 与 `../锤子阅读-RSS版.apk`（19,253,469 字节，sha1 `51d9599dbfb48d73969e8ea0d9b93ae67198156e`，versionCode 3022 / versionName 5.5.3）。

## 十九、v5.5.4 首页订阅图标换新、未读点后置、设置页折叠无闪烁、翻译模式与预览框统一（2026-12-18）

### 19.1 需求

1. 首页左上角订阅入口图标换新样式（参考截图：左下实心圆点 + 两条向右上开口的四分之一圆弧，即 RSS 订阅符号）。
2. 订阅管理页未读蓝点移到标题文字后面，消除已读行行首空白。
3. 设置页点击「AI 总结」「AI 翻译」折叠头展开/收起时界面闪烁（根因为 `recreate()` 重建整个 Activity）。
4. 设置页「AI 翻译」由单一「默认关闭」提示改为「翻译常开 / 手动启用」两档模式，文章页按模式决定是否自动翻译。
5. 设置页「主页列表字号」预览框与「文章页面字号」预览框样式不一致，统一为同一种内嵌预览面板。

### 19.2 修改

- **首页订阅图标**：`apktool_full/res/drawable-xxhdpi/account_{normal,pressed,disable}.png` 与 `drawable-night-xxhdpi/` 对应三张重绘为 RSS 符号（圆点 + 双弧，108×108，日间黑色/夜间白色，透明度沿用原图 normal 113、pressed 155、disable 60）；图标引用链 `home_account.xml → account_*` 不变，不改 smali/资源 ID。
- **未读蓝点后置**（`RssManageActivity.java`）：`buildFolderItem()` 与 `buildFeedItem()` 中 `titleLine` 改为先加 `title`（`WRAP_CONTENT` + `setMaxWidth` 限制不压右侧操作列）再加 `dot`（`leftMargin=dp(7)`，去掉原 `rightMargin`）；未读为 0 时 `INVISIBLE` 不再在行首留下 7+7dp 空白。右侧箭头/「⋯」操作列布局不变。
- **设置页折叠无闪烁**（`RssSettingsActivity.java`）：AI 总结、AI 翻译两个 section 的卡片与提示文案在 `onCreate` 中始终构建并保存引用（`aiHeaderRef/aiCardRef/aiHintRef`、`trHeaderRef/trCardRef/trHintRef`），点击折叠头只切换 `setVisibility(VISIBLE/GONE)` 并通过 `applyCollapsible()` 更新箭头 `▾/▸`，同步偏好，不再 `recreate()`；`collapsibleHeader()` 箭头加 `rss_header_arrow` tag。提示词保存/恢复默认与主题切换的 `recreate()` 保留（v5.5.3 滚动恢复仍生效）。
- **翻译模式**（`RssPrefs.java` + `RssSettingsActivity.java` + `RssArticleActivity.java`）：
  - `RssPrefs` 新增 `KEY_AI_TR_MODE`、`TR_MODE_ALWAYS/TR_MODE_MANUAL`、`aiTrMode/setAiTrMode/aiTrAlwaysOn`，默认 `manual`。
  - 设置页 AI 翻译卡片首行改为「翻译模式」分段控件「翻译常开 / 手动启用」+ 说明文案；`aiTrSummaryText()` 改为 `翻译常开 · model` / `手动启用 · model`；底部提示同步更新。
  - 文章页 `load()` 换文章重置时 `trOn = aiTrAlwaysOn && isTranslateConfigured`；`onResume()` 检测模式变化（`lastTrMode`）：切到常开则当前文章自动开启翻译，切回手动则关闭并重载；手动模式保持默认关闭、点右上角按钮启用。
- **预览框统一**（`RssSettingsActivity.java`）：`buildListPreview()` 背景改为与文章预览一致的 `dialogInputBg` 圆角 8dp、padding 16dp（去掉原 pageBg 圆角 10dp + 描边）。

### 19.3 验证

- Unit50：`RESULT pass=280 fail=0`。
- 首页图标：安装 v5.5.4 后截图核对，左上角按钮区域呈现圆点 + 双弧新图标（暗色像素与标题文字对比正常）。
- 订阅管理：UI dump 显示「未分类」文件夹标题 `[133,274][265,333]`、蓝点 `[284,294][303,313]`（紧随标题右侧），「Tech」文件夹标题 `[133,1153][227,1212]`、蓝点 `[444,938][463,957]`（订阅行同理）；未读为 0 的行首无空白。
- 设置页折叠：点击「AI 总结」折叠头（500,345）后卡片在 y≈415 出现、箭头 `▸→▾`，再点收起、无整页重建；「AI 翻译」折叠头点击同样原地展开/收起，logcat 无 Activity 重建记录。
- 翻译模式：设置页切「翻译常开」后偏好文件 `ai_tr_mode=always`，摘要显示「翻译常开 · rf-model-a」；返回文章页后标题栏按钮 `content-desc="关闭 AI 翻译"`，译文块「AI 译文」自动出现；切回「手动启用」（`ai_tr_mode=manual`）后新开文章按钮为「开启 AI 翻译」且无译文，点击按钮后才翻译。
- 预览框：设置页「主页列表字号」预览面板背景采样 `(245,245,245)` 与文章预览面板一致，圆角/内边距相同。
- Compare 重跑前六节并合并 report.md（396 行）。
- 构建产物：`build/rss_signed_v554.apk` 与 `../锤子阅读-RSS版.apk`（19,257,565 字节，sha1 `422afcc754ebc6c80224033f6c8c7d92f097df74`，versionCode 3023 / versionName 5.5.4）。

## 二十、v5.5.5 首页返回保持位置、AI 缓存持久化、按范围标已读、首页搜索入口、图标统一与文件夹默认收起（2026-12-18）

### 20.1 需求

1. 首页返回不跳顶（从文章页/订阅管理返回时保持滚动位置与已加载分页）。
2. AI 译文（`trMap`）与 AI 总结（`aiSummary`）持久化到文章行，按 AI 设置签名校验，设置未变时不重复请求。
3. 订阅管理「标为已读」支持按范围（全部订阅 / 单个分类）并二次确认。
4. 首页新增文章搜索入口（标题栏搜索按钮 → 输入关键词 → 列表过滤并显示「搜索: 关键词」标签）。
5. 主界面左上角与右上角图标统一大小、左右对称（含搜索图标由旧「加号」重画为放大镜）。
6. 订阅列表页面（订阅管理）打开时文件夹默认收起。

### 20.2 修改

- **首页返回保持位置**（`RssFragment.java`）：新增 `keepFirstPos/keepFirstTop/keepCount` 与 `captureListState()`/`resetListAnchor()`/`applyListAnchor(pos, top)`（`HeaderListView.setSelectionFromTop` 两次：即时 + `handler.post`）。`onResume()` 在 `loadedOnce` 时先 `captureListState()` 再 `reloadFeeds(true)`；`loadData(boolean first)` 在 `!first && keepFirstPos>=0 && keepCount>0` 时走 restore 分支：`limit = max(PAGE_SIZE, keepCount)` 一次取回全部已加载分页，完成后恢复首行位置；`onArticlesChanged()`、长按菜单、tab 切换、搜索/清除、分类切换、刷新等会改变列表内容的路径在重载前 `captureListState()`，切换类操作先 `resetListAnchor()`。搜索状态下点任意分类 tab 会退出搜索（`keyword=null`、`RssBus.setSearchKeyword(null)`、`buildTabs()`、重载）。
- **AI 缓存持久化**（`RssStore.java`、`RssItem.java`、`RssTranslate.java`、`RssArticleActivity.java`）：
  - DB `DB_VERSION=9`；`articles` 表新增 `tr_cache TEXT, tr_sig TEXT, ai_summary TEXT, ai_sig TEXT`，`onUpgrade` 对旧库 `ALTER TABLE` 四列（逐列 try/catch）；`readItem` 读取四列（`getColumnIndex>=0`）；`SELECT_WITH_FEED` 增加 `a.tr_cache,a.tr_sig,a.ai_summary,a.ai_sig`。
  - `RssStore.saveTranslations(id, sig, cacheJson)` / `saveAiSummary(id, sig, summary)`（均 `synchronized`，单行 UPDATE）。
  - `RssTranslate.cacheSig(url, model, prompt)`（`trim` 后 `url\nmodel\nprompt` 的 `length + ":" + hex(hashCode)`）、`paragraphsSig(List<String>)`（空/null→`"0"`；`段落数 + ":" + hex(拼接 length:hash;)`）、`encodeMap(Map<Integer,String>)`（按 key 排序 `JSONObject`，空→`""`）、`decodeMap(String)`（解析 JSON，忽略非法 key/负 key/空白值）。
  - 文章页 `load()` 计算 `trSig = cacheSig(aiTrUrl, aiTrModel, aiTrPrompt) + "|" + paragraphsSig(paras)` 与 `aiSig = cacheSig(aiUrl, aiModel, aiPrompt)`；`it.trSig`/`it.aiSig` 匹配时恢复 `trMap`（仅保留 `0<=idx<paras.size()`）与 `aiSummary`（`aiState="done"`、`aiRequested=false`、`refreshAiCard()` 显示「已生成 · 点击展开」）；`onParagraph`/`onDone` 出错分支调 `persistTranslations()`，总结成功分支调 `persistAiSummary(summary)`（后台线程写入）。
- **按范围标已读**（`RssManageActivity.java`）：标题栏完成按钮 `contentDescription="标为已读"`；`markAllRead()` 统计全部未读与各分类未读数，无未读提示「没有未读文章」，否则弹出范围菜单「全部订阅（N 篇未读）」+「仅「分类」（M 篇未读）」（仅列出有未读的分类）；选择后 `RssDialog.showConfirm` 二次确认「将 X 的 N 篇未读文章标为已读？」，确认后后台 `setAllRead(0)` 或 `setAllReadByCategory(category)`，Toast「已将…的 N 篇标为已读」，随后 `load()` + `RssBus.notifyArticlesChanged()`。
- **首页搜索入口**（smali + `RssTitleBar.java` + `RssBus.java` + `RssDialogs.java` + `RssFragment.java`）：
  - `ComponentActivity.smali` 在齿轮左侧插入 `home_search`（0x7f0701b0）按钮 `TitleBar.b(res, 1)`，监听 `ComponentActivity$16` → `a(0,5)`；`RssTitleBar.handle` 新增 `case 5` → `RssDialogs.showSearchDialog(activity, RssBus.searchKeyword(), cb)` → `RssBus.notifySearchRequested(keyword)`。
  - `RssBus` 新增 `setSearchKeyword/searchKeyword`（`trim`，空/null 视为未搜索）；`RssFragment.onSearchRequested(kw)` 设置 `keyword`、`currentCategory=null`、`resetListAnchor()`、`buildTabs()`、`loadData(false)`。
  - **修复搜索标签自清除 bug**：搜索标签曾复用 `TAB_ALL` tag，`buildTabs()` 选中它时触发 `OnCheckedChangeListener` 导致 `keyword` 被清空；新增 `TAB_SEARCH = "\u0000search"` 作为搜索标签 tag，监听器遇到 `TAB_SEARCH` 直接忽略，`buildTabsKeepingSelection()` 末位期望 tag 相应改为 `TAB_SEARCH`。
- **图标统一**（新建 `tools/v555/make_icons_v555.py`，重生成 `apktool_full/res/drawable-xxhdpi` 与 `drawable-night-xxhdpi` 的 `account_*`、`customize_*`、`search_*` 共 18 张 PNG）：
  - 三组图标字形统一为 **54×54**（像素 27..80，画布中心 (53.5,53.5)），alpha 峰值统一 **normal 136 / pressed 176 / disable 41**，日间黑色 / 夜间白色。
  - `account_*`（左上 RSS 圆点+双弧）：由原 58×58 且中心 (50.5,56.5) 偏左偏下，裁切字形 bbox 后双线性重采样 + 4×4 超采样拟合到 54×54 居中。
  - `customize_*`（右上齿轮）：原 54×56 中心 (53.5,54.5)，同样重拟合到 54×54 居中。
  - `search_*`（右侧搜索）：原为旧「加号」图形，重画为放大镜（圆环中心 (46.3,46.3) 半径 16.3、描边半宽 3.0，手柄 (57.8,57.8)→(78.0,78.0)，SDF 4×4 超采样），严格 54×54 居中。
  - `home_account.xml / home_customize.xml / home_search.xml` 选择器与资源 ID 不变，未改 smali 布局。
- **文件夹默认收起**（`RssManageActivity.java`）：新增 `knownCats`、`foldersInitialized`；首次 `load()` 将全部分类加入 `collapsed`；之后每次 `load()` 对新出现的分类（`!knownCats.contains(c)`）默认加入 `collapsed`，`knownCats` 更新为当前分类并 `collapsed.retainAll(alive)` 清理已删除分类；保留「添加订阅到此文件夹」「重命名」回调中的 `collapsed.remove(...)` 展开语义（重命名改为移除新名称 `target`）。
- **版本号**：`apktool.yml` `versionCode 3024 / versionName 5.5.5`；`AndroidManifest.xml` 头部同步；`RssSettingsActivity.java` footer「锤子阅读 · RSS 版 5.5.5」；`eval/Compare.java` 全部标签改 5.5.5。
- **临时调试日志已清理**（`RssBus.notifySearchRequested`、`RssFragment.onSearchRequested/buildTabs/loadData` 的 `RssDebug` 日志已移除）。

### 20.3 验证

- **Unit50**：`RESULT pass=313 fail=0`（新增 `testV555()` 33 项：`cacheSig` 格式/trim/url/model/prompt 敏感性、null 安全；`paragraphsSig` 空/null/稳定/格式/文本与顺序敏感；`encodeMap/decodeMap` 往返、排序、转义、空/非法输入过滤；`RssBus.setSearchKeyword/searchKeyword` trim 与空值置 null）。
- **Compare 重跑**：前六节指标与 v5.5.4 一致（gcores 96%/96%、sspai 77%/77%、engadget 100%/100%、sspai_full 94%/94%，空正文/危险残留 0/0，确定性字节一致）。
- **模拟器（emulator-5554，1080×2160，Android 11 / API 30，5.5.5 / 3024）**：
  - 图标量化（截图 `/tmp/home557.png`）：左图标 bbox `(40,108)-(90,158)` 51×51 中心 (65.0,133.0)；搜索 `(857,108)-(907,158)` 51×51 中心 (882.0,133.0)；齿轮 `(989,108)-(1039,158)` 51×51 中心 (1014.0,133.0)。三者屏幕显示尺寸一致、垂直中心一致；左图标中心距左边缘 65px，齿轮中心距右边缘 66px（视图槽 `[16,84][115,183]` 与 `[965,84][1064,183]` 中心距边缘均为 65.5px，1px 为栅格取整）；源 PNG 三组均 54×54 中心 (53.5,53.5) 峰值 136/176/41。
  - 订阅管理默认收起：进入页面「未分类」「Tech」均显示 `▸`、仅文件夹头行可见；点击「未分类」展开显示 3 个订阅（`▾`）；再次进入页面恢复全部 `▸`；页内新建文件夹 `Test555` 默认 `▸` 且原已展开的「未分类」保持 `▾`；删除测试文件夹后恢复正常。
  - 按范围标已读：打开「标为已读」菜单显示「全部订阅（10 篇未读）」「仅「未分类」（10 篇未读）」；选择单分类后确认弹窗「将「未分类」的 10 篇未读文章标为已读？」，确认后未分类未读数归零（「3 个订阅」无未读行）。
  - 首页搜索：点标题栏搜索图标（883,133）弹出「搜索文章」对话框（含清除/取消/搜索）；输入 `GitHub` 提交后出现「搜索: GitHub」标签（`[465,200][740,332]`）且列表仅含 GitHub 相关文章；点「Tech」分类退出搜索显示 Tech 文章；搜索 `Lokey` 后重开对话框预填 `Lokey`；点「清除」退出搜索。**修复了搜索标签复用 TAB_ALL 导致提交即被清空的 bug。**
  - 滚动位置保持：首页下滑到「Anthropic 与 Arm…」为第一条，点文章进入再返回，第一条仍为「Anthropic 与 Arm…」，位置未跳顶。
  - AI 缓存：文章 48「How GitHub Copilot Fusion…」进入后自动翻译/总结，DB 写入 `tr_cache` 38071 字节 / `tr_sig 94:73c1f889` / `ai_summary` 590 字节 / `ai_sig 103:e513e113`；重进已缓存文章 mock 请求数不变（95→95），重启应用后仍为 95；设置页将翻译模型切到 `rf-model-b` 后文章 8 以新模型重译，`tr_sig` 更新为 `94:2e37990a`（对应 `aiTrModel=rf-model-b` 的签名）。
- **构建产物**：`build/v50test/signed.apk` → `build/rss_signed_v555.apk` 与 `../锤子阅读-RSS版.apk`（19,269,853 字节，sha1 `06ca7f0f0c0e727b5b1ff22b2e3a9a9579dbdd0c`，versionCode 3024 / versionName 5.5.5）。

## 二十一、v5.5.6 条件请求与并发刷新、旧文章清理、缩略图磁盘缓存、死代码清理（2026-12-18）

### 21.1 需求

第二批性能与长期使用优化：订阅刷新在内容未变时避免重复下载与解析；多订阅刷新不串行等待；数据库不再无限增长；缩略图二次打开免流量；清理被替换后遗留的死代码。

### 21.2 修改

- **条件请求 / 304**（`RssFetcher.java`、`RssFeed.java`、`RssStore.java`、`RssService.java`）：
  - `RssFetcher.fetch(url, etag, lastModified)` 新增重载；有校验值时发送 `If-None-Match` / `If-Modified-Since`（仅首个请求，重定向后丢弃）；服务器 304 不再视为异常，返回 `Response{notModified=true, data=null, etag, lastModified, finalUrl}`；200 响应记录 `ETag` 与 `Last-Modified`。单参 `fetch(url)` 行为不变。
  - `RssFeed` 新增 `etag`/`lastModified` 字段与 `hasValidators()`；`RssStore` 升 `DB_VERSION=10`，`feeds` 表新增 `etag TEXT DEFAULT ''`、`last_modified TEXT DEFAULT ''`（`onCreate` 建表 + `onUpgrade oldVersion<10` 逐列 ALTER），`readFeed` 读取两列，新增 `updateFeedValidators(id, etag, lastModified)`。
  - `RssService.refreshFeed` 命中 304 时：更新 `last_update`、清理 `last_error`、刷新存储的校验值、执行保留窗口清理，返回 0，**不解析、不写文章**；200 时用响应回显的校验值（或空）覆盖旧值。
- **并发刷新**（`RssService.java`）：`refreshAll` / `refreshCategory` 统一走 `refreshBatch(ctx, feeds)`：按订阅数取 `min(4, n)` 线程的 `FixedThreadPool`，`Callable` 调 `refreshFeed(ctx, f, true)`（quiet 模式不在工作线程写 `last_error`），主线程聚合 `newCount/okFeeds/failedFeeds/lastError` 并回写失败行的 `last_error`；`shutdown` + `awaitTermination(2s)`。
- **旧文章清理**（`RssStore.java`、`RssService.java`）：新增 `KEEP_ARTICLES_PER_FEED = 200` 与 `pruneArticles(feedId, keep)`：删除该源按 `pub_time DESC, id DESC` 排序在保留窗口之外且 `read=1` 的文章（未读永不删除）；`refreshFeed` 在 200 解析后与 304 分支均调用。
- **缩略图磁盘缓存**（新建 `RssDiskCache.java`，改 `ImgLoader.java`）：`RssDiskCache` 纯 Java 实现 `key(url)`（trim 后 MD5 32 位小写十六进制）、`read(dir,key)`、`write(dir,key,data,maxBytes)`（临时文件写入后 rename，失败回退删除再 rename）、`trim(dir,maxBytes)`（超预算按 `lastModified` 从旧到新删除直至达标）；`ImgLoader` 缓存目录 `<cacheDir>/img_cache`，磁盘键为 `MD5(url + "|" + reqW + "x" + reqH)`，内存未命中先读磁盘、未命中才 `fetchBytes` 并写盘（预算 24MB）。
- **死代码清理**（`RssPrefs.java`）：移除被 v5.5.4 翻译模式取代的 `KEY_AI_TR_ENABLED`、`aiTrEnabled()`、`setAiTrEnabled()`；`cleanupLegacy()` 顺带删除旧偏好 `ai_tr_enabled`。
- **版本号**：`apktool.yml`、`AndroidManifest.xml` 头部、`RssSettingsActivity` 页脚、`eval/Compare.java` 全部同步为 **3025 / 5.5.6**。

### 21.3 验证

- **Unit50**：`RESULT pass=348 fail=0`（新增 `testV556()` 35 项：`RssDiskCache.key` 格式/MD5 基准值/trim/区分大小写与空值、`write/read` 往返、目录自动创建、覆盖写、无 `.tmp` 残留、空/超预算/空目录拒绝、`trim` 按时间淘汰旧文件与预算边界、`write` 触发目录裁剪、`RssFeed.hasValidators()` 组合、`RssFetcher.Response` 默认值、保留窗口常量与清理规则镜像）。
- **Compare 重跑**：前六节指标与 v5.5.5 一致（仅版本标签变为 v5.5.6，diff 仅版本号差异）。
- **模拟器（emulator-5554，1080×2160，Android 11 / API 30，5.5.6 / 3025）**：
  - **数据库升级**：`PRAGMA user_version` 9 → **10**；`PRAGMA table_info(feeds)` 出现 `etag TEXT DEFAULT ''`、`last_modified TEXT DEFAULT ''`；既有订阅 `etag/last_modified` 为空串。
  - **首次刷新（200）**：mock `http://10.0.2.2:8765/feed.xml` 返回 `ETag: "v1"`，下拉刷新后 DB `feeds.id=1` 的 `etag='"v1"'`，请求日志 `If-None-Match=None -> 200`；mock 变为 `ver=2 / ETag "v2"` 后刷新收到 `If-None-Match="v1" -> 200`，新文章「v556 新增文章三」入库，`etag='"v2"'`。
  - **条件刷新（304）**：再次下拉，日志 `GET /feed.xml If-None-Match="v2" -> 304`，DB `last_update` 更新、`last_error` 为空、文章数不变（10）。mock 日志中 304 请求 0 字节响应体。
  - **并发刷新**：临时加入两个各延迟 1.5s 的慢速源（slow1/slow2）后下拉刷新，mock 日志 `slow1 start 1797609257.23`、`slow2 start 1797609257.51`、`slow1 done 1797609258.74 (1.51s)`、`slow2 done 1797609259.02 (1.51s)`——两个慢源并行在途（起点相差 0.28s，总耗时约 1.8s，串行则需 ≥3.0s）；同一批 6 个订阅全部成功（`okFeeds=6`，无 `last_error`）。测试后已删除慢速订阅与相关文章。
  - **旧文章清理**：向 feed 1 插入 250 条 `read=1` 的旧文章（总计 260 条：3 条未读 + 257 条已读）后触发 304 刷新，清理后 `count=200`，其中未读 3 条全部保留（`sum(read=0)=3, sum(read=1)=197`），最新 3 条未读「v556」文章均在，最旧保留文章 pub_time 处于窗口边界内。
  - **缩略图磁盘缓存**：切到「Tech」分类后 mock 日志仅出现 `GET /pic1.png -> 200 (2163B)` 与 `GET /pic2.png -> 200 (2158B)`；`/data/data/com.gao.reader/cache/img_cache/` 生成两个文件 `7f4c51618c1c305b63d50e1a7786e858`（2163B，= MD5(`http://10.0.2.2:8765/pic1.png|286x198`)）与 `f858ef60ae7f1f91856ef96984fd809f`（2158B）。force-stop 重启应用并再次进入「Tech」：mock 日志无任何 `/pic*` 请求，文件 mtime 保持 `23:55:45` 不变，截图缩略图区域仍有图像像素（三行 254 / 5907 / 5907 非白像素），说明缩略图直接从磁盘缓存渲染。
  - **死代码清理**：`RssPrefs` 中已无 `aiTrEnabled/setAiTrEnabled/KEY_AI_TR_ENABLED` 引用，全工程 grep 为 0；`cleanupLegacy` 会移除遗留 `ai_tr_enabled`（模拟器偏好文件中的旧键已被清掉）。
- **构建产物**：`build/rss_signed_v556.apk` 与 `../锤子阅读-RSS版.apk`（19,269,853 字节，sha1 `00de70f28a4e8b874478b01a9f35280369852f5d`，`aapt dump badging`：`versionCode='3025' versionName='5.5.6'`）。

## 二十二、v5.5.7 OPML 导入导出、首页分类未读角标、后台定时刷新（2026-12-19）

### 22.1 需求

第二批剩余三项优化全部落地：订阅数据可导出 / 迁移（OPML）；首页分类标签直观显示未读数量；支持按间隔在后台自动检查订阅更新。

### 22.2 修改

- **OPML（新建 `RssOpml.java`）**：纯 Java 实现，`orderedFeeds(ctx)` 按分类标签顺序排列订阅；`buildXml(feeds, now)` 生成 OPML 2.0（默认分组订阅置于 body 顶层、命名分类包成 folder outline，标题/属性做 XML 转义，空标题回退为 URL）；`parseXml(xml)` 大小写不敏感读取 `outline/xmlUrl/text/title/htmlUrl`，最近的无 `xmlUrl` 祖先 outline 作为分类，支持嵌套、BOM、`feed://` 转 `http://`、scheme 小写化、同 URL 去重、非 http(s) 跳过，空/非法输入抛出 `IllegalArgumentException`；`importInto(ctx, entries)` 已存在 xmlUrl 跳过，返回 added / skipped / failed 计数。
- **后台定时刷新**：新建 `RssAutoRefresh.java`（间隔选项 关闭 / 30 分钟 / 1 小时 / 6 小时 / 24 小时，`setInexactRepeating(ELAPSED_REALTIME_WAKEUP)` + `FLAG_IMMUTABLE` 广播闹钟，关闭时 `cancel`）与 `RssRefreshReceiver.java`（`goAsync()` 后台线程调用 `RssService.refreshAll`，记录 `last_auto_refresh` 时间与摘要，主线程 `notifyFeedsChanged/notifyArticlesChanged`）；`AndroidManifest.xml` 注册 `RssRefreshReceiver`（`exported="false"`）；`RssPrefs` 新增 `KEY_AUTO_REFRESH_MINUTES / KEY_LAST_AUTO_REFRESH / KEY_LAST_AUTO_REFRESH_SUMMARY` 及读写方法。
- **首页分类未读角标（`RssFragment.java`、`RssStore.tabLabel`）**：新增 `tabUnread` / `totalUnread` 状态与 `queryUnreadCounts`（各分类 `unreadCountInCategory`，合计即全部未读）；`reloadFeeds` 与 `loadData` 后台线程同步刷新计数，标签显示为「全部 (N)」「分类 (N)」（计数为 0 时不显示），`refreshTabLabels` 原地改字不重建标签、不打断选中态；`onCreateView` 重新武装定时闹钟。
- **设置页（`RssSettingsActivity.java`）**：
  - 新增「订阅数据」卡片：「导出订阅」经 SAF `ACTION_CREATE_DOCUMENT` 另存为 `rss-subscriptions-yyyyMMdd-HHmm.opml`，后台写入并通过 `ContentResolver` 输出；「导入订阅」经 `ACTION_OPEN_DOCUMENT` 选文件（限 5MB），后台解析、导入并 Toast 结果；若新增订阅则后台 `RssService.refreshAll` 拉取文章后通知首页刷新。
  - 新增「后台刷新」卡片：「后台定时刷新」行显示当前档位，点击弹出带 ✓ 的单选菜单，切换即保存偏好并重新调度闹钟；下方提示显示「上次自动刷新：MM-dd HH:mm（摘要）」。
  - 修正 SAF requestCode 为低 16 位（`0x5501 / 0x5502`，原 `0x7e5501` 被 support `FragmentActivity.startActivityForResult` 以 “Can only use lower 16 bits for requestCode” 拒绝）。
  - 页脚更新为 5.5.7，`onCreate` 时调用 `RssAutoRefresh.schedule`。
- **版本号**：四处同步为 **3026 / 5.5.7**（`apktool.yml`、`AndroidManifest.xml` 头部、`RssSettingsActivity` 页脚、`eval/Compare.java`）。

### 22.3 验证

- **Unit50**：`RESULT pass=407 fail=0`（新增 `testV557()` 59 项：`escape` / `normalizeUrl`、`buildXml` 转义/顶层与文件夹结构/空 URL 跳过/`dateCreated`、OPML 往返解析、嵌套最近文件夹、大小写属性、BOM、去重、非 http 跳过、空/非法输入异常、`RssStore.tabLabel`、`RssAutoRefresh` 间隔与标签映射）。
- **Compare 重跑**：前六节指标与 v5.5.6 完全一致（仅版本标签变为 5.5.7）。
- **模拟器（emulator-5554，1080×2160，Android 11 / API 30，5.5.7 / 3026）**：
  - **首页未读角标**：冷启动标签为 `全部 (5)`、`未分类 (2)`、`Tech (3)`（与 DB `unreadCountInCategory` 一致）；切到 Tech 点开一篇文章返回后标签变为 `全部 (4)`、`Tech (2)`，DB `feed1 unread 3→2`，原地更新且不跳顶。
  - **OPML 导出**：设置页底部可见「订阅数据 / 后台刷新」卡片与 5.5.7 页脚；点「导出订阅」弹出系统保存界面，默认文件名 `rss-subscriptions-20261219-0008.opml`，点 SAVE 返回后 `/sdcard/Download/` 生成 866 字节文件：3 个顶层 `type="rss"` outline + `Tech` 文件夹包 1 个订阅，标题/URL/`htmlUrl`/日期齐全、XML 转义正确。
  - **OPML 导入**：准备含「已存在订阅 + 未分类新订阅 + 导入测试文件夹新订阅」的 `test_import_557.opml`，经选择器导入后 Toast「已导入 2 个订阅，跳过 1 个已存在」；DB 新增 `id=7 未分类`、`id=8 导入测试`，已存在的 `feed.xml` 未重复；随后的并发刷新对 3 个 mock 源发条件请求，新源各入库 2 篇文章；返回首页标签更新为 `全部 (9)`、`未分类 (5)`、`Tech (2)`、`导入测试 (2)`。另选 `test557.txt` 导入时提示「文件中没有可导入的订阅」，DB 无变化、无崩溃。
  - **后台定时刷新**：点「后台定时刷新」弹出 `✓ 关闭 / 每 30 分钟 / 每 1 小时 / 每 6 小时 / 每 24 小时`，选「每 1 小时」后偏好 `auto_refresh_minutes=60`，`dumpsys alarm` 出现 `ELAPSED_WAKEUP` 条目（tag `com.smartisan.reader.rss.action.AUTO_REFRESH`、`repeatInterval=3600000`）；root `am broadcast` 触发 `RssRefreshReceiver` 后 mock 日志显示 3 个 mock 源均带 `If-None-Match="v1"` 得到 **304**，全部订阅 `last_update` 更新，偏好写入 `last_auto_refresh=1797610707756`、`last_auto_refresh_summary=更新 0 篇`；重新进入设置页提示「上次自动刷新：12-19 00:18（更新 0 篇）」；改回「关闭」后偏好归 0、`dumpsys alarm` 中该条目数 0、页面显示「关闭」。
  - 验证结束后已清理测试订阅 / 分类 / 文章（恢复 4 订阅 62 篇文章）、下载目录测试文件与 `last_auto_refresh` 偏好，重启应用首页 `全部 (4) / 未分类 (2) / Tech (2)` 正常、无崩溃。
- **构建产物**：`build/rss_signed_v557.apk` 与 `../锤子阅读-RSS版.apk`（19,278,045 字节，sha1 `fcb3b7a6fda96681ca0667d69f32975105d9849d`，`aapt dump badging`：`versionCode='3026' versionName='5.5.7'`）。

## 二十三、v5.5.8 文章页快捷调字号、首页「只看未读」、设置页存储管理、开机恢复定时刷新与联网预检（2026-12-19）

### 23.1 需求

对前一轮列出的候选项按优先级取 1、2、4、5 落地：文章页内直接调字号；首页按未读筛选文章；设置页提供缓存/数据清理入口；后台定时刷新在重启后可恢复、离线时不再产生无效失败。

### 23.2 修改

- **文章页快捷调字号**（`RssDialogs.java`、`RssArticleActivity.java`）：
  - `showArticleMenu` 新增「字号」菜单项，点击弹出带 ✓ 的二级菜单（标题「文章字号」，选项即 `RssPrefs.FONT_LABELS`：特小 / 小 / 标准 / 大 / 特大，✓ 位于 `RssPrefs.fontIndex(articleFontClass)`）；选择即写入 `setArticleFontClass` 并 Toast「文章字号：X」。
  - `RssArticleActivity.applyFontSizeNow()`（public）：重新读取 `renderedSignature()` 同步 `renderedSig` 与 `fontClass` 后调用 `reload()` 原地重渲染当前文章，不退出文章页、不重新拉取正文；在首页长按菜单改字号只保存设置（下次进入或 `onResume()` 检测签名变化后生效）。
- **首页「只看未读」筛选**（`RssStore.java`、`RssFragment.java`）：
  - `RssStore.getArticles(feedId, category, keyword, limit, offset, unreadOnly)` 新增重载（旧 5 参签名委托为 `unreadOnly=false`），`unreadOnly` 为真时 WHERE 追加 `AND IFNULL(a.read,0)=0`。
  - `RssFragment` 在 `fragment_explorer` 标签栏右端固定 56×48dp「未读」TextView（`ALIGN_PARENT_RIGHT` + 与 `explorer_header_scrollview` 顶对齐，同时把标签滚动区 `rightMargin` 设为 56dp）；未选 `RssColors.titleRead`，选中 `RssColors.accent` + 加粗，`contentDescription` 在「只看未读：关闭 / 已开启」间切换，背景 `RssColors.pageBg` 与标签栏同色（适配夜间模式）。
  - 点击切换后 `unreadOnly = !unreadOnly`、`resetListAnchor()`、`loadData(false)`；`loadData` / `loadMore` 的查询均传入该标志（与分类、搜索、分页组合生效）。
  - `showEmptyState()` 新增未读空态（「没有未读文章 / 当前范围内的文章都已读完，可关闭「未读」筛选查看全部。/ 查看全部」），点击按钮关闭筛选并重载列表。
- **设置页「存储管理」**（`RssDiskCache.java`、`ImgLoader.java`、`RssStore.java`、`RssSettingsActivity.java`）：
  - `RssDiskCache` 新增纯 Java 方法 `size(File)`（目录内常规文件总字节）、`clear(File)`（删除目录内文件、保留目录、返回删除数）、`formatSize(long)`（`0 B` / `812 B` / `1.5 KB` / `4.5 MB`，`Locale.US` 保留 1 位小数）。
  - `ImgLoader` 新增 `diskCacheBytes(Context)` 与 `clearCache(Context)`（清空内存 `LruCache` 并删除 `img_cache` 磁盘文件，返回释放字节）。
  - `RssStore` 新增 `countReadArticles()`、`deleteReadArticles()`（`DELETE FROM articles WHERE IFNULL(read,0)=1`，删除后 `VACUUM` 收缩文件）与 `databaseBytes(Context)`。
  - 设置在「订阅数据」与「后台刷新」之间新增「存储管理」卡片：「图片缓存」行后台计算 `img_cache` 体积，点击弹确认「将删除 X 缩略图缓存，再次浏览时会重新下载。」→ 后台清理，行值更新为「0 B」并 Toast「已清空图片缓存（X）」；「清理已读文章」行显示「N 篇 / 无」，点击弹确认「将删除 N 篇已读文章（未读文章不受影响），此操作不可恢复。」→ 后台清理、行值变「无」、Toast「已清理 N 篇已读文章」并 `RssBus.notifyArticlesChanged()`；下方说明 hint。页脚更新为 5.5.8。
- **开机恢复定时刷新 + 联网预检**（新建 `RssBootReceiver.java`，改 `RssRefreshReceiver.java`、`AndroidManifest.xml`）：
  - `RssBootReceiver` 接收 `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` / `QUICKBOOT_POWERON` 并调用 `RssAutoRefresh.schedule(ctx)`（幂等：间隔为 0 时取消、非 0 时重建闹钟）。
  - `AndroidManifest.xml` 新增 `<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>` 与 `<receiver RssBootReceiver android:enabled="true" android:exported="true">`（上述三个 action 的 intent-filter）。
  - `RssRefreshReceiver.isNetworkAvailable(Context)`（public static）：API 23+ 用 `getActiveNetwork()` + `NetworkCapabilities.NET_CAPABILITY_INTERNET`，低版本用 `NetworkInfo.isConnected()`，服务为空或异常时 fail open 返回 true，null context 返回 false。
  - `onReceive` 在后台线程刷新前先判断网络：离线时只写入 `last_auto_refresh` 与 `last_auto_refresh_summary="未联网，已跳过"` 后返回，不访问任何订阅、不写 `last_error`。
- **版本号**：四处同步为 **3027 / 5.5.8**（`apktool.yml`、`AndroidManifest.xml` 头部、`RssSettingsActivity` 页脚、`eval/Compare.java` 全部版本标签）。

### 23.3 验证

- **Unit50**：`RESULT pass=441 fail=0`（新增 `testV558()` 34 项：5 档字号标签与 class 往返 / 越界 clamp / 未知值回退标准；`RssDiskCache.formatSize` 0、负值、812 B、1023 B、1 KB、1.5 KB、4321 B→4.2 KB、1 MB、24 MB；`RssDiskCache.size/clear` 缺目录、null、写入 100+250 字节求和 350、清理返回 2、清后 0 B、目录保留、空目录二次清理返回 0；`isNetworkAvailable(null)==false`；`RssBootReceiver` 类可加载）。
- **Compare 重跑**：前六节指标与 v5.5.7 完全一致（仅版本标签变为 v5.5.8）。
- **模拟器（emulator-5554，1080×2160，Android 11 / API 30，5.5.8 / 3027）**：
  - **首页「只看未读」**：标签栏右端出现固定「未读」按钮（bounds `[926,200][1080,332]`，contentDescription「只看未读：关闭」）；点击后按钮变主题蓝并加粗，列表从 62 篇收窄为 4 篇未读（与 DB `read=0` 的 id 58/59/60/61 一致）；点「Tech (2)」仅显示该分类 2 篇未读；点开「v556 文章一」阅读返回后 Tech 列表仅剩「v556 文章二」，标签变为 `全部 (3) / Tech (1)`；读完文章二返回后该分类未读清空，显示空态「没有未读文章 / 当前范围内的文章都已读完，可关闭「未读」筛选查看全部。/ 查看全部」；点「查看全部」（`[391,1259][688,1391]`）后「未读」按钮恢复灰色、Tech 列出全部 10 篇文章。
  - **文章页快捷调字号**：文章页右上「更多」菜单末项新增「字号」（`[110,1300][970,1441]`）；进入二级菜单显示 5 档且初始 ✓ 在「特大」（文章字号未显式设置时回退到列表字号 `screen-xxl`）；选「大」→ Toast「文章字号：大」、`article_font_class=screen-xl`，页面原地重排（标题/正文字号明显变小，未退出文章页，无崩溃）；再次打开菜单 ✓ 位于「大」，改选「标准」→ `article_font_class` 为空串（标准），页面继续原地重排为更小字号。
  - **设置页「存储管理」**：卡片初始显示「图片缓存 4.2 KB」（设备 `img_cache` 两文件合计 4321 字节）与「清理已读文章 60 篇」（DB 62 篇中 `read=1` 60 篇）；点「图片缓存」弹确认「清空图片缓存 / 将删除 4.2 KB 缩略图缓存，再次浏览时会重新下载。」→ 确定后 Toast「已清空图片缓存（4.2 KB）」、行值变「0 B」、`img_cache` 文件数 0；点「清理已读文章」弹确认「将删除 60 篇已读文章（未读文章不受影响），此操作不可恢复。」→ 确定后 Toast「已清理 60 篇已读文章」、行值变「无」、DB 文章 62 → 2（仅剩 2 篇未读，`read=1` 计数 0）。
  - **开机恢复定时刷新**：`dumpsys package` 显示 `RssBootReceiver` 3 个 intent-filter 且 `RECEIVE_BOOT_COMPLETED: granted=true`；设置「每 1 小时」→ `auto_refresh_minutes=60`、`dumpsys alarm` 出现 `AUTO_REFRESH`（`ELAPSED_WAKEUP`，`repeatInterval=3600000`）；`am force-stop` 后该 alarm 计数 1 → 0（模拟重启后系统清空闹钟）；root 广播 `BOOT_COMPLETED` 给 `RssBootReceiver` 后计数恢复为 1（重新调度成功）。
  - **联网预检**：`svc wifi disable; svc data disable` 后 `dumpsys connectivity` 为 `Active default network: none`；广播 tick 后偏好 `last_auto_refresh_summary=未联网，已跳过`、`last_auto_refresh` 更新，4 个订阅的 `last_update` 与 `last_error` 保持原值；`svc wifi enable; svc data enable` 恢复网络（默认网络 103）后再次 tick 正常进入刷新流程（mock 日志 `If-None-Match="v1" -> 304`、摘要「更新 48 篇」），离线拦截未误伤在线路径。
  - **收尾恢复**：恢复测试前数据库备份（4 订阅 62 篇文章、58 已读）、还原偏好（删除测试产生的 `article_font_class` / `last_auto_refresh` / `last_auto_refresh_summary`，`auto_refresh_minutes=0`）并重启：首页 `全部 (4) / 未分类 (2) / Tech (2)` 正常、「未读」按钮为关闭态、`dumpsys alarm` 中 `AUTO_REFRESH` 计数 0。
- **构建产物**：`build/rss_signed_v558.apk` 与 `../锤子阅读-RSS版.apk`（19,286,237 字节，sha1 `7e61c69afdfac28dab66beb474b9dd2839f68ffb`，`aapt dump badging`：`versionCode='3027' versionName='5.5.8'`，含 `RECEIVE_BOOT_COMPLETED`；签名证书沿用 `CN=SmartisanReaderRSS`）。

## 二十四、v5.5.9 更换包名为 `com.bbbbqaq.smartisan.reader`（2026-12-19）

### 24.1 需求

将应用包名由原逆向保留的 `com.gao.reader` 更换为 `com.bbbbqaq.smartisan.reader`。

### 24.2 修改

- **`apktool_full/AndroidManifest.xml`**：`package="com.bbbbqaq.smartisan.reader"`；FileProvider `android:authorities` 同步为 `com.bbbbqaq.smartisan.reader.fileprovider`；头部 `platformBuildVersionCode="3028" platformBuildVersionName="5.5.9"`。各 Activity / Receiver / Application 的类名（`com.smartisan.reader.*`、`com.smartisan.reader.rss.*`）保持不变，仅应用包名（applicationId）变更。
- **smali 内硬编码旧包名的 5 处同步替换**：
  - `smali/com/smartisan/reader/fragments/AccountSettingFragment.smali` 两处 `"com.gao.reader.fileprovider"` → `"com.bbbbqaq.smartisan.reader.fileprovider"`（与新 authority 一致，否则 FileProvider 取 URI 会失败）。
  - `smali/com/smartisan/reader/utils/u.smali` 通知渠道 ID `"com.gao.reader.notification.channel"` → `"com.bbbbqaq.smartisan.reader.notification.channel"`。
  - `smali/com/smartisan/updater/c.smali` 中按包名判断返回引导链接的 `"com.gao.reader"` → 新包名（保持原行为分支）。
  - `smali/com/bytedance/a/a/a.smali` 静态字段 `c="com.gao.reader"`（push 模块读取的包名）→ 新包名。
  - 全工程（除 `original/` 与上次构建缓存 `build/`）已无 `com.gao.reader` / `com/gao/reader` 残留。
- **版本号四处同步为 3028 / 5.5.9**：`apktool.yml`、`AndroidManifest.xml` 头部、`RssSettingsActivity` 页脚（`锤子阅读 · RSS 版 5.5.9`）、`eval/Compare.java` 全部版本标签。
- `rss_src` 内无需改包（自定义代码位于 `com.smartisan.reader.rss`，资源 R 类为 `com.smartisan.reader.R`；`getIdentifier(..., getPackageName())` 与 `getPackageName()` 均动态取新包名）。

### 24.3 验证

- **构建产物**：`build/rss_signed_v559.apk` = `../锤子阅读-RSS版.apk`（19,286,237 字节，sha1 `6f294bd6bb69ddbdb3d7a9130b1749e804326855`）；`aapt dump badging`：`package: name='com.bbbbqaq.smartisan.reader' versionCode='3028' versionName='5.5.9'`，launchable-activity `com.smartisan.reader.activities.MainActivity_`；`xmltree` 确认 `package` 与 provider `authorities="com.bbbbqaq.smartisan.reader.fileprovider"`；签名证书不变（`CN=SmartisanReaderRSS`）。
- **Unit50**：`RESULT pass=441 fail=0`（源码仅页脚文案变更，无回归）。
- **Compare 重跑**：前 74 行指标与 v5.5.8 完全一致（仅版本标签变为 v5.5.9），已合并回 `eval/report.md`。
- **模拟器（emulator-5554，1080×2160，Android 11 / API 30）**：
  - `adb install -r` 成功（新包与旧 `com.gao.reader` 并存），`dumpsys package com.bbbbqaq.smartisan.reader`：`userId=10132`、`versionCode=3028 versionName=5.5.9`、`ContentProvider Authorities: [com.bbbbqaq.smartisan.reader.fileprovider]`、`Receiver Resolver Table` 中 `RssBootReceiver` 绑定到新包名的 `BOOT_COMPLETED / MY_PACKAGE_REPLACED / QUICKBOOT_POWERON`；`cmd package resolve-activity` 返回 `com.bbbbqaq.smartisan.reader/com.smartisan.reader.activities.MainActivity_`。
  - **数据迁移**（模拟器 root 手动迁移，非应用内逻辑）：将 `/data/data/com.gao.reader` 的 `databases/rss_reader.db`（4 订阅 / 62 篇 / 58 已读）与 `shared_prefs/rss_prefs.xml` 复制到 `/data/data/com.bbbbqaq.smartisan.reader/` 并 `chown u0_a132`，启动后首页正常显示 `全部 (4) / 未分类 (2) / Tech (2)` 与 4 个未读点。
  - **功能冒烟**：打开文章页正常（标题、正文、蓝色 AI 翻译图标、右上「…」按钮均渲染，`getIdentifier(..., getPackageName())` 在新包名下有效）；设置页滚动到底部显示「存储管理：图片缓存 0 B / 清理已读文章 59 篇」（含刚读一篇）、「后台刷新：关闭」、页脚「锤子阅读 · RSS 版 5.5.9」；首页「未读」开关可切换，DB 未读 4 篇一致。
  - 测试后恢复文章 id=60 为未读（DB 回到 62 篇 / 58 已读），并重启应用确认首页正常。

### 24.4 注意事项

- 更换包名后为新的应用身份：真机上需重新安装，原 `com.gao.reader` 的数据目录（订阅、已读状态、偏好设置）无法被新包直接读取，需先卸载或用 OPML 导出/导入迁移；模拟器上已通过 root 复制数据库与偏好完成迁移验证。
- 旧的 `com.gao.reader` 应用仍保留在模拟器中，未卸载。

## 二十五、v5.6.0 设置页底部新增「关于」模块（2026-12-19）

### 25.1 需求

设置界面最下方新增「关于」模块，展示产品图标、产品名与 slogan「优雅阅读永不过时」。

### 25.2 修改

- **`rss_src/com/smartisan/reader/rss/RssSettingsActivity.java`**：
  - 在「后台刷新」说明文字之后、页脚之前新增 `sectionHeader("关于", …)`（沿用蓝色竖条 + 加粗标题）与一张标准白色圆角卡片（`card(cardPad)`，夜间随 `RssColors.cardBg` 变深色）。
  - 卡片内容为垂直居中布局（`aboutBox`，`Gravity.CENTER_HORIZONTAL`，内边距 16/18dp）：
    - 产品图标：`ImageView` 64dp×64dp，`roundedLauncherIcon(sizePx, dp(14))` 用 `R.mipmap.ic_reader_launcher` 解码 → 按尺寸缩放 → `BitmapShader` + `Canvas.drawRoundRect` 生成 14dp 圆角图标（全 API 兼容，不依赖 API 21 Outline），绘制后回收临时 Bitmap；`contentDescription="锤子阅读图标"`。
    - 产品名「锤子阅读」：17sp、`RssColors.title`、伪加粗，图标下 12dp。
    - slogan「优雅阅读永不过时」：13sp、`RssColors.meta`，产品名下 6dp。
  - 页脚文案更新为「锤子阅读 · RSS 版 5.6.0」。
- **版本号四处同步为 3029 / 5.6.0**：`apktool_full/apktool.yml`、`AndroidManifest.xml` 头部、`RssSettingsActivity` 页脚、`eval/Compare.java` 全部版本标签。

### 25.3 验证

- **Unit50**：`RESULT pass=441 fail=0`（纯 UI 改动，无回归）。
- **Compare 重跑**：前 74 行指标与 v5.5.9 除版本标签外零差异，已合并回 `eval/report.md`。
- **模拟器（emulator-5554，1080×2160，Android 11 / API 30）**：
  - 同包名覆盖安装 `adb install -r` 成功（数据库未丢：设置页仍显示「清理已读文章 58 篇」，4 订阅 / 62 篇保持原样）；`dumpsys package`：`versionCode=3029 versionName=5.6.0`。
  - 浅色模式滚到设置页底部：UI dump 显示 `关于 [85,1240][163,1294]`、`锤子阅读 [448,1619][632,1682]`、`优雅阅读永不过时 [400,1699][680,1747]`、页脚 `锤子阅读 · RSS 版 5.6.0 [0,1841][1080,2028]`；截图确认 64dp 圆角启动图标（爱因斯坦书封）居中显示，图标 → 产品名 → slogan 层次清晰，卡片圆角与页面其他卡片一致。
  - 深色模式（主题切「深色」）：卡片背景变 `#232323`、产品名白色、slogan 灰色，白色圆角图标在深色卡片上清晰可见；验证后切回「跟随系统」，偏好 `theme_mode=system`。
- **构建产物**：`build/rss_signed_v560.apk` = `../锤子阅读-RSS版.apk`（19,286,237 字节，sha1 `b7766b5299f65cbdc92681376919d8587b9c66cd`，`package='com.bbbbqaq.smartisan.reader' versionCode='3029' versionName='5.6.0'`，签名证书 `CN=SmartisanReaderRSS` 不变）。

## 二十六、v5.6.1 去掉设置页页脚、关于卡片产品名改为含版本号（2026-12-19）

### 26.1 需求

去掉设置界面最底部的页脚文案「锤子阅读 · RSS 版 5.6.0」，并把关于卡片图标下的产品名改成这段被去掉的文案。

### 26.2 修改

- **`rss_src/com/smartisan/reader/rss/RssSettingsActivity.java`**：
  - 删除页脚 `footer` TextView 及其 `content.addView(footer, …)` 代码块。
  - `aboutName` 文案由「锤子阅读」改为「锤子阅读 · RSS 版 5.6.1」（仍为 17sp 加粗、`RssColors.title`、居中）。
  - 关于卡片成为页面最后一个视图，`cardLp(padH, 0)` 增加 `bottomMargin = dp(24)` 保留原页脚留下的底部留白。
- **版本号三处源码/配置同步为 3030 / 5.6.1**：`apktool_full/apktool.yml`、`AndroidManifest.xml` 头部；版本文案在关于卡片产品名一处体现；`eval/Compare.java` 全部版本标签 5.6.0 → 5.6.1。

### 26.3 验证

- **Unit50**：`RESULT pass=441 fail=0`；Compare 重跑前 74 行除版本标签外零差异，已合并回 `eval/report.md`。
- **模拟器（emulator-5554，1080×2160，Android 11）**：
  - 覆盖安装 `versionCode=3030 / versionName=5.6.1` 成功，数据保持（设置页仍显示 图片缓存 0 B / 清理已读文章 58 篇）。
  - 滚至设置页底部 UI dump 仅有 `关于 [85,1361][163,1415]`、`锤子阅读 · RSS 版 5.6.1 [305,1740][775,1803]`、`优雅阅读永不过时 [400,1820][680,1868]`，原页脚「锤子阅读 · RSS 版 5.6.0」已不存在；截图确认图标、产品名（含版本）、slogan 居中排布，卡片底部留白正常。
- **构建产物**：`build/rss_signed_v561.apk` = `../锤子阅读-RSS版.apk`（19,286,237 字节，sha1 `aa12f8768bb124f814e3202ff00fee8a57791267`，`package='com.bbbbqaq.smartisan.reader' versionCode='3030' versionName='5.6.1'`，签名证书 `CN=SmartisanReaderRSS` 不变）。

## 二十七、v5.6.2 首页无订阅空态按钮改用界面统一的强调色扁平按钮（2026-12-19）

### 27.1 需求

没有任何订阅时，首页空态的「添加订阅」按钮沿用旧版 Smartisan `ShadowButton + SmallButton.Standard`（灰色描边小药丸 + 旧阴影），与 RSS UI 的扁平、强调色风格不统一，需要调整。

### 27.2 修改

- **`rss_src/com/smartisan/reader/rss/RssFragment.java`**：
  - 新增 `styleStateActionButton()`，在 `onCreateView` 里 `setStateView(stateView)` 之后调用，取 `stateView.findViewById(R.id.refresh_btn)`。
  - 若是 `smartisan.widget.ShadowButton`：先 `setShadowEnabled(false)`（关闭 `ShadowDrawableHelper` 对自定义背景的旧阴影 9-patch 包装）与 `setShadowEnable(false)`（关闭文字阴影），再替换背景。
  - 新背景 `StateListDrawable`：常态 `RssColors.accent(ctx)`（浅色 `#4c75da` / 深色 `#5b86e5`），按下/聚焦态 `#3c63c4`（浅）/ `#4a72ce`（深），圆角 4dp — 与文章页失败重试按钮 `RssArticleActivity.buildButtonBg()` 完全一致。
  - 文字：白色 `RssColors.onAccent`、15sp、取消粗体、`setShadowLayer(0)`、`setAllCaps(false)`；内边距 20dp/10dp、最小高度 40dp、居中。按钮 id 不变，StateView 的文本更新与点击监听（`f7290d`）继续生效。
  - 同一按钮同时覆盖首页所有 StateView 空态：无订阅「添加订阅」、搜索无结果/加载失败「刷新」、只看未读清空「查看全部」。
- **版本 3031 / 5.6.2 同步**：`apktool.yml`、`AndroidManifest.xml` 头部、`RssSettingsActivity` 关于卡片产品名「锤子阅读 · RSS 版 5.6.2」、`eval/Compare.java` 全部版本标签。

### 27.3 验证

- **Unit50**：`RESULT pass=441 fail=0`；Compare 重跑前 74 行除版本标签外零差异，已合并回 `eval/report.md`。
- **模拟器（emulator-5554，1080×2160，Android 11）**：
  - 备份并清空 `feeds`/`articles` 后重启：空态按钮变为强调色填充、4dp 圆角、白字 15sp「添加订阅」；原始 UI dump 中 `refresh_btn` 为 `class=android.widget.Button clickable=true bounds=[391,1229][688,1361]`。
  - 点击 (540,1295) 成功弹出「添加订阅」对话框（标题、输入框提示「输入 RSS / Atom 链接，或网站地址自动发现」、「搜索订阅源 / 取消 / 确定」），说明去阴影与背景替换未影响点击与 StateView 监听。
  - 切深色模式（`theme_mode=dark`）：按钮变为深色强调 `#5b86e5`、白字清晰可读；验证后切回「跟随系统」（`theme_mode=system`）。
  - 恢复测试前数据库备份（4 订阅 / 62 篇 / 58 已读），重启后首页 `全部 (4) / 未分类 (2) / Tech (2)` 正常。
- **构建产物**：`build/rss_signed_v562.apk` = `../锤子阅读-RSS版.apk`（19,286,237 字节，sha1 `ccc1cce5b29ac2dfa45f372ec299dba5bd72b1fd`，`package='com.bbbbqaq.smartisan.reader' versionCode='3031' versionName='5.6.2'`，证书 `CN=SmartisanReaderRSS` 不变）。

## 二十八、v5.6.3 添加订阅弹窗输入框提示文案完整显示（2026-12-19）

### 28.1 需求

「添加订阅」弹窗单行输入框的 hint「输入 RSS / Atom 链接，或网站地址自动发现」超出输入框宽度，末尾「动发现」被截断，需要优化使文字完整显示。

### 28.2 修改

- **`rss_src/com/smartisan/reader/rss/RssDialogs.java`（`showAddFeedDialog`）**：
  - 输入框 hint 缩短为「输入 RSS / Atom 链接或网站地址」（约 223dp，小于 15sp 下单行可用宽约 264dp），在输入框内完整显示。
  - 输入框下方新增常驻提示行 `urlTip`（12.5sp、`RssColors.meta`，内边距 2/7/2/0dp）：「粘贴网站地址会自动发现订阅源」，保留原 hint 被去掉的「自动发现」说明。
  - `applyMode` 中：链接模式 hint 为新文案并显示 `urlTip`；搜索模式 hint 为「输入关键词搜索订阅源」并隐藏 `urlTip`（搜索模式自身已有 `searchStatus` 状态行）。切回链接模式时 `urlTip` 恢复显示。
- **版本 3032 / 5.6.3 同步四处**：`apktool.yml`、`AndroidManifest.xml` 头部、`RssSettingsActivity` 关于卡片产品名「锤子阅读 · RSS 版 5.6.3」、`eval/Compare.java` 全部版本标签。

### 28.3 验证

- **Unit50**：`RESULT pass=441 fail=0`；Compare 重跑前 74 行除版本标签外零差异，已合并回 `eval/report.md`。
- **模拟器（emulator-5554，1080×2160，Android 11）**：
  - 订阅管理 → 右上「+」打开添加订阅弹窗：UI dump 显示 `输入 RSS / Atom 链接或网站地址 [132,605][948,721]` 与 `粘贴网站地址会自动发现订阅源 [132,721][948,787]`；截图确认两行文字均完整显示，无截断、无多余空白，按钮行「搜索订阅源 / 取消 / 确定」排布正常。
  - 点「搜索订阅源」切换搜索模式：hint 变为 `输入关键词搜索订阅源 [132,542][948,658]`，`urlTip` 隐藏，状态行显示 `输入关键词后点「搜索」查找订阅源`，按钮变为「输入链接 / 取消 / 搜索」。
  - 点「输入链接」切回：hint 与 `urlTip` 恢复显示，与初始一致。
  - 深色模式（`theme_mode=dark`）：弹窗卡片 `#242424`、hint 与 `urlTip` 灰色文字完整可读；验证后切回「跟随系统」（`theme_mode=system`）。
  - 首页与数据保持原状：`全部 (4) / 未分类 (2) / Tech (2)`，4 订阅 / 62 篇 / 58 已读。
- **构建产物**：`build/rss_signed_v563.apk` = `../锤子阅读-RSS版.apk`（19,286,237 字节，sha1 `b086992c0eeac2d79dfbad5e00a9ca55bdb753ff`，`package='com.bbbbqaq.smartisan.reader' versionCode='3032' versionName='5.6.3'`，证书 `CN=SmartisanReaderRSS` 不变）。

## 二十九、v5.6.4 设置页「关于」版本号独立成行并新增仓库地址（2026-12-19）

- 需求：设置界面「关于」卡片中版本号从产品名里拆出独立成行，产品名下方增加仓库地址。
- 改动：`RssSettingsActivity` 关于卡片 `aboutBox` 由 3 行改为 5 行——图标（64dp）→ 产品名 `锤子阅读 · RSS 版`（17sp 粗体 `title`）→ 版本号 `版本 5.6.4`（12.5sp `meta`，topMargin 4dp）→ slogan `优雅阅读永不过时`（13sp `meta`，topMargin 8dp）→ 仓库地址 `github.com/BBBBQAQ/smartisan-reader-rss`（12sp `accent` 强调色，点击 `ACTION_VIEW` 打开 `https://github.com/BBBBQAQ/smartisan-reader-rss`，contentDescription「打开项目仓库」）。
- 版本号同步：`apktool.yml` 3033 / 5.6.4、`AndroidManifest.xml` 头 3033 / 5.6.4、`RssSettingsActivity` 关于卡片文本 `版本 5.6.4`、`eval/Compare.java` 全部版本标签替换为 5.6.4。
- 模拟器验证（emulator-5554，1080×2160）：
  - 浅色模式滚动到底部，UI dump 五行完整：`锤子阅读 · RSS 版 [361,1600][718,1663]`、`版本 5.6.4 [464,1674][615,1721]`、`优雅阅读永不过时 [400,1743][680,1791]`、`github.com/BBBBQAQ/smartisan-reader-rss [202,1802][877,1868]`，产品名与版本号各占一行，仓库地址单行完整显示无截断。
  - 点击仓库地址（540,1835）→ 系统浏览器 `org.chromium.webview_shell/.WebViewBrowserActivity` 前台打开。
  - 深色模式（`cmd uimode night yes`）：卡片 `#242424`，产品名浅色粗体、版本号/slogan 灰色可读、仓库地址强调蓝可读；验证后恢复浅色与 `theme_mode=system`。
  - 数据保持原状：4 订阅 / 62 篇 / 58 已读。
- 回归：Unit50 编译运行 **RESULT pass=441 fail=0**；Compare 重跑前 74 行与原报告替换版本号后完全一致，历史验收节保留。
- 构建产物：`build/rss_signed_v564.apk` = `../锤子阅读-RSS版.apk`（19,286,237 字节，sha1 `d304bbee1d708a4fdc9f58242a37f4d10b577829`，`package='com.bbbbqaq.smartisan.reader' versionCode='3033' versionName='5.6.4'`，证书 `CN=SmartisanReaderRSS` 不变）。

## 三十、v5.6.5 文章页「更多」菜单中「字号」移至第二项（2026-12-19）

- 需求：文章页右上「更多」菜单把「字号」从末尾（第 5 项）挪到第二位。
- 改动：`RssDialogs.showArticleMenu` 菜单数组与 `switch` 分支同步重排——
  `0 标记为未读/已读`、`1 字号`（`showMenuChecked("文章字号", FONT_LABELS, cur)` → `setArticleFontClass` + Toast + `applyFontSizeNow`）、`2 复制文章链接`、`3 用浏览器打开原文`、`4 分享`。
- 模拟器验证（emulator-5554，1080×2160）：
  - 首页点首篇文章进入文章页 → 点右上「更多」，UI dump 菜单顺序为 `标记为未读 [110,732][970,873]`、`字号 [110,874][970,1015]`、`复制文章链接 [110,1016][970,1157]`、`用浏览器打开原文 [110,1158][970,1299]`、`分享 [110,1300][970,1441]`，字号位于第二项。
  - 点「字号」弹出「文章字号」单选（特小/小/标准/大/✓ 特大），选「大」→ pref `article_font_class=screen-xl` 并原地重排；再选「特大」→ `screen-xxl`，功能正常。
  - 测后还原：删除测试产生的 `article_font_class` 键、把点开的测试文章改回未读，数据回到 4 订阅 / 62 篇 / 58 已读；`theme_mode=system`。
- 回归：Unit50 **RESULT pass=441 fail=0**；Compare 前 74 行与原报告仅版本号差异，已合并（report.md 725 行）。
- 构建产物：`build/rss_signed_v565.apk` = `../锤子阅读-RSS版.apk`（19,286,237 字节，sha1 `ce4a27549c91084aeaf16586e1b872fa885f1099`，`package='com.bbbbqaq.smartisan.reader' versionCode='3034' versionName='5.6.5'`，证书 `CN=SmartisanReaderRSS` 不变））。

## 三十一、v5.6.6 思源字体中文字距加宽（2026-12-19）

- 需求：思源黑体 / 思源宋体下单字宽度恰为 1em，中文正文读起来字距偏窄，需要优化。
- 改动：`RssLayout.css` 在写入思源 `font-family` 规则处（`ff.length() > 0`，仅思源黑体/宋体生效，跟随系统不受影响）追加字距规则：
  - 正文与块级：`.content, p, div, li, blockquote, figcaption{letter-spacing:0.04em;}`（16px 基准约 +0.64px/字）
  - 标题：`h1, h2, h3{letter-spacing:0.02em;}`（覆盖基础样式的 0.1–0.2px）
  - 英文为主文章仍命中原有 latin 规则（`p{letter-spacing:0.1px;word-spacing:0.6px}`），中文文章使用 0.04em；列表页不受影响。
- 模拟器验证（emulator-5554）：`article_font_family=serif`（思源宋体）与 `sans`（思源黑体）分别打开中文文章《本周看什么 | 最近值得一看的 9 部作品》，标题与正文均呈思源字形，中文字间距较之前舒展且未出现松散；两种字形显示正常。测后删除 `article_font_family` 键恢复「跟随系统」，测试点开的文章改回未读，数据 4 订阅 / 62 篇 / 58 已读。
- 回归：Unit50 **RESULT pass=441 fail=0**；Compare 前 74 行与原报告仅版本号差异，已合并（report.md 737 行）。
- 构建产物：`build/rss_signed_v566.apk` = `../锤子阅读-RSS版.apk`（19,286,237 字节，sha1 `aa0b03829b0f8bc86b6db820b149b3ae8fd97da6`，`package='com.bbbbqaq.smartisan.reader' versionCode='3035' versionName='5.6.6'`，证书 `CN=SmartisanReaderRSS` 不变）。

## 三十二、v5.6.7 AI 翻译覆盖标题、去掉「AI 译文」标注（2026-12-19）

- 需求：AI 翻译未覆盖文章标题；译文块内不再标注「AI 译文」。
- 改动：
  - `RssTranslate.prepare(html, title)` 新重载：标题有有效文字时作为第 0 段加入待翻译列表（`Prepared.titleIndex=0`），正文块索引从 1 起；原 `prepare(html)` 保持仅正文（标题为空/无意义时亦退回原编号）。
  - `RssArticleActivity`：加载与 `reload()` 均调用 `prepare(rawHtml, it.title)`，`buildHtml(..., titleTrIndex)` 给标题 `<h1 class="rss-title">` 打上 `data-tr="0"`；新增 `trTitleIndex` 字段与 `translationStampsReady()`（仅标题可译时也不会触发重复刷新）；译文块由现有 JS 注入到标题正下方、作者行上方。缓存签名含段落列表，标题加入后旧段落缓存自动失效重建。
  - `RssLayout.css` 删除 `.rss-tr:before{content:"AI 译文"…}` 规则（`RssArticleActivity` 深色样式中的 `.rss-tr:before` 同步移除），译文块仅保留左侧强调细线 + 淡色底作为区分。
- 模拟器验证（emulator-5554，mock AI 8770）：打开《本周看什么 | 最近值得一看的 9 部作品》（`ai_tr_mode=always`）→ 标题下方出现译文块 `【译】本周看什么 | 最近值得一看的 9 部作品`，正文块译文正常出现在各自段落下方；截图确认所有译文块均不再显示「AI 译文」小标题。
- 测后：停止 mock 服务；测试文章改回未读，数据 4 订阅 / 62 篇 / 58 已读。
- 回归：Unit50 新增 11 项标题翻译/无标签断言，**RESULT pass=452 fail=0**；Compare 前 74 行与原报告仅版本号差异，已合并（report.md 748 行）。
- 构建产物：`build/rss_signed_v567.apk` = `../锤子阅读-RSS版.apk`（19,286,237 字节，sha1 `99c5e140f7442a005877f34ffd2982b34070d989`，`package='com.bbbbqaq.smartisan.reader' versionCode='3036' versionName='5.6.7'`，证书 `CN=SmartisanReaderRSS` 不变）。

## 三十三、v5.6.8 「跟随系统」字体预览实时联动修复（2026-12-19）

- 需求：「文章字体」选「跟随系统」时，改动字重等设置预览框没有实时变化。
- 原因：
  1. `RssSettingsActivity.typefaceFor` 把四档字重压成两档——细体/标准均为 NORMAL、中等/粗体均为 BOLD，跟随系统下点「细体」「中等」预览框无任何变化（中等仅与粗体相同）。
  2. v5.6.6 给思源字体加的 tracking（标题 0.02em / 正文 0.04em）只存在于文章页 CSS，设置页预览框未镜像；系统 Noto Sans CJK 与思源黑体同源，切换「跟随系统 ↔ 思源黑体」时预览框几乎看不出差别。
- 改动（`RssSettingsActivity`）：
  - `typefaceFor`：API 28+ 改用 `Typeface.create(base, weightNum, false)`，把 细体/标准/中等/粗体 映射为 300/400/500/700 系统字重轴；低版本仍为 NORMAL/BOLD 回退。
  - 新增 `applyPreviewSpacing(tv, family, em)`：思源黑体/思源宋体时标题 0.02em、作者/导语/正文 0.04em（与 `RssLayout.css` v5.6.6 规则一致），跟随系统时重置为 0（API 21+）。
  - `applyPreview` 末尾对标题、作者、导语、两段正文调用 `applyPreviewSpacing`。
- 模拟器验证（emulator-5554，1080×2160）：
  - 跟随系统：依次点 细体 / 标准 / 中等 / 粗体，正文区域像素差异分别为 2783 / 7155 / 28796 px（最大差 163），四档均实时更新且逐级变粗。
  - 跟随系统 → 思源黑体 → 思源宋体 → 跟随系统：预览框字形与字距即时切换（思源黑体正文换行重排、思源宋体明显衬线、切回跟随系统恢复无 tracking 系统字体），无残留字距。
  - 测后清除 `article_font_family` / `article_font_weight` 偏好恢复默认，数据保持 4 订阅 / 62 篇 / 58 已读。
- 回归：Unit50 **RESULT pass=452 fail=0**；Compare 前 74 行与原报告仅版本号差异，已合并（report.md 760 行）。
- 构建产物：`build/rss_signed_v568.apk` = `../锤子阅读-RSS版.apk`（19,286,237 字节，sha1 `486f18af3470d4ce827c6f0f900cd78818ca51f7`，`package='com.bbbbqaq.smartisan.reader' versionCode='3037' versionName='5.6.8'`，证书 `CN=SmartisanReaderRSS` 不变）。

## 三十四、v5.6.9 更换应用图标及相关素材（2026-12-19）

- 需求：把应用图标换成新图（SMART 卡片 · 乔布斯头像，512×512 RGBA，透明圆角），涉及的素材一并更换。
- APK 资源改动：
  - `res/mipmap/ic_reader_launcher.png`、`mipmap-xxhdpi/`、`mipmap-400dpi/`、`mipmap-560dpi/` 四套启动图标（桌面图标、`roundIcon`、设置页「关于」图标、自定义 Toast 图标统一读取此资源）全部替换为新图。
  - `assets/share/wx_app_share_icon.png` 由新图等比缩放为 192×192，分享时使用。
- 仓库素材（`smartisan-reader-rss`，commit `9106e1a` 已推送 main）：
  - `assets/icon.png` 256×256（白底圆角 + 新图标）、`assets/banner.png` 1600×720（脚本重绘，圆形徽章内换新图标）、`screenshots/settings-about.png` 重拍（显示新图标与版本 5.6.9）。
  - 新增 `overlay/res/mipmap*/ic_reader_launcher.png` 与 `overlay/assets/share/wx_app_share_icon.png`，保证仓库一键构建产物与本地 APK 图标一致。
- 模拟器验证（emulator-5554）：安装后桌面应用抽屉中 `com.bbbbqaq.smartisan.reader` 图标显示为乔布斯新图标；设置页底部「关于」卡片图标已换新且圆角正常（浅色）；`aapt`/unzip 校验 APK 内 4 套 mipmap 均为 512×512、share 图标 192×192。数据保持 4 订阅 / 62 篇 / 58 已读。
- 回归：Unit50 **RESULT pass=452 fail=0**；Compare 前 74 行与原报告仅版本号差异，已合并（report.md 777 行 + 本节）。
- 构建产物：`build/rss_signed_v569.apk` = `../锤子阅读-RSS版.apk`（19,540,189 字节，sha1 `294463aa6579ca42dfaa5ffb39f6fd084918be94`，`package='com.bbbbqaq.smartisan.reader' versionCode='3038' versionName='5.6.9'`，证书 `CN=SmartisanReaderRSS` 不变）。

## 三十五、v5.6.10 自适应图标修复桌面图标偏小（2026-12-19）

- 问题：v5.6.9 仅替换了传统 PNG 启动图标。Android 8+（API 26+）桌面会把传统（非 adaptive）图标整体缩进白色底板内（实测 160px 底板中图案仅约 66px 宽，旧图标 52px），视觉上明显小于系统应用图标。
- 修复：为 API 26+ 提供标准自适应图标，同时保留传统 PNG 供低版本与代码解码使用。
  - `res/mipmap-anydpi-v26/ic_reader_launcher_adaptive.xml`：`adaptive-icon`，background 为 `@drawable/ic_reader_launcher_background`（白色 shape），foreground 为 `@drawable/ic_reader_launcher_foreground`。
  - `res/drawable-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_reader_launcher_foreground.png`：108dp 透明画布，卡片图案（新图标裁去透明边）按高度 74dp（约占画布 68.5%）居中，位于自适应图标安全区，四周不被圆形/圆角遮罩裁切。
  - `res/mipmap/ic_reader_launcher_adaptive.png`（512）：API<26 回退；`res/mipmap*/ic_reader_launcher.png` 保持原样，继续用于 API<26、设置页「关于」`decodeResource` 与自定义 Toast。
  - `AndroidManifest.xml`：`android:icon` / `android:roundIcon` 改为 `@mipmap/ic_reader_launcher_adaptive`。
- 模拟器验证（emulator-5554，API 30）：安装后应用抽屉中 `com.bbbbqaq.smartisan.reader` 图标图案与系统应用图标同尺度，不再缩在底板中央（占位由 ~41% 提升至 ~68%）；`aapt dump badging` 显示 application-icon 均解析到 `res/mipmap-anydpi-v26/ic_reader_launcher_adaptive.xml`；设置页「关于」卡片图标仍正常显示（`版本 5.6.10`）；数据保持 4 订阅 / 62 篇 / 58 已读。
- 仓库（commit `fba29e1` 已推送）：`overlay/` 同步自适应图标全部资源并更新 `AndroidManifest.xml` 引用；`screenshots/settings-about.png` 更新为 v5.6.10 实际截图。
- 回归：Unit50 **RESULT pass=452 fail=0**；Compare 前 74 行仅版本号差异，已合并。
- 构建产物：`build/rss_signed_v5610.apk` = `../锤子阅读-RSS版.apk`（19,844,063 字节，sha1 `31a62c45248937d7d917a0938e448763143df7d9`，`package='com.bbbbqaq.smartisan.reader' versionCode='3039' versionName='5.6.10'`，证书不变）。

## 三十六、v5.6.11 文章排版升级：表格重叠修复、中文两端对齐、对比度与标题层级（2026-12-19）

- 需求：评估文章排版的优化空间并实施。经排查与模拟器实测落地 5 项改动；验证中发现「带超长 URL 的中文段落被两端对齐拉散」，追加定向修复。
- 改动（`RssLayout.java`、`RssArticleActivity.java`、`assets/css/app.css`）：
  1. **表格重叠修复**：`.rss-table-wrap` 作用域内把 `thead/tbody/tr` 还原为 `table-header-group / table-row-group / table-row`，并解除 `app.css` 遗留的 `display:table; width:100%; table-layout:fixed` 覆盖；超宽单元格 `nowrap` 时列与列不再叠字，容器仍然横向滚动。
  2. **中文两端对齐**：非拉丁文章给 `p / li / blockquote p` 加 `text-align:justify; text-justify:inter-ideograph`，英文文章保持左对齐。清理阶段新增 `markUrlParagraphs()`：段落含 ≥24 字符、无空格的 URL 链接时加 `rss-url` 类，CSS 强制左对齐，避免「超长链接：」这类行被拉散。
  3. **辅助文字对比度**：浅色 `faint` 由 `#999999` 调整为 `#6f6f6f`，深色由 `#808080` 调整为 `#9a9a9a`（作者行、图注、翻译待译占位；`RssArticleActivity` 的深色覆盖同步更新）；图注字号 11.5px / 17px 调整为 12px / 18px。
  4. **标题层级**：h4 16.5px/24px → 17px/25px，h5/h6 15.5px/23px → 16.5px/24px，不再低于正文 16px。
  5. **大屏行宽**：`app.css` `.rss-wrapper` 增加 `max-width:608px; margin:0 auto;`，删除 1024px 断点下 740px 的固定宽度；手机竖屏布局不变。
- 模拟器验证（emulator-5554，1080×2160）：
  - 打开「第六篇：排版凌乱的订阅源」：中文段落左右边缘齐整；「超宽表格单元格一……」与第二列不再重叠，横向滑动可查看后续列；「超长链接：」段落保持左对齐无拉伸；图注、作者行文字加深且图注变大；深色模式下同样正常。
  - 另一篇正常中文文章正文两端对齐后版面成块、标点与英文混排行距正常；长文首屏、正文、AI 总结栏无异常。
  - 测后还原浅色模式与数据：4 订阅 / 62 篇 / 58 已读。
- 回归：Unit50 新增 10 项断言（中文两端对齐存在/英文无、表格行与行组还原、浅/深色对比度、h4/h5 字号、长/短链接段落标记、rss-url 左对齐 CSS），**RESULT pass=461 fail=0**；Compare 前 74 行与原报告仅版本号差异，已合并（report.md 803 行 + 本节）。
- 构建产物：`build/rss_signed_v5611.apk` = `../锤子阅读-RSS版.apk`（19,844,063 字节，sha1 `bf794e3fb5f75b6a84a551d4beee7c1d05fe4097`，`package='com.bbbbqaq.smartisan.reader' versionCode='3040' versionName='5.6.11'`，证书 `CN=SmartisanReaderRSS` 不变）。

---

## 三十七、v5.6.12 文章加载性能优化：渐进加载、原文抓取限时、图片缓存与懒加载（2026-12-19）

- 需求：「有些文章内容加载很慢，看是不是有什么问题，优化一下」。排查定位到两类会让首屏长时间停在 loading 遮罩的原因，并顺带消除重复网络请求。
- 根因：
  1. **正文补全同步阻塞首屏**：少数派等订阅源条目只有摘要（plain < 240 字），旧逻辑在 `load()` 里同步调用 `RssService.ensureFullContent()` 抓原文并提取；`RssFetcher.fetch` 连接超时 15s、读取超时 20s、最多 6 次重定向且没有总时限，慢站或不可达站会让页面停留在加载遮罩十几到几十秒。且抓取失败不会记录，每次打开、甚至仅切换字号 / 主题触发 `reload()` 都会再抓一次。
  2. **文章图片重复下载且阻塞完成事件**：`intercept()` 每次打开（含重渲染）都会重新请求全部图片，没有任何磁盘缓存；`<img>` 也未懒加载，图文较多的文章会一次请求全部图片，`onPageFinished` 需等页面资源完成才隐藏遮罩。
  3. 纯排版计算不是瓶颈：JVM 实测少数派原文 `fetch=585ms / extract=83ms / apply=16ms / prepare=2ms / plain≈0ms`，其余开销集中在网络与 WebView 资源加载。
- 改动：
  1. **渐进式正文加载**（`RssArticleActivity.java`、`RssService.java`）：新增 `RssService.needsFullContent()` 与 `fetchFullContent()`；`load()` 先用订阅源已有内容立即渲染并展示，仅当需要补全全文时在后台线程抓取，成功后原地重渲染升级全文；失败静默保留摘要。新增 `loadGen` 代际号，重试 / 销毁后丢弃过期回包；全文升级时取消旧段落的翻译请求。`reload()` 改为只重排已存内容，不再因换字号 / 主题重复抓原文。
  2. **原文抓取限时**（`RssFetcher.java`）：新增 `fetchQuick(url)`：连接 6s、读取 8s、总时限 12s；`readAll` 增加 deadline 检查。补全全文改用 `fetchQuick`，旧 `ensureFullContent` 保持同步语义以兼容既有调用。
  3. **首帧即隐藏遮罩**（`RssArticleActivity.java`）：`WebViewClient` 增加 `onPageCommitVisible()`，主文档首次绘制即隐藏 loading 遮罩，慢图片在下方继续加载，不再盖住正文。
  4. **文章图片磁盘缓存**（`ImgLoader.java`、`RssArticleActivity.java`）：新增独立 `cache/article_img_cache`（上限 32 MB，按 URL MD5 存储，文件头带 MIME），`intercept()` 优先读缓存，命中直接返回；`diskCacheBytes()` / `clearCache()` 合并统计与清理缩略图（24 MB）与文章图片（32 MB），设置页文案同步；图片连接 / 读取超时收紧为 8s / 15s。
  5. **图片懒加载**（`RssLayout.lazyImages()`、`RssArticleActivity.buildHtml()`）：渲染时给 `<img>` 添加 `loading="lazy" decoding="async"`（已有 `loading` 属性不重复添加），首屏只请求可见区域图片；旧 WebView 忽略该属性，排版输出本身不改变。
- 模拟器验证（emulator-5554，1080×2160，Android 11）：
  - 慢源测试：本地原文服务延迟 6 秒返回长文，打开「短摘要」文章后 2.5 秒截图已显示标题与摘要、加载遮罩已消失；约 8 秒后页面原地升级为 1563 字符全文（`<h2>Slow heading</h2>` + 6 段正文）。
  - 少数派文章（原摘要 113 字符）：打开后后台补全成功，数据库正文更新为 8397 字符；全页共 13 张图片，首屏仅下载并缓存 5 张（844 KB），其余延迟到滚动时请求。
  - 断网重开同一篇文章并滚动：已缓存的图片可从 `article_img_cache` 正常显示，验证缓存命中与离线可用。
  - 设置页存储管理：显示「图片缓存包括缩略图（上限 24 MB）与文章图片（上限 32 MB）……」；关于卡片显示「版本 5.6.12」。
  - 测后恢复数据基线 4 订阅 / 62 篇 / 58 已读，清除 `article_img_cache`，`ai_tr_mode=manual`，主题 `system`。
- 回归：Unit50 新增 15 项断言（`needsFullContent` 摘要/长文/无链接/空值、`fetchQuick` 本地 HTTP 服务器返回正文/ETag/finalUrl、`lazyImages` 添加/保留现有 loading/空值/纯文字、排版输出不含懒加载属性），**RESULT pass=476 fail=0**；Compare 前 74 行与原报告仅版本号差异，已合并（report.md 819 行 + 本节）。
- 构建产物：`build/rss_signed_v5612.apk` = `../锤子阅读-RSS版.apk`（19,844,063 字节，sha1 `d0c5f665e8a342a90131a0cb7c692f6cb2c7fbd7`，`package='com.bbbbqaq.smartisan.reader' versionCode='3041' versionName='5.6.12'`，证书 `CN=SmartisanReaderRSS` 不变）。

---

## 三十八、v5.6.13 机核（gcores）文章 / 电台页面适配与排版修复（2026-12-19）

- 需求：「https://www.gcores.com/radios/223703，这种链接的内容排版很乱，能优化一下吗」。实测该类链接在阅读器内显示整站导航 / 推荐卡片 / 评论 / 页脚；文章页（如 `/articles/167778`）还丢失正文图片、残留轮播页码。
- 根因：
  1. **正文提取选错容器**：机核新版前端把正文放在 `div.articlePage_content` 内，`RssFetcher.extractArticle()` 的候选类名表未覆盖它，打分退化为「包含最多文字的最大 div」，结果把整页导航、推荐、评论、页脚一起当作正文。
  2. **页面是 Draft.js 服务端渲染，静态 HTML 并非可读形态**：段落为 `div.story_block-text > div.public-DraftStyleDefault-block > span` 而非 `<p>`；文章内普通图片在静态 HTML 中只有 `div.loadingPlaceholder` 占位符（真实图片由客户端脚本注入）；图集为 Slick 轮播，含 `button.slick-arrow`、`ul.slick-dots`（1/2/3 页码）与 `.gallery_indexOf`（「1 / 3」计数）；标签区 `.originalPage_labels` 亦被带入。
  3. 机核公开 JSON:API（`/gapi/v1/articles/<id>`、`/gapi/v1/radios/<id>`，需 `Accept: application/vnd.api+json`）返回完整的结构化 Draft.js JSON（段落 / 标题 / 列表 / 图片 / 图集图注 / 链接 / 挂件实体），可据此还原干净正文并取回静态 HTML 中缺失的图片。
- 改动：
  1. **新增机核站点适配器**（`RssGcores.java`）：识别 `gcores.com/(articles|radios)/<id>` 链接并映射到 JSON:API；`draftToHtml()` 将 Draft.js 转为语义 HTML（`unstyled`→`<p>`、`header-one/two/three/four`→`h2/h3/h4/h5`、有序/无序列表、`blockquote`、`code-block`、`atomic`+`IMAGE`→`<figure><img>`、`GALLERY`→逐图 `<figure>` 并带 `<figcaption>`、`LINK` 实体区间→`<a target="_blank">`、`WIDGET` 挂件跳过、文本 HTML 转义、`\n`→`<br/>`）；`fetchHtml()` 带异常兜底返回空串以便回退。
  2. **网络层**（`RssFetcher.java`）：新增 `fetchApi(url)`（`Accept: application/vnd.api+json`，连接 8s / 读取 12s / 总时限 15s，复用 deadline 读取）；`extractArticle()` 候选容器类名加入 `articlePage_content`（通用回退路径也能正确取到机核正文，不再整页导航）。
  3. **正文补全**（`RssService.fetchFullContent()`）：机核链接优先调用 `RssGcores.fetchHtml()`；返回空时回退 v5.6.12 的 `fetchQuick` + 通用提取；结构化正文只要不短于原摘要即采纳（`exPlain >= plain`），其余来源仍要求比原摘要多 80 字。
  4. **排版引擎**（`RssLayout.cleanup()`）：把 Draft.js 叶子段落 `div.public-DraftStyleDefault-block` 提升为 `<p>`，使段落字号 / 行高 / 间距样式生效；移除轮播与标签噪音 `button.slick-arrow, ul.slick-dots, .gallery_indexOf, .originalPage_labels, .originalPage_btmTags`；修复「仅含 `<br>` 子元素的段落被误判为全加粗而加 `rss-subhead`」的问题（电台第二段主播 / 嘉宾不再显示成小标题）。
  5. 版本号四处同步为 **3042 / 5.6.13**。
- 验证：
  - API 实测（JVM）：`radios/223703` 约 350ms 返回并转为 2 段正文；`articles/167778` 约 350ms 返回 12,864 字符合法 HTML（4,228 字文本，10 张图带图注）。
  - 模拟器（emulator-5554，Android 11）：以短摘要 + 机核链接打开电台 `radios/223703`，打开后自动升级为 API 正文：标题 + 两段正文（含主播 / 嘉宾换行），无导航 / 页脚 / 轮播噪音；文章 `articles/167778` 首屏为标题、段落、`h2` 小节与可点链接，滚动后每张图独立展示且图注居中（如「在网页右上角点击登陆」），无「1 / 2 / 3」页码、无「1 / 3」计数、无占位符。
  - 测后清理测试图片缓存，数据基线保持 4 订阅 / 62 篇 / 58 已读；`ai_tr_mode=manual`、主题 `system`。
- 回归：Unit50 新增 33 项断言（gcores URL 匹配与 API 映射、Draft.js 段落 / 标题 / 列表 / 图片 / 图集图注 / 链接实体 / 挂件跳过 / 转义 / 换行、`render()` 包装与非法输入、`fetchApi` 的 Accept 头、`extractArticle` 选择机核容器并丢弃导航、Draft 段落 div→`p`、轮播与标签清理、`<br>`-only 段落不误标 subhead），**RESULT pass=509 fail=0**；Compare 前 74 行与原报告仅版本标签差异，已合并（report.md 843 行 + 本节）。
- 构建产物：`build/rss_signed_v5613.apk` = `../锤子阅读-RSS版.apk`（19,848,159 字节，sha1 `f2c94a49ec5da1a9c1d780be40bd779d9601e6db`，`package='com.bbbbqaq.smartisan.reader' versionCode='3042' versionName='5.6.13'`，证书 `CN=SmartisanReaderRSS` 不变）。

---

## 三十九、v5.6.14 机核长整页摘要仍被 API 正文覆盖（2026-12-19）

- 需求：「这排版还是很乱」（截图：机核电台 `radios/223703` 在阅读页仍显示「下载机核 APP」、参与者、关注人数、播放按钮与推荐卡片等整页内容）。
- 根因：
  1. v5.6.13 的机核适配只在「订阅源摘要纯文本 < 240 字」时触发；部分机核订阅源（镜像 / 整页抓取）的 description 本身就是整页 HTML（含「下载机核 APP」、参与者、关注人数、播放按钮、推荐卡片与评论区），纯文本远超 240 字，`needsFullContent()` 返回 false，`fetchFullContent()` 开头的长度门槛直接 `return null`，适配器根本没被调用。
  2. 即使进入适配器，旧采纳条件 `structured && exPlain >= plain` 在「整页 dump 很长而 API 正文只有两段简介（约 100 字）」的电台页面上也会拒绝覆盖，页面继续保持整页乱排版。
- 改动：
  1. `RssService.needsFullContent()`：`RssGcores.isGcoresUrl()` 命中的条目一律返回 true（不论已存摘要多长）。
  2. `RssService.fetchFullContent()`：gcores 链接跳过 240 字门槛；API 返回的结构化正文非空且与库中 content 不同则直接采纳并写库（`updateArticleContent` 将原内容保留到 raw_content），相同则返回 null 不重复重绘。API 失败回退通用提取时仍沿用原门槛（plain < 240）与 +80 字条件。
  3. `RssGcores.render()`：Draft 正文不含图片时，把 API 的 `thumb` 作为头图 `<figure>` 前置（电台封面）；正文已有图片则不重复添加。
  4. 版本号四处同步为 **3043 / 5.6.14**。
- 验证：
  - 模拟器（emulator-5554，1080×2160，Android 11）：向数据库插入长整页乱 HTML 的测试文章（676 字节 HTML，纯文本 > 240 字，含「下载机核 APP」/ 标签 / 轮播 / 关注人数 / 推荐卡片文案，link=`https://www.gcores.com/radios/223703`，id=320）。打开后约 0.3 秒库中 content 被替换为 334 字节 API 正文（封面图 + 两段简介），raw_content 保留原 676 字节；截图显示标题、作者、封面大图、欢迎段落与主播行，无下载 APP / 参与者 / 关注 / 播放器 / 推荐卡片；再次打开首屏即为干净正文。
  - 测后恢复数据基线 4 订阅 / 62 篇 / 58 已读，清除 `article_img_cache`，`ai_tr_mode=manual`。
- 回归：Unit50 新增 7 项断言（gcores 长摘要与机核文章始终需要 API 正文、非 gcores 长文仍跳过；`render()` 正文无图时前置封面、已有图不重复、无 thumb、空 thumb），**RESULT pass=516 fail=0**；Compare 前 74 行与原报告仅版本标签差异，一致。
- 构建产物：`build/rss_signed_v5614.apk` = `../锤子阅读-RSS版.apk`（19,848,159 字节，sha1 `f87df6d675b15261b8491d6b3f6a96d6473fb469`，`package='com.bbbbqaq.smartisan.reader' versionCode='3043' versionName='5.6.14'`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变）。


---

## 四十、v5.6.15 Discourse / 发现频道帖子排版修复（2026-12-19）

- 需求：「这个也优化一下」（截图：小众软件论坛「发现频道」NiuDrop 帖，列表断开、编号项文字散落、正文条目缺失、底部大图与「阅读完整话题」等页脚残留）。
- 根因：
  1. `wrapLooseText()` 对 `<li>` 内每个松散文本节点分别包 `<p>`：混合内联标记（`<strong>项名</strong>：说明`、`前文 <strong>强调</strong>后文`）被拆成多段，出现「• 电脑 → 手机/平板」换行「：在主窗口…」、「1. 安装并打开」换行「NiuDrop，确认…」。
  2. `PROMO_RE` 中裸「扫码」「扫一扫」过宽：`isPromo()` 把含「扫码登录」的普通列表项当推广删除（「小米账号登录」前两条丢失）；列表混有一条推广时，`isPromo()` 还可能因整块文本命中而把整个 `<ul>`/`<ol>` 删除。
  3. Discourse RSS 尾部固定模板 `<p><small>2 个帖子 - 2 位参与者</small></p><p><a>阅读完整话题</a></p>` 未清理；原文中的 `<h2><a name></a></h2>` 空标题未清理。
  4. Discourse onebox 链接卡片是 `<aside class="onebox">`：`isNavLike()` 把 `<aside>` 当导航整块删除，正文中的下载/官网链接丢失；若保留又会带入 256px 头像大图与 `<h3>` 标题占版面。
- 改动（`RssLayout.java`）：
  1. `wrapLooseText()`：`<li>` 不再逐文本节点拆包；当列表项无块级子元素时把全部内联内容整体包进一个 `<p>`（`<li><p><strong>项名</strong>：说明</p></li>`）。
  2. `PROMO_RE`：裸「扫码 / 扫一扫」改为带行动号召的短语（`扫码关注|扫码进群|扫码领取…`、`扫一扫关注…`、`微信扫一扫`），保留「扫码登录」类正文；`isPromo()` 对多 `<li>` 的 `ul/ol` 先确认「每项都是推广」才整块删除，否则逐项处理。
  3. 新增 `POSTS_SUMMARY_RE` 清理「N 个帖子 - N 位参与者 / N posts - N participants」；`isReadMoreLine()` 增加「阅读完整话题 / 阅读完整主题 / 查看完整话题 / 阅读完整帖子 / read the full topic」；final tidy 删除空 `h1-h6`。
  4. 新增 `normalizeOneboxes()`：`aside.onebox` 压平为链接段落「标题 — 描述」（无描述的只留标题链接），保留链接、去掉 256px 头像与重复 header / h3 标题。
  5. 版本号四处同步为 **3044 / 5.6.15**。
- 验证：
  - 真实 RSS 样本：`https://meta.appinn.net/c/faxian/10.rss` 的 NiuDrop 条目 description（5,693 字符）经 `RssLayout.apply` 后：所有列表项单段完整（`<li><p><strong>电脑 → 手机/平板</strong>：在主窗口…</p></li>`）、小米账号登录 3 条 / 快速上手 6 条全部保留、无空标题、无「2 个帖子 - 2 位参与者」「阅读完整话题」；「下载」输出 `NiuDrop` 链接段落 + 「密码:9527」；「官方网站」输出 `牛投 NiuDrop — Windows 局域网文件互传工具…` 链接段落，无 256px 大图。
  - 模拟器（emulator-5554，Android 11）：注入该 RSS description 测试文章（link=`https://meta.appinn.net/t/topic/99193`，id=320）；截图确认首屏标题 / 作者 / 软件名称 / 一句简介正常，「双向互传」列表每条单行完整，「小米账号登录」三条都在（「扫码登录」保留），「快速上手」1–6 完整，底部「下载」为蓝色 NiuDrop 链接 + 密码，「官方网站」为链接 + 描述一行，无牛头大图与尾部模板文案；设置页关于卡片显示「版本 5.6.15」。
  - 测后恢复基线 4 订阅 / 62 篇 / 58 已读，清 `article_img_cache`，`ai_tr_mode=manual`。
- 回归：Unit50 新增 13 项断言（列表项混合标记不拆、有序列表 strong 不拆、扫码登录保留、扫码关注仍删、空标题删除、onebox 压平 / 描述保留 / 头像删除、密码文本保留、帖子参与者模板删除、阅读完整话题删除、嵌套列表保留），**RESULT pass=529 fail=0**；Compare 前 74 行唯一实质差异为 `sspai_full` 默认 / 规则 plain 4299→4298（li 合并后块间换行少 1 字符，diff 确认文本无缺失，仅把 `<strong>…</strong>` 与后续说明合入同一 `<p>`），其余一致，已更新报告顶部。
- 构建产物：`build/rss_signed_v5615.apk` = `../锤子阅读-RSS版.apk`（19,848,159 字节，sha1 `a511464a8fec16dcf53328f6e7494f6128653b6d`，`package='com.bbbbqaq.smartisan.reader' versionCode='3044' versionName='5.6.15'`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变）。


---

## 四十一、v5.6.16 桌面小部件「锤子阅读 · 未读」（2026-12-19）

- 需求：「能不能给它增加一个符合锤子审美的，简洁有质感的桌面小部件」。
- 设计：4×2 卡片（可水平 / 垂直缩放）：18dp 圆角、1dp 发丝描边（浅色白底 `#FFFFFF` / `#0F000000`；深色炭黑 `#232323` / `#1FFFFFFF`），不使用位图与多余装饰；内容自上而下为品牌行（6dp 主题蓝圆点 +「锤子阅读 · RSS」+ 右侧未读数「N 篇未读」，读完后切换为「已读完」）、发丝分隔线、头条未读（16sp 中等字重、最多 2 行）、来源 · 相对时间（11sp 灰）、第二条未读紧凑行（13sp 单行省略 + 右侧 10sp 来源）。内容块垂直居中，并按小部件高度自适应：`OPTION_APPWIDGET_MIN_HEIGHT/MAX_HEIGHT` 最大值 ≥ 165dp 才显示第二条，较矮时仅保留头条并居中；无文章时显示「优雅阅读永不过时 / 还没有文章，点击从这里开始」。配色随主题模式（跟随系统 / 浅色 / 深色）动态切换：强调色 `#4C75DA` / `#5B86E5`，文字复用 `RssColors.title / titleRead / meta / accent`。
- 交互：点击头条或元信息直达对应文章（`RssArticleActivity` 携带 `rss_article_id`；PendingIntent 以 `smartisanreader://widget/article/<id>` 作为唯一 data URI，避免 extras 被 `FLAG_UPDATE_CURRENT` 覆盖导致多个小部件打开同一篇），点击其余区域打开应用首页（`MainActivity_`，`CLEAR_TOP | SINGLE_TOP`）；PendingIntent 兼容 API 17–35（API 23+ 加 `FLAG_IMMUTABLE`）。
- 实现：
  1. 新增 `RssWidgetProvider extends AppWidgetProvider`：纯函数 `scene(RssItem, RssItem, int, long)` 生成展示模型（未读数 / 头条 / 元信息 / 第二条），单线程守护 executor 合并 `requestUpdate`；`updateAll` 查询未读数与最新 2 条未读（无未读回退最新 1 篇已读），逐个小部件读取尺寸选项并以 `getIdentifier` 按名称解析 `layout/rss_widget`、各 view id 与 drawable（不依赖编译期 R 符号）；`RssAdapter.formatTime(long, long)` 增加显式 now 重载供小部件与测试使用。
  2. 资源（`apktool_full/res`）：`layout/rss_widget.xml`（仅使用 RemoteViews 允许的 LinearLayout / FrameLayout / TextView / ImageView；初版 `<View>` 触发 `Error inflating class android.view.View` 已替换）、`xml/rss_widget_info.xml`（minWidth 250dp / minHeight 110dp、minResize 180×70dp、resizeMode horizontal|vertical、targetCell 4×2、updatePeriodMillis 30 分钟、previewLayout + previewImage）、`values/rss_widget.xml`（品牌 / 标签 / 描述字符串）、`drawable/rss_widget_{bg,divider,accent}_{light,dark}.xml`、`drawable-nodpi/rss_widget_preview.png`（580×400 预览图）。
  3. Manifest：`overlay/AndroidManifest.xml` 注册 `RssWidgetProvider`（`exported="true"`、`label="@string/rss_widget_label"`），intent-filter `android.appwidget.action.APPWIDGET_UPDATE`，meta-data `android.appwidget.provider=@xml/rss_widget_info`。
  4. 更新触发：`RssStore` 增加 `appCtx` 与 `widgetChanged()`，在 `addFeed / updateFeedInfo / updateFeedUrl / deleteArticlesForFeed / deleteFeed / setRead / setAllRead / setAllReadByCategory / deleteReadArticles` 写入后请求刷新（后台合并，不阻塞写入）；`RssService` 在 `addFeed`、`refreshFeed` 成功（含 304）与 `refreshBatch` 结束请求刷新；另有系统 30 分钟周期更新。
  5. 版本号四处同步为 **3045 / 5.6.16**。
- 验证（模拟器 emulator-5554，1080×2160，Android 11；Pixel Launcher）：
  - 系统收录 `RssWidgetProvider`（`dumpsys appwidget`：min=250×110dp、resizeMode=3、updatePeriodMillis=1800000），小部件选择器显示预览图与「锤子阅读 · 未读 4×2」，拖入桌面首屏渲染正常。
  - 浅色：白底圆角卡片，品牌行「锤子阅读 · RSS」+ 蓝点 +「4 篇未读」，头条「本周看什么 | 最近值得一看的 9 部作品 / 少数派 · 12-18 17:41」，第二条「具透 Plus：近期你可能感兴趣的… / 少数派」，垂直居中，无截断或空白失衡（截图 `shots/v516/widget-light.png`）。
  - 夜间（`cmd uimode night yes`）：炭黑卡片 + 浅色标题 + `#5B86E5` 强调色，可读性正常；切回浅色恢复（`shots/v516/widget-dark.png`）。
  - 交互与联动：点击头条打开 `RssArticleActivity` 且已读 +1（4→3），返回桌面后自动变为「3 篇未读」、头条切换为下一条、第二条同步后移（`shots/v516/widget-after-read.png`）；点击第二条打开「v556 文章二」；点击头部打开 `MainActivity_`。
  - 全部已读（DB 置 read=1 后触发更新）：显示「已读完」+ 最新文章灰色标题并隐藏第二条；清空文章显示「优雅阅读永不过时 / 还没有文章，点击从这里开始」（`shots/v516/widget-empty.png`）；恢复基线后回到 4 篇未读。
  - 测试小部件已从桌面移除；模拟器恢复数据基线 4 订阅 / 62 篇 / 58 已读，清 `article_img_cache`，主题恢复浅色。
- 回归：Unit50 新增 22 项断言（未读数 / 头条去空白 / 元信息格式 / 双条展示 / 单条无次条 / 全部已读 / 无来源回退 RSS / 空标题回退 / pubTime=0 仅来源 / 已读头条不给次条 / 空态标题与文案 / `formatTime(t, now)` 的刚刚、分钟、小时、零值），**RESULT pass=551 fail=0**；Compare 前 74 行与原报告仅版本号差异，已合并（report.md 908 行 + 本节）。
- 构建产物：`build/rss_signed_v5616.apk` = `../锤子阅读-RSS版.apk`（19,889,857 字节，sha1 `f49e8745a92a78921628f2978385125c19871813`，`package='com.bbbbqaq.smartisan.reader' versionCode='3045' versionName='5.6.16'`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变）。GitHub 仓库尚未同步 v5.6.16（含新增 `RssWidgetProvider.java`、小部件资源与清单接收器）。


---

## 四十二、v5.6.17 设置页 edge-to-edge 沉浸、对比度计算与圆角阴影统一（2026-12-19）

- 需求（用户截图 + 原话）：「导航栏没沉浸，要适配 edge to edge。对比度不够，要计算一下，阴影圆角不统一。」
- 一、edge-to-edge 系统栏（解决「导航栏没沉浸」）
  - 根因：旧 `RssSystemBars.apply(Activity)` 在 API < 35 时用不透明纯色条（状态栏 `#FFFFFF`、导航栏 `#F5F5F5`），不延伸内容；在 API ≥ 35 时改为给 `android.R.id.content` 加系统栏 padding、并把窗口背景设成状态栏色 `#FFFFFF`。设置页底色是 `#F2F3F5`，于是底部导航栏区域露出白色窗口背景、顶部状态栏与标题栏之间还露出 `line_above_titlebar` 发丝线，页面被白条包住，没有沉浸。
  - 新增 `RssSystemBars.apply(Activity, int pageBg)`：窗口背景 = 页面底色；状态栏透明（API 21+）；导航栏透明并关闭对比度强制（API 29+）；API 30+ 用 `setDecorFitsSystemWindows(false)`，API 21–29 用 `SYSTEM_UI_FLAG_LAYOUT_STABLE | LAYOUT_FULLSCREEN`（API 29 另加 `LAYOUT_HIDE_NAVIGATION`）；图标深浅随主题（API 30+ `WindowInsetsController.setSystemBarsAppearance`，API 23+ `LIGHT_STATUS_BAR`，API 26+ 另加 `LIGHT_NAVIGATION_BAR`）。API < 29 导航栏保持不透明但改用 `pageBg` 着色，避免旧机型白图标不可读。
  - 新增 `RssSystemBars.listen(View, InsetsListener)`：统一上报 `left/top/right/bottom`（`top` 合并 displayCutout 安全区；`bottom` 仅在 `navBarOverlays()`（API ≥ 29）时返回导航栏 inset）。
  - 三页适配：
    - 设置页（`RssSettingsActivity`）：根布局顶部新增 `statusBg` 背板（`RssColors.titleBarBg`：浅 `#FFFFFF` / 深 `#1B1B1B`），`titleRoot` 的 `topMargin = top`，隐藏 `line_above_titlebar`；`ScrollView` `clipToPadding=false`，`paddingBottom = bottom`，底色 `#F2F3F5` / `#121212` 一直铺到屏幕底边。
    - 订阅管理页（`RssManageActivity`）：同样的状态栏背板 + 标题栏 `topMargin` + 隐藏 `line_above_titlebar`；`ListView` / 空态 `paddingBottom = bottom`，`clipToPadding=false`。
    - 文章页（`RssArticleActivity`）：同样状态栏背板 + 标题栏 `topMargin`；AI 总结面板仍贴到物理底边、内容以 `bottomInset` 为底部 padding（浅 `#F6F6F7` / 深 `#262626` 铺到导航栏下）；无 AI 面板时 `webContainer` 加底部 padding，正文末行不被手势条遮挡。
    - 原壳兼容：`BaseActivity.smali`（`setContentView(int)`）调用旧 `apply(Activity)`、`fragments/a.smali` 调用 `applyWindowBackground(Activity)`，因此保留这两个旧入口（行为与原 v5.6.16 一致，首页等原壳页面不受影响）。首版曾因删除旧 `apply(Activity)` 在首页启动时抛 `NoSuchMethodError`，恢复后复验首页正常。
- 二、对比度计算（WCAG 2.1 relative luminance / contrast ratio，AA 正文 4.5:1）
  - 新增纯函数 `RssColors.luminance(int)` 与 `RssColors.contrastRatio(fg, bg)`（供测试与后续审计）。
  - 计算表面：浅色 `#FFFFFF`（白）、`#F2F3F5`（设置页底）、`#F1F2F4`（预览面板）、`#F0F1F4`（分段轨道）；深色 `#121212`（底）、`#232323`（卡片）、`#2F2F2F`（预览面板）、`#333333`（分段轨道）。

| 令牌 | 模式 | 旧值 → 旧对比度 | 新值 → 新对比度（最差表面） |
|---|---|---|---|
| `summary` | 浅 | `0x66000000`（≈`#999999`）→ 2.85:1 白 | `#5C5C5C` → 6.69:1 白 / 6.02:1 设置页底 / 5.92:1 轨道 |
| `meta` / `hint` / `dialogInputHint` | 浅 | `0x4d000000`（≈`#B2B2B2`）→ 2.12:1 白；`#999999` → 2.85:1 | `#6B6B6B` → 5.33:1 白 / 4.80:1 设置页底 / 4.76:1 面板 / 4.72:1 轨道 |
| `accent`（填充，白字在其上） | 浅 | `#4C75DA` → 白字 4.32:1 | `#4067CC` → 白字 5.21:1；白底 5.21:1 / 设置页底 4.69:1 |
| `summary` | 深 | `#9A9A9A` → 4.49:1 轨道 | `#A6A6A6` → 6.46:1 卡片 / 5.19:1 轨道 |
| `meta` / `hint` / `dialogInputHint` | 深 | `#757575` → 3.41:1 卡片 / 2.74:1 轨道 | `#A0A0A0` → 6.01:1 卡片 / 5.12:1 面板 / 4.83:1 轨道 |
| `titleRead` | 深 | `#8C8C8C` → 3.76:1 轨道 / 4.67:1 卡片 | `#B3B3B3` → 6.03:1 轨道 / 7.50:1 卡片 |
| `accent`（填充，白字） | 深 | `#5B86E5` → 白字 3.51:1 | `#4470D4` → 白字 4.65:1；卡片上 3.38:1（非文本 3:1 达标） |
| `accentText`（新增，链接/强调文字） | 深 | 旧 `accent` 在卡片 4.48:1 | `#7FA3F0` → 卡片 6.29:1 / 轨道 5.05:1 |
| `dialogAction` | 浅 | `#4C75DA` → 4.32:1 白 | `#4067CC` → 5.21:1 白 |
| 文章预览作者行 | 浅 / 深 | `#999999` / `#808080` → 2.6:1 / 3.3:1 | `RssColors.meta` → 4.76:1（面板）/ 5.12:1 |

  - 保留项（原本已达标）：`title` `0xCC000000`（11.75:1 设置页底）、`dialogTitle #222`（14.3:1）、`dialogMessage #505050`（7.14:1 轨道）、深色 `title #F2F2F2`（11.29:1 轨道）、`dialogMessage #B8B8B8`（6.37:1 轨道）。
  - 新增 `accentText(ctx)`（浅 `#4067CC` / 深 `#7FA3F0`）专供“强调色文字”（关于卡片仓库链接、`dialogAction`），避免深色强调填充太暗当文字不达标；`accent(ctx)` 仅作填充并保证白字 ≥ 4.5:1。全站列表摘要 / 元信息 / 对话框提示同步受益。
- 三、圆角与阴影统一（解决「阴影圆角不统一」）
  - 在 `RssSettingsActivity` 固化设计令牌：`RADIUS_CARD = 14dp`（卡片、关于页图标）、`RADIUS_PANEL = 10dp`（内嵌预览面板、分段轨道）、`RADIUS_CONTROL = 8dp`（选中胶囊、缩略图）、`CARD_ELEVATION = 2dp`。
  - 改动前后：卡片 12dp → **14dp**，并统一加 **2dp 柔和阴影**（旧版设置页卡片完全扁平、只有标题栏有阴影）；分段轨道 9dp → **10dp**，内边距 3dp → **2dp**，选中胶囊 7dp → **8dp**（`10 = 2 + 8` 同心圆角）；预览面板 8dp → **10dp**，内边距统一 16dp，底色由 `#F5F5F5`（近白难辨）改为新令牌 `panelBg` `#F1F2F4` / `#2F2F2F`（无阴影，保持“浮起=卡片 / 平铺=内嵌面板”的规则）；列表预览缩略图 10dp → **8dp**；关于页应用图标 14dp 对齐 `RADIUS_CARD`；章节强调竖条 2dp → 1.5dp 药丸（半圆端）。
  - 阴影只给卡片（`elevation 2dp`，浅/深色一致），内嵌面板、分段轨道、缩略图保持平面，避免同一卡片内出现两套阴影层级。
- 验证：
  - Unit50 新增 44 项断言（WCAG 工具函数：黑白 21:1 / 同色 1:1 / 对称；浅色 4 个表面 × summary/meta/accent 均 ≥ 4.5；深色 4 个表面 × summary/meta/accentText/titleRead 均 ≥ 4.5；白字在浅/深强调填充上均 ≥ 4.5；8 项定点比值回归；旧浅色 meta 2.12:1 对比；测试输出：浅白 6.69/5.33/5.21，设置页底 6.02/4.80/4.69，面板 5.97/4.76/4.65，轨道 5.92/4.72/4.61；深底 7.70/7.16/7.49，卡片 6.46/6.01/6.29，面板 5.50/5.12/5.36，轨道 5.19/4.83/5.05），**RESULT pass=595 fail=0**。
  - Compare：前 74 行与原报告仅版本号差异（`5.6.16`→`5.6.17`），`v50/*.jsonl` 与 `eval/v50` 字节一致，报告头部 74 行已替换并合并。
  - 模拟器（emulator-5554，1080×2160，Android 11；截图 `shots/v517/`）：
    - 设置页浅色：顶行像素 `#FFFFFF`（状态栏与标题栏连成整块白，无发丝线），底行 `#F2F3F5`（页面底色铺到透明导航栏下，深色导航按钮可读）；卡片 14dp 圆角 + 柔和阴影，分段轨道 10dp / 胶囊 8dp，预览面板 `#F1F2F4` 10dp；文案对比明显提升；版本号「版本 5.6.17」。
    - 设置页深色：顶行 `#1B1B1B`、底行 `#121212`，浅色系统图标；卡片/面板/选中胶囊层次清晰。
    - 订阅管理页浅 / 深：顶行 `#FFFFFF` / `#1B1B1B`、底行同为页底/标题栏底色，无白条或黑条。
    - 文章页浅 / 深：状态栏无缝，AI 总结面板底边铺到屏幕物理底边（底行 `#F6F6F7` / `#262626`），「AI 总结 / 点击展开」位于导航栏上方。
    - 首页回归：原壳 `MainActivity_` 正常启动，列表摘要 / 元信息使用新对比度颜色仍保持原有层级；首页沿用原壳系统栏策略（白底时观感无缝）。
  - 测后恢复基线：4 订阅 / 62 篇 / 58 已读，清 `article_img_cache`，主题恢复浅色，测试时打开的 article id=60 已读状态随数据库还原。
- 构建产物：`build/rss_signed_v5617.apk` = `../锤子阅读-RSS版.apk`（19,889,857 字节，sha1 `e35e164c8eaef6819975bdfaea7e64076c0ce92d`，`package='com.bbbbqaq.smartisan.reader' versionCode='3046' versionName='5.6.17'`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变）。GitHub 仓库尚未同步 v5.6.16 / v5.6.17。


---

## 四十三、v5.6.18 首页 edge-to-edge（状态栏 / 导航栏按新样式）（2026-12-19）

- 需求（用户原话）：「首页状态栏和导航栏也按新样式调一下」——v5.6.17 已把设置 / 管理 / 文章三页改为透明系统栏，首页（原壳 `MainActivity_` → `ComponentActivity` + `RssFragment`）仍走旧的 legacy 着色：浅色状态栏纯白并在状态栏与标题栏之间保留 `line_above_titlebar` 发丝线，导航栏是 `#F5F5F5` 灰条（夜间 `#1B1B1B` 与页面近色但不透明），不沉浸。
- 改动：
  - `RssSystemBars.apply(Activity)`（被补丁 `BaseActivity.setContentView(int)` 调用）：v5.6.18 先探测 `R.id.title_bar_normal`，存在（首页壳 `activity_main`）则走新增 `applyShell`，否则仍走改名后的 `legacyApply`（原行为，保证其余原壳页面不变）。
  - 新增 `RssSystemBars.applyShell(Activity, View titleBar)`：直接复用 v5.6.17 的 `apply(activity, RssColors.pageBg(activity))`（窗口背景 = 页面底色、状态栏 / 导航栏透明、API 30+ `setDecorFitsSystemWindows(false)`、深浅图标随主题）；隐藏 `line_above_titlebar`；把 `android.R.id.content` 的首个子视图（`layout_shift`）背景设为 `RssColors.titleBarBg`（浅 `#FFFFFF` / 深 `#1B1B1B`，与 `pageBg` 同值）使状态栏区域与标题栏连成一块；通过 `listen()` 把状态栏 inset 用作 `title_bar_normal` / `fake_radiogroup` 的 `topMargin`。
  - `RssSystemBars.applyWindowBackground(Activity)`（`fragments/a.smali` 在 `BaseFragment.onAttach` 调用）：旧实现把窗口背景设为 `#000000`（夜间 `#141414`），在透明状态栏下会在顶部露出黑条；改为始终 `RssColors.pageBg(activity)`（白 / `#1B1B1B`）。
  - `RssFragment`：`onCreateView` 末尾对 `root` 调用 `RssSystemBars.listen`，新增 `applyBottomInset(int bottom)`——给 `PullToRefreshListView.getRefreshableView()`（`HeaderListView`）设 `clipToPadding=false` 并把底部 padding 提到 `原值 + bottom`（原值缓存于 `listBaseBottomPad`，每次 `onCreateView` 重置）；`stateView` 底部 padding 同样增加（`stateBaseBottomPad`）。列表滚动时条目可穿过透明导航栏下方，滚到底时最后一行 / 「没有更多文章」停在导航栏之上，导航栏区域透出 `activity_content_background` 的条纹底色。
- 验证：
  - 模拟器（emulator-5554，1080×2160，Android 11 / API 30；截图 `shots/v518/`）：
    - 浅色顶部：状态栏 y=2/30/64 与标题栏 y=70..196 均为 `#FFFFFF`，无发丝线；视图树 `line_above_titlebar` 已不在（GONE），`title_bar_normal [0,66][1080,198]`、`fragment_container [0,198][1080,2028]`，状态栏图标为深色。
    - 浅色底部：滚动到底后「没有更多文章」footer 位于 `[0,1808][1080,2028]`，最后一条文章在 1808 之上；导航栏区域 y=2029..2157 像素 `#F2F2F2` / `#F0F0F0`（条纹底色铺到物理底边），三键图标深色叠于其上（不再是 `#F5F5F5` 灰条）。
    - 夜间顶部：状态栏 / 标题栏像素 `#1B1B1B`（27,27,27）无缝；底部导航栏区域 `#1C1C1C`（28,28,28）/ `#1B1B1B`，导航图标白色（255,255,255）。
    - 日志无 `FATAL EXCEPTION`；`RssSettingsActivity`（版本 5.6.18）、`RssArticleActivity`、首页滚动 / 刷新路径均正常。
  - Unit50 全量回归 **pass=595 fail=0**（本版为窗口 / insets 改动，未新增纯 JVM 断言）；Compare 前 74 行与原报告仅 `5.6.17`→`5.6.18` 版本号差异（`diff_lines=0`），`v50/*.jsonl` 与 `eval/v50` 字节一致。
  - 测后恢复基线：4 订阅 / 62 篇 / 58 已读，清 `article_img_cache`，系统切回浅色。
- 构建产物：`build/rss_signed_v5618.apk` = `../锤子阅读-RSS版.apk`（19,893,953 字节，sha1 `2a86e356ab930a394b68aa824dea0c72653321d0`，`versionCode='3047' versionName='5.6.18'`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变）。GitHub 仓库仍未同步 v5.6.16 / v5.6.17 / v5.6.18。


---

## 四十四、v5.6.19 其余页面 / 组件旧样式清理（审计 + 统一）（2026-12-19）

- 需求（用户原话）：「其他页面也查一遍有没有用旧样式的」。
- 审计范围：`rss_src` 全部 28 个类 + 小部件资源；RSS 版本页面跳转只有 `RssSettingsActivity` / `RssManageActivity` / `RssArticleActivity` 与系统 `ACTION_VIEW`，原壳其他 Activity（`ArticleActivity`、`WebsiteActivity` 等）无入口，继续走 `legacyApply` 保持原样。
- 发现的旧样式与修复：

| 位置 | 旧样式 | 改为 |
|---|---|---|
| `RssColors.statePrimary / stateSecondary`（文章页错误态 `t1/t2`、首页空态 StateView 文字） | `0x33000000`（≈1.6:1）/ `0x1f000000`（≈1.3:1），夜间 `#66ffffff`/`#40ffffff`（≈3.9:1 / 2.2:1） | 复用 `titleRead`（浅 `#666666` 5.74:1 / 深 `#B3B3B3` 7.50:1）与 `meta`（浅 `#6B6B6B` 5.33:1 / 深 `#A0A0A0` 6.01:1） |
| 首页空态 StateView 的 `can_not_get_data` / `please_connect_net`（原壳 `layout/state.xml` 硬编码 `#33000000` / `#1f000000`） | 几乎不可见的空态/错误态文案 | `RssFragment.styleStateActionButton()`（已改名覆用）追加两行 `setTextColor(statePrimary/stateSecondary)`，对话框外不碰原壳资源 |
| 首页「未读」筛选开启文字色 | `RssColors.accent(ctx)`，夜间 `#4470D4` 在 `#1B1B1B` 上仅 3.6:1 | `RssColors.accentText(ctx)`（浅 `#4067CC` 5.21 / 深 `#7FA3F0` 6.19） |
| 首页空态按钮（`styleStateActionButton`） | 4dp 圆角，pressed 旧蓝 `#3C63C4` / `#4A72CE` | 8dp（控件令牌），pressed 新令牌 `RssColors.accentPressed`（浅 `#3559B8` 白字 6.42 / 深 `#3D66C8` 白字 5.34） |
| 首页列表缩略图（`RssAdapter`） | 10dp 圆角（与设置页缩略图 8dp 不一致） | 8dp（`RADIUS_CONTROL`） |
| 文章页 AI 卡片（`RssArticleActivity.aiCardBg`） | 顶角 12dp、底色 `#F6F6F7`/`#262626`、描边 `#E8E8E8`/`#383838`（一次性灰） | 顶角 14dp（卡片令牌）、底色 `panelBg`（`#F1F2F4`/`#2F2F2F`）、描边 `divider`（`#ECECEC`/`#333333`）；`aiToggle` 按压 6→8dp |
| 文章页错误态按钮（`buildButtonBg`） | 4dp 圆角、单色无按压态 | 8dp + `accent` / `accentPressed` StateList |
| 文章正文 CSS（`RssLayout` 4 处 + `RssArticleActivity` 夜间注入 2 处） | 浅色强调色 `#4c75da`（白底 4.32:1 不达 AA）；深色 footer `#808080`（`#1b1b1b` 上 4.41:1） | `#4067cc`（5.21:1）；footer `#a0a0a0`（6.59:1）。其余正文/标题/引用/表格/翻译块色已 ≥ 4.5:1 保留 |
| 对话框 `RssDialog` / `RssDialogs` | 卡片 12dp、颜色/描边硬编码 `#242424`/`#FFFFFF`/`#3a3a3a`；输入框 4dp、按钮按压 4dp、选项行/胶囊/AI 按钮 6dp | 卡片 14dp（`dialogBg` + `divider`）；输入框 / 按钮 / 选项行 / 胶囊 / 搜索行 / AI 按钮统一 8dp；阴影 10dp 对话框浮层保留 |
| 小部件（`RssWidgetProvider` + res） | 布局默认 `#8A8A8A`×3 / `#4C75DA`、`rss_widget_accent_{light,dark}` `#4C75DA`/`#5B86E5`；count 文字用 `accent`（夜间 3.38:1）；次条 `0xB3FFFFFF`/`0x99000000` | 默认色 `#6B6B6B` / `#4067CC`；蓝点 `#4067CC` / `#4470D4`；count 文字改 `accentText`；次条改 `RssColors.titleRead`（8dp/18dp 小部件自有圆角保留） |
| 管理页 `RssManageActivity` | 全走 `RssColors`、无硬编码旧色/旧圆角（v5.6.17 已适配） | 无需改；`pressBg(20)` 为 40dp 圆形按钮专用半径，保留 |
| 设置页文章预览 `buildArticlePreview` | `#343434/#EDEDED`、`#5C5C5C/#C4C4C4`、`#525252/#B8B8B8`、`#E4E4E4/#3A3A3A`（与正文 CSS 对应，非旧调色板，均 ≥ 4.5:1） | 保留（正文样例色） |
| 原壳 legacy 页面（无入口） | `legacyApply` 不透明系统栏 | 保留（RSS 版本不可达） |

- 验证：
  - Unit50：新增 10 项 v5.6.19 断言（pressed 白字对比 `6.42`/`5.34`、≠ 常态 accent、旧 20% 黑 1.6:1、state 新色 ≥ 4.5），并更新 3 项 CSS 断言 `#4c75da`→`#4067cc`；**RESULT pass=605 fail=0**。
  - Compare：前 74 行仅 `5.6.18`→`5.6.19` 版本号差异（`diff_lines=0`），`v50/*.jsonl` 与 `eval/v50` 字节一致（CSS 颜色不影响文本/图片/噪音统计）。
  - 模拟器（API 30；截图 `shots/v519/`）：
    - 首页浅色：开启「未读」文字像素 `(64,103,204)` = `#4067CC`；夜间 `(127,163,240)` = `#7FA3F0`。
    - 搜索无结果空态：主文案最深像素 `(96,96,96)`（≈`#666666` 抗锯齿）、副文案 `(107,107,107)`（≈`#6B6B6B`），从原 20% 黑（“看不见”）恢复可读；「刷新」按钮 8dp 圆角 `#4067CC`。
    - 添加订阅对话框浅/深：卡片 14dp + `#FFFFFF`/`#242424`，输入框 8dp + `#F5F5F5`/`#2F2F2F`，动作色 `#4067CC`/`#7FA3F0`。
    - 文章页：AI 卡片顶角 14dp、底色 `#F1F2F4`，h2 左侧强调条 `#4067CC`。
    - 管理页/设置页（版本 5.6.19）无回归。
  - 测后恢复基线：4 订阅 / 62 篇 / 58 已读，清 `article_img_cache`，切回浅色。
- 构建产物：`build/rss_signed_v5619.apk` = `../锤子阅读-RSS版.apk`（19,893,953 字节，sha1 `dee27d9af35035d31be787999c8d3cdf469aefec`，`versionCode='3048' versionName='5.6.19'`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变）。GitHub 仓库仍未同步 v5.6.16–v5.6.19。


---

## 四十五、v5.6.20 首页分类标签：克制的滑动选中动效（2026-12-19）

- 背景：前一版 v5.6.20 采用自绘拟物胶囊（渐变 / 描边 / 投影 / 弹跳过冲），用户反馈「改得太丑」，已完整撤回（`git revert` 同步回滚仓库、删除 Release 与 tag，工作目录回到 v5.6.19 / 3048）。随后用户要求「用克制的方案做」。
- 设计原则：**外观与原版保持一致**，只把「瞬切」换成「平滑过渡」——
  - 选中块直接复用原版 9-patch（浅 `explore_category_btn_selected` 白底圆角块，夜间 `#3A3A3A`），按压层复用原版 `explore_category_btn_press`（浅 `#33000000` 20% / 夜间 9% 白），不新造渐变、描边、投影。
  - 不做回弹 / 过冲，不使用弹簧曲线；不做胶囊化「未读」开关（保持原文字开关）。
- 改动：
  - 新增 `RssMotion`（纯 JVM，便于单测）：`clamp01`、`easeOutCubic`、`lerp`、`blendColor`（ARGB 插值）。
  - 新增 `RssTabStrip extends RadioGroup`（`RssFragment.replaceTabStrip()` 原位替换，保留 `R.id.interest_radiogroup` 与布局参数，构造时显式 `setOrientation(HORIZONTAL)` 以还原 XML 横向排列）：
    - **滑动选中块**：`dispatchDraw` 在标签文字下方绘制原版 9-patch 选中块；切换时 220ms `easeOutCubic` 从旧标签矩形插值到新标签矩形（`onSelectionChanged(true)`），结束后精确对齐，无过冲。
    - **文字颜色过渡**：180ms 内离开的标签由 `accentText` 渐回 `titleRead`、进入的标签由 `titleRead` 渐到 `accentText`（浅 `#4067CC` / `#666666`，深 `#7FA3F0` / `#B3B3B3`），其余保持未选中色；`snapColors()` 用于重建后直接对齐。
    - **按压反馈**：按下时 80ms 把原版按压 9-patch 淡入到该标签区域，抬手 / 取消 140ms 淡出；选中块不随之跳动。
    - **重建对齐**：`buildTabs()` 末尾调用 `onTabsRebuilt()`，重建后选中块与文字颜色直接落到选中项，不播放动画；`onLayout` 中同步矩形防止布局变化错位。
  - `RssColors` 新增 `tabText(ctx)`（= `titleRead`）与 `tabSelectedText(ctx)`（= `accentText`）；标签项 `rb.setBackground(null)` 去掉旧 selector，左右 padding 12dp，初始文字色 `tabText`，仍保持 48dp 最小高度 / 宽度。
  - 版本号四处同步为 **3049 / 5.6.20**。
- 验证：
  - Unit50 新增 25 项 v5.6.20 断言（缓动端点 / 单调 / 永不过冲、插值、ARGB 混合边界、4 项配色对比度 + 夜间选中块与栏底分离度、11 项源码回归守卫：复用原版 9-patch、无渐变 / 无弹簧、横向排列、重建对齐等），**RESULT pass=636 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版字节一致；前 74 行规范化版本号后与旧报告完全相等。
  - 模拟器（emulator-5554，1080×2160，Android 11；截图 `shots/v521/`）：
    - 浅色默认：选中块几何与原版一致（`x=100` 处 `y=230` 边缘 `(230,230,230)`、`y=297` 起投影 `(221,221,221)→(250,250,250)`），选中标签文字为强调色 `(64,103,204)`=`#4067CC`，未选中标签 `(102,102,102)`=`#666666`，栏底 `#FFFFFF`。
    - 切换：点击「未分类」后蓝字 bbox `(231,245)-(394,285)`、选中块移动到 `(207,231)-(417,296)`；点击「Tech」后蓝字 `(464,249)-(597,285)`；点回「全部」恢复。抓拍切换瞬间可见选中块位于两标签之间（中间帧白色区间 `(208,416)` 起点已离开 tab1、未到 tab2）。
    - 按压态：按住未选中标签时其区域出现原版按压层（`x=530` 处 `(237,237,237)`，底色 `(255,255,255)`），选中块仍停在原选中项；松手淡出。
    - 夜间：栏底 `(27,27,27)`、选中块 `(58,58,58)`（与原版夜间 9-patch 一致）、选中文字 `(127,163,240)`=`#7FA3F0`、未选中 `(179,179,179)`=`#B3B3B3`；点击「未分类」后选中块移动到 `(207,231)-(417,296)`。
    - 日志 `FATAL EXCEPTION = 0`；测后恢复基线 4 订阅 / 62 篇 / 58 已读、浅色、清 `article_img_cache`。
- 构建产物：`build/rss_signed_v5620.apk` = `../锤子阅读-RSS版.apk`（19,893,953 字节，versionCode 3049 / versionName 5.6.20，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `419620f20f5778d6409594f0f2a7f5508db2bf7a`）。

---

## 四十六、v5.6.21 分类标签按压反馈：缓动 / 单帧泵 / 滑出即释放（2026-12-19）

- 背景：v5.6.20 克制版上线后用户反馈「按压反馈不够顺滑细腻」。原实现存在三处粗糙点：按压层透明度按线性插值（无缓动）、`postOnAnimation(frame)` 多处直接调用可能重复投递帧、手指滑出标签或手势被取消时按压层不释放（残留到抬手才消失）。
- 改动（仅动 `RssTabStrip` / `RssMotion`，外观、配色、9-patch、选中块滑动与文字渐变全部不变）：
  - **缓动**：新增 `RssMotion.easeLerp(from, to, t)` = `lerp(from, to, easeOutCubic(t))`；按压透明度改用它计算，淡入 90ms、淡出 160ms，与选中块滑动共用同一条 `easeOutCubic`（快起软落、不过冲）。
  - **单帧泵**：新增 `frameScheduled` 标志与 `scheduleFrame()`，所有动画只投递一帧；`frame.run()` 先清标志再 `step()`，`step()` 返回 `more` 才续帧；`onDetachedFromWindow` 同步复位标志，避免重复投递导致的「同帧多次推进」与抖动。
  - **按压状态机**：新增 `touchIndex` 记录手指所在标签、`insideTab(index, x, y)`（6dp slop）；`DOWN` 落在新标签时先丢弃另一标签的残余淡出再从 0 淡入；`MOVE` 滑出标签即按取消释放（160ms 淡出）、滑回标签内恢复淡入；`UP` / `CANCEL` 清 `touchIndex` 并淡出。标签内的轻微抖动（slop 内）不打断按压层。
  - 类头注释与 `RssMotion` 注释同步为 v5.6.21；版本号四处同步为 **3050 / 5.6.21**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`、`eval/Compare.java`）。
- 验证：
  - Unit50 新增 29 项 v5.6.21 断言（`easeLerp` 端点 / 单调 / 前段加速、按压时长从源码解析为 90ms / 160ms 且入短于出、单帧泵守卫、`animatePress` / `insideTab` / `touchIndex` 状态机守卫、滑出释放 / 滑回恢复 / 抬手取消 / DOWN 重置、无渐变无弹簧、四处版本号），并修正 v5.6.20 版本断言为兼容 5.6.21，**RESULT pass=665 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版字节一致；前 74 行规范化版本号后与旧报告完全相等（`diff_lines=0`）。
  - 模拟器（emulator-5554，1080×2160，Android 11；截图 `shots/v521b/`）：
    - 浅色按下「未分类」：按压层在原版 9-patch 区域出现（`x=300/400,y=240` 为 `(237,237,237)`，`(300,280)` 为 `(241,241,241)`，边缘 `(214,230)` `(231,231,231)`），选中块仍停在「全部」。
    - 状态机：手指滑出标签（`MOVE 300 400→420`）后按压层消失 `(255,255,255)`；滑回标签内恢复 `(237,237,237)`；抬手后 `(255,255,255)`；整个「按下→滑出→滑回→抬手」过程选中项保持「全部」，未误触发切换（uiautomator `checked="true"` 仍为「全部 (4)」）。
    - 标签内轻微 MOVE（`y 250→270`）按压层保持 `(237,237,237)`，抬手释放。
    - 点击切换：点「未分类」后选中块滑到 `x 207–417`、蓝字 bbox `(232,245)-(394,285)`；点「Tech」按住时其区域 `(530,240)` / `(600,240)` 为 `(237,237,237)`；切回「全部」恢复。
    - 夜间：栏底 `(27,27,27)`、选中块 `(58,58,58)`；按住未选中标签按压层 `(75,75,75)`（原版夜间 9% 白叠加），滑出释放回 `(58,58,58)`、滑回恢复 `(75,75,75)`、抬手回 `(58,58,58)`。
    - 日志 `FATAL EXCEPTION = 0`；测后恢复基线 4 订阅 / 62 篇 / 58 已读、浅色、清 `article_img_cache`。
- 构建产物：`build/rss_signed_v5621.apk` = `../锤子阅读-RSS版.apk`（19,898,049 字节，`versionCode 3050 / versionName 5.6.21`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `cfacf3c556689c5990abf2b3337d6e5ba1dec066`）。GitHub 仓库仍停在 v5.6.19（`456c534`），v5.6.20 / v5.6.21 未同步。

---

## 四十七、v5.6.22 设置页卡片收紧上下留白、阴影调淡（2026-12-19）

- 背景：用户反馈设置页卡片「上下边距有点大」，且卡片阴影偏重，希望调淡一点点、整体统一协调。
- 改动（仅动 `RssSettingsActivity` 的卡片令牌与内部节奏，配色、圆角、控件样式、功能逻辑均不变）：
  - **卡片内边距令牌化**：新增 `CARD_PAD_H = 14f` / `CARD_PAD_V = 10f`；`card(int pad)` 改为无参 `card()`，内部 `box.setPadding(dp(CARD_PAD_H), dp(CARD_PAD_V), dp(CARD_PAD_H), dp(CARD_PAD_V))`；删去 `cardPad = dp(16)` 与旧的 16dp 全向内边距。全部 8 张卡片（主题 / 字体设置 / AI 总结 / AI 翻译 / 订阅数据 / 存储管理 / 后台刷新 / 关于）统一走同一工厂方法。
  - **阴影调淡**：`CARD_ELEVATION` 由 `2f` 降为 `1f`（`dp(1f)`，模拟器 2.75 密度下 3px），仍是全页卡片共享的同一令牌；圆角令牌 `RADIUS_CARD 14 / RADIUS_PANEL 10 / RADIUS_CONTROL 8` 不变。
  - **行与分隔线节奏**：`settingRow` 最小高度由 50dp 收至 48dp（仍为 48dp 最小触控目标）；OPML / 存储两张双行卡片内分隔线的上边距由 4dp 收到 2dp，与 AI 总结 / AI 翻译各行分隔线的 2dp 节奏统一。
  - **关于卡片**：外层卡片内边距收紧后，`aboutBox` 内边距由 `8/16/8/18` 改为 `8/8/8/10`，避免与卡片内边距叠加造成底部留白过大。
  - 版本号四处同步为 **3051 / 5.6.22**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`、`eval/Compare.java`）；`RssSettingsActivity` 令牌注释与 `card()` 文档注释同步为 v5.6.22。
- 验证：
  - Unit50 新增 34 项 v5.6.22 断言（阴影 1f 且旧 2f 已移除、`CARD_PAD_H = 14f` / `CARD_PAD_V = 10f` 且垂直 < 水平 < 16、`card()` 无参且 `card(cardPad)` / `card(int pad)` / `int cardPad` 均已移除、8 张卡片全部 `= card();` 且调用点计数为 8、行高 48dp 且旧 50dp 已移除且 ≥ 48dp 触控下限、关于卡片内边距、两张双行卡片分隔线 2dp 且无 4dp 残留、圆角令牌未变、注释守卫、四处版本号），并修正 v5.6.21 版本断言为通用当前版本，**RESULT pass=699 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版字节一致；前 74 行规范化版本号后与旧报告完全相等。
  - 模拟器（emulator-5554，1080×2160，density 2.75，Android 11；截图 `shots/v522/`）：
    - 浅色单行卡片（后台定时刷新）高 187px ≈ 68dp（旧 82dp：10 + 48 + 10），卡片内文字顶距卡顶 75px ≈ 27dp（旧 31dp）、底距 73px ≈ 26.5dp；两行卡片（存储管理）高 327px ≈ 119dp，两行文字间 `749-647=102px` ≈ 37dp（含 2dp 分隔线上边距与行内居中留白），上下留白对称。
    - 主题卡片：白区 x 44..1035（左右外边距 16dp 不变）、y 371..531 高 161px；卡片左右内边距由 16dp 收至 14dp（内部分段控件 `x 89..991`，卡内可用宽 948px = 1080 − 2×(44+38.5)）。
    - 阴影：卡片底边下方由 `(242,243,245)` 底色起 1px `(217,218,220)` → 2px `(230,231,233)` → 3px `(236,237,239)` → 4px `(240,241,243)` → 5px 回底色，渐隐约 5px；侧边 1px `(218,219,220)` → 3px 回底色；较 v5.6.21 的 2dp 阴影（底边最深 Δ36、渐隐约 11px；侧边 Δ28、约 9px）明显更淡更窄。
    - 夜间：卡片底色 `(35,35,35)` 不变，底边阴影仅 1px `(16,16,16)` 即回 `(18,18,18)`，几乎不可见；卡片高度与浅色一致（单行 186px、双行 326px、关于卡 581px）。
    - 关于卡片版本行显示「版本 5.6.22」；日志 `FATAL EXCEPTION = 0`；测后恢复基线 4 订阅 / 62 篇 / 58 已读、浅色、清 `article_img_cache`。
- 构建产物：`build/rss_signed_v5622.apk` = `../锤子阅读-RSS版.apk`（19,898,049 字节，`versionCode 3051 / versionName 5.6.22`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `3ee2b765f89aa10f0b76fff3de7082fdb236ae63`）。GitHub 仓库停在 v5.6.21（`fa947fe`），v5.6.22 待同步。

---

## 四十八、v5.6.23 设置页卡片：四边统一内边距 + 柔和均匀光晕（2026-12-19）

- 背景：v5.6.22 把卡片内边距拆成「左右 14dp / 上下 10dp」且把阴影降到 1dp，用户反馈「效果不好」——内边距四边不一致、1dp 平台阴影退化成一条硬线，要求：**所有设置项卡片内文字与卡片的内边距统一，左右与上下一致；卡片外阴影浓度统一且不能太硬，要柔和**。
- 改动（仅动 `RssSettingsActivity`，配色、圆角、控件样式、功能逻辑不变）：
  - **四边统一内边距**：删除 `CARD_PAD_H / CARD_PAD_V`，新增单一令牌 `CARD_PAD = 12f`；`card()` 改为两层结构——外层 `CardBox`（为光晕预留 `CARD_SHADOW_PAD = 12f` 的内边距，本身不绘制卡片表面），内层 `LinearLayout` 统一 `setPadding(pad, pad, pad, pad)`（四边同为 12dp），并通过 `box.setTag(inner)` + `cardBody(card)` 取回；全部 8 张卡片的子视图（主题、字体设置、AI 总结、AI 翻译、订阅数据、存储管理、后台刷新、关于）都改为添加到 `cardBody(...)` 这一内层容器。`aboutBox` 自身内边距归零（`0,0,0,0`），不再与卡片内边距叠加。`settingRow` 最小行高抽为令牌 `CARD_ROW_MIN = 48f`。
  - **柔和均匀光晕**：删除 `setElevation` 与 `CARD_ELEVATION`，改为 `CardBox.onDraw()` 用 `Paint.setShadowLayer` 在卡片矩形上绘制一层模糊阴影（`CARD_SHADOW_RADIUS = 12f` 模糊半径、`CARD_SHADOW_DY = 2f` 轻微下偏、浅色 `CARD_SHADOW_LIGHT = 0x0f000000` 6% 黑、夜间 `CARD_SHADOW_DARK = 0x40000000` 25% 黑），所有卡片共用同一组参数；`CardBox` 设 `setLayerType(LAYER_TYPE_SOFTWARE)`（`shadowLayer` 需要软件绘制）、`setClipChildren(false)` / `setClipToPadding(false)`，光晕在预留的 12dp 内边距内完整绘制（软件层按视图边界裁剪，因此预留空间必须落在视图内），卡片表面仍位于页面 16dp 栏距（`cardLp` 边距改为 `padH - dp(CARD_SHADOW_PAD)`）。
  - 版本号四处同步为 **3052 / 5.6.23**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`、`eval/Compare.java`）；令牌注释、`card()` 文档注释与 `CardBox` 类注释同步为 v5.6.23。
- 验证：
  - Unit50 新增 34 项 v5.6.23 断言（单一 `CARD_PAD = 12f`、旧 `CARD_PAD_H/V` 已删除、`inner.setPadding(pad, pad, pad, pad)`、`cardBody()` 取回内层、8 张卡片子视图全部走 `cardBody`、`aboutBox` 内边距归零、无 `setElevation` / `CARD_ELEVATION`、光晕令牌值（半径 12 / 下偏 2 / 浅色 6% 黑 / 夜间 25% 黑）、`haloPaint.setShadowLayer`、`CardBox` 自绘与软件层、光晕模糊半径 ≥ 4× 下偏、光晕颜色半透明、圆角令牌未变、四处版本号），并调整 v5.6.22 断言适配新令牌，**RESULT pass=723 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版字节一致；前 74 行规范化版本号后 diff=0。
  - 模拟器（emulator-5554，1080×2160，density 2.75，Android 11；截图 `shots/v523/`）：
    - **四边内边距实测一致**（卡片表面边界 ↔ 内部行/控件边界，density 2.75 下 12dp ≈ 33px）：主题卡片左 33 / 右 33 / 上 26 / 下 25px（分段轨道 106px 高，内部 2dp inset）；订阅数据卡片左 33 / 右 32 / 上 33 / 下 32px；存储管理卡片左 33 / 右 32 / 上 33 / 下 32px；后台定时刷新单行卡片左 33 / 右 32 / 上 33 / 下 32px；关于卡片上 33 / 下 32px（图标 64dp 与文字块左右居中）。四边误差 ≤ 1px（抗锯齿取整）。
    - **柔和光晕**：卡片表面 x 44..1035（仍为 16dp 栏距），光晕自卡片边缘向四周平滑衰减、无硬边——浅色下方从 `(233,234,236)`（底色 `(242,243,245)`，最深 Δ9）在约 33px（12dp）内渐隐回底色；上方 `(237,238,240)`→底色；左右两侧 `(235,236,238)`→底色；夜间卡片底色 `(35,35,35)`、页底 `(18,18,18)`，光晕 `(15,15,15)`→`(16,16,16)`→`(17,17,17)` 平滑过渡后回 `(18,18,18)`，同样柔和无硬线。所有卡片（主题 / 订阅数据 / 存储管理 / 后台刷新 / 关于）阴影参数与衰减曲线一致。
    - 关于卡片版本行显示「版本 5.6.23」；日志 `FATAL EXCEPTION = 0`；测后恢复基线 4 订阅 / 62 篇 / 58 已读、浅色、清 `article_img_cache`。
- 构建产物：`build/rss_signed_v5623.apk` = `../锤子阅读-RSS版.apk`（19,898,049 字节，`versionCode 3052 / versionName 5.6.23`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `5bd5a7b57d92c000667e636f1365382a684148d7`）。GitHub 仓库停在 v5.6.21（`fa947fe`），v5.6.22 / v5.6.23 待同步。

---

## 四十九、v5.6.24 设置页：文字到卡片四边统一 12dp，光晕改半分辨率位图（修复字体卡消失）（2026-12-19）

- 背景：v5.6.23 交付后用户反馈「该改的没改，边距一点没优化，字体设置模块还消失了」，并澄清边距指的是**文字墨迹到卡片四边的距离**（截图中「导出订阅 / 导入订阅」等行文字到卡片上/下边缘远大于到左右边缘）；同时确认「光晕效果还可以」，要求保留光晕观感。v5.6.23 的 12dp 只作用于内层容器 padding，行仍以 48dp 最小高度垂直居中，文字上下各多出约 17dp 空白；且整卡软件层在字体卡（高度超一屏）上超出系统软件层像素上限，导致整张字体卡被丢弃。
- 改动（仅动 `RssSettingsActivity`，配色、圆角、控件样式、功能逻辑不变）：
  - **字体卡消失根因与修复**：v5.6.23 的 `CardBox` 设 `setLayerType(LAYER_TYPE_SOFTWARE)` 以支持 `Paint.setShadowLayer`，字体设置卡片高度超过一屏，所需软件层像素 12666376 B > 系统上限 9331200 B，logcat 报 `View: CardBox not displayed because it is too large to fit into a software layer (or drawing cache)`，系统直接丢弃整卡。v5.6.24 彻底移除 `LAYER_TYPE_SOFTWARE`：`CardBox.onDraw()` 先把光晕用软件画布 `buildHalo(w, h)` 画进一张**半分辨率 ARGB_8888 位图**（`p.setShadowLayer(blur, 0f, drop, shadowColor)` 画圆角矩形），再在硬件画布上 `c.drawBitmap(haloCache, null, new RectF(0, 0, w, h), haloPaint)`（`FILTER_BITMAP_FLAG`）缩放绘制；位图按视图尺寸缓存（`haloCache / cacheW / cacheH`），`onDetachedFromWindow()` 回收；卡片表面用独立 `surfacePaint` 再画 `c.drawRoundRect(rect, radius, radius, surfacePaint)`。光晕令牌值未改（模糊 12dp / 下偏 2dp / 浅色 `0x0f000000` / 夜间 `0x40000000` / 预留 12dp），观感与 v5.6.23 一致。
  - **文字到四边统一 12dp**：`settingRow` 删除 48dp 最小高度（`CARD_ROW_MIN` 与 `setMinimumHeight`），改为行自身 `setPadding(0, pad, 0, pad)`，新增令牌 `CARD_ROW_PAD_V = 12f`；行内标题与右侧值两个 TextView 均 `setIncludeFontPadding(false)`，使字形墨迹紧贴行内边距。卡片主体 `inner.setPadding(pad, 0, pad, 0)` 只负责左右 12dp，垂直 12dp 由首/尾子项承担：行卡片（AI 总结 / 订阅数据 / 存储管理 / 后台刷新）首尾均为 `settingRow` 自带上下 12dp；主题 / 字体设置 / 关于卡片 body 自身四边 12dp（`aboutBox` 内边距仍为 0）；翻译卡 `trBody.setPadding(12dp, 12dp, 12dp, 0)`（首子项 `subLabel` 无自带 padding，尾子项 `settingRow` 自带底 12dp）。分隔线、hint 外边距、预览面板内边距、圆角与光晕参数均未改。
  - 版本号四处同步为 **3053 / 5.6.24**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`、`eval/Compare.java`）；令牌注释、`card()` / `CardBox` / `settingRow` 注释与翻译卡、关于卡注释同步为 v5.6.24。
- 验证：
  - Unit50 新增 v5.6.24 断言（无 `LAYER_TYPE_SOFTWARE`、`buildHalo(int,int)` 位图光晕、`Bitmap.createBitmap(bw, bh, ARGB_8888)`、半分辨率 `float s = 0.5f`、`drawBitmap(haloCache, ...)` + `FILTER_BITMAP_FLAG`、缓存与 `onDetachedFromWindow` 回收、`surfacePaint` 独立画圆角表面、`inner.setPadding(pad, 0, pad, 0)`、`CARD_ROW_PAD_V = 12f` 且无 `setMinimumHeight`、两处 `setIncludeFontPadding(false)`、四张行卡片 body 无垂直 padding、主题/字体/关于 body 四边 12dp、翻译卡 `(12,12,12,0)`、版本号 3053/5.6.24 等），并修正 v5.6.22 / v5.6.23 旧断言，**RESULT pass=732 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件（gcores / sspai / engadget）与上版字节一致；报告前 74 行规范化版本号后 diff=0。
  - 模拟器（emulator-5554，1080×2160，density 2.75，Android 11；截图 `shots/v524/`）：
    - **字体设置卡片完整恢复**：浅色顶部截图中主题卡 y 404..575、字体卡从 y 796 起持续绘制到预览区与底部，无软件层告警（`adb logcat -d | grep -cE "too large|FATAL"` = 0）；uiautomator 转储中字体卡及其首行「主页列表字号」、分段控件、列表预览、文章页面字号 / 字体 / 字重等全部在位。
    - **文字墨迹到卡片四边一致（12dp ≈ 33px，density 2.75）**：订阅数据卡 ink L 36 / R 34 / T 36 / B 38 px；存储管理卡 L 35 / R 35 / T 36 / B 39 px；后台定时刷新单行卡 L 35 / R 36 / T 36 / B 39 px（对应 TextView 边界 77..1003、行容器 239..342，左右内边距 33px、上下 33px）；关于卡图标顶距 33px、仓库地址 TextView 底距 32px；翻译卡首行「翻译模式」墨迹顶距 41px（含字形上升空间）、左 35px。主题卡分段轨道 x 77..1002（左 33 / 右 33 px），轨道顶 y 437（上距 33px）、底 y 542（下距 33px）。字体卡首行墨迹左 35px、顶 41px。v5.6.23 的「行高 48dp 垂直居中 → 文字到上下边约 29dp」问题已消除。
    - **光晕保留**：浅色卡片下沿 `(242,243,244)` 起向 `(235,236,238)` 渐隐约 33px（12dp）平滑回底色 `(242,243,245)`；夜间卡片底色 `(35,35,35)`、页底 `(18,18,18)`，光晕 `(16,16,16)`→`(17,17,17)`→`(18,18,18)` 柔和过渡，无硬线；夜间模式顶部与关于卡均正常绘制。
    - 关于卡片版本行显示「版本 5.6.24」；日志 `FATAL EXCEPTION = 0`；测后恢复基线 4 订阅 / 62 篇 / 58 已读、浅色、首页、`article_img_cache` 0 文件。
- 构建产物：`build/rss_signed_v5624.apk` = `../锤子阅读-RSS版.apk`（19,898,049 字节，`versionCode 3053 / versionName 5.6.24`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `233890bd5340fe3740d0cb652ac3e3919657e98d`）。GitHub 仓库停在 v5.6.21（`fa947fe`），v5.6.22–v5.6.24 待同步。

---

## 五十、v5.6.25 设置页：统一模块上下间距节奏（标题 / 卡片 / 提示 / 卡内分组）（2026-12-19）

- 背景：v5.6.24 交付后用户反馈「设置界面各个模块的上下间距不是很协调，可以再优化优化」。实测（density 2.75，1080×2160，uiautomator 转储 + 截图墨迹带）v5.6.24 的垂直间距链存在五处不协调：
  1. **折叠标题比普通标题高 29px**：`collapsibleHeader` 内 `line.setMinimumHeight(dp(30))` 使「AI 总结 / AI 翻译」标题容器高 183px，而普通 `sectionHeader` 为 154px，同一级标题节奏不一致。
  2. **提示（hint）与下一节标题偏紧**：五处 hint 只有 `topMargin = dp(10)`、没有下边距，hint 墨迹底到下一节标题墨迹顶仅约 31dp，而卡片表面到下一节标题约 39dp。
  3. **首节顶距与其余不一致**：首节「主题」用 `top = dp(18)`，其余七节用 `dp(26)`，标题栏底部到首节标题墨迹仅约 26dp，比模块间距离紧。
  4. **hint 自身带字体上下留白**：TextView 默认 `includeFontPadding=true`，12sp 提示文字框比墨迹高约 14px，使 `SPACE_HINT_TOP/BOTTOM` 不是真实视觉间距。
  5. **字体卡内 label 间距 16 / 18 / 14dp 不一**，且与预览面板 `matchWrap(dp(12)/dp(14))`、分隔线 `dividerLp(dp(16))`、翻译卡 `dividerLp(dp(12))` 混用多个值。
- 改动（仅动 `RssSettingsActivity`，配色、圆角、卡片 12dp 内边距、光晕、控件样式、功能逻辑全部不变）：
  - **新增一组垂直节奏令牌**（注释写明以墨迹测量、density 无关）：
    - `SPACE_FIRST_TOP = 20f`（标题栏 → 首节标题，含标题栏阴影/留白后视觉约 39dp）
    - `SPACE_SECTION_TOP = 24f`（上一模块 → 节标题，卡片 12dp 光晕预留 + 该值 ≈ 39dp 墨迹距）
    - `SPACE_SECTION_BOTTOM = 10f`（节标题 → 本卡表面，12dp 光晕预留 + 该值 ≈ 25dp 墨迹距）
    - `SPACE_HINT_TOP = 8f`（卡片表面 → hint 文字，12dp 光晕预留 + 该值 ≈ 24dp 墨迹距）
    - `SPACE_HINT_BOTTOM = 10f`（hint 文字 → 下一节标题，与 `SPACE_SECTION_TOP` 合成 ≈ 39dp 模块距）
    - `SPACE_PAGE_BOTTOM = 24f`（关于卡底 → 页面末尾）
    - `SPACE_GROUP = 16f`（卡内「控件/预览 → 下一 label」「预览面板上方」「分隔线上方」统一值）
    - `SPACE_LABEL_CONTROL = 8f`（label → 其分段控件）
    - `SPACE_GROUP_AFTER_DIVIDER = 12f`（字体卡分隔线 → 「文章页面字号」label）
  - **全部 8 处节标题**改为令牌调用：`sectionHeader("主题", padH, dp(SPACE_FIRST_TOP), dp(SPACE_SECTION_BOTTOM))`；其余 6 处普通标题与 2 处 `collapsibleHeader` 统一 `dp(SPACE_SECTION_TOP), dp(SPACE_SECTION_BOTTOM)`，不再有 `dp(18)/dp(26)/dp(10)` 原始字面量。
  - **折叠标题高度对齐**：`collapsibleHeader` 删除 `line.setMinimumHeight(dp(30))`，与 `sectionHeader` 同为单行标题高度（实测容器高 148px，与普通标题一致）。
  - **hint 统一布局**：新增 `hintLp(int padH)`（左右 `padH + dp(4)` 与标题墨迹同栏、`topMargin = dp(SPACE_HINT_TOP)`、`bottomMargin = dp(SPACE_HINT_BOTTOM)`），5 处 hint（`lpAiHint / lpTrHint / lpOpmlHint / lpStorageHint / lpAutoHint`）全部改走该方法；同时 5 处 hint 均加 `setIncludeFontPadding(false)`，使上下留白紧贴墨迹。
  - **卡内分组统一**：字体卡 `listFontSeg / artFontSeg / familySeg / weightSeg` 与翻译卡 `trModeSeg / trModeHint` 的 `matchWrap` 用 `dp(SPACE_LABEL_CONTROL)`；字体卡 `listPreview.row`、`preview.panel` 与分隔线 `dividerLp` 用 `dp(SPACE_GROUP)`；「文章字体」「文章字重」的 `subLabelTop` 用 `dp(SPACE_GROUP)`，「文章页面字号」用 `dp(SPACE_GROUP_AFTER_DIVIDER)`；翻译卡分隔线 `dividerLp(dp(12))` 改为 `dividerLp(dp(SPACE_GROUP))`。
  - 版本号四处同步为 **3054 / 5.6.25**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` `aboutVersion.setText("版本 5.6.25")`、`eval/Compare.java` 全部 8 处标签含 `v4.7 → v5.6.25`）。
- 验证：
  - Unit50：更新 v5.6.24 版本断言为 5.6.25 / 3054，新增 `testV5625()` 共 26 条断言（9 个令牌存在与数值、节奏单调性「标题→卡片 < 模块距」、首节用 `SPACE_FIRST_TOP`、其余 7 处标题均用 `SPACE_SECTION_TOP/BOTTOM` 且无原始 `dp(18)/dp(26)/dp(10)`、折叠标题 `line.setMinimumHeight` 已删、`hintLp` 存在且 5 处 hint 全部走它且无原始 `topMargin = dp(10)`、5 处 hint 均 `setIncludeFontPadding(false)`、关于卡底用 `SPACE_PAGE_BOTTOM`、字体卡 4 组 label 间距统一、预览面板/分隔线用 `SPACE_GROUP`、翻译卡同步、v5.6.24 卡片几何令牌未动、四处版本号 3054/5.6.25），**RESULT pass=758 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件（gcores / sspai / engadget）与上版字节一致；报告前 74 行规范化版本号后 diff=0；`eval/report.md` 头部替换为 v5.6.25 输出并追加本节（共 1186 行）。
  - 模拟器实测（emulator-5554，1080×2160，density 2.75，Android 11；截图 `shots/v525/`）：
    - **垂直节奏统一（墨迹距）**：标题栏底（y 198）→「主题」墨迹顶（303）≈ 38dp；「主题」墨迹底（339）→ 主题卡表面顶（409）≈ 25dp；主题卡表面底（580）→「字体设置」墨迹顶（688）≈ 39dp；字体卡表面底 →「AI 总结」墨迹顶 ≈ 39dp；「AI 总结」墨迹底 →「AI 翻译」墨迹顶 ≈ 41dp（折叠标题容器高 148px，与普通标题一致）；翻译卡表面底（1494/1454 屏）→ 翻译 hint 墨迹顶 ≈ 25dp；hint 墨迹底 →「订阅数据」墨迹顶 ≈ 40dp；订阅卡表面底 → hint 墨迹顶 ≈ 24dp；hint 底 →「存储管理」墨迹顶 ≈ 39dp；存储卡底 → hint ≈ 24dp；hint 底 →「后台刷新」≈ 39dp；后台刷新卡底 → hint ≈ 24dp；hint 底 →「关于」≈ 39dp。
    - **卡内分组**：字体卡 label → 分段控件 ≈ 8dp（统一）；控件/预览 → 下一 label ≈ 16dp（四组一致）；分隔线上下节奏一致；翻译卡「翻译模式」→ 分段 8dp、分段 → 提示 8dp、提示 → 分隔线 16dp。
    - **夜间模式**：卡片表面 `(35,35,35)`、页底 `(18,18,18)`，光晕与浅色同样柔和无硬线；各节间距与浅色一致（墨迹带位置逐项对齐）；关于卡显示「版本 5.6.25」。
    - 日志 `adb logcat -d | grep -cE "too large|FATAL"` = 0（浅色 / 夜间各一次）；测后恢复基线：浅色、首页、4 订阅 / 62 篇 / 58 已读、`article_img_cache` 0 文件。
- 构建产物：`build/rss_signed_v5625.apk` = `../锤子阅读-RSS版.apk`（19,898,049 字节，`versionCode 3054 / versionName 5.6.25`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `5a75201a072d50a307f0c84a851e73dabee817b3`）。

---

## 五十一、v5.6.26 设置页：整体收紧模块间距（紧凑一档，节奏比例不变）（2026-12-19）

- 背景：v5.6.25 交付后用户反馈「设置页面各模块可以再紧凑一些」。v5.6.25 的节奏已统一但整体偏松（模块间距约 39dp、标题到卡片约 25dp、卡片到提示约 24dp）。本版保持同一比例关系整体收紧约 30%，让八张卡片与提示更紧凑。
- 改动（仅 `RssSettingsActivity` 的间距令牌数值，调用点结构、卡片几何、配色、光晕、圆角、功能逻辑全部不变）：
  - 令牌新值：`SPACE_FIRST_TOP 20 → 14`、`SPACE_SECTION_TOP 24 → 16`、`SPACE_SECTION_BOTTOM 10 → 8`、`SPACE_HINT_TOP 8 → 6`、`SPACE_HINT_BOTTOM 10 → 8`、`SPACE_PAGE_BOTTOM 24 → 20`、`SPACE_GROUP 16 → 12`、`SPACE_LABEL_CONTROL 8 → 6`、`SPACE_GROUP_AFTER_DIVIDER 12 → 10`。
  - 节奏顺序保持：标题到卡片、卡片到提示仍是「紧对」（约 22–23dp），卡片 / 提示到下一节标题仍是「松对」（约 30–32dp），卡内 label 到控件 6dp、控件到 label 12dp、分隔线到 label 10dp。
  - 注释更新为 v5.6.26 的收紧说明与新的墨迹口径（首节约 32dp、标题→卡片约 23dp、卡片→提示约 22dp、模块间约 31dp）。
  - 版本号四处同步为 **3055 / 5.6.26**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` `aboutVersion.setText("版本 5.6.26")`、`eval/Compare.java` 全部 8 处标签含 `v4.7 → v5.6.26`）。
- 验证：
  - Unit50：更新 v5.6.24 / v5.6.25 版本断言为 5.6.26 / 3055，并把 v5.6.25 的令牌数值断言改为收紧后的新值；新增 `testV5626()` 10 条断言（9 个令牌逐一严格小于 v5.6.25 且等于新值、节奏顺序保持、收紧注释存在、模块距 ≥ 紧对 2 倍、标题 / 提示 / 页底 / 卡内分组仍全部走令牌无原始字面量、卡片几何令牌未动且无 `line.setMinimumHeight`、四处版本号），**RESULT pass=771 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件（gcores / sspai / engadget）与上版字节一致；报告前 74 行规范化版本号后 diff=0；`eval/report.md` 头部替换为 v5.6.26 输出并追加本节（共 1205 行）。
  - 模拟器实测（emulator-5554，1080×2160，density 2.75，Android 11；截图 `shots/v526/`）：
    - **收紧后墨迹距**（对比 v5.6.25）：标题栏底（198）→「主题」墨迹顶（287）≈ 32dp（原 38）；「主题」墨迹底（323）→ 主题卡表面顶（387）≈ 23dp（原 25）；主题卡表面底（558）→「字体设置」墨迹顶（644）≈ 31dp（原 39）；字体卡表面底 →「AI 总结」墨迹顶 ≈ 31dp；「AI 总结」→「AI 翻译」≈ 31dp；翻译卡表面底 → 翻译 hint 墨迹顶 ≈ 22dp；hint 墨迹底 →「订阅数据」墨迹顶 ≈ 31dp；订阅卡表面底 → hint 墨迹顶 ≈ 22dp；hint 底 →「存储管理」≈ 31dp；存储卡底 → hint ≈ 22dp；hint 底 →「后台刷新」≈ 31dp；后台刷新卡底 → hint ≈ 22dp；hint 底 →「关于」≈ 31dp。
    - **卡内分组**：字体卡 label → 分段控件 ≈ 6dp（旧 8）；控件 / 预览 → 下一 label ≈ 12dp（旧 16）；分隔线 → label ≈ 10dp（旧 12）；翻译卡「翻译模式」→ 分段 6dp、分段 → 提示 6dp、提示 → 分隔线 12dp。
    - **整体高度**：整页滚动由 v5.6.25 约 4 屏减为约 3.5 屏（关于卡底距页面底部 20dp，旧 24dp）；夜间模式（卡片 `(35,35,35)`、页底 `(18,18,18)`）间距与浅色一致、光晕柔和；关于卡显示「版本 5.6.26」；`adb logcat -d | grep -cE "too large|FATAL"` = 0（浅色 / 夜间各一次）；测后恢复基线：浅色、首页、4 订阅 / 62 篇 / 58 已读、`article_img_cache` 0 文件。
- 构建产物：`build/rss_signed_v5626.apk` = `../锤子阅读-RSS版.apk`（19,898,049 字节，`versionCode 3055 / versionName 5.6.26`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `594788a2c0a35ebee21bde03d48b34d359fb8af9`）。

---

## 五十二、v5.6.27 主题切换原地重建消除抖动、关于卡片新版本更新提示（2026-12-20）

- 背景：v5.6.26 交付后用户反馈两件事：① 设置页切换主题时会抖动（闪黑/白帧、滚动位置先回顶再跳回，返回首页时旧主题内容闪入并再次重建）；② 希望版本号处增加「发现新版本」更新提示，并可点击查看。
- 改动：
  - **主题切换改原地重建（不再 `Activity.recreate()`）**
    - 新增 `RssTheme`（`refreshInPlace` / `refreshHome` / `rethemeTitleBar` / `drawable`）：设置页走 `rebuildPageKeepingScroll()`；首页重新应用系统栏、标题栏背景/文字色与三个图标（反射 `TitleBar` 私有左右图标列表）、`RssFragment.applyTheme()`、`RssAdapter` 按 `night` 标记重建行背景；其余页回退 `recreate` 并 `overridePendingTransition(0, 0)`。
    - 新增 `RssScrollView`：`restoreScrollY(y)` 在首次 `onLayout` 内容高度可用时直接 `scrollTo`，首帧前完成定位（不会先回顶再跳回）。
    - `RssPrefs` 新增 `themedContext(base)`（按 `theme_mode` 生成对应 night 的 ConfigurationContext）、`noteThemeApplied(activity)`（更新快照，避免 `BaseActivity.onResume → syncTheme` 再次 recreate）及更新缓存读写；`syncTheme` 优先 `refreshInPlace`；`RssColors.isNight` 跟随系统时改读 `RssPrefs.systemNight()`，避免 Activity 旧 Resources 的陈旧配置。
    - `RssSettingsActivity`：`onCreate` → `showPage(0)`；点击主题时仅当 `isNight` 实际变化才原地重建，否则只刷新选项样式；原 AI / 翻译提示词的 `rememberScrollAndRecreate` 统一改为原地重建并保留滚动位置。
    - 标题栏、返回键、Tab 指示条、列表行背景、设置页根背景等主题资源改用 `themedContext` / `RssTheme.drawable` 解析，避免沿用旧 Configuration 的 drawable。
  - **状态栏图标随主题同步修复**（`RssSystemBars.updateLightStatusBar`）：Android 11+ 在调用 `WindowInsetsController.setSystemBarsAppearance` 的同时同步 decor 的 `SYSTEM_UI_FLAG_LIGHT_STATUS_BAR / LIGHT_NAVIGATION_BAR`，修复深色模式状态栏图标仍为深色（深底深字）的问题（该问题在 v5.6.26 夜间截图中已存在）。
  - **关于卡片新增新版本更新提示（`RssUpdate` + `RssFetcher.fetchJson`）**
    - `RssFetcher.fetchJson(url)`：以 `Accept: application/json` 请求 GitHub API（`application/vnd.api+json` 返回 415）。
    - `RssUpdate.check`：请求 `https://api.github.com/repos/BBBBQAQ/smartisan-reader-rss/releases/latest`，解析 `tag_name` / `html_url`，与 `CURRENT_VERSION = "5.6.27"` 按数值分段比较（`compareVersions`，如 `v5.10.0 > v5.9.9`）；成功写入 `RssPrefs` 缓存（6 小时内直接用缓存不联网），失败 60 秒冷却并回退旧缓存。
    - 关于卡片版本行下方新增提示 TextView（`accentText` 蓝色、居中）：有新版本显示「发现新版本 vX.Y.Z · 点击查看」，点击以 `ACTION_VIEW` 打开对应 Release 页；无更新、请求失败或当前已是最新时隐藏。
    - 版本号四处同步为 **3056 / 5.6.27**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` `aboutVersion.setText("版本 5.6.27")`、`eval/Compare.java` 全部 8 处标签含 `v4.7 → v5.6.27`）。
- 验证：
  - Unit50：更新旧版本断言为 5.6.27 / 3056，新增 `testV5627()`（设置页原地重建、`RssScrollView`、`RssTheme`、`RssAdapter` night 重建、`RssTabStrip` themedContext、`RssPrefs.themedContext / noteThemeApplied / setUpdateInfo`、`RssUpdate` 常量与 `isNewer / compareVersions` 边界（当前版本不提示、`v5.6.28` 提示、`v5.10.0 > v5.9.9`、`v5.6.27-beta` 视为 5.6.27）、`RssSystemBars` 同步 decor 标志、四处版本号），**RESULT pass=798 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件（gcores / sspai / engadget）与上版字节一致；报告前 74 行规范化版本号后 diff=0；`eval/report.md` 头部替换为 v5.6.27 输出并追加本节（共 1235 行）。
  - 模拟器实测（emulator-5554，1080×2160，Android 11；截图 `shots/v527/`，录屏 `theme_switch_dark_light_dark.mp4`）：
    - **切换无抖动**：设置页滚动 150px 后录屏切换 深色→浅色→深色（19 帧），平均亮度 46.2 → 235.6（单帧直达）→ 45.6（单帧直达），无黑帧 / 白帧过渡；切换后帧与切换前截图垂直对齐 dy=0（滚动位置保持）；动画结束后帧间差 ≤ 1.0。
    - **返回首页无旧主题闪入**：深色首页 → 设置 → 返回首页录屏 39 帧，全程亮度 29–30（深色），仅页面滑动过渡，无浅色帧、无二次 recreate。
    - **列表主题刷新**：订阅少数派 10 篇后，首页列表在深色 / 浅色下背景、标题、摘要、来源行、未读点随主题切换正确重建。
    - **状态栏图标**：深色（首页 / 设置页）状态栏像素最大亮度 255（白色图标），浅色为深色图标（最小 102），切换即时生效。
    - **更新提示**：真实请求 GitHub latest（当时 v5.6.26）→ 缓存 `update_latest_tag=v5.6.26`，关于卡不显示提示；注入缓存 `v5.99.0`（新鲜时间）→ 关于卡在「版本 5.6.27」下方显示「发现新版本 v5.99.0 · 点击查看」，点击后 `START VIEW https://github.com/BBBBQAQ/smartisan-reader-rss/releases/tag/v5.99.0` 打开浏览器；浅色 / 深色均正常。发布 v5.6.27 后最新版本等于当前版本，`isNewer` 为 false，提示自动隐藏。
    - 日志 `adb logcat -d | grep -cE "FATAL EXCEPTION|too large"` = 0。
- 构建产物：`build/rss_signed_v5627.apk` = `../锤子阅读-RSS版.apk`（19,902,145 字节，`versionCode 3056 / versionName 5.6.27`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `4422158c3d6e8ab536a4bc696df1f77fd25d08b3`）。

---

## 五十三、v5.6.29 设置页与订阅管理页顶栏阴影改为叠加层，消除下方纯色覆盖带（2026-12-20）

- 背景：用户反馈设置页顶栏下方阴影的底层出现纯色覆盖，随后反馈订阅管理页也存在同样问题。修复先在本地以 5.6.28 存档（未上传），最终交付统一升为 **5.6.29 / 3058**。
- 根因：两页均 inflate `titlebar.xml`，其中高 15dp 的 `title_bar_shadow` 占位留在 `titleRoot` 内部，而下方滚动容器通过 `BELOW titleRoot` 从该占位底部开始，导致阴影 15dp 区域的底层实际是根布局纯色背景，滚动内容在阴影底部被硬裁断。
- 改动（仅 `RssSettingsActivity.java`、`RssManageActivity.java`）：
  - **设置页**：从 `titleRoot` 移除 `title_bar_shadow` 占位并设 `setClipChildren(false)`；新增 `topShadow`（`RssTheme.drawable(title_bar_shadow)`，随主题解析）与 `topDivider`（`divider_bg`，高 `bar_divider_height`）作为叠加层，`BELOW titleRoot` 放在滚动内容之上；`RssScrollView` 保持 `clipToPadding=false`，`paddingTop` 设为 `title_bar_shadow_height`（insets 回调同步），初始位置与修复前一致，滚动时卡片 / 分段控件从半透明阴影下穿过。
  - **订阅管理页**：采用相同处理——移除 `titleRoot` 内 `title_bar_shadow` 占位并 `setClipChildren(false)`；`ListView` 保持 `clipToPadding=false`，`paddingTop` 设为 `title_bar_shadow_height`（insets 回调同步保持）；在列表内容之后添加 `topShadow` / `topDivider` 叠加层（`BELOW titleRoot`，置于列表之上、不可点击/聚焦），滚动时订阅行从阴影下穿过。
- 版本号：从已发布的 v5.6.27 / 3056 升至 **v5.6.29 / 3058**（3057 / 5.6.28 为未上传的本地中间包）；`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`（版本 5.6.29）、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java` 全部同步。
- 验证：
  - Unit50：新增 `testV5628()`（设置页与订阅管理页的占位移除、阴影与发丝线叠加层、顶部 padding 与 insets 同步）与 `testV5629()`（四处版本 3058 / 5.6.29、`CURRENT_VERSION`、`isNewer` 边界：最新为 v5.6.29 时提示隐藏、v5.6.30 才提示），**RESULT pass=822 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版字节一致；报告前 74 行规范化版本号后 diff=0；`eval/report.md` 头部替换为 v5.6.29 输出并追加本节（共 1254 行）。
  - 模拟器实测（emulator-5554，1080×2160，Android 11；截图 `work/shots/v5628/` 与 `work/shots/v5629/`）：
    - 设置页：静止顶部逐像素一致；滚动时卡片 / 分段控件从阴影下穿过且可见；深浅主题阴影正确切换，切换前后滚动位置一致。
    - 订阅管理页：标题栏 bounds 收缩为 `[66,198]`，ListView 从 y=198 起、顶部 padding 41px，首行仍位于 y=239 与修复前一致；注入 15 条测试订阅并展开分组后滚动，行文字从半透明阴影下穿过（深色 / 浅色均为渐变阴影，无纯色带）；触摸阴影区域仍可拖动列表；测试后已恢复原 1 条订阅数据。
    - 关于卡片显示「版本 5.6.29」；`logcat FATAL EXCEPTION / too large` = 0。
- 构建产物：`build/rss_signed_v5629.apk` = `../锤子阅读-RSS版.apk`（19,902,145 字节，`versionCode 3058 / versionName 5.6.29`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `d824316f2e1ec385238ffaf5c7de7c781ffe4e20`）。已同步 GitHub 并发布 Release v5.6.29。
---

## 五十四、v5.6.30 文章页顶部下滑读上一篇 / 尾部上滑读下一篇（随页平滚 + 克制动效，本地构建未上传）（2026-12-20）

- 背景：文章页需要「文章顶部下滑」阅读上一篇、「文章尾部上滑」阅读下一篇；上/下一篇按进入文章时所在分类标签判定；新内容随页面平滚进入，手势与载入动画要流畅、有质感，并符合锤子克制、精确、无回弹的审美。按用户要求先本地处理，不提交、不推送 GitHub。
- 改动：
  - **列表作用域传入**：`RssFragment` 打开文章时传入 `currentCategory`、`keyword`、`unreadOnly`（`RssArticleActivity.open(ctx, it, category, keyword, unreadOnly)`，并保留原 `open(ctx, it)` 默认全部）；`RssArticleActivity` 读取 `EXTRA_SCOPE_CATEGORY / EXTRA_SCOPE_KEYWORD / EXTRA_SCOPE_UNREAD`。
  - **同标签前后篇判定**：`RssStore.getAdjacentArticle(currentId, currentPubTime, category, keyword, unreadOnly, newer)` 在 `getArticles` 相同的过滤与 `pub_time DESC, id DESC` 排序下，用 `(pub_time, id)` 行值比较取相邻一条（上一篇 `ASC` 最近、下一篇 `DESC` 最近）；「只看未读」时以 `(read=0 OR id=当前文章)` 保留当前文章在序列中的位置，切换后已读的旧文章自然从相邻候选中排除；搜索关键词同样生效。`load()` 在工作线程中随文章一起解析前后篇并传入 `buildAndShow`，不阻塞首屏。
  - **边缘手势与平滚**：新增 `PagerStage`（FrameLayout）与 `ScrollBridge`（页面脚本上报 `scrollY/maxScroll`，含 `scroll/resize/load/ResizeObserver` 与翻译注入后刷新）。WebView 正常滚动到顶/底后，手指继续下拉/上滑超过 8dp 即由 stage 接管：新页面以 1:1 跟手从上方（上一篇）/下方（下一篇）平滚进入，当前页同步移出，边界精确衔接；中途取消或距离不足按 `RssArticleNav.settleDuration`（170–320ms，`easeOut` / `PathInterpolator(0.22,1,0.36,1)`，无过冲回弹）柔和归位；达到 22% 页高或轻扫速度 >650px/s（且位移 ≥6%）提交切换。
  - **锤子风格细节**：首/末篇边缘使用阻尼 `rubberBand`（上限 min(12% 页高, 72dp)），配一枚细描边浅底小胶囊提示「已经是第一篇 / 已经是最后一篇」，随拖拽淡入、松手淡出，不用突兀 Toast；两页接缝处叠加 10dp 渐变柔和投影（日间 `#1c000000`、夜间 `#48000000`，上一篇落向下方 / 下一篇浮向上方）；预览页加载态沿用页面底色 + 应用既有大号加载菊花，就绪后 180ms 淡出，避免白屏与跳变。
  - **无闪烁切换与状态隔离**：`ensureIncomingPage()` 懒创建唯一预览 WebView（禁用 JS，图片拦截按目标文章自己的 Referer：`interceptFor(RssItem, ...)`）；提交后主页面在预览下方重载，待新页 `onPageCommitVisible/onPageFinished` 首次绘制再一帧内撤下预览（1.8s watchdog 兜底），保证无缝；`buildPreviewHtml` 与主页面共用 `buildHtmlWith` 模板。切换时 `resetAiForArticle` 让 AI 卡片回到新文章缓存摘要或空态；新增 `aiGen` / `trGen` 代数保护，丢弃上一篇迟到的 AI 总结与翻译回调；`onResume` 字体/主题变化时同步重建预览。
  - **纯规则类**：新增 `RssArticleNav.java`（`rubberBand`、`shouldCommit`、`settleDuration`、`previewDirection`、`progress`，无 Android 依赖可单测）。
  - 版本号同步为 **3059 / 5.6.30**：`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` 关于卡片「版本 5.6.30」、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java` 全部标签。
- 验证：
  - Unit50：新增 `testV5630()`（阻尼/提交/时长/预览方向边界 + 作用域 SQL、手势、桥接、预览与状态隔离源码断言 + 版本四处与更新提示边界），**RESULT pass=861 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版字节一致；报告前 74 行替换为 v5.6.30 输出，规范化版本号后 diff=0；`eval/report.md` 更新为本节（共 1276 行）。
  - 模拟器实测（emulator-5554，1080×2160，Android 11；确定性测试数据：2 订阅源「综合测试源」未分类 6 篇 +「Tech 测试源」Tech 6 篇，共 12 篇；截图 `work/shots/v5630/`）：
    - **分类作用域**：Tech 标签打开第 3 篇，顶部下拉得到 Tech 第 2 篇（不串到综合）；连续下拉/上滑可在 Tech 第 1–6 篇内前后走通；「全部」标签按 T1,Z1,T2,Z2… 交替，综合第 3 篇下拉为 Tech 第 3 篇、 Tech 第 3 篇底部上滑为综合第 3 篇、Tech 第 2 篇下拉为综合第 1 篇、综合第 1 篇上滑为 Tech 第 2 篇；「未分类」标签 综合第 2 篇下拉为综合第 1 篇。
    - **只看未读**：开启「未读」后列表为综合 4/5/6；打开 5 下拉到 4，4 底部上滑直接到 6（跳过已读的 5）；返回首页显示「没有未读文章」，且筛选状态保持。
    - **手势与动画**：抓拍拖拽中帧可见上一篇从顶、下一篇从底随手指 1:1 平滚，接缝阴影柔和；小幅拖动取消后截图与拖拽前逐像素一致；首篇下拉/末篇上滑显示阻尼边缘与提示胶囊（浅色 / 深色均正常），松手回弹回原位置（与拖拽前截图一致）；深色模式下预览页底色、文字、阴影与卡片一致。
    - **稳定性**：连续快速滑动跨越 4+ 篇文章、深浅主题切换后继续翻页均正常；`logcat FATAL EXCEPTION / too large` = 0；已恢复浅色主题。
- 构建产物：`build/rss_signed_v5630.apk` = `../锤子阅读-RSS版.apk`（19,910,337 字节，`versionCode 3059 / versionName 5.6.30`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `db511dff28a9efd55de8d3a80b72e703713587df`）。按用户要求未提交、未推送 GitHub（本地仓库与 Release 仍停在 v5.6.29）。

---

## 五十五、v5.6.31 文章切换卡顿优化（双页角色互换，零重载交接）＋「进入上/下一篇」载入缓冲带（本地构建，未上传）（2026-12-20）

- 反馈：v5.6.30 切入下一篇时内容出现卡顿；切换上/下篇缺少载入缓冲带与「进入上/下一篇」标识，交互质感需要提升。按要求继续本地处理，不提交、不推送 GitHub。
- 卡顿根因：v5.6.30 在松手提交后先让主 WebView 重新 `loadDataWithBaseURL` 渲染同一篇文章（后台再跑一次 Jsoup 整理 / 翻译标记 / HTML 拼装，界面线程重新解析文档），待 `onPageCommitVisible` 才撤下预览页；随后立即撤下预览并启动下一篇预览加载（界面线程 `loadDataWithBaseURL` 大文档 + 图片请求），与揭示帧/新页绘制撞在一起，造成可见卡顿与重排闪烁。
- 改动：
  - **双页对称架构（`PagePane` / `createPagePane` / `configurePageWebView` / `loadPageInto`）**：主页面与隐藏暂存页改为两个完全相同的页面容器（各自独立 WebView + 页面底色加载菊花遮罩），暂存页同样启用 JS、注册带 owner 的 `ScrollBridge`（只接受当前活跃 WebView 的上报）、同款 `WebViewClient`（图片拦截按该页绑定文章的 Referer：`interceptFor(article, ...)`；回调按 `wv == webView` / `wv == incomingWeb` 动态分流角色，因此角色互换后无需重绑）。
  - **提交即角色互换（`promoteNow`，零重载）**：`prepareIncoming` 在后台线程一次性完成相邻文章的全部渲染与作用域邻居解析（`renderArticle` 生成完整 `Rendered`：HTML、段落、翻译缓存签名、AI 缓存、前后篇、布局方案）；松手提交时不再 `load(target.id)`、不再二次拼装或重载文档，只交换 `webContainer/webView/progress` 与 `incomingPage/incomingWeb/incomingLoading` 引用并 `adoptRendered(r, true)` 接管文章状态、翻译缓存与 AI 卡片，同时把旧活跃页转为下一轮暂存页。新文章在滚动进入前已由暂存页完整绘制，提交后同帧接管，无白屏、无重排。
  - **慢页兜底**：若提交时暂存页尚未绘制完成，进入 `promotePending` 等待（`onStagingPainted` 首绘同帧 `promoteNow`；2.5s 看门狗与构建失败路径走 `fallbackPromote` 回退到普通 `load()` 并复位位移），期间缓冲带持续显示。
  - **帧预算让路（去抖动）**：`ScrollBridge` 上报滚轮/滚动后经 150ms 去抖再决定暂存方向（`schedulePreviewRefresh`），主页面首绘 320ms 后、晋级后 480ms 后才启动下一轮暂存；不再在揭示帧同步触发预览构建。翻译/AI 回调隔离（`aiGen`/`trGen`、`owner` 校验）保持；字体/主题变化（`applyReload`）先 `invalidateStaging()` 失效旧预览再延迟重建；`applyInPlaceUpgrade` 沿用全文升级逻辑。
  - **载入缓冲带（`buildLoadBand` / `BufferDots`）**：`stage` 顶部（上一篇）/底部（下一篇，自动避让 AI 卡片与手势条）新增 42dp 平坦横带——页面底色、内侧 0.5dp 发丝分隔线、居中「进入上一篇 / 进入下一篇」12.5sp 次级文字、左侧三枚依次呼吸的圆点（自绘 `BufferDots`，无图片资源）与内侧 2dp 强调色进度细线；随拖动 `bandAlpha` 渐显（`RssArticleNav.bandAlpha`，64dp 行程缓入）、细线按 `bandFill` 填充至 22% 提交阈值；提交后保留至交接完成（`scheduleBandFade(420L)`）再 220ms 淡出，慢页加载时持续显示，取消（`hideBandQuick` 140ms）或回退即淡出；首末篇仍使用既有阻尼边缘 + 胶囊提示。
  - **纯规则与测试**：`RssArticleNav` 新增 `bandLabel`、`bandAlpha`、`bandFill`；Unit50 更新 v5.6.30 断言并新增 `testV5631()`（缓冲带标签/透明度/填充边界 + 双页对称、晋级换页不重载/不重拼 HTML、暂存邻居解析、promotePending 看门狗与兜底、桥接 owner 校验、去抖时序、加载器局部捕获、版本四处与更新提示边界）。
  - 版本号同步为 **3060 / 5.6.31**：`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` 关于卡片「版本 5.6.31」、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java` 全部标签。
- 验证：
  - Unit50：**RESULT pass=894 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版字节一致；报告前 75 行替换为 v5.6.31 输出（规范化版本号后逐行一致，仅新增对比输出行）；`eval/report.md` 更新为本节（共 1300 行）。
  - 模拟器实测（emulator-5554，1080×2160，Android 11，确定性 12 篇测试数据；截图 `work/shots/v5631/`）：
    - **缓冲带**：顶部下拉显示「进入上一篇」+ 三枚呼吸圆点 + 发丝进度线（`prev_band_mid`、`band_prev_closeup`），底部上滑显示「进入下一篇」（`next_band_mid`、`next_band_mid2`）；深色主题下底色、分隔线、圆点与强调线均正常（`dark_prev_band_mid`、`dark_prev_end`）；小幅拖动取消后缓冲带淡出且页面与取消前逐像素一致；首篇顶部下拉仍为阻尼 + 「已经是第一篇」胶囊（`edge_first_hint`）。
    - **交接**：提交后新文章标题/正文/页脚在同一帧完整呈现、无加载遮罩闪现、无白屏或内容跳动；晋级后的页面可正常滚动、触发新一轮暂存与再次前后切换（在晋级页上返回顶部下拉回到原文章、继续上下篇走通）。
    - **分类作用域**：Tech 标签内 Tech 第 3 篇下拉为 Tech 第 2 篇，继续下拉到 Tech 第 1 篇触发首篇提示；「全部」标签按 T1,Z1,T2,Z2… 交替连续前后切换正常。
    - **稳定性**：连续快速滑动跨越 4+ 篇、深/浅主题切换后继续翻页均正常；`logcat FATAL EXCEPTION` = 0；已恢复浅色主题与关闭态。
- 构建产物：`build/rss_signed_v5631.apk` = `../锤子阅读-RSS版.apk`（19,914,433 字节，`versionCode 3060 / versionName 5.6.31`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `380914ccfd7aac17e30fd932a686101335063d72`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.29）。

---

## 五十六、v5.6.32 文章切换过渡标识统一为顶部胶囊（移除缓冲栏与衔接阴影）（本地构建，未上传）（2026-12-20）

- 反馈：v5.6.31 的切换效果过于花哨——不需要专门加一栏（缓冲带），也不需要两页衔接处的阴影；统一改用页面顶部「已经是第一篇」那种胶囊样式作为上/下篇过渡标识即可。按要求继续本地处理，不提交、不推送 GitHub。
- 改动（`RssArticleActivity.java`、`RssArticleNav.java`）：
  - **移除载入缓冲带**：删除 42dp 横带（`loadBand` / `buildLoadBand` / `positionBand` / `setBandProgress` / `showBand` / `hideBandNow` / `hideBandQuick` / `scheduleBandFade` / `BufferDots` 自绘圆点 / 进度细线与分隔线）及 `RssArticleNav.bandLabel`、`bandAlpha`、`bandFill`。
  - **移除衔接阴影**：删除 `seamShadow` 叠加层与 `seamGradient`（日夜两套 10dp 渐变）、`updateSeamShadow`，两页交界处不再有任何投影或描边装饰，纯页面平滚衔接。
  - **统一顶部胶囊提示（`navHint` / `buildNavHint`）**：复用原「已经是第一篇 / 已经是最后一篇」的胶囊样式（`hintBg()`：`panelBg` 圆角 16dp + 0.5dp `divider` 描边；12.5sp `meta` 文字；内边距 12×6dp），固定居中于页面顶部 `topMargin 30dp`。拖拽上/下篇时显示「进入上一篇 / 进入下一篇」（`RssArticleNav.hintLabel`），透明度随行程经 `hintAlpha(offset, 64dp)` 缓入；无相邻篇时同位置显示边缘提示。提交后胶囊保留至 `promoteNow` 再经 `scheduleNavHintFade(420L)` 淡出（慢页等待绘制期间持续显示，`fallbackPromote` 即淡出）；取消时 `hideNavHintQuick` 160ms 淡出。
  - 版本号同步为 **3061 / 5.6.32**：`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` 关于卡片「版本 5.6.32」、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java` 全部标签。
- 验证：
  - Unit50：`testV5631()` 重写为 `testV5632()`（胶囊标签/透明度边界 + 双页对称、零重载晋级、暂存去抖等回归 + 缓冲带与阴影彻底移除、单胶囊样式与拖动/提交/取消接线 + 版本四处与更新提示边界）；`testV5630()` 的接缝断言更新为无 `seamShadow`/`seamGradient`，**RESULT pass=893 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版字节一致；报告前 74 行替换为 v5.6.32 输出，规范化版本号后一致。
  - 模拟器实测（emulator-5554，1080×2160，Android 11，确定性 12 篇测试数据；截图 `work/shots/v5632/`）：
    - 顶部下拉预览：标题居中显示「进入上一篇」胶囊，两页之间无阴影，随手指平滚（`prev_capsule_mid.png`）；松手提交后胶囊保留至交接完成（`prev_capsule_handoff.png`），随后淡出、新文章完整呈现（`prev_committed.png`）。
    - 底部上滑预览：顶部显示「进入下一篇」胶囊（`next_capsule_mid.png`）；小幅拖动松手取消后胶囊淡出、页面与拖拽前一致（`cancel_after.png`）。
    - 首篇顶部下拉：阻尼边缘 + 「已经是第一篇」胶囊，与参考截图样式一致（`edge_first_capsule.png`）；连续滑动跨越 4+ 篇正常。
    - 稳定性：`logcat FATAL EXCEPTION / too large` = 0。
- 构建产物：`build/rss_signed_v5632.apk` = `../锤子阅读-RSS版.apk`（19,914,433 字节，`versionCode 3061 / versionName 5.6.32`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `1cb6083c0632c6d0ecd56a70759aaaf51dc54eb3`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.29）。

---

## 五十七、v5.6.33 切换胶囊改为附着接缝随新内容展开/收起（不再固定漂浮）（本地构建，未上传）（2026-12-20）

- 反馈：v5.6.32 的胶囊固定在页面顶部漂浮，不像属于内容；应与「已经是第一篇」胶囊观感一致，在切换处随新内容展开 / 收起。按要求继续本地处理，不提交、不推送 GitHub。
- 改动（`RssArticleActivity.java`）：
  - **胶囊附着接缝**：新增 `positionNavHint(gravity)`，预览拖拽期间胶囊不再停在屏幕顶部 30dp，而是钉在两页接缝处并随拖拽平移，由 `PagerStage` 边界自然裁切：
    - 下拉上一篇：接缝 = 当前页顶边（上一篇底边进入处），胶囊置于接缝下方 2dp（落在被推下页面的标题上边距内，不遮挡标题），`translationY = offset - dp(30) + dp(2)`。
    - 上滑下一篇：接缝 = 下一篇顶边进入处，胶囊置于接缝上方 12dp（两页交界、原标题页脚与下一篇标题之间），`translationY = H + offset - h - dp(42)`。
    - 拖拽过程中胶囊随接缝滑入（透明度仍按 `RssArticleNav.hintAlpha(offset, 64dp)` 缓入），提交时接缝移出舞台、胶囊随边缘收起（`onPagerCommitted` 立即 `hideNavHintNow()` 复位，不再停留淡出）；取消时随页面回弹滑回边缘并 `hideNavHintQuick()` 160ms 淡出。
  - **边缘提示保持原效果**：首篇 / 末篇的「已经是第一篇 / 已经是最后一篇」仍停在顶部 30dp / 底部 26dp（+手势条）原槽位，仅随拖拽淡入淡出（`translationY = 0`），与参考截图一致且不压标题。
  - **清理**：`onPagerCommitted` 移除上一版「提交后固定保留再淡出」逻辑；`promoteNow` 中的 `scheduleNavHintFade(420L)` 保留为慢页交接兜底（胶囊已因裁切不可见时为空操作）。
  - 版本号同步为 **3062 / 5.6.33**：`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` 关于卡片「版本 5.6.33」、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java` 全部标签。
- 验证：
  - Unit50：更新 v5.6.33 胶囊接缝附着 / 收起断言与版本边界，**RESULT pass=894 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版字节一致；报告前 74 行替换为 v5.6.33 输出，规范化版本号后一致。
  - 模拟器实测（emulator-5554，1080×2160，Android 11，确定性 12 篇测试数据；截图 `work/shots/v5633/`）：
    - 下拉上一篇：小幅拖动胶囊出现在接缝下方、紧贴标题上方留白处（`prev_seam_small.png`），大幅拖动随接缝下移（`prev_seam_big.png`），不压标题；松手取消后页面复原、胶囊随边缘收起（`prev_cancel_after.png`）。
    - 上滑下一篇：拖动中胶囊位于旧页页脚与下一篇标题之间的接缝上方，随新页内容上移展开（`next_seam_mid.png`）；提交后新页完整呈现、胶囊随接缝移出舞台收起，无固定漂浮残影。
    - 首篇顶部下拉：「已经是第一篇」胶囊仍位于顶部原槽位、标题上方留白，与参考截图一致（`edge_first_capsule.png`）；末篇上滑「已经是最后一篇」位于 AI 卡片上方原槽位。
    - 稳定性：`logcat FATAL EXCEPTION / too large` = 0。
- 构建产物：`build/rss_signed_v5633.apk` = `../锤子阅读-RSS版.apk`（19,914,433 字节，`versionCode 3062 / versionName 5.6.33`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `49f6274c92aa8c8efe5ae27a862d8a8db4222633`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.29）。

---

## 五十八、v5.6.34 切换胶囊收进页眉留白，不再覆盖正文/标题（本地构建，未上传）（2026-12-20）

- 反馈：v5.6.33 的胶囊在拖动时压在文章内容上（如「进入下一篇」压住当前页底部页脚来源行、或贴住新页标题），需要去掉覆盖。按要求继续本地处理，不提交、不推送 GitHub。
- 改动（`RssArticleActivity.java`）：
  - **胶囊改放接缝下方 4dp、页眉留白内**：预览拖拽时 `seamY = (PREV ? offset : H + offset)`，`navHint.setTranslationY(seamY - dp(30) + dp(4))`。胶囊始终落在接缝下方那一页的顶部留白（页面 `padding-top:28px` + 标题 `margin-top`，约 37dp 空白，胶囊高约 27dp）内：
    - 上滑下一篇：胶囊贴在下一篇顶边下方 4dp，随新页从底部进入，位于新页标题上方，绝不压当前页页脚与下一篇标题。
    - 下拉上一篇：胶囊贴在接缝（当前页顶边）下方 4dp，随当前页被推下而在其页眉留白中展开，位于当前页标题上方，不覆盖标题。
    - 胶囊仍随 `PagerStage` 边界裁切：取消时随回弹滑回边缘并 160ms 快速淡出；提交时落定新页后在页眉留白内 `hideNavHintQuick()` 溶出（`onPagerCommitted` 由 `hideNavHintNow` 改为 `hideNavHintQuick`）。
  - 首篇 / 末篇边缘提示（「已经是第一篇 / 已经是最后一篇」）保持原槽位与原地淡入淡出不变。
  - 版本号沿用本版本 **3063 / 5.6.34**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`「版本 5.6.34」、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
- 验证：
  - Unit50：胶囊定位断言更新为 `seamY` + `seamY - dp(30) + dp(4)`，并断言不再使用 `offset - dp(30)` / `H + offset - h` 旧公式；`RESULT pass=894 fail=0`。
  - Compare：`v50/*.jsonl` 与上版字节一致；报告前 74 行替换为 v5.6.34 输出。
  - 模拟器实测（emulator-5554，浅色，12 篇确定性数据；截图 `work/shots/v5634/`）：
    - 上滑下一篇（`next_capsule_mid.png`、`next_capsule_more.png`）：胶囊「进入下一篇」位于下一篇标题上方的页眉留白内、紧贴接缝下方，随新页上移；无覆盖页脚/标题；提交后新文章完整呈现且胶囊消失（`next_committed.png`）。
    - 下拉上一篇（`prev_capsule_small.png`、`prev_capsule_big.png`）：胶囊「进入上一篇」位于当前页标题上方留白，随页下移；提交后落在 Tech 第3篇且胶囊消失（`prev_committed.png`）。
    - 稳定性：`logcat FATAL EXCEPTION / too large` = 0。
- 构建产物：`build/rss_signed_v5634.apk` = `../锤子阅读-RSS版.apk`（19,914,433 字节，`versionCode 3063 / versionName 5.6.34`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `8838c766d7f63115534b16a56aeda2194d218266`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.29）。

---

## 五十九、v5.6.35 切换胶囊在两篇内容间垂直居中（本地构建，未上传）（2026-12-20）

- 反馈：v5.6.34 胶囊贴在接缝下方 4dp、偏靠新标题，页脚与新标题之间的留白上下不均；希望胶囊在「上一篇内容末尾（页脚行）」与「下一篇内容开头（标题）」之间垂直居中。
- 改动（`RssArticleActivity.java`，`applyPagerOffset`）：
  - 依据两页固定留白计算空隙中心：上方页面 `.footer` 底部内边距约 32dp（页脚文字墨迹底到页底），下方页面 `.rss-wrapper` 顶部 `padding-top:28px` + 标题 `margin-top:4px` 约 37dp（页顶到标题墨迹顶），间隙中点约在接缝下方 2dp。
  - 胶囊按实测高度居中：`int h = navHint.getHeight() > 0 ? navHint.getHeight() : dp(30);` `navHint.setTranslationY(seamY + dp(2) - h / 2f - dp(30))`（布局顶距 30dp，屏幕中心 = `seamY + 2dp`）；胶囊跨在不可见的接缝两侧，两页底色一致，上下均为空白页眉/页脚留白，不压文字。
  - PREV / NEXT 方向共用同一公式（接缝上方恒为上一页页脚留白、下方恒为下一页标题留白），上滑从底部随新页进入，下拉随当前页下移；取消随回弹滑回边缘，提交在留白内溶出（`hideNavHintQuick` 不变）。首篇 / 末篇边缘提示槽位不变。
  - 版本号同步为 **3064 / 5.6.35**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
- 验证：
  - Unit50：胶囊定位断言更新为 `seamY + dp(2) - h / 2f - dp(30)` 与实测高度回退，并断言不再使用旧公式；**RESULT pass=892 fail=0**。
  - Compare：`v50/*.jsonl` 与上版字节一致；报告前 74 行替换为 v5.6.35 输出。
  - 模拟器实测（emulator-5554，浅色，12 篇确定性数据；截图 `work/shots/v5635/`）：
    - 上滑下一篇（`next_capsule_centered.png`、`next_capsule_centered_more.png`）：「进入下一篇」位于旧页页脚行与新页标题之间正中央；逐像素测量：页脚墨迹底 1508px、标题墨迹顶 1691px（间隙中心 1599.5px），胶囊 1570–1626px（中心 1598px），偏差约 0.5dp；提交后新页完整呈现且胶囊消失（`next_committed.png`）。
    - 下拉上一篇（`prev_capsule_centered.png`）：「进入上一篇」位于上一篇正文末行与当前标题之间居中；取消/提交均正常。
    - 稳定性：`logcat FATAL EXCEPTION / too large` = 0。
- 构建产物：`build/rss_signed_v5635.apk` = `../锤子阅读-RSS版.apk`（19,914,433 字节，`versionCode 3064 / versionName 5.6.35`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `022931b514303b3d210a7c0e074111eb564f1434`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.29）。


---

## 六十、v5.6.36 「进入上一篇」预览钉到上一篇文末：胶囊真正落在两篇之间的留白（本地构建，未上传）（2026-12-20）

- 反馈：「进入上一篇」有时仍会遮盖正文（附图中胶囊正压在被截断的正文行上），效果不稳定，要求彻底检查优化。
- 根因定位：
  - 暂存预览页（`incomingWeb`）从未滚动：`DIR_NEXT` 时它从底部进入、显示页顶恰好正确；`DIR_PREV` 时它在上方，接缝处露出的其实是**文章首屏靠下的一截，正文被页底硬切**，接缝上方根本没有留白（首屏末尾恰好是空白时才看着正常，所以「有时不对」）。
  - 上一版按「上方有约 32–36dp 页脚留白、下方约 37dp 页眉留白」计算居中，NEXT 方向（当前页已滚到底、页脚在接缝上方）成立；PREV 方向假设不成立，胶囊便压在被截断的正文上。提交后新页直接停在文章开头，也与拖动中看到的内容不一致。
- 改动（`RssArticleActivity.java`）：
  - **PREV 暂存页钉底**：新增 `PIN_BOTTOM_SCRIPT` 与 `withBottomPin(html)`，只在 `DIR_PREV` 的暂存页 HTML 的 `</body>` 前注入脚本：加载即 `window.scrollTo(0, scrollHeight)`；监听 `load`（捕获，覆盖懒加载图片）、`resize`、`scroll` 与 `ResizeObserver(documentElement)`，页面撑高后自动重新钉底；`window.__rssPinBottomStop()` 可关闭。`prepareIncoming` 以 `dir == DIR_PREV ? withBottomPin(out.html) : out.html` 载入暂存页；同一暂存文章被复用为 PREV 且已就绪时再次调用 `__rssPinBottom()`。
  - **显示前再钉一次**：`onStagingPainted` 在 `markIncomingReady()` / `promoteNow()` 之前对 PREV 暂存页调用 `__rssPinBottom()`；新增 `evalJs(WebView, js)` 重载供暂存页使用。
  - **晋升即释放**：`promoteNow` 换页后在 `adoptRendered(r, true)` 之前对新的活跃页调用 `__rssPinBottomStop()`（保证滚动重报读到的是底部位置，且用户可向上正常滚动）；`fallbackPromote` 同样对 `incomingWeb` 释放。
  - **无页脚文章同样收尾留白**：`buildHtmlWith` 在 `it.link` 为空时追加 `<style id="rss-tail">.rss-wrapper{padding-bottom:36px !important;}</style>`，与有页脚时的底部留白一致，保证任何文章末尾都有空白承托接缝。
  - **居中校准**：`showNavHint` 内对胶囊 `measure`（优先 `getHeight()`，其次 `getMeasuredHeight()`，再回退 `dp(30)`）；位置公式改为 `navHint.setTranslationY(seamY + dp(1) - h / 2f - dp(30))`（接缝下方 1dp 为中心）。
  - 版本号五处同步为 **3065 / 5.6.36**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
  - 行为说明：PREV 变为真正的连续无缝流转——拖动时上一篇末尾（末段正文、页脚「来源 / 查看原文」、36dp 底部留白）从接缝上方向上展开；提交后落在上一篇末尾，继续向上滑读上一篇正文（到顶后可再下拉进入更早一篇），在末尾上滑回到下一篇开头。
- 验证：
  - Unit50：新增 `testV5636()`（钉底脚本/仅 PREV 注入/首绘前再钉/晋升前释放顺序/复用再钉/`evalJs` 重载/居中公式与实测高度/无页脚样式/版本四处与更新提示边界），并更新胶囊定位断言；**RESULT pass=911 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版字节一致；报告前 74 行替换为 v5.6.36 输出。
  - 模拟器实测（emulator-5554，1080×2160，Android 11，12 篇确定性数据；截图 `work/shots/v5636/`）：
    - 下拉预览（`02_prev_mid.png`、`03_prev_more.png`）：接缝上方为上一篇第 30 段末行 + 页脚「综合测试源 / 查看原文」+ 底部留白，下方为当前篇标题；胶囊「进入上一篇」逐像素测量上下间隙各 67px、中心偏差 0px（胶囊 78px 高，居中）。
    - 提交（`04_prev_landed.png`、`13_prev_fast_landed.png`）：落到上一篇（综合第 2 篇·第 2 条）末尾，页脚完整；文章刚打开即快速下拉（暂存未就绪的 `promotePending` 路径）同样正确钉底并落地。
    - 上滑下一篇（`05_next_small.png`、`07_next_early.png`、`08_next_landed.png`）：胶囊「进入下一篇」位于页脚与下一篇标题之间，实测上下间隙各 67px、偏差 0px；提交后落在 Tech 第 3 篇开头。
    - 取消（`06_next_cancel_after.png` 与 `04_prev_landed.png` 逐字节一致）；首篇边缘提示（`10_edge_first.png`「已经是第一篇」原槽位）与取消（`11_edge_after.png`）不变。
    - 稳定性：连续跨多篇切换正常；`logcat FATAL EXCEPTION / too large` = 0。
- 构建产物：`build/rss_signed_v5636.apk` = `../锤子阅读-RSS版.apk`（19,914,433 字节，`versionCode 3065 / versionName 5.6.36`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481…` 不变，sha1 `fd056520cddc446307ebe8fbdc8c7db4060ff17d`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.29）。


---

## 六十一、v5.6.37 胶囊随提交切换滚出：不再在页面切换后滞留淡出（本地构建，未上传）（2026-12-20）

- 反馈：进入上一篇 / 下一篇时，胶囊应随文章页面切换一同滚入消失，而不是切换完成后再突然消失，观感割裂。
- 复现与根因：把系统动画时长放大 10 倍逐帧截图（`work/shots/v5637/`），PREV 提交时接缝滑到舞台底边、NEXT 滑到顶边后，胶囊按 `seamY + 1dp` 定位仍有一半（约 39px）停在边缘；提交动画结束触发 `onPagerCommitted` 才 `hideNavHintQuick()` 原地 160ms 淡出（页面已经换好），形成「切换后再消失」；且此时 `applyPagerOffset` 的拖动/回弹公式没有让胶囊随切换行程继续出画。
- 改动（`RssArticleActivity.java`）：
  - `applyPagerOffset(float offset)` 改为调用 `applyPagerOffset(offset, 0f)`，新增重载 `applyPagerOffset(float offset, float exitP)`；`exitP` 为提交回弹的 0..1 进度，拖拽与取消传 0（居中定位完全不变）。
  - 胶囊位置新增出画推移：`exit = sign * (h / 2f + dp(2)) * Math.min(1f, exitP)`（PREV 向 +、NEXT 向 -，沿用实测高度 `h`），`translationY = seamY + dp(1) - h / 2f - dp(30) + exit`。`exitP = 1` 时胶囊中心越过舞台边缘 `h/2 + 2dp`，整个胶囊完全出画；位移随回弹进度平滑单调，与接缝 1:1 行程叠加，不压正文。
  - `animatePagerTo` 的 `onAnimationUpdate` 改为 `applyPagerOffset(value, commit ? a.getAnimatedFraction() : 0f)`，即只在提交回弹时携带出画进度（取消回弹不启用；从满幅拖拽直接松手时 `from == to` 也能凭 fraction 把胶囊推出）。
  - `onPagerCommitted` 的两次 `hideNavHintQuick()` 改为 `hideNavHintNow()`：动画结束时胶囊已被舞台裁切完全移出，页面交接后直接收起（无肉眼可见淡出），不再出现切换后的延迟消失。取消路径 `onPagerCancelled` 仍保留 `hideNavHintQuick()`（alpha 已由 `hintAlpha(offset)` 在回弹到 0 时归零）。
  - 版本号五处同步为 **3066 / 5.6.37**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
- 验证：
  - Unit50：更新旧胶囊公式/提交隐藏断言；新增 `testV5637()`（重载与入口、commit 才传 `getAnimatedFraction()`、推移公式与符号、几何边界：`exitP=1` 时 PREV 顶边 > 舞台底、NEXT 底边 < 0，`exitP=0` 时居中不变、提交处 `hideNavHintNow()` 且无 `hideNavHintQuick()`、取消仍快速淡出、版本四处与更新边界）；并把自比较正例升级到 `v5.6.38`。**RESULT pass=928 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版字节一致；报告前 74 行替换为 v5.6.37 输出，`eval/report.md` 共 1412 行。
  - 模拟器实测（emulator-5554，1080×2160，Android 11；10 倍动画时长逐帧 + 1x 实时）：
    - 修复前对照（`00_before_v5636_half_capsule_edge_1x10.png`）：PREV 提交末帧胶囊残留在舞台底边约 30px 高（半颗），切换后原地淡出。
    - 修复后 PREV（`01_prev_drag_1x10.png` → `02_prev_exit_edge_1x10.png` → `03_prev_gone_1x10.png` → `04_prev_landed_1x10.png`）：胶囊随接缝下滑，在舞台底边逐步裁切；逐帧统计舞台内胶囊底/顶边距与背景像素：额外胶囊像素 78 → 74 → 49 → 37 → **0**（settle 第 5 帧起完全为 0，AI 栏基线 186 行不变），动画结束前已完全滚出，落地无残影。
    - 修复后 NEXT（`05_next_drag_1x10.png`、`06_next_exit_edge_1x10.png`、`07_next_landed_1x10.png`）：胶囊随接缝上滑，`next_settle_4` 在顶边被裁切、`next_settle_5` 起额外胶囊像素为 0（完全滚出），落地后新页顶部无胶囊残留。
    - 1x 实时：`09_realtime_prev_drag`（居中无偏移）→ `10_realtime_prev_landed` 落在上一篇文末；`11_realtime_next_drag` → `12_realtime_next_landed` 落在下一篇开头；`logcat FATAL EXCEPTION / too large` = 0。
- 构建产物：`build/rss_signed_v5637.apk` = `../锤子阅读-RSS版.apk`（19,914,433 字节，`versionCode 3066 / versionName 5.6.37`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变，sha1 `d9527f9e00580220deedaf7f20ffabbcbc9156cc`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.29）。

---

## 六十二、v5.6.38 胶囊加上与设置卡片一致的柔和晕影（本地构建，未上传）（2026-12-20）

- 需求：阅读页上下篇切换胶囊（进入上一篇 / 进入下一篇 / 已经是第一篇 / 已经是最后一篇）加上类似设置界面卡片的晕影效果。
- 改动（`RssArticleActivity.java`）：
  - 新增内部类 `CapsuleHint extends TextView`，直接复用设置页 `CardBox` 的晕影配方：`HALO_BLUR = 12dp`、`HALO_DY = 2dp（向下偏移）`、浅色 `0x0f000000`（6% 黑）/ 夜间 `0x40000000`（25% 黑）、胶囊圆角 16dp；在软件 Canvas 上半分辨率（0.5×）用 `setShadowLayer` 一次绘制模糊轮廓并缓存为 ARGB 位图，再以 `FILTER_BITMAP_FLAG` 画到硬件 Canvas 的胶囊下方（API < 21 退化为无模糊实底）；尺寸变化重绘、`onDetachedFromWindow` 回收。
  - 视图四周预留 `HALO_PAD = 12dp`：`hintBg()` 经 `InsetDrawable` 四周内缩 12dp，胶囊本身的宽高、圆角、0.5dp 描边与底色 `panelBg` 保持不变；`setPadding` 放在 `setBackgroundDrawable` 之后（View 会吸收背景 Drawable 的 padding，顺序颠倒会把 padding 覆盖回 12dp、胶囊被压小）。
  - 槽位与几何：`lp.topMargin = dp(30 - HALO_PAD)`（18dp）、底部提示 `dp(26) - halo`（14dp + bottomInset）；`applyPagerOffset` 用 `- (dp(30) - dp(CapsuleHint.HALO_PAD))` 抵消边距，视图中心即胶囊中心，胶囊实际位置与 v5.6.37 完全一致；fallback 高度改为 `dp(30) + dp(HALO_PAD) * 2`；提交出画行程按含晕影的整高 `h` 计算（`h / 2 + 2dp`），晕影随胶囊一起滚出舞台，落地无残影。
  - 版本号五处同步为 **3067 / 5.6.38**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
- 验证：
  - Unit50：更新旧胶囊断言（`buildNavHint` 的 `InsetDrawable` / 18dp 边距、`applyPagerOffset` 的新公式与 fallback）；新增 `testV5638()`（配方常量与夜间色、半分辨率/缓存/回收/绘制顺序、背景内缩与 padding 顺序、几何：视图中心=胶囊中心且与旧公式一致、`exitP=1` 晕影整盒出画、edge 槽位不变、版本五处与更新边界）；自比较正例升级到 `v5.6.39`。**RESULT pass=944 fail=0**。
  - Compare：`v50/*.jsonl` 3 个文件与上版逐字节一致；报告前 74 行替换为 v5.6.38 输出，`eval/report.md` 共 1454 行。
  - 模拟器实测（emulator-5554，1080×2160，Android 11；截图 `work/shots/v5638/`）：
    - 晕影强度对照设置页卡片（`01_settings.png`）：卡片底边 242→234（约 8 级灰度、约 30px 渐隐）；胶囊（`06_drag_next_halo2.png`）白底 255→边缘 247–248（约 7–8 级、约 30px 渐隐），同一配方、同一观感。
    - 胶囊尺寸与位置不变：v5.6.37 抓帧 `04_drag_next.png` 胶囊范围 x 423–656、y 1477–1556；v5.6.38 `06_drag_next_halo2.png` 为 x 423–656、y 1475–1556（1–2px 拖拽抓帧差）。
    - 各状态均带晕影：NEXT 拖拽（`06_drag_next_halo2.png`）、PREV 拖拽（`10_drag_prev_mid.png`）、首篇顶部提示（`08_drag_prev_halo.png`「已经是第一篇」）、PREV 实际提交落地上一篇文末（`14_prev_committed.png`，落地后无任何胶囊/晕影残留）。
    - 修正记录：初版把晕影画到视图边界之外，被硬件裁剪（胶囊周边 255 无变化）→ 改为视图内预留 12dp；二版先 `setPadding` 后设背景，padding 被背景吸收为 12dp，胶囊缩到 168×45px → 调整顺序后恢复 236×82px。`logcat FATAL EXCEPTION / too large` = 0，动画缩放已恢复为 1。
- 构建产物：`build/rss_signed_v5638.apk` = `../锤子阅读-RSS版.apk`（19,914,433 字节，`versionCode 3067 / versionName 5.6.38`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变，sha1 `414d083c7cf900112cd47d50ffb5da4d39945e81`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.37）。

---

## 六十三、v5.6.39 订阅/菜单弹窗改为自绘柔和晕影（替换平台 elevation 阴影）（本地构建，未上传）（2026-12-20）

- 需求：订阅管理里文件夹菜单弹窗（`RssDialog.showMenu`）四周阴影过渡不够自然。
- 排查（用户截图 1272×2772 像素分析）：卡片范围 x 85–1186、y 871–2041，背景 dim 后 141；阴影紧邻边缘最暗 125–126（暗约 15 级），但分布偏斜（右/下重、左上很淡）；平台 `elevation 10dp` 阴影依附于卡片 RenderNode，`wrapInMargin` 垂直只留 16dp padding，WRAP_CONTENT 弹窗窗口把底部扩散截断成一条水平硬边（裁剪放大的右下角可见），因此过渡生硬。
- 改动（`RssDialog.java`）：
  - 去掉 `card.setElevation(dp(ctx, 10))`；`wrapInMargin` 改为返回自定义 `HaloFrame extends FrameLayout`：`onDraw` 先画柔和光晕，再由 `dispatchDraw` 画卡片本体。
  - 复用 `RssSettingsActivity.CardBox` 的瀑布法：软件 Canvas 以 0.5× 半分辨率 `setShadowLayer` 一次绘制圆角矩形模糊轮廓并缓存 ARGB 位图（尺寸变化重建、`onDetachedFromWindow` 回收），硬件 Canvas 用 `FILTER_BITMAP_FLAG` 绘制回全尺寸；圆角 14dp 与 `cardBg()` 一致，绘制矩形为内边距界（即卡片外轮廓）。
  - 配方：`HALO_BLUR = 16dp`、`HALO_DY = 3dp`（向下偏置），浅色 `0x30000000`（19% 黑）、夜间 `0x66000000`（40% 黑），比设置页卡片略强以适配 45% dim 灰底；实测暗 8–9 级，与设置页卡片（242→234，8 级）同观感。
  - 外层 padding：水平保持 24dp（卡片视觉槽位不变），垂直 16dp → 22dp（容纳 16dp blur + 3dp drop = 19dp，顶部 13dp），四周完整渐隐不再裁剪。
  - 版本五处同步为 **3068 / 5.6.39**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
- 验证：
  - Unit50：新增 `testV5639()`（无 `setElevation(`、HaloFrame 配方常量/半分辨率/缓存/回收/绘制顺序、`wrapInMargin` 的 24dp 槽位与 22dp 垂直留白、几何不裁剪、版本五处与更新边界）；旧断言随版本升级，自比较正例升到 v5.6.40。**RESULT pass=959 fail=0**。
  - Compare：`v50/*.jsonl` 3 文件与上版逐字节一致；`eval/report.md` 前 74 行替换为 v5.6.39 输出，本文件共 1476 行（新增第六十三节）。
  - 模拟器实测（emulator-5554，1080×2160，Android 11；截图 `work/shots/v5639/`）：
    - 文件夹菜单（`02_menu_halo_strong.png`）：卡片 x 67–1012、y 590–1500；背景 139–140，紧邻边缘 130–132（暗 8–9 级），约 40–50px 渐隐回背景；四向对称（左：距边 60→24px 灰度 130→139；右：1020→1068 处 130→140；上：584→548 处 132→139；下：1507→1561 处 126→140），圆角处平滑，无硬切边。
    - 调色对照：首版 `0x1a`（10%）仅暗 6–7 级偏淡 → 提到 `0x30`（19%）后暗 8–9 级，与设置页卡片一致。
    - 其它弹窗：删除确认小卡片（`03_input_dialog.png`）、重命名输入弹窗（`05_input_dialog.png`，键盘弹出时）晕影完整无裁剪；`logcat FATAL EXCEPTION / too large` = 0。
    - 夜间：模拟器 `cmd uimode night yes` 后管理页未切深色（应用主题未跟随系统），夜间色 0x66 仅代码路径核对、未实机验证。
- 构建产物：`build/rss_signed_v5639.apk` = `../锤子阅读-RSS版.apk`（19,918,529 字节，`versionCode 3068 / versionName 5.6.39`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变，sha1 `5a9fb01bb0cb63e172e4531fa8bdd167dc5d0f59`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.37）。

---

## 六十四、v5.6.40 统一收紧全部弹窗：内容边距对齐 16dp、面积更紧凑（本地构建，未上传）（2026-12-20）

- 需求：统一优化所有弹窗，重点对齐内容边距，并缩小弹窗面积（原偏大，需紧凑）。
- 统一规格（`RssDialog.java` 共享度量）：
  - 卡片内边距：`16dp 水平 / 12dp 垂直`（原四边 16dp）；所有子控件不再额外叠加 8dp 水平 padding/margin，标题、正文、输入框、分隔线、表单标签、复选框行、按钮行统一落在 **16dp 内容槽位**。
  - 标题：非居中 `(0,2,0,8)` 17sp 加粗（原 `(8,4,8,6)`）；居中 `(4,2,4,10)`（原 `(4,0,4,12)`）。
  - 正文：`(0,0,0,12)`（原 `(8,2,8,18)`），15sp 行距 3dp。
  - 输入框：`(12,9,12,9)`（原 11/11），高约 39dp；多行 `minLines 4 / maxLines 8` 不变；输入壳 `(0,2,0,8)`（原 `(8,4,8,12)`）。
  - 表单（订阅编辑 / 添加订阅）：外壳 `(0,2,0,8)`；标签 12.5sp 左对齐无 2dp 缩进，字段间距 10→8dp，标签→输入框 5→4dp；复选框行 `(10,6,10,6)` 且去掉左右 8dp margin。
  - 按钮：`(12,7,12,7)`、`minHeight 32dp`（原 `(14,9,14,9)` / 36dp）；按钮行 `(0,6,0,2)`、右缘齐 16dp（原 `(6,2,6,4)` 右缘 22dp）。
  - 菜单（`showMenu` / `showMenuChecked`）：选项 `(16,12,16,12)`（原 15dp 垂直，每项高约 51→45dp）；分隔线 `divider(0,0)` 去掉 `(16,16)` 内缩，与标题/内容同 16dp 槽位；删除底部 6dp 占位（原卡片底多出 22dp，现对称 12dp）。
  - `RssDialogs.showAddFeedDialog`：body `(0,2,0,8)`（原 `(8,4,8,12)`）；urlTip / searchStatus 去 2dp 水平缩进；搜索结果分隔线 `divider(0,0)`（原 10/10）。
  - 晕影、圆角 14dp、描边、弹窗 24dp 侧边距（`wrapInMargin`）与 `HaloFrame` 机制（v5.6.39）未改。
  - 版本五处同步为 **3069 / 5.6.40**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
- 验证：
  - Unit50：新增 `testV5640()`（卡片 16/12、标题/正文/输入/表单/按钮/菜单各新 padding、旧值不存在、`RssDialogs` 对齐、几何：菜单高减 44dp、确认框高减 14dp、16dp 单槽位；版本五处与更新边界）；旧断言随版本升级，自比较正例升 v5.6.41。**RESULT pass=978 fail=0**。
  - Compare：`v50/*.jsonl` 3 文件与上版逐字节一致；`eval/report.md` 前 74 行替换为 v5.6.40 输出，本文件共 1503 行（新增第六十四节）。
  - 模拟器实测（emulator-5554，1080×2160，Android 11；截图 `work/shots/v5640/`）：
    - 文件夹菜单（`01_folder_menu.png`）：卡片 946×**791px**（v5.6.39 同菜单 946×909px，高 −118px / −13%）；分隔线距卡边 43px（≈16dp）5 条全部对齐（旧版标题下 43px、项间 87px≈32dp）；项文字间距 126px（45.8dp）vs 旧 142px（51.6dp）；标题上距卡顶 47px、末项下距卡底 ≈26dp（对称：12dp 卡底 + 12dp 项内边距）。
    - 删除确认（`02_confirm_delete.png`）：946×**429px**（v5.6.39 `03_input_dialog.png` 480px，−51px / −10.6%），标题/正文/按钮左缘与 16dp 槽位对齐。
    - 重命名输入（`03_rename_input.png`）：946×**406px**（v5.6.39 `05_input_dialog.png` 460px，−54px / −11.7%），键盘弹出时卡片完整无裁剪。
    - 添加订阅（`04_add_feed.png`）：946×492px，标题/输入框/提示/按钮统一左 16dp 槽位，三按钮右缘齐 16dp。
    - 订阅操作菜单（`06_feed_menu.png`）、编辑订阅表单（`07_subscribe_edit.png`，3 字段 946×836px）均对齐统一；`logcat FATAL EXCEPTION / too large` = 0。
- 构建产物：`build/rss_signed_v5640.apk` = `../锤子阅读-RSS版.apk`（19,914,433 字节，`versionCode 3069 / versionName 5.6.40`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变，sha1 `9c439f60d85e1e067142b6b6a2cc6f81d62c81f4`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.37）。


## 六十五、v5.6.41 修复只看未读模式下上下篇来回切换文章漂移＋订阅搜索弹窗按钮不再被键盘压扁＋清理死代码（本地构建，未上传）（2026-12-20）

- 用户反馈：文章页进入上一篇/下一篇的数据加载逻辑有问题；来回切换时加载的文章会一直变化（漂移/跳篇）。
- 根因（只看未读筛选）：每次打开或切到一篇都会 `setRead(id, true)`，未读集合随每次切换收缩；原实现每次在 `load()`/`prepareIncoming()` 用 `getAdjacentArticle` 重新执行「最近的未读」SQL（`(IFNULL(a.read,0)=0 OR a.id=?)`），刚读过的文章被排除，于是 5→上一篇 4、再下一篇跳过已读的 5 到 6、再上一篇又从 6 回 4，来回切换落点不断变化。正常模式（无 `unreadOnly`）SQL 结果稳定，实测 3→4→5→4→3 往返一致。
- 修复（`RssStore.java` + `RssArticleActivity.java`）：
  - `RssStore.getScopeArticleIds(category, keyword, unreadOnly, includeId)`：按列表同一过滤与排序（`pub_time DESC, id DESC`）一次抓取作用域有序 id 序列；`includeId` 把刚打开（已被标已读）的当前文章保留在序列中，保持其在未读列表中的原位置。
  - `RssStore.getNeighborInSequence(ids, currentId, dir)`：在序列内取 `index ∓ 1`（越界返回 null），不再依赖已读状态的动态 SQL。
  - `RssArticleActivity`：新增 `scopeOrder` 字段与 `resolveNeighbor(...)` 辅助；`load()` 在 `setRead` 后抓取一次序列（`if (scopeOrder == null)`），`prepareIncoming()` 复用同一序列解析目标的 prev/next；无序列（如小部件直接启动、无作用域）回退旧 `getAdjacentArticle`。
  - 效果：整个 Activity 生命周期内序列固定，上下篇是稳定的线性路径（5→6→5→4…），来回切换不再漂移。
- 同版本其他改动（`RssDialogs.java` 等）：订阅搜索弹窗结果列表按可用高度动态收缩（`fitResults`），键盘弹出时按钮不再被压扁；删除从未填充的 `modeRow` 空条；移除 `RssDialog` / `RssArticleActivity`（CapsuleHint）/ `RssSettingsActivity` 三处 `if (Build.VERSION.SDK_INT >= 21)` 的 `setShadowLayer` 守卫（软件 Canvas 全 API 可用）。
- 版本五处同步 **3070 / 5.6.41**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` 关于页、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
- 验证：
  - Unit50：新增导航修复断言（`getScopeArticleIds` 的 `includeId` 分支与排序、`getNeighborInSequence` 的 `idx + (dir > 0 ? 1 : -1)` 与越界、`scopeOrder`/`resolveNeighbor` 回退、`load()` 在 `setRead` 后抓取、`prepareIncoming` 复用序列、无 `scopeOrderReady` 残留），并更新 v5.6.41 旧断言。**RESULT pass=997 fail=0**。
  - Compare：`/tmp/cmp5641` 用最新 `rss_src` 重编译运行，`v50/*.jsonl` 与上版逐字节一致（`diff -rq` 无差异）；`eval/report.md` 前 74 行替换为 v5.6.41 输出，新增本节。
  - 模拟器实测（emulator-5554，1080×2160，Android 11，确定性 12 篇数据；截图 `work/shots/v5641/`）：
    - 只看未读开启，从 Tech 第 3 篇（id5）打开：prev→综合第2篇(4)，next→Tech第3篇(5)，交替 8 步稳定 `4↔5`；从 5 连续下篇 6→7→8→9→10 逐篇前进不跳篇；从首篇(1)连续下篇 2→3→4→5→6，再 prev→5。
    - 正常模式（`am start` 直接打开 id5 无作用域）：5→4→5→4→5→4 稳定；Tech 标签内 5→4→5→4→5→4 稳定。
    - 截图归档：`01_search_keyboard.png`、`02_search_keyboard_hidden.png`、`03_search_keyboard_reopen.png`、`04_add_feed_link_mode.png`、`05_settings.png`、`06_unread_prev.png`、`07_unread_next_back.png`、`08_unread_prev_again.png`。
- 构建产物：`build/rss_signed_v5641.apk` = `../锤子阅读-RSS版.apk`（19,918,529 字节，`versionCode 3070 / versionName 5.6.41`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.40 / `cc1d64f`）。

## 六十六、v5.6.42 修复翻译后返回列表再进入无法启用＋添加订阅弹窗按钮顺序调整为确定/取消/搜索订阅源（本地构建，未上传）（2026-12-21）

- 用户反馈 1：文章使用翻译后返回列表，再次进入文章有一定概率无法正常启用翻译。
- 根因（模拟器复现确认，三处叠加）：
  1. **手动模式状态不记忆**：`adoptRendered` 每次进入/切换文章都把 `trOn` 重置为 `RssPrefs.aiTrAlwaysOn(this) && configured`，手动模式恒为 false；翻译后返回再进入翻译态丢失，表现为「一定概率无法启用」。
  2. **加载完成前的点击被吞**：进入文章约 0.1–0.2s 内（`loaded==false` / `item==null`，后台 `load()` 线程未完成）点翻译按钮，`toggleTranslate` 置 `trOn=true` 后 `if (!loaded || item == null) return;` 直接返回，随后 `adoptRendered` 又把 `trOn` 重置回 false，按钮弹回「开启 AI 翻译」。
  3. **页面加载竞态**：`loadPageInto` 的 `loadDataWithBaseURL` 发出后到 `onPageFinished` 之前，`injectTranslation`/`startTranslate` 的 JS 打在旧/空白文档上丢失；被新加载取代的旧 `onPageFinished` 回调也可能误恢复翻译。
- 修复（`RssArticleActivity.java`）：
  - `TR_MANUAL_ON`：会话级 LRU（上限 64）按文章 key 记忆手动翻译开/关；`adoptRendered` 手动模式下读取该记忆；`toggleTranslate` 两分支调用 `rememberTrChoice(...)`。关闭翻译后返回再进入保持关闭，其它文章不受影响。
  - `trPending`（1 开 / -1 关 / 0 无）：`toggleTranslate` 在 `!loaded || item == null` 时不再丢弃点击而是记下意图，`adoptRendered` 采纳，早点击不再被加载线程覆盖；已全量缓存且 `!trBusy` 时直接 `reload()` 显示。
  - `pageLoading` + `pageGen`：主页面从 `loadDataWithBaseURL` 到 `onPageFinished` 期间 `startTranslate`/`injectTranslation` 直接返回（由 `onPageFinished` 再触发 `startTranslate`）；`onPageFinished` 用代际号忽略被取代的旧回调；`promoteNow` 晋升已就绪页面时清 `pageLoading` 并递增 `pageGen`。
- 用户反馈 2（撤回）：曾新增文章页署名行「作者 · 来源」低调样式，后按用户「文末已有来源，这个点别改」完整回退（`RssArticleActivity` 署名行恢复为仅作者，`RssLayout` 删除 `.rss-meta-sep`/`.rss-source` 样式）。
- 用户反馈 3：添加订阅弹窗按钮顺序由「搜索订阅源/输入链接、取消、确定」改为 **确定、取消、搜索订阅源/输入链接**（`RssDialogs.showAddFeedDialog` 的 `row.addView` 顺序）；切换搜索模式后为「搜索、取消、输入链接」，`fitResults` 高度计算不依赖顺序。
- 版本五处同步 **3071 / 5.6.42**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` 关于页、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
- 验证：
  - Unit50：新增 v5.6.42 断言（`TR_MANUAL_ON` 与会话记忆、`trPending` 早点击两分支、`pageLoading`/`pageGen` 代际守卫、`promoteNow` 清理、`rememberTrChoice` 调用点、署名行仅作者且无来源样式残留、弹窗按钮顺序与文案、版本五处与更新边界）；**RESULT pass=1013 fail=0**。
  - Compare：`/tmp/cmp5642` 用最新 `rss_src` 重编译运行，`v50/*.jsonl` 与上版逐字节一致（`diff -rq` 无差异）；`eval/report.md` 前 74 行替换为 v5.6.42 输出，新增本节。
  - 模拟器实测（emulator-5554，1080×2160，Android 11，确定性 12 篇数据 + 本地 mock AI `tr_ok`；截图 `work/shots/v5642/`）：
    - 列表→文章→翻译（31 段「【译】」、按钮「关闭 AI 翻译」）→返回列表→再进入同一篇：31 段自动恢复、按钮保持「关闭 AI 翻译」（`/tmp/v42flow.sh`）。
    - 热启动已翻译文章返回后 0.08s 内点击翻译按钮：`tr=31`、按钮「关闭 AI 翻译」（`/tmp/v42t4.sh`）。
    - 冷启动文章 3 在 0.7/0.9/1.1s 点翻译：按钮转「关闭 AI 翻译」，缓存写入后 31 段全部显示（`/tmp/v42t8.sh`）。
    - 手动关闭后返回再进入保持关闭（`tr=0`、「开启 AI 翻译」），另一篇文章不受影响（`/tmp/v42off.sh`）。
    - 添加订阅弹窗（订阅管理页标题栏按钮进入）：链接模式从左到右「确定」「取消」「搜索订阅源」；切搜索模式后「搜索」「取消」「输入链接」；聚焦输入框键盘弹出（`mInputShown=true`）时三个按钮仍完整显示不被压扁。
    - 文章页署名行仅「测试作者」，无来源拼接。
    - 截图归档：`add_dialog_link.png`、`add_dialog_search.png`、`add_dialog_search_ime.png`、`article_author_only.png`。
- 构建产物：`build/rss_signed_v5642.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3071 / versionName 5.6.42`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.41 / `f55d866`）。

## 六十七、v5.6.43 修复部分翻译缓存重进后译文消失（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈：v5.6.42 后翻译仍存在问题——返回列表再进入，有些段落的翻译内容会消失。
- 复现（模拟器 + mock AI `tr_slow`）：翻译进行中（或中途）返回列表，数据库 `tr_cache` 只写入已完成的段落（如 2/31）；再次进入文章后，页面上只有新补翻的段落带译文，之前已缓存的段落译文不显示（进入时 31 段中只显示后 29 段，前 2 段缺失）。
- 根因：
  1. `onPageFinished` 与 `adoptRendered`/`applyReload`/`applyInPlaceUpgrade` 只在 `trMap.size() >= trParas.size()`（缓存**全量**）时逐段注入缓存；部分缓存被当作「未缓存」直接走 `startTranslate()`，`startTranslate()` 只请求 `trMap` 中缺失的段落并注入占位/结果，从不把已有缓存段注入页面 → 已翻译段落「消失」。
  2. `persistTranslations()` 在后台线程并发写整份快照，`RssStore.saveTranslations` 直接覆盖：较早线程的旧快照可能覆盖较新快照，丢掉部分段落。
- 修复：
  - `RssArticleActivity.restoreTranslations()`（v5.6.43）：页面就绪后先把 `trMap` 中所有已有译文逐段注入（`injectTranslation`），再检查是否存在缺失段落，有则调用 `startTranslate()` 只补翻缺失部分；`pageLoading` 期间直接返回（由 `onPageFinished` 再次调用）。
  - `onPageFinished`、`adoptRendered`（普通加载与 promote 两条路径）、`applyReload`、`applyInPlaceUpgrade`、`toggleTranslate` 统一改为调用 `restoreTranslations()`，删除各处「仅全量缓存才注入」的分支。
  - `RssStore.saveTranslations`：同 `tr_sig` 时把新快照与库中旧缓存 `decodeMap` 合并后再 `encodeMap` 写回（`all.putAll`），旧线程快照不会覆盖已保存的段落；签名变化（换模型/提示词）仍整体替换。
- 版本五处同步 **3072 / 5.6.43**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` 关于页、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
- 验证：
  - Unit50：新增 `testV5643()`（`restoreTranslations` 的注入+补齐逻辑、`onPageFinished`/各调用点改用 `restoreTranslations`、`saveTranslations` 合并逻辑、版本五处），旧版本断言随 5.6.43 更新。**RESULT pass=1023 fail=0**。
  - Compare：`/tmp/cmp5643` 重编译运行，`v50/*.jsonl` 与上版逐字节一致（`diff -rq` 无差异）；`eval/report.md` 前 74 行替换为 v5.6.43 输出，新增本节。
  - 模拟器实测（emulator-5554，1080×2160，Android 11，mock AI；截图 `work/shots/v5643/`）：
    - 慢速翻译中途返回 → 库中部分缓存 `[0,1]` / `[0,1,2]`；重进后已缓存段落立即显示（标题+已译段落），缺失段落自动补翻，最终 31/31 段全部显示且 `tr_cache` 补齐 31 项。
    - 全量缓存（31 段）重进：立即 31/31 段显示。
    - 部分缓存文章反复进出（文章 7）：重进 t≈2.6s 时 9 段（含 3 段旧缓存），继续补齐至 31 段，`tr_cache` 从 3 → 29 → 31 单调增长，无回退。
    - 回归 v5.6.42：热启动早点击（0.08s）成功、手动关闭后返回保持关闭且其它文章不受影响、列表→文章→翻译→返回→再进入自动恢复 31 段。
    - 截图归档：`partial_cache_reenter.png`、`full_cache_reenter.png`。
- 构建产物：`build/rss_signed_v5643.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3072 / versionName 5.6.43`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.41 / `f55d866`）。

## 六十八、v5.6.44 订阅源独立内容页面（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户需求：给订阅源增加独立页面，可从订阅管理访问，查看该订阅源的内容列表。
- 实现：
  - 新增 `RssFeedActivity`（`rss_src/com/smartisan/reader/rss/RssFeedActivity.java`）：单个订阅源的独立文章列表页，标题栏显示源名称（返回 + 标为已读），复用首页 `RssAdapter` 行样式与 `fragment_timeline_list`（`PullToRefreshListView` + `StateView`）；分页 40 篇/页、上拉加载更多（尾部「没有更多文章」）、下拉仅刷新当前源（`RssService.refreshAll(ctx, feedId)`，成功/失败/已是最新均有提示）、空态与错误态按钮统一为 RSS 强调色样式；返回时保留滚动位置与已加载页数；`RssBus.Listener` 监听源变化/文章变化/标为已读；页面在 `AndroidManifest.xml` 注册（`exported=false`，竖屏）。
  - 订阅管理入口：`RssDialogs.showFeedMenu` 在订阅操作菜单首位新增「查看内容」，点击打开该源的 `RssFeedActivity`；「删除订阅」危险项索引同步调整为 2；订阅行与「⋯」按钮两个入口一致。
  - 文章上下篇作用域：`RssStore` 新增 `getScopeArticleIdsForFeed(feedId, category, keyword, unreadOnly, includeId)`；`RssArticleActivity` 新增 `EXTRA_SCOPE_FEED`（`rss_article_scope_feed`）与 `open(ctx, it, category, keyword, unreadOnly, feedId)` / `open(ctx, it, feedId)` 重载，`load()` 抓取序列时优先按该源取序列，未命中再回退到原标签作用域，因此从独立源页进入文章后上/下篇只在该源内移动，不会跳到其它源，也不会越界。
  - 布局细节：阴影高度作为内容区上边距预留（不给内部 `ListView` 加顶部 padding），保证 `PullToRefreshListView` 的「首个列表项 top==0」顶部判定成立，下拉刷新手势正常触发。
  - 版本五处同步 **3073 / 5.6.44**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` 关于页、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
- 验证：
  - Unit50：新增 `testV5644()`（新页面结构/分页/刷新/作用域打开/标题栏与空态、订阅菜单「查看内容」入口与危险项索引、Manifest 注册、`getScopeArticleIdsForFeed`、文章页 feed 作用域字段与重载、抓取顺序与回退、版本五处），旧版本断言随 5.6.44 更新。**RESULT pass=1042 fail=0**。
  - Compare：`/tmp/cmp5644` 用最新 `rss_src` 重编译运行，`v50/*.jsonl` 与上版逐字节一致（`diff -rq` 无差异）；`eval/report.md` 前 74 行替换为 v5.6.44 输出，新增本节。
  - 模拟器实测（emulator-5554，1080×2160，Android 11，确定性 2 源/12 篇数据；截图 `work/shots/v5644/`）：
    - 订阅管理 → 展开「未分类」→ 点击「综合测试源」→ 菜单首项「查看内容」→ 独立页标题「综合测试源」，仅列出该源 6 篇文章（不含 Tech 源）。
    - 点击第一篇进入文章（id2 标已读）→ 上篇/下篇序列 2→4→6→8 仅在本源内前进（跳过全局 id3 Tech 文章），回退 8→6→4→2，首篇继续上滑停留（不越界到其它源）；返回独立页标题与列表保持。
    - 标题栏「标为已读」：弹窗显示本源未读数（2 篇）→ 确认后本源 6 篇全部已读，另一源 6 篇未读不变；返回订阅管理未分类显示「暂无未读」、Tech 仍「未读 6 篇」。
    - 下拉刷新（临时将本源指向本地 RSS 服务 `http://10.0.2.2:8877/wanfeng.xml`）：标题更新为「晚风集」，列表新增 3 篇带图文章（6→9 篇）并置顶；验证后已恢复设备数据库为 2 源/12 篇全部未读。
    - 截图归档：`01_manage_feed_menu.png`、`02_feed_list.png`、`03_article_from_feed.png`、`04_feed_refreshed.png`。
- 构建产物：`build/rss_signed_v5644.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3073 / versionName 5.6.44`，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 六十九、v5.6.45 订阅源内容改为弹窗式「媒体主页」（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户需求：把 v5.6.44 的订阅源全屏独立页改成弹窗样式，做成单个订阅源的「媒体主页」观感，设计与排版符合锤子风格审美（本节取代第六十八节的全屏形态，第六十八节的入口、上下篇作用域、按源刷新与分页逻辑继续沿用）。
- 实现：
  - 新增 `RssFeedDialog`（`rss_src/com/smartisan/reader/rss/RssFeedDialog.java`），删除 `RssFeedActivity.java` 并移除 `AndroidManifest.xml` 中其 `<activity>` 注册；订阅管理菜单「查看内容」改为 `RssFeedDialog.show(activity, feed)`。同一时间只允许一个弹窗（`WeakReference` 单例，重复打开先关旧的）。
  - 弹窗形态：一张 14dp 圆角卡片（`RssColors.sheetBg` 底色 + 0.5dp `sheetHairline` 描边 + `clipToOutline`），外层用 `RssDialog.wrapInMargin(activity, card, 24f)` 保留四向柔和光晕与 24dp 侧边距；`RssDialog.show(activity, wrapped, false, 0.56f)` 居中显示、背景压暗 0.56、点击外部关闭。`RssDialog.wrapInMargin` 与带 `dimAmount` 的 `show` 重载改为 public。
  - 媒体主页结构（自上而下）：
    1. **封面报头区**（高 158dp）：取本源最新文章首张非空配图 `CENTER_CROP` 铺满（`ImgLoader` 按屏宽/158dp 请求），底部 108dp 渐变遮罩（透明→0x66→0xd9 深墨）保证文字可读；无图时退化为渐变面板 + 居中 44sp 思源宋体粗体首字「字标」（`fonts/SourceHanSerifCN-Bold.otf`）。左下 18/8/18/13dp 内：25sp 白色思源宋体粗体标题（最多 2 行、阴影、行距 3dp）+ 12.5sp 半透明白副标题（`分类 · N 篇文章 · M 篇未读` / `分类 · 共 N 篇文章` / 失败时 `分类 · N 篇文章 · 上次刷新失败`）。
    2. **操作栏**（`sheetBarBg`，padding 16/10/12/10）：`标为已读` 强调色胶囊（accent 14% 透明底、`accentText` 字色、思源黑体 Medium 13sp、34dp 高）+ `刷新` 幽灵胶囊（`sheetPanelBg` 底、`dialogMessage` 字色）+ 弹性占位 + `×` 圆形按压关闭按钮（`sheetIcon` 色、contentDescription「关闭」）；下方 0.5dp hairline 分隔。
    3. **文章列表**：复用 `fragment_timeline_list` 的 `PullToRefreshListView` + `StateView`（`topMargin=0` 居中）与首页 `RssAdapter`（新增 `setHideFeedTitle(true)`，弹窗内不重复显示源名）；列表高度取屏高 54% 并按可用空间 clamp（保证卡片含光晕不超出系统栏）。点击条目先本地标已读并 `RssArticleActivity.open(activity, it, null, null, false, feedId)` 携带 feed 作用域（上下篇仍限本源）；长按 `RssDialogs.showArticleMenu`；下拉仅刷新本源（`RssService.refreshAll(appCtx, feedId)`，失败/更新 N 篇/已是最新 Toast，60s 看门狗）；上拉 40 篇/页加载；空态/错误态使用 RSS 强调色按钮（「该订阅源还没有文章」/「下拉刷新或点击刷新按钮获取最新内容。」，失败态 `empty_alert`/`retry_connection`）。
  - 数据与联动：`RssStore` 新增 `countArticles(feedId)`（弹窗副标题总数）；`RssBus` 新增附加监听者列表 `sExtra` 与 `addListener/removeListener`（不抢占首页/管理页主监听者），弹窗在 `onFeedsChanged/onArticlesChanged/onRefreshRequested` 时重载；`RssManageActivity.onResume()` 调 `RssFeedDialog.onHostResume()`（从文章返回后原地刷新列表与计数），新增 `onBackPressed()` 优先关闭弹窗；弹窗 `finishDismiss()` 末尾 `RssBus.notifyFeedsChanged()` 让管理页在弹窗关闭后立即刷新未读数（弹窗覆盖不触发管理页 onResume）。
  - 主题 token：`RssColors` 新增 `sheetBg/sheetBarBg/sheetPanelBg/sheetHairline/sheetPressed/sheetIcon/sheetMonogram`（亮/暗两套）。
  - 版本五处同步 **3074 / 5.6.45**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity` 关于页、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java`）。
- 验证：
  - Unit50：`testV5644()` 重写为 v5.6.45 弹窗断言（卡片/光晕/封面报头/衬线字体/操作栏/隐藏源名列表/分页/按源刷新/空态/标为已读/`RssBus` 附加监听/`RssDialog` 公开重载/`RssColors` 新 token/`countArticles`/管理页 resume 与返回键转发/Manifest 不再注册旧页且旧类已删除/版本五处），旧版本断言随 5.6.45 更新。**RESULT pass=1049 fail=0**。
  - Compare：`/tmp/cmp5645` 用最新 `rss_src` 重编译运行，`v50/*.jsonl` 与上版逐字节一致（`diff -rq` 无差异）；`eval/report.md` 前 74 行替换为 v5.6.45 输出，新增本节。
  - 模拟器实测（emulator-5554，1080×2160，Android 11；确定性 2 源/12 篇数据；截图 `work/shots/v5645/`）：
    - 订阅管理 → 展开「未分类」→ 综合测试源 → 菜单「查看内容」→ 弹窗出现：报头「综」字标 + 标题「综合测试源」+ 副标题「未分类 · 6 篇文章 · 6 篇未读」+ 操作栏 + 6 篇本源文章（不显示源名，不含 Tech 源）；点击弹窗外部/×/返回键均关闭。
    - 点击首篇进入文章（标已读）→ 上下篇序列 2→4→6→8→10 仅在本源内前进（跳过 Tech），回退 10→8→6→4→2，首篇继续上滑停留；返回后弹窗仍在，副标题刷新为「6 篇文章 · 5 篇未读」，管理页「未分类」显示「未读 1 篇」（6-5）。
    - 弹窗内「标为已读」→ 确认弹窗「将该订阅源的 5 篇未读文章标为已读？」→ 确认后本源 6 篇全部已读、副标题变「共 6 篇文章」，Tech 源 6 篇未读不变；关闭弹窗后管理页立即显示「暂无未读」。
    - 「刷新」按钮与下拉刷新（临时把本源指向本地 RSS 服务 `http://10.0.2.2:8877/wanfeng.xml` 再换 `shancha.xml`）：刷新后标题变「晚风集」/「山茶文摘」，文章 6→9→11 篇，封面区加载首篇配图（像素校验非纯色）；空态（清空本源文章后）显示「该订阅源还没有文章」+ 强调色「刷新」按钮，点击后恢复列表。
    - 长按文章弹出文章菜单；暗色主题（`cmd uimode night yes`）下弹窗卡片 `#1b1b1b`、操作栏 `#2a2a2a`、光晕正常，封面与文字对比度良好；测试后已恢复设备数据库为 2 源/12 篇全部未读并切回亮色主题。
    - 截图归档：`01_feed_sheet_open.png`、`02_feed_sheet_light.png`、`03_feed_sheet_after_article.png`、`04_feed_sheet_cover.png`、`05_feed_sheet_pull_refresh.png`、`06_feed_sheet_closed_manage.png`、`07_feed_sheet_dark.png`、`08_feed_sheet_empty_dark.png`。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,930,817 字节，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `cff392af99c8115392096f248c01aeffdddd5f9c`，sha256 `79a960ae7766a90374fce3869d0040c23a67b234cc780ece1e9f313175d0ea96`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 七十、v5.6.45 媒体主页弹窗迭代：随机传统底色、胶囊晕影与按压动画、封面关闭钮、菜单入口（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户需求（第二轮）：
  1. 媒体主页弹窗顶部封面无图时，从八个传统色随机取一个作为纯色底：遠州鼠 `#d4bb9c`、落栗 `#93816d`、蘇芳 `#b35e59`、石竹 `#f1c4be`、枯草 `#edd094`、柳煤竹茶 `#a7ab86`、錆青磁 `#b8d3ca`、鳩羽紫 `#8a7e94`。
  2. 「标为已读」「刷新」两个胶囊按钮加上设置界面卡片同款晕影，并优化点击反馈动画。
- 用户需求（第三轮）：
  1. 把媒体主页的关闭图标挪到窗口右上角，优化深色背景下的表现。
  2. 订阅管理订阅源设置「查看内容」文案改成「查看主页」。
  3. 文章详情右上角「更多」弹窗面板增加「查看主页」，放在第一位。
- 实现：
  - **随机封面底色**：`RssColors` 新增 `SHEET_FALLBACK_TINTS`（八色数组）、`randomSheetFallbackTint(Random)`、`monogramOnTint(tint)`（WCAG 相对亮度 > 0.35 用 `0x59000000` 深墨字标，否则 `0x66ffffff` 白字标，保证 44sp 首字在八个底色上都清晰）。`RssFeedDialog` 新增 `fallbackTint`、`coverTint`（`coverBox` 最底层纯色 View）与静态 `pickFallbackTint()`（随机且不与上一次重复）；`open(int tint)` 在 `buildUi()` 前定色；`bindHeader()` 有封面图时隐藏 `coverTint`，无图时显示 `coverTint` 并按底色设置 `monogram` 字色。原渐变面板方案删除。
  - **胶囊晕影与按压动画**：`RssFeedDialog.PillButton` 保持普通 `TextView`，背景改为内嵌 `PillDrawable`（`setBackgroundDrawable(new PillDrawable(accent, tint))`）。`PillDrawable` 以 0.5 倍半分辨率软件位图 `setShadowLayer` 预渲染光晕（12dp 模糊、2dp 下偏、light `0x24000000` / dark `0x40000000`，与设置卡片 `CardBox` 同配方、亮色略加强），再画不透明胶囊本体（`标为已读` 用 `sheetBg`，`刷新` 用 `sheetPanelBg`）与 0.5dp `sheetHairline` 描边；`isStateful()` + `onStateChange` 跟踪按压/聚焦态，按压时叠加 `pressedFill`（强调色 19% 或 `pressedBg`）。`PillButton` 构造器设 `HALO_PAD_DP=6dp` 外扩留白（可视胶囊仍 34dp 高），`OnTouchListener` 在 `ACTION_DOWN` 70ms `DecelerateInterpolator` 缩放到 0.94，抬起/取消 150ms `OvershootInterpolator(1.5f)` 回弹到 1.0。
    - 踩坑记录：初版把 `PillButton` 做成重写 `draw()`/`onDraw()` 的 `TextView`（含 `setLayerType(LAYER_TYPE_SOFTWARE)`、每次重建位图），日志确认 `onDraw` 被调用但屏幕完全不可见；改为「普通 TextView + background Drawable」后立即正常绘制。
  - **关闭图标挪到封面右上角**：`closeBtn` 从操作栏移出，改为 `coverBox` 子 View，`FrameLayout.LayoutParams(38dp, 38dp)`、`gravity = Gravity.TOP | Gravity.END`、`topMargin = 10dp`、`rightMargin = 10dp`；21sp 白色「×」（`sheetCloseGlyph` 恒白）+ 3dp 阴影；背景 `closeDisc(ctx)` 为半透明深墨圆盘 + 0.75dp 浅色描边（`sheetCloseFill` light `0x66000000` / dark `0x8c000000`，`sheetCloseRing` light `0x4dffffff` / dark `0x66ffffff`，按压态 `sheetCloseFillPressed` / `sheetCloseRingPressed`），因此亮色照片、浅色随机底、深色封面与暗色主题下都清晰可辨；按下同样 70ms 缩放到 0.92、150ms `OvershootInterpolator(1.5f)` 回弹。操作栏删除 `closeBtn` 与右侧占位，只保留两枚胶囊。
  - **菜单文案与入口**：`RssDialogs.showFeedMenu` 首项「查看内容」→「查看主页」（危险项索引仍为 2）。`RssDialogs.showArticleMenu` 新增首项「查看主页」，其余顺移为 `标记为已读/未读`、`字号`、`复制文章链接`、`用浏览器打开原文`、`分享`（switch 各 case +1）；新增 `openFeedHome(activity, it)`：`it.feedId > 0` 时 `RssFeedDialog.show(activity, it.feedId, it.feedTitle, null)`，否则 Toast「无法打开主页」。文章页右上角「更多」、首页长按、弹窗内长按共用该菜单，三个入口均可在首位看到「查看主页」。
  - **宿主校验（实测发现的缺陷修复）**：从文章页打开弹窗后若在弹窗内点开另一篇文章，新文章页按返回键曾把旧文章页上的弹窗关掉（`isShowing()` 只看静态单例）。改为按宿主校验：`RssFeedDialog` 新增 `isShowingOn(Activity)`、`onHostResume(Activity)`、`dismissOn(Activity)`（仅当 `d.activity == host` 生效）；`RssManageActivity`、`RssArticleActivity` 的 `onBackPressed` 改用 `dismissOn(this)`、`onResume` 改用 `onHostResume(this)`；`RssFragment.onResume` 调 `onHostResume(getActivity())`。
  - 版本号保持 **3074 / 5.6.45**（本轮未提升）。
- 验证：
  - Unit50：同步/新增断言（PillDrawable、`isNight(activity)`、`sheetBg(activity)`、`line.setStyle(Paint.Style.STROKE)`、关闭圆盘位置与 token、`Gravity.TOP | Gravity.END`、`coverBox.addView(closeBtn, closeLp)` 且不再 `row.addView(closeBtn`、`CLOSE_PRESS_SCALE`、文章菜单首项「查看主页」与 case 顺移、`openFeedHome`、`dismissOn`/`onHostResume(Activity)` 宿主校验及管理页/文章页/首页钩子、订阅菜单「查看主页」且无「查看内容」），旧断言随实现更新。**RESULT pass=1058 fail=0**。
  - Compare：`/tmp/cmp5645b` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（`diff -rq` 无输出，DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，1080×2160，Android 11；确定性 2 源/12 篇数据）：
    - 订阅管理 → 展开未分类 → 综合测试源 → 菜单首项显示「查看主页」；点击后弹窗出现，无图封面为随机纯色（实测依次出现 落栗 `#93816d`、枯草 `#edd094`、錆青磁 `#b8d3ca`，与色板逐字节吻合且相邻不重复），封面右上角为半透明圆盘「×」（落栗底上圆盘 `(88,77,65)`、字形纯白 `(255,255,255)`）。
    - 胶囊：亮色下「标为已读」本体纯白 `(255,255,255)` + 周围灰阶光晕像素，「刷新」本体 `(243,244,246)`；长按「标为已读」抓拍：胶囊填充变为强调色浅蓝 `(219,226,245)`，包围盒由 218×90px 缩至 206×84px（≈0.94），松手后弹出「标为已读」确认弹窗。
    - 暗色（`cmd uimode night yes`）：卡片 `#1b1b1b`、操作栏 `#282828`，枯草底上关闭圆盘加深为 `(107,94,67)`（对应 `0x8c` 黑叠层）、白色「×」与浅色描边清晰；暗色下点圆盘可正常关闭弹窗。
    - 文章页右上角「更多」菜单：标题「Tech 第1篇 · 最新」下依次为「查看主页」「标记为未读」「字号」「复制文章链接」「用浏览器打开原文」「分享」；点「查看主页」打开 Tech 测试源弹窗（「Tech · 6 篇文章 · 5 篇未读」）。弹窗内点第二篇进入文章后按返回：回到带弹窗的原文章页且副标题刷新为「4 篇未读」；再按返回关闭弹窗回到文章页，再按返回回首页。首页长按文章菜单同样首项为「查看主页」，打开弹窗后进入文章再返回，弹窗仍在并刷新计数。
    - 测试后已恢复设备数据库为 2 源/12 篇全部未读、`last_error` 清空并切回亮色。
    - 截图归档（`work/shots/v5645/` 新增）：`01_feed_menu_view_home.png`、`02_feed_sheet_light_luoli.png`、`03_feed_sheet_light_kucao.png`、`04_article_menu_view_home.png`、`05_article_view_home_sheet.png`、`06_feed_sheet_dark_kucao.png`（第一版旧截图 `01_feed_sheet_open.png` 等保留）。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,930,817 字节，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `c849581f24d3c51261a40c2759bfc37131b8c684`，sha256 `abfc1875bf179d71fc2138e8af0421b61ecc09d98d133f406ae3b30327065a85`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 七十一、v5.6.45 媒体主页弹窗细节修正：胶囊晕影调淡且不再硬裁切、封面白边消除、纯色封面不放文字（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户需求（第四轮）：
  1. 胶囊的晕影再调淡一点，且晕影外被硬裁切，需要优化。
  2. 顶部背景图片有白边，需要优化。
  3. 顶部背景为纯色图时，不要在图片上加字，保持纯色图即可（补充说明：意思是不要在图片上加字）。
- 根因定位（对用户真机截图 1272×2772 做像素采样）：
  - **晕影硬裁切**：`PillButton.HALO_PAD_DP = 6dp`，而 `PillDrawable` 用 12dp 模糊 + 2dp 下偏的 `setShadowLayer` 预渲染，阴影在 View 矩形边界处被直接截断；同时操作栏 `row` 上下 padding 仅 2dp。截图可见胶囊外约 6dp 处亮度骤止。
  - **封面白边**：两层来源叠加——① `card` 的 `GradientDrawable` 带 0.5dp `sheetHairline`（亮色 `#ececec`）描边，沿卡片四周露出，封面照片边缘出现一圈浅色 1px 线（旧带图截图卡片左缘 x=65 像素 `(140,140,140)`、用户真机截图封面左缘 `(104,160,123)` 即此）；② `RssDialog.HaloFrame` 预渲染光晕时把 `surfaceColor`（不透明卡片底色）一并画进位图垫在卡片下方，在圆角抗锯齿边缘从封面照片外侧透出浅色。此外 `coverBox` 原底色 `sheetPanelBg`（亮色 `#f3f4f6`）也比卡片底色更亮。
  - **纯色封面有字**：无图分支仍显示 44sp 首字字标 `monogram` + 25sp 标题 + 12.5sp 副标题 + 底部渐变 `scrim`。
- 实现：
  - **胶囊晕影**：`RssFeedDialog.PillButton` 常量 `HALO_PAD_DP` 6f → **14f**（≥ blur 12dp + drop 2dp，光晕在 Drawable 位图内自然衰减到 0）；`PillDrawable.haloColor` 由 light `0x24000000` / dark `0x40000000` 调淡为 light **`0x18000000`**（9%）/ dark **`0x2c000000`**（17%）；`build()` 位图缩放 0.5x → **1x**，避免低透明度下 2px 量化色带。操作栏 `row.setPadding(dp(2), 0, dp(0), 0)`，`markLp.rightMargin = -dp(2 * PillButton.HALO_PAD_DP - 12)`（两个 View 各自外扩 14dp 留白，用负 margin 抵消后保持约 12–13dp 可视间隙、左侧视觉边距约 16dp 不变）；可视胶囊仍 34dp 高，操作栏总高 34+2×14 = 62dp；`listHeightPx()` 的 `maxList` 预留由 `dp(55)` 调整为 `dp(63)`。
  - **白边消除**：
    - `RssFeedDialog.buildUi()`：卡片 `GradientDrawable` 去掉 `setStroke`（仅保留 14dp 圆角与 `sheetBg` 底色；卡片轮廓由圆角裁剪 + 外部光晕界定，操作栏与列表之间的 `hair` 分隔线保留）；`coverBox.setBackgroundColor(RssColors.sheetBg(activity))`（与卡片同色，纯色/照片满幅绘制，圆角处不再露浅色底）。
    - `RssDialog.HaloFrame.buildHalo()`：`setShadowLayer` 画出光晕后，`p.clearShadowLayer()` + `PorterDuff.Mode.CLEAR` 再画同一圆角矩形，把作为阴影种子的不透明底色从光晕位图中清除，只保留柔和阴影；卡片自行绘制底色，圆角抗锯齿边缘不再有浅色垫底。新增 `import android.graphics.PorterDuff; import android.graphics.PorterDuffXfermode;`。
  - **纯色封面不放文字**：删除 `monogram` 字段与 44sp 字标 View；`scrim`、`textBox` 提升为字段。`bindHeader()` 有图分支：`cover` / `scrim` / `textBox` 设为 `VISIBLE`，`coverTint` 设为 `GONE`（标题、副标题、渐变遮罩照旧）；无图分支：`cover` / `scrim` / `textBox` 设为 `GONE`，`coverTint` 设为 `VISIBLE`，封面上只剩纯色底 + 右上角关闭圆盘。
  - 版本号保持 **3074 / 5.6.45**（本轮未提升）。
- 验证：
  - Unit50：更新断言（卡片不再 `bg.setStroke(`；`!dlg.contains("monogram")`、新增 `private View scrim;`/`private View textBox;` 与 `scrim.setVisibility(View.VISIBLE);`/`textBox.setVisibility(View.VISIBLE);`；无图分支 `scrim.setVisibility(View.GONE);`/`textBox.setVisibility(View.GONE);` 且移除 `monogramOnTint` 引用；`haloColor = RssColors.isNight(activity) ? 0x2c000000 : 0x18000000;`、`HALO_PAD_DP = 14f;`、`float s = 1f;`）。**RESULT pass=1058 fail=0**。
  - Compare：`/tmp/cmp5645c` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（`diff -rq` 无输出，DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，1080×2160，Android 11；本地 RSS 服务 `http://10.0.2.2:8877/wanfeng.xml`、`/shancha.xml` 提供带图文章）：
    - **带照片封面白边修复**：晚风集（封面照片）卡片左缘 x=65 为光晕过渡 `(105,105,105)`、x=66 起即为照片像素 `(203,192,175)`，顶部 y=205 过渡、y=206 起为照片 `(247,235,222)`，圆角处 `105→112→118→…→237` 平滑抗锯齿，无 `(140,140,140)` 或浅色描边残留；山茶文摘（浅蓝白照片）同样 x=66 即照片 `(181,189,195)`、顶缘 `(222,231,239)`，无白边。标题、副标题、底部渐变遮罩与右上角关闭圆盘均正常显示。
    - **纯色封面无文字**：山茶文摘源首篇无图时，封面整块为随机纯色（实测 錆青磁 `(184,211,202)`，与 `#b8d3ca` 一致），封面区域像素统计 22,452 个采样点中仅纯色 + 关闭圆盘（右上角 `(926..938, 286..296)`）两种内容，无标题、副标题、字标、渐变遮罩。
    - **胶囊晕影调淡且不裁切**：亮色操作栏底 `(251,251,252)`，晕影从胶囊外约 15px（≈14dp）处由 251 逐级平滑下降（250→249→…→243→240）到胶囊边，上/下/左三个方向均在胶囊本体前自然衰减到 0、无截断台阶；胶囊本体「标为已读」纯白 220×90px（34dp 高）、「刷新」`(243,244,246)` 126×90px，两枚胶囊可视间隙 36px ≈ 13dp，操作栏高 172px ≈ 62.5dp。暗色下操作栏底 `(42,42,42)`、胶囊 `(36,36,36)`，晕影 42→41→40 柔和过渡后回到 42。
    - 测试后已 `bash /tmp/v5645db.sh` 恢复设备数据库（2 源/12 篇全部未读、`last_error` 清空）并切回亮色。
    - 截图归档（`work/shots/v5645/` 新增）：`09_feed_sheet_photo_cover_fixed.png`（晚风集照片封面，白边已消）、`10_feed_sheet_solid_cover_notext.png`（纯色封面无文字）、`11_feed_sheet_dark_solid_cover.png`（暗色纯色封面）、`12_feed_sheet_photo_shancha_fixed.png`（山茶文摘浅色照片封面）。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,930,817 字节，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `f79f6a951b559f9fc08c8fd5a36b2f1bee2c4764`，sha256 `f563b2b2bc2274034c8bbfc77dd8735c8053a54b66a8c3a15534bb4aad9531d5`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 七十二、v5.6.45 纯色封面恢复订阅源信息（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第五轮）：在第四轮把纯色封面上的标题、副标题、遮罩一并隐藏后，用户指出「不对，纯色背景不能把订阅源信息也去掉」「UI上的订阅源信息要保留，去掉的是纯色背景上正中心的文字」——即纯色封面只去掉正中的 44sp 首字字标，订阅源标题（Source Han Serif Bold 25sp）与副标题 meta 行（分类 · 文章数 · 未读数，12.5sp）必须保留。
- 实现：`RssFeedDialog.bindHeader()` 无图分支改为 `cover` GONE、`coverTint` VISIBLE、`scrim` VISIBLE、`textBox` VISIBLE（与有图分支一致地绘制标题 + 副标题 + 底部渐变遮罩，保证白字在石竹 `#f1c4be`、枯草 `#edd094`、遠州鼠 `#d4bb9c` 等浅色传统底上仍可读）；`monogram` 字段及 44sp 字标保持已删除，不再出现。同步更新类注释与 `coverTint`/`bindHeader()` 处注释。
- 版本号保持 **3074 / 5.6.45**（未提升）。
- 验证：
  - Unit50：无图封面断言改为 `coverTint.setVisibility(View.VISIBLE);` + `!dlg.contains("scrim.setVisibility(View.GONE)")` + `!dlg.contains("textBox.setVisibility(View.GONE)")` + `!dlg.contains("monogram")`；**RESULT pass=1058 fail=0**。
  - Compare：`/tmp/cmp5645d` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，亮/暗双模式，2 源/12 篇全未读）：
    - 亮色纯色封面（综合测试源，随机抽到 石竹 `#f1c4be`）：`uiautomator` 可见「综合测试源」标题 bounds `[116,447][964,546]`、副标题「未分类 · 6 篇文章 · 6 篇未读」`[116,565][964,605]`；像素统计标题带高亮白像素 1816 个、副标题带 817 个，封面正中区域（y 300–440）高亮像素 **0** 个，确认无首字字标；顶部纯色 `(241,196,190)` 与 `#f1c4be` 一致，向下渐变遮罩由 `(241,196,190)` → `(191,156,151)` → `(124,101,98)` → `(66,53,52)` 平滑压暗，白字可读；右上角关闭圆盘正常；封面左/顶缘光晕过渡后直接进入纯色，无白边。
    - 暗色（`cmd uimode night yes`）：随机抽到 錆青磁 `(184,211,202)`，标题白像素 1813 个、正中区域 0 个，操作栏 `(12,12,12)`，关闭圆盘与胶囊正常。
    - 带照片封面分支未改动，上一轮验证结果（晚风集/山茶文摘照片白边已消、标题/副标题/遮罩正常）保持有效。
    - 测试后已 `bash /tmp/v5645db.sh` 恢复设备数据库（2 源/12 篇全部未读、`last_error` 清空）并切回亮色。
    - 截图归档（`work/shots/v5645/` 新增）：`13_feed_sheet_solid_cover_info_light.png`（亮色纯色封面 + 标题/副标题，无字标）、`14_feed_sheet_solid_cover_info_dark.png`（暗色同态）；旧图 `10_feed_sheet_solid_cover_notext.png`、`11_feed_sheet_dark_solid_cover.png` 保留作为第四轮记录。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,930,817 字节，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `2b994870649b92969d30e4ad37f61dfccdd50701`，sha256 `c163a67e3a78fa3d8c3fe8e07bbe8453e4600b29c778b1ec2a0a1a2ab36d1c13`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 七十三、v5.6.45 主页列表横向滑动切换标签 + 点击版本号检查更新（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户需求（第六轮）：
  1. 主页列表支持横向滑动切换标签，重点关注标签栏选中切换的动画表现。
  2. 设置页面底部支持点击版本号检测新版本更新。
- 实现：
  - **横向滑动（新增 `RssSwipeHost.java`）**：`FrameLayout` 包裹主页 `fragment_timeline_list`（`RssFragment.onCreateView`：`swipeHost.addView(timeline, …)`），`onInterceptTouchEvent` 仅在 `|dx| > touchSlop && |dx| > |dy| * 1.5` 时接管（横向手势全部接管，即使已在首/末标签也吞掉，避免列表把横向滑动误判为行点击）；拖动时列表 1:1 跟手并轻微淡出（`DRAG_FADE = 0.22`），无相邻标签方向加 0.28 橡皮筋阻尼；松手按位移 `COMMIT_FRACTION = 0.18`（宽度 18%）或 `4×` 系统最小 fling 速度判定提交；提交后列表 140ms 滑出淡出（`OUT_MS`），数据绑定后 `finishTransition()` 以对侧 30% 偏移 200ms 减速滑入（`ENTER_MS`，`DecelerateInterpolator(2.2f)`，无回弹），未达阈值的短滑 180ms 回弹（`BACK_MS`）；`onDestroyView` 调 `swipeHost.reset()` 清理。
  - **标签栏选中动画（`RssTabStrip`）**：新增与手指联动的拖拽态——`beginDragTo(targetIndex)`、`dragTo(targetIndex, progress)`（芯片按进度线性插值于当前芯片与目标标签之间，文字颜色 `RssMotion.blendColor` 同步在选中/未选中间渐变；中途反向时以当前芯片位置重新锚定，不跳变）、`cancelDrag()`（220ms easeOutCubic 滑回选中标签并淡回文字色）、`checkedIndex()`；文字色动画重构为从各标签“当前颜色”到目标色的 180ms 过渡（`colorStartValues[]`），拖拽中途松手/tap 均连续衔接；`onLayout` 在拖拽期间不再覆盖芯片位置；提交时走既有 `onSelectionChanged(true)` 从当前芯片位置继续滑到目标。
  - **RssFragment 接线**：`setupSwipeTabs()` 监听 `RssSwipeHost.Listener`，`neighborTabIndex(direction)` 跳过 `TAB_SEARCH` 临时搜索标签，`canSwipe` 仅在存在相邻分类标签时为真；`loadData` 绑定数据后调用 `swipeHost.finishTransition()`；新增 `scrollTabIntoView(index, smooth)` 在切换后把选中标签滚入可视区（tap 与滑动都生效）。
  - **版本号点击检查更新**：`RssUpdate` 新增 `CheckCallback`（`ok / hasUpdate / tag / url`）与 `checkNow(ctx, cb)`（绕过 6 小时缓存与 60 秒失败节流，合并并发请求；公共抓取逻辑抽为 `startFetch(app)`，成功写缓存，失败保留旧缓存）；`RssSettingsActivity` 版本号改为可点击（`ColorStateList` 按下态 accent 色、10/4dp padding、contentDescription「版本 5.6.45，点击检查更新」），点击后显示「版本 5.6.45 · 检查中…」，结果：成功且有新版 → 显示/刷新「发现新版本 vX · 点击查看」提示 + Toast「发现新版本 vX」；成功且已最新 → 隐藏提示 + Toast「已是最新版本」；失败 → Toast「检查更新失败，请检查网络连接」；提示渲染抽取为 `applyUpdateHint(...)` 供自动检查与手动检查复用。
  - 版本号保持 **3074 / 5.6.45**（未提升）。
- 验证：
  - Unit50：新增 6 组断言（滑动宿主包裹/拦截/阈值与时长/滑入滑出无 overshoot；RssFragment 接线、跳过搜索标签、选中标签滚入、`finishTransition`；标签栏拖拽方法/颜色重构/`if (dragging) return;`；设置页版本号点击与三种结果文案；`RssUpdate.CheckCallback`/`checkNow`/`startFetch`/`deliverForce`）。**RESULT pass=1066 fail=0**（原 1058 项全部保持通过）。
  - Compare：`/tmp/cmp5645e` 重编译运行，`v50/*.jsonl` 逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，1080×2160，Android 11，2 源/12 篇，亮色）：
    - 首页 3 个标签「全部 (12) / 未分类 (6) / Tech (6)」：左滑 900→200（250ms）切到未分类，列表变为「综合 第1篇…」，选中芯片灰底 `(243,243,243)` 由 x 27–189 移到 244–421；右滑 200→900 切回全部，芯片回到 27–189。
    - 中途帧抓拍（1800ms 慢滑中 0.85s `screencap`）：芯片位于 x 89–254（两标签之间），列表内容同步左移，证实芯片/列表与手指联动。
    - 短滑 110px/500ms → 回弹不切换（仍 Tech，芯片回到 477–626）；边缘方向（全部上右滑、Tech 上左滑）被消费且**不再触发文章点击**（初版未吞掉该手势导致误开文章，已修复为横向手势一律接管）；纵向滑动 540,1600→540,900 后列表正常滚动到「Tech 第2篇」。
    - 设置页底部：版本号 bounds `[427,1691][653,1760]`（content-desc「版本 5.6.45，点击检查更新」）；点击后 `dumpsys window` 出现 Toast 窗口，Toast 药丸宽约 220px（对应 6 字「已是最新版本」），且 `shared_prefs` 的 `update_latest_tag=v5.6.43`、`update_checked_at` 更新为点击时刻，确认手动检查成功命中 GitHub Releases API 并区分了「已最新」与失败/发现新版分支（当前最新 Release 为 v5.6.43 < 5.6.45）。
    - 测试后已 `bash /tmp/v5645db.sh` 恢复设备数据库（2 源/12 篇全部未读、`last_error` 清空），切回亮色并 force-stop 应用。
    - 截图归档（`work/shots/v5645/` 新增）：`15_home_swipe_mid_drag.png`（慢滑中途：芯片位于两标签之间、列表跟手位移）、`16_home_swipe_next_tab.png`（滑动完成后切到未分类）、`17_settings_version_check_toast.png`（点击版本号后的「已是最新版本」Toast）。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,934,913 字节，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `d9161d05616068e9d89779fe5f933d88198cd493`，sha256 `81b776ca6c5d4333432da6b3b4c98690878f1befe1abc646ec820f7e7985cd3d`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 七十四、v5.6.45 主页横滑切换的新列表进入动画改为连续翻页式过渡（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第七轮）：「横向滑动时候，新列表进入的动画太快了，有点不够优雅，能不能优化一下，用更合适的方案」。原方案（第六轮）为两段式：旧列表 140ms 滑出屏幕并淡出 → 新列表数据绑定后从对侧 30% 宽度处 200ms 减速滑入并淡入；实测新列表从半屏位置「弹出」且节奏偏快，与手势不连贯。
- 新方案（`RssSwipeHost` 重写提交过渡，拖拽/提交判定/回弹逻辑保持不变）：
  - **冻结旧页**：提交瞬间把旧列表按当前画面 `View.draw` 生成 ARGB_8888 快照（ImageView 覆盖层，沿用松手时的位移与透明度），实时列表 `INVISIBLE`，加载器可在其下重新绑定新分类数据，旧行不会在中途闪烁。
  - **等待行绑定（有上限）**：松手后冻结页停在手指位置等待 `finishTransition()`（上限 `WAIT_CAP_MS = 200ms`，避免慢查询时卡住）；行一绑定即开始滑动，若超时则先滑，行到达后胶合到旧页尾缘。
  - **整体胶合翻页**：单个 `ValueAnimator` 同时驱动旧页快照（`startTx → ±W`）与新列表（`startTx ∓ W → 0`，紧贴旧页尾缘），像 ViewPager 一样两页无缝相随；时长按剩余距离缩放 `SLIDE_FULL_MS = 460ms`、钳制在 `[SLIDE_MIN_MS = 280ms, SLIDE_MAX_MS = 400ms]`（如拖 20% 宽 ≈ 368ms、拖 36% ≈ 294ms、轻甩 ≈ 400ms），插值为 `DecelerateInterpolator(1.8f)`，无回弹、无透明度突变；过渡期间吞掉触摸，避免误点新列表行。
  - **兜底**：若行在滑动结束后才到达（或快照失败），走 `startSettleIn()`：从 10% 宽偏移处 300ms 减速淡入（`SETTLE_MS = 300ms`），不再出现旧方案那种从 30% 处快速弹入。
  - **背景修正**：`swipeHost` 设 `RssColors.pageBg`（亮白 / 暗 `#1b1b1b`，`applyTheme()` 同步），拖拽或过渡中露出的区域不再透出根布局的灰条纹底（`activity_content_background`）。
  - 版本号保持 **3074 / 5.6.45**（未提升）。
- 验证：
  - Unit50：更新滑动宿主断言（`WAIT_CAP_MS = 200L`、`SLIDE_FULL_MS = 460f`、`SLIDE_MIN_MS = 280L`、`SLIDE_MAX_MS = 400L`、`SLIDE_DECELERATE = 1.8f`、`SETTLE_MS = 300L`、`postDelayed(waitCap, WAIT_CAP_MS);`、`startGlideSlide` 胶合滑动、`captureContent` / `ValueAnimator` / `finishTransition` 胶合、宿主 `pageBg` 背景等）；**RESULT pass=1066 fail=0**。
  - Compare：`/tmp/cmp5645f` 重编译运行，`v50/*.jsonl` 逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，1080×2160，Android 11，2 源/12 篇全未读）：用 `screencap` 原始帧（带设备时间戳）连续抓帧分析过渡：
    - 亮色（全部 → 未分类，820→520 / 400ms 拖动）：松手后 331ms 滑动（`460×0.7`），中途帧新页标题 bounds 从 `[422,786]`（新页 tx +368，旧页尾缘同位置，接缝处像素纯白 `(255,255,255)` 无灰缝、无灰底）→ `[126,490]` → `[60,424]` → 稳态 `[54,418]`，旧页与新页全程贴合，无空白/弹出帧。
    - 暗色（`cmd uimode night yes`）：同样操作，露出区域始终 `(27,27,27)`（`#1b1b1b`），中途帧新页标题 `[608,972]` → `[234,598]` → `[74,440]` → `[52,418]`，无白闪，滑动约 300–330ms。
    - 短拖 700→830 → 回弹不切换（芯片仍在 `[244,421]`，列表恢复稳态）；首/末标签边缘方向滑动仍被消费且不触发文章点击；纵向滚动不受影响（上轮结论保持）。
    - 测试后已 `bash /tmp/v5645db.sh` 恢复设备数据库（2 源/12 篇、已读数 0、`last_error` 清空），切回亮色并 force-stop 应用。
    - 截图归档（`work/shots/v5645/`）：`18_home_swipe_page_slide_mid.png`（亮色翻页中帧：旧页左侧留白 + 新页紧贴尾缘进入）、`19_home_swipe_page_slide_mid_dark.png`（暗色同态）。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,939,009 字节，证书 `CN=SmartisanReaderRSS` SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `6a609229143ceadafe10e998be41326b0d850274`，sha256 `178bbc15793708922c4992b72574170ffb75d27a4d6257b73caad86825c554ce`）。按要求未提交、未推送 GitHub（`smartisan-reader-rss` 仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 七十五、v5.6.45 横滑宿主保持透明：恢复顶栏阴影与底层纹理（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第八轮）：「不行，不能把顶栏阴影和底层纹理去掉」。第七轮为遮住拖动/过渡时露出的根布局灰条纹底，给 `RssSwipeHost` 设置了不透明 `RssColors.pageBg`，结果把 `fragment_explorer` 根布局的 `activity_content_background`（平铺 `stripes_background` 纹理）与 `title_bar_shadow`（15dp 顶栏阴影）一并盖掉。
- 修复：`RssFragment.onCreateView` 与 `applyTheme()` 中移除 `swipeHost.setBackgroundColor(RssColors.pageBg(...))`（宿主保持透明，不再在任何状态/主题下给宿主上不透明底色），注释注明须保留条纹纹理与顶栏阴影；`RssSwipeHost` 自身不带背景色，拖动/翻页露出的区域直接透出根布局纹理与阴影。`timeline`、快照 `View.draw` 位图（透明像素）也透出同一背景。其余（滑动判定、胶合翻页、时长、标签联动）不变。
- 版本号保持 3074 / 5.6.45（未提升）。
- 验证：
  - Unit50：宿主断言改为 `!frag.contains("swipeHost.setBackgroundColor(")` 并保留包裹/接线断言；**RESULT pass=1066 fail=0**。
  - Compare：`/tmp/cmp5645g` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，2 源/12 篇全未读）：
    - 亮色慢拖（800→380 / 1500ms，0.7s 抓帧）：旧页右缘 x=809，露出区 x>809 立即显示条纹纹理 `(240,240,240)`，顶栏阴影自 y=330 `(228,228,228)` 渐变到 y=380 `(241,241,241)`，与原始主页（`shots/before_home.png` 同类像素 `(229)→(241)`）一致；选中芯片位于两标签之间 `[86,251]`。
    - 翻页提交（820→520 / 400ms，原始帧带时间戳）：拖动中露出区右缘为纹理+阴影 `(241,240)`；松手后新页胶合进入并最终切到下一标签（芯片稳态 `[477,626]`），无白闪、无弹帧。
    - 暗色（`cmd uimode night yes`）：露出区为暗色纹理 `(27,27,27)/(28,28,28)`，顶栏阴影 y=330 `(48,48,48)` → y=380 `(28,28,28)`；切回亮色。
    - 测试后已 `bash /tmp/v5645db.sh` 恢复数据库（2 源/12 篇、已读 0、`last_error` 清空）并 force-stop 应用。
    - 截图归档：`20_home_swipe_exposed_texture_shadow.png`（亮色拖动中露出纹理+顶栏阴影）、`21_home_swipe_exposed_texture_shadow_dark.png`（暗色同态）。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,939,009 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `e54d159e708a827ad4259d13b470348e8d067187`，sha256 `c95091a237808e13683442b19f25d8711ecf04a7f1b0c7862d25b6c837f37b7c`）。按要求未提交、未推送 GitHub（仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 七十六、v5.6.45 移除主页横滑切换标签交互（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第九轮）：「效果不好，把横划列表切换标签的交互去掉吧」。撤回第六～八轮加入的主页列表横向滑动切换标签整套实现（原点击标签栏切换及标签栏选中动画保留），设置页点击版本号检查更新保留。
- 改动：
  - 删除 `rss_src/com/smartisan/reader/rss/RssSwipeHost.java`。
  - `RssFragment`：删除 `swipeHost` 字段、`setupSwipeTabs()`、`neighborTabIndex()`；`timeline` 恢复直接 `((ViewGroup) root).addView(timeline, lp)` 挂在 `fragment_explorer` 根布局（`BELOW explorer_header_scrollview`），不再套滑动宿主；`loadData` 移除 `swipeHost.finishTransition()`，`onDestroyView` 移除 `swipeHost.reset()`；删除多余 `FrameLayout` import。保留 `scrollTabIntoView()`（点击标签时把选中标签滚入可视区）。
  - `RssTabStrip`：删除横滑联动拖拽态 `beginDragTo / dragTo / cancelDrag / checkedIndex / applyDragColors / dragging / dragFrom / dragTo / dragTargetIndex` 及 `onLayout` 拖拽分支；保留标签点击的 220ms 芯片滑动、180ms 文字渐变（`colorStartValues` 从当前颜色过渡）与按压动效。
  - 版本号保持 **3074 / 5.6.45**（未提升）。
- 验证：
  - Unit50：滑动宿主/拖拽相关断言替换为移除断言（`RssSwipeHost.java` 不存在、`frag` 不含 `RssSwipeHost/swipeHost/setupSwipeTabs/neighborTabIndex/finishTransition`、`timeline` 直接挂根布局、`RssTabStrip` 不含 `beginDragTo/cancelDrag/dragTo/applyDragColors/dragging/checkedIndex` 且保留 `onSelectionChanged/colorStartValues`）；**RESULT pass=1062 fail=0**。
  - Compare：`/tmp/cmp5645h` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，2 源/12 篇全未读）：首页 3 标签「全部 / 未分类 / Tech」，大横滑 900→200 不再切换标签（无滑动宿主，走原生列表行为）；点击「Tech」标签后选中芯片移到 `[477,626]`、列表切换为 Tech 文章；纵向滑动正常滚动；切回后已恢复数据库（2 源/12 篇、已读 0、`last_error` 清空）、亮色并 force-stop。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,930,817 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `769947565559749d845e849a8fbfb95785559657`，sha256 `33cc224946c7122fa4bc0d32696b04bb6a94d89e436e0206545e8c1be05cf281`）。按要求未提交、未推送 GitHub（仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 七十七、v5.6.45 订阅源主页纯色封面去掉黑色渐变遮罩，文字颜色自适应（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第十轮）：「当背景为纯色的时候，不用加黑色渐变遮罩了」（附截图，浅色纯色封面上仍压着底部黑渐变）。
- 改动（`rss_src/com/smartisan/reader/rss/RssFeedDialog.java`）：
  - `bindHeader()` 无图分支：`scrim.setVisibility(View.GONE)`（有图分支保持 `VISIBLE`），纯色封面整块平铺，不再压底部黑渐变；标题与副标题仍显示在纯色上。
  - 新增 `styleMasthead(boolean overPhoto)` 统一封面文字样式：
    - 有照片：白字 + 墨色投影（原样式不变）；
    - 纯色且 `RssColors.luminance(fallbackTint) > 0.35`（遠州鼠 / 石竹 / 枯草 / 柳煤竹茶 / 錆青磁）：标题 `0xdd000000`、副标题 `0x99000000` 深墨字，去掉投影；
    - 纯色且更暗（落栗 / 蘇芳 / 鳩羽紫）：标题 `#ffffff`、副标题 `0xd9ffffff` 白字，去掉投影。
  - 类注释与构建处注释同步为「纯色封面无遮罩、浅底墨字/深底白字」。
  - 版本号保持 **3074 / 5.6.45**（未提升）。
- 验证：
  - Unit50：`photo-less cover` 断言改为 `scrim.setVisibility(View.GONE);` + `styleMasthead` 存在、墨/白两分支与亮度阈值；**RESULT pass=1062 fail=0**。
  - Compare：`/tmp/cmp5645i` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，订阅管理 → Tech 测试源 → 查看主页，源内 6 篇均无图）：
    - 深色纯色（蘇芳 `(179,94,89)`）：封面 y300–640 每行采样一致、无渐变；标题白字像素带 y468–531（7135 px）、副标题 y568–596 亮像素正常。
    - 浅色纯色（柳煤竹茶 `(167,171,134)`，luminance≈0.40）：封面 y340–640 恒为 `(167,171,134)` 无渐变；标题最暗 `(22,23,18)`（≈`0xdd000000` 合成），副标题最暗 `(67,68,54)`，对比清晰；右上关闭圆盘仍在。
    - 多次重开抽样命中 遠州鼠/石竹/枯草/柳煤竹茶/錆青磁 与 落栗/蘇芳/鳩羽紫 共 7 种色调，无截图异常。
    - 测试仅打开弹窗未改数据：DB 复核 2 源 / 12 篇 / 已读 0 / `last_error` 全空，亮色，已 force-stop。
    - 截图归档：`shots/v5645/22_feed_sheet_solid_no_scrim.png`（蘇芳深底白字，无遮罩）、`23_feed_sheet_solid_no_scrim_ink.png`（柳煤竹茶浅底墨字，无遮罩）。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,930,817 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `70a0717d2578754d0710f0b2f45e006c348a15e1`，sha256 `848dc413e2ad5202322eb95b103555792dc5a5b29671bae5fffd060a4de75f28`）。按要求未提交、未推送 GitHub（仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 七十八、v5.6.45 纯色封面圆角白边根治 + 复核无渐变遮罩（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第十一轮）：「纯色背景上还是有渐变遮罩，四周还有一点白边」（真机截图 1272×2772，卡片内封面顶部 (179,94,89)=蘇芳，自 y≈506 单调渐暗至底 (25,15,16)）。
- 排查：
  - 渐变：当前源码无图分支已是 `scrim.setVisibility(View.GONE)`（第十轮），交付包 `classes3.dex` 含 `styleMasthead`；用户截图的封面「纯色 + 底部黑渐变」特征只可能来自第十轮之前的旧 APK（版本号相同 3074/5.6.45 无法从界面分辨，疑似设备上运行的仍是旧包/未成功覆盖）。
  - 白边：真实存在。`card.setClipToOutline(true)` 圆角裁剪的抗锯齿像素与卡片背景白（`sheetBg`）混合，纯色封面顶部两圆角出现一圈偏亮像素（用户截图实测如 `(164,128,128)`、`(211,156,161)`）。
- 修复（`rss_src/com/smartisan/reader/rss/RssFeedDialog.java`）：
  - 新增内部类 `SheetBackdrop extends Drawable`：两段式圆角卡片背景——顶部 `dp(158)` 涂封面底色（顶部两角圆角，直接对窗口 dim 背景做 AA），其余涂 `sheetBg`（底部两角圆角，与上段重叠 1px 无接缝）；`setTopColor()` 触发 `invalidateSelf()`，`getOpacity()` 返回 `TRANSLUCENT`。
  - `buildUi()`：class card 背景由 `GradientDrawable` 改为 `cardBg = new SheetBackdrop(dp(14), dp(158), fallbackTint, RssColors.sheetBg(activity))`；`coverBox` 背景改为 `Color.TRANSPARENT`（封面底色由卡片背景顶段提供，去掉一层白色垫底）。
  - `bindHeader()`：无图分支 `cardBg.setTopColor(fallbackTint)`；有图分支 `cardBg.setTopColor(RssColors.sheetBg(activity))`（保持有图时原行为）；`scrim` 仍为无图 GONE / 有图 VISIBLE，`styleMasthead()` 不变。
  - 版本号保持 **3074 / 5.6.45**（未提升）。
- 验证：
  - Unit50：圆角卡片断言更新为 `SheetBackdrop` 创建/两处 `setTopColor`/`coverBox` 透明/类存在；**RESULT pass=1062 fail=0**。
  - Compare：`/tmp/cmp5645j` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，订阅管理 → Tech 测试源 → 查看主页）：
    - 落栗 `(147,129,109)` 深色：封面 y340–640 恒色无渐变；白字 7221 px；顶部/两侧边缘与左上圆角扫描无偏亮像素（y=205 为 `(133,133,133)` 正常 AA 与窗口灰混合）。
    - 錆青磁 `(184,211,202)` 浅色：恒色无渐变；标题最暗 `(25,28,27)`（`0xdd000000` 墨字）、副标题 `(74,84,81)`；周边扫描仅右上关闭圆盘描边 7 px 属按钮自身。
    - 有图回归：临时起本地 HTTP 提供 800×480 蓝色图并给文章 1 设 image，打开主页照片铺满封面、底部 scrim 正常（y220 `(49,105,165)` → y635 `(8,32,27)`），圆角正常；测试后已还原 `image=''`、停服务并 force-stop；DB 复核 2 源 / 12 篇 / 已读 0 / 无图 / `last_error` 全空，亮色。
    - 截图归档：`shots/v5645/24_feed_sheet_solid_no_scrim_rimfix_dark.png`（落栗）、`25_feed_sheet_solid_no_scrim_rimfix_ink.png`（錆青磁）、`26_feed_sheet_photo_cover_after_rimfix.png`（有图回归）。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,934,913 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `b53592633febd40ced39ef355aced59633b57df7`，sha256 `a8a1e415ee38aa3a9f3b0a1b79f916a1edc252dbf76b862d9af1affe03765661`）。按要求未提交、未推送 GitHub（仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 七十九、v5.6.45 纯色封面恢复「白字＋淡墨投影」（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第十二轮）：「纯色封面：白字＋淡墨投影，前面被你去掉了」— 撤销第十轮在纯色封面上的「浅底墨字 / 深底白字、去投影」自适应方案。
- 改动（`rss_src/com/smartisan/reader/rss/RssFeedDialog.java`）：
  - `styleMasthead(boolean overPhoto)` 改为无参 `styleMasthead()`：标题 `Color.WHITE` + `setShadowLayer(dp(6), 0, dp(1), 0x66000000)`，副标题 `0xccffffff` + `setShadowLayer(dp(5), 0, dp(1), 0x66000000)`；照片封面与纯色封面统一，删除 `RssColors.luminance(fallbackTint)` 阈值分支与墨字样式。
  - `bindHeader()` 两分支均调用 `styleMasthead()`；类注释与无图分支注释同步为「白字＋淡墨投影，和照片封面一致」。
  - 其余保持不变：无图 `scrim` 仍为 `GONE`，`cardBg.setTopColor(fallbackTint)`（`SheetBackdrop` 无白边），有图分支照旧。
  - 版本号保持 **3074 / 5.6.45**（未提升）。
- 验证：
  - Unit50：断言改为无参 `styleMasthead()`、白字+两条投影 layer，且不含墨字/清零投影分支；**RESULT pass=1062 fail=0**。
  - Compare：`/tmp/cmp5645k` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，订阅管理 → Tech 测试源 → 查看主页）：
    - 石竹 `(241,196,190)` 浅色纯色：封面 y300–630 恒色无渐变；白色文字行 y468–585（标题+副标题），标题带周围投影暗像素 2768 px；边缘扫描仅 y=641 白色列表起点正常。
    - 数据复核 2 源 / 12 篇 / 已读 0 / `last_error` 空，亮色，已 force-stop。
    - 截图归档：`shots/v5645/27_feed_sheet_solid_white_shadow_ink.png`。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,934,913 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `a32689f2491d0b9edf697780aeda8b1d0806fb0d`，sha256 `4ef730efdf1e47ff58cac96aba081d2ef82b18dafa20d5c39d5e827135b2a871`）。按要求未提交、未推送 GitHub（仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 八十、v5.6.45 封面标题淡墨投影不再被裁切（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第十三轮）：「淡墨投影需要优化一下，边缘有裁切」。
- 根因：`textBox`（`LinearLayout`，`WRAP_CONTENT` 底部对齐）默认 `clipChildren=true`，`paddingTop` 仅 8dp、`paddingBottom` 13dp；实测截图里副标题底（y≈596）下方投影在 y=604 处行计数骤降为 0（硬裁切），标题上方阴影上沿也接近文本框顶部边界。标题/副标题的 `shadowLayer(dp(6)/dp(5), 0, dp(1))` 模糊半径需要超出文字行上下各约 16dp。
- 改动（`rss_src/com/smartisan/reader/rss/RssFeedDialog.java`）：
  - `textBox.setPadding(dp(18), dp(16), dp(18), dp(13))`（顶部留白 8→16dp；文本框为 `WRAP_CONTENT` + `Gravity.BOTTOM`，加高只向上扩展，文字位置不变）。
  - `((LinearLayout) textBox).setClipChildren(false); ((LinearLayout) textBox).setClipToPadding(false);` 允许投影绘制到文本框范围之外（封面内仍有余量，卡片圆角裁剪距离很远，不会溢出）。
  - 其余样式（白字＋淡墨投影、无图 scrim GONE、`SheetBackdrop` 圆角）不变。版本号保持 **3074 / 5.6.45**。
- 验证：
  - Unit50：新增 `textBox.setPadding(dp(18), dp(16), dp(18), dp(13))`、`((LinearLayout) textBox).setClipChildren(false)`、`setClipToPadding(false)` 断言；**RESULT pass=1062 fail=0**。
  - Compare：`/tmp/cmp5645l` 重编译运行，`v50/*.jsonl` 逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，期间模拟器被系统重启，已重新冷启动 rss30、重装包、恢复测试库并修正 uid=10132 属主与 `last_error`）：
    - 落栗 `(147,129,109)`：阴影行 y465–607，底部 604→607 计数 111→73→38→1 平滑衰减（旧版在 604 硬切归零）。
    - 柳煤竹茶 `(167,171,134)`：阴影 y463–608，顶部 463 起 4→15→95 渐入、底部 604→608 230→191→109→71→39 平滑收尾；白字 7104 px；封面恒色无渐变。
    - 截图归档：`shots/v5645/28_feed_sheet_solid_shadow_nocut.png`；DB 复核 2 源 / 12 篇 / 已读 0 / `last_error` 空，已 force-stop。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,934,913 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `32b4f9296e22fc21875c26a473d4afdb71c9593e`，sha256 `3b90a29080b3abd1cb2b91c8ee891e45b42195133fd1ba4f33ec2fdede6468b8`）。按要求未提交、未推送 GitHub（仓库与 Release 仍停在 v5.6.43 / `b6299d3`）。

## 八十一、v5.6.44–v5.6.45 同步 GitHub 并发布 Release v5.6.45（2026-12-21）

- 用户确认（第十四轮）：「OK，同步到github吧」。
- 同步内容（`smartisan-reader-rss` 仓库，基线 `b6299d3` / v5.6.43）：
  - `rss_src/`：以 `work/rss_src` 全量同步（37 个 Java 文件；修改 RssAdapter / RssArticleActivity / RssBus / RssColors / RssDialog / RssDialogs / RssFragment / RssManageActivity / RssSettingsActivity / RssStore / RssTabStrip / RssUpdate，新增 `RssFeedDialog.java`；`diff -rq` 确认与开发目录一致，无横滑宿主 / 拖拽态残留）。
  - `overlay/apktool.yml`、`overlay/AndroidManifest.xml`：版本号 3072 / 5.6.43 → **3074 / 5.6.45**。
  - `eval/report.md`：同步至第八十节（新增第六十八～八十节）；`eval/README.md`：版本范围更新为 v5.3–v5.6.45，章节表追加第六十八～八十节。
  - `CHANGELOG.md`：头部当前版本更新为 5.6.45 / 3074；新增 `v5.6.45 / 3074`（媒体主页弹窗、随机传统色纯色封面无遮罩无白边、白字＋淡墨投影、胶囊晕影与按压动效、按源刷新分页、本源上下篇、宿主校验、点击版本号检查更新）与 `v5.6.44 / 3073`（内部迭代版：独立内容页与按源作用域）两节。
  - `README.md`：版本徽章 / 下载文件名 / 对比表（新增「订阅源主页」行）/ 功能特性（订阅管理「查看主页」入口、订阅源主页、设置页版本号点击检查更新、关于卡片 5.6.45）/ 界面预览（新增媒体主页三图）/ 构建产物名（`锤子阅读-RSS版-5.6.45.apk`）/ rss_src 37 个文件 / 仓库结构（RssFeedDialog.java、report 范围 v5.3–v5.6.45）/ 当前版本 v5.6.45（3074）与近期亮点。
  - `screenshots/`：新增 `v5644/`（订阅源菜单、独立列表、源内文章、刷新后列表 4 张）与 `v5645/`（`feed_menu_view_home.png`、`article_menu_view_home.png`、`settings_version_check.png`、`feed_home_photo_cover.png`、`feed_home_solid_light.png`、`feed_home_solid_dark.png` 6 张，均 1080×2160）。
- 提交与发布：
  - commit `ec0995b`：`release: 同步 v5.6.44–v5.6.45（新增订阅源「媒体主页」弹窗：封面报头/随机传统色纯色封面/胶囊操作栏/本源文章列表与上下篇作用域；设置页点击版本号检查更新）`（68 个对象，18 文件改 811 行 + 新增 RssFeedDialog.java 与截图）。
  - tag `v5.6.45`（annotated，`v5.6.45 / 3074`）已推送；`main` `b6299d3..ec0995b` 已推送。
  - GitHub Release：`https://github.com/BBBBQAQ/smartisan-reader-rss/releases/tag/v5.6.45`（标题「锤子阅读 · RSS 版 v5.6.45」，Latest），资产 `smartisan-reader-rss-5.6.45.apk`（19,934,913 字节，sha1 `32b4f9296e22fc21875c26a473d4afdb71c9593e`，sha256 `3b90a29080b3abd1cb2b91c8ee891e45b42195133fd1ba4f33ec2fdede6468b8`，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变）；Release 说明含 v5.6.45 / v5.6.44 改动、校验与回归（Unit50 pass=1062 fail=0、Compare 字节一致）。

## 八十二、v5.6.45 主题切换加入「开灯/关灯」柔和过渡（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第十五轮）：「主题切换能不能加一个细腻有质感的切换效果，类似开灯关灯的柔和过渡感觉，现在切换的时候太闪了」。
- 根因：此前主题切换（`RssTheme.refreshInPlace` → `rebuildPageKeepingScroll` / `refreshHome`）在同一帧内替换整套配色并刷新系统栏，浅/深底色从 234 级直接跳到 45 级，单帧硬切，视觉上即「闪一下」。
- 改动：
  - 新增 `rss_src/com/smartisan/reader/rss/RssThemeTransition.java`：`play(activity, toNight, applyNew, onEnd)` 先 `decor.draw(canvas)` 冻结旧画面快照（ARGB_8888），同步执行 `applyNew` 在原 Activity 内换好新主题，再把旧快照以 `ImageView` 叠在 `content` 最上层，由 `ValueAnimator`（`DURATION_MS = 480L`，线性插值）驱动：
    - 旧快照透明度 `1 - easeInOutCubic(t)` 淡出，新主题自下而上显现（溶解式交叉过渡）；
    - 中间叠一层半正弦亮度纱（`sin(πt)`）：变暗时黑色 `DIM_PEAK = 0.18f`（如关灯），变亮时暖白 `WARM_COLOR = 0xfffff1d8`、`WARM_PEAK = 0.12f`（如开灯），两端为 0 不改变首尾帧；
    - 过渡层 `setClickable(true)` 吞掉中途触摸；结束（含取消）时 `frame.setImageDrawable(null)`、`content.removeView(layer)`、`snap.recycle()`，再回调 `onEnd` 切换 `RssSystemBars` 系统栏图标；
    - `WeakHashMap<Activity, Veil> RUNNING` 保证快速连点时先取消旧过渡（`anim.removeAllListeners()` 后立即 `finish`，旧 `onEnd` 也执行），不叠加多层快照、不泄漏。
  - `RssMotion` 新增 `easeInOutCubic(t)`（前段缓起、中段加速、尾段缓收的 S 曲线）。
  - `RssSettingsActivity`：`showPage(int restoreY)` 委托 `showPage(restoreY, true)`，新增 `showPage(restoreY, applyBars)`；新增 `rebuildPageWithThemeTransition()`：记录滚动位置 → `RssThemeTransition.play(...)` 内 `showPage(y, false)` + `RssPrefs.noteThemeApplied` + `refreshAsyncLabels()`，结束时 `RssSystemBars.apply(this, RssColors.settingsBg(this))`。主题分段点击处改走该方法；`rebuildPageKeepingScroll()` 保留给同主题重建（如提示条保存）。
  - `RssTheme`：`refreshInPlace` 设置页分支改调 `rebuildPageWithThemeTransition()`；首页分支改用 `RssThemeTransition.play(act, toNight, () -> { refreshHome(act, false); RssPrefs.noteThemeApplied(act); }, () -> RssSystemBars.apply(act))`；`refreshHome(activity)` 拆为 `refreshHome(activity, applyBars)`。版本号保持 **3074 / 5.6.45**。
- 验证：
  - Unit50：更新「v5.6.27 theme helper refreshes pages in place」断言，新增 4 组 v5.6.45 断言（过渡类结构与快照/回收/取消逻辑、`easeInOutCubic` 两段式、设置页与首页调用点）；**RESULT pass=1066 fail=0**（备份 `Unit50.java.bak5645m`）。
  - Compare：`/tmp/cmp5645m` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，`animator_duration_scale=10` 放慢 10 倍连拍 26 帧，测后恢复 1.0）：
    - 设置页 浅→深：平均亮度 234.4 → 231.6 → 225.4 → 215.5 → 207.1 → 196.7 → 178.7 → 160.3 → 139.1 → 120.7 → 102.3 → 84.5 → 68.6 → 45.3，单调平滑无过冲、无闪白/闪黑；中间帧（`29_theme_transition_light_to_dark_mid.png`）可见旧浅色快照与新深色界面半透明叠影；终帧背景深色、「深色」分段选中、状态栏图标转白。
    - 设置页 深→浅：45.3 → 48.5 → 52.6 → 57.6 → 64.6 → 71.9 → 83.4 → 98.0 → 113.3 → 134.7 → 157.1 → 175.9 → 193.3 → 234.2，单调上升；中段帧 R−B 由 −7.4 基线抬升约 +5.5，符合暖白纱 `WARM_PEAK` 叠加；终帧回到浅色（`30` 为深→浅中间帧，`31_settings_dark.png` 为深色终态）。
    - 快速连点 深→浅→深（间隔 0.12s）：无崩溃（`AndroidRuntime:E` 无 FATAL），结束画面与单次切到深色逐字节一致（md5 `05d63034…`），无残留遮罩。
    - 首页：设置页切深色后返回首页，`syncTheme` → `refreshInPlace` 首页分支同样以溶解过渡从浅色首页（233）单调过渡到深色首页（74→44.6），终态标题栏/列表/状态栏均为深色（`32_home_dark.png`）。
    - 截图归档：`shots/v5645/29_theme_transition_light_to_dark_mid.png`、`30_theme_transition_dark_to_light_mid.png`、`31_settings_dark.png`、`32_home_dark.png`。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,934,913 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `399c6504764dce0e77f02405050ac52d7338967f`，sha256 `c6caaec4974ee14775bd1f91ab692d1fa6051474fe9522b92dd09967c7d7d32d`）。按要求未提交、未推送 GitHub（仓库仍停在 `53e13f0` / Release v5.6.45）。

## 八十三、v5.6.45 主题过渡二次调优：更舒缓、更顺滑（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第十六轮）：「可以调得更舒缓顺滑一些」。
- 调整思路：时长加长、曲线两端与中段都更柔和、亮度纱峰值再压低。
  - `RssThemeTransition`：`DURATION_MS` 480 → **700L**；`DIM_PEAK` 0.18 → **0.12f**；`WARM_PEAK` 0.12 → **0.08f**；快照淡出曲线由 `RssMotion.easeInOutCubic(t)` 改为 `RssMotion.smootherstep(t)`。
  - `RssMotion` 新增 `smootherstep(float t) = x³(x(6x−15)+10)`（Perlin smootherstep）：首尾速度与加速度同时为 0（起步、落定无速度突变，也就没有加加速度顿挫），中点峰值斜率约 1.875，比三次曲线的 3.0 低约 37%，运动更均匀从容；保留 `easeInOutCubic` 不动。版本号保持 **3074 / 5.6.45**。
- 验证：
  - Unit50：更新 4 条常量/曲线断言，并新增「smootherstep is a calm S-curve on [0, 1]」运行时数值断言（首尾 0/1、中点 0.5、对称性、中点斜率低于三次曲线、单调）；**RESULT pass=1067 fail=0**（备份 `Unit50.java.bak5645n`）。
  - Compare：`/tmp/cmp5645n` 重编译运行，`v50/*.jsonl` 逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，重装新包，`animator_duration_scale=10` 放慢连拍 32 帧，测后恢复 1.0）：
    - 设置页 浅→深：234.2 → 232.3 → 228.6 → 223.9 → 219.8 → 212.8 → 203.6 → 192.1 → 178.5 → 168.4 → 157.6 → 141.8 → 127.9 → 118.8 → 107.6 → 99.8 → 90.3 → 79.5 → 69.9 → 45.3，单调下降，过渡帧数由旧版 12 帧增至 18 帧，两端步进更小（起步 1.9、收尾 ~5 级/帧）；终帧与切换前深色页逐值一致（45.3/47.3/51.9）。
    - 设置页 深→浅：45.3 → 46.3 → 48.7 → 51.9 → 55.2 → 62.9 → 70.0 → 78.0 → 87.0 → 98.1 → 115.3 → 124.8 → 137.9 → 150.1 → 162.2 → 174.3 → 186.4 → 197.1 → 205.8 → 234.2，单调上升；中段仍可见轻微暖调，峰值更淡。
    - 中间帧（`33_theme_transition_v2_light_to_dark_mid.png`、`34_theme_transition_v2_dark_to_light_mid.png`）为柔和叠影；无 FATAL 日志；截图归档 `shots/v5645/33`、`34`。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,934,913 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `5ade8431b17999fce5bd23c8d8706092110706dc`，sha256 `7f72befb58af4d2048070f7a04f5810e148b1c034b79b12b7ace082ebab62e34`）。按要求未提交、未推送 GitHub（仓库仍停在 `53e13f0` / Release v5.6.45）。

## 八十四、v5.6.45 主题过渡回退到第十六轮前的版本（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第十七轮）：「改回上一版吧」——撤回第十六轮的舒缓调优（700ms / smootherstep / 暗纱 0.12 / 暖纱 0.08），恢复第十五轮交付的过渡参数。
- 回退内容：
  - `RssThemeTransition`：`DURATION_MS` 700 → **480L**；`DIM_PEAK` 0.12 → **0.18f**；`WARM_PEAK` 0.08 → **0.12f**；淡出曲线 `RssMotion.smootherstep(t)` → **`RssMotion.easeInOutCubic(t)`**；类注释恢复原描述。
  - `RssMotion`：删除第十六轮新增的 `smootherstep(float t)` 方法（`easeInOutCubic` 保留）。
  - 其余（快照溶解、半正弦亮度纱、连点取消、系统栏延迟切换、设置页与首页两处接入）与第十五轮一致。版本号保持 **3074 / 5.6.45**。
- 验证：
  - Unit50 恢复至 `Unit50.java.bak5645n` 并运行：**RESULT pass=1066 fail=0**。
  - Compare：`/tmp/cmp5645o` 重编译运行，`v50/*.jsonl` 逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，重装回退包，`animator_duration_scale=10` 放慢连拍 26 帧，测后恢复 1.0）：设置页 深→浅 45.3 → 47.2 → 52.0 → 57.6 → 62.6 → 70.6 → 79.8 → 91.3 → 105.5 → 121.7 → 145.1 → 167.1 → 188.9 → 234.2，约 12 帧过渡（与第十五轮一致），单调平滑，无 FATAL，终态浅色。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,934,913 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；因重新打包 dex/zip 时间戳，sha1 `15cb3e5955a176e48b19380e137a71fdcfbfd276`，sha256 `588ae31e1a5da39409c41214e84a05a3a55662d4a15a045a82fc7750b290c029`，代码与第十五轮产物等价）。按要求未提交、未推送 GitHub（仓库仍停在 `53e13f0` / Release v5.6.45）。

## 八十五、v5.6.45 主题切换改为「按钮先到位、主题随后舒缓变化」（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第十八轮）：「深浅色切换的时候，按钮切换和主题切换感觉按钮慢一拍，有没有优化的方案，能不能异步处理，按钮先切过去，然后主题再舒缓变化？」
- 根因：
  1. 过渡快照在 `showPage()` 重建之前拍摄，冻结的是「旧配色 + 旧选中态」；点击后按钮高亮只在旧快照淡出的过程中逐步透出，因此看起来慢一拍。
  2. 点击回调里同步执行 `setThemeMode()`（`commit()` 同步落盘）+ 全屏软件快照 + `buildPage()` 整页重建，全部在点击那一帧内完成，首帧响应被拖后。
- 改动：
  - `RssSettingsActivity` 主题分段点击：
    - 先 `for (j) styleOption(themeOpts[j], j == idx);` 立即翻转胶囊选中态（此时仍是旧配色，未改主题），再 `RssPrefs.setThemeMode(...)`；
    - 夜间标志未变（如浅色 → 跟随系统且系统为浅色）只 `noteThemeApplied` 返回，不触发过渡；
    - 夜间标志改变则调用新方法 `scheduleThemeTransition()`，不再同步调用 `rebuildPageWithThemeTransition()`。
  - 新增 `RssSettingsActivity.scheduleThemeTransition()` + 字段 `themeTransitionPending`：通过 `decor.getViewTreeObserver().addOnPreDrawListener` 在下一帧绘制前移除监听并 `decor.post(work)`，把「快照 + 整页重建 + 启动溶解」排到该帧绘制之后的消息里；另有 `decor.postDelayed(work, 64L)` 兜底（无绘制时也能执行），`themeTransitionPending` 保证两条路径只跑一次；取消/快速连点时新点击直接复用待执行任务，按最新选中态重建。
  - `RssThemeTransition.play` 不变（480ms、`easeInOutCubic`、暗纱 0.18、暖纱 0.12、连点取消、结束时切系统栏）；因快照拍摄时胶囊已翻转，旧配色冻结帧里就是新选中态，整个溶解过程中胶囊位置保持不动，只有配色在变。
  - `RssPrefs.setThemeMode`：`commit()` → `apply()`，内存值同步可读（紧随其后的重建读取不受影响），磁盘写入移出 UI 线程。
  - 说明：View 树的创建/挂载仍必须在主线程，未做跨线程建页；本方案是把重建移出点击帧、让按钮翻转帧先上屏，并把落盘改为异步。版本号保持 **3074 / 5.6.45**。
- 验证：
  - Unit50：新增两条断言（胶囊先翻转且 `styleOption` 在 `setThemeMode` 之前、`scheduleThemeTransition`/`OnPreDrawListener`/`decor.post(work)`/`postDelayed(work, 64L)`/`themeTransitionPending`；`setThemeMode` 使用 `apply()`）；**RESULT pass=1068 fail=0**（备份 `Unit50.java.bak5645o`）。
  - Compare：`/tmp/cmp5645p` 重编译运行，`v50/*.jsonl` 逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，重装新包，`animator_duration_scale=10` 放慢连拍 26 帧，测后恢复 1.0；逐帧采样 (540,473)=浅色格、(844,473)=深色格、(540,700)=页面背景）：
    - 浅→深：过渡开始前第一帧 f13 即 浅色格 `f0f1f4`（已取消）/ 深色格 `4067cc`（已选中）/ 背景 `f2f3f5`（仍浅色）→ 胶囊先翻转；随后 f14–f25 深色格始终为蓝色（`3f65c9`…`385caf`），背景由 `f2f3f5` 平滑降至暗色，终帧 深色格 `4470d4` / 背景 `121212`。截图 `shots/v5645/35_theme_pill_flips_first_light.png`。
    - 深→浅：第一帧 f13 即 浅色格 `4470d4`（已选中）/ 深色格 `333333`（已取消）/ 背景 `121212`（仍深色），随后背景平滑升到 `f2f3f5`。截图 `shots/v5645/36_theme_pill_flips_first_dark.png`。
    - 同色系（浅色→跟随系统，系统为浅色）：仅按钮翻转不触发过渡，无异常。
    - 快速连点 深→浅→深（0.12s 间隔）：无 FATAL，终态截图与单次切深色 md5 完全一致（`00d774c2…`）。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,934,913 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `f8e289a47d5bb06bac6c5c6f354e0d8898c3b74f`，sha256 `8e63cd29ffccf340ec8156d4e487a0194764733d31f369d9bba3f48c310bfa98`）。按要求未提交、未推送 GitHub（仓库仍停在 `53e13f0` / Release v5.6.45）。

## 八十六、v5.6.45 主题溶解再调柔：620ms + smootherstep + 更淡纱（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第十九轮）：「感觉不错，主题切换可以做得更舒缓柔和一些」——按钮先行翻转方案保留，只把主题配色变化本身放慢、放柔。
- 改动（介于第十五轮 480ms 与第十六轮 700ms 之间，幅度更克制）：
  - `RssThemeTransition`：`DURATION_MS` 480 → **620L**；`DIM_PEAK` 0.18 → **0.15f**；`WARM_PEAK` 0.12 → **0.10f**；快照淡出曲线 `RssMotion.easeInOutCubic(t)` → **`RssMotion.smootherstep(t)`**；类注释同步。
  - `RssMotion`：恢复 `smootherstep(float t) = x³(x(6x−15)+10)`（首尾速度与加速度均为 0，中点峰值斜率约 1.875，较三次曲线 3.0 低约 37%）。
  - 按钮先行翻转（`scheduleThemeTransition`）、系统栏延迟切换、连点取消、`setThemeMode` 用 `apply()` 均保持不变。版本号保持 **3074 / 5.6.45**。
- 验证：
  - Unit50：更新为 620L / 0.15f / 0.10f / `RssMotion.smootherstep(t)`，新增 smootherstep 源码与数值断言；**RESULT pass=1069 fail=0**（备份 `Unit50.java.bak5645p`）。
  - Compare：`/tmp/cmp5645q` 重编译运行，`v50/*.jsonl` 逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，重装新包，`animator_duration_scale=10` 放慢连拍，测后恢复 1.0；采样点同第八十五节）：
    - 浅→深：f13 胶囊先翻转（深色格 `4067cc`、背景仍 `f2f3f5`）；f14–f29 共 16 帧溶解，背景 `ebecee` → `e8e9ea` → `e2e3e5` → `d9dadc` → `cfcfd1` → `c3c4c6` → `b9babc` → `afb0b1` → `a3a3a5` → `969798` → `88898a` → `78797a` → `6c6c6d` → `5e5f5f` → `535354` → `484849` 单调下降（旧版 480ms 为 12 帧），深色胶囊全程蓝色，终帧背景 `121212`。
    - 深→浅：f13 胶囊先翻转（浅色格 `4470d4`、背景仍 `121212`）；f14–f27 共 14 帧背景 `141414` → `181717` → `1c1c1b` → `232221` → `2b2b29` → `363534` → `41403e` → `4a4a48` → `565554` → `656463` → `737271` → `82807f` → `939190` → `a09f9e` 平滑上升，终帧 `f2f3f5`；无 FATAL。
    - 中间帧截图归档：`shots/v5645/37_theme_soft_620_light_to_dark_mid.png`、`38_theme_soft_620_dark_to_light_mid.png`。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,934,913 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `3e192aeddcf93ac6ce674a79d9db8b3b164a9203`，sha256 `6bcfa74fc5de6762ddbba8e131d7071231b3e4a3ac3afaf17682f83174bc4aa7`）。按要求未提交、未推送 GitHub（仓库仍停在 `53e13f0` / Release v5.6.45）。

## 八十七、v5.6.45 切换主题后主页同步换肤，返回主页不再二次过渡（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第二十轮）：「主题切换之后，从设置界面返回主页的时候，主页还会看见变化过程，是不是可以优化一下，切换完应该全局都是新主题色了？」
- 根因：设置页切换主题只重建了设置页自身；主页停在返回栈中仍是旧配色，返回时 `BaseActivity.onResume → RssPrefs.syncTheme` 检测到主题变化，又在主页上播了一遍溶解过渡，因此会看到「主页再变一次」。
- 改动：
  - `RssTheme`：
    - 新增 `private static WeakReference<Activity> sHomeRef` 与 `noteHome(Activity)`：主页每次 `syncTheme` 时登记（以存在 `title_bar_normal` 判定主页）。
    - 新增 `rethemeBackgroundHome()`：在后台直接对主页执行 `refreshHome(home, true)`（标题栏底色/文字/图标、`fake_radiogroup`、`RssFragment.applyTheme()` 标签与列表换肤，均为轻量原地更新、不重建页面），并 `RssPrefs.noteThemeApplied(home)` 标记主页已是最新主题。
    - `refreshInPlace` 主页分支不再播过渡：同步 `refreshHome(activity, true)` + `noteThemeApplied(activity)`（仅作兜底，正常情况已被提前换肤，`syncTheme` 直接判定一致而跳过；即使进入该分支，`onResume` 发生在绘制之前，主页首帧即为新主题）。
  - `RssPrefs.syncTheme` 入口调用 `RssTheme.noteHome(activity)`。
  - `RssSettingsActivity.rebuildPageWithThemeTransition`：新主题应用后（`showPage(y, false)` 之后）立即调用 `RssTheme.rethemeBackgroundHome()`，即切换当下全局（设置页 + 后台主页）都已是新主题色。
  - 设置页自身的按钮先行翻转与 620ms 柔和溶解保持不变。版本号保持 **3074 / 5.6.45**。
- 验证：
  - Unit50：更新 2 条旧断言，新增「home is re-themed at switch time so returning shows no second transition」（`sHomeRef`/`noteHome`/`rethemeBackgroundHome`/`refreshHome(home, true)`/`noteThemeApplied(home)`/主页分支不再含 `RssThemeTransition.play(act, toNight,`/`setSrc` 中 `showPage(y, false);` 先于 `rethemeBackgroundHome();`/`syncTheme` 调用 `noteHome`）；**RESULT pass=1069 fail=0**（备份 `Unit50.java.bak5645q`）。
  - Compare：`/tmp/cmp5645r` 重编译运行，`v50/*.jsonl` 逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，重装新包）：
    - 主页（深色）→ 设置页切浅色（溶解完成）→ 返回：返回过程中连拍 10 帧，设置页滑出后露出的主页首帧即白色 `ffffff`，无任何由深到浅的渐变帧；终态主页浅色完整（标题栏、标签、列表文字、状态栏图标正常），截图 `shots/v5645/39_home_already_light_on_return.png`。
    - 主页（浅色）→ 设置页切深色 → 返回：首帧主页即 `1b1b1b` 深色，无过渡帧；截图 `shots/v5645/40_home_already_dark_on_return.png`。
    - 无 FATAL 日志。
- 构建产物：`build/rss_signed_v5645.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3074 / versionName 5.6.45`，19,934,913 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `c25d7ea1f33eb4daddb6fce3df73e92b162de703`，sha256 `1a287684a6f944badd64df7428a84643dd92c74a688f2d8b08387d3e3d8bc6e9`）。按要求未提交、未推送 GitHub（仓库仍停在 `53e13f0` / Release v5.6.45）。

## 八十八、升级版本至 v5.6.46（3075），同步 GitHub 并发布 Release v5.6.46（2026-12-21）

- 用户确认（第二十一轮）：「OK，升级版本，上传github吧」。
- 版本升级（五处同步）：
  - `rss_src/com/smartisan/reader/rss/RssSettingsActivity.java`：关于卡片与版本检查提示「版本 5.6.45」→「版本 5.6.46」（含「检查中…」与 contentDescription）。
  - `rss_src/com/smartisan/reader/rss/RssUpdate.java`：`CURRENT_VERSION = "5.6.46"`。
  - `apktool_full/apktool.yml`：`versionCode: 3075` / `versionName: 5.6.46`；`apktool_full/AndroidManifest.xml`：`platformBuildVersionCode="3075"` / `platformBuildVersionName="5.6.46"`。
  - `eval/Compare.java`：报告标签 `v5.6.45` → `v5.6.46`。
- 本次版本包含的改动（v5.6.45 发布之后，报告第八十二～八十七节）：
  - 主题切换「开灯 / 关灯」柔和过渡（`RssThemeTransition`：快照冻结溶解 + 半正弦亮度纱 + 系统栏延迟切换 + 连点取消）。
  - 按钮先行翻转：点击分段立即切换胶囊，快照与重建经 `scheduleThemeTransition()` 延后到下一帧绘制后，`setThemeMode` 改用 `apply()`。
  - 主题溶解调柔：620ms、`smootherstep`、暗纱 0.15、暖纱 0.10。
  - 全局同步换肤：`noteHome` / `rethemeBackgroundHome` 在切换当下刷新后台主页，`refreshInPlace` 主页分支同步刷新，返回主页不再二次过渡。
- 同步到 `smartisan-reader-rss` 仓库（基线 `53e13f0`）：
  - `rss_src/`：全量同步 38 个 Java 文件（修改 RssMotion / RssPrefs / RssSettingsActivity / RssTheme / RssUpdate，新增 `RssThemeTransition.java`）。
  - `overlay/apktool.yml`、`overlay/AndroidManifest.xml`：版本 3075 / 5.6.46。
  - `eval/report.md`（至第八十七节，本次提交后追加第八十八节）、`eval/Compare.java`、`eval/README.md`（版本范围 v5.3–v5.6.46，章节表追加第八十一～八十八节）。
  - `CHANGELOG.md`：新增 `v5.6.46 / 3075` 一节，头部当前版本更新为 5.6.46 / 3075。
  - `README.md`：徽章 / 下载文件名 / 对比表 / 深色模式特性（补充主题柔和过渡说明）/ 关于卡片版本 5.6.46 / 界面预览新增 v5646 三图 / 构建产物名 `锤子阅读-RSS版-5.6.46.apk` / 38 个文件约 2.2 万行 / 仓库结构新增 RssThemeTransition.java、report 范围 v5.3–v5.6.46 / 当前版本 v5.6.46（3075）与亮点。
  - `screenshots/v5646/`：`theme_pill_flips_first_light.png`、`theme_dissolve_mid_light_to_dark.png`、`theme_dissolve_mid_dark_to_light.png`、`home_already_light_on_return.png`、`home_already_dark_on_return.png`（5 张，均 1080×2160）。
- 验证与发布：
  - Unit50：版本断言更新为 3075 / 5.6.46 并新增「v5.6.46 theme dissolve release version 3075 / 5.6.46」；**RESULT pass=1070 fail=0**（备份 `Unit50.java.bak5645r`）。
  - Compare：`/tmp/cmp5645s` 用新标签重编译运行，`v50/*.jsonl` 与上一版逐字节一致（DIFF_CLEAN）。
  - 构建校验：`aapt dump badging` → `versionCode='3075' versionName='5.6.46' platformBuildVersionName='5.6.46'`；`apksigner verify --print-certs` 证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；模拟器安装后设置页关于卡片显示「版本 5.6.46」。
  - 提交：commit `471010e`：`release: 同步 v5.6.46（主题切换「开灯 / 关灯」柔和过渡：按钮先行翻转、620ms smootherstep 快照溶解与半正弦亮度纱、系统栏延迟切换、主页切换当下同步换肤返回不再二次过渡）`；tag `v5.6.46`（annotated）已推送；`main` `53e13f0..471010e` 已推送。
  - GitHub Release：`https://github.com/BBBBQAQ/smartisan-reader-rss/releases/tag/v5.6.46`（标题「锤子阅读 · RSS 版 v5.6.46」，Latest），资产 `smartisan-reader-rss-5.6.46.apk`（19,934,913 字节，sha1 `0070740c5b218705e3f90aada6ec509eb7242277`，sha256 `1d39ce71f45fb7731b5a5750498d70bda4f3092a6d660b1abe07acb9cfc42a5b`，证书 SHA-1 不变）；Release 说明含更新内容、安装包校验与回归结果。
- 构建产物：`build/rss_signed_v5646.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3075 / versionName 5.6.46`，19,934,913 字节，sha1 `0070740c5b218705e3f90aada6ec509eb7242277`，sha256 `1d39ce71f45fb7731b5a5750498d70bda4f3092a6d660b1abe07acb9cfc42a5b`）。

## 八十九、v5.6.46 关于卡片「发现新版本」提示并入版本号同一行（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第二十二轮）：「发现新版本 不应该再增加一行」（附设置页关于卡片截图：版本 5.6.45 下方多出一行「发现新版本 v5.6.46 · 点击查看」）。
- 改动（`rss_src/com/smartisan/reader/rss/RssSettingsActivity.java`）：
  - 删除独立的 `aboutUpdate` TextView 及其布局，关于卡片恢复固定紧凑高度；更新提示改为直接写在版本号行上：`版本 5.6.46 · 发现新版本 vX.Y.Z`（强调色，按压态更深），整行可点，点击直接打开对应 Release 页。
  - 新增 `versionLineColors(boolean hint)`（普通态：meta 色 / 按压 accentText；提示态：accentText / 按压 accent）、`clearUpdateHint(TextView)`（恢复「版本 5.6.46」、普通配色、contentDescription「版本 5.6.46，点击检查更新」及「立即检查」点击行为）、字段 `versionCheckAction`（保存检查动作，清除提示后恢复监听）。
  - 版本行点击逻辑整理为 `checkAction`：检查中显示「版本 5.6.46 · 检查中…」，返回后先 `clearUpdateHint`，失败 Toast / 发现新版本 `applyUpdateHint` + Toast / 已是最新 Toast。
  - 顺序修正：`aboutVersion` 的「检查更新」监听必须在 `RssUpdate.check(...)` 之前安装——缓存新鲜时 `onUpdate` 同步回调 `applyUpdateHint` 会替换点击监听为打开 Release 页，若之后才设置初始监听会把提示点击覆盖回「重新检查」。
  - `RssUpdate.check` 回调在手动检查进行中（`versionCheckBusy`）时忽略，避免覆盖「检查中…」文案。版本号保持 **3075 / 5.6.46**。
- 验证：
  - Unit50：更新「v5.6.27 settings about update hint present」「v5.6.45 settings version line is tappable and checks for updates」两条断言，新增「v5.6.46 new-version hint is inline on the version line, no extra row」（含 `!set.contains("aboutUpdate")`、提示/清除/配色/动作字段及监听安装先于 `RssUpdate.check` 的顺序断言）；**RESULT pass=1071 fail=0**（备份 `Unit50.java.bak5645s`）。
  - Compare：`/tmp/cmp5645t` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（DIFF_CLEAN）。
  - 模拟器实测（emulator-5554，重装新包；向 `shared_prefs/rss_prefs.xml` 注入缓存 `update_latest_tag=v5.6.47` 与新鲜时间戳模拟新版）：
    - 设置页关于卡片版本行显示为单行「版本 5.6.46 · 发现新版本 v5.6.47」（强调蓝），其下无第二行，slogan 紧接其后，卡片高度与无更新时一致；截图 `shots/v5645/41_update_hint_inline.png`。
    - 点击该行：`ActivityTaskManager` 记录 `START u0 {act=android.intent.action.VIEW dat=https://github.com/...}`，由 WebView 浏览器打开 Release 页（修复前因监听顺序问题点击会改为重新检查）。
    - 缓存改为当前版本 v5.6.46 后重开：版本行恢复普通单行「版本 5.6.46」（meta 色，无提示）；截图 `shots/v5645/42_update_hint_none.png`。
    - 无 FATAL 日志；测后已把缓存恢复为 v5.6.46 并关闭应用。
- 构建产物：`build/rss_signed_v5646.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3075 / versionName 5.6.46`，19,934,913 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `8ec64bceb5a82f1abc4209ece783970aae892d23`，sha256 `a2e4d3cd31768bc3f831751b2eff746ca40871bd401ff37c85c3d355378660a1`）。按要求未提交、未推送 GitHub（仓库仍停在 `ed5cac2` / Release v5.6.46）。

## 九十、v5.6.46「翻译常开」下新增子选项：翻译系统相同语言内容（开启 / 关闭）（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户需求（第二十三轮）：「翻译常开 下 添加一个子选项，用户可选 开启/关闭 系统相同语言内容翻译」。
- 语义与默认值：
  - 该子选项只在「翻译模式 = 翻译常开」时显示并生效；「手动启用」下隐藏。
  - **开启（默认，保持原有行为）**：翻译常开对所有文章生效，与系统语言相同的文章也会自动翻译。
  - **关闭**：翻译常开只自动翻译与系统语言不同的文章；与系统语言相同的文章保持原文、不发起翻译请求（标题栏翻译按钮仍可手动点按翻译）。
- 改动：
  - 新增 `rss_src/com/smartisan/reader/rss/RssLang.java`（纯 JVM、可单测）：按文字系统统计样本前 1200 字符（汉字 / 假名 / 谚文 / 拉丁 / 西里尔 / 阿拉伯 / 天城 / 泰 / 希腊 / 希伯来），把系统语言（`Locale.getDefault().getLanguage()`，忽略 `-CN` / `_BR` 后缀）映射到常用文字系统：zh→汉字且假名占比 < 1/4；ja→有假名且不弱于汉字；ko→谚文主导；en/fr/de/es 等→拉丁；ru/uk 等→西里尔；ar/fa 等→阿拉伯；hi 等→天城；th→泰；el→希腊；he→希伯来。样本字母数 < 12 或未知语言一律返回 false（不跳过，保守按原行为翻译）。已知局限：拉丁字母语言之间不区分（英/法/德同为拉丁）。
  - `RssPrefs`：新增 `KEY_AI_TR_SAME_LANG = "ai_tr_same_lang"`、`aiTrSameLang(Context)`（缺省 true，仅存 "0" 时关闭）、`setAiTrSameLang(Context, boolean)`（写 "1"/"0"，`apply()` 异步落盘）。
  - `RssSettingsActivity`：在「翻译模式」分段下新增子行 `settingRow("翻译系统相同语言内容", 开启/关闭)`，仅当模式为翻译常开时 `VISIBLE`，点击在开启 / 关闭之间切换并即时更新文案；切换模式时同步显隐该行；提示文案补充说明子选项含义与生效范围。
  - `RssArticleActivity`：
    - 新增字段 `lastTrSameLang` 与 `trSkipSameLanguage(Rendered)` / `trSkipSameLanguageText(title, paras)`（拼接标题与段落文本，取前 1200 字符交给 `RssLang.sameAsSystem`；子选项为开启时直接返回 false）。
    - 载入文章：`trOn = trConfigured && !trSkipSameLanguage(r)`（关闭且同语言时不自动翻译）。
    - `onResume`：除模式变化外，子选项变化（`subChanged`）也即时生效——当前文章应跳过则关闭翻译并重载，应翻译则开启并翻译；切回手动启用时仅在模式变化时关闭翻译。
  - 版本号保持 **3075 / 5.6.46**（本地构建，未提交、未推送）。
- 验证：
  - Unit50：新增 `testV5646b`（6 条 `RssLang` 纯逻辑断言：中文/英文/日文/韩文判定、地区后缀、短文本与未知语言保守返回 false；3 条源码断言：prefs 键与默认值、设置页子行文案与显隐切换、文章页跳过逻辑与 onResume 处理）；**RESULT pass=1080 fail=0**（备份 `Unit50.java.bak5645t`）。
  - Compare：`/tmp/cmp5645u` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（DIFF_CLEAN）。
  - 模拟器 UI 实测（emulator-5554，重装新包）：展开「AI 翻译」→ 选「翻译常开」后分段下方出现子行「翻译系统相同语言内容 开启」（截图 `shots/v5645/43_tr_same_lang_on.png`）；点击切为「关闭」（截图 `44_tr_same_lang_off.png`）并写入 `ai_tr_same_lang=0`；切到「手动启用」子行隐藏，再切回「翻译常开」子行恢复且保留「关闭」状态；无 FATAL。
  - 模拟器功能实测（本机 8899 端口起模拟 OpenAI 接口并统计请求；模拟器系统语言 en-US；临时把首篇文章改为英文并清空译文缓存）：
    - 子选项关闭（`ai_tr_same_lang=0`）+ 翻译常开：打开英文文章，标题栏翻译按钮为「开启 AI 翻译」（未自动开启），模拟接口收到 **0** 次请求 → 同语言文章被正确跳过。
    - 子选项开启（`ai_tr_same_lang=1`）：打开同一篇英文文章，按钮为「关闭 AI 翻译」，模拟接口收到 3 次请求（标题 + 2 段正文）→ 同语言文章照常自动翻译。
    - 测后已恢复测试库与偏好（删除模拟接口配置、`ai_tr_mode=manual`、`ai_tr_same_lang=1`）并关闭应用与模拟服务。
- 构建产物：`build/rss_signed_v5646.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3075 / versionName 5.6.46`，19,939,009 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `a7167f3b8ce8fbf04b060b96fe5f1096884ec44c`，sha256 `d560baa9f55eb88f89dd322d2083de06207ee7acf84c13007e534bdead1fe00f`）。按要求未提交、未推送 GitHub（仓库仍停在 `ed5cac2` / Release v5.6.46）。

## 九十一、v5.6.46 翻译子选项文案精简为「当内容为系统语言：翻译 / 不翻译」（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户需求（第二十四轮）：「把子选项改成 当内容为系统语言 翻译/不翻译 下面就不用写太多注释了」。
- 改动（`rss_src/com/smartisan/reader/rss/RssSettingsActivity.java`）：
  - 子行标题由「翻译系统相同语言内容」改为「当内容为系统语言」；右侧取值由「开启 / 关闭」改为「翻译 / 不翻译」（`trSameLangLabel()` 返回 `RssPrefs.aiTrSameLang(this) ? "翻译" : "不翻译"`，点击切换时同步 `trSameVal.setText(on ? "翻译" : "不翻译")`）。底层偏好键 `ai_tr_same_lang` 与默认值（"1" = 翻译）保持不变，已有用户设置不受影响。
  - 移除分段下方为子选项新增的长注释，`trModeHint` 恢复为单句：「翻译常开：打开文章即自动翻译全文；手动启用：默认关闭，在文章页点击右上角翻译按钮启用。」卡片底部通用说明未改动。
  - 版本号保持 **3075 / 5.6.46**（本地构建，未提交、未推送）。
- 验证：
  - Unit50：同步更新 `testV5646b` 的 3 条源码断言（子行标题与取值文案、`trSameLangLabel` 返回值、`trModeHint` 单句，且不再包含「翻译系统相同语言内容」）；**RESULT pass=1080 fail=0**。
  - Compare：`/tmp/cmp5645v` 重编译运行，`v50/*.jsonl` 与上一版（`/tmp/cmp5645u/eval/v50`）逐字节一致。
  - 模拟器 UI 实测（emulator-5554，重装新包）：展开「AI 翻译」并选择「翻译常开」，分段下方显示子行「当内容为系统语言　翻译」（截图 `shots/v5645/45_ai_tr_same_lang_on.png`）；点击后右侧变为「不翻译」（截图 `46_ai_tr_same_lang_off.png`），偏好写入 `ai_tr_same_lang=0`；再次点击恢复「翻译」并写回 `ai_tr_same_lang=1`（截图 `47_ai_tr_same_lang_restored.png`）；切到「手动启用」子行隐藏，切回「翻译常开」子行重新出现且保留「翻译」；提示文字为单句，无重叠或截断，无 FATAL 日志。测后已关闭应用。
- 构建产物：`build/rss_signed_v5646.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3075 / versionName 5.6.46`，19,939,009 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `d0ea20aadd9ea70fbfc1ed40756cbd11867647d7`，sha256 `1c185203a13dccbdbc2df4b50ff6a441d0460621e8618735316129d624e944c5`）。按要求未提交、未推送 GitHub（仓库仍停在 `ed5cac2` / Release v5.6.46）。

## 九十二、v5.6.46 翻译模式说明文字上移到子选项之上（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第二十四轮追加）：「注释应该放在自选项上面」。
- 改动（`rss_src/com/smartisan/reader/rss/RssSettingsActivity.java`）：将 `trModeHint`（「翻译常开：打开文章即自动翻译全文；手动启用：默认关闭，在文章页点击右上角翻译按钮启用。」）的创建与 `addView` 移到分段控件 `trModeSeg` 之后、「当内容为系统语言」子行 `trSameRow` 之前，卡片顺序变为：翻译模式 → 分段控件 → 说明文字 → 当内容为系统语言（仅翻译常开可见）→ 分隔线 → 接口地址。说明文字直接解释翻译模式，不再挂在子行下方造成归属误解。文案与偏好逻辑不变，版本号保持 **3075 / 5.6.46**。
- 验证：
  - Unit50：`testV5646b` 增加顺序断言（`trBody.addView(trModeHint…)` 位于 `trBody.addView(trSameRow…)` 之前）；**RESULT pass=1080 fail=0**（备份 `Unit50.java.bak5645v`）。
  - Compare：`/tmp/cmp5645w` 重编译运行，`v50/*.jsonl` 与上一版（`/tmp/cmp5645u/eval/v50`）逐字节一致。
  - 模拟器 UI 实测（emulator-5554，重装新包）：翻译常开下卡片依次显示 翻译模式 / 分段 / 说明文字 / 「当内容为系统语言　翻译」/ 接口地址，间距正常无重叠（截图 `shots/v5645/48_ai_tr_hint_above_always.png`）；切「手动启用」子行隐藏，说明文字与接口地址间距正常（截图 `49_ai_tr_hint_above_manual.png`）；再切回「翻译常开」子行恢复，偏好 `ai_tr_mode=always`、`ai_tr_same_lang=1` 保持不变；无 FATAL 日志。测后已关闭应用。
- 构建产物：`build/rss_signed_v5646.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3075 / versionName 5.6.46`，19,939,009 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `3f98e5eba81daf1932178813efee8d14ba0f67b6`，sha256 `d1487825e72be2823914e4202b92136c465d68ab1e2e033203287b6876cbd222`）。按要求未提交、未推送 GitHub（仓库仍停在 `ed5cac2` / Release v5.6.46）。

## 九十三、v5.6.46 子选项改为独立标签 + 分段控件，布局与「翻译模式」统一（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第二十四轮追加）：「子选项的布局不协调，得优化一下」。
- 问题分析：原实现用 `settingRow("当内容为系统语言", 翻译/不翻译)` 呈现子选项——15sp 白色标题 + 13.5sp 灰色右值 + 12dp 上下内边距，与「接口地址 / API Key / 模型」等顶级设置行完全同权；且灰色右值更像只读状态而非可点选项，夹在说明文字与分隔线之间显得突兀。
- 改动（`rss_src/com/smartisan/reader/rss/RssSettingsActivity.java`）：
  - 删除 `trSameRow` 与 `trSameLangLabel()`；子选项改为与「翻译模式」同一套控件语言：`subLabel("当内容为系统语言")`（14sp 标题，与「翻译模式」一致）+ `segment()` 双选分段（选项「翻译」「不翻译」，文字 13.5sp、最小高 30dp，比主分段略紧凑以体现从属关系；两项各占 1/2 宽度，与上方主分段列对齐）。
  - 选中态沿用 `styleOption`（蓝色胶囊 + 反白粗体），点击写入 `RssPrefs.setAiTrSameLang` 并即时刷新两项样式（点击已选项直接返回）。
  - 显隐：`trSameLabel` 与 `trSameSeg` 随模式一起 `VISIBLE / GONE`（翻译常开显示，手动启用隐藏）；顺序保持 翻译模式 → 主分段 → 说明文字 → 「当内容为系统语言」标签（上边距 10dp）→ 子分段（上边距 6dp，与标签-控件间距一致）→ 分隔线 → 接口地址。偏好键与默认值不变，版本号保持 **3075 / 5.6.46**。
- 验证：
  - Unit50：更新 `testV5646b` 源码断言（`subLabel("当内容为系统语言")`、`trSameLabels = {"翻译", "不翻译"}`、`styleOption(trSameOpts[i], (i == 0) == RssPrefs.aiTrSameLang(...))`、标签/分段同步显隐、说明文字先于标签加入布局、不再包含 `trSameLangLabel`）；**RESULT pass=1080 fail=0**（备份 `Unit50.java.bak5645w`）。
  - Compare：`/tmp/cmp5645x` 重编译运行，`v50/*.jsonl` 与上一版（`/tmp/cmp5645u/eval/v50`）逐字节一致。
  - 模拟器 UI 实测（emulator-5554，重装新包）：翻译常开下卡片显示「翻译模式 [翻译常开|手动启用]」→ 说明文字 →「当内容为系统语言 [翻译|不翻译]」（默认选中「翻译」），两组分段左右列对齐、间距统一（截图 `shots/v5645/50_ai_tr_same_lang_seg_on.png`）；点「不翻译」高亮切换为右侧、偏好写为 `ai_tr_same_lang=0`（截图 `51_ai_tr_same_lang_seg_off.png`）；点回「翻译」写回 `1`；切「手动启用」标签与子分段同时隐藏、说明文字与分隔线间距正常（截图 `52_ai_tr_same_lang_seg_manual.png`），切回「翻译常开」恢复显示且保留选择；无 FATAL 日志。测后已关闭应用。
- 构建产物：`build/rss_signed_v5646.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3075 / versionName 5.6.46`，19,939,009 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `36e3f1910446e905065ae8775d2d8eeecbc0f3c1`，sha256 `4bd5f2cd36c6e2de72c8dafe19c08056e95435337be9950cdfe92ea95236730b`）。按要求未提交、未推送 GitHub（仓库仍停在 `ed5cac2` / Release v5.6.46）。

## 九十四、v5.6.46 子选项改回行式开关并定名「忽略系统语言：开启 / 关闭」（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第二十四轮追加）：先要求「改成 不翻译系统语言 开启/关闭」，随即改为「改成这样 忽略系统语言 开启/关闭」。
- 改动（`rss_src/com/smartisan/reader/rss/RssSettingsActivity.java`）：
  - 移除「当内容为系统语言」标签 + 双选分段控件，恢复为单行开关形态：左侧标题「忽略系统语言」、右侧取值「开启 / 关闭」。
  - 视觉从属化处理（回应上一轮「布局不协调」）：标题 14sp（与卡片内「翻译模式」标签同级，小于下方 15sp 顶级设置行）、右侧取值 13.5sp 使用强调色（明确是可点的开关状态而非只读灰字），行内边距 10dp / 4dp 比顶级设置行紧凑，整行可点、无分隔线，位于说明文字与分隔线之间。
  - 语义与偏好映射：`开启`（默认）= 忽略系统语言，所有文章一律翻译（`ai_tr_same_lang=1`，即 `aiTrSameLang=true`）；`关闭` = 与系统语言相同的文章保持原文不翻译（`ai_tr_same_lang=0`）。点击切换写入偏好并即时刷新文案；文章页 `RssArticleActivity` 的跳过逻辑无需改动。
  - 显隐：仅「翻译常开」下显示，「手动启用」下隐藏；说明文字仍位于子选项之上。版本号保持 **3075 / 5.6.46**。
- 验证：
  - Unit50：更新 `testV5646b` 源码断言（`trSameTitle.setText("忽略系统语言")`、`trSameVal.setText(RssPrefs.aiTrSameLang(this) ? "开启" : "关闭")`、点击 `translate = !aiTrSameLang` 与文案 `translate ? "开启" : "关闭"`、显隐切换、`trBody.addView(trSameRow, matchWrap(dp(6)))` 且说明文字先于该行加入，不再包含「当内容为系统语言」「不翻译系统语言」）；**RESULT pass=1080 fail=0**（备份 `Unit50.java.bak5645y`）。
  - Compare：`/tmp/cmp5645y` 重编译运行，`v50/*.jsonl` 与上一版（`/tmp/cmp5645u/eval/v50`）逐字节一致。
  - 模拟器 UI 实测（emulator-5554，重装新包）：翻译常开下说明文字之后显示「忽略系统语言　开启」（强调色），间距协调（截图 `shots/v5645/53_ai_tr_ignore_sys_lang_on.png`）；点击后变为「关闭」并写入 `ai_tr_same_lang=0`（截图 `54_ai_tr_ignore_sys_lang_off.png`）；再点恢复「开启」并写回 `1`；切「手动启用」该行隐藏、说明文字与分隔线间距正常（截图 `55_ai_tr_ignore_sys_lang_manual.png`），切回「翻译常开」恢复显示且保留状态；无 FATAL 日志。测后已关闭应用。
- 构建产物：`build/rss_signed_v5646.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3075 / versionName 5.6.46`，19,939,009 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `241d9218202557906827a2cdebacf5a127b11b59`，sha256 `bb67b066eba8832a6fcf1c57a468f8f2df0e6d844df7a350484db5a5bb9fd27b`）。按要求未提交、未推送 GitHub（仓库仍停在 `ed5cac2` / Release v5.6.46）。

## 九十五、v5.6.46 「忽略系统语言」开关逻辑纠正 + 恢复标准行高并在其上方加分隔线（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第二十四轮追加）：「忽略系统语言 的开关逻辑搞反了，另外它的上面怎么没有放分割线，高度不对」。
- 逻辑纠正（`RssSettingsActivity.java`）：
  - 按字面语义「忽略系统语言」= 忽略与系统语言相同的内容（跳过、保持原文）：`开启` → `ai_tr_same_lang=0`（`aiTrSameLang=false`，翻译常开时跳过同语言文章）；`关闭`（默认）→ `ai_tr_same_lang=1`（`aiTrSameLang=true`，一律翻译，保持原有默认行为）。此前实现为 `aiTrSameLang=true` 显示「开启」，与文案含义相反。
  - 映射：`trSameVal` 初始 `RssPrefs.aiTrSameLang(this) ? "关闭" : "开启"`；点击 `translate = !aiTrSameLang` 写入偏好，文案 `translate ? "关闭" : "开启"`。文章页 `RssArticleActivity` 判定逻辑不变（`aiTrSameLang=true` 不跳过，`false` 跳过）。
- 布局修复（`RssSettingsActivity.java`）：
  - 去掉上一版自定义紧凑行，改回标准 `settingRow("忽略系统语言", 关闭/开启)`：标题 15sp、右值 13.5sp meta 色、上下 12dp 内边距，行高与下方「接口地址 / API Key / 模型 / 翻译提示词」完全一致。
  - 在该行上方新增独立分隔线 `trSameDiv = divider()`，以 `dividerLp(dp(SPACE_GROUP))` 加入（与其余行间分隔线间距一致），形成 说明文字 → 分隔线 → 忽略系统语言 → 分隔线 → 接口地址 的标准列表节奏。
  - `trSameDiv` 与 `trSameRow` 随模式一起显隐：翻译常开显示，手动启用同时隐藏（不残留分隔线）。版本号保持 **3075 / 5.6.46**。
- 验证：
  - Unit50：更新 `testV5646b` 源码断言（标准 `settingRow("忽略系统语言", aiTrSameLang ? "关闭" : "开启")`、点击映射 `translate ? "关闭" : "开启"`、`trSameDiv` 创建与加入、`trSameDiv`/`trSameRow` 同步显隐、说明文字 → 分隔线 → 行 的顺序）；**RESULT pass=1080 fail=0**（备份 `Unit50.java.bak5645z`）。
  - Compare：`/tmp/cmp5645z` 重编译运行，`v50/*.jsonl` 与上一版（`/tmp/cmp5645u/eval/v50`）逐字节一致。
  - 模拟器 UI 实测（emulator-5554，重装新包）：默认（`ai_tr_same_lang=1`）显示「忽略系统语言　关闭」，行高与下方各行一致，上方有分隔线（截图 `shots/v5645/57_ai_tr_ignore_row_on.png` 为切换后的开启态；默认态见 `56_ai_tr_ignore_row_off.png`）；点击后变为「开启」且偏好写为 `0`（截图 `57`），再点恢复「关闭」并写回 `1`；切「手动启用」该行与其上方分隔线同时隐藏，「接口地址」上移至原位置、间距正常（截图 `58_ai_tr_ignore_row_manual.png`），切回「翻译常开」恢复显示并保留状态；无 FATAL 日志。测后已关闭应用。
- 构建产物：`build/rss_signed_v5646.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3075 / versionName 5.6.46`，19,939,009 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `68a75bb62758e49f1e454f7ad1768a75c7e5b1a1`，sha256 `9bdd1a1201761ec48db64d47698e6821dbdefeef5b53c2b958d39e384c1b50cd`）。按要求未提交、未推送 GitHub（仓库仍停在 `ed5cac2` / Release v5.6.46）。

## 九十六、v5.6.46 收紧「忽略系统语言」下方分隔线间距（本地构建，未提交，未传 GitHub）（2026-12-21）

- 用户反馈（第二十四轮追加）：「忽略系统语言 选项下方的分割线的距离怎么那么宽」。
- 根因：该行使用标准 `settingRow`（自带上下 12dp 内边距），其下方的分隔线又沿用 `dividerLp(dp(SPACE_GROUP))`（上边距 12dp），文字到分隔线累计 24dp，而分隔线到下一行「接口地址」文字仅 12dp，视觉上明显偏宽。
- 改动（`rss_src/com/smartisan/reader/rss/RssSettingsActivity.java`）：
  - 「接口地址」上方的分隔线改为具名 `trUrlDiv` + `trUrlDivLp`：当「忽略系统语言」行可见时 `topMargin = 0`（文字→分隔线 = 行自身 12dp 内边距，分隔线→接口地址文字 = 12dp 内边距，上下对称）；切到「手动启用」该行隐藏时 `topMargin = dp(SPACE_GROUP)`，保持说明文字与分隔线之间原有间距。
  - 模式切换点击与首次构建时同步更新 `trUrlDivLp.topMargin` 并 `setLayoutParams`。其余行间分隔线不动，版本号保持 **3075 / 5.6.46**。
- 验证：
  - Unit50：`testV5646b` 增加 `trUrlDiv`/`trUrlDivLp`/`topMargin = dp(showSame ? 0 : SPACE_GROUP)`/`trBody.addView(trUrlDiv, trUrlDivLp)` 断言；同步更新 v5.6.25 / v5.6.26 两条历史断言中对该分隔线的匹配（改为 `trBody.addView(trSameDiv, dividerLp(dp(SPACE_GROUP)))`）；**RESULT pass=1080 fail=0**（备份 `Unit50.java.bak5646a`）。
  - Compare：`/tmp/cmp5646a` 重编译运行，`v50/*.jsonl` 与上一版（`/tmp/cmp5645u/eval/v50`）逐字节一致。
  - 模拟器 UI 实测（emulator-5554，重装新包）：翻译常开下「忽略系统语言」文字底到「接口地址」文字顶为 68px（约 26dp，原为 101px 约 38dp），与说明文字到该行、以及下方各行间距一致，分隔线紧贴行底、上下对称（截图 `shots/v5645/59_ai_tr_ignore_tight_divider.png`）；切「手动启用」该行与上方分隔线隐藏，说明文字到「接口地址」仍为 68px（截图 `60_ai_tr_ignore_tight_divider_manual.png`），切回「翻译常开」恢复显示；偏好 `ai_tr_mode=always`、`ai_tr_same_lang=1` 保持；无 FATAL 日志。测后已关闭应用。
- 构建产物：`build/rss_signed_v5646.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3075 / versionName 5.6.46`，19,939,009 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `dc21bea97b68af769dc30b6c8aeba082daaffe1a`，sha256 `2fffc231497c2b5a8d8eb14e656323dc56493fd48ec8fc48aa3f3def18b1aaa4`）。按要求未提交、未推送 GitHub（仓库仍停在 `ed5cac2` / Release v5.6.46）。

## 九十七、升级 v5.6.47（3076），同步 GitHub 并发布 Release v5.6.47（2026-12-21）

- 版本升级（五处同步）：`RssSettingsActivity` 关于卡片与检查更新文案「版本 5.6.47」（普通 / 检查中 / 发现新版本提示 / 清除提示 / contentDescription）、`RssUpdate.CURRENT_VERSION = "5.6.47"`、`apktool_full/apktool.yml`（`versionCode: 3076`、`versionName: 5.6.47`）、`apktool_full/AndroidManifest.xml`（`platformBuildVersionCode="3076"`、`platformBuildVersionName="5.6.47"`）、`eval/Compare.java` 标签 `v5.6.47`。
- 本版本包含的改动（v5.6.46 Release 之后的本地迭代）：
  - 发现新版本提示并入关于卡片版本号行：「版本 5.6.47 · 发现新版本 vX.Y.Z」（强调色、整行可点直达 Release），不再新增独立一行（第九十一节前身第八十九节）。
  - 「AI 翻译 → 翻译模式 → 翻译常开」新增子选项「忽略系统语言：开启 / 关闭」（默认关闭 = 一律翻译，保持原行为；开启 = 跳过与系统语言相同的文章、不发起翻译请求；手动启用下隐藏），由 `RssLang` 离线文字系统判定驱动；子选项为带独立分隔线的标准设置行，说明文字位于其上方，分隔线间距已收紧（第九十、九十一～九十六节）。
- 验证：
  - Unit50：版本相关断言全面更新为 3076 / 5.6.47（含 `isNewer` 用例改为 v5.6.48），新增「v5.6.47 release version 3076 / 5.6.47」；**RESULT pass=1081 fail=0**（备份 `Unit50.java.bak5646b`）。
  - Compare：`/tmp/cmp5646b` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致，报告标签为 v5.6.47。
  - 构建校验：`aapt dump badging` 显示 `versionCode='3076' versionName='5.6.47'`；签名证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变。
  - 模拟器实测（emulator-5554，重装新包）：关于卡片显示「版本 5.6.47」（截图 `shots/v5647/about_version_5647.png`）；注入缓存 v5.6.48 后版本行显示单行「版本 5.6.47 · 发现新版本 v5.6.48」（截图 `update_hint_inline.png`），测后缓存恢复为 v5.6.47；AI 翻译卡片显示「忽略系统语言　关闭」及上下分隔线（截图 `ai_tr_ignore_sys_lang.png`）；无 FATAL 日志，测后已关闭应用。
- 构建产物：`build/rss_signed_v5647.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3076 / versionName 5.6.47`，19,939,009 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `14674ff35c91d1a4de0be67ecb5fdfdccad73e9e`，sha256 `8642337cf32a25d7907d5b0ed19ce770222ae512ef15122937e0d4e52c17fd6d`）。
- GitHub 同步：仓库 `smartisan-reader-rss` 提交 release 并打 tag `v5.6.47`、发布 Release v5.6.47（资产 `smartisan-reader-rss-5.6.47.apk`，与上述 APK 同哈希），随后提交 docs 记录本节。
- 已发布：Release https://github.com/BBBBQAQ/smartisan-reader-rss/releases/tag/v5.6.47 （Latest；资产 `smartisan-reader-rss-5.6.47.apk`，19,939,009 字节，sha256 `8642337cf32a25d7907d5b0ed19ce770222ae512ef15122937e0d4e52c17fd6d`，与本地构建一致）；release 提交 `dddaa7b`（tag `v5.6.47`），docs 提交记录本节。


## 九十八、v5.6.47 翻译失败块点击重试与低调失败配色（本地构建，未提交，未传 GitHub）（2026-12-22）

- 文章页段落翻译失败后，失败块文案改为「翻译失败，点击重试」，整块可点击重试缺失段落：
  - `RssArticleActivity`：页面脚本增加 document 级 click 委托，命中 `.rss-tr-error` 时取 `data-tr-for` 调用 `RssScrollBridge.retryTranslate(i)`；`ScrollBridge` 新增 `@JavascriptInterface retryTranslate(int idx)` → `onRetryTranslateRequested(owner, idx)`（仅活跃 WebView，切 UI 线程）→ `retryFailedTranslation(idx)`（校验 trOn / trBusy / trReq / pageLoading / 序号 / 该段未译 / 已配置后调用 `startTranslate`，只请求缺失段落）。
  - `RssLayout`：`.rss-tr.rss-tr-error` 增加 `cursor:pointer`、tap-highlight 透明、`:active{opacity:.6}`。
- 失败配色降低存在感：日间 `#c0392b` → `#9c6259`，夜间 `#e57373` → `#b98f89`（`RssArticleActivity` 夜间覆盖同步），对比度 4.51:1 / 5.31:1，仍满足 WCAG AA。
- 验证：Unit50 新增 `testV5647b`、配色断言，pass=1087 fail=0；Compare 指标与上版一致；模拟器实测：mock 前 2 次成功、第 3~5 次 500 → 标题 / 第一段译文、第二 / 三段失败块；点击第二段失败块仅新增第 6、7 次请求并显示译文，缓存完整；点击成功块无新请求；截图 `shots/v5647/retry_failed_blocks.png`、`retry_failed_muted.png`、`retry_success.png`。

## 九十九、v5.6.47 设置页背景改用与主页相同的底纹（本地构建，未提交，未传 GitHub）（2026-12-22）

- `RssSettingsActivity`：buildPage 根布局背景改用 `RssTheme.drawable(this, R.drawable.activity_content_background)`（日 / 夜条纹平铺位图），失败时回退 `settingsBg`；scroll / content 背景透明让底纹固定透出；`showPage` 与主题过渡结束的 `RssSystemBars.apply` 改用 `pageBg`。
- `RssPrefs.applyWindowBg` 统一使用 `pageBg`，不再为设置页单独使用 `settingsBg`。
- 验证：Unit50 新增 `testV5647c` 并更新 v5.6.27 / v5.6.45 旧断言，pass=1090 fail=0；Compare 与上版 `v50` 一致；模拟器浅 / 深色设置页截图 `shots/v5647/settings_tex_light.png`、`settings_tex_dark.png`、`home_tex_ref.png`；深浅切换正常无 FATAL。

## 一百、v5.6.47 夜间顶栏三盏灯尝试与移除（本地构建，未提交，未传 GitHub）（2026-12-22）

- 尝试新增 `RssTopLights`（夜间标题栏下方三盏暖白射灯多层光效，接入主页 / 文章 / 设置 / 订阅管理页），随后按反馈移除：删除 `RssTopLights.java` 及全部接入点，恢复原顶栏样式（夜间仅保留顶栏下方暗影）。
- 该功能未进入发布版本，本版本不包含任何灯光效代码。

## 一百零一、v5.6.47 夜间顶栏下方阴影改为柔和暗影（本地构建，未提交，未传 GitHub）（2026-12-22）

- 原因：夜间 `drawable-night*/title_bar_shadow.png` 原为白色渐变（顶部 α22/255），在 #1b1b1b 上把标题栏下方提亮到 #2d2d2d，像光晕不像阴影。
- 改动：重制 `drawable-night/title_bar_shadow.png`、`drawable-night-xxhdpi/title_bar_shadow.png` 为纯黑柔和阴影（12×45 ARGB，顶部 α56/255≈22%，按 `(1-y/44)^1.7` 衰减到 0，15dp）；日间 PNG 保持不变；资源级替换同时覆盖文章 / 设置 / 订阅管理页 topShadow 与主页 fragment_explorer 阴影 View，无 Java 改动。
- 验证：Unit50 新增 `testV5647e`（3 条 PNG 断言，α 30–70），pass=1093 fail=0；模拟器深色设置 / 文章 / 主页截图 `shots/v5647/night_shadow_lighter_*.png`、`night_shadow_settings_light.png`，标题栏下沿 #151515，约 10dp 回到底色 #1b1b1b，浅色不变，无 FATAL。

## 一百零二、v5.6.47 设置页卡片晕影重做（本地构建，未提交，未传 GitHub）（2026-12-22）

- 现象：设置页卡片晕影外圈有被裁切感；首版（18dp + bleed 20dp + clipChildren=false）仍出现同心断层、不够自然；第二版（半分辨率 + 4×4 Bayer）浅色近卡片仍有台阶且 16dp 边距处残留被屏幕边缘截断。
- 最终实现（`RssSettingsActivity.CardBox`）：全分辨率解析式软阴影 + 8×8 Bayer 量化感知抖动：
  - `buildHalo(w,h)` 直接生成 `bw=w+2*bleedPx`、`bh=h+2*bleedPx` 位图（无缩放）；用圆角矩形 SDF 计算半平面高斯尾部 `a = maxA*0.5*erfc(d/(σ√2))`，`σ=0.57735*blur+0.5`，自带 `erfc` 实现（A&S 7.1.26），`d >= 3σ` 处截为 0。
  - 8×8 Bayer 抖动（64 级）：`u=((th+0.5)/64-0.5)*dither`，`dither=255/luma`（夜间≈9.44、日间≈1.0，恰好一个输出灰阶），`ai=floor(a+u+0.5)`，写 `ai<<24`。
  - `CARD_SHADOW_RADIUS 14dp`（σ≈8.58dp，16dp 边距处尾部残差夜 0.18 级 / 日 0.38 级 < 0.5，在屏幕边缘前归零，无裁切）；`DY 3dp`、`BLEED 20dp`、颜色令牌 `0x0f000000` / `0x40000000` 不变；`onDraw` 1:1 绘制 `c.drawBitmap(haloCache, -bleedPx, -bleedPx, haloPaint)`（去掉 FILTER_BITMAP_FLAG）；`scroll` / `content` 设 `setClipChildren(false)`。
- 验证：Unit50 更新并新增断言（解析式 + 抖动、全分辨率 1:1、16dp 边距内衰减为零），pass=1100 fail=0（备份 `Unit50.java.bak5647l`）；Compare `/tmp/cmp5647j` SAME_V50；模拟器深 / 浅色剖面逐像素抖动、拉伸图连续无断层、5× 放大细腻无网纹、屏幕边缘无截断，PSS≈99.6MB，无 FATAL；截图 `shots/v5647/card_halo_*`（含 `_stretch` / `_zoom` 与改动前对照 `card_halo_before_*_stretch.png`）。

## 一百零三、升级 v5.6.48（3077），同步 GitHub 并发布 Release v5.6.48（2026-12-22）

- 版本升级（五处同步）：`RssSettingsActivity` 关于卡片与检查更新文案「版本 5.6.48」（普通 / 检查中 / 发现新版本提示 / 清除提示 / contentDescription）、`RssUpdate.CURRENT_VERSION = "5.6.48"`、`apktool_full/apktool.yml`（`versionCode: 3077`、`versionName: 5.6.48`）、`apktool_full/AndroidManifest.xml`（`platformBuildVersionCode="3077"`、`platformBuildVersionName="5.6.48"`）、`eval/Compare.java` 标签 `v5.6.48`。
- 本版本包含的改动（v5.6.47 Release 之后的本地迭代）：
  - 设置页背景改用与主页相同的条纹底纹（第九十九节）。
  - 夜间顶栏下方阴影改为柔和暗影（纯黑渐变，顶部 α56≈22%，15dp 内衰减为零）（第一百零一节）。
  - 段落翻译失败块可点击重试缺失段落，失败文案与配色更低调（第九十八节）。
  - 设置页卡片晕影重做：全分辨率解析式高斯阴影 + 8×8 Bayer 抖动，14dp 模糊在 16dp 边距内衰减为零，柔和细腻无断层无裁切（第一百零二节）。
- 验证：
  - Unit50：版本相关断言全面更新为 3077 / 5.6.48（含 `isNewer` 用例改为 v5.6.49），新增「v5.6.48 release version 3077 / 5.6.48」；RESULT pass=1100 fail=0（备份 `Unit50.java.bak5648a`）。
  - Compare：`/tmp/cmp5648a` 重编译运行，`v50/*.jsonl` 与上一版逐字节一致（SAME_V50），报告标签为 v5.6.48。
  - 构建校验：`aapt dump badging` 显示 `versionCode='3077' versionName='5.6.48'`；签名证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变。
  - 模拟器实测（重装新包）：设置页关于卡片显示「版本 5.6.48」且晕影完整（截图 `shots/v5648/about_version_5648_dark.png`）；点击版本号弹出「已是最新版本」（截图 `about_check_latest_5648.png`）；无 FATAL 日志，测后已关闭模拟器。
- 构建产物：`build/rss_signed_v5648.apk` = `../锤子阅读-RSS版.apk`（`versionCode 3077 / versionName 5.6.48`，19,926,076 字节，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变；sha1 `9583ca5d3899977fedc943cc04224933ec1e436f`，sha256 `242dda7f90a348fef58efe4ed247a4f47b22973c362eb61f45e0f3d8f23d4962`）。
- GitHub 同步：仓库 `smartisan-reader-rss` release 提交 `9742780` 并打 tag `v5.6.48` 推送；发布 Release v5.6.48（资产 `smartisan-reader-rss-5.6.48.apk`，19,926,076 字节，sha1 / sha256 与本地构建一致），随后提交 docs 记录本节。
- 已发布：Release https://github.com/BBBBQAQ/smartisan-reader-rss/releases/tag/v5.6.48 （Latest；资产 `smartisan-reader-rss-5.6.48.apk`，sha256 `242dda7f90a348fef58efe4ed247a4f47b22973c362eb61f45e0f3d8f23d4962`，与本地构建一致）；release 提交 `9742780`（tag `v5.6.48`），docs 提交记录本节。

## 一百零四、v7.0 阅读版面优化：50 源调研、通用排版规则与提取器 / 角色标注 / 杂质过滤（本地构建，未提交，未传 GitHub）（2026-12-22）

- 需求：优化文章阅读版面体验。自行获取中英文覆盖多领域的前 50 个 RSS 订阅，分析页面逻辑，定制通用排版规则：① 保留封面、作者、标题 / 副标题、小标题、正文等核心内容；② 针对本应用突出重点、规范统一；③ 过滤广告、推广、互动板块等页面杂质。
- 调研：50 源（中文 22 / 英文 28），覆盖国际新闻、时政社会、科技消费、开发工程、网络安全、财经商业、游戏文化、设计艺术、科学健康、生活美食；每源取最新 8 条共 392 条真实条目，对摘要型条目抓取原文页面 91 个（38 条最终走 page 模式）。逐源明细与规则文档见 `docs/layout-rules-v7.md`。
- 页面逻辑结论：内容供给分「feed 全文 / feed 摘要 + 页面正文 / 纯标题链接」三类；页面结构共性为「站点壳（导航 / 分享 / 侧栏 / 页脚）→ 文章头（栏目、标题、副标题、作者行、时间 / 来源、封面）→ 正文容器（article-body / entry-content / rich_media_content / articlePage_content / JSON-LD articleBody 等）→ 正文尾（图片来源 / 版权、编辑署名、标签、作者卡、相关推荐 / 评论 / 订阅 / 下载）」；杂质集中在导航、推荐、分享、评论、推广、AI 摘要、版权 / 图片来源、时间戳 / 阅读时长、编辑署名与字号工具。
- 提取层（`RssFetcher.extractArticle`，v7.0）：
  - 元数据先行：`readMeta` 解析 JSON-LD（headline / description / image / author / articleBody / datePublished，支持 `@graph` 与嵌套 author）、og / meta、`<time>`；作者为站点名（`hostLabel` 命中）或纯数字时丢弃。
  - 先删壳再打分：`removeChrome` 按 `EX_NOISE_RE`（share / related / recommend / comment / newsletter / promo / breadcrumb / sidebar / paywall / outbrain / nav / footer / header / copyright / summary / ai-summary / readtime 等）与 `ATTR_NOISE_RE`（`data-testid` / `data-e2e` / `data-component` / `data-module` / `data-type` / `aria-*`）删壳，含正文容器（`containsArticleBody`）或长段落混合容器不删。
  - 正文定位：`scoreElement` 综合段落文字量、标点密度、`p` 数、语义类名（`EX_CONTENT_RE` / `EX_CONTENT_TAGS`）与 `itemprop=articleBody`；`ldBodyElement` 优先承接 JSON-LD 正文。
  - 容器内清洗：`cleanBodyChrome` 删 form、attr 噪音、`isCreditLine`（中英文图片来源 / Credit / copyright 类）、`isMetaTimeLine`（Published / Updated / 閱讀時間 / 日期行 / 来源行，空白归一化含全角空格）、强噪音类名短块（≤120 字）、链接占比 ≥55% 或纯链接列表。
  - 角色补全：`findAuthor` 增 `[data-testid*=byline] [class*=Contributor_author]`、`[class*=byline] [class*=author]` 等选择器；`cleanAuthorName` 清理；在正文前按规范插入 `<p class="rss-subtitle">`、`<p class="rss-byline">`、`<figure class="rss-cover">`；输出经 `RssParser.sanitize`。
- 角色层（`RssLayout.markRoles`）：
  - `.rss-subtitle`：顶部 `p/div` 类名命中 subtitle / standfirst / lede / dek / summary / desc / abstract，或标题后导语段；修正 `el.select("p")` 含自身导致的误判（改 `getElementsByTag` 并排除自身）。
  - `.rss-byline`：类名或文本命中 `BYLINE_TEXT_RE` / `CREDIT_ROLE_RE`；`cleanByline` 先剥日期 / 时间再按 `EN_BYLINE_RE` 截断，再剥「文 / 作者 / 责编」前后缀；与 feed 作者 `sameAuthor` 去重；规避 jsoup 1.7.3 `attr("class")` 不更新 `classNames()` 缓存的 bug（先逐个 `removeClass` 再 `addClass`）。
  - `figure.rss-cover`：条目 image 或正文首个 `COVER_CLASS_RE` 图（精简为 cover / hero / lead-image / leadimage / featured-image / featured-media / post-thumbnail / wp-post-image / main-image / feature-image / hero-image）；`isUsableCover` 排除 logo / 图标 / 像素图；`sameImageUrl` 增加 UUID 去重（兼容 BBC 不同尺寸路径）；若原图在空 `<p>` 内则移到 `<p>` 前并删空 `<p>`。
  - 顶部短署名行（策划｜Tina、编译｜林绮蓓、作者：曲克等）与角色后的推广导语段（`firstLeafBlockAfterRoles` 下钻包装层，修复少数派 Matrix 导语残留）删除。
- 清理层（`RssLayout.cleanup`）：`CREDIT_RE` 支持中英文来源行；`CREDIT_TAIL_RE` 覆盖总监制 / 策划 / 编辑 / 责编 / 统筹 / 摄影 / 来源 / 原标题 / 分享让更多人看到 / `N min read` 等 ≤80 字尾行；`isRelated` 对 token 子串含 related / recommend 亦判为推荐，文本命中 `RELATED_RE` 时要求标题命中或高链接密度（保护短文章）；`isNavLike` 支持复合类名分段 token；`PROMO_LEAD_RE` 导语推广段删除。
- 样式（`RssLayout.css`）：标题 21sp 居中；作者行 13sp 居中淡色；副标题正文 +1sp、字重 500、居中并带 1px 下分隔线；`h2` 20sp / `h3` 18sp / `h4` 17sp / `h5-h6` 16.5sp，左侧 3px / 2.5px / 2px 强调竖条（日间 `#4067cc`、夜间 `#7fa3f0`）；`figure.rss-cover` 整栏宽 12px 圆角、上 16px 下 20px；正文图 10px 圆角；图注 12sp 居中；中文两端对齐、英文左对齐。
- 接入：`RssArticleActivity.renderArticle` 调 `RssLayout.apply(plan, rawHtml, it.title, it.feedTitle, it.link, it.author, it.image)`，将条目作者与封面传入排版器。
- 评估（392 条真实链路）：封面 276、副标题 21、无 feed 作者时补出作者行 3、清除噪音块 37、噪音文本行 133；正文去标签字数中位比 1.00（347/392 在 0.85–1.25）；平均字数 2604 → 3095（page 模式补全全文）。
- 验证：
  - Unit50 新增 `testV70` 并更新 byline / credit figure 旧断言，`RESULT pass=1115 fail=0`。
  - Compare（`/tmp/cmp70c`）：`gcores`、`sspai`、`engadget` 的 `v50/*.jsonl` 与 v5.6.48 逐字节一致；`sspai_full` 保持 14 图、噪音 `4 → 0`。
  - 模拟器实测（`rss35`）：排版测试文章标题居中、作者行居中、副标题带分隔线、`h2`/`h3` 左侧蓝色竖条、图片圆角、末尾「总监制丨张三」「分享让更多人看到」被过滤；普通文章无回归；截图 `screenshots/v70/v70_article.png`、`v70_article_scroll.png`。
- 构建产物：`build/v50test/signed.apk`（19,938,364 字节，本地构建；未升级版本号，未提交，未推送）。

## 一百零五、v7.1 AI 总结面板收起态磨砂玻璃（本地构建，未提交，未传 GitHub）（2026-12-22）

- 需求：优化文章页底部 AI 总结面板的视觉效果——收起态现在比较抢注意力，未展开时降低不透明度并加上透明磨砂质感，同时保留文字可读性（用户澄清指的是底部 AI 总结面板，不是段落译文块）。
- 方案：文章内容延伸到面板后方；收起态面板改为半透明磨砂玻璃（模糊快照 + 柔和渐变遮罩 + 细描边 / 顶部高光），展开时交叉淡入原不透明面板；面板不再压缩 WebView 高度，改由页面底部内边距让最后一行能滚到玻璃栏上方。
- 实现：
  - 新增 `RssFrost`（纯 JVM）：可分离盒式模糊（3 次近似高斯、边缘夹取），对 1/6 降采样快照做模糊，便于单元测试。
  - `RssArticleActivity.FrostBg`（Drawable）：裁剪到顶部 14dp 圆角；依次绘制模糊快照（无快照时回退页面底色）→ 垂直渐变遮罩（日间白 61%→76%，夜间 #1b1b1b 62%→75%，alpha 随展开度交叉）→ 展开态不透明面板底色（panelBg）；描边透明度随展开度由 50% 到 100%，顶部一条细高光。`aiCard` 改用 FrostBg，并显式设置 14dp 圆角轮廓保持 elevation 阴影。
  - `captureFrost()`：按面板尺寸 1/6 创建位图，把 `stage`（文章 WebView 所在舞台）在面板区域的画面绘制进去（`c.scale(...); c.translate(dx, dy); stage.draw(c)`），取像素交给 `RssFrost.blur(px, sw, sh, 2, 3)` 后回写并交给面板背景；触发点：滚动（`onPageScrollReported` 70ms 防抖）、页面绘制完成、切换文章、底部 inset 变化、面板布局变化、收起动画结束；翻页拖拽中跳过，滚动停止后才更新，避免拖慢滚动帧。
  - 展开 / 收起：`animateAiBody` 每帧同步 `frostBg.setSolid(expand ? f : 1f - f)`，`finishAiAnim` 落到 0 / 1；`resetAiForArticle` 复位为 0。
  - 布局：去掉 `stage` 随面板高度缩短的 bottomMargin 逻辑；`buildHtmlWith` 在启用 AI 时加 `<style id="rss-ai-pad">.rss-wrapper{padding-bottom:96px !important;}</style>`，`updateAiPad()` 按 `60dp + 底部导航 inset + 12dp` 通过 JS 精确更新（同时作用于当前页与暂存页）；「已经是最后一篇」提示胶囊的底部边距改为面板实际高度（未布局时回退 60dp + inset）。
- 验证：Unit50 新增 `testV71`（模糊均匀场不变、脉冲扩散对称、边缘斜坡、亮度守恒、非法输入安全 + 面板接线 / 动画 / 内边距 / 轮廓断言），更新 v5.6.41 胶囊断言，`RESULT pass=1129 fail=0`；模拟器 rss35 实测：浅色收起态为半透明白色磨砂（可透出模糊正文，标题 /「点击展开」清晰），深色收起态为深色磨砂；展开恢复原不透明面板（浅 / 深），下拉收起恢复磨砂；滚动时磨砂随内容更新，滚动到末尾页脚「查看原文」完整位于玻璃栏上方；连续翻页、切换夜间模式无 FATAL，PSS≈105MB。截图 `shots/v71/`（`panel_day.png`、`panel_day_zoom.png`、`panel_night.png`、`panel_night_zoom.png`、`panel_expanded_day.png`、`panel_expanded_night.png`、`panel_bottom_footer.png`）。
- 构建产物：`build/v50test/signed.apk`（19,942,460 字节，本地构建，未升级版本号，未提交，未推送）。


## 一百零六、v7.1b 磨砂面板问题修复 + 排版首图去重（本地构建，未提交，未传 GitHub）（2026-12-22）

- 反馈（用户）：① 总结面板透明效果不好、透明没有实时滚动、夜间模式顶部有白边、点击展开收起有卡顿感；② 排版规则有问题，有的内容第一张图片重复（示例 IGN《古墓丽影：亚特兰蒂斯遗迹》开发幕后）。
- 首图重复（`RssLayout`）：
  - 复现：IGN RSS 条目 `enclosure` 封面为 `https://www.ign.com.cn/sm/ign_cn/screenshot/default/tomb-raider-legacy-of-atlantis-screenshot-4_5dp1.jpg`，feed 正文首图为 `https://www.ign.com.cn/sm/t/ign_cn/.../tomb-raider-legacy-of-atlantis-screenshot-4_5dp1.640.jpg`（页面 `og:image` 为 `...1200.jpg`）；旧 `sameImageUrl` 只比较完整 URL 与 UUID，判定不同图 → 置顶封面 + 保留正文首图 = 两张同图。页面抓取路径（`extractArticle` 输出封面 figure + 183 字简介，`fetchFullContent` 因不比 feed 正文长 80 字而不替换）本身不重复。
  - 修复：新增 `imageHost`（去 scheme / www）与 `imageStem`（取末段文件名、小写、去扩展名（含 `.jpg.webp` 链）、循环剥离尺寸/变体后缀：`1024x576`、`w640`/`h480`、`@2x`、futurecdn `-1920-80`、点尺寸 `.640`/`.1200`、`-small/-medium/-large/-thumb/-scaled/...`；不剥单个 `_0122`/`-0122` 序号）；`sameImageUrl` 在完整 URL / UUID 之后增加「同主机 + stem 相同且长度 ≥12」判定。
  - 验证：IGN feed 路径与页面提取路径 `apply` 均输出 1 张图（`figure.rss-cover` 内 `.640.jpg` / `.1200.jpg`）；不同 stem、短文件名、不同主机均保持 2 张图；WordPress `-1024x576` 与 futurecdn `-1920-80` 变体正确合并；Verge `_0122` 与 `_0124` 不被误合并。50 源 392 条评估仅 5 行变化：Dezeen ×2（`-1024x1024` 与 `-300x300` 真重复）、Space.com ×1（`-1920-80` 与无后缀真重复）各少 1 图（总 img 1590→1587），其余指标不变。
- 磨砂面板（`RssArticleActivity` + `RssFrost`）：
  - 根因：① 遮罩日间白 61%→76% 过厚，模糊内容几乎看不见，观感发灰；② 滚动回调 70ms 防抖且 `scheduleFrostRefresh` 每次 remove+repost，连续滚动期间一帧都不抓，停止后才更新；③ 夜间 `edgePaint` 白色高光（alpha 36）叠加 `#333` 描边形成 ~69 灰亮线（日间 `#ececec` 描边也偏亮），顶部出现白边；④ 展开/收起动画每帧 `new LinearGradient` + `setShader`、非矩形 `clipPath` 触发 saveLayer、重绘整卡位图，且收起结束 40ms 后在主线程同步 `stage.draw` 抓帧。
  - 修复：快照降采样 `FROST_SCALE` 6→8、模糊半径 2→3；新增 `finishFrostPixels` 把垂直遮罩（日 0x72→0xae、夜 0x80→0xb0，上薄下厚保证标题/按钮可读）与顶部 14dp 圆角遮罩直接烘焙进 135×27 快照像素；`FrostBg.draw` 改为一次位图 blit + `drawTopRound`（圆角矩形 + 底部矩形补方角，无 clipPath、无每帧渐变分配、无 saveLayer），展开态仅叠加 `solid` 层 alpha 交叉淡化，描边 Path 按 bounds 缓存；夜间取消白色顶部高光，仅保留 `#333` 细描边；滚动 `onPageScrollReported` 改 `scheduleFrostRefresh(0L)`，`scheduleFrostRefresh` 改为前沿节流（`FROST_MIN_INTERVAL = 32ms`，合并待执行抓帧），`captureFrost` 增加 `clipRect(-dx, -dy, w - dx, h - dy)` 只栅格化面板条带；`collapseAiCard` 开始时立即抓新快照，移除 `finishAiAnim` 里收起后 40ms 的延迟抓帧。
  - 验证：实测 `captureFrost` 单次 draw 0–8ms（典型 1–3ms）、blur 0–1ms（135×27）；慢速 3s 滑动过程中连续截屏，面板区域饱和度 71→0→63→69→0 连续变化，确认磨砂随滚动实时刷新；夜间面板顶部亮线由 ~180/69 降为 ~41–44 的细暗边，无白边；浅色收起态彩色图片模糊透出、上薄下厚遮罩、标题与「已生成 · 点击展开」可读；展开恢复不透明 panelBg 面板、收起恢复新快照磨砂；模拟器 rss35（swiftshader 软渲染）展开/收起 gfxinfo 中位 57ms、与旧版持平（瓶颈为软渲染 GPU `issue draw commands`），无 FATAL，PSS≈98MB。
- 验证与产物：
  - Unit50 新增 `testV71b`（节流/条带裁剪/夜间去高光/无 clipPath 无渐变/收起即抓帧 + IGN 两条路径/不同 stem/短名/不同主机/WordPress 变体/Verge 序号/futurecdn 共 14 条）并更新 v7.1 断言，`RESULT pass=1142 fail=0`。
  - 截图：`work/shots/v71b/`（仓库 `screenshots/v71b/`）：`panel_day.png`、`panel_day_zoom.png`、`panel_night.png`、`panel_night_zoom.png`、`panel_expanded_day.png`、`panel_expanded_night.png`。
  - 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,942,460 字节，sha256 `c06f9a31…`，未升级版本号，未提交，未推送；按长期规则等用户确认「升级版本上传github」）。

### v7.1c 补充（2026-12-22 14:28）：彻底去掉面板顶部白色高光/浅色描边
- 用户提醒「总结面板顶部白边记得处理一下」：除夜间白色高光外，日间顶部仍有白色高光（alpha 140）+ `#ececec` 浅描边，在深色图片上方同样呈亮线。
- 修复：`FrostBg` 删除 `edgePaint` 及顶部 `canvas.drawLine` 高光；描边改为中性细线（日 `0x26000000`、夜 `#333333`，alpha 随展开度 50%→100%）。
- 验证：Unit50 `testV71b` 断言改为不含 `edgePaint`/`drawLine` 且描边色为中性细线，`RESULT pass=1142 fail=0`；模拟器 rss35 浅/深色收起态（彩色图片背景）与展开态截图确认顶部无亮线（顶部 y≈2178 为 ~122 暗细线 / 夜间 ~83 暗细线，无白边）；截图 `work/shots/v71b/` 与 `screenshots/v71b/` 已更新为 v7.1c 版本。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,942,460 字节，sha256 `2b6430c6…`，未升级版本号，未提交未推送）。

### v7.1d 补充（2026-12-22 14:44）：去掉面板描边 + 滚动抓帧移出滚动回调
- 反馈（用户）：越改越丑、多了一道黑边；页面滚动不跟手不流畅。
- 黑边根因：v7.1c 的中性细描边（日 `0x26000000`、夜 `#333`）在面板四周画出可见暗线。修复：`FrostBg` 完全移除 `strokePaint`/`strokePath`/`ensureStrokePath`，面板只由模糊快照、遮罩与圆角定义，无任何描边或高光。
- 滚动不跟手根因：v7.1b/c 在 `onPageScrollReported` 的滚动回调帧内同步执行 `captureFrost()`（`stage.draw` 软件绘制 WebView）且间隔 32ms，占用 UI 线程导致滚动掉帧。修复：`scheduleFrostRefresh` 一律 `postDelayed` 延后执行（不再同步抓帧），基础间隔 `FROST_MIN_INTERVAL` 32→80ms（约 12fps），并按单次 `stage.draw` 耗时自适应拉长间隔（≥8ms→160ms、≥4ms→110ms、否则 80ms），滚动停止后最后一次抓帧在 ≤80–160ms 内补齐。
- 验证：Unit50 更新断言，`RESULT pass=1142 fail=0`；模拟器 rss35 浅/深色收起态与展开态截图确认无任何黑边/白边（顶部像素与面板内部连续，无描边行）；慢速 3s 滑动中连续截屏饱和度 0→18→70→66→0→68 连续变化，确认实时刷新仍生效；无 FATAL。截图 `work/shots/v71b/` 与 `screenshots/v71b/` 已更新为 v7.1d。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,942,460 字节，sha256 `8cb49425…`，dex 已确认无 `strokePaint`、含 `frostInterval`；未升级版本号，未提交未推送）。

### v7.1e 补充（2026-12-22 14:58）：圆角全分辨率裁剪 + 整体磨砂（展开同样磨砂）+ 滚动零抓帧位移
- 反馈（用户）：① 面板圆角边缘模糊；② 文章滚动仍有卡顿感；③ 总结面板整体磨砂玻璃化（展开也是磨砂玻璃风格），重点优化透明滚动表现。
- 圆角模糊根因：v7.1b 把圆角遮罩烘焙进 1/8 降采样快照，放大后弧边发虚。修复：移除快照圆角遮罩与 `finishFrostPixels`；`aiCard.setClipToOutline(true)` + `Outline.setConvexPath`（顶部 14dp 圆角、底部方角的凸路径）在卡片层按全分辨率裁剪，硬件 AA 弧线清晰（API<21 回退 `clipPath`）。
- 展开态也磨砂：删除 `solidColor` 不透明面板层；`FrostBg.draw` 始终绘制模糊快照（`BitmapShader` + 本地矩阵）+ 垂直渐变遮罩（日 0x6c→0xa8、夜 0x78→0xac，按 bounds 缓存），展开时叠加 `0x5c * solid` 的额外遮罩（交叉淡入）保证总结文字可读；`captureFrost`/`scheduleFrostRefresh` 不再在展开态跳过，展开后抓取与展开高度匹配的快照；`finishAiAnim` 两个方向都调度一次抓帧；`collapseAiCard` 移除开始抓帧。
- 滚动优化（重点）：抓帧只在快照需要刷新时发生，滚动本身不再触发 WebView 绘制 —— `onPageScrollReported` 用 `deltaCss = pageScrollY - frostCaptureScrollY` 直接调用 `frostBg.setContentShift(-deltaCss * density)`，`FrostBg` 以 `BitmapShader` CLAMP + `Matrix.postTranslate` 平移位图（60fps 单次 GPU blit，零 UI 线程抓帧）；仅当位移超过面板高度 45% 或滚动停止（120ms 后）才调度重抓；抓帧一律 `postDelayed` 延后，基础间隔 100ms，按 `stage.draw` 耗时自适应 100/160/240ms；重抓后基线归零 `setContentShift(0f)`。
- 验证：Unit50 更新断言，`RESULT pass=1143 fail=0`；模拟器 rss35 浅/深色收起态（彩色图片背景）与展开态（磨砂玻璃 + 可读总结文字）截图确认：圆角弧线清晰（4× 放大无发虚）、无描边、展开仍透出模糊内容；展开态滚动后磨砂内容同步更新；慢速滑动中面板色彩连续变化；无 FATAL。截图 `work/shots/v71b/` 与 `screenshots/v71b/`（新增 `panel_corner_day.png`、`panel_corner_night.png`）。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,942,460 字节，sha256 `ddb9df7b…`，dex 含 `BitmapShader`/`setContentShift`、无 `finishFrostPixels`/`strokePaint`；未升级版本号，未提交未推送）。

### v7.1f 补充（2026-12-22 15:05）：滚动期间完全零抓帧（镜像平铺快照）
- 反馈（用户）：滚动依然有卡顿感，请排查解决。
- 根因：v7.1e 虽把抓帧移出滚动回调，但 `onPageScrollReported` 里仍有位移阈值（45% 面板高度）触发的重抓，且滚动停止 120ms 后抓帧；`captureFrost` 中 `stage.draw(c)` 为 WebView 软件绘制，在 UI 线程执行会卡掉正在进行的滚动帧；此外 `aiCard.setElevation(dp(6))` 的阴影在面板随滚动每帧 `invalidate` 时被重新合成。
- 修复：① 滚动期间不再抓帧 —— `onPageScrollReported` 只做 `frostBg.setContentShift(-deltaCss * density)`，删除 `thresholdCss` 位移阈值逻辑；新增 `frostSettleRunnable` / `scheduleFrostSettleRefresh()`（150ms 防抖），滚动停止 150ms 后才抓一次快照；`captureFrost` 开头移除该 settle 回调。② `FrostBg` 快照改为 `BitmapShader(CLAMP, MIRROR)` 竖直镜像平铺，位移 `shift = contentShift % (2 * 高度)`，长距离滚动无缝平铺（不再 CLAMP 拉伸边缘）。③ 删除 `aiCard.setElevation`，消除每帧阴影重合成。
- 验证：Unit50 更新断言，`RESULT pass=1144 fail=0`；模拟器 rss35 慢速滑动中磨砂随滚动 1:1 平移、停止后 150ms 快照刷新，浅/深色收起与展开无 FATAL；gfxinfo 中位 53ms（swiftshader 软渲染基线）。

### v7.1g 补充（2026-12-22 15:17）：收起动效打磨（不再生硬）
- 反馈（用户）：点击收起的视觉反馈效果很生硬。
- 根因：① `animateAiBody` 收起时 `aiBodyWrap` 的 `topMargin = 8dp` 不参与动画，高度收到 1px 后 `finishAiAnim` 再 `GONE` 掉，卡片在动画末尾突然再缩 ~9dp（展开开始同样跳一下）；② 收起沿用展开的强减速曲线（`PathInterpolator(0.22, 1, 0.36, 1)`，前 25% 时间走完 60% 距离）——起步近乎瞬移再拖尾，观感硬；③ 收起动画期间 `FrostBg` 用 `sy = 卡片高/快照高` 把 1/8 快照垂直拉伸/压扁到当前高度，模糊背景被挤压后在动画结束重抓时跳变；④ 按钮使用 `RssDialog.pressBg` 的 `StateListDrawable`，按下/抬起是整块灰色圆角矩形硬切换，无过渡；⑤ 标签在触摸瞬间就从「收起」翻成「点击展开」，面板还没收完。
- 修复：
  - `animateAiBody` 同时动画 `height` 与 `topMargin`（展开 0→8dp、收起 8dp→0，`finishAiAnim` 按状态归位，收起 `endH = 0`），消除首尾跳变。
  - 收起改用 `easeInOut()`（`PathInterpolator(0.4, 0, 0.2, 1)`，API<21 `AccelerateDecelerateInterpolator`）与 `COLLAPSE_MS = 340`；展开仍 `easeOut()` 420ms。
  - `FrostBg.draw` 改为等比缩放 + 底边对齐：`sy = sx`、`drawnH = snap.height * sy`、`postTranslate(b.left, b.bottom - drawnH + shift)`，面板高度变化时模糊背景锚定在底边、与页面内容保持对齐，不再被压扁/拉伸（MIRROR 平铺补足上方区域）。
  - 「收起」按钮去掉硬灰色按压背景（`setBackgroundDrawable(null)`），改为按压缩放 + 渐隐（0.92 / alpha 0.5，90ms 减速）与松手回弹（1.0 / alpha 1.0，220ms 减速），以右侧文字为轴心；`onTouch` 返回 false 不影响点击。
  - `collapseAiCard` 不再立即 `refreshAiCard()`，改在 `finishAiAnim(false)` 落地时把标签翻为「已生成 · 点击展开」。
- 验证：Unit50 新增 `testV71g`（等比/底边对齐、margin 动画、easeInOut、落地翻标签、软按压反馈共 4 条），`RESULT pass=1148 fail=0`；模拟器 rss35 将系统动画时长调为 5× 后用 `screenrecord` 录屏逐帧测量：收起期间标题 y 从 896 单调平滑过渡到 1120（S 曲线，首尾缓、中段快，无跳变），标签在动画落地的最后一帧（f53）才翻为「已生成 · 点击展开」；面板底部模糊彩色条在收起各帧位置稳定无挤压；长按「已生成 · 点击展开」截屏确认按压为柔和变暗/缩小、无灰色块；浅/深色收起与展开、滚动后磨砂正常，无 FATAL。截图更新 `work/shots/v71b/` 与 `screenshots/v71b/`（新增 `collapse_sequence.png`、`press_feedback.png`）。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,942,460 字节，sha256 `d44effab…`，dex 含 `easeInOut`/`topMarginOf`/`setTopMargin`/`scheduleFrostSettleRefresh`、无 `thresholdCss`；未升级版本号，未提交未推送）。

### v7.1h 补充（2026-12-22 15:32）：面板边缘立体感（软阴影 + 顶部柔光）+ 滚动停下时磨砂无缝交叉淡入
- 反馈（用户）：① AI 总结面板的边缘不清晰，看起来很平；② 滚动页面到停下来的时候，透明部分的画面会卡顿一下。
- 边缘/扁平根因：v7.1d 去掉全部描边后，面板仅靠半透明模糊与背景区分，没有阴影与高光层次，边界发虚、观感扁平。修复（不加任何描边线，避免重现白边/黑边）：
  - 新增 `PanelShadow`（Drawable）：顶部 14dp 圆角矩形路径裁剪 + 26dp 垂直渐变（日间 `0x2e000000` 18%、夜间 `0x66000000` 40%，顶部透明到底部满色）；独立 `aiShadow` View 位于卡片下方（z 序在卡片之前），高度 26dp+14dp，底边对齐后向上平移 `cardHeight - 14dp`，使渐变满色线正好落在卡片顶边、余下 14dp 伸到卡片圆角后方，阴影贴合圆角弧线而非直线截断；在卡片 `OnLayoutChangeListener` 中随高度实时更新（展开/收起/拖拽全程跟随）。卡片绘制为不透明快照+遮罩，覆盖重叠区，仅圆角缺口透出阴影。
  - `FrostBg.draw` 末尾增加顶部柔光（sheen）：`LinearGradient` 白色→透明，高 18dp（夜间 alpha `0x18`、日间 `0x22`），按 `bounds.top` 缓存，给玻璃顶缘一层受光高光（非 1px 线）。
- 滚动停下卡顿根因：v7.1f 滚动停止 150ms 后 `captureFrost()` 重抓快照，`setSnapshot` 瞬间替换位图并把 `contentShift` 归零——旧快照（滚动中镜像平铺、已偏离实际背景）直接跳到新快照，产生一次可见「跳变/卡顿」。修复：
  - `FrostBg.setSnapshot(Bitmap b, float oldShift)`：保留旧快照 `prevSnap/prevShader/prevShift`，新快照到达时启动 220ms `DecelerateInterpolator` 交叉淡入（旧层不透明在下、新层按 `snapMix` 透明度叠加在上，数学上为精确线性混合）；旧层按 `oldShift = -(pageScrollY - frostCaptureScrollY) * density` 保持自身滑动位置，与新层底边对齐一致；淡入结束释放旧层引用。
  - `captureFrost()` 每次新建快照位图（不再复用 `frostBmp`，避免淡入期间旧位图被改写），并把 `oldShift` 传入 `setSnapshot`。
- 验证：Unit50 新增 `testV71h` 3 条（软阴影贴合圆角并随高度移动、顶部柔光、交叉淡入 + oldShift + 独立位图）并更新 v7.1 断言，`RESULT pass=1151 fail=0`；模拟器 rss35：日间/夜间收起与展开截图确认面板顶部有柔和阴影与顶部柔光、圆角清晰、阴影贴合圆角、无任何描边亮线/黑线（`panel_edge_zoom_day.png`、`panel_corner_night.png`）；`animator_duration_scale=5` 录屏滚动停止：页面停后磨砂背景由旧图逐帧渐变到新抓取内容（`scroll_stop_fade.png`，帧 27→45 连续过渡无单帧跳变）；慢放收起录屏确认阴影全程跟随面板顶边；滚动 gfxinfo 与旧版持平，无 FATAL。截图 `work/shots/v71b/` 与 `screenshots/v71b/` 已更新（新增 `panel_edge_zoom_day.png`、`scroll_stop_fade.png`，更新 `panel_corner_night.png`）。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,946,556 字节，sha256 `4c01c360…`，dex 含 `PanelShadow`/`sheenPaint`/`prevShader`/`snapMix`/`oldShift`、无 `strokePaint`；未升级版本号，未提交未推送）。

### v7.1i 补充（2026-12-22 15:59）：磨砂背景实时跟随滚动 + 拟真玻璃边缘（模糊投影 + 顶部高光描边）
- 反馈（用户）：① 磨砂面板的画面还是没有跟随内容实时滚动；② 面板边缘加阴影的做法太粗糙，要清晰拟真的质感。
- 实时跟随（`RssArticleActivity`）：
  - 根因：v7.1f 为消除滚动卡顿，滚动期间完全不抓帧，仅把旧快照按位移平移（镜像平铺）；旧快照只包含抓帧瞬间面板后的条带，滚动稍远后镜像内容与真实背景不符，且 150ms 后才重抓，观感上「背景不跟随内容」。
  - 修复：滚动回调在 `setContentShift(-deltaCss * density)` 平移快照的同时调用 `scheduleFrostRefresh(0L)`（节流 `FROST_MIN_INTERVAL = 90ms`，按单次 `stage.draw` 耗时自适应 90/160/240ms），抓帧仍全部 `postDelayed` 延后、绝不同步于滚动回调；`scheduleFrostSettleRefresh()` 保留用于停止后的最终帧。`captureFrost()` 开头同时移除 `frostRunnable` 并清 `frostRefreshPending`，避免与 settle 重复抓帧。
  - 交叉淡入对齐滚动：`FrostBg.draw` 中旧层位移改为 `(prevShift + contentShift) % pperiod`，淡入期间旧快照继续按实时滚动位移，与新快照保持同一页面位置（滚动中抓帧落地也不会错位）。
  - 实测（模拟器）`captureFrost` 单次 `stage.draw` 0–4ms（135×27 快照，1/8 降采样），抓帧间隔约 110ms；慢速滑动录屏逐帧确认面板模糊背景随文章内容实时变化（图片/文字区域切换时背景同步变化，`scroll_realtime_track.png`）；gfxinfo 中位 61ms（swiftshader 软渲染），无 FATAL。
- 拟真边缘（`RssArticleActivity`）：
  - 阴影重做：`PanelShadow` 不再用线性渐变条，而是把面板顶部圆角轮廓按 1/4 分辨率绘制成剪影位图，用 `RssFrost.blur(px, bw, bh, Math.round(7f * density / 4f), 3)` 做高斯近似模糊（约 7dp sigma、约 22dp 半影），再拉伸绘制到面板上方 26dp 条带（条带高 26dp+14dp，余下 14dp 藏在卡片圆角后，使阴影贴合圆角弧线）；颜色强度日间 `0x8a000000`、夜间 `0xc0000000`，随卡片高度 `translationY = -(cardHeight) + dp(14)` 实时跟随。
  - 玻璃高光：`FrostBg.draw` 顶部柔光收窄为 16dp（夜 `0x22`、日 `0x2c`），并叠加 1px 镜面高光描边：`rimPaint`（STROKE，宽 `max(1, 0.75dp)`）沿顶部圆角路径绘制，垂直渐变白色→透明（高 8dp，夜 `0x46`、日 `0x66`），仅顶部与圆角弧线发亮、向下快速衰减，形成清晰受光的玻璃倒角边；无传统 1px 纯色描边线。
  - 验证：模拟器日/夜收起与展开截图确认：顶部为平滑模糊半影（非灰带）、圆角清晰、顶部有细亮高光边且不刺眼、展开态文字可读（`panel_edge_zoom_day.png`、`panel_corner_night.png` 等）；收起/展开动画与滚动无回归，无 FATAL。
- 验证与产物：Unit50 更新 `testV71h` 并新增 v7.1i 断言（模糊剪影阴影、rim 高光、滚动期节流抓帧 + 旧层跟随 contentShift、移除重复抓帧回调），`RESULT pass=1152 fail=0`；截图 `work/shots/v71b/` 与 `screenshots/v71b/` 已更新（新增 `scroll_realtime_track.png`）；产物 `work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,946,556 字节，sha256 `ab2c10df…`，dex 含 `PanelShadow`/`rimPaint`/`rimPath`/`prevShift`、无调试日志；未升级版本号，未提交未推送）。

### v7.1j 补充（2026-12-22 16:45）：阴影收敛为轻微半影 + 磨砂层改为页面内 CSS backdrop-filter 实时 GPU 模糊（滚动零 UI 线程开销）
- 反馈（用户）：① 卡片阴影还是太明显；② 滑动又开始卡顿了；③ 要求彻底解决。
- 根因：v7.1i 在滚动期间每 90ms 在 UI 线程执行 `captureFrost()`（`stage.draw` 软件重绘 WebView + 位图分配 + 像素模糊 + 位图上传 + 220ms 交叉淡入动画持续 `invalidateSelf`），与滚动帧争抢 UI 线程；同时阴影 alpha 过高（夜 `0xc0000000` 75%、日 `0x8a000000` 54% 黑）。
- 阴影收敛（`RssArticleActivity`）：`PanelShadow` 颜色改为日间 `0x2c000000`（17%）、夜间 `0x52000000`（32%），模糊 sigma 7dp→6dp，条带 `26dp+14dp`→`20dp+14dp`（`dp(20)` zone，`translationY = -(bottom - top) + dp(14)` 同步调整），保留贴合圆角的柔和半影与 1px 玻璃高光描边。
- 彻底方案 —— 实时磨砂交给 WebView 合成器（CSS `backdrop-filter`）：
  - 页面模板（`buildHtmlWith`）新增 `<style id="rss-frost-css">`：`#rss-frost{position:fixed;left:0;right:0;bottom:0;height:0;display:none;pointer-events:none;z-index:2147483000;border-radius:14px 14px 0 0;-webkit-backdrop-filter:blur(12px);backdrop-filter:blur(12px);}`，并在 body 末尾插入 `<div id="rss-frost"></div>`；内联脚本定义 `window.__rssFrost(h,on)`（按卡片高度 px 设置 div 高度并显示/隐藏）并通过 `RssScrollBridge.frostSupport(ok)` 上报 `CSS.supports('backdrop-filter','blur(2px)')`。
  - `ScrollBridge` 新增 `@JavascriptInterface frostSupport(boolean)` → `onFrostSupportReported(owner, ok)`；`RssArticleActivity` 新增 `frostCssSupported` / `frostLive` 状态与 `updateFrostDom()`（把 `aiCard` 高度换算为 CSS px 推给当前页面，同时隐藏暂存页的层）、`frostUseLive()`（页面先显示 CSS 层、70ms 后 `frostLiveRunnable` 将原生 `FrostBg.setLive(true)` 交接，避免切换闪烁）、`frostUseSnapshot(captureNow)`（面板/页面运动时切回原生快照并同步抓帧、隐藏 CSS 层）。
  - `FrostBg` 新增 `live` 模式：`draw()` 在 `live` 时跳过快照/旧层/底色（`if (!live) { ... }`），只绘制遮罩渐变、展开 scrim、顶部 sheen 与 rim 高光；`setSnapshot` 在 live 时不做交叉淡入。滚动期间 Chromium 合成器在 GPU 上逐帧模糊文章，与内容 1:1 实时对齐，UI 线程零抓帧、零 shader 位移、零卡片重绘。
  - 过渡期切回原生快照（保证不闪烁/不错位）：展开/收起开始（`toggleAiCard`/`collapseAiCard`）、标题栏拖拽开始与回弹/取消结束、翻页拖拽开始（`beginPagerDrag`，在设置 `pagerDir` 前）、页面重载/切换（`loadPageInto`，wv==webView 时）；`finishAiAnim` 后的卡片布局回调（`aiAnim == null && pagerDir == 0 && pagerAnim == null && !promotePending`）或翻页取消/提交（`onPagerCancelled`/`onPagerCommitted`/`promoteNow`/`fallbackPromote`）后调用 `frostUseLive()` 交还给 CSS 层；`pageLoading` 期间不启用 live。
  - 回退：WebView 不支持 `backdrop-filter` 时 `frostCssSupported == false`，保持 v7.1f 行为（滚动仅 `setContentShift` 平移快照 + 150ms settle 后抓帧），`scheduleFrostRefresh` 仅用于快照与回退。
- 验证：
  - Unit50：更新 `testV71h`（新阴影色/6dp sigma、`oldShift` 判定）与 v5.6.42 的 `loadPageInto` 断言，新增 `testV71j` 6 条（阴影参数、CSS 层与脚本、状态/桥接/高度同步、live 跳过快照、滚动零 frost 工作、过渡期快照接管），`RESULT pass=1157 fail=0`。
  - 模拟器 rss35：日/夜收起与展开截图确认磨砂为实时高斯模糊（vivid 条纹图在面板后呈平滑色彩过渡）、阴影仅为轻微半影、边缘圆角干净无白边（`panel_day.png`、`panel_expanded_day.png`、`panel_night.png`、`panel_expanded_night.png`、`panel_edge_zoom_day.png`）；慢速滑动录屏逐帧统计面板区域颜色持续变化，且中段帧面板内模糊色与面板上缘紧邻内容列对齐（`scroll_realtime_frames.png`）；`animator_duration_scale=5` 慢放录屏确认展开/收起全程背景保持磨砂无空白/突变（`expand_collapse_sequence.png`）；标题栏拖拽回弹/拖拽收起、顶部边缘下拉取消后实时模糊均正常恢复，无 FATAL。
  - 性能对比（同一脚本 8 次 400ms 滑动，swiftshader 软渲染）：无 CSS 模糊的隔离包慢 UI 线程 34 / 中位 57ms（优于 v7.1i 的 61 / 57ms，证明 live 管线本身零滚动开销）；带 `backdrop-filter` 时慢 UI 线程 96 / 中位 65ms —— 增量来自 swiftshader 以 CPU 执行 GPU 模糊的软件模拟，真机硬件 GPU 下模糊由合成器承担，UI 线程无额外工作。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,946,556 字节，sha256 `cb49fa61f29afad4d012f5f1f849f1fc5dc0ba0001e416e094eb196a37e82c04`，dex 含 `backdrop-filter:blur(12px)`/`__rssFrost`/`frostSupport`；未升级版本号，未提交未推送）；截图 `work/shots/v71j/` 与 `screenshots/v71j/`。

### v7.1k 补充（2026-12-22 17:10）：磨砂层向上出血消除顶部色块 + 展开/收起/拖拽全程使用整块对齐快照
- 反馈（用户）：① 面板还是有一道色块；② 展开收起过程面板没有实时变化，有不同步感。
- 色块根因：CSS `backdrop-filter` 的采样区域被限制在元素边框盒内（边缘 clamp），面板顶边以上的文章内容不参与模糊；当一行文字/图片被面板顶边切开时，面板内只模糊下半截，在顶边下方形成一道突兀的暗色带（与上方清晰内容不连续）。
- 修复（`buildHtmlWith`）：`#rss-frost` 向上多出 24px（`height = h + 24`，由 `__rssFrost` 设置），再用 `clip-path: inset(24px 0 0 0 round 14px 14px 0 0)` 裁回面板矩形——额外 24px 让模糊采样到顶边以上的文章，可见区域仍是圆角面板；同时模糊半径 `blur(12px)`→`blur(10px)` 以贴近原生快照的模糊量（约 9dp sigma），减小交接时的观感差异。
- 展开/收起不同步根因：v7.1j 过渡期切回原生快照，但 `captureFrost` 只抓面板当前高度（收起态 1/8 条带）；展开时新露出的区域没有快照数据，只能靠 MIRROR 镜像平铺填充，看起来像静态/镜像背景、与面板高度不同步；拖拽时快照又随卡片整体平移，与文章错位。
- 修复（`RssArticleActivity`）：
  - 新增 `frostCaptureHeight()`：快照覆盖高度取「当前卡片高度」与「完全展开卡片高度」的较大值（用 `measureWrapHeight(aiBodyWrap, bodyWidth())` 计算展开高度）。
  - `captureFrost()` 改为抓取底边对齐、向上多出 `extra = capH - h` 的整块条带（`sh = capH / FROST_SCALE`、`c.scale(sw/w, sh/capH)`、`c.translate(dx, dy + extra)`、`c.clipRect(-dx, -dy - extra, w - dx, h - dy)`）；`dy` 使用卡片静止布局位置（`+ Math.round(aiCard.getTranslationY())` 抵消拖拽位移），因此快照始终映射到卡片静止处背后的文章。`FrostBg.draw` 本就等比缩放 + 底边锚定，卡片高度变化时只是露出/裁掉快照上部，任意高度下都与文章 1:1 对齐（无镜像、无静态错位）。
  - 拖拽对齐：标题栏拖拽时 `frostBg.setContentShift(-ty)` 让快照钉在文章上（不随卡片滑动）；新增 `animateCardToRest(boolean liveAfter)` 用 `ValueAnimator` 同步动画 `translationY` 与 `contentShift = -ty`，回弹/取消结束归零并调用 `frostUseLive()`；`collapseAiCard` 改用 `animateCardToRest(false)`；`resetAiForArticle`/`onDestroy` 取消 `cardBackAnim`。
- 验证：
  - Unit50：更新 v7.1j 断言（blur(10px)、clip-path、`animateCardToRest`），更新 v7.1b 的 clipRect 断言，新增 `testV71k` 3 条（24px 出血 + clip-path、展开高度快照 + 裁剪、静止位置映射 + 拖拽 contentShift + animateCardToRest），`RESULT pass=1160 fail=0`。
  - 模拟器 rss35：文字行跨面板顶边（`bleed_text_edge_day.png`）与彩色图跨顶边（`bleed_image_edge_day.png`）截图确认模糊从上方内容连续渗入面板、不再出现从顶边硬起的暗色带；夜间同样正常（`panel_night.png`）；`animator_duration_scale=5` 慢放录屏逐帧检查展开（`expand_sequence.png`）与收起（`collapse_sequence.png`）：面板任意高度下背景均为背后文章的真实模糊（`collapse_midframe_aligned.png`），无镜像填充、无空白帧；标题栏小拖拽回弹与拖拽收起后实时模糊正常恢复；无 FATAL。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,950,652 字节，sha256 `c4e5f507c464490ee54610cddde04401f40a45426c299c228a46b0f47f30ec45`，dex 含 `clip-path:inset(24px`/`frostCaptureHeight`/`animateCardToRest`；未升级版本号，未提交未推送）；截图 `work/shots/v71k/` 与 `screenshots/v71k/`。

### v7.1l 补充（2026-12-22 19:05）：修复半透明玻璃下透出的阴影条带（顶部「断层」/色块）
- 反馈（用户）：「有断层」（附截图：收起态面板顶部内侧有一道灰色条带，底部是一条笔直的硬边，约在面板顶边下 15dp 处）。
- 根因：v7.1j 起磨砂卡片在静止态只绘制半透明遮罩（veil + 展开 scrim + sheen + rim），模糊背景交给页面 CSS 层。而 `PanelShadow` 阴影条带仍按 v7.1h 设计向卡片后方延伸 14dp（让阴影贴合圆角弧线），此前卡片绘制不透明快照时被完全遮住；改为半透明玻璃后，这段位于卡片后方的阴影（日间 17% 黑）透过玻璃显示出来，并在条带底边（卡片顶边 + 14dp）戛然而止，形成「顶部一条灰带 + 一条硬边」的断层/色块。像素实测：顶边下 238→222 渐变后在 2607 行突跳到 247（白色玻璃），与 14dp 条带高度吻合。
- 修复（`RssArticleActivity.PanelShadow`）：
  - `draw()` 中先构造卡片圆角剪影（`holeRect.set(b.left, b.top + zone, b.right, b.bottom + radius * 2f)`，顶部 14dp 圆角，与卡片轮廓一致），API 26+ 用 `canvas.clipOutPath(hole)`、旧版用 `canvas.clipPath(hole, Region.Op.DIFFERENCE)` 把卡片区域从阴影绘制中挖掉，只保留玻璃外侧的半影；新增 `import android.graphics.Region`。
  - 阴影的强度、模糊参数与条带位置均未改变（仍是日间 `0x2c000000` / 夜间 `0x52000000`、6dp sigma、20dp+14dp 条带），面板上方的柔和半影与 1px 高光描边保留。
- 验证：
  - Unit50：新增 `testV71l`（断言 `holeRect`/`clipOutPath`/`DIFFERENCE`/`restoreToCount`/`Region` 导入），`RESULT pass=1161 fail=0`。
  - 模拟器 rss35：日间收起态（`panel_text_day.png`、`panel_edge_zoom_day.png`）确认面板顶边下灰色条带与硬边完全消失，玻璃为干净的浅色磨砂，跨顶边的文字行在玻璃内呈柔和模糊；彩色图后（`panel_image_day.png`）模糊连续；展开态（`panel_expanded_day.png`）与夜间收起/展开（`panel_night.png`、`panel_expanded_night.png`）均无条带、无白边；标题栏拖拽收起后滚动、拖拽回弹正常，无 FATAL。
  - 性能：仅改动阴影绘制裁剪，滚动路径未变（swiftshader 软渲染下 50th 69–73ms、慢 UI 线程 ~105，与 v7.1j/k 同量级；模糊由真机 GPU 合成器承担）。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,950,652 字节，sha256 `3ef694423ab418e2da6c4346a5e718990da07314b6685557c9d4e18ada188fbc`，dex 含 `clipOutPath`/`holeRect`；未升级版本号，未提交未推送）；截图 `work/shots/v71l/` 与 `screenshots/v71l/`。

### v7.1m 补充（2026-12-22 21:30）：消除展开/收起时透明磨砂画面的「顿一下」
- 反馈（用户）：整体效果不错了，但 AI 总结展开收起的时候，面板底部透明画面会有顿一下的感觉。
- 根因（三处叠加，都发生在「原生快照 ↔ 页面实时 CSS 磨砂」的交接瞬间）：
  1. 模糊量不一致：页面实时层是 `backdrop-filter: blur(10px)`（σ = 10dp）；原生快照固定 `RssFrost.blur(..., 3, PASSES)`，在 1/8 采样下 σ≈27.7 设备 px，在 3.5x 屏上只有 7.9dp（比 CSS 清晰约 21%），交接时画面突然变锐/变糊。
  2. 纵向映射误差：`FrostBg.draw` 用 `sy = sx`（横向比例）绘制快照，而抓取时 `sh = capH / 8` 向下取整，快照被纵向压缩约 0.9%（展开高度下顶部偏移约 6px），交接时模糊画面轻跳。
  3. 动画结束仍有冗余抓帧：`finishAiAnim` 的 `scheduleFrostRefresh(0L)` 在落位瞬间再软件重绘 WebView 一次并触发 220ms 交叉淡入，70ms 后才切回实时 CSS 层。
- 修复：
  - 新增 `frostBlurRadius(float density)`：按密度反解 3-pass 盒式模糊半径 `r = round((sqrt(4σ²+1)-1)/2)`，σ 取 `blur(10px)` 等效的 1/8 采样值；3.5 密度 → r=4（σ≈10.2dp，与 CSS 10dp 吻合），2.625 密度 → r=3。`captureFrost` 改用它，不再硬编码 3。
  - `FrostBg` 记录 `snapDesignH`/`prevDesignH`（抓取时的设计高度 capH），绘制时 `sy = designH / snapshot.getHeight()`（横向仍 sx），任意面板高度都 1:1 还原文章坐标并底部锚定；`sh` 改为向上取整 `ceil(capH / 8)` 不丢行；`setSnapshot(bmp, oldShift, capH)` 传入设计高度。
  - `finishAiAnim` 在 `frostCssSupported` 时不再 `scheduleFrostRefresh(0L)`：动画开始时抓取的快照已覆盖展开高度且与文章对齐，结束后由布局回调 `frostUseLive()` 直接把背景交还 CSS 实时层（70ms 预渲染后切换），仅在无 CSS 支持的回退路径保留落位抓帧。
- 验证：
  - Unit50：同步更新 v7.1 / v7.1g / v7.1h / v7.1k / v7.1e 断言，新增 `testV71m` 3 条（密度模糊半径、designH 1:1 映射 + ceil、去掉落位抓帧），`RESULT pass=1164 fail=0`。
  - 模拟器 rss35：常规 420dpi（2.625）与临时 `wm density 560`（3.5，对应 3.5x 屏）两种密度下均无崩溃；560dpi 下取「收起前静止帧（CSS 实时）」与「收起中段帧（原生快照）」同一底部无文字区域做对比：纵向互相关峰值在 dy=0（0.9937），均值/方差一致（std 13.13 vs 13.25），说明模糊量与对位已匹配、交接无跳变。
  - 日/夜收起展开、展开态滚动与收起后滚动的实时模糊均正常；无 FATAL。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,950,652 字节，sha256 `b2d3e5ea1afca75bd6e5a2a19b8bfafcd7e3801e09b329a133e9ec67ffa5336c`，dex 含 `frostBlurRadius`/`snapDesignH`；未升级版本号，未提交未推送）；截图 `work/shots/v71m/` 与 `screenshots/v71m/`。

### v7.1n 补充（2026-12-22 21:58）：收起落位不再「渲染没跟上」+ 磨砂玻璃更透明（文字加光晕保可读）

- 反馈（用户）：① 还是有这种情况，主要是收起来的时候，类似渲染没跟上的感觉；② 面板可以调得更透明一点，但要保持文字可读性。
- 根因（落位交接的时序与观感）：
  1. 交接时机是写死的：`frostUseLive()` 推给页面 CSS 层后固定 70ms 就 `frostBg.setLive(true)` 把原生快照撤掉。收起结束时 WebView 需要新建并绘制 `backdrop-filter` 图层（首次合成该层需要额外一帧），一旦超过 70ms，快照已撤而实时模糊还没上屏，露出的就是 WebView 里未模糊的原始页面 → 「渲染没跟上」的闪顿；耗时还随设备负载波动。
  2. 即使页面已就绪，快照（1/8 采样模糊）与 CSS 实时模糊仍略有差异，交接是整帧硬切：慢放逐帧实测落位瞬间面板区域均值差 1.47、最大 8（全区域均匀变化），观感上像低清预览突然被正片替换 → 「顿一下」。
  3. 插桩排查（临时 `Log.d`，测完已移除）：420dpi 下收起开始时的同步抓帧 `captureFrost` 仅需 2ms（展开 4ms），不是卡顿来源；真正耗时段是 `useLive` 推送 → 页面 `frostReady` 回报 53–60ms，且旧逻辑在 70ms 固定撤快照，未等页面确认。
- 修复（`RssArticleActivity`）：
  - 页面握手：`window.__rssFrost(h,on)` 记录 `d.__h`（当前高度）与 `d.__rdy`（已就绪），显示或高度变化时递增 `__rssFrostGen`，经「双 `requestAnimationFrame` + `setTimeout(0)`」确认包含磨砂层的帧已绘制后回调 `RssScrollBridge.frostReady()`；隐藏时清 `__rdy` 并递增 gen 取消未完成回报；同高度且已就绪时直接返回不重复触发。
  - 桥接：`ScrollBridge.frostReady()` → `onFrostReadyReported(owner)`（校验 `owner == webView`、`frostLive`、无动画/翻页/加载、卡片有高度），此时才移除兜底并 `frostBg.setLive(true)`；`frostLiveRunnable` 不再推 DOM，降级为 260ms 兜底（页面 JS 异常时仍能进入 live）。
  - 快照淡出：`FrostBg` 增加 `snapOut`（1=快照完全覆盖，0=实时 CSS 层）与 `liveAnim`；`setLive(true)` 用 180ms `LIVE_FADE_MS`（DecelerateInterpolator）把快照 alpha 1→0 叠在 CSS 层上淡出，结束后 `snapOut=0` 完全跳过快照（滚动期零开销）；`setLive(false)` 取消动画并立即 `snapOut=1` 让快照瞬时盖住。`draw()` 以 `snapOutA = live ? snapOut : 1f` 统一控制快照/旧层 alpha，底色填充仅在 `!live` 时绘制。
  - 更透明 + 可读性：遮罩渐变夜间顶 `0x78`→`0x58`、底 `0xac`→`0x92`，日间顶 `0x6c`→`0x4e`、底 `0xa8`→`0x8e`；展开附加 scrim `0x5c`→`0x44`（收起态不透明度约 66%→57%、展开约 78%→69%）。新增 `applyAiTextHalo(TextView)`：标题/「AI 总结」/右上按钮/摘要正文统一加 3dp 柔光晕（夜间 `0xa6000000`，日间 `0xa6ffffff`），在更薄的玻璃上压住明亮/高饱和背景保证文字对比度。
- 验证：
  - Unit50：更新 v7.1 / v7.1e / v7.1h / v7.1j / v7.1k 相关断言（新遮罩值、`snapOutA`/`outA` 绘制、`frostReady`/260ms 兜底、`__rssFrost` 新脚本），新增 `testV71n` 4 条（双 rAF 握手与 gen、只在页面确认后撤快照 + 兜底、180ms 快照淡出与零值跳过/回退瞬时覆盖、更透明数值与文字光晕），`RESULT pass=1166 fail=0`。
  - 模拟器 rss35（420dpi 与临时 560dpi 3.5x）：慢放（`animator_duration_scale=5`）收起录屏逐帧统计——面板顶边单调平滑（420dpi 865→1089px、560dpi 623→1055px，无跳帧）；落位后玻璃区域只做连续微小变化（420dpi 均值 42.6→45.9、Δ≤0.13/帧；560dpi 79.6→82.0），无任何露出未模糊页面的帧；展开/收起、拖拽收起、滚动实时模糊均正常，无 FATAL。
  - 截图：日/夜收起与展开（`panel_day.png`、`panel_expanded_day.png`、`panel_night.png`、`panel_expanded_night.png` 及 `*_zoom.png`）确认彩色图透出更明显、玻璃更通透，标题与摘要文字在彩色模糊背景上仍清晰可读；`collapse_midframe.png`、`collapse_after_landing.png` 为慢放动画中段/落位帧。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,950,652 字节，sha256 `90947b1ac5d9aa18bc81c540ae5749cc13099d3224bc92d5ac60376266f24cce`，dex 含 `frostReady`/`snapOut`/`LIVE_FADE_MS`/`applyAiTextHalo`、无调试日志；未升级版本号，未提交未推送）；截图 `work/shots/v71n/`。

### v7.1o 补充（2026-12-22 22:25）：收尾彻底不交接——静止态保持原生快照，实时层只在滚动时淡入

- 反馈（用户）：底部还是会顿一下，能否彻底解决。
- 根因（为什么 v7.1n 仍会顿）：交接动作本身发生在面板「落位静止」的瞬间，任何在该时刻改变画面的行为都会被看到：
  1. `finishAiAnim` 落位后布局监听立即 `frostUseLive()` → `updateFrostDom()` 显示 CSS `backdrop-filter` 图层。WebView 首次合成该图层要占用渲染线程/GPU，正好撞上动画最后一帧，真机负载高时会掉帧；同时 `setLive(true)` 立刻启动 180ms 快照淡出，把两种不同实现的模糊（原生 1/8 采样栈式模糊 vs Chromium 全分辨率高斯模糊）在静止画面里交叉淡化，即使 σ 已对齐也会被看成「顿一下」。
  2. 点击展开/收起瞬间 `frostUseSnapshot(true)` 会同步执行 `captureFrost()`（WebView 软件绘制），真机上可能占用 UI 线程若干毫秒，动画第一帧就可能被拖延。
  3. 落位时还叠加了 `refreshAiCard()` 标签文字变更 + `requestLayout()`，进一步增加落位帧工作量。
- 修复（`RssArticleActivity`）：
  - **静止态永不交换背景**：`FrostBg.setLive(true)` 不再自动启动淡出，只把页面 CSS 层垫在快照下面；新增 `fadeSnapshotOut(ms)` 由明确时机调用（滚动开始、页面重载/换页），`snapshotCovers()/isFadingOut()` 供状态判断；`setLive(false)` 仍立即 `snapOut=1` 让快照瞬时覆盖。
  - **落位只做准备**：`frostUseLive(boolean fade)` 增加 fade 参数；布局监听在面板动画结束后若快照仍覆盖（`snapshotCovers()`）不再立即推送 CSS，而是 `frostArmSoon()` 延迟 320ms（`FROST_ARM_DELAY`）在空闲时 `frostUseLive(false)` 把实时层垫在快照下方并等待 `frostReady`（`frostFadeOnReady=false`，不淡出）。落位瞬间画面逐像素不变。
  - **滚动时才交接**：`onPageScrollReported` 在 CSS 可用但快照仍覆盖时，按滚动增量 `setContentShift(-deltaCss * density)` 让快照继续贴住文章，并调用 `frostUseLive(true)` / `fadeSnapshotOut(LIVE_FADE_MS)` 在内容运动中淡出快照；淡出结束后 `snapOut=0`，滚动恢复零 UI 线程开销。页面重载/换页/分页回弹仍 `fade=true`。
  - **预热快照消除点击卡顿**：在实时层静止且快照已隐藏时，`scheduleFrostWarm()`（`FROST_WARM_DELAY=300ms`，滚动停顿/就绪后触发）在 UI 线程空闲时调用 `captureFrost()` 把下一张快照预先画好（在 live 层下方不可见，画面无变化），`captureFrost` 末尾记录签名（文章 key、滚动位置、maxScroll、卡片宽、capH、夜间标记）；展开/收起点击时 `frostUseSnapshot(true)` 先 `frostWarmValid()` 校验签名，命中则跳过同步抓帧。实测展开收起点击时 warm=true，无 WebView 绘制。
  - **兜底安全**：`frostLiveRunnable` 兜底从 260ms 放宽到 600ms；若页面始终未回报 `frostReady`（页面 JS 缺失），不再淡出暴露原始页面，而是把 `frostCssSupported=false` 回退到原生快照路径。
- 验证：
  - Unit50：更新 v7.1j / v7.1n 相关断言，新增 `testV71o` 4 条（落位不交接/仅垫层、滚动贴合并淡出、预热快照签名复用、兜底安全），`RESULT pass=1172 fail=0`。
  - 模拟器 rss35（420dpi）：临时插桩确认——展开/收起点击均命中 `warm=true`（无同步 `captureFrost`），落位无抓帧；滚动后才出现预热抓帧；已移除临时日志。慢放（`animator_duration_scale=5`）收起录屏逐帧：顶边 865→1089px 单调平滑，落位后玻璃区完全静止（相邻帧 diff≤0.01）；收起落位 2s 后与落位时面板区域像素差 0.0。滚动后实时模糊正常、无 FATAL。
  - 截图：`shots/v71o/`（夜间收起/展开/滚动、日间收起、落位后静止帧）。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,950,652 字节，sha256 `25d6f2839a02fa1c13bfadd97aa4bd73e219acf5b787e3acf4901bf08eaccf35`，dex 含 `frostArmRunnable/frostWarmValid/fadeSnapshotOut`，无调试日志；未升级版本号，未提交未推送）。

### v7.1p 补充（2026-12-22 22:52）：切换上下篇时透明面板实时跟随滑动页面

- 反馈（用户）：还有一点瑕疵，在切换上下篇的时候，透明面板没有实时滚动（附截图为下拉切上一篇时面板里还是旧画面的静态快照，与滑动后的文章内容不一致）。
- 根因：v7.1o 的交割逻辑在 `beginPagerDrag()` 里直接 `frostUseSnapshot(true)`，切篇拖拽/回弹/落位动画全程用一张静止的旧文章原生快照垫底。面板下的页面在滑动，玻璃里的内容却纹丝不动，于是出现「没有实时滚动」的割裂感。页面内的 CSS `#rss-frost` 不能直接用，是因为 WebView 整体被 `setTranslationY` 平移时，其内部的 fixed 图层会跟着一起移出屏幕底部。
- 修复（`RssArticleActivity`）：
  - **反推把毛玻璃钉回屏幕底部**：`__rssFrost(h,on,off)` 新增第三个参数（CSS 像素），显示时写入 `d.style.bottom = off + 'px'`；`off` 为该页面当前 `translationY / density`。页面被平移 ty 后，其内部 fixed 图层设在 `bottom = ty/d` 上，可见毛玻璃区（裁剪后）恰好落在屏幕面板位置 `[H-h, H]`，由 WebView 自身视口把超出其覆盖范围的部分剪掉。这样两页各自只模糊自己覆盖的面板区段，页面接缝落在面板内时也是精确拼接。
  - **拖拽全程保持实时层**：`beginPagerDrag()` 在支持 CSS 时不再切快照，改为 `frostLive = true`；已预热（`frostBg.isLive()`）则调用新增的 `FrostBg.revealLiveNow()` 立即切到实时层（无淡出），未预热则保留快照并挂起 `frostFadeOnReady` 等页面回报后淡出；不支持 CSS 的旧 WebView 走原 `frostUseSnapshot(true)` 回退。
  - **每帧跟随**：`applyPagerOffset()` 在设置两页 translation 后调用新增 `updatePagerFrost()`，分别向 active/outgoing 与 staging/incoming 两个 WebView 推 `__rssFrost(hCss, true, ty/density)`（`pushPagerFrost` 把偏移保留两位小数）；边缘回弹（`pagerEdgeMode`）同样适用。
  - **握手兼容拖拽**：`onFrostReadyReported(WebView owner)` 改为在 UI 线程内校验 `owner == webView || owner == incomingWeb`；当 `pagerDir != 0 || pagerAnim != null` 时接受任一页面确认并（若需要）淡出快照，否则仍走原就绪流程；拖拽/落位/取消时由 `promoteNow` / `onPagerCancelled` 的既有 `frostUseLive` / `updateFrostDom` 收尾（`updateFrostDom` 推送偏移恒为 0）。
- 验证：
  - Unit50：更新 v7.1j / v7.1k / v7.1n 旧断言，新增 `testV71p` 4 条（`__rssFrost` 偏移参数、按页平移钉底、拖拽保持实时层与 `revealLiveNow`、拖拽期间接受两页 frostReady），`RESULT pass=1176 fail=0`。
  - 模拟器 rss35 夜间与日间（420dpi）慢速录屏切篇：
    - 下拉切上一篇（`input swipe 500→1750` 2.5s）：面板玻璃区逐帧明显变化（平均帧间亮度差 4–13，对比修复前静态快照接近 0），放大帧可见毛玻璃内的模糊文字随页面同步滑动；落位无跳变、无 FATAL。
    - 上滑切下一篇（`1900→420` 2.2s）：同一录制中玻璃区逐帧变化（差值 1.7–8），拖拽中面板内可见下一篇文章的模糊标题/正文行；落位稳定后帧差回到 ≈0。
    - 日间模式同样录屏验证：玻璃区逐帧变化（差值 2–15），面板明亮通透、模糊文字随页面移动。
    - 回归：切篇后滚动实时模糊、文章 1 展开/收起、顶部边缘回弹均正常，无 FATAL。
  - 截图：`work/shots/v71p/`（`switch_prev_midframe_night.png`、`switch_next_midframe_night.png`、`switch_prev_midframe_day.png`、对应 `*_zoom.png`、`after_switch_prev_night.png`），已同步到仓库 `screenshots/v71p/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,950,652 字节，sha256 `430520f6a32a013a691ddf27a730db4f24404be921dc30897a4f1ea9b28449be`，dex 含 `updatePagerFrost`/`revealLiveNow`、无调试日志；未升级版本号，未提交未推送）。

### v7.1q 补充（2026-12-22 23:30）：AI 翻译内容平滑加载与展示（入场 / 交叉淡入 / 原位收起 / 滚动锚定）

- 反馈（用户）：文章页 AI 翻译内容加载出来有点突然，希望以更优雅顺滑的方案加载展示翻译内容。
- 根因：旧实现四层叠加导致「突然」——（1）`startTranslate` 一次性给所有未译段落插入「正在翻译…」占位块，整页瞬间下跳并铺满占位；（2）每段译文到达时单帧替换 `textContent` 与 class，占位 1 行→译文多行的高度变化在一帧内完成，正文突然被推下；（3）开关翻译走整页 `reload()`，闪白且滚动复位；（4）视口上方译文块插入/展开时没有任何滚动补偿，阅读位置会被推走。
- 修复（`RssArticleActivity` + `RssLayout`）：
  - **页面运行时** `window.__rssTr(idx,st,txt)` / `window.__rssTrClear()`：新块从 `height:0 / padding:0 / margin:0 / opacity:0 / translateY(-6px)` 展开到自然高度与不透明，340ms `cubic-bezier(0.22,0.61,0.36,1)`；占位→译文/错误先 110ms 淡出旧文字，再 300ms 从原高度 h0 缓动到新高度 h1 并淡入；每块以 `__rssKey` 去重，重复/过期更新无副作用；无 WAAPI 时退回直接设置；动画结束 `rep()` 上报新滚动范围。
  - **占位随进度移动**：`startTranslate` 只为 `pendingIdx.get(0)` 插入占位；`onParagraph` 写入当前段并交叉淡入后立刻把占位交给 `pendingIdx.get(index+1)`（与当前段展开同时进行）；失败时其余未译段落仍全部标为可点击重试的错误块。
  - **占位呼吸样式**：占位内容改为 `<span class="rss-tr-txt">正在翻译…</span>`，CSS 新增 `@keyframes rssTrBreathe`（opacity .45↔1，1.8s ease-in-out）；原日/夜配色、错误态、点击重试逻辑保持不变。
  - **开关不再整页重载**：关闭 → `clearTranslations()` 调用 `__rssTrClear()`，各块从当前实际高度/透明度（`curH/curO`，兼容动画中途打断）240ms 收拢后移除；开启 → 直接 `restoreTranslations()`（完整缓存也不 reload），缓存块以入场动画出现、缺失占位开始推进。
  - **滚动锚定**：`__rssTrLock/Unlock/Tick` 在任一动画进行时用 rAF 盯住首个可见源内容块（`.content > *:not(.rss-tr)` 且 `rect.bottom>4`）：它因视口上方高度变化而偏移时同帧 `scrollBy(0,delta)` 补偿；检测到外部滚动（差值 >1.5px）则重新取基准，不与用户滑动对抗；每个动画操作有配对锁计数（含取消/打断）；仅 `scrollY>0` 生效，顶部自然展开不受影响。
  - `buildInjectJs` 改为委托 `__rssTr`（st=0/1/2 = 占位/译文/失败），保留旧 DOM 兜底。
- 验证：
  - Unit50：新增 `testV71q` 9 条（运行时注入、入场/交叉淡入关键帧与时长、无动画兜底、呼吸占位样式、注入委托、单占位前进、原位收起、不整页 reload、滚动锚定 + 中断高度捕获），`RESULT pass=1187 fail=0`；node `--check` 校验运行时与注入 JS 语法通过。
  - 模拟器 rss35（420dpi，WebView 124.0.6367.219）+ 本地模拟翻译服务（返回加长译文，文章 33 段）：
    - 手动开启（1.2s/段）：占位块 340ms 展开，作者行 204→238→248→260→267→269 逐帧单调减速（约 8 帧）；首段到达后旧占位 110ms 淡出、译文块 300ms 高度缓动 + 淡入（作者行 269→304→322→328→332 多帧递减），同时下一段占位在下方展开，整页无单帧跳变。
    - 常开模式新文章（0.5s/段）：打开后仅首段出现占位并随结果逐段前进；33 段请求无重复；占位呼吸正常。
    - 关闭翻译：各块原位 240ms 收拢移除，无 reload 闪白、无滚动复位。
    - 滚动锚定：滚至「第 5 组」后（scrollY>0）恢复 33 个缓存译文块，录屏全程顶部插图锚点保持 y=[130,276] 不动；随后关闭翻译，锚点仍不动、下方段落平滑回缩，最终与原未译布局落位一致（旧版会直接跳到后续段落）。
    - 失败与重试：注入第 3 段起失败（HTTP 500×3）→ 前两段正常、其余显示「翻译失败，点击重试」；点击失败块后从该段恢复占位推进并逐段替换错误块；无崩溃/FATAL。
    - 夜间模式：缓存恢复与译文配色正常（`night_cached.png`）。
  - 截图：`work/shots/v71q/`（`pending_2s.png`、`progressive_6s.png`、`done_full.png`、`scroll_before_restore.png`、`scroll_after_restore.png`、`scroll_after_collapse.png`、`fail_state.png`、`retry_2s.png`、`night_cached.png`），已同步仓库 `screenshots/v71q/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,954,748 字节，sha256 `7e0ef66b157767f8845feff700d5350157424db74fde5bf966f46d121432f819`，dex 含 `__rssTrLock`/`__rssTrClear`/`clearTranslations`、无调试日志；未升级版本号，未提交未推送）。


### v7.1r 补充（2026-12-22 23:45）：首页「未读」文本按钮改为筛选图标（全部 / 未读 / 已读）

- 反馈（用户）：首页右上角的未读按钮优化一下，改成筛选小图标，可以筛选全部、未读、已读。
- 实现：
  - 新增 `RssFilterButton`（自绘 View）：24dp 漏斗描边图标，居中于 48dp 方形点击区（与原按钮同高、同右对齐，标签栏 `rightMargin=48dp` 保持不被遮挡）；跟随主题：`全部` 时用 `tabText` 灰，`未读/已读` 激活时用 `accentText` 高亮描边并叠加约 14% 同色填充；按下时绘制 `pressedBg` 圆角底，背景用 `titleBarBg` 与标签栏无缝衔接。
  - `RssFragment`：移除 `unreadToggle` / `unreadOnly` 布尔开关及旧「未读」文本；`setupFilterButton` 加载持久化筛选值，点击调用 `RssDialog.showMenuChecked(activity, "筛选", {"全部","未读","已读"}, readFilter, ...)`（当前项带 ✓，与全应用对话框同风格、日夜自适应），选择变化走 `applyReadFilter`：更新图标/`contentDescription`（"筛选：全部/未读/已读"）、写入 `RssPrefs.homeReadFilter`、重置锚点并重载首屏与后续分页；主题切换 `applyTheme` 同步刷新图标配色。
  - `RssPrefs`：新增 `KEY_HOME_READ_FILTER` / `homeReadFilter` / `setHomeReadFilter`，越界回落到 0（全部）。
  - `RssStore`：新增 `READ_FILTER_ALL/UNREAD/READ`（0/1/2）与 `readFilterSql`；`getArticles`、`getAdjacentArticle`、`getScopeArticleIds`、`getScopeArticleIdsForFeed` 各增 `int readFilter` 重载（未读 `read=0`、已读 `IFNULL(a.read,0)<>0`，带 includeId/当前文章时用 `... OR a.id=?` 保持当前项在序列内），原 `boolean unreadOnly` 重载保留并委托，兼容信息流、搜索、独立订阅源页面。
  - `RssArticleActivity`：新增 `EXTRA_SCOPE_FILTER` / `scopeFilter` 与 `open(..., int readFilter[, long feedId])` 重载（旧 boolean 重载映射为 0/1）；加载与预载邻居时把 filter 传给 scope 捕获与 `resolveNeighbor`，保证在「已读」筛选下打开文章时，上下篇仍在已读集合内翻动。
  - 空状态：`没有未读文章` / `没有已读文章` 分别给出对应说明与「查看全部」按钮（点击直接切回全部并重载）。
- 验证：
  - Unit50：更新 v5.6.41/v5.6.45 旧断言（未读布尔改为 `filter` / `readFilter` / `readFilterSql`），新增 `testV71r` 8 条（图标替换、三选一菜单与持久化、自绘按钮主题/按压、三段筛选 SQL 重载、文章 scope 传递、偏好钳制、双空状态、分页查询带筛选），`RESULT pass=1195 fail=0`。
  - 模拟器 rss35（420dpi，测试库 12 篇：8 未读 / 4 已读）：
    - 日间：首页标签栏右端显示灰色漏斗图标；点击弹出「筛选」卡片，当前项带 ✓；选「未读」后列表只剩 8 篇未读、图标变强调蓝；再选「已读」后列表只剩 4 篇已读、图标仍为蓝色；重启 App 后仍保持「已读」（`content-desc="筛选：已读"`，prefs 记录 `home_read_filter=2`）。
    - 空状态：已读筛选切到「Tech」分类显示「没有已读文章」+「查看全部」，点击后筛选复位为 0、图标恢复灰色并显示该分类全部文章。
    - 夜间：深色标签栏、深色「筛选」卡片与勾选高亮均正常，激活态图标夜间用浅蓝 `accentText` 可读；无崩溃/FATAL。
  - 截图：`work/shots/v71r/`（`01_home_light.png`、`02_filter_menu.png`、`03_filter_unread.png`、`04_filter_read.png`、`05_persist_read.png`、`06_home_dark_unread.png`、`07_filter_menu_dark.png`、`08_empty_read_dark.png`、`10_article_from_read.png`、`14_empty_read_light_final.png` 等），已同步仓库 `screenshots/v71r/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,954,748 字节，sha256 `f381908272e57caef016fc3599755205c4e9e29879983e208ca615427dfef815`，dex 含 `RssFilterButton`/`READ_FILTER_READ`、无调试日志；未升级版本号，未提交未推送）。

## v7.1r2（2026-12-22）
- 改动：`RssFilterButton.onDraw` 图标画框比例 `0.5` → `0.42`（按钮 56×48dp，图标框 24dp → 20.2dp，漏斗约 17.6dp → 14.8dp 宽）；点击热区仍为 48dp，几何与配色逻辑不变。
- 验证：Unit50 新增一条断言（`float box = Math.min(w, h) * 0.42f;` 且不再含 `* 0.5f`），`RESULT pass=1193 fail=0`；模拟器 rss35 日间截图 `work/shots/v71r2/01_home_light.png`（灰态）、`02_unread_active.png`（筛选未读后蓝色激活态），图标比例协调、点击正常、无 FATAL。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,954,748 字节，sha256 `363e526a688312890f15f452691be46feef1055d551065fcf1557fc05c06c2c1`）。

## v7.1r3（2026-12-22）
- 改动：筛选图标由漏斗轮廓改为三轨「调节滑块」样式（`RssFilterButton`：三条横轨 `RAIL_Y={6.6,12.0,17.4}` + 错位圆形滑块 `KNOB_X={14.6,8.6,16.2}`，滑块半径 2.1、两侧留 0.65 间隙、线宽 1.7/24 单位；移除 `Path funnel`）；仍位于 0.42 图标框内，未激活为标签灰、激活为强调蓝，夜间自动换色，按压底色与 48dp 热区不变。
- 验证：Unit50 更新 v7.1r 图标断言为三轨/滑块绘制（`drawLine` 到滑块两侧 + `drawCircle`、不含 `funnel.moveTo(`），`RESULT pass=1195 fail=0`；模拟器 rss35 截图 `work/shots/v71r3/`：日间灰态、未读蓝色激活态、夜间未读激活态，图标清晰无锯齿，点击筛选正常，无 FATAL。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,958,844 字节，sha256 `976a76278cbc6bbd2777a5f39214570c65edacb230b9c46166a9684e47176503`）。

## v7.1r4（2026-12-23）
- 改动：按用户提供参考图重绘筛选图标为三条居中圆头横条、长度递减（参考图 512px 量得条宽 24/16.8/7.2、条厚 2.44、y=6/12/18，比例 100% / 70% / 30%）；`RssFilterButton` 去掉滑块与 `Path`，改为三次 `drawLine`（圆头），端点内缩半个线宽避免圆帽溢出；图标框仍为 0.42，灰=未筛选、蓝=激活、夜间浅蓝，热区/按压底色不变。
- 验证：Unit50 断言更新为 `BAR_Y={6f,12f,18f}`、`BAR_W={24f,16.8f,7.2f}`、`BAR_SW=2.44f`、`drawLine(x1, cy, x2, cy, stroke)`、无 `funnel.moveTo(` 与 `drawCircle`，`RESULT pass=1195 fail=0`；模拟器 rss35 截图 `work/shots/v71r4/`（日间灰态、未读蓝色激活态、夜间激活态），形态与参考图一致，点击筛选正常，无 FATAL。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,954,748 字节，sha256 `f5fdce22c8f2d9d721f9a69343c28517fa2bbb1bf97e73726f921423b6920124`）。

## v7.1r5（2026-12-23）
- 改动：筛选图标线条加粗并整体缩小——`BAR_SW` 2.44 → 3.3（相对框厚 10.2% → 13.8%，实绘厚度 2.05dp → 2.38dp），图标框比例 0.42 → 0.36（24dp 框 20.16dp → 17.28dp，实际宽度缩约 14%）；条长比例 100%/70%/30%、间距、圆头与配色/热区逻辑不变。
- 验证：Unit50 断言更新（`BAR_SW = 3.3f`、`Math.min(w, h) * 0.36f` 且不含旧值），`RESULT pass=1195 fail=0`；模拟器 rss35 截图 `work/shots/v71r5/`（日间灰态、未读蓝色激活态），图标更紧凑厚实、点击筛选正常，无 FATAL。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,954,748 字节，sha256 `7752f054a53b0da685048734aa8328481f2ecee8c88787de58e8db5ecb955a18`）。

## v7.1s（2026-12-23）
- 改动：
  - 新增 `RssTopShadow`（Drawable）：以程序化渐变替代位图 `title_bar_shadow`，夜间峰值 22% → 8.5% 黑、日间维持 5.5%，衰减改为二次 ease-out（17 档色标），并支持 `setNight()` 原地换色；仍占 15dp 高度。
  - 首页：`RssFragment` 找到 `line_below_radiogroup` 下方的阴影 View（`headerShadow`），换用 `RssTopShadow`，`applyTheme()` 中随主题原地更新，解决夜间下拉刷新时深色带压在刷新提示上的不自然感。
  - 订阅管理页 / 设置页：`topShadow` 不再取 `RssTheme.drawable(title_bar_shadow)`，改用 `new RssTopShadow(RssColors.isNight(this))`，夜间顶栏阴影收敛。
  - 主题切换：`RssThemeTransition` 的 `DURATION_MS` 620 → 860ms，`DIM_PEAK` 0.15 → 0.12、`WARM_PEAK` 0.10 → 0.08，smootherstep + 正弦光幕节奏不变，整体更舒缓。
- 验证：Unit50 更新 v5.6.45 过渡常量与 v5.6.28 阴影断言，新增 `testV71s` 4 条（程序化阴影/夜间峰值、首页阴影接入与原地换色、两页接入、过渡时长与光幕），`RESULT pass=1199 fail=0`；模拟器 rss35 夜间实测：
  - 首页下拉刷新中途截图 `01_home_night_pull.png`：标签栏下方阴影仅剩很淡的过渡，不再出现深色脏带；
  - 订阅管理 `02_manage_night.png`、设置 `03_settings_night.png` / `07_settings_night_final.png`：顶栏下方阴影收敛，层次靠标题栏底色区分；
  - 主题切换：5x 慢放逐帧（`08_dissolve_slowmo.png`）亮度单调平滑过渡，无跳变；切回夜间后返回首页已直接是新主题，无二次过渡；无 FATAL。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,958,844 字节，sha256 `f4c15a70008135966fbc20467f929497e409bafec8b8ef1327ec00a15a263046`）。

## v7.1t（2026-12-23）
- 问题：v7.1s 的顶栏阴影在首页夜间下拉刷新时下方出现明显裁切——`fragment_explorer` 里的阴影 View 在时间线列表加入前就已存在，`RssFragment` 用 `root.addView(timeline, lp)` 后加的 `timeline` 盖在阴影上方，下拉时刷新头部只有顶部一段能透出阴影（约 21px），到不透明底处被截断；另外夜间 8.5% 峰值在 #1b1b1b 上仅约 2.4/255 个亮度级，8 位渐变量化成 2~3 个整数台阶，末段形成像被裁掉的硬边。
- 改动：
  - `RssTopShadow` 重写为「目标亮度 + Bayer 8×8 有序抖动」：按连续目标 `target = base - peak * base * fall * fall` 逐行计算输出亮度，用 8×height 小瓦片（`BitmapShader`，X 方向 `REPEAT`、Y 方向 `CLAMP`）把像素在相邻两档间抖动后再反算为黑色 alpha（夜间按 27.5、日间按 242 校准）；首行 25.5 → 中段 26~26.5 → 末行 27~27.57 与页面底纹均值衔接，15dp 全段渐隐、无台阶边缘；`setNight()` 原地换色时 `invalidateTile()` 重建瓦片。
  - `RssFragment`：`applyHeaderShadow()` 后执行 `headerShadow.bringToFront()`，把分类栏阴影提升到程序化加入的 `timeline` 之上，首页普通/下拉刷新两种状态阴影均完整覆盖内容。
- 验证：
  - Unit50：`testV71s` 阴影断言改为抖动目标 / `BitmapShader` / `BAYER` 且不含 `LinearGradient`，新增 `testV71t` 2 条（逐行抖动与反算 alpha、首页 `bringToFront()`），`RESULT pass=1201 fail=0`。
  - 模拟器 rss35 夜间（`rss_filter_test.db` + `rss_prefs_filter_dark.xml`）：
    - 首页常驻：分类栏下 15dp（y=315..353）逐行均值 25.5 → 26.0 → 26.5 → 27.0 → 27.57 回到页面底纹，无硬边；
    - 首页按住下拉刷新（`input motionevent` 保持）：阴影完整覆盖刷新头部 39px，末段 27.07 → 27.57 与底纹均值衔接，v7.1s 在 y=336 的截断消失；
    - 订阅管理 / 设置夜间：阴影 191..227 行 25.5 → 26.0 → 26.5 → 27.0 → 27.57；标题栏下 2px 分隔线为原设计保留；
    - 日间（`rss_prefs_filter_light.xml`）：首页下拉、设置页阴影 228 → 241 平滑；
    - 设置页内点「深色」原地切换后，设置与首页下拉阴影行分布与冷启动夜间完全一致（`setNight` 重建瓦片生效）；无 FATAL。
  - 截图：`work/shots/v71t/`（01 首页夜间常驻、02 首页夜间下拉、03 订阅管理夜间、04 设置夜间、05 原地切深色后首页下拉、06 首页日间下拉、07 设置日间、08 增强对比前后对照、09 原地切换后设置），已同步仓库 `screenshots/v71t/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,958,844 字节，sha256 `409d41313539737257fc7b35d60a07693a370bbe4dc53f4f3921167511531d30`）。

## v7.1u（2026-12-23）
- 问题：页面底层竖纹贴图 `stripes_background.png` 只提供在 `drawable-xxhdpi`（480dpi，270×270，16px 周期）；420dpi 设备加载时按 420/480=0.875 双线性缩放，7/1/7/1 的细条纹被插值糊化（出现 239 等非调色板过渡色、条纹宽度在 6/8px 间浮动），且 270px 不是 16px 周期的整数倍，平铺接缝相位错位，整体观感发虚。
- 改动：
  - 将贴图移为 `apktool_full/res/drawable-nodpi/stripes_background.png`（日间）与 `drawable-night-nodpi/stripes_background.png`（夜间），删除 `drawable-xxhdpi` / `drawable-night-xxhdpi` 旧文件（`apktool_src` 同步）。
  - 重新生成 256×16 无缝瓦片（宽 = 16 个完整 16px 周期，行像素一致）：日间严格按原调色板 `242×7 / 241×1 / 240×7 / 241×1`；夜间沿用既有配色 `28×9 / 27×7`。
  - `activity_content_background.xml`（`bitmap` + `tileMode="repeat"`）保持不变；nodpi 位图按 1:1 物理像素平铺、不再被系统按密度重采样，所有引用该 Drawable 的页面（首页、设置、旧版列表/搜索等布局）自动获得锐利纹理。
- 验证：
  - Unit50：新增 `testV71u` 3 条（nodpi 日/夜瓦片存在、密度缩放版本已移除、XML 仍 repeat 平铺），`RESULT pass=1204 fail=0`。
  - 模拟器 rss35（420dpi）实测像素：
    - 设置日间背景行（y=600）：旧 v7.1t 为 6/1/6/1 且混入 239 等插值色（106px），新 v7.1u 为精确 `242×7, 241×1, 240×7, 241×1`，仅 240/241/242 三色；
    - 设置夜间背景列（y=240）：旧 6/8 模糊过渡，新为 `28×9 / 27×7` 硬边清晰；
    - 首页下拉刷新头部：日间 `7/1/7/1`、夜间 `9/7` 清晰条纹；
    - 设置页内浅色 → 深色原地切换后，设置与首页下拉条纹仍为清晰夜间版本（`buildPage` / `applyTheme` 经 `RssTheme.drawable` 重新解析 `activity_content_background`）；无 FATAL。
  - 截图：`work/shots/v71u/`（`01_settings_light_nodpi.png`、`02_settings_night_nodpi.png`、`03_home_pull_light_nodpi.png`、`04_home_pull_night_nodpi.png`、`05_home_light.png`、`06_home_night_normal.png`、`07_before_after_texture_zoom.png`），已同步仓库 `screenshots/v71u/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha256 `3bf8d1b09474b7c634605225498840606d0af37cee20744499bb8e598d7783f7`）。

## v7.1v（2026-12-23）
- 问题：v7.1u 虽已 1:1 平铺（像素边缘无重采样），但纹理本身对比度极低且带 1px 过渡色——日间 `242/241/240`（仅差 2 级、0.8%），夜间 `28/27`（仅差 1 级）；中间过渡色让边缘像被抗锯齿，加上低对比，肉眼仍显得发虚、糊成一片。
- 改动：
  - 重制 `drawable-nodpi/stripes_background.png`：日间纯双色硬边 `246×8 / 236×8`（对比 10 级 ≈ 3.9%，平均 241），去掉 241 过渡像素；
  - 重制 `drawable-night-nodpi/stripes_background.png`：夜间纯双色硬边 `32×8 / 22×8`（对比 10 级，平均 27，与原 `#1b1b1b` 底一致）；
  - 仍为 256×16 无缝瓦片（16 个完整 16px 周期、行像素全同、X 方向严格周期），`apktool_src` 同步；XML 与 Java 不变。
- 验证：
  - Unit50：新增 `testV71v` 4 条（用 ImageIO 逐像素校验 256×16 无缝、日/夜纯双色 246/236 与 32/22、8px 硬边、各行一致），`RESULT pass=1208 fail=0`。
  - 模拟器 rss35（420dpi）实测：
    - 首页下拉刷新头部：日间精确 `246×8/236×8`、夜间精确 `32×8/22×8`，无过渡色、无软边；
    - 设置页日间/夜间背景：条纹清晰锐利（48px 采样窗内仅 2 个色阶；存在系统级 1 级抖动不影响观感）；
    - 设置页原地浅色→深色切换后夜间条纹正常，无 FATAL。
  - 截图：`work/shots/v71v/`（`01_home_pull_light.png`、`02_home_pull_night.png`、`03_settings_light.png`、`04_settings_night.png`、`05_home_light.png`、`06_before_after_stripes_zoom.png` 前后对照），已同步仓库 `screenshots/v71v/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha256 `2e6842d4ce748754686ad2725c988a8425b3e803e9be268d24d5a6e83f95f701`）。

## v7.1w（2026-12-23）
- 问题：v7.1v 改为 10 级对比（日 `246/236`、夜 `32/22`）后条纹过于显眼，用户要求「线条不能太过明显」。
- 改动：重制两张 `nodpi` 瓦片为折中的 5 级对比、仍保持纯双色 8px 硬边（无过渡色）：
  - 日间 `244/239`（均值 241.5）；
  - 夜间 `30/25`（均值 27.5）。
  仍为 256×16 无缝瓦片、行一致、X 方向周期 16；`apktool_src` 同步，XML/Java 不变。
- 验证：
  - Unit50 断言更新为 `244/239` 与 `30/25` 双色硬边，`RESULT pass=1208 fail=0`。
  - 模拟器 rss35（420dpi）：首页下拉头部日间 `244×8/239×8`、夜间 `30×8/25×8` 精确硬边；设置页日/夜间条纹克制但清晰；原地切深色正常；无 FATAL。
  - 截图：`work/shots/v71w/`（`01_home_pull_light.png`、`02_home_pull_night.png`、`03_settings_light.png`、`04_settings_night.png`、`05_contrast_levels_zoom.png` 三档对比），已同步仓库 `screenshots/v71w/`；同时将此前误放进 `smartisan-reader/smartisan-reader-rss/` 的 `v71j`~`v71m`、`v71t`~`v71v` 截图并入仓库 `screenshots/` 并清理该嵌套目录。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha256 `e4ceae2c0610a9058c77cc8f9e24118a96e892430fe19d6b2cfd080539dba87d`）。

## v7.1x（2026-12-23）
- 问题：v7.1w 日间 5 级对比已合适，但深色主题下条纹仍偏明显（日 244/239、夜 30/25）。
- 改动：仅调夜间瓦片，`drawable-night-nodpi/stripes_background.png` 改为 2 级对比 `28/26`（均值 27，与页面底 `#1b1b1b` 一致），保持纯双色 8px 硬边、256×16 无缝；日间 `244/239` 不变；`apktool_src` 同步。
- 验证：
  - Unit50 夜间断言更新为 `28/26` 双色硬边，`RESULT pass=1208 fail=0`。
  - 模拟器 rss35（420dpi）：首页下拉头部夜间精确 `28×8/26×8`、设置页夜间条纹克制不发虚（48px 窗内仅 26/28 两档 ± 系统 1 级抖动）；无 FATAL。
  - 截图：`work/shots/v71x/`（`01_home_pull_night.png`、`02_settings_night.png`、`03_night_strength_v71w_vs_v71x.png`），已同步仓库 `screenshots/v71x/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha256 `b852f822d0908abbcb7ecc664432e094400c5d4b17ff35ac1ade28b2a2dad5b2`）。

## v7.1y（2026-12-23）
- 问题：首页分类标签栏下的阴影在未下拉时也存在；用户要求「没下拉的时候不要出现阴影，只有下拉的时候才能看见阴影」，并明确阴影是覆盖底层背景、不要覆盖到列表内容。
- 改动（`RssFragment`）：
  - 移除 v7.1t 的 `headerShadow.bringToFront()`，阴影回到时间线列表下方，只作用在页面背景/刷新头部底纹层，不压住列表条目与刷新图标文字；
  - 新增 `shadowPullWatcher`（`ViewTreeObserver.OnPreDrawListener`），每帧根据 `HeaderListView` 的 `getHeaderTop()` 与 `getHeaderHeight()` 计算头部露出比例 `reveal = clamp((top + height) / height, 0, 1)`（初始 `paddingTop = -height` 为完全收起）：`reveal = 0` 时 `alpha=0` 且 `INVISIBLE`，下拉过程中随露出比例淡入并作用于 15dp 渐变阴影；松手收起后恢复隐藏；`onDestroyView` 中移除监听。
- 验证：
  - Unit50：更新 `testV71t` 断言为「阴影保持在时间线下方」；`testV71y` 3 条（初始隐藏、露出比例淡入、销毁清理），`RESULT pass=1211 fail=0`。
  - 模拟器 rss35（420dpi）实测：
    - 浅色静置：分类栏下 39px 采样全部 255（无阴影）；小幅下拉 `alpha` 随露出比例淡入（235→241 渐变），大幅下拉完整渐变（228→241），松手回位后恢复 255；
    - 夜间静置全部 27；下拉时 25→27 渐变，刷新图标与「松开即可刷新…」文字位于阴影之上未变暗；松手后恢复 27；
    - 无 FATAL。
  - 截图：`work/shots/v71y/`（`01_home_light_rest.png`、`02_home_light_small_pull.png`、`03_home_light_pull.png`、`04_home_light_after_release.png`、`05_home_night_rest.png`、`06_home_night_pull.png`、`07_home_night_after_release.png`、`08_state_strip.png`），已同步仓库 `screenshots/v71y/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha256 `9a12299301f068beaaed535ad3042b36edad8b36aaf9020373f6e753087bf4bc`）。


## v7.1z（2026-12-23）
- 问题：1）主页与设置底层背景竖纹还可以再淡一档；2）首页在没有任何订阅时没有列表可下拉，v7.1y 按下拉露出比例淡入导致空态完全看不到分类栏下阴影，用户要求无订阅时阴影固定常显、不是动态的。
- 改动：
  - 背景底纹（`drawable-nodpi/stripes_background.png`、`drawable-night-nodpi/stripes_background.png`，同步 `apktool_full` / `apktool_src` / 仓库 `overlay`）：日间 `244/239` → `243/240`（对比 5→3，均值 241.5 不变），夜间 `28/26` → `28/27`（对比 2→1，均值 27.5）；保持 256×16 纯双色 8px 硬边无缝瓦片、nodpi 1:1。
  - `RssFragment`：新增 `fixedHeaderShadow` 字段，`loadData()` 回调以 `loaded.isEmpty() && loadedFeeds.isEmpty()` 维护「无任何订阅」状态；`updateHeaderShadowReveal()` 在该状态下直接将 `headerShadow` 置为 `VISIBLE` 且 `alpha = 1f`，形成分类栏下的固定阴影（阴影位于时间线之下，只压底层底纹、不压空态文字与按钮）；有订阅时仍沿用 v7.1y 按下拉露出比例淡入。
- 验证：
  - Unit50：条纹断言更新为 `243/240` 与 `28/27`，新增 `testV71z` 2 条，`RESULT pass=1213 fail=0`。
  - 模拟器 rss35（420dpi）：
    - 无订阅浅色：分类栏下 39px 阴影全段渐变 228.6 → 241.5（条纹背景均值），固定存在、无需下拉，空态文字/按钮未被压暗；夜间 25.25 → 27.5，同样固定存在；
    - 有订阅浅色：静置分类栏下无阴影（列表正常显示），下拉时阴影 230 → 241.5 淡入，松手恢复；
    - 设置页浅色条纹精确 `243×8/240×8`、夜间精确 `28×8/27×8`（256×16、X 周期 16、各行一致）；无 FATAL。
  - 截图：`work/shots/v71z/`（`01_home_nofeed_light.png`、`02_home_nofeed_night.png`、`03_home_feeds_light_rest.png`、`04_home_feeds_light_pull.png`、`05_home_feeds_light_after_release.png`、`06_settings_light.png`、`07_settings_night.png`、`08_stripes_contrast_v71y_vs_v71z.png`），已同步仓库 `screenshots/v71z/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha256 `8995ec53f71fdc4496d0b015c0cb13e474aa3dbca0d75cee3c214e7bad215192`）；签名证书 SHA-1 `2c957481…` 不变；未升版本、未提交、未推送。

## v7.1aa（2026-12-23）
- 反馈：v7.1z 的下拉淡入仍是动态的；要求无论有没有订阅，首页分类栏下阴影固定常显、不要淡入；有订阅时阴影不得覆盖订阅列表，只有下拉展开刷新头部时才能看见阴影，呈现「展开」的感觉。
- 改动（`RssFragment`）：
  - 移除 `shadowPullWatcher`、`updateHeaderShadowReveal()`、`fixedHeaderShadow` 及 `onDestroyView` 中的监听注销；在创建时直接设置 `headerShadow.setAlpha(1f)` 与 `setVisibility(View.VISIBLE)`，阴影成为不随下拉 / 松手改变透明度的固定层。
  - 阴影仍位于时间线列表之下（无 `bringToFront`）：有订阅时列表不透明内容在静置时自然盖住阴影，下拉刷新头部向下展开时露出固定的阴影带；无订阅时空态透明，阴影常驻分类栏下。
- 验证：
  - Unit50：以 `testV71aa` 3 条（无 fade watcher、固定 `alpha=1` 可见、阴影保持在 timeline 之下）替换 v7.1y / v7.1z 旧断言，`RESULT pass=1211 fail=0`。
  - 模拟器 rss35（420dpi）：
    - 无订阅：浅色分类栏下 39px 阴影恒为 `228.62 → 241.5`（背景条纹均值），夜间 `25.25 → 27.5`，常显且不依赖下拉；
    - 有订阅浅色：静置分类栏下 `255`（列表盖住阴影，未覆盖列表），下拉（小幅即完整露出）阴影恒为 `228.62 → 241.5`、刷新图标与「松开即可刷新…」不压暗，松手恢复 `255`；夜间静置 `27`、下拉 `25.25 → 27.5`；
    - 无 FATAL。
  - 截图：`work/shots/v71aa/`（`01_home_nofeed_light.png`、`02_home_nofeed_night.png`、`03_home_feeds_light_rest.png`、`04_home_feeds_light_pull.png`、`05_home_feeds_light_after_release.png`、`06_home_feeds_light_smallpull.png`、`07_home_feeds_night_rest.png`、`08_home_feeds_night_pull.png`、`09_pull_expand_crop.png`），已同步仓库 `screenshots/v71aa/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha256 `ac25a3e1459f045228573861ab5e076109336950a63dccc6931bbeb956938619`）；签名证书 SHA-1 `2c957481…` 不变；未升版本、未提交、未推送。

## v7.1ab（2026-12-23）
- 反馈：几处顶栏阴影再调浓一丢丢，现在边缘不够清晰。
- 改动（`RssTopShadow`，首页分类栏 / 订阅管理页 / 设置页共用的抖动阴影）：日间峰值 `DAY_PEAK` `0.055` → `0.075`，夜间 `NIGHT_PEAK` `0.085` → `0.115`；衰减曲线（`fall^2`）、`8×8 Bayer` 抖动与 15dp 高度不变，三条顶栏同步生效。
- 验证：
  - Unit50：`testV71s` 峰值断言更新为 `0.075f` / `0.115f`，新增 `testV71ab` 2 条，`RESULT pass=1213 fail=0`。
  - 模拟器 rss35（420dpi）：
    - 首页浅色无订阅固定阴影：首行均值 `228.62 → 224.0`，末行仍衔接底纹 `241.5`（15dp 全段渐隐、无台阶）；下拉时与固定阴影同值，松手恢复正常；
    - 首页夜间：首行 `25 → 24.75/25`，末行 `27.5`；
    - 设置页浅色：阴影首行约 `224 → 226` 起、末行 `241.5`；设置页夜间 / 订阅管理页夜间：首行 `23.5 / 24`、末行 `27.5`，顶栏下缘对比更清晰且不显厚重；
    - 无 FATAL。
  - 截图：`work/shots/v71ab/`（`01_home_nofeed_light.png`、`02_home_nofeed_night.png`、`03_home_feeds_light_pull.png`、`04_home_feeds_light_rest.png`、`05_settings_light.png`、`06_settings_night.png`、`07_manage_night.png`、`08_shadow_strength_v71aa_vs_v71ab.png`），已同步仓库 `screenshots/v71ab/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha256 `2fabcb4be0b259f8a25433ae1b42dcced158a3814693a41eea69408aced270bf`）；签名证书 SHA-1 `2c957481…` 不变；未升版本、未提交、未推送。

## v7.1ac（2026-12-23）
- 反馈：底层条纹背景好像又动了、变明显了，要求再调淡一点。
- 改动：`stripes_background.png`（`apktool_full` / `apktool_src` / 仓库 `overlay` 三处同步，`nodpi` 256×16 纯双色 8px 硬边无缝瓦片）—— 日间 `243/240` → `242/241`（对比 3 → 1，均值 241.5 不变），夜间 `28/27` → `27/26`（对比维持 1，亮条再降 1 档，均值 27.5 → 26.5）；无代码逻辑改动。
- 验证：
  - Unit50：`testV71v` 条纹断言更新为 242/241 与 27/26，新增 `testV71ac` 2 条，`RESULT pass=1215 fail=0`。
  - 模拟器 rss35（420dpi）：无订阅首页浅色精确 `242×8/241×8`、夜间精确 `27×8/26×8`；首页固定阴影仍完整（浅色 229 → 241.5、夜间 25 → 26.5，首行未变）；设置页底纹同步更淡；无 FATAL。
  - 截图：`work/shots/v71ac/`（`01_home_nofeed_light.png`、`02_home_nofeed_night.png`、`03_settings_light.png`、`04_settings_night.png`、`05_stripes_contrast_v71z_vs_v71ac.png`），已同步仓库 `screenshots/v71ac/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha256 `c0ee0caa606bf15a804259d0927cbe1a965fbc7a66f7ed5406b33da7837add24`）；签名证书 SHA-1 `2c957481…` 不变；未升版本、未提交、未推送。

## v7.1ad（2026-12-23）
- 背景：用户装错版本，要求撤回 v7.1ac 的底纹调整；同时反馈顶栏边缘像被人为加了一条线，明确「要的是阴影的质感来体现边缘，而不是直接加线」。
- 改动：
  - 底纹回退：`stripes_background.png` 恢复 v7.1z 数值（日间 `243/240`、夜间 `28/27`，`apktool_full` / `apktool_src` / 仓库 `overlay` 三处同步）。
  - 去掉硬线：`RssSettingsActivity` / `RssManageActivity` / `RssArticleActivity` 移除 `topDivider`（`divider_bg` 叠加发丝线）与 `bar_divider_height` 视图；四处顶栏（首页 `title_bar_normal`、设置、订阅管理、文章页）统一 `setBackgroundColor(RssColors.titleBarBg(...))` 改用纯色表面（去掉 9-patch `title_bar_divider_bg` 自带底边线），并隐藏 TitleBar 内部装饰子视图 `R.id.shadow_divider`（`divider_bg` 2px 发丝线），让 15dp 软阴影单独承担边缘层次。
- 验证：
  - Unit50：`testV5628` 断言改为「仅软阴影、无 topDivider、顶栏纯色」；新增 `testV71ad` 3 条，`RESULT pass=1218 fail=0`。
  - 模拟器 rss35（420dpi）：首页浅/夜顶栏下缘（y189–190）由 `240/25` 发丝线恢复为 `255/27`，分类栏下阴影仍在（首行 224.5 / 24.5 渐隐至 241.5 / 27）；设置页阴影自 y189 起 `224 → 241.5`、夜间 `24.5 → 27`，原 `211/23` 发丝线消失；订阅管理页浅色 `236.5 → 255` 平滑；文章页 `242 → 255` 平滑；底纹精确回到 `243×8/240×8` 与 `28×8/27×8`；无 FATAL。
  - 截图：`work/shots/v71ad/`（6 张实测 + `07_bar_edge_before_after.png` 设置页顶栏前后对比），已同步仓库 `screenshots/v71ad/`。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha256 `32cfb7920ed0606335ae213298b2741f7e9c54676af85f6263f51f16662fa92a`）；签名证书 SHA-1 `2c957481…` 不变；未升版本、未提交、未推送。

## v7.1ad 复检：顶栏发丝线全量核查（2026-12-23）
- 触发：用户要求复查顶栏底部发丝线是否全部去掉。
- 源码 / APK 核查：四处顶栏（首页 `title_bar_normal`、设置、订阅管理、文章页）均为纯色 `RssColors.titleBarBg` + `shadow_divider` 隐藏；首页 `line_above_titlebar` / `line_below_radiogroup` 隐藏；设置 / 管理 / 文章无 `topDivider`。`TitleBar` 的 `BarsHelper` 仅在构造时加入一次 `shadow_divider`（`divider_bg` 2px）与阴影视图，`setShadowVisible()` 只切换阴影视图、不会恢复发丝线；`RssTheme.rethemeTitleBar` 只更新背景色与图标，不会恢复 9-patch `title_bar_divider_bg`；`ComponentActivity` 中的 `setShadowVisible` 调用仅影响阴影视图。
- 模拟器 rss35 复测（安装 `build/v50test/signed.apk`，sha256 `32cfb792…`）：
  - 首页无订阅浅色：标题栏底直接 255，分类栏下仅 15dp 固定阴影（首行 223 起逐行过渡至底纹 243/240），逐行中值无尖峰；
  - 首页有订阅浅色：标题栏、分类栏至列表首行全段 255（静置阴影被列表盖住属设计），无发丝线；下拉展开后阴影带平滑渐隐、底部列表行无描边；
  - 首页有订阅深色、设置浅/深、订阅管理浅/深、文章浅/深：逐行中值尖峰检测（`>=2.5` 的单行凸起/凹陷）全部为空，边界只剩平滑阴影（首页/设置/管理 15dp 抖动阴影，文章页 15dp 渐变阴影）；
  - 全程 `FATAL EXCEPTION` 计数 0。
- 结论：页面级顶栏发丝线已清零。其余细线属于非顶栏的既有设计（对话框卡片描边与行分隔、单订阅面板头部分隔、AI 面板标题分隔），不在本次范围。
- 截图：`work/shots/v71ad_check/`（10 张：`01_home_nofeed_light`、`02_home_feeds_light`、`03_settings_light`、`04_manage_light`、`05_home_feeds_dark`、`06_settings_dark`、`07_manage_dark`、`08_article_dark`、`09_article_light`、`10_home_pull_light`），已同步仓库 `screenshots/v71ad_check/`。
- 本轮无代码改动，APK 保持 19,962,938 字节，sha256 `32cfb7920ed0606335ae213298b2741f7e9c54676af85f6263f51f16662fa92a`；未升版本、未提交、未推送。

## v7.1ae：恢复首页标签栏上方发丝线，其余顶栏底部保持无发丝线（2026-12-23）
- 需求：首页标签栏（分类栏）**上方**、即首页顶栏底部的发丝线保留；需要去掉发丝线的是首页标签栏底部、订阅管理页顶栏底部、设置页顶栏底部、文章页顶栏底部。
- 代码：`RssSystemBars.applyShell` 中首页 `title_bar_normal` 的 `R.id.shadow_divider` 由 `GONE` 改回 `VISIBLE`（`TitleBar` 自带 `divider_bg` 2px 发丝线，背景仍为纯色 `RssColors.titleBarBg`）；设置 / 订阅管理 / 文章页仍保持纯色背景 + `shadow_divider` `GONE`；首页标签栏底部 `line_below_radiogroup` 仍 `GONE`，下方为 `RssTopShadow` 固定阴影。备份：`/tmp/diag/bak_v71ae_RssSystemBars.java`。
- 单测：`/tmp/diag/Unit50.java` 新增 `testV71ae`（5 条断言），`pass=1223 fail=0`。
- 模拟器 rss35（APK 19,962,938 B，sha256 `d2c24138…`）：
  - 首页浅色（无订阅 / 有订阅）：y189–190 恢复 2px 发丝线（255 → 240 → 255）；深色有订阅 y189–190 为 25（背景 27）；无订阅标签栏底部 y315 起直接为阴影 223，无发丝线；
  - 设置浅/深：y189 起为阴影（223 / 24.5），无 2px 线；
  - 订阅管理浅/深：y189 起阴影（236.5 / 24.5），无 2px 线；
  - 文章浅/深：y189 起渐变阴影（241 / 21），无 2px 线；
  - 全程 `FATAL EXCEPTION` 0。
- 截图：`work/shots/v71ae/`（9 张：首页无订阅浅色、首页有订阅浅色、设置浅色、管理浅色、文章浅色、首页有订阅深色、设置深色、管理深色、文章深色），已同步仓库 `screenshots/v71ae/`。
- APK 三处同步：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = 顶层 `锤子阅读-RSS版.apk`（19,962,938 B，sha256 `d2c24138cafb0d8e27fcf26dd07bbb45f6c477e2a40f1ab80aee23f5439736f6`）；未升版本、未提交、未推送。

## v7.1af：四处顶栏底部统一恢复 2px 发丝线（2026-12-23）
- 需求：用户对比后希望顶栏底部有发丝线，在 v7.1ae 基础上把设置、订阅管理、文章页顶栏底部的发丝线也加回。
- 代码：首页 `RssSystemBars.applyShell` 保持 `shadow_divider` `VISIBLE`（首页顶栏自带发丝线）；设置 / 订阅管理 / 文章页在 `RssTopShadow` 之上重新叠加 `topDivider`（`divider_bg`，高 `R.dimen.bar_divider_height`，`BELOW titleRoot`），`TitleBar` 内部 `shadow_divider` 仍 `GONE` 避免重复。首页标签栏底部 `line_below_radiogroup` 仍 `GONE`。备份：`/tmp/diag/bak_v71af_*`。
- 单测：`/tmp/diag/Unit50.java` 的 `testV71af` 改为断言三页 `topDivider` 叠加存在、首页 `shadow_divider` 可见、标签栏底部仍隐藏；旧断言 `v5.6.28/v7.1ad … no hairline` 同步更新为含 `topDivider`。结果 `pass=1223 fail=0`。
- 模拟器 rss35（APK 19,962,938 B，sha256 `de75a15f…`）顶栏底 y189–190 实测（2px）：
  - 首页：浅色 240（底 255），深色 25（底 27）；
  - 设置：浅色 210（阴影首行 223），深色 23.5（阴影 24.5）；
  - 订阅管理：浅色 222.5/223，深色 23.5；
  - 文章页：浅色 227/228，深色 20（阴影 22）；
  - 四页发丝线下方均保留原平滑阴影；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v71af/`（8 张，四页 × 浅/深），已同步仓库 `screenshots/v71af/`。
- APK 三处同步，sha256 `de75a15fb41175237e036e354fefa8663559c14aa4c1a58b15881390f7da3fa2`；未升版本、未提交、未推送。

## v7.1ag：深色主题减弱 AI 总结面板磨砂玻璃高光（2026-12-23）
- 需求：文章页 AI 总结面板在深色主题下顶部高光偏抢眼，要求减弱磨砂玻璃高光。
- 改动：`RssArticleActivity.FrostBg.draw` 中仅夜间分支的高光参数减半 —— 顶部 16dp sheen 白色峰值 alpha `0x22 → 0x10`（34→16），圆角顶边 0.75dp 边缘光（rim）`0x46 → 0x22`（70→34）；浅色值 `0x2c / 0x66` 保持不变。备份 `/tmp/diag/bak_v71ag_RssArticleActivity.java`。
- 单测：`/tmp/diag/Unit50.java` 新增 `testV71ag`（3 条），并同步 `v7.1i` 旧断言到新夜间值；`pass=1226 fail=0`。
- 模拟器 rss35 复测（APK 19,962,938 B，sha256 `b220add1…`）：
  - 深色折叠面板顶边 y2178–2179 高光行：111 → 70（−37%）；紧邻内侧 y2180：61.1 → 46.1，向下约 40px 内收敛一致（y2218 43.3 → 42.3），整体高光带明显收敛、面板仍保留玻璃层次；
  - 深色展开面板视觉复核：顶边与 sheen 柔和，无刺眼亮边；
  - 浅色对照：面板区域 260 行像素旧版与新版逐像素差异 0（max diff 0，changed px 0），浅色未受影响；
  - `FATAL EXCEPTION` 0。
- 截图：`work/shots/v71ag/`（4 张：`01_article_dark`、`02_ai_expanded_dark`、`03_article_light`、`04_dark_panel_before_after`），已同步仓库 `screenshots/v71ag/`。
- APK 三处同步，sha256 `b220add1822a8812643b677c92d4b1d0b1f27c33589bb3ba872f70cc875d17ef`；未升版本、未提交、未推送。

## v7.2：横屏多列布局试用（2026-12-23）
- 需求：适配横屏 —— 检测到横屏即进入多列布局，布局变化细腻顺滑并保持原有设计风格；顶栏变为左侧边栏（最上订阅、其下搜索、底部设置）；点订阅 / 设置时边栏随竖版面板从左往右推；分类标签竖排贴近边栏右侧并随之推移、可点击切换；标签右侧为原样式订阅列表，点文章在右侧展示详情；详情可全屏，全屏下文章左右双页排版。
- 新增文件（3）：`RssLandscape.java`（横屏判定 `isLandscape`、左侧面板推入 / 收回 `openLeftPanel / setupLeftPanel / finishLeftPanel`，面板宽度 = 屏幕短边、`FLAG_NOT_TOUCH_MODAL`、`slide_in_from_left / slide_out_to_left`）、`RssSideIcon.java`（自绘线框图标：订阅 / 搜索 / 设置 / 全屏 / 退出全屏，随主题刷新配色，切换图标时清除按下态）、`RssLandscapeArticle.java`（横屏详情 HTML，复用 `RssLayout` 规则排版 / 夜间样式 / 字体偏好；`DUAL_COLUMN_CSS` 双栏样式：`column-count:2`、52dp 栏距、1px 淡色栏线、标题与作者 `column-span:all`、图 / 表 / 引用 / 代码块 `break-inside:avoid`）。
- 改动：`RssFragment.java` 重构为 `host(FrameLayout)` 承载竖屏 `root` 与横屏 `landRoot`。横屏壳 = 侧边栏 56dp（订阅 / 搜索 / 底部设置）+ 竖排分类列 104dp（`ScrollView` 包原 `RssTabStrip`，`VERTICAL`、44dp 行高）+ 原列表（`listContainer` 移入，weight 0.95）+ 文章面板（weight 1.05：46dp 标题头 + 44dp 全屏按钮、WebView、空态提示「从左侧列表选择一篇文章」）；横屏点列表走 `openArticleInPane`（后台取全文 → `RssLandscapeArticle.buildHtml` → `loadDataWithBaseURL`）；`setLandFullscreen` 隐藏侧栏 / 标签列 / 列表与两条分隔线并注入 / 移除 `DUAL_COLUMN_CSS`（WebView 180ms 淡入）；订阅 / 设置走 `openLandPanel`（`landRoot` 右移面板宽度 280ms + 半透明面板 Activity 从左侧滑入，返回时首页滑回）；`applyLandscapeTheme` 统一重设日 / 夜配色；横竖切换由 `host` 尺寸监听 + `onResume` 驱动 `updateOrientationMode()`，切回竖屏把 `tabs` 与 `listContainer` 移回原位并重设标签布局；横屏详情正打开文章时转竖屏，自动以竖版文章页继续阅读。
- 清单 / 主题：`MainActivity_`、`RssManageActivity`、`RssSettingsActivity` 改 `fullSensor`，`RssArticleActivity` 保持 `portrait`；管理 / 设置加半透明主题 `RssPanelTheme`（`windowIsTranslucent=true`、透明窗口背景，定义在 `res/values/styles.xml`），二者 `finish()` 覆写走 `finishLeftPanel`。
- 修复：旋转回竖屏后分类标签下半截被白色遮住 —— 根因是 `applyLandscapeChrome(false)` 把 `fake_radiogroup`（原版空占位条，高 48dp，位于顶栏下方）设为 `VISIBLE`，正好盖住 y252–378 的标签栏；改为始终保持 `GONE`，修复后竖屏标签栏与初始竖屏逐像素一致（裁剪区 MD5 相同）。
- 单测：`/tmp/diag/Unit50.java` 新增 `testV72`（11 条）；`pass=1237 fail=0`。
- 模拟器 rss35 实测（APK 19,971,130 B，sha256 `adb57926…`）：
  - 竖屏 → `adb emu rotate` → 横屏多列（侧栏 / 竖排标签 / 列表 / 空态详情 + 全屏按钮），浅 / 深主题正常；
  - 点列表文章 → 右侧显示标题头 + 正文；点全屏 → 隐藏三栏，正文双栏（首图左栏、正文分栏、标题作者跨栏），深色同样正常；
  - 点侧栏订阅 / 设置 → 竖版面板（宽 1080px）从左推入，首页内容右移 1080px 仍可见，返回后滑回，未读数更新；
  - 点竖向标签「人文」→ 选中 chip 移到该行，列表仅显示该分类；
  - 侧栏搜索 → 搜索对话框正常弹出；无订阅空态在横屏 / 竖屏均正常；
  - 横屏详情打开文章后转竖屏 → 自动进入竖版文章页，返回后首页标签栏完整、未读数更新；横 ↔ 竖多次往返正常；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v72/`（18 张：`01_portrait_home`、`02_landscape_home`、`03_landscape_article`、`04_landscape_fullscreen`、`05_landscape_manage_panel`、`06_landscape_after_back`、`07_landscape_launch`、`08_landscape_settings_panel`、`09_landscape_category`、`10_landscape_article2`、`11_landscape_home_dark`、`12_landscape_article_dark`、`13_landscape_fullscreen_dark`、`14_portrait_after_rotate`、`15_landscape_again`、`16_landscape_search`、`17_landscape_article_to_portrait`、`18_landscape_empty`），已同步仓库 `screenshots/v72/`。
- APK 三处同步，sha1 `3bc188fb15665662113bf1cc575a659478090423`，sha256 `adb5792680070301dd233e292f620402d69aef514c2d52f01cf1b22e95342ac9`；未升版本、未提交、未推送（试用版）。

## v7.2b：横屏试用优化 —— 覆盖式面板、原版图标、弹窗保持竖屏比例（2026-12-23）
- 需求：1) 侧栏订阅管理 / 设置点击后不再把首页往左推，改为覆盖式从左往右滑出，面板保持竖屏比例；2) 侧栏图标样式与原版统一；3) 弹窗保持原有比例、不横向拉长。
- 改动：
  - 覆盖式左面板：`RssLandscape.openLeftPanel` 不再平移首页内容，只让面板 Activity 以 `slide_in_from_left` 从左侧滑入覆盖（关闭时 `slide_out_to_left` 滑出），面板宽 = 屏幕短边（竖屏宽 1080px），首页保持原位；`RssFragment` 移除 `landPanelPushed` / `landPanelWidth` 与返回时的回滑动画。
  - 原版图标：`RssSideIcon` 新增 `setResIcon(int)`（资源图标模式，按 `RssTheme.drawable` 解析主题 / 夜间 / 按下态变体，36dp 居中绘制）；侧栏三个按钮改用原版顶栏同款图标 `home_account`（订阅管理）/ `home_search`（搜索）/ `home_customize`（设置），全屏按钮保留自绘。
  - 弹窗宽度：`RssDialog.show` 的窗口宽度由 `MATCH_PARENT` 改为 `min(widthPixels, heightPixels)`（竖屏不变；横屏 = 短边 1080px 居中，卡片宽 954px 与竖屏一致）；位于左侧覆盖面板内的弹窗（`RssLandscape.isLeftPanel`）通过 `lp.x` 左移偏移，使其居中于面板而非整屏。
- 附带修复（本轮测试中发现）：
  - 竖屏启动后旋转到横屏不进入多列布局：宿主 `MainActivity_` 声明 `configChanges` 吞掉配置变化，其 Resources configuration 在旋转后仍是旧值（实测 `orientation` 恒为 2 横屏），`updateOrientationMode` 误判。新增 `isLandscapeNow()`，优先以 `host` 实际布局宽高判断（宽 > 高为横屏，未布局时回退配置）。
  - 浅色切深色后横屏详情空态变白：WebView 未加载页面时自绘白色背景；改为 WebView 背景透明（`Color.TRANSPARENT`），页面底色由外层 `landArticleBody` 承载，`applyLandscapeTheme` 同步更新该背景。
- 单测：`/tmp/diag/Unit50.java` 的 `testV72b` 扩至 7 条（新增面板内弹窗偏移、`isLandscapeNow`、透明 WebView 断言）；`pass=1245 fail=0`。
- 模拟器 rss35 实测（APK 19,971,130 B，sha256 `bdece1fb…`）：
  - 浅色横屏：侧栏 RSS / 放大镜 / 齿轮与原竖屏顶栏同款图标；点订阅管理 / 设置，面板从左侧覆盖滑入（宽 1080px，竖屏比例），右侧首页保持原位不被推动，返回后首页原样露出；
  - 弹窗：横屏搜索弹窗居中、卡片宽约 954px（与竖屏一致，未拉长）；面板内「添加订阅」弹窗居中于左侧面板（卡片 x 63–1017）；竖屏搜索弹窗宽度与改前一致；
  - 深色：侧栏夜间图标正常；浅 → 深切换后空态详情不再变白；深色全屏双栏正常；
  - 竖屏启动 → 横 → 竖 → 横多次旋转均正确切换；横屏详情转竖屏自动进入竖版文章页，返回竖屏首页标签栏完整；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v72b/`（12 张：`01_landscape_home_light`、`02_landscape_manage_overlay`、`03_landscape_panel_dialog_dark`、`04_landscape_search_dialog`、`05_landscape_settings_overlay`、`06_landscape_home_dark`、`07_landscape_fullscreen_light`、`08_landscape_fullscreen_dark`、`09_landscape_article_light`、`10_landscape_to_portrait_article`、`11_portrait_home`、`12_portrait_search_dialog`），已同步仓库 `screenshots/v72b/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72b.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），sha1 `91c48ebff104fc694346ec159b6f088781c286d8`，sha256 `bdece1fb9d401700eb13e9e8b16b1df13ac0de60a9e986f6062549b6b63a962c`；未升版本、未提交、未推送。

## v7.2c：横屏面板收窄 + 暗色遮罩、全屏分页阅读与自动隐藏顶栏（2026-12-23）
- 需求：1) 面板横向收窄至接近手机屏幕比例，展开后背景加暗色遮罩 / 模糊以聚焦面板；2) 全屏文章标题与作者来源左对齐（纸质书式排版），横向左翻页；全屏顶栏可自动隐藏、隐藏时内容沉浸铺满、点击再唤出。
- 改动：
  - 面板尺寸与遮罩：`RssLandscape.panelWidth` = 短边 × 9/16（1080 → 608px ≈ 232dp，满高 9:16 手机比例）；`setupLeftPanel` 窗口宽 608、`FLAG_DIM_BEHIND`（夜 0.58 / 日 0.42），清除 `FLAG_NOT_TOUCH_MODAL`（吞掉面板外触摸、不穿透首页）并加 `FLAG_WATCH_OUTSIDE_TOUCH`；`handleOutsideTouch` 在 `dispatchTouchEvent` 中同时处理 `ACTION_OUTSIDE` 与 `ACTION_DOWN` 且 `x >= 面板宽` → `finish()`（实测触摸模态窗口下 `ACTION_OUTSIDE` 不会下发，改由坐标判定关闭）。`RssManageActivity` / `RssSettingsActivity` 均接入。
  - 窄面板排版适配（≈232dp）：订阅管理隐藏「标为已读」按钮避免标题截断为「订阅…」，文件夹 / 订阅条目收紧内边距、图标与操作列，字号微调，副标题 / 作者行允许 2 行；设置页 gutter 16→12dp、分段控件 14→12sp、预览缩略图 104→60dp、设置行标题不再被挤压竖排（标题自然宽度单行 + 值列 2 行）、折叠摘要（AI 模型名）允许 2 行；`RssDialog` 面板内卡片 gutter 16→12dp、按钮 13.5sp / 8dp 横向、菜单项 15sp / 10dp、添加订阅提示改短「输入 RSS / Atom 链接」。
  - 全屏分页阅读：新增 `RssLandscapeReader.pagedJs()` / `UNPAGED_JS`；`.content` 固定高度多栏 `column-fill:auto`、`colW=(W-2*34-52)/2`、步长 `STEP=2*(colW+52)`；`.rss-title` / `.rss-author` 左对齐并随首栏流式排版（不用 `column-span:all`，避免后续页顶部出现标题高度空白）；图表引用 `break-inside:avoid`，分页图片限高 `48vh` 居中避免整栏空白；触摸跟手、阈值 / 速度翻页、边缘阻尼、竖向滑动放行、轻点经 `RssReader.onTap()` 通知原生；底部 `#rss-page-ind` 页码；`onPageFinished` 全屏时重注入，退出全屏 `UNPAGED_JS` 调 `__rssPager.destroy()` 恢复普通滚动。
  - 全屏顶栏自动隐藏：`RssFragment` 中 `landArticlePane` 改 `FrameLayout`，header（46dp + 顶部 inset）与发丝线叠于 WebView 之上；全屏时 host 顶部 padding=0、body topMargin=0，顶栏覆盖状态栏区域；`showLandChrome` / `hideLandChrome` 200ms 位移动画、3.5s 自动隐藏、轻点切换（隐藏→显示并重新计时；显示→隐藏）、`LandReaderBridge`（`@JavascriptInterface onTap`）注入为 `RssReader`；退出全屏 / 切回竖屏清理任务与状态。
- 单测：`testV72c` 扩至 10 条（新增窄面板排版、外部点击坐标关闭、分页样式左对齐流式标题作者、弹窗紧凑按钮 / 提示等断言），`pass=1252 fail=0`。
- 模拟器 rss35 实测（APK 19,979,322 B，sha1 `49634c3c…`，sha256 `c1c30c08…`）：
  - 浅色横屏点订阅：面板宽 608px（9:16），右侧首页原位并覆暗色遮罩；标题「订阅管理」、条目「1 个订阅 · 未读 1 篇」完整；点遮罩 (1500,500) 面板关闭、首页不受影响；
  - 设置面板：主题「跟随系统 / 浅色 / 深色」、字号 5 档、字体「跟随系统 / 思源黑体 / 思源宋体」完整；列表预览与文章预览正常；订阅数据「导出订阅 / 导入订阅」单行标题 + 说明 2 行；
  - 面板内弹窗：文件夹菜单（6 项单行、居中于面板）、添加订阅（提示与「确定 / 取消 / 搜索订阅源」单行）；
  - 全屏阅读：第 1 页标题 / 作者左对齐，首图与正文双栏，页码「1 / 3」；左滑翻到 2/3、3/3，右滑返回 1/3；等待 >3.5s 顶栏自动隐藏、内容上移铺满状态栏；轻点正文顶栏重新出现；点右上退出图标恢复三栏与普通文章详情，无页码残留；
  - 深色：面板、弹窗、全屏分页（深底浅字、图片正常）、退出全屏均正常；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v72c/`（16 张：`01_panel_manage_light`、`02_panel_settings_light`、`03_panel_settings_scrolled_light`、`04_panel_settings_data_light`、`05_panel_dialog_menu_light`、`06_panel_dialog_addfeed_light`、`07_panel_closed_light`、`08_fullscreen_page1_light`、`09_fullscreen_page2_light`、`10_fullscreen_bar_hidden_light`、`11_fullscreen_bar_shown_light`、`12_fullscreen_exit_light`、`13_panel_manage_dark`、`14_panel_settings_dark`、`15_fullscreen_page1_dark`、`16_fullscreen_page2_dark`），已同步仓库 `screenshots/v72c/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72c.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,979,322 字节，sha1 `49634c3c3e2aa15fb97c7a2b8e716828799eaa47`，sha256 `c1c30c080ac131298193ac605e9410fab8f91202b3c7b27d543b05217f2a494a`；未升版本、未提交、未推送。

## v7.2d：横屏设置 / 订阅管理面板按设备自适应宽度 + 挖孔贴边修复（2026-12-24）
- 问题定位（基于用户真机截图 2772×1272）：
  - 真机密度约 560dpi（density=3.5，短边仅 363dp），v7.2c 固定「短边 × 9/16」得到 716px ≈ **205dp** 宽；在系统字体放大（实测「跟随系统」字形宽约 201px，而胶囊宽仅 178px）下文字溢出蓝底胶囊，五档字号与设置行拥挤。
  - 面板窗口默认 `layoutInDisplayCutoutMode` 避让左侧短边挖孔，`Gravity.LEFT` 落在挖孔安全边界 → 面板左边缘从物理 **x=144px** 才开始，左侧多出 144px 暗条，同时 `RssSystemBars.listen` 还叠加了 `cut.getSafeInsetLeft()`（144px）作为列表左内边距。
- 改动：
  - 自适应宽度 `RssLandscape.computePanelWidthPx(widthPx, heightPx, density)`（`panelWidth` 改用 `WindowManager.getDefaultDisplay().getRealMetrics` 取物理屏尺寸；面板内优先取 `EXTRA_LEFT_PANEL_WIDTH`）：
    - 手机（短边 <600dp）：目标宽度 `shortDp × 0.88` 夹在 **320–420dp**，且不超过横屏总宽的 **46%**；
    - 平板 / 大屏（短边 ≥600dp）：目标宽度 `shortDp × 0.45` 夹在 **360–520dp**，且不超过横屏总宽的 **40%**。
  - 贴边与挖孔 inset：`setupLeftPanel` 显式 `lp.x = 0; lp.y = 0`，API≥28 设 `layoutInDisplayCutoutMode = LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`，窗口进入短边挖孔区贴齐物理 x=0；`RssSystemBars.listen` 对左侧面板 Activity 将 `left/right` inset 归零（避免二次缩进），`top`（状态栏）保持不变避免时钟与返回键重叠。
  - 紧凑排版改为按面板实际宽度触发：新增 `isCompactPanel(act)`（`isLeftPanel && panelWidthDp < 330dp`）。<330dp 保持 v7.2c 紧凑内边距/缩略图/行布局（其中面板 ≥300dp 时分段字号由 12sp 提至 13sp）；≥330dp 自动恢复常规非紧凑排版（`padH=16dp`、分段 14sp、预览缩略图 104dp、订阅管理「标为已读」按钮显示、弹窗 15–16sp 按钮与完整「输入 RSS / Atom 链接或网站地址」提示）。弹窗外框尺寸/居中仍按 `isPanel` 跟随面板宽度。
- 单测：`Unit50` 更新 v7.2c 面板断言为 v7.2d（宽度规则、挖孔模式、lp.x=0、isCompactPanel 及三档设备宽度纯函数数值断言 1120 / 950 / 720），并更新卡片 gutter 断言为 `isCompactPanel(ctx) ? 12 : 16`，`pass=1253 fail=0`。
- 模拟器 rss35 实测（覆盖三种设备参数）：
  - 默认手机横屏（2400×1080 @ 420dpi）：面板宽 950px（362dp，非紧凑），紧贴 x=0；主题「跟随系统 / 浅色 / 深色」14sp 宽松入胶囊、五档字号完整、预览卡片正常；订阅管理「订阅管理 + ✓标为已读 + +」同时显示无重叠；面板内「添加订阅」弹窗完整提示语与 15sp 三按钮单行居中于面板。
  - 模拟用户真机（`wm size 2772x1272`、`wm density 560`、`font_scale 1.15`）：面板宽 1120px（320dp，紧凑 13sp 分段）紧贴物理 x=0（原 144px 左侧暗条消失），占屏宽 40.4%；「跟随系统 / 浅色 / 深色」文字完全位于槽位与胶囊内无溢出；五档字号、预览卡片（60dp 缩略图）、「文章字体」三分段均完整；紧凑「添加订阅」弹窗居中、短提示与三按钮单行；点击 x=1130（面板外）面板正常关闭。
  - 模拟平板（2560×1600 @ 320dpi，短边 800dp）：面板宽 720px（360dp，非紧凑）紧贴 x=0，设置与订阅管理排版均正常。
  - 全程 `FATAL EXCEPTION` 0。
- 截图：`work/shots/v72d/`（9 张），已同步仓库 `screenshots/v72d/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72d.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,979,322 字节，sha1 `74b78a3e69814f649a0373de77ea390a073346f9`，sha256 `a92bd393fe8fe2b37b5747ffa87e1b011fd4c58375cb224b79322eafcbef8476`；未升版本、未提交、未推送。

## v7.2e：手机横屏左侧空间自适应利用（去挖孔空带 + 实测标签列宽，不写死像素）（2026-12-24）
- 问题定位（用户真机截图 2772×1272）：
  - 左侧文章列表前共占用 **702px**（屏宽 25.3%）：其中 **x=0–141px 为纯空白条**（`RssFragment.applyHostInsets` 给整个横屏容器加了 `paddingLeft = landInsetLeft` 左挖孔 inset），随后是 56dp（196px）图标栏与固定 104dp（364px）标签列。
  - 图标栏内图标字形仅约 63px，栏宽 196px 横向富余大；标签文字实测最宽约 224px（64dp），而标签列宽 364px，横向留白约 40dp；列表宽仅 978px，标题换行/截断偏多。
  - 用户要求：优化手机横屏左侧空间，且自适应不同设备、不写死。
- 改动（全部由屏幕短/长边 dp、宽高比与实际标签文字宽度计算，无固定像素宽）：
  - **贴齐物理左边缘**：新增 `RssLandscape.setLandscapeCutout(act, landscape)`（API≥28 横屏设 `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`，竖屏恢复 `DEFAULT`，挂在 `applyLandscapeChrome` 横竖屏切换点）；`applyHostInsets` 横屏左 padding 改为 `0`（保留状态栏 top inset 避免时钟与图标重叠、保留右侧 inset）。侧栏图标垂直位置仍在时钟下方（实测时钟 y=20–64px，RSS 图标 y≈166px 起，垂直无重叠）。
  - **图标栏宽度自适应**：`sideRailWidthDp(shortDp)` 平板（shortDp≥600dp）56dp，手机 `clamp(shortDp*0.12, 46, 56)dp`；内部图标按钮尺寸 `sideButtonSizeDp` = `min(46, railWidth-2)dp`（46dp 栏配 44dp 按钮）。
  - **标签列宽按文字实测 + dp 上下限**：`tagColumnWidthPx(maxLabelWidthPx, extraPadPx, shortDp, density)`，其中 `maxLabelWidthPx` 遍历所有标签 `tv.getPaint().measureText(text)` 并计入各标签自身 `paddingLeft/Right`（自动适配系统 fontScale、标签字数与中英文长度），extraPad 为 14dp 胶囊呼吸余量；上下限按设备分级：`tagMinWidthDp`（平板 92dp / 手机 `clamp(shortDp*0.20, 72, 88)`dp），`tagMaxWidthDp`（平板 152dp / 手机 `clamp(shortDp*0.29, 100, 120)`dp）。
  - **标签行高与内边距自适应**：行高 `tabRowHeightDp`（平板 46dp / 手机 `clamp(shortDp*0.115, 38, 44)`dp，短屏多露标签）；横向 padding `tabHorizontalPadDp`（平板 14dp / 手机 10dp），文字显式水平居中。
  - **列表/详情分配自适应**：`landListWeight` / `landArticleWeight` —— 手机且屏宽高比 ≥1.95 时 1.08 : 1.0（列表更宽），其余设备维持 0.95 : 1.05。
  - 重算时机：`applyLandscapeColumnMetrics()` 在 `buildLandscape` 末尾、`applyLandscapeChrome(true)`（含横竖屏配置变化且已在横屏的分支）中调用，实时更新侧栏/标签列/列表/详情 LayoutParams 并触发 `tabs.onTabsRebuilt()` 重绘选中胶囊。
- 单测：新增 `testV72e` 3 条（横屏挖孔窗口与左 padding=0、纯函数公式源码断言、多设备数值断言 46 / 49.32 / 56dp 栏宽与 349px 标签列与 1.08 权重），`pass=1256 fail=0`。
- 模拟器 rss35 实测（三种设备参数）：
  - 默认手机（2400×1080 @ 420dpi，d=2.625，短边 411dp）：图标栏 49.32dp≈129px 贴 x=0，标签列宽 217px（82.7dp 实测自适应）→ 标签列右分隔线从原 420px 前移到 **346px**；列表宽由约 940px 增至 **1065px**；「全部 (4)/人文 (1)/阅读 (2)…」胶囊紧凑居中；横竖屏往返后列边界稳定复现。
  - 模拟用户真机（`wm size 2772x1272`、`density 560`、`font_scale 1.15`）：标签列右分隔线由用户原截图 **702px 前移到 475px**（减少 227px 左侧占用）；图标字形起点 x=48px（栏宽 161px=46dp，贴物理左边缘，原 141px 左空白带消除），标签列宽 314px（90dp）；列表宽由 978px 增至 **1189px（+21.6%）**；时钟 y=20–64px 与 RSS 图标（y≈166px 起）无重叠；新侧栏位置点 RSS 图标正常弹出订阅管理面板；切竖屏恢复正常标题栏+横标签布局，再切回横屏边界一致；深色下横屏首页深底正常、无左亮条。
  - 模拟平板（2560×1600 @ 320dpi，短边 800dp）：图标栏 112px（56dp），标签列 184px（92dp 下限），标签右分隔线在 296px，列表宽 1075px；平板设置面板 360dp 非紧凑正常。
  - 全程 `FATAL EXCEPTION` 0。
- 截图：`work/shots/v72e/`（7 张），已同步仓库 `screenshots/v72e/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72e.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,979,322 字节，sha1 `ac700a24b5b06e2ee849061ad80dd8479a5a0f8e`，sha256 `23c3d8cd4cd948a202c579f7aedef6f7ff91541e46befd0f3d88fd515791781e`；未升版本、未提交、未推送。

## v7.2f：横屏选中胶囊加高美化、文章顶栏去标题 + 原版按钮（含 AI 翻译）与全屏图标加粗（2026-12-24）
- 需求：1) 分类标签选中框在横屏高度偏窄不和谐，自适应加高；2) 文章横屏顶栏去掉标题，保留全屏模式按钮并右对齐加上原有的按钮（统一样式风格）；追加：全屏图标略大、线条需加粗。
- 根因与改动：
  - **选中胶囊加高（`RssTabStrip`）**：原版 `explore_category_btn_selected.9.png`（xxhdpi 106px 高）上下固定透明/圆角帽合计约 34dp，而拉伸区只有中间 2px，放进 ~42dp 行高后白色胶囊本体只剩 ~18dp。竖向模式（`getOrientation() == LinearLayout.VERTICAL`）改为自绘圆角矩形：高度 = 行高 × `0.76`（行高由 `RssLandscape.tabRowHeightDp` 控制：手机 `clamp(shortDp*0.12, 40, 46)dp`、平板 48dp → 胶囊约 30–35dp），左右内缩按列宽 9%（夹在 8–16dp），圆角 9dp，颜色用 `RssMotion.blendColor(titleBarBg, accent, 夜 0.24 : 日 0.12)`（深浅色自适应的淡强调色填充，滑动切换沿用原 `chipRect` 插值动画）。竖屏横向标签仍用原版 9-patch 不变。
  - **文章横屏顶栏（`RssFragment`）**：`landArticleTitle` 置 `GONE` 且不加入顶栏；`landArticleHeader` 改 `CENTER_VERTICAL | RIGHT`、左右内边距均 8dp，按钮从左到右依次为 **全屏/退出全屏 → 更多 → AI 翻译**（原版竖屏阅读页最右两键保持 [更多][翻译] 原相对顺序，全屏键保留在旁），尺寸均 44dp×44dp（间距 2dp）。
  - **统一图标风格与全屏线条**：更多与翻译均用 `RssSideIcon.setResIcon` 加载原版资源（`iconRes` 通过 `getIdentifier` 查找 `rss_ic_more_selector` / `rss_ic_translate_selector`，开启态 `rss_ic_translate_on_selector`），与全屏按钮共用同一 View 尺寸与夜间绘制逻辑；`RssSideIcon` 全屏手绘图标先调大后因反馈再收敛：最终 `box = min(w,h) * 0.50f`（外框跨度约 17dp，紧凑）+ 描边 `max(1.9dp, 2.2*s)`（约 2.1dp 粗线），与「•••」和翻译图标视觉粗细一致。主题切换对三个按钮统一 `refreshPalette()`。
  - **更多按钮**：直接调用原版 `RssDialogs.showArticleMenu(activity, landArticle, null)`，弹出查看主页 / 标记已读未读 / 字号 / 复制链接 / 浏览器打开 / 分享原版菜单。
  - **AI 翻译按钮（横屏详情可直接翻译，无需跳页）**：`RssArticleActivity` 的 `trRuntimeJs()` 与 `buildInjectJs(...)` 改为包级 `static` 复用；`RssLandscapeArticle.buildHtml` 内嵌 `<script>` 运行时（`.rss-tr` 样式原本就由 `RssLayout.css` 提供）。开启时通过桥接 `LandReaderBridge.onLandTrParagraphs(token, json)`（带 `landTrGen` 令牌防串页、过滤 `.rss-tr`/嵌套段落/作者行）收集当前 DOM 段落并打 `data-tr` 标记，调用 `RssAi.translateAll` 逐段渐进输出（仅当前段显示「正在翻译…」占位、缓存 `landTrMap` 命中直接恢复、下一段占位交接），关闭走 `__rssTrClear()` 原地收起动画 + `已关闭 AI 翻译` Toast；全屏分页下每次注入/收起后延迟 380ms 调 `__rssPager.relayout()` 重算页数。切文章（id 变化）、切回竖屏、`onDestroyView` 均取消请求并清理状态；主题重建 HTML 时 `onPageFinished` 若仍开启翻译则自动恢复译文。
- 单测：同步 2 条旧断言（`trRuntimeJs` 可见性、`tabRowHeightDp` 新公式），新增 `testV72f` 3 条（竖向胶囊自绘与行高公式、顶栏无标题与三按钮顺序与原版资源、翻译运行时复用与 bridge/取消/重排断言），`pass=1259 fail=0`。
- 模拟器 rss35 实测（含端到端 mock 翻译服务 `http://10.0.2.2:8799/v1` 返回 OpenAI 兼容 JSON）：
  - 默认模拟器（2400×1080 @ 420dpi）：「全部」胶囊高约 79px（30dp）圆角淡蓝、文字居中；顶栏无标题，右侧依次全屏 / ••• / 翻译三图标，字形宽度均约 20dp 风格一致；点「更多」弹出原版文章菜单；点翻译开启蓝色激活态、标题下方注入带蓝竖线的译文块，再点关闭译文全部收起并弹「已关闭 AI 翻译」；全屏下唤出顶栏三按钮正常、双栏分页不受影响。
  - 模拟用户真机（2772×1272 @ 560dpi、`font_scale=1.15`）：标签列宽仍自适应 314px（分隔线 x=475px）不变；选中胶囊比例舒展；缩小加粗后的全屏图标外框 61px（约 17.4dp），与更多/翻译（约 20dp）协调；深色下选中胶囊为深底蓝字圆角块、翻译激活蓝图标、译文块深底浅字（#22262e + 蓝竖线）正常；全程 `FATAL EXCEPTION` 0。
- 截图：`work/shots/v72f/`（8 张），已同步仓库 `screenshots/v72f/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72f.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,983,418 字节，sha1 `fc16788df7b1b64d7442d0b527008e67a08e82db`，sha256 `8ccff9cfbc4d5f09946b2598187f416c68d266e01d886e0846e5005c2f35b7c1`；未升版本、未提交、未推送。

## 七、v7.2g 横屏选中胶囊回归竖屏原版样式 + 文章去顶栏改右侧悬浮菜单（本地试用，2026-12-24）

- 需求：1）横屏分类标签选中样式与竖屏一致，但宽度仍需按列宽自适应（不改回固定文字宽）；2）去掉横屏文章页顶栏，在屏幕最右侧加贴合本应用风格的悬浮菜单面板放置原有按钮。按长期约定不升版本、不提交、不推送。
- 选中胶囊（`RssTabStrip`）：移除 v7.2f 的自绘淡蓝圆角块 `drawVerticalChip`，横竖屏统一绘制原版 9-patch `explore_category_btn_selected`（白 `#FFFFFF` / 夜 `#3A3A3A` 圆角胶囊 + 柔和阴影 + 蓝色选中文字）。竖向模式下 `chipBoundsFor` 给胶囊外框固定 **48dp 高**（与竖屏 RadioButton 等高；9-patch 上下固定帽约 17dp、拉伸区仅 2px，因此外框 48dp 时白色胶囊本体恒为约 23.3dp，圆角与阴影不受横向拉伸影响）；**外框宽度自适应列宽**：列宽减去两侧留白（`verticalChipSideInsetDp` = 列宽 dp 的 9%，钳制 8–14dp），所有标签选中胶囊同宽贴合列宽，切换标签时沿用共享滑动动画平滑移动。竖屏逻辑完全未变。
- 右侧悬浮菜单面板（`RssFragment` / `RssLandscape`）：删除文章顶栏 `landArticleHeader`、顶栏发丝线 `landArticleHeaderLine` 与隐藏的 `landArticleTitle`，`landArticleBody` 在非全屏与全屏下 `topMargin` 均改为 0，正文从状态栏下方（全屏从屏幕顶端）铺满详情区。原 `landFullscreenBtn` / `landMoreBtn`（原版菜单 `RssDialogs.showArticleMenu`）/ `landTranslateBtn`（横屏渐进 AI 翻译）三个 `RssSideIcon` 按序放入竖向 `LinearLayout` 悬浮卡片 `landMenuPanel`，按钮间用 0.5dp 细分隔线（左右内缩 8dp）分隔。卡片沿用 `RssDialog` 视觉规范：`dialogBg` 底色（浅 `#FFFFFF` / 深 `#242424`）、12dp 圆角、0.5dp `divider` 描边、API≥21 下 `elevation=5dp` 柔和投影。
- 位置与尺寸自适应（`RssLandscape.menuButtonSizeDp` / `menuPanelRightMarginDp`）：按钮触控尺寸手机 `clamp(shortDp*0.12, 40, 46)dp`、平板 46dp；面板距详情区右边缘 `clamp(shortDp*0.022, 6, 12)dp`（平板 14dp），`Gravity.RIGHT | Gravity.CENTER_VERTICAL` 垂直居中贴最右，全部由短边 dp 计算，不写死像素。非全屏常显，并在非全屏下向 `.rss-wrapper` 注入与面板宽度成比例的 CSS `vw` 右内边距（`applyLandMenuTextClearance`，钳制 8–22vw，`onPageFinished` 重新应用），保证正文右边缘不被常显面板遮挡；全屏时移除该规则。
- 全屏沉浸交互保留：进入全屏显示悬浮菜单并 3.5s 后向右滑出 + 渐隐隐藏（`translationX(w)` + `alpha(0)`，200ms），轻点正文从右侧唤出并重新计时；退出全屏恢复常显。
- 单测：新增 `testV72g` 并同步 v7.2f 旧断言，Unit50 **pass=1263 fail=0**；`bash /tmp/build50b.sh` 打包成功（版本仍 5.6.50 / 3079）。
- 模拟器实测（rss35，演示库，AI 翻译走本地 mock 服务 8799 端到端验证）：
  - 默认手机参数（2400×1080 @ 420dpi、font 1.0）浅色：选中胶囊白色圆角阴影 + 蓝字与竖屏并排对比图确认样式一致、宽度随列宽；详情无顶栏、正文铺满、右侧悬浮菜单白底圆角描边协调；「更多」弹出原版文章菜单（查看主页 / 标记未读 / 字号 / 复制链接 / 浏览器打开）；「AI 翻译」开启后译文块注入、图标变蓝、描述变为「关闭 AI 翻译」，关闭后恢复；全屏进入显示悬浮菜单与双栏分页（左对齐标题），3.5s 后自动隐藏完全不可见，点按正文唤出、点退出全屏恢复正常三栏；`FATAL EXCEPTION` 0。
  - 模拟用户真机参数（2772×1272 @ 560dpi、font_scale 1.15）浅色与深色：标签文字不截断、选中胶囊自适应；深色悬浮菜单为深灰圆角卡片、分割线柔和、翻译激活蓝图标、译文块深底蓝条；滚动正文文字右边缘避让面板不被遮挡；深色全屏双栏分页与自动隐藏正常；切换标签到「阅读 (2)」后深色胶囊 `#3A3A3A` + 蓝字正确落位；`FATAL EXCEPTION` 0。
  - 测完已重置模拟器尺寸/密度/字体并关闭模拟器，关闭本地翻译 mock 服务，无残留进程。
- 截图：`work/shots/v72g/`（15 张，含竖横胶囊对比 `chip_portrait_vs_landscape.png`），已同步仓库 `screenshots/v72g/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72g.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,983,418 字节，sha1 `5858e86bc7a9022e07fdfa859bd8dbd4f387c1b8`，sha256 `b6e4cec8c09f7aa598db65a3dab57ba05390866830c4a79c73b07fb079814d8b`；未升版本、未提交、未推送。

## 五、v7.2i 贴边竖杠抽屉 + 点击/拖动丝滑呼出（本地试用，2026-12-24）

- 需求：悬浮面板改为自动贴边隐藏、只显示一个竖杠；手动点击/拖动竖杠呼出菜单，操作交互流畅丝滑；延续不挤压正文。按长期约定不升版本、不提交、不推送。
- 贴边竖杠（`RssLandscape` 纯函数 + `RssFragment` 自绘把手）：把原常显/渐隐卡片改为 `[竖杠把手][菜单卡片]` 一体 dock（`landMenuDock`，`Gravity.RIGHT | CENTER_VERTICAL`），透明触摸热区 `menuHandleTouchWidthDp=20dp` 内右对齐绘制细圆角竖条（宽 `menuHandleWidthDp=clamp(shortDp*0.015,5,7)dp`、高 `menuHandleHeightDp=clamp(shortDp*0.19,60,88)dp`、距右边缘 `menuHandleEdgeInsetDp=2dp`），颜色由 `dialogBg` 与 `tabText` 按 0.40 混合，日夜自适应、低调可见。dock 默认向右平移 `menuCollapseOffsetPx(cardWidthPx, density) = 卡片宽 + 4dp` 使卡片完全移出屏幕，仅剩竖杠贴边；20dp 热区保证细竖杠也易于点击/拖动。
- 丝滑手势与吸附（把手 `OnTouchListener` + `VelocityTracker` + `DecelerateInterpolator(1.7f)`）：
  - 点击把手直接切换展开/收起；拖动时 dock 随手指水平实时跟手（`translationX` 限幅 `[0, collapseTx]`），松手按位移过半或水平速度 `< -320 px/s` 判定吸附到展开（`0`，220ms）/ 贴边（`collapseTx`，260ms），按下与拖动中对把手轻微压暗反馈。
  - 展开后空闲 `menuAutoCollapseMs=2800ms` 自动平滑收回贴边；点击正文（非全屏 WebView 轻点 / 全屏分页 JS `RssReader.onTap`）或切换文章、切换全屏时均收回贴边。
  - API 29+ 在把手 `onLayout` 中调用 `setSystemGestureExclusionRects` 将该 20dp 边缘条声明为应用手势排除区，避免系统右缘返回手势抢占拖动（实测修复前拖动会误触发返回桌面，修复后拖动稳定呼出/收起）。
- 视觉与排版：卡片沿用 `RssDialog` 风格（14dp 级圆角/0.5dp 描边/柔和投影/细分隔线），三个按钮保持原样（全屏、更多原版菜单、AI 翻译）；正文零右侧留白、顶栏仍移除，`topMargin=0`，面板纯浮层不挤压内容；分类标签选中胶囊仍为 v7.2g 竖屏原版样式且列宽自适应。
- 单测：新增 `testV72i` 并同步 v7.2g / v7.2c 断言（含手势排除区与吸附判定），Unit50 **pass=1266 fail=0**；`bash /tmp/build50b.sh` 打包成功（版本仍 5.6.50 / 3079）。
- 模拟器实测（rss35，演示库，mock 翻译服务 8799）：
  - 默认手机横屏（2400×1080 @ 420dpi）浅色：收起态仅最右一条竖杠、正文铺满；点击竖杠滑出卡片（把手随卡片左移），2.8s 无操作自动收回仅剩竖杠；左拖竖杠呼出、右拖收起均跟手吸附；从竖杠呼出后「更多」弹出原版菜单、「AI 翻译」正常注入译文并激活蓝图标；点击正文收起；全屏双栏分页下竖杠常驻贴边、拖动呼出、自动收回正常；`FATAL EXCEPTION` 0。
  - 模拟用户真机参数（2772×1272 @ 560dpi、font_scale 1.15）深色：深色竖杠低调可见、呼出深色卡片配色协调、正文自然铺满；`FATAL EXCEPTION` 0。
  - 测完已重置模拟器参数并关闭模拟器，关闭本地翻译 mock 服务，无残留进程。
- 截图：`work/shots/v72i/`（13 张），已同步仓库 `screenshots/v72i/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72i.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,983,418 字节，sha1 `3c7e608f1e522abb63ee31ae99d1bd4692b5e440`，sha256 `2d71c6249d130100aac6c2e455c05b8cf37f06f02118f0e5e0db911124c2ef53`；未升版本、未提交、未推送。

## 六、v7.2h 悬浮面板不挤压内容 + 渐隐不消失（本地试用，2026-12-24）

- 需求：悬浮面板不要挤压内容；无操作后自动渐隐但不消失（调低透明度），点击显示，以降低对内容的影响；允许尝试更优方案。按长期约定不升版本、不提交、不推送。
- 不挤压内容：移除 v7.2g 的非全屏 `.rss-wrapper` 右侧 `vw` 内边距注入（`applyLandMenuTextClearance` 改为 `clearLandMenuTextClearance`，加载完成时清理旧版残留 CSS），正文按自然宽度完整排版，悬浮面板纯粹浮于内容之上；文章顶栏仍保持移除、body `topMargin=0`。
- 渐隐不消失（`RssLandscape.menuDimAlpha` / `menuDimShiftDp`，`RssFragment.dimLandChrome` / `showLandChrome`）：无操作 3.0s（全屏与非全屏统一）后，面板以 320ms 渐隐到 `alpha=0.24f` 并轻微右移 `4dp` 让出内容边缘，**始终保持 `VISIBLE`、不设 `INVISIBLE`、不滑出屏幕**，因此淡化态下按钮仍可直接点击（无需先点正文唤出再操作，减少一次点击）。点击正文任意位置（`showLandChrome(true)`，200ms 恢复 `alpha=1` 与 `translationX=0`）或切换文章、切换全屏时恢复满不透明并重新计时；全屏分页 JS 桥接与非全屏 WebView `OnTouchListener`（8dp 位移、500ms 内轻点判定，不拦截滚动/链接）双路支持点击唤出。
- 更优方案要点：相较「完全隐藏 + 点击唤出」，渐隐到低透明度保留面板可发现性与一步直达点击；非全屏也纳入渐隐避免长时间阅读时始终有全不透明卡片压字；配合 4dp 右移与零内容挤压，把对正文的视觉与排版影响降到最低。
- 单测：新增 `testV72h` 并同步 v7.2g / v7.2c 渐隐断言，Unit50 **pass=1266 fail=0**；`bash /tmp/build50b.sh` 打包成功（版本仍 5.6.50 / 3079）。
- 模拟器实测（rss35，演示库，mock 翻译服务 8799）：
  - 默认手机横屏（2400×1080 @ 420dpi）浅色：非全屏打开文章时面板清晰、正文自然铺满；3s 后面板渐隐为低透明度仍可见且正文从面板下方透出；淡化态直接点「更多」可弹出原版菜单；点击正文后面板恢复满不透明；全屏进入显示面板、3s 后渐隐不消失、双栏分页正文不受挤压；`FATAL EXCEPTION` 0。
  - 模拟用户真机参数（2772×1272 @ 560dpi、font_scale 1.15）深色：深色卡片渐隐后仍可辨识、正文自然铺满无右侧留白；淡化态直接点「AI 翻译」成功注入译文块并激活蓝色图标；深色全屏渐隐与点击唤出正常；`FATAL EXCEPTION` 0。
  - 测完已重置模拟器参数并关闭模拟器，关闭本地翻译 mock 服务，无残留进程。
- 截图：`work/shots/v72h/`（13 张，含浅/深渐隐前后与淡化态点击验证），已同步仓库 `screenshots/v72h/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72h.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,983,418 字节，sha1 `ea453f8f809fb16040b75ee140ccd367a3d58e69`，sha256 `a2e8e5381a067558f8109c41b6c87d9f392349c9a36541be6c42f6578a96e2ab`；未升版本、未提交、未推送。

## 九、v7.2j 卡片自身露边抽屉 + 紧凑自适应（本地试用，2026-12-24）

- 需求：去掉竖杠，悬浮面板右隐藏、仅露一点点圆角边缘；优化被裁切的阴影；图标排好不偏（严格居中）；翻译按钮放到第二位；面板不要太宽、协调一点；主要考虑平板表现。按长期约定不升版本、不提交、不推送。
- 抽屉自身化（`RssFragment.LandDrawerDock` + `RssLandscape`）：移除 v7.2i 的 `landMenuHandle` / `handlePaint` / `handleRect`，菜单卡片 `landMenuPanel` 自身即抽屉，`Gravity.RIGHT | CENTER_VERTICAL` 右对齐，默认右移 `menuCollapseOffsetPx(cardWidthPx, peekPx) = max(0, cardWidthPx - max(0, peekPx))` 仅露一条圆角边。露边/卡片点击或拖动呼出（`DecelerateInterpolator(1.7f)` + `VelocityTracker` 吸附，展开 220ms / 收回 260ms），展开后空闲 `menuAutoCollapseMs=2800ms` 自动贴边；API 29+ 在 `LandDrawerDock.onLayout` 对右缘 `menuGrabWidthDp = menuPeekDp + 8dp` 调用 `setSystemGestureExclusionRects`，避免系统右缘返回手势抢占拖动。
- 阴影裁切修复：卡片 `elevation=dp(8)`、`translationZ=dp(1)`、圆角 `dp(10)`，`landMenuDock` / `landArticlePane` / `landRoot` 均 `setClipChildren(false)` / `setClipToPadding(false)`，四边柔和阴影完整不被祖先裁切。
- 图标居中与顺序：左右内边距对称 `peekPad = round(dp(2) + menuPeekDp(shortDp)*density)`（左侧留白同时覆盖露边、避免误触按钮），分隔线左右 margin 同等于 `peekPad`；按钮顺序调整为「全屏 → AI 翻译 → 更多」，`landTranslateBtn` 居第二位。
- 手机/平板分级尺寸（`RssLandscape.menuButtonSizeDp` / `menuPeekDp`）：按钮平板（shortDp≥600）46dp、手机 `clamp(shortDp*0.105, 38, 42)dp`；露边平板 12dp、手机 `clamp(shortDp*0.020, 7, 10)dp`，全部由短边 dp 驱动，不写死像素。
- 单测：新增 `testV72j` 并同步 v7.2g / v7.2c 断言，Unit50 **pass=1266 fail=0**；`bash /tmp/build50b.sh` 打包成功（版本仍 5.6.50 / 3079）。
- 模拟器实测（rss35，演示库，mock 翻译服务 8799）：
  - 默认手机横屏（2400×1080 @ 420dpi）浅色：收起态仅露右侧一点点圆角边、无图标文字外泄、阴影完整；点击/拖动露边平滑呼出，2.8s 自动收回；三按钮居中且顺序为全屏/AI 翻译/更多，分隔线与图标等宽对齐；「更多」弹原版菜单、「AI 翻译」注入译文并激活蓝图标；全屏与深色表现一致；`FATAL EXCEPTION` 0。
  - 平板横屏（2560×1600 @ 320dpi）：按钮 92px（46dp @ density 2.0）、三图标中心 x 均为 2486 严格居中，卡片窄而协调、露边 12dp、阴影完整；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v72k/`（含 `phone_expanded.png` / `phone_peek.png` / `tablet_expanded.png` / `tablet_peek.png`），已同步仓库 `screenshots/v72k/`。
- APK 三处同步见 v7.2k 节（同一次构建产物，v7.2k 在其上追加导航栏沉浸）。

## 十、v7.2k 横屏导航栏沉浸（本地试用，2026-12-24）

- 需求：横屏要适配导航栏沉浸。按长期约定不升版本、不提交、不推送。
- 根因：竖屏自 v5.6.17 已做 true edge-to-edge（`RssSystemBars.apply` 透明状态栏 + API 30+ `setDecorFitsSystemWindows(false)` + 透明导航栏 + `setNavigationBarContrastEnforced(false)` + `APPEARANCE_LIGHT_NAVIGATION_BARS` 明暗图标同步），列表用 `applyBottomInset` 加底部 padding（`clipToPadding=false`）让内容滚到导航栏后方；但横屏 `applyHostInsets()` 却把 `landInsetBottom`/`landInsetRight` 作为 host 的整块 padding，把三栏顶起 63px、导航栏后面只剩纯色 host 背景，滚动内容无法延伸到导航栏后面，不是真正沉浸。
- 实现（`RssFragment.applyHostInsets` / `applyLandNavInsets`）：
  - `host.setPadding(0, top, 0, 0)`：底部与右侧 padding 归零，横屏 shell 与竖屏一致延伸到透明导航栏后面（顶部 `top = landArticleFullscreen ? 0 : landInsetTop` 逻辑不变，全屏连状态栏一起沉浸）。
  - 新增 `applyLandNavInsets()` 由各栏自行消费安全区，与竖屏 `applyBottomInset` 对齐：左侧栏设置按钮 `bottomMargin = dp(10) + bottom`；分类列 `landTabScroll` 底部 `padding = dp(4) + bottom`；文章列表复用 `applyBottomInset(bottom)`（listView / 空态视图）；文章正文 `landArticleBody` 与空态 `landArticleEmpty` 底部 padding = `bottom`，背景铺满到导航栏后方而正文末行避开手势条；悬浮菜单 `landMenuDock` 右侧 `rightMargin = landInsetRight`，避开个别设备横屏右缘导航栏/挖孔，`LandDrawerDock` 手势排除区保持相对卡片右缘。
  - `applyLandInsets()` 与 `applyLandscapeChrome(true)` 均调用 `applyLandNavInsets()`，旋转/主题切换/insets 变化时即时刷新。
- 单测：新增 `testV72k` 并同步 v7.2e host padding 断言，Unit50 **pass=1268 fail=0**；`bash /tmp/build50b.sh` 打包成功（版本仍 5.6.50 / 3079）。
- 模拟器实测（rss35，演示库）：
  - 手机横屏（2400×1080 @ 420dpi）浅色：底部 y=1017 中心由原纯白变为正文色，正文/列表延伸到导航栏后方，手势条清晰、正文末行避开手势条；深色手势条浅色、与深底协调。
  - 平板横屏（2560×1600 @ 320dpi）深色：底部内容延伸到底、手势条可见不压正文；全屏双栏分页下顶部状态栏图标清晰（浅色对深底）、正文从状态栏后方铺满、底部手势条与页码「1 / 2」正常；`FATAL EXCEPTION` 0。
  - 测完已重置模拟器显示参数并关闭模拟器与本地服务，无残留进程。
- 截图：`work/shots/v72k/`（12 张，含 `nav_light_article.png` / `nav_light_bottom.png` / `nav_dark_article.png` / `nav_dark_tablet.png` / `nav_dark_tablet_bottom.png` / `nav_dark_fullscreen.png` / `nav_dark_fullscreen_top.png`），已同步仓库 `screenshots/v72k/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72k.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,983,418 字节，sha1 `4e0a24a84048956cbf7b0a8ac850699befc939db`，sha256 `d304bd9a06f8b5fda3d965b80655d5685bf6fb3ffb86a544368cd6fed6f8fa58`；aapt 校验 `3079 / 5.6.50`；未升版本、未提交、未推送。

## 十一、v7.2l 分类标签以右整体左靠 + 全屏毛发线与横滑跟手（本地试用，2026-12-24）

- 需求：横屏下分类标签往左挪、使整个界面更协调更省空间；「分类标签以右的界面元素都要往左靠一点」；「文章全屏模式，最右边的毛发线去掉」；「文章全屏模式，文章横向滑动翻页不跟手」。期间曾尝试把胶囊与文字左对齐，用户反馈「不对。标签怎么歪了」，已回退并坚持严格居中对称胶囊。按长期约定不升版本、不提交、不推送。
- 标签选中胶囊与列宽（`RssLandscape` / `RssTabStrip` / `RssFragment.applyTabLayout`）：胶囊与文字保持居中对称（48dp 外框高度 + 按列宽比例 `verticalChipSideInsetDp` 居中，绝不做不对称 padding）；标签列宽继续收紧——`tabHorizontalPadDp` 平板 8dp / 手机 6dp，`tagMinWidthDp` 平板 72dp / 手机 `clamp(shortDp*0.155,54,68)dp`，`tagMaxWidthDp` 平板 116dp / 手机 `clamp(shortDp*0.22,78,94)dp`，`tagColumnWidthPx` 附加间距 `dp(14) → dp(8)`；全部由短边 dp 与实测文字宽驱动，不写死像素。
- 标签以右整体左靠（`RssLandscape.landListWeight` / `landArticleWeight`）：重平衡列表/详情权重，把分隔线、列表、详情与悬浮菜单重心整体左移——宽屏手机 `1.08 / 1.00 → 0.98 / 1.02`，平板 `0.95 / 1.05 → 0.88 / 1.12`，仍按实测纵横比分级，不写死像素。
  - 实测分隔线：平板 `x=282 / 1364 → x=256 / 1270`（左移 26px / 94px）；手机 `x=347 / 1413 → x=307 / 1333`（左移 40px / 80px）；列表文字起点平板 `x=294`、手机 `x=294`，选中胶囊严格居中不歪。
- 全屏去毛发线（`RssLandscapeReader.pagedJs` + `RssFragment.applyLandMenuPanelBg`）：
  - 根因：分页 CSS 的 `column-rule:1px solid rgba(128,128,128,.16)` 在双页中缝绘出贯穿竖线（深色 `(44,44,44)`、浅色 `(235,235,235)`）；全屏时悬浮菜单卡片 `gd.setStroke(0.5dp, divider)` 又在右缘露边处留下细描边。
  - 修复：分页 CSS 改为 `column-rule:0!important;-webkit-column-rule:0!important;`；`applyLandMenuPanelBg()` 在 `landArticleFullscreen` 下不设描边，并在 `applyLandArticleChrome()` 中随全屏态刷新背景。深/浅全屏中缝与右缘竖线均消失，仅保留正文图片占位框自身边框。
- 全屏横滑跟手（`RssLandscapeReader.pagedJs().onMove`）：根因 `off = base - dx` 方向与手指相反（左滑 `dx<0` 内容却右移，松手才跳页）。修复为 `off = base + dx`，边缘阻尼同步改为 `(page===0&&dx>0)||(page>=pages-1&&dx<0)` 时 `off = base + dx*0.3`，与 `onEnd` 的 `dx < -STEP*0.12 → page++` / `dx > STEP*0.12 → page--` 方向一致。
- 单测：新增 `testV72l`（标签列宽、居中对称、权重左靠、全屏跟手与去毛发线）并同步 `testV72e` 权重断言，Unit50 **pass=1272 fail=0**；`bash /tmp/build50b.sh` 打包成功（aapt 校验 `3079 / 5.6.50` 不变）。
- 模拟器实测（rss35，演示库）：
  - 平板横屏（2560×1600 @ 320dpi）深色：切换「阅读 (2)」胶囊居中不歪；全屏双页中缝 x=1279/1280 竖线与右缘描边均消失；用 7 页长文模拟分步触摸，左滑 `dx=-600` 时内容 1:1 跟手左移（图片右框 `1226 → 626`）、松手翻到「2 / 7」，右滑返回「1 / 7」；单页 `dx=-600` 按 0.3 阻尼左移 `180px` 并回弹。
  - 手机横屏（2400×1080 @ 420dpi）浅色：首页胶囊居中、列表/详情左靠；全屏中缝与右缘无毛发线，页码「1 / 2」与底部手势条正常；菜单露边/展开、阴影完整；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v72l/`（12 张，含 `tablet_dark_home.png` / `tablet_dark_tab2.png` / `phone_light_home.png` / `tablet_dark_fullscreen.png` / `tablet_dark_paged_p1.png` / `tablet_dark_swipe_follow.png` / `tablet_dark_paged_p2.png` / `phone_light_fullscreen.png`），已同步仓库 `screenshots/v72l/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72l.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,983,418 字节，sha1 `78327113feb72da507956282a5af80074225a4db`，sha256 `1d4135532500f639234cc7411f70be9c6e00fd695b49e0f12288db781deb7587`；未升版本、未提交、未推送。
- 勘误（v7.2m 复核）：v7.2l 收紧标签列与胶囊宽度的方向理解有误——用户真实需求是「左平移压缩界面空间，不是把横屏的选中框缩小」，且「包含标签栏在内的所有界面都往左移，因为最左栏和标签栏之间有一段比较明显的空白，收出来的空间留给文章详情」。v7.2m 已回退胶囊缩小、保持选中框原尺寸，改为整体左移消除空白；v7.2l 的全屏去毛发线与横滑跟手两项修复仍然有效并保留。

## 十二、v7.2m 图标栏不动 + 标签栏整体左移压缩空白（本地试用，2026-12-24）

- 需求：用户发红框标注「最左栏和标签栏之间有一段比较明显的空白」，明确「没改对啊，我是让你左平移压缩界面空间，不是把横屏的选中框缩小」「是包含标签栏在内的所有界面都往左移……收出来的空间留给文章详情」,最后强调「图标栏不要动」。按长期约定不升版本、不提交、不推送。
- 图标栏完全不动（回退中途尝试）：`RssLandscape.sideRailWidthDp` 恢复 v7.2e 原值平板 44dp / 手机 `clamp(shortDp*0.10,40,46)dp`，`sideButtonSizeDp` = `min(46, rail-2)`；`RssSideIcon.drawStockGlyph()` 恢复 36dp box 居中绘制，移除中途的 `railGlyph` 缩放/右贴逻辑。图标栏宽度、按钮与图标视觉均保持原样。
- 整体左移压缩空白（`RssLandscape.tagShiftLeftDp` + `RssFragment.applyLandscapeColumnMetrics`）：给 `landTabsCol` 设置负 `leftMargin = -round(tagShiftLeftDp(shortDp)*d)`，把标签栏连同其右侧的分隔线、列表、详情、悬浮菜单整体向左平移，吞掉图标栏右侧那一段空白竖带，腾出的宽度留给文章详情。`tagShiftLeftDp = max(4, sideRailWidthDp*0.5 - 14)`（平板 8dp、默认手机 6.55dp、真机 363.4dp 短边 6dp），按图标 24dp 视觉右缘 `railW/2 + 12dp` 再留 ~2dp 呼吸推导，绝不覆盖图标、不写死像素。
- 胶囊保持原尺寸且大字体不截断（`RssLandscape.chipBaseWidthDp` / `chipWidthDp` / `verticalChipSidePadDp` / `tagColumnWidthPx` + `RssTabStrip.verticalChipFrameWidthPx`）：`chipBaseWidthDp` 平板 75dp / 手机 `clamp(shortDp*0.17,58,68)dp` 为 v7.2k 基准，胶囊宽度解耦于标签列与左侧空白，按实测最宽纯文字宽 `maxLabelWidthPx/d + 2*tabHorizontalPadDp(shortDp) + 4`（`tabHorizontalPadDp` 平板 14/手机 10dp）增长，上限平板 160dp/手机 130dp；`verticalChipSidePadDp` 压到 1dp，标签列只留极小边距、胶囊严格居中对称（48dp 外框高度），既不缩小也不在 `font_scale=1.15` 下 ellipsize「全部 (4)」。`RssFragment.applyLandscapeColumnMetrics` 改为只量 `tv.getPaint().measureText()` 纯文字宽传入 `chipWidthDp`。
- 单测：更新 `testV72l` 为 v7.2m 断言（胶囊不缩、标签列紧贴、图标栏不动、负 margin 左移、`RssSideIcon` 居中不变），同步 `testV72e` / `testV72f` 的 `sideRailWidthDp` 断言，Unit50 **pass=1274 fail=0**；`bash /tmp/build50b.sh` 打包成功。
- 模拟器实测（rss35，演示库）：
  - 用户真机参数（2772×1272 @ 560dpi、`font_scale=1.15`）深色/浅色：图标栏图标完整不遮挡，「全部 (4)」胶囊左缘由 x=140 左移到 x=119（与图标栏右缘之间空白明显收窄），胶囊居中对称、文字完整不截断。
  - 默认手机（2400×1080 @ 420dpi）深色：分隔线 `x=289 / 1323`（较 v7.2l `307 / 1333` 进一步左移，空间让给详情）；平板（2560×1600 @ 320dpi）深色同样紧凑；文章页菜单「全屏 → 翻译 → 更多」居中、全屏分页「1 / 20」无中缝/右缘毛发线、左滑翻到「2 / 20」跟手正常；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v72m/`（8 张，含 `phone_real_dark_home.png` / `phone_real_light_home.png` / `phone_dark_home.png` / `tablet_dark_home.png` / `phone_dark_article.png` / `phone_dark_menu.png` / `phone_dark_fullscreen.png` / `phone_dark_paged_p2.png`），已同步仓库 `screenshots/v72m/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72m.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,983,418 字节，sha1 `252ba48158135b3fa576e3f902c01f89cf579ff9`，sha256 `bef7a504840dbf67d68de3f5c2ccad7fc4f15e91690dfa544e6536b4e663ef43`；未升版本、未提交、未推送。

## 十三、v7.2n 横屏文章页右上角可收纳菜单按钮（本地试用，2026-12-24）

- 需求：「把横屏文章页面的悬浮菜单改成右上角的可收纳菜单按钮，点击展开菜单，样式要适配界面风格」。按长期约定不升版本、不提交、不推送。
- 交互重构（`RssFragment`）：移除 v7.2j 的右缘露边抽屉与跟手拖拽（删除 `LandDrawerDock`、`landMenuDragging`、`landMenuPeekPx` / `landMenuCollapseDistancePx`），`landMenuDock` 改为普通 `FrameLayout`，`Gravity.TOP | Gravity.END` 固定右上角，内含纵向 `menuStack`：顶部为圆形菜单按钮 `landMenuToggle`（`RssSideIcon.ICON_MENU` 三横线，新增于 `RssSideIcon`），下方 6dp 间距挂原有动作卡片（全屏 → AI 翻译 → 更多，顺序与功能不变）。
- 样式与界面统一：按钮与卡片共用 `RssDialog` 表面 token——按钮为 `GradientDrawable.OVAL`（`RssColors.dialogBg` + 0.5dp `RssColors.divider` 描边，8dp elevation），卡片保持 10dp 圆角、同色底与发丝描边；展开时按钮 `setActive(true)` 变为强调色（与侧栏/标签激活态一致），收起恢复。深浅主题切换在 `applyLandscapeTheme` 中同步 `applyLandMenuToggleBg()` 与按钮调色板刷新。
- 展开/收起（`animateLandMenuTo`）：点击按钮切换，卡片从右上角为轴心缩放 0.88→1 并淡入（170ms，DecelerateInterpolator）；收起淡出缩回后置 `INVISIBLE` 不再拦截文章触摸（140ms，`withEndAction`）；点击文章（`onLandArticleTap`）、切换全屏/普通模式、打开新文章及闲置 2.8s（`menuAutoCollapseMs`）均自动收起。菜单完全不挤压文章正文。
- 安全区（`applyLandMenuDockMargins`）：右边距 `6dp + landInsetRight`，上边距 `6dp + (全屏 ? landInsetTop : 0)`，自适应挖孔、状态栏与右侧导航栏；全屏分页阅读时按钮仍保留在右上角可随时退出全屏，且位于正文上缘之上不遮挡文字。
- 单测：`testV72j` 改写为 v7.2n 断言（右上角按钮、圆形对话框表面、点击切换/自动收起、安全区边距、旧抽屉类与函数已移除），同步 `testV72g` / `testV72k` / `testV72l` 中旧抽屉断言，Unit50 **pass=1274 fail=0**；`bash /tmp/build50b.sh` 打包成功。
- 模拟器实测（rss35，演示库）：
  - 默认手机（2400×1080 @ 420dpi）深/浅色：右上角圆形按钮（42dp）与下拉卡片位置协调；点击展开「全屏 / 翻译 / 更多」，再点收起、点文章收起、闲置 2.8s 自动收起；全屏进入/退出正常，全屏分页「1 / 20」无中缝/右缘毛发线、按钮不压正文。
  - 平板（2560×1600 @ 320dpi）深色：按钮 46dp 自适应放大，卡片比例协调。
  - 用户真机参数（2772×1272 @ 560dpi、`font_scale=1.15`）深色：按钮避让状态栏与挖孔，与文章标题无重叠；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v72n/`（7 张：`phone_dark_home.png` / `phone_dark_article.png` / `phone_dark_menu.png` / `phone_dark_fullscreen.png` / `phone_light_menu.png` / `tablet_dark_menu.png` / `real_dark_menu.png`），已同步仓库 `screenshots/v72n/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72n.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,983,418 字节，sha1 `3a06c5d7c59103773d05c2e4492b8e2f4c95083c`，sha256 `af7d59cce0a4b0062ff95a112ba4a16f8a0cd82d92aa907a37b4b92f73601cfc`；未升版本、未提交、未推送。

## 十四、v7.2o 横屏文章页顶部居中横向常驻工具栏（本地试用，2026-12-24）

- 需求：v7.2n 右上角可收纳按钮反馈「有点遮挡视线，能不能改成放在文章居中正上方，横向放置，不用收纳」。按长期约定不升版本、不提交、不推送。
- 布局重构（`RssFragment`）：删除 v7.2n 的圆形按钮与整套收纳交互（`landMenuToggle`、`landMenuExpanded`、`landAutoHideTask`、`animateLandMenuTo` / `collapseLandMenu` / `scheduleLandAutoHide` / `cancelLandAutoHide` / `onLandArticleTap`、`applyLandMenuToggleBg`、`RssSideIcon.ICON_MENU`、`RssLandscape.menuAutoCollapseMs` 全部移除）；`landMenuPanel` 改为 `LinearLayout.HORIZONTAL`、`Gravity.CENTER_VERTICAL`，动作顺序仍为「全屏 → AI 翻译 → 更多」，之间用 `makeLandMenuVDivider`（1px × 22dp 竖向发丝线，左右 2dp 边距）分隔。
- 样式：工具栏为胶囊卡片，`GradientDrawable` 圆角 24dp、`RssColors.dialogBg` 底 + 0.5dp `RssColors.divider` 描边 + 8dp elevation，与对话框/分类胶囊风格统一；`applyLandMenuPanelBg` 同步分隔线颜色，深浅主题切换由 `applyLandscapeTheme` 刷新。
- 居中常驻（`applyLandMenuDockMargins`）：`landMenuDock` 位于 `landArticlePane`，`Gravity.TOP | Gravity.CENTER_HORIZONTAL`，上边距 `8dp +（全屏 ? landInsetTop : 0）`，左右 0，始终显示不收纳、不响应文章点击收起。
- 不遮挡正文（`applyLandArticleBodyPadding`）：`landArticleBody` 顶部预留 `8dp +（全屏 ? landInsetTop : 0）+ 按钮尺寸 + 2×4dp 内边距 + 6dp` 的工具栏条带，正文从工具栏下方开始；`applyLandNavInsets` 与 `applyLandMenuMetrics` 统一调用，底部仍保留导航栏安全区。
- 单测：`testV72j` 改写为 v7.2o 断言（横向常驻、无收纳逻辑、胶囊表面、竖向分隔线、正文顶部预留），同步 `testV72g` / `testV72i` / `testV72k` / `testV72l`，Unit50 **pass=1274 fail=0**；`bash /tmp/build50b.sh` 打包成功。
- 模拟器实测（rss35，演示库）：
  - 默认手机（2400×1080 @ 420dpi）深/浅色：工具栏在文章区顶部水平居中，胶囊样式协调，文章标题/正文从工具栏下方开始不被遮挡；全屏分页工具栏仍居中、标题 y=428 位于工具栏（底 y=205）下方，左滑「1 / 33 → 2 / 33」跟手、无中缝/右缘毛发线，点工具栏可退出全屏。
  - 平板（2560×1600 @ 320dpi）深色与用户真机参数（2772×1272 @ 560dpi、`font_scale=1.15`）深色：工具栏按按钮 dp 自适应、水平居中，避让状态栏与挖孔，不压标题；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v72o/`（6 张：`phone_dark_home.png` / `phone_dark_article.png` / `phone_dark_fullscreen.png` / `phone_light_article.png` / `tablet_dark_article.png` / `real_dark_article.png`），已同步仓库 `screenshots/v72o/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72o.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,983,418 字节，sha1 `8f6f8f664a64eef98c47a4ee44c40fe47fea135b`，sha256 `d287f26bcd1d498d64bb7ce9f536ae33565d6cebd456b4bc37742bd507a20def`；未升版本、未提交、未推送。

## 十五、v7.2p 工具栏自动隐藏 + 轻点唤出 + 圆角修正（本地试用，2026-12-24）

- 需求：v7.2o 常驻工具栏反馈「不行，这个样式太遮挡视线了，你帮我想一个更好的方案吧」，随后补充「注意这个菜单的圆角」。按长期约定不升版本、不提交、不推送。
- 方案：改为阅读态完全隐藏、按需出现——顶部居中横向菜单默认不可见，不占正文空间、不常驻遮挡；进入文章/切换全屏时短暂显示约 2.8s 后自动淡出隐藏，阅读中轻点正文（普通模式由 WebView 触摸监听、全屏分页由 JS `RssReader.onTap()` 桥接）可随时唤出/再次轻点收起；无文章选中时保持隐藏。`RssLandscape.menuAutoHideMs()=2800L`。
- 实现（`RssFragment`）：新增 `landMenuVisible` 与 `landMenuHideTask`；`showLandMenuTemporarily()` 淡入 + 从 -6dp 归位（160ms），`hideLandMenu(boolean)` 淡出后置 `INVISIBLE`（160ms，`withEndAction`）不拦截触摸，`toggleLandMenu()` 切换，`scheduleLandMenuHide` / `cancelLandMenuHide` 管理自动隐藏；移除 `applyLandArticleBodyPadding`，正文恢复无顶部预留、仍保留底部导航栏安全区；`openArticleInPane` / `setLandFullscreen` 调用短暂显示，`applyLandArticleChrome` 在无文章时直接隐藏。
- 圆角修正：`applyLandMenuPanelBg()` 由 v7.2o 的 24dp 全胶囊改回 10dp 圆角矩形，与 `RssDialog` 及旧悬浮菜单卡片风格一致（深/浅色均使用 `dialogBg` + 0.5dp `divider` 描边 + 8dp elevation）。
- 单测：`testV72j` 改写为 v7.2p 断言（默认隐藏、短暂显示与轻点切换、无正文顶部预留、10dp 圆角、竖向分隔线与按钮顺序），同步 `testV72g` / `testV72i` / `testV72k` / `testV72l`，Unit50 **pass=1274 fail=0**；`bash /tmp/build50b.sh` 打包成功。
- 模拟器实测（rss35，演示库）：
  - 默认手机（2400×1080 @ 420dpi）深/浅色：打开文章后工具栏短暂出现约 2.8s 自动隐藏；静置时正文完整无遮挡、无预留空白；轻点正文显示、再次轻点隐藏、闲置自动隐藏（像素采样验证 hidden/visible 切换）；首页无文章时工具栏不显示。
  - 全屏分页：进入后短暂显示（1 / 20）再隐藏，隐藏态顶部完全干净；左滑「1 / 20 → 2 / 20」跟手、无中缝/右缘毛发线；轻点页面唤出后点「退出全屏」回到普通模式。
  - 平板（2560×1600 @ 320dpi）深色与用户真机参数（2772×1272 @ 560dpi、`font_scale=1.15`）深色：工具栏 10dp 圆角、水平居中、避让状态栏与挖孔；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v72p/`（8 张：`phone_dark_home.png` / `phone_dark_article_hidden.png` / `phone_dark_article_menu.png` / `phone_dark_fullscreen_menu.png` / `phone_dark_fullscreen_hidden.png` / `phone_light_article_menu.png` / `tablet_dark_article_menu.png` / `real_dark_article_menu.png`），已同步仓库 `screenshots/v72p/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72p.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,983,418 字节，sha1 `4d4aa38f5e7ce7e8cc31c180956fdf8b0c657e03`，sha256 `963c4e51e1a55d3059d4e02ce2a399aa9887563a19acd90e6cc9426093459a91`；未升版本、未提交、未推送。

## 十六、v7.2q 横屏悬浮工具栏轻量化（本地试用，2026-12-25）

- 需求：「这个悬浮菜单样式有点厚重，能改轻量点不」。按长期约定不升版本、不提交、不推送。
- 方案：保留 v7.2p 的顶部居中、按需出现、10dp 圆角与按钮顺序，仅把「厚重卡片」减重为轻量浮层：半透明胶囊底 + 极淡描边 + 极轻投影 + 更小按钮与图标 + 更短更淡分隔线。
- 实现：
  - `RssFragment.applyLandMenuPanelBg()`：日间 `panelBg`（#f1f2f4）86% 透明、夜间 `dialogBg`（#242424）85% 透明；描边 0.5dp 日间 `divider` 60% / 夜间 30%；分隔线 `dialogDivider` 日间 65% / 夜间 45%；按钮 `setGlyphScale(0.78f)` 缩小 stock 图标。
  - `makeLandMenuVDivider()`：高 22dp → 14dp，边距 2dp → 1dp。
  - `applyLandMenuMetrics()` / 创建处：内边距 4dp → 2dp，按钮初始 42dp → 36dp。
  - 投影：`setElevation(8dp)` + `translationZ(1dp)` → `setElevation(2dp)`。
  - `RssLandscape.menuButtonSizeDp()`：手机 38–42dp → 34–38dp（`shortDp*0.10`），平板 46dp → 40dp。
  - `RssSideIcon`：新增 `glyphScale`（默认 1.0，侧栏不受影响）与 `setGlyphScale()`，`drawStockGlyph` 的 box 改为 `36dp * glyphScale`。
  - 10dp 圆角保持（`gd.setCornerRadius(dp(10))`）。
- 单测：新增 `testV72q`，同步 `testV72j` / `testV72g` / `testV72m` 断言，Unit50 **pass=1280 fail=0**；`bash /tmp/build50b.sh` 打包成功。
- 实测（rss35 演示库）：手机深色/浅色、平板（2560×1600 @320dpi）深色、真机参数（2772×1272 @560dpi、`font_scale=1.15`）深色下工具栏明显变轻：半透明胶囊、几乎无阴影、图标缩小、分隔线短淡；浅色首版白底 90% 透明在白色文章上几乎不可见，改为浅灰 `panelBg` 86% + 60% 描边后清晰且轻量；侧栏图标保持原尺寸未受影响；`FATAL EXCEPTION` 0。

## 十七、v7.2r 全屏模式侧滑返回退出全屏（本地试用，2026-12-25）

- 需求：「文章全屏模式适配侧滑返回 退出全屏」。
- 方案：横屏文章全屏时拦截系统返回（手势侧滑 / 返回键），先退出全屏回到三栏阅读，不关闭宿主 Activity；退出全屏或离开横屏即注销，恢复系统默认返回行为。
- 实现：
  - 新增 `RssBackCompat`：API 33+ 通过 `Activity.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(PRIORITY_DEFAULT, ...)` 注册 / 注销返回回调（targetSdk 35 在 Android 15 默认走预测性返回，普通 `KEYCODE_BACK` 监听不会触发）。
  - `RssFragment`：新增 `landBackToken` 与 `releaseLandBack()`；`setLandFullscreen(true)` 注册回调（回调中 `if (landArticleFullscreen) setLandFullscreen(false)`）并 `landRoot.requestFocus()`，退出全屏 / `onDestroyView` / 横屏拆壳时注销；`landRoot` 同时挂 `OnKeyListener` 作为 Android 13 以下返回键兜底。
- 单测：新增 `testV72r`，Unit50 **pass=1280 fail=0**。
- 实测（rss35，手势导航模式 2，API 35）：手机深色全屏后从左边缘 / 右边缘侧滑均退出全屏恢复三栏、应用保持前台；全屏按返回键同样退出全屏；非全屏按返回键正常退回桌面（未被误拦截）；平板深色与真机参数深色同样通过；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v72q/`（10 张：`phone_dark_menu.png` / `phone_light_menu.png` / `phone_dark_fullscreen_menu.png` / `phone_dark_back_exit_fullscreen.png` / `tablet_dark_menu.png` / `tablet_dark_fullscreen.png` / `tablet_dark_back_exit_fullscreen.png` / `phone_real_dark_menu.png` / `phone_real_dark_fullscreen.png` / `phone_real_dark_back_exit_fullscreen.png`），已同步仓库 `screenshots/v72q/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72r.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,983,418 字节，sha1 `3a7b9846de663cf57b107d5b065b8b5775819b11`，sha256 `a1f39298261b419c28a90bb30faf225e76b0a427e2787ef29f3b1dab0448de03`；未升版本、未提交、未推送。

## 十八、v7.2s 横屏图片代理 + 订阅源主页直入全屏 + 横屏 AI 总结面板（本地试用，2026-12-25）

- 需求：「1、当横屏时从订阅源主页进入内容时还是竖屏，可以直接进入全屏模式，优化一下 2、https://sspai.com/post/121513 这个源的文章怎么有的图片显示不出来 3、横屏也加上ai总结面板吧：主界面-面板位于文章下方，全屏模式-面板位于文章右半侧下方；样式风格和竖屏统一」；补充「要重点关注平板界面」。按长期约定不升版本、不提交、不推送。
- 方案：
  - 需求 1：横屏下订阅源主页 sheet 点击文章不再启动竖屏 `RssArticleActivity`，改为通过 `RssBus` 回调宿主的 `RssFragment`，关闭 sheet 后直接在横屏文章区打开并进入全屏分页阅读。
  - 需求 2：sspai 的 `cdnfile.sspai.com` 校验 Referer，无 Referer 返回 403。竖屏文章页有带 Referer/UA/磁盘缓存的图片代理，但横屏 WebView 完全没有代理，且 `isImageRequest` 中 `"imageMogr2"` 大小写写错导致无扩展名 URL 漏判，横屏打开摘要源时也不抓全文。抽出共享 `RssImageProxy` 并补全横屏全文抓取。
  - 需求 3：横屏文章区新增与竖屏同风格的 AI 总结面板：三栏普通模式位于文章 pane 底部通栏；全屏分页模式位于文章右半侧下方（宽 = pane 宽 50%，`Gravity.BOTTOM | Gravity.END`）；磨砂玻璃背景（复用 `RssFrost` 模糊 WebView 快照 + 渐变面纱），顶部 14dp 圆角，标题「AI 总结」+ 右侧状态文案（点击展开 / 正在总结… / 已生成 · 点击展开 / 点击重试 / 收起），与竖屏共用缓存签名（`RssTranslate.cacheSig`）与 `saveAiSummary`。
- 实现：
  - 新增 `RssImageProxy`：`isImageRequest`（扩展名 + `lower.contains("imagemogr2")` 修复大小写）、`articleReferer`（`scheme://host/`）、`imageResponse`、`fetch`（读 `ImgLoader.readArticleImage` 磁盘缓存 → `HttpURLConnection` 带 `RssFetcher.UA`、文章 Referer、Accept image、透传 Cookie → 非 `image/*` 返回 null → 写 `ImgLoader.writeArticleImage`）。
  - `RssArticleActivity.interceptFor` 改为委托 `RssImageProxy.fetch`；`RssFragment` 横屏 `landArticleWeb` 的两个 `shouldInterceptRequest` 重载接入同一代理。
  - `RssBus`：新增 `LandArticleSink` 接口、`setLandArticleSink` 与 `openLandscapeFullscreen(RssItem)`；`RssFragment.buildLandscape` 注册（`openArticleInPane(it); setLandFullscreen(true);`），横屏拆壳与 `onDestroyView` 注销。
  - `RssFeedDialog`：列表点击时 `isLandscapeHost()`（优先用 decor 实际宽高判断）成立则 `RssBus.openLandscapeFullscreen(it)`，成功即 `dismiss()` 并返回；否则走原竖屏入口。
  - `RssLandscapeArticle`：抽出 `cleaned(RssItem)`，新增 `buildPlain(Context, RssItem)` 供横屏 AI 面板使用；`RssFragment.openArticleInPane` 后台线程对 `RssService.needsFullContent` 的文章调用 `fetchFullContent` 升级为全文后再渲染并计算 `plain`/`aiSig`/缓存摘要。
  - `RssFragment` 横屏 AI 面板：`buildLandAiPanel` / `applyLandAiLayout` / `refreshLandAi` / `onLandAiToggleClick` / `expandLandAi` / `collapseLandAi` / `animateLandAiBody`（300ms/240ms 高度动画）/ `measureLandAiBody` / `capLandAiScroll`（正文最高 55% 屏高，超出由内部 `ScrollView` 滚动，展开动画结束与文案刷新/尺寸变化时重新限高，修复窄屏真机参数下面板撑满整屏并裁切底部的问题）/ `requestLandAiSummary`（`RssAi.summarize` + 重试回调 + `saveAiSummary` 持久化）/ `applyLandAiArticlePad`（非全屏时给文章底部注入留白，避免面板遮挡末段文字）/ `applyLandAiTheme` / `captureLandAiFrost`（350ms 周期模糊快照）/ `releaseLandAi`；`LandAiBg` Drawable 顶部 14dp 圆角 + 模糊快照 + 日夜渐变面纱。
  - 面板随 `setLandFullscreen`、`applyLandArticleChrome`、`applyLandNavInsets`、`applyLandscapeTheme`、文章 pane 尺寸变化自动重排。
- 单测：新增 `testV72s`（共享代理/Referer/磁盘缓存/imagemogr2 小写、订阅源主页直入全屏、AI 面板布局/磨砂/请求/缓存/签名/`buildPlain`/`applyLandAiArticlePad`/55% 限高滚动、横屏全文抓取），Unit50 **pass=1285 fail=0**；`bash /tmp/build50b.sh` 打包成功。
- 实测（rss35 演示库新增少数派 feed 与 `https://sspai.com/post/121513` 摘要文章，mock AI `http://10.0.2.2:8799/v1`）：
  - 手机横屏 2400×1080@420 深色：长按文章 → 查看主页 → 订阅源主页 sheet 点文章 → sheet 关闭并直接进入横屏全屏分页阅读（应用保持 `MainActivity_`，未起竖屏 `RssArticleActivity`）；全屏下 AI 面板位于右半侧下方，点击展开显示 mock 总结与「收起」；返回键退出全屏后 AI 面板回到文章 pane 底部通栏并保持展开；切换另一篇文章面板重置为「点击展开」；sspai 封面图/正文图片经代理正常显示，数据库确认正文已升级为全文。
  - 平板 2560×1600@320 深色：三栏首页正常；打开 sspai 文章封面图与正文正常、底部通栏 AI 面板（磨砂、14dp 圆角）；全屏分页下 AI 面板位于屏幕右半侧下方（宽 1216px ≈ pane 宽一半），展开后总结完整显示；订阅源主页 sheet 点文章直接进入全屏分页，面板显示「已生成 · 点击展开」；退出全屏恢复三栏。
  - 平板浅色：文章页、底部通栏 AI 面板（展开/收起）、全屏右下 AI 面板均为浅色磨砂、文字对比度正常。
  - 真机参数 2772×1272@560、`font_scale=1.15` 深色：文章与 AI 面板正常；修复前展开后面板占满文章区且底部文字被裁，修复后正文限高 55% 屏高可滚动、文章标题仍可见。
  - 竖屏 1080×2400@420 回归：首页/文章页正常，sspai 图片正常显示，竖屏 AI 面板不受影响；`FATAL EXCEPTION` 0。
- 截图：`work/shots/v72s/`（17 张：`phone_dark_feed_home.png` / `phone_dark_feed_home_fullscreen.png` / `phone_dark_fullscreen_ai.png` / `phone_dark_article_ai.png` / `phone_dark_switch_article.png` / `tablet_dark_article.png` / `tablet_dark_article_ai.png` / `tablet_dark_fullscreen.png` / `tablet_dark_fullscreen_ai.png` / `tablet_dark_feed_home.png` / `tablet_dark_feed_home_fullscreen.png` / `tablet_light_article.png` / `tablet_light_ai.png` / `tablet_light_fullscreen_ai.png` / `phone_real_dark_article.png` / `phone_real_dark_ai.png` / `portrait_dark_article.png`），已同步仓库 `screenshots/v72s/`。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72s.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,991,610 字节，sha1 `870c0e4046153317f12ecafaec01e355da38601e`，sha256 `de387ff5a732280318d92d0ed298857d8032f5a3846d03f1da04dfd34ab77ef7`；未升版本、未提交、未推送。

## 十九、v7.2t 横屏 AI 面板实时磨砂流畅度 + 侧滑返回跟手与过渡优化（本地试用，2026-12-25）

- 用户反馈：①横屏总结面板透明滚动不流畅；②侧滑返回界面切换不够流畅细腻；延续要求「要重点关注平板界面」。
- 需求 1：横屏 AI 面板磨砂改为 GPU 实时模糊（与竖屏同思路）
  - 原 v7.2s 每 350ms 在主线程 `landArticleWeb.draw()` 抓 WebView 并同步 `RssFrost.blur`，滚动时主线程被软件绘制与 CPU 模糊阻塞，`LandAiBg` 每帧还重建 Path/渐变。
  - `RssLandscapeArticle` 注入 `#rss-land-frost` 固定定位玻璃层（`backdrop-filter: blur(10px)`，直接挂 `document.body`，不受分页 `transform` 影响），由 Chromium GPU 每帧模糊背后正文，滚动 1:1 跟随、UI 线程零抓图；加载时通过 `window.RssReader.frostSupport(ok)` 检测 `CSS.supports` 上报能力，新文档 `onPageStarted` 重置能力标志。
  - JS 接口 `window.__rssLandFrost(l,t,w,h,on)`：物理 px 按 `devicePixelRatio` 转 CSS px，额外上延 24 CSS px 配合 `clip-path: inset(24px 0 0 0 round 14px 14px 0 0)` 实现顶部柔化圆角边缘；普通模式面板宽通栏（`l=0`）与全屏 dock 右下（`l>0`）同步。dock 右下时把页码 `#rss-page-ind` 的 `right` 设为面板宽，让页码在左侧剩余区域居中、不再被面板压住。
  - 原生侧：`RssFragment.syncLandAiGlass()` 计算面板在 WebView 坐标系的位置并调用 JS，玻璃就绪后 `LandAiBg.setLive(true)` 只画轻面纱（夜 `0x4d/0x8c`、日 `0x42/0x8a`）与少量展开遮罩（`setSolid`），不再画快照；圆角 Path 仅在 bounds 变化时重建。
  - 底部 inset 收尾：`applyLandNavInsets()` 使 WebView 底早于面板底（如 2400×1080 下 WebView 底 y=1017、面板底 y=1080），用 `liveRatio` 在面板接缝上方 12dp 画透明→pageBg 渐变、接缝以下画不透明 pageBg。修复了画渐变前未清 `solidPaint` 残留 alpha/Shader 导致渐变只剩约 15% 强度的问题，实测像素平滑过渡无硬台阶。
  - 降级快照（不支持 `backdrop-filter` 时）：移除 350ms 循环 `postDelayed`；改为 180ms 节流抓 1/8 小 Bitmap，放后台线程 `rss-land-frost-blur` 执行 `RssFrost.blur` 后经带 `gen` 守卫的任务回 UI 线程 `setSnapshot`；面板展开/收起/位置尺寸变化与 `onPageFinished` 时同步玻璃。
  - 限高修正（真机参数实测发现并修复）：原 `capLandAiScroll` 把 55% 屏高全给正文滚动区，未扣标题栏（约 99px）与面板上下内边距（含底部导航 inset），在 2772×1272@560、`font_scale=1.15` 下面板总高占约 79% 屏高。新增 `landAiScrollMax(innerW)` 预算 header 实测高 + 面板上下 padding + 分割线与间距后再算 `scrollMax`，使整块面板（含头尾）稳定在约 55% 屏高（实测 708/1272 ≈ 55.7% 含底部 inset）。
- 需求 2：侧滑返回跟手预览与界面过渡
  - 根因：targetSdk 35 但清单默认未开 `enableOnBackInvokedCallback`，系统只回调 `onBackInvoked`（日志 `mIsAnimationCallback=false`、ShellBackPreview `Trigger back without dispatching to animator`），收不到手势进度。
  - 最小范围开启：`work/apktool_full/AndroidManifest.xml` 仅给 `MainActivity_` 加 `android:enableOnBackInvokedCallback="true"`（不动 application 全局属性），开启后 `mIsAnimationCallback=true`，可收到约 60fps 进度；实测竖屏文章 back、横屏非全屏 back、全屏 back 行为与开启前一致。
  - `RssBackCompat` 新增三参数 `register(Activity, Runnable, SwipePreviewListener)`（保留两参数重载兼容旧用例）：API 34+ 且 preview 非空时注册 `OnBackAnimationCallback`，分发 `onBackStarted` / `onBackProgressed(progress, fromRightEdge = EDGE_RIGHT)` / `onBackCancelled` / `onBackInvoked`；否则回退原 `OnBackInvokedCallback`；注销仍走 `unregisterOnBackInvokedCallback`。
  - 跟手预览（`RssFragment.landBackPreviewListener`）：`onBackSwipeStart` 隐藏不参与缩放的悬浮工具栏（`hideLandMenu(false)`）并取消进行中过渡/预览动画；`onBackSwipeProgress` 以中心为 pivot 对 `landArticleBody` 与 `landAiPanel` 做纯渲染变换（`scale = 1 - 0.065p`、`alpha = 1 - 0.18p`、`translationX = dir * dp(20) * p`，右边缘侧滑 `dir=-1`、左边缘 `dir=+1`），不动布局参数、不触发每帧 layout；`onBackCancelled` 用 240ms `DecelerateInterpolator(1.4f)` 平滑回 identity。
  - 提交接续不跳变：提交侧滑不再先把 transform 立即 snap 回 1；`releaseLandBack()` 仅注销 token 并 `removeAllListeners()` 取消 `landBackAnim`（不重置变换），`animateLandFullscreenSwitch` 直接读取当前 `scaleX/alpha/translationX` 作为过渡起点回到 `1/1/0`。
  - 全屏进出过渡替换硬切：`animateLandFullscreenSwitch(entering)`（进入 280ms / 退出 320ms，`DecelerateInterpolator(1.5f)`）同时处理文章、AI 面板与三栏列（`landSidebar/landTabsCol/landListPane/landTabDivider/landListDivider` 从 `alpha=0, translationX=-dp(22)` 按 `i*0.06` 交错淡入归位）；取消旧动画先 `removeAllListeners()` 防止旧 `onAnimationEnd` 覆盖新动画变换；`onAnimationEnd` 统一 `resetLandSwitchTransforms()`。
- 单测与打包：`testV72t` 新增 7 条断言（实时玻璃无 350ms 循环、降级节流后台模糊、预测返回进度接线、进出过渡、清单仅 MainActivity_ 开启标志、提交接续当前预览变换、55% 总高预算扣头尾）；Unit50 **RESULT pass=1292 fail=0**；`bash /tmp/build50b.sh` 打包成功，aapt 校验 APK 内 `MainActivity_` 含 `android:enableOnBackInvokedCallback(...)=true`。
- 实测（rss35 手势导航 API 35，mock AI `http://10.0.2.2:8799/v1`）：
  - 手机横屏 2400×1080@420 深色：普通展开 AI 面板磨砂实时更新（滚动中途玻璃内模糊内容随正文刷新）、面板文字清晰、约 55% 限高；全屏右下面板与页码「1 / 17」互不遮挡；侧滑中帧可见文章/面板缩小变淡并轻微位移，提交后回三栏无残留缩放/透明度且 `MainActivity_` 保持前台；`keyevent 4` 全屏只退全屏、非全屏正常退出。
  - **平板 2560×1600@320（重点）**：深色普通底部通栏、全屏右下半侧下方 AI 面板磨砂与圆角边界准确、页码「1 / 6」居中于左侧不压面板；侧滑退出全屏恢复三栏且面板保持展开；浅色普通/全屏面纱不惨白不发灰、文字对比正常。
  - 真机参数 2772×1272@560、`font_scale=1.15`：修复限高预算后普通与全屏展开面板总高均约 55.7% 屏高，圆角完整、正文上方露出充足；侧滑退出全屏正常。
  - 竖屏 1080×2400@420、`font_scale=1.0` 深色回归：首页 → `RssArticleActivity`（AI 栏正常）→ 返回键回 `MainActivity_` 首页正常；全程 `FATAL EXCEPTION` = 0。说明：模拟器 `input swipe` 线性轨迹均触发提交，取消路径已通过代码审查与单测覆盖。
- 截图：`work/shots/v72t/` 与仓库 `screenshots/v72t/` 各 14 张并一致。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72t.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,995,706 字节，sha1 `1ca8586622c44652e1ddf298c7d61c7780eacdc0`，sha256 `c3a5821b4e5aa6610f8910d3a0a4f76c84a9052f12486232ffb6728a2b9760bb`；未升版本、未提交、未推送。

## 二十、v7.2u 横屏 AI 面板轮廓/浅色质感对齐竖屏 + 全屏切换顺滑场景过渡（本地试用，2026-12-25）

- 用户需求：①AI 总结面板轮廓不够清晰、浅色模式太透，质感与竖屏统一；②补充要求：全屏与非全屏间的切换画面需要顺滑优雅细腻；延续「重点关注平板界面」。
- 需求 1：横屏 AI 面板质感与竖屏 `aiCard` / `FrostBg` 统一
  - **顶部柔和投影（轮廓清晰的关键）**：将 `RssArticleActivity` 的 `PanelShadow` 由 `private` 改为包级可见（竖屏绘制逻辑零改动），横屏复用同一类——20dp 渐变区 + 6dp sigma 模糊 + 14dp 圆角剪影挖空（不在玻璃内部留下灰带）。新增 `landAiShadow` View 加在 `landArticlePane` 中、位于 `landAiPanel` 正下方一层；`syncLandAiShadow()` 同步其宽度、`leftMargin`、gravity、`translationY = -panelH + dp(14) + panel.translationY` 与 alpha；日夜颜色与竖屏一致（日 `0x2c000000`、夜 `0x52000000`），`applyLandAiTheme` 随主题切换更新，`releaseLandAi` 清理。
  - **玻璃高光与边缘亮线**：`LandAiBg` 移植竖屏 `FrostBg` 的顶部 sheen（16dp 渐变，日 `0x2c`、夜 `0x10`）与 specular rim stroke（0.75dp 宽、沿顶部 14dp 圆角向下 8dp 淡出，日 `0x66`、夜 `0x22`），在所有遮罩之后绘制，保证顶边与圆角轮廓利落清晰。
  - **浅色奶润度与模糊**：针对横屏较矮、封面蓝图常垫在面板下半截的情况（竖屏手机高，顶图很少落在底部面板后），在竖屏 `0x58/0x92` 深色面纱基础上：浅色面纱调至日 `0x60` 顶 → `0x98` 底（实时与快照一致，避免模式切换色差），展开额外遮罩 `solid` 日 `0x58` / 夜 `0x52`（随展开进度渐变，替代 v7.2t 的 `0x26` 弱遮罩）；CSS `backdrop-filter` 由 `blur(10px)` 提至 `blur(14px)`，降级快照模糊半径同步 `10f → 14f`。实测浅色面板内原蓝块区像素由 v7.2t 的约 `(199,210,225)` 提升并柔化为 `(209~229, 218~234, 230~241)` 浅冰蓝，文字对比度约 10:1，保留玻璃色彩感而不干扰正文。
  - **去掉底部纯白接缝带**：v7.2t 中 `landArticleBody` 底部垫了导航 inset 使 WebView 底早于面板底，原生只能用不透明 pageBg 收尾，浅色下形成约 63px 纯白底带（玻璃区 210–243、底带 255）。现改为与竖屏 `applyBottomInset` 一致：AI 面板可见时 `landArticleBody` 底部 padding 为 `0`，WebView 直接延伸到透明导航栏后方，玻璃铺满整个面板高度（`liveRatio ≈ 1`，底部无接缝）；无 AI 面板时仍保留 `bottom` inset。为避让全屏手势条与页码，`RssLandscapeReader` 在 `cssText()` 读取 `window.__rssBottomInset`（由原生 `injectPaged`/`syncLandBottomInsetJs` 写入 CSS px），分页底部内边距改为 `PADB+navB`、页码 `#rss-page-ind` `bottom` 改为 `12+navB`。
  - **展开/收起动画与竖屏同曲线**：`animateLandAiBody` 改为 420ms 展开 / 340ms 收起，插值器与竖屏一致（展开 `PathInterpolator(0.22f,1f,0.36f,1f)`、收起 `PathInterpolator(0.4f,0f,0.2f,1f)`），同步插值高度、`topMargin`（0↔8dp，消除收拢末端 ~9dp 跳变）、正文 `alpha` 与 `translationY`（12dp 轻移归位）及玻璃 `solid` 遮罩；加 `if (landAiAnim != a) return;` 和 `prev.removeAllListeners()` 防打断回跳；`measureLandAiBody` 去掉重复计入的 `dp(8)` margin。
  - **修复两处面板宽度/测量缓存问题（实测发现）**：①全屏面板宽度原先用进入前旧 `paneW*0.5` 固定像素值，布局回调再改宽导致面板外框 1280px 而子 View 仍按 587px 排布（文字挤在左半、右侧大块空白）；改为 `MATCH_PARENT` 宽度 + `leftMargin = Math.round(paneW*0.5f)`，FrameLayout 每次 measure 按剩余宽度重算子宽，`landAiShadow` 同步 `leftMargin`。②`landAiScrollMax` 不再对已布局的 `header` 调外部 `header.measure(EXACTLY,...)`（会污染 LinearLayout 测量缓存使标题栏比正文宽出一个 padH），改用已布局的 `header.getHeight()`。实测真机参数下 header 与 body 左右边界完全一致（1442–2716）。
- 需求 2：全屏 ↔ 非全屏顺滑场景过渡（替换 v7.2t 即时 GONE/VISIBLE + 单层硬切）
  - 原问题：`setLandFullscreen` 同一帧直接 `GONE`/`VISIBLE` 三栏列、WebView 宽度突变、`injectPaged` 异步 JS 重排与动画不同步，工具栏同时弹出。
  - **切换前整幅快照**：状态修改前 `captureLandSwitchSnapshot()` 把当前 `landRoot` 绘制成 Bitmap 覆盖层（抓取时临时把 `landAiPanel`、`landAiShadow`、`landMenuDock` 设为 `INVISIBLE`——不触发 layout 且不留旧面板/工具栏重影）；若上一次切换动画仍在进行，先 `cancelLandPaneSwitch()` 清掉旧覆盖层再抓，避免把半透明快照套娃烘进新快照。
  - **同步落定新布局再分页**：过渡开始时先把不透明快照 `ImageView` 加到 `landRoot` 顶层盖住画面，隐藏工具栏，然后对 `landRoot` 做两次同步 `measure/layout`（第一次触发的 `landArticlePane` 尺寸监听更新面板 margin 后再落定一次），随后执行 `injectPaged(entering)`，保证分页 JS 在最终 WebView 尺寸上同步重排，消除重排闪跳。
  - **错峰 smoothstep 交叉淡化 + 轻微景深缩放**：进入 460ms / 退出 480ms，`PathInterpolator(0.4f,0f,0.2f,1f)`；旧快照 alpha 按 `1 - landSmoothstep(0.04, 0.80, t)` 提前褪净、scale 轻微 `1 → 0.955`（进）/ `1 → 1.03`（出），新 `landArticleBody` 以 `landSmoothstep(0.14, 0.92, t)` 淡入并从 `1.03`（进）/ `0.98`（出）微缩放归位——两组无关布局不会在 50% 浓度硬叠成脏乱双影，叠加区偏向纸白底色；退出时三栏各列按 `i*0.04` 错峰 smoothstep 淡入并左移 `14dp → 0`；AI 面板与投影条在各自最终位置纯 alpha 淡入（不平移面板，确保原生面纱与 CSS 玻璃始终像素对齐）。动画帧只做渲染变换，零 layout。
  - **收尾与恢复**：结束（含 cancel，幂等 `landPaneAnim != anim` 守卫）通过 `clearLandSwitchOverlay()` 移除覆盖层并回收 Bitmap、`resetLandSwitchTransforms()` 复位变换（含 `translationY`），`syncLandAiGlass()` 后再调用 `showLandMenuTemporarily()` 让悬浮工具栏在场景落定后柔和淡入；`cancelLandPaneSwitch()`（如 `onBackSwipeStart` 中途侧滑、`releaseLandAi` 视图销毁）立即清覆盖层并归位变换。侧滑提交返回仍保留 v7.2t 的跟手预览，并在 `setLandFullscreen(false)` 把当前预览缩放/透明状态直接烘进切换前快照，无缝接续到三栏场景过渡。
- 单测与打包：Unit50 新增 `testV72u`（9 条断言）并同步 `testV72k`/`testV72r`/`testV72s`/`testV72t`/`v7.1i` 对应字符串断言，**RESULT pass=1299 fail=0**；`bash /tmp/build50b.sh` 打包成功，aapt 复核 `MainActivity_` 的 `enableOnBackInvokedCallback` 仍在。
- 实测（rss35 手势导航 API 35，mock AI `http://10.0.2.2:8799/v1`；用设备原始 framebuffer 高速连抓验证过渡中帧）：
  - **平板 2560×1600@320（重点）深色 + 浅色**：普通底部通栏与全屏右下半侧 AI 面板轮廓投影清晰、圆角高光细腻、浅色奶润不发灰/不透蓝块干扰、底部无纯白接缝；全屏下 AI 正文铺满面板宽（内边距对称）且页码「1 / 6」在左半居中；侧滑退出全屏回三栏保持面板展开、应用前台；原始帧连抓确认进入/退出过渡中帧交叉淡化干净、无黑屏闪白；**4 轮成对快速打断压测**（每轮间隔 0.22s < 动画时长）后界面与干净三栏基准平均像素差仅 **0.36**，无残留覆盖层/透明度。
  - 手机横屏 2400×1080@420 深色与浅色：普通与全屏面板质感/轮廓/宽度/页码均正常，侧滑退出全屏平滑恢复三栏。
  - 真机参数 2772×1272@560、`font_scale=1.15` 浅色：普通与全屏面板总高约 55%（实测顶部 y=572 / 屏高 1272 ≈ 55%），标题栏与正文左右边界精确对齐（1442–2716），轮廓与浅色玻璃效果达标。
  - 竖屏 1080×2400@420 浅色与深色回归：AI 面板与改动前完全一致（`FrostBg`/`aiCard` 未动），竖屏文章返回键正常回 `MainActivity_`；全程 `FATAL EXCEPTION` = 0。
- 截图：`work/shots/v72u/` 与仓库 `screenshots/v72u/` 各 14 张并一致（主体截图均取自最终安装 APK）。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72u.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），19,999,802 字节，sha1 `085abf6ed139d3e58faf68317ff05fc6ff8f2eaf`，sha256 `377950421e2fde77e0eae21cf007b803389f1dfe06d16ea6f86aaeb59f3afb35`；未升版本、未提交、未推送。

## 二十一、v7.2v 真机平板质感/裁切/透明与全屏左缘阴影适配（本地试用，2026-12-25）

- 用户反馈（基于三张真机 2520×1680 平板横屏截图）：①「质感和竖屏还是有区别，而且边缘被裁切了，应该做好适配」；②「而且看起来太透了」；③追加「全屏模式总结面板展开左边完全没有阴影和边缘，这个要优化优化的」。延续「重点关注平板界面」。
- 真机根因定位：
  - **太透/正文与 AI 文字重叠**：真机 WebView 上 `window.devicePixelRatio` 与 WebView 物理 px → CSS px 的实际比例不一致，横屏 `#rss-land-frost` 用 `l/r` 换算导致玻璃层错位甚至落到面板外；而 v7.2t/u 的 `frostSupport` 只要 `CSS.supports` 为真就把 `landAiFrostReady = ok` 直接置真、live 模式完全跳过原生快照，于是真机上 CSS 磨砂既未生效又无快照兜底，正文清晰透出。竖屏 `FrostBg` 之所以正常，是因为始终先用原生快照覆盖、`frostReady` 两帧确认后才淡出。
  - **边缘裁切**：全屏面板 `MATCH_PARENT` + `leftMargin=paneW*0.5` 直接顶到屏幕右缘，真机屏幕圆角/边距把右上角裁掉；底部与右侧未留呼吸空间。
  - **左侧无阴影/无边缘**：`PanelShadow` 与 `LandAiBg` 的 sheen/rim 只定义了顶边（竖屏底部通栏只有顶边可见），全屏右下半侧卡片暴露出一整条左侧竖边，既无投影也无圆角亮线。
- 修复实现：
  - **坐标换算改为实测比例**：`RssLandscapeArticle.__rssLandFrost(l,t,w,h,on,webW)` 新增第 6 参 `webW`（WebView 物理宽），用 `document.documentElement.clientWidth / webW` 实时推导 CSS px 比例，不再依赖 `devicePixelRatio`；`frostSupport` 在 `CSS.supports` 之外再用 `getComputedStyle` 校验 `backdrop-filter` 实际含 `blur`，避免能力误报。
  - **竖屏同款「快照兜底 + 确认淡出」**：`frostSupport` 不再直接把 `landAiFrostReady` 置真，先 `landAiBg.setLive(false)` 让原生 1/8 快照（`RssFrost.blur`，180ms 节流、后台线程）完全覆盖；`__rssLandFrost` 在几何稳定两帧后回调 `window.RssReader.frostReady()`，原生才 `LandAiBg.fadeSnapshotOut(220L)` 把 `snapOut` 从 1 淡到 0 切到实时 GPU 玻璃。`LandAiBg.draw` 按 `snapOutA = live ? snapOut : 1f` 用 `bmpPaint.setAlpha` 交叉淡化快照，`captureLandAiFrost` / `RssFrostBgTask` 不再因 `landAiCssFrost` 跳过，确保真机 CSS 玻璃未生效时始终有原生模糊兜底、正文绝不透出。
  - **页码避让双路径**：抽出 `window.__rssLandPageInd(l,w,webW)`，live CSS 与 snapshot fallback 两条路径都按同一实测比例把 `#rss-page-ind` 从面板下方移到左半区居中，避免页码压到面板左缘。
  - **全屏面板四边轮廓与右侧留白**：`applyLandAiLayout` 全屏时 `rightMargin = dp(10) + landInsetRight`，右上角与右缘不再贴边裁切；`LandAiBg.setEdgeLeft(landArticleFullscreen)` 在全屏改四角 14dp 圆角、增加 10dp 左侧竖向 sheen 与闭合四边的 rim 描边（自上而下渐变保底亮线），`outlineProvider` 同步四角圆；新增 `landAiLeftShadow`（14dp 水平渐变 `0 → 日 0x2c000000 / 夜 0x52000000`）仅全屏可见，`syncLandAiShadow` 同步其 `leftMargin = panelLeft - dp(14)`、高度、translationY 与 alpha，`applyLandAiTheme` 随主题更新颜色，`captureLandSwitchSnapshot` 与 `releaseLandAi` 一并处理。
- 单测与打包：Unit50 新增 `testV72v`（3 条断言，覆盖实测比例换算、快照兜底与 frostReady 淡出、全屏左缘阴影/右留白/四角轮廓），同步 `testV72t` 的 `__rssLandFrost` 签名断言，**RESULT pass=1302 fail=0**；`bash /tmp/build50b.sh` 打包成功。
- 实测（rss35 手势导航 API 35，mock AI `http://10.0.2.2:8799/v1`，重点覆盖真机截图尺寸 2520×1680）：
  - **平板 2520×1680@320 浅色 + 深色（真机截图尺寸，重点）**：普通底部通栏与全屏右下半侧 AI 面板均不透正文、与竖屏奶润磨砂一致；全屏展开面板左侧柔和投影 + 圆角 + 亮边轮廓清晰自然，右侧留 10dp 呼吸且右上角圆角完整无裁切，页码「1 / 7」完整落在左半区不被面板压住；强制关闭 CSS 玻璃走快照兜底对照测试同样不透正文、轮廓一致。
  - 平板 2560×1600@320 浅色、手机横屏 2400×1080@420 深色、真机参数 2772×1272@560 + `font_scale=1.15` 深色：普通与全屏面板轮廓/投影/圆角/页码/限高均正常，大字号下文字不裁切。
  - 竖屏 1080×2400@420 浅色回归：AI 面板与改动前完全一致（`FrostBg`/`aiCard` 未动）；全程 `FATAL EXCEPTION` = 0。
- 截图：`work/shots/v72v/` 与仓库 `screenshots/v72v/` 各 18 张并一致（含左/右缘放大与快照兜底对照）。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72v.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），20,003,898 字节，sha1 `84ba431a4c8ca4ad084e8198bf480dd4efba616c`，sha256 `3f31a08f703bdfd778bdcde6b2d8bf7770c665dd3ef9308f8c21090c6b5f4128`；未升版本、未提交、未推送。

## 二十二、v7.2w 横屏 AI 面板纯原生磨砂重构 + 全屏四边轮廓阴影与测量缓存修复（本地试用，2026-12-25）

- 用户反馈：「效果不行，再优化一下」（承接 v7.2v 后真机仍存在透正文、质感与竖屏不一致、全屏左缘无阴影/边缘、边缘裁切等问题）。
- 深层根因复盘：
  1. **CSS 磨砂握手只做几何检查**：v7.2v 的 `frostReady` 仅在 JS 中确认 `#rss-land-frost` 尺寸两帧稳定，无法证明真机 GPU 真正绘出模糊像素；220ms 后 `fadeSnapshotOut` 仍把原生快照淡成 `snapOut=0`，真机 WebView 上 `backdrop-filter` 静默不生效时，未模糊的正文就会直接透出并与 AI 文字重叠。
  2. **外部 `landAiBody.measure()` 污染测量缓存**：原先 `measureLandAiBody` 与 `capLandAiScroll` 直接对已挂载的嵌套子 TextView 调外部 `measure(EXACTLY w)`。当先在普通模式展开面板再切全屏时，面板宽度缩半，`ScrollView`（`FrameLayout`）在 layout 阶段按被污染的 `measuredWidth`（实测 `1714px` vs 容器 `1053px`）布局 `landAiBody`，导致面板文字右侧整段裁切缺字。
  3. **左缘无阴影与底部贴边**：手动 14dp 左阴影条 `0x2c000000` 在透明漏字的背景上不可见；面板 `bottomMargin=0` 贴屏幕底边，易被屏幕圆角或手势条压边。
- 修复实现（v7.2w）：
  - **彻底移除横屏 WebView CSS 磨砂**：`RssLandscapeArticle` 删除 `#rss-land-frost` DOM、样式与 `frostSupport` / `frostReady` JS 及桥接方法；只保留 `__rssLandPageInd(l,w,webW)`（全屏时按面板左缘精确 `width = l*r` 让页码在左半区居中）。
  - **纯原生模糊快照磨砂 `LandAiBg`**：始终先画不透明 `basePaint` 底色，再画 **1/8 快照按 `designH` 底部锚定矩阵**绘制（抓 `capH = max(当前高, 展开预算高)` 整条，展开/收起动画只改变裁剪框不拉伸模糊背景），旧快照 `prevSnap` 与新快照 `snap` 以 160ms 交叉淡化；`RssFrost.blur` 在工作线程执行，sigma 提到 **14dp**（箱体半径按 `sigma` 公式换算），配合奶润面纱（日 `0x6c→0xa4` 白、夜 `0x5e→0x98` 黑）与展开遮罩（`0x50` / `0x4c * solid`）——正文绝不透出，同时保留柔和色云层次。`landAiFrostWatch` 每 200ms 探测底层文章 `__rssPager.cur() + window.scrollY`（新增 `__rssPager.cur()`），仅在文章滚动/翻页变化时抓取快照（分页切换后 +320ms 落定补抓），**AI 面板内部滚动不触发抓图**。
  - **全屏改为真正的四边悬浮圆角卡片 + 原生硬件投影**：`applyLandAiLayout` 全屏使用 `leftMargin = round(paneW*0.5) + dp(8)`、`rightMargin = dp(16) + landInsetRight`、`bottomMargin = max(dp(16), landInsetBottom)`，`elevation = dp(20)`、`outline.setRoundRect` 四角 14dp 圆、`landArticlePane.setClipChildren(false)`；普通三栏模式仍为贴底通栏（顶角圆、`elevation=0`、保留竖屏同款 `PanelShadow` 顶部投影条）。移除旧手动 `landAiLeftShadow` 条，改由系统 RenderNode 在左上右下四边投出均匀柔和阴影；`LandAiBg` 全屏增加闭合 rim 亮线 + 0.5dp 中性细描边（日 `0x14000000` / 夜 `0x1fffffff`）保证白纸底上边缘也清晰；全屏底内边距回归 `padV=12dp`（底部安全距离由 `bottomMargin` 承担，不重复叠加）。`landAiScrollMax` 同时受屏高 55% 与 `paneH - bottomMargin - dp(20)` 约束。
  - **测量链修复**：新增内部 `LandAiScrollView extends ScrollView` 在自身 `onMeasure` 内按父传 `widthMeasureSpec` 和 `landAiScrollMax` 限高；`measureLandAiBody` 改用 `StaticLayout` + `landAiBody.getPaint()` 计算高度——全类无任何外部 `landAiBody.measure(...)`。
- 单测与打包：Unit50 `testV72w` 4 条新断言并更新旧玻璃/限高断言（含禁止 `landAiBody.measure(`），**RESULT pass=1302 fail=0**；`bash /tmp/build50b.sh` 打包成功。
- 实测（rss35 手势导航 API 35，mock AI `10.0.2.2:8799`）：
  - **重点 2520×1680@320 浅色/深色（真机截图尺寸）**：全屏展开（含翻页密集正文压在面板背后与缩放放大裁切检查）无任何正文透出；四边圆角完整、左缘阴影与顶/右/底阴影均匀清晰、底部抬离手势条，文字完整无缺字。普通三栏底部通栏面板顶投影/圆角与竖屏一致。
  - 2560×1600@320 浅色、2400×1080@420 深色、真机参数 2772×1272@560 + `font_scale=1.15` 深色：全部先普通展开再切全屏的场景下文字完整换行（`dumpsys` 实测 `LandAiScrollView` 宽 `1053`、内层 `TextView` 宽同为 `1053`，修复前为 `1714`），无横向裁切。
  - 竖屏 1080×2400@420 浅色回归：与原版完全一致；全程 `FATAL EXCEPTION` = 0。
- 截图：`work/shots/v72w/` 与仓库 `screenshots/v72w/` 各 14 张一致（含全屏/普通放大细节与竖屏对照）。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72w.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），20,003,898 字节，sha1 `b8b4825e771b0e53a855e0aa1c02e6c5a030f9a3`，sha256 `9f3fa911226fe735cafe766794e117d9ff9a8eb18a49f007974ebc500dccc727`；未升版本、未提交、未推送。

## 二十三、v7.2x 半露出贴底底栏造型 + 磨砂玻璃 60fps 实时跟手位移（2026-12-25）

- 用户真机反馈（2772×1272 横屏全屏截图）：①「样式不对，应该是半露出的形式」——v7.2w 做成了四边悬空、底部留空隙的四角圆浮卡；②「面板磨砂玻璃滚动效果不好，不流畅，而且没有实时滚动」——纯原生静态快照只靠 200ms 轮询重抓，滚动间隔内背景不动、停下才跳变。
- 半露出造型（对齐竖屏 `aiCard`，横屏普通三栏与全屏统一）：
  - `applyLandAiLayout`：`bottomMargin = 0` 贴齐屏幕底缘，底内边距 `pb = padV + landInsetBottom`（手势条安全区由 padding 承担，不抬卡片）；`elevation = 0`；底角直角、仅两顶角 14dp 圆（`outline.setConvexPath` + `LandAiBg` clip/rim 均用 `{r,r,r,r,0,0,0,0}`）；全屏 `leftMargin = max(dp(200), round(paneW*0.5))`、`rightMargin = landInsetRight`（右半侧贴右缘半露出），普通三栏 `leftMargin/rightMargin = 0` 位于文章栏下方。
  - 投影与边缘：`PanelShadow` 顶投影条在普通/全屏两种模式均显示（`MATCH_PARENT` 对齐面板左右 margin，`translationY = -panelH + dp(14) + panelTY`）；全屏左缘 `landAiLeftShadow`（12dp 宽，预计算 32×64 二维柔化 alpha 位图，横向由 0 渐入、纵向顶端 22% 柔淡入，避免硬截断横线，底边贴底），仅全屏显示。
- 磨砂玻璃 60fps 实时跟手（彻底移除 `landAiFrostWatch` 200ms 轮询抓图）：
  - 页面侧（`RssLandscapeArticle`）：注入 rAF `tick()` 循环，读 `window.scrollY`（非分页）或 `window.__rssPager.curX()`（分页实时 CSS `matrix`/`matrix3d` 的 translateX，真实反映手指拖拽与 300ms 翻页过渡的每一帧位移），用 `window.__rssWebW / document.documentElement.clientWidth` 实测比例换算成 WebView 物理像素 `(yp, xp)`，仅变化 ≥1px 时回调 `window.RssReader.onGlassScroll(yp, xp)`，静止零跨桥开销。
  - 分页侧（`RssLandscapeReader`）：`offX` 变量同步拖拽位移，`__rssPager.curX()` 解析 `getComputedStyle(content).transform` 实时平移量；`destroy()` 清理 `__rssPager` 与 transform。
  - 原生侧（`RssFragment`）：桥接 `onGlassScroll` 记录 `landGlassYPx/landGlassXPx` 并调用 `landAiBg.setScrollOffset(-(yPx - landFrostCapYPx), xPx - landFrostCapXPx)`，只改字段 + `invalidateSelf()`，GPU 端通过 `BitmapShader(TileMode.MIRROR, MIRROR)` + `LocalMatrix`（`postTranslate(b.left + dx, b.bottom - drawnH + dy)`）实时平移模糊背景——滚动帧内**零 `WebView.draw` 抓图、零主线程模糊**。同时 `scheduleLandAiFrostCapture(240L)` 防抖，停止滚动 240ms 后才后台重抓并 160ms 交叉淡化，`RssFrostBgTask` 落地时用 `-(landGlassYPx - capYPx)` 补偿模糊耗时期间的新位移，消除跳变。AI 面板内部文字滚动不触发底层文章位移回调，不做抓图。`onPageStarted` 重置偏移并清空 `landGlassLastCmd` 去重缓存；`syncLandAiGlass` 下发 `__rssWebW` 与页码避让。
  - 保留 v7.2w 的不透明 `basePaint` 打底（零透字）、`LandAiScrollView` + `StaticLayout`（零外部 `landAiBody.measure`，杜绝右侧裁切缺字）。
- 单测：`testV72x` 6 条断言（快照数学、实时 rAF/`curX`/`onGlassScroll`/`BitmapShader` 链路、异步模糊位移补偿、半露出造型、双模式 PanelShadow + 二维左柔影、禁外部测量），Unit50 **pass=1305 fail=0**。
- 实测：
  - 横屏截图矩阵（共 26 张含竖屏 2 张）：2772×1272@560 font 1.15（用户截图参数）深/浅、2520×1680@320 深/浅（平板重点）、2560×1600@320 浅、2400×1080@420 横屏手机浅，各拍普通收起/展开与全屏收起（半露出）/展开，全部贴底半露出、顶角圆与顶投影/左柔影自然、文字右侧完整无裁切（2520 展开整段完整显示至「进展。」）。
  - 实时跟手定量验证：2772 全屏分页横向拖拽过程中连拍，玻璃平均亮度逐帧连续变化（`240.24→240.39→240.84→242.08→243.50→245.20→246.92→249.33`，停止后翻页稳定）；普通三栏非分页纵向滑动跨帧互相关位移 `dy=2/44/46/54px`（corr≈0.99）与停止后 `dy=0`；2520 展开态纵向慢滑玻璃亮度每帧持续变化（`+4.77/+8.33/+2.90/+3.70/-6.77/+6.72`），确认磨砂背景在手指滑动过程中实时跟随而非停下才跳。
  - 竖屏 1080×2400@420 浅色 `aiCard` 回归完全一致；全程 `FATAL EXCEPTION` = 0。
- 截图：`work/shots/v72x/` 与仓库 `screenshots/v72x/` 各 26 张一致。
- APK 三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72x.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），20,003,898 字节，sha1 `be2fa70dc2e53406be5782c00765629f34f78e85`，sha256 `be20a5b174ff95b0a91d45d10cddce481753f7ff66e28dad9dc71be4c0f74f04`；版本仍为 `5.6.50`，未升版本、未提交、未推送。

## 二十四、v7.2z 横屏 AI 面板圆角阴影一体化 + 半露出视觉比例收敛（2026-12-25）

- 用户真机反馈链：
  1. v7.2x 实测后指出「圆角阴影不自然」+「而且露出高度太多了」：v7.2x 顶边用竖屏 `PanelShadow`（内部 box blur 贴到 view 边界被钳制）与独立的 12dp 左侧 `landAiLeftShadow` 条叠加，在圆角处形成阶梯拼接缝与竖直阴影硬断层；且 `padV=dp(12)`、`pb=padV+landInsetBottom` 导致收起探头偏高。
  2. 面板宽度先后反馈「横屏主界面和全屏两个状态的面板宽度最好是一致的」→「全屏时候面板应该是右半边居中」→「我觉得在横屏主界面面板也不要横向撑满文章区域，左右往中间收一定距离，保持样式统一」→「宽度就不要苛求统一了，以视觉和谐为主」。
- 最终实现（v7.2z，`RssFragment`）：
  - **一体化二维柔影 `LandSheetShadow`**（取代 `PanelShadow` + `landAiLeftShadow` 组合）：
    - 自定义 `Drawable`，将圆角卡片剪影（两顶角 14dp 圆、底角直角，底部延伸到 `h + radius` 以下）绘制在四周各留 `topZone/leftZone/rightZone = dp(24)` 安全边距的画布上，按 1/4 分辨率缩图后在内存像素上跑 `RssFrost.blur`（等效 sigma 7dp 盒模糊，`RssFrost.PASSES` 多轮逼近高斯）——**因为剪影四周有 24dp 零像素余量，模糊核不会撞到位图边缘产生钳制亮边/硬截断线**。
    - 绘制时 `clipOutPath(hole)`（API<26 降级 `Region.Op.DIFFERENCE`）把卡片自身剪影挖空，只把外侧半影画在面板下层；`LandSheetShadow` 的 view bounds 与面板左/右/上外扩 24dp 对齐（`leftMargin = plm - padL, rightMargin = prm - padR, height = panelH + padT`），`translationY` 与 `alpha` 与面板完全同步，展开/收起动画无滞后、无重采样抖动（仅在尺寸变化时懒重建一次位图）。浅色 alpha `0x34`、夜间 `0x5a`，左右两侧在间隙处也能看到对称自然的半影。
  - **半露出探头高度收敛**：`padV` 由 `dp(12)` 降为 `dp(7)`，`header.setMinimumHeight(dp(32))`（原 36dp），底内边距 `pb = dp(6) + Math.min(landInsetBottom, dp(10))`（手势条安全区封顶 10dp，不再把卡片整体抬高一大截），底边依然 `bottomMargin = 0` 贴齐屏幕底缘。正文 `landAiBody` 上下内边距改为 `dp(10)`。实测收起露出高度：2520×1680 为 140px（屏高 8.3%）、2560×1600 为 110px（6.9%）、2772×1272@font1.15 约 140px，仅露出标题栏形成标准半露出底栏。
  - **以视觉和谐为主的宽度与位置**（不再强绑两种模式像素宽度相等）：
    - 普通三栏：面板不再横向撑满文章栏，左右各内收 `insetH = dp(20)`（`wantLeft = wantRight = insetH`），底边贴齐屏幕底缘、右缘不顶屏幕右边，和全屏一样有左右留白。
    - 全屏：面板水平居中于右半屏——`rightLeft = paneW/2`、`panelW = round((paneW - rightLeft) * 0.84f)`（夹在 `[dp(200), rightHalfW - dp(16)]` 内），`wantLeft = rightLeft + (rightHalfW - panelW)/2`、`wantRight = paneW - wantLeft - panelW`，左右两侧留白对称。
  - 竖屏 `RssArticleActivity.aiCard` 零改动；v7.2x 的 60fps 实时玻璃位移（`onGlassScroll` + `BitmapShader` 平移 + 240ms 防抖快照补偿）与 `LandAiScrollView` 测量保护原样保留。
- 验证：
  - 单测 `testV72x` 更新断言（统一 `LandSheetShadow`、二维孔洞裁剪、收敛探头 padding、普通 `insetH` 内收与全屏右半侧居中公式），Unit50 **pass=1306 fail=0**。
  - 实测 37 张截图（`work/shots/v72z/` 与仓库 `screenshots/v72z/` 一致）：2772×1272@560 font 1.15 深/浅、2520×1680@320 深/浅、2560×1600@320 深/浅、2400×1080@420 浅（各含普通收起/展开、全屏收起/展开、圆角左右局部 2x 放大合成图共 5 张）+ 竖屏 1080×2400 浅色收起/展开回归。
    - 用 `uiautomator` 父链直接读取面板 bounds 逐一断言：`bottom == H` 贴底全部成立；全屏面板中心 X 与右半屏中心 `0.75*W` 偏差 ≤0.5px（如 2520 为 `1889.5/1890.0`、2560 为 `1919.5/1920.0`、2400p 为 `1800.0/1800.0`）；普通模式面板宽度小于右栏宽且左右内收 20dp。
    - 2x 圆角放大图确认浅色/深色下顶边与左右边缘阴影连续包裹圆角、无竖向断层、无水平硬截断线；展开态文字左右对称 16dp 内边距、完整换行（2520 完整到「进展。」，面板外左右两侧露出的文字为底层正文正常边缘）。
    - 横屏普通内收面板下继续纵向滑动正文，玻璃采样条亮度逐帧连续变化（`236.80→236.28→237.24→236.24→235.00→234.68`），实时跟手未回退；全程 `FATAL EXCEPTION = 0`。
- 三处 APK 同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72z.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），20,003,898 字节，sha1 `b433ac7145df2a011bb6a4993d9b3faefff6df92`，sha256 `c6a9a2d10aee06a9ac6deaa82e3cb32855e977034f17d48c5b2a54a29ed0864a`；版本仍为 `5.6.50`，未升版本、未提交、未推送。模拟器参数已重置并关闭，mock 已停止。

## 二十五、v7.2aa 横屏实时磨砂改为页面内克隆层 CSS blur（2026-12-25）

- 用户在 v7.2z 实测后反馈「模糊实时渲染还是有问题，解决一下」。
- 根因（v7.2x/z 方案）：`BitmapShader(MIRROR, MIRROR)` 平移 1/8 静态快照只能近似跟手——镜像平铺重复、停顿时重新抓图的二次跳变、异步模糊完成时位移补偿不准、快照过期；本质是静态位图永远滞后于真实滚动/翻页。
- 新方案（v7.2aa，彻底不用快照平移做实时背景，原生快照降级为兜底）：
  - **新增 `RssLandscapeGlass.java`（页面内实时磨砂运行时）**：在文章页注入固定层 `#rss-land-glass`（`position:fixed`、`overflow:hidden`、仅两顶角 14dp 圆角、`isolation:isolate`），内部 `#rss-land-glass-blur` 用 CSS `filter:blur(14px)`（同时写 `-webkit-filter`）由 WebView 合成器实时模糊，外扩 `M=ceil(Bl*3.2)` 避免模糊边缘透空；克隆 `.rss-wrapper` 到 `#rss-land-glass-doc`（`sanitize` 去掉 script/iframe/video/canvas/link/id/tabindex，复制 body 字体与页面背景色，`pointer-events:none` 完全不拦截触摸）。rAF 每帧：普通模式把克隆层 `translate3d(0,-scrollY,0)`，全屏分页把克隆 `.content` 设为与 `__rssPager.curX()` 相同的 `translate3d(x,0,0)`；在 `#rss-land-glass-blur` 内位移克隆层等价于 60fps 实时跟手，不抓图、不跨桥逐帧通信、无镜像重复。克隆 DOM 变更用 `MutationObserver`（childList/subtree/characterData + `src/style/class` 属性，过滤掉根 `.content` 的 pager transform 变更）160ms 防抖重建，翻译/懒加载图片自动同步。桥事件仅 `ready / live / hidden / unsupported`；不支持 `filter` 或 live 关闭时仍走 `onGlassScroll` + 原生快照兜底。
  - **`RssLandscapeArticle`**：删除旧 v7.2x 每帧 `onGlassScroll` 内联脚本，改为 `RssLandscapeGlass.runtimeJs()`。**`RssLandscapeReader`**：`curX()` 新增 `transUntil` 缓存——仅 300ms 翻页过渡/拖拽时读 `getComputedStyle`，其余直接返回 `-page*STEP` 或拖拽 `offX`，避免分页每帧强制样式计算。
  - **`RssFragment` 状态机与原生交接**：新增 `landGlassJsReady/Unsupported/Live/Visible/SentCmd/HideToken/HideCb/FsPending`；`onGlassEvent(evt,yPx,xPx)` 驱动 `canLandGlassLive()`（仅在静态稳定态启用：非加载、无面板动画、无全屏切换覆盖层、面板可见且宽高有效）、`refreshLandGlassLive()`（取面板相对 WebView 的物理像素矩形 + 14dp 圆角/14dp 模糊 + webW 下发 `__rssLandGlassShow/Show` 并去重）、`hideLandGlassThen()`（隐藏握手 + 150ms 超时兜底）、`prepareLandFallbackForAnim()`（AI 展开/收起动画前、返回手势预览开始时先切不透底兜底并请页面隐藏克隆层后重抓干净快照）；`setLandFullscreen` 在抓切换快照前先等待 live 层隐藏再重入，切换动画结束/取消、收起动画结束、返回取消后均重进 live。`onPageStarted` 重置全部状态并清快照；`captureLandAiFrost` 在 live/visible/隐藏握手期间直接返回。
  - **`LandAiBg`**：新增 `setLive(boolean live, boolean animate)`（180ms `liveMix` 0↔1）、`liveMix()`、`clearSnapshot()`；绘制时底图/快照 alpha 乘以 `1-liveMix` 淡出，只保留面纱/sheen/rim/展开 scrim 叠在页面模糊层之上；面纱随 `liveMix` 从兜底（日 `0x6c→0xa4`、夜 `0x5e→0x98`）过渡到与竖屏实时玻璃完全一致的日 `0x4e→0x8e`、夜 `0x58→0x92`，展开 scrim 上限也由日 `0x50`/夜 `0x4c` 收敛到竖屏 `0x44`，保证两方向质感统一。
  - **实测中发现并修复的几何时序缺陷**：展开/收起动画结束时 `landAiPanel.getHeight()` 仍是动画中间态布局高度（如 125dp，实际收尾 209dp），导致页面磨砂层矩形偏短、面板顶部露出清晰原文（在 2560×1600 深色、2772×1272 截图放大时可复现）；在面板 `OnLayoutChangeListener` 中布局稳定后补调 `refreshLandGlassLive()`，并在隐藏握手回调 `finally` 中再同步一次，修复后磨砂矩形与面板最终几何逐像素对齐。
- 验证：
  - 单测更新 `testV72w/u/x` 并新增 `testV72aa` 6 条（克隆 DOM+CSS blur、rAF 滚动/分页变换、原生 `liveMix` 淡出与竖屏同款面纱、live 生命周期边界、动画/全屏/返回手势切换、物理→CSS 坐标换算），Unit50 **pass=1312 fail=0**。
  - 通过 WebView devtools/CDP 直接读取页面状态逐帧验证：分页拖拽翻页（page 0→1）每帧克隆层 transform 与原 `.content` 完全相等（移动 `-50…-600`，过渡 `-729.145→-1038.9→-1220.76→-1244`，全程 `__rssLandGlassLive=1`）；停稳后原页与克隆层同为 `matrix(1,0,0,1,-1244,0)`、矩形同为 1260×840；普通模式纵向触摸滚动采样 scrollY `37→442` 与克隆层 `translate3d(0,-37…-442,0)` 逐采样精确一致。磨砂矩形同步：2520 普通收起 `[20,761,599,55]`、展开 `[20,608,599,209]`；全屏收起 `[681,785,529,55]`、展开 `[681,632,529,209]`（均贴底、全屏右半屏居中）；退出全屏后恢复 `[20,608,599,209]`、克隆容器 639×8931、doc 位移归零、实时层保持激活。
  - 最终包 30 张截图：2520×1680@320 深/浅、2560×1600@320 深、2772×1272@560 font1.15 浅、2400×1080@420 浅（各主界面/收起/展开/展开滚动）、全屏展开、展开/收起动画中间帧 3 组、竖屏 1080×2400@420 主界面/文章页回归；磨砂背景柔和透色、面板顶部无清晰原文透出、无裁切错位，`FATAL EXCEPTION = 0`。
- 三处 APK 同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72aa.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），20,007,994 字节，sha1 `0fa82230e63df9f9b7ac8041a7a1972aac23ea6d`，sha256 `f64a0c6284576cdaac6ea7df5ec3a7b75d0c563fbcb54c7b85c495c5087649f9`；截图 `work/shots/v72aa/` 与仓库 `screenshots/v72aa/` 各 30 张一致；两份 `eval/report.md` 本段一致；版本仍为 `5.6.50`，未升版本、未提交、未推送；模拟器参数已重置并关闭，mock 已停止。

## 二十六、v7.2ab 横屏面板展开/收起实时磨砂连续化（2026-12-25）

- 用户在 v7.2aa 实测后反馈「展开和收起时，面板的透明效果还不够流畅，还有点延迟」。
- 根因（v7.2aa 实现）：
  1. `animateLandAiBody` 开头调 `prepareLandFallbackForAnim()`：瞬时 `disableLandGlassForFallback(true)`（关闭 live、清快照 → 面板退回不透明纯色底）、异步隐藏页面克隆层、重抓 1/8 快照+后台模糊+160ms 交叉淡化；动画结束再重新 `show` → 2 帧 rAF → `live` ack → 180ms `liveMix` 淡入。透明层全程经历「消失→不透明→快照→淡入」，即不流畅与延迟的来源。
  2. 即便改为逐帧下发 `place`，外层窗口尺寸每帧变化会同步改变 `filter: blur()` 图层尺寸，合成器逐帧重建模糊表面；逐帧 `evalLandJs` 又受桥接/主线程延迟影响，实测高度呈阶梯（55→68→112→124→125 停顿后跳 209）。
  3. `measureLandAiBody` 用 `StaticLayout` 估算，比真实 `WRAP_CONTENT` 少约一行：已加载内容展开动画落点 191 CSS、真实 208.5 CSS，动画结束瞬间面板与玻璃一起跳 ~17.5 CSS px；收起高度增量漏算 8dp 边距。
  4. 首次展开时总结尚未返回，先按 2 行占位文本高度（130.5 CSS）展开，结果到达后文本变长，面板与玻璃瞬跳到 208.5 CSS。
- 修复（v7.2ab）：
  - **展开/收起不再回退快照**：`canLandGlassLive()` 允许 `landAiAnim != null`（仍拒绝 `landPaneAnim` / `landSwitchOverlay` / 页面加载 / 全屏切换待定）；`animateLandAiBody` 移除 `prepareLandFallbackForAnim()`（后者仅保留给返回手势预览），`LandAiBg.liveMix` 全程 1，底图/快照不淡出，面纱/描边/sheen 连续不闪。
  - **`RssLandscapeGlass` 新增 `place()` 与 `animRect()`**：`place(l,t,w,h,rad,blur,webW)`（`window.__rssLandGlassPlace`）原位更新裁剪框；`animRect(dHpx,durMs,ease)`（`window.__rssLandGlassAnim`）把面板高度变化交给页面 CSS transition，时长/曲线与原生 ValueAnimator 一致（展开 420ms `cubic-bezier(0.22,1,0.36,1)`、收起 340ms `cubic-bezier(0.4,0,0.2,1)`），由 WebView 合成器驱动；`#rss-land-glass-blur` 改为 `position:fixed` + 视口恒定尺寸 + `translate3d` 平移补偿，裁剪窗口改变时不再重算模糊表面；`place()` 写入前清除 transition，`animRect` 从当前 `getBoundingClientRect()` 与当前 transition 状态续接，可中途反向/重定向。
  - **精确几何与收尾**：`animateLandGlassLive()` 在动画启动时发一次 `animRect` 并清空 `landGlassSentCmd`，动画期间 `syncLandAiGlass()` 不再逐帧 `place`（无逐帧桥调用）；收起按真实结束边距 `endBodyMargin = expand ? endMargin : 0` 计算增量；`onAnimationEnd` 通过 `landAiPanel.post` 等 WRAP_CONTENT 布局落地后再 `syncLandAiGlass()/refreshLandGlassLive()`，避免旧矩形回跳；`refreshLandGlassLive()` 在 live 可见且几何变化时改为原位 `place`，不再隐藏重显与淡入。
  - **精确目标高度**：新增 `measureLandAiBodyExact()`（临时 WRAP + `measure(EXACTLY parentW, UNSPECIFIED)` 走真实子树，失败回退原估算），展开/结果目标高度与最终 `WRAP_CONTENT` 一致，终点零跳变。
  - **结果到达平滑过渡**：新增 `settleLandAiExpandedContent()`（`onResult` 与重试 `onAttempt` 展开态调用）：若仍在展开动画中则 `animateLandAiBody(true)` 从当前高度/透明度/位移重定向；否则以 260ms easeOut 高度动画 + 同曲线页面 `animRect` 过渡到新测量高度；`landAiPanel` 布局回调继续兜底对齐。
- 验证：
  - Unit50 更新 `testV72w/x/aa` 断言并新增 v7.2ab 断言，**pass=1315 fail=0**。
  - CDP 逐帧采样（2520×1680 浅色，live 状态全程 `1`）：
    - 首次展开（占位→总结返回重定向）：裁剪窗口 `55→138.5→191.8→204.3→208.5`（单段 420ms easeOut，`transition` 正确），随后处于 `208.5` 稳定；无 191→208.5 终点跳变、无隐藏/快照抓取；
    - 已加载收起：`208.5→102.7→65.5→55`（340ms `cubic-bezier(0.4,0,0.2,1)`）；再展开：`55→191.2→206.7→208.5`（420ms），裁剪窗口与面板几何一致且贴底；
    - 全屏右半屏居中：收起 `208.5→55`、展开 `55→208.5`，`live=1` 全程；浅色展开中间帧可见面板磨砂透出下方卡片，深色展开质感正常。
  - 截图 25 张：2520×1680 浅/深、2560×1600 深、2772×1272@560 font1.15 浅、2400×1080@420 浅各 4 张（主界面/收起/展开/展开滚动），竖屏 1080×2400 主界面/文章页 2 张，全屏展开 1 张，展开/收起动画中间帧 2 张；`FATAL EXCEPTION = 0`；竖屏无回归。
- 三处 APK 同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72ab.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），20,012,090 字节，sha1 `6c36a2bb1001b7e8f03a0896f2cd0a5a5ab6396c`，sha256 `d0206a9dbc4291d8039737036df51f2f79051ac9c021b6cafa95cbeacafb3b67`；截图 `work/shots/v72ab/` 与仓库 `screenshots/v72ab/` 各 25 张一致；两份 `eval/report.md` 本段一致；版本仍为 `5.6.50`，未升版本、未提交、未推送；模拟器参数已重置并关闭，mock 已停止。

## 二十七、v7.2ac 竖屏面板内收 / 长按菜单精简 / 全屏切换焕新 / 横竖屏方向跟随（2026-12-25）

- 用户在 v7.2ab 交付后提出四项：
  1. 「竖屏模式下，文章页面总结面板左右也不要撑满，统一视觉」；
  2. 「文章列表长按菜单的字号调整可以去掉」；
  3. 「再优化一下横屏下，全屏模式开启和退出时的过渡效果，需要足够细腻丝滑」；
  4. 「文章界面支持随设备横竖屏切换，当竖屏退出时为竖屏模式，横屏退出时也保持横屏模式」。
- 实现：
  - **竖屏文章页 AI 面板内收**：`RssArticleActivity` 卡片 `lpCard.leftMargin = lpCard.rightMargin = dp(20)`（与横屏面板 20dp 内收统一）；`PanelShadow` 构造新增 `insetH`，剪影圆角矩形与 `draw()` 挖空 `holeRect` 同步按内收缩减，阴影与实时磨砂层贴合圆角；页面 CSS `#rss-frost{left:20px;right:20px;...}` 与 `bodyWidth()` 同步适配。
  - **长按菜单精简**：`RssDialogs.showArticleMenu` 删除「字号」菜单项及 `showMenuChecked(activity,"文章字号",...)` 子菜单，仅保留「查看主页 / 标记为已读(未读) / 复制文章链接 / 用浏览器打开原文 / 分享」，`switch` 索引顺延。
  - **全屏切换过渡重写**（`RssFragment`）：`setLandFullscreen` 在 API 26+ 走 `tryGrabLandSceneThen`——用 `PixelCopy.request(window, landRootRect, bmp, ...)` 抓取当前窗口真实像素帧（含实时磨砂面板、阴影、工具栏）作为覆盖层；新布局在覆盖层下同步 measure/layout、`injectPaged`、`syncLandAiGlass`、`refreshLandGlassLive` 就绪（`landFsKeepLive` 让 `canLandGlassLive()` 在切换期间保持实时磨砂，`landFsGrabPending` 防重入）；`animateLandFullscreenSwitchClean` 只溶解旧帧 alpha（`1 - landSmoothstep(0.02, 0.92, t)`，进入 400ms / 退出 360ms，`PathInterpolator(0.4, 0, 0.2, 1)`），旧帧以枢轴在 `landArticlePane` 中心的轻微缩放（进入 `1 → 0.97`、退出 `1 → 1.025`）表达方向，结束后清理覆盖层并重新同步实时玻璃；PixelCopy 失败/未就绪回退 `setLandFullscreenLegacy` 旧快照路径。
  - **横竖屏方向跟随**：`AndroidManifest.xml` 的 `RssArticleActivity` 由 `portrait` 改为 `fullSensor`；`onConfigurationChanged` 切为横屏时 `handoffToLandscape()` 通过 `RssBus.requestLandscapeArticle(...)` 携带当前文章与范围（新增 `PendingArticle` 及 request/peek/take/clear 方法），以 `FLAG_ACTIVITY_CLEAR_TOP | FLAG_ACTIVITY_SINGLE_TOP` 拉起 `MainActivity_` 并 `finish()`，`overridePendingTransition(0, 0)`；宿主 `RssFragment.onResume` 与 `updateOrientationMode` 调用 `consumePendingLandscapeArticle()` → `openArticleInPane` + `setLandFullscreen(true)`，由竖屏文章页进入横屏后直接全屏分页；横屏下旋转回竖屏由 `updateOrientationMode()` 用携带文章重开竖屏文章页，竖屏退出回竖屏主页；横屏退出全屏（非旋转）保持横屏三栏。
- 验证：
  - Unit50 更新 `testV71j` / `testV71l` / `testV72t` / `testV72u` / `testV72w` / `testV72ab` 断言并新增 `testV72ac`（竖屏 20dp 内收 4 条，全屏 PixelCopy 切换 5 条，方向交接与宿主消费），**pass=1323 fail=0**。
  - 模拟器 rss35（API 35）实测：
    - 竖屏 1080×2400@420 浅/深色：文章页面板左右各内收 20dp、圆角/阴影/实时磨砂正常，展开文字完整；长按文章列表菜单为「查看主页 / 标记为未读 / 复制文章链接 / 用浏览器打开原文 / 分享」，无「字号」；
    - 横屏 2520×1680@320 浅色、2560×1600@320 深色、2772×1272@560 font1.15 浅色、2400×1080@420 浅色：三栏收起/展开、进入全屏收起/展开、退出恢复三栏全部通过；2520×1680 退出全屏中间帧可见旧帧溶解缩放；退出后 CDP 读取 `#rss-land-glass` 仍 `live:true, disp:block, rect [518.5,585.1,403,54.9]`；
    - 平板竖屏 1600×2560@320 深色：文章页总结面板左右 20dp 内收、展开正常；旋转交接 1600×2560 → 2560×1600 直接进入横屏全屏分页；
    - 方向交接：竖屏文章页 → `wm size 2400x1080` 后 `RssArticleActivity` finish、`MainActivity_` 置顶并进入全屏分页，退出全屏落横屏三栏；横屏 `wm size 1080x2400` 重开竖屏 `RssArticleActivity` 文章页，返回落竖屏主页；全流程 `FATAL EXCEPTION = 0`。
  - 截图 40 张（`work/shots/v72ac/` 与仓库 `screenshots/v72ac/` 完全一致）：竖屏浅/深色主界面·文章折叠/展开 7 张、长按菜单 1 张，2520×1680 浅色 7 张（含退出全屏中间帧），2560×1600 深色 6 张，2772×1272 浅色 6 张，2400×1080 浅色 6 张，方向交接 5 张，平板竖屏深色 3 张。
- 三处 APK 同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72ac.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），20,016,186 字节，sha1 `c792bd8aef7a9d34326d6ffb55fc25cb9d295ffd`，sha256 `e5df0af62269681fb30eb2aa5ca2effd5c87ef221fbd712153f7f9cdb33e2076`；aapt 校验 `3079 / 5.6.50`、`RssArticleActivity screenOrientation=fullSensor(0xa)`；仓库 `overlay/AndroidManifest.xml` 同步 `fullSensor`；版本仍为 `5.6.50`，未升版本、未提交、未推送；模拟器参数已重置并关闭，mock 已停止。

## 二十八、v7.2ad 横竖屏翻译状态保持 / 顶部悬浮菜单图标统一 / iui.su 每日分享源优化（2026-12-25）

- 用户在 v7.2ac 交付后提出：
  1. 「横竖屏切换要记住翻译开启状态，不要一切换就切换状态」；
  2. 「顶部的悬浮菜单图标要调整一下，线条粗细要和竖屏状态一致」；
  3. 「https://iui.su/fx/ 顺便这个订阅源也优化一下」。
- 实现：
  - **跨方向翻译开关记忆**：`RssArticleActivity` 的会话翻译表 `TR_MANUAL_ON` 扩展为两种方向共享的选择，新增 `sessionTranslateChoice(RssItem)` / `rememberSessionTranslate(RssItem, boolean)`；`adoptRendered` 以模式默认值（翻译常开且非同语言 → on，否则 off）为底、显式会话选择优先（`trOn = trConfigured && (remembered != null ? remembered.booleanValue() : trDefault)`）并回写当前状态；`rememberTrChoice` 去掉 `aiTrAlwaysOn` 限制（常开模式下手动开/关也被记住），`onResume` 中设置模式变更引起的自动开/关同样写入记忆。
  - 横屏 `RssFragment`：`openArticleInPane` 切换文章时先 `resetLandTranslate()` 再按共享记忆恢复 `landTrOn` 并刷新翻译按钮（`onPageFinished` 自动请求翻译）；`toggleLandTranslate` 的开/关均写回共享记忆；竖屏→横屏（`consumePendingLandscapeArticle`）、横屏→竖屏（`updateOrientationMode` 重开 `RssArticleActivity`）、横屏退出再进入等路径均保持最后状态（on/off 都保持，手动与常开模式一致）。
  - **顶部悬浮菜单图标统一**：`RssFragment.applyLandMenuPanelBg` 取消 0.78 缩放（`setGlyphScale(1f)`），翻译/更多图标按 36dp 素材原尺寸绘制，与竖屏标题栏 36dp 图标一致；`RssSideIcon` 手绘全屏/退出全屏图标线宽由 `max(1.9dp, 2.2*s)` 改为 `1.5dp`，与 stock 图标线宽一致。
  - **iui.su「每日分享」源优化**（`RssParser`）：新增 `isCounterImage(url)` 过滤访问计数器/点击徽章（`count.moeyy.cn`、`count.getloli.com`、`busuanzi`、`statcounter`、`histats`、`flagcounter`、`clustrmaps` 等及 `/@bsn*`、`name=bsn*` 签名）；`tidyMarkup` 从正文删除计数器图片并清理因此变空的 `<p>`；`extractImage` 跳过计数器图片，不再将其作为列表封面（此前列表右侧出现灰色占位、正文末尾出现无意义徽章/破图）；新增 `digestSummary` 对「≥2 个 `<h1>` 日期分节 + ≥8 个链接」的清单型文章，以最新日期分节及前三条链接标题生成列表摘要（如「12月24日：zxcs备份 · 套娃扑克 · 低价机票」），替代 feed 固定模板 description；普通文章摘要保持不变。
- 验证：
  - Unit50 更新 v5.6.42 / v5.6.46 / v7.2q 旧断言，新增 `testV72ad`（共享翻译记忆、横屏恢复/回写、图标 1.0 比例与 1.5dp 线宽）与 `testV72adFeed`（计数器过滤、封面跳过、摘要生成），**RESULT pass=1331 fail=0**。
  - 模拟器 rss35（API 35）：竖屏 1080×2400@420 打开《宋代瓷器的颜色》开启翻译 → 切横屏 2400×1080 交接全屏分页，翻译保持开启（标题/正文译文、按钮激活、分页 1/24）；横屏点击关闭（Toast「已关闭 AI 翻译」、译文移除、按钮灰色）→ 切回竖屏，重开文章页保持关闭（无译文、按钮灰色）；再次竖屏开启后切横屏/竖屏保持；冷启后竖→横交接正常；`FATAL EXCEPTION = 0`。
  - 悬浮菜单图标：2400×1080@420 下横屏顶部悬浮菜单三图标（全屏/翻译/更多）按 36dp 原始大小与 1.5dp 线宽绘制，与竖屏标题栏 36dp 图标逐项裁剪对比一致；平板 2560×1600@320 深色三栏/文章/菜单正常。
  - iui.su 源：刷新后 10 篇文章摘要为「12月24日：zxcs备份 · 套娃扑克…」等（不再为模板），封面不再取 `count.moeyy.cn`（5/6/11/12 月等为 null，仅 3/4 月保留正文真实图片 `https://oe.do/b/i/aipy.webp`）；正文 DOM `img=0`、无 `count.moeyy`、尾部空段已清理；竖屏列表/文章顶部与底部（原计数器徽章消失）、横屏三栏（右侧正文与日期分节/链接样式）与平板深色三栏/文章均正常。
  - 截图 20 张：`work/shots/v72ad/` 与 `smartisan-reader-rss/screenshots/v72ad/` 清单一致（iui 源列表与文章顶部/底部、翻译 on/off 在竖屏/横屏全屏/切回竖屏的保持与交接、横屏菜单图标、平板深色三栏/文章/菜单、图标裁剪对比 2 张）。
- 三处 APK 同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72ad.apk` = `smartisan-reader/锤子阅读-RSS版.apk`），20,016,186 字节，sha1 `8a18c486329a3dfc3a2f6ba2e352b355fbc988c2`，sha256 `2113cd6e22cef56abc53bde89c318fcf54f07d6ed037726c45f42433bf3ef029`；aapt `3079 / 5.6.50`、`RssArticleActivity screenOrientation=fullSensor(0xa)`；版本仍 5.6.50，未升版本未提交未推送；模拟器参数已重置并关闭，mock 已停。

## 二十九、v7.2ae 横竖屏切换改为跟随系统自动旋转 / 消除方向倒置不稳定 / 旋转交接稳态修复（2026-12-26）

- 用户反馈：
  1. 「横竖屏切换改成随设备自动旋转（关了就别切了）状态变化」；
  2. 「另外在文章页面横竖屏切换的时候，旋转方向不稳定」。
- 根因：
  - v7.2ac 将 `MainActivity_`、`RssArticleActivity`、`RssManageActivity`、`RssSettingsActivity` 的 `screenOrientation` 设为 `fullSensor`：`fullSensor` 忽略用户旋转锁定（自动旋转关闭时仍随传感器旋转），并放开全部 4 个方向（含反向竖屏 180° 与反向横屏）。关闭自动旋转后依然横竖屏切换，且文章页/横屏壳偶发整个界面倒置（180°/反向），表现为旋转方向不稳定。
  - `RssFragment.onResume` 中旋转交接的 `host.post` 用 `!isLandscapeNow()`（宿主布局尺寸，旋转后 resume 时仍为旋转前的竖屏尺寸）判断并 `clearPendingLandscapeArticle()`，会把有效交接文章丢弃，旋转落点（横屏全屏分页 / 三栏列表）不稳定。
- 实现：
  - 清单方向：`apktool_full/AndroidManifest.xml` 四个 Activity 的 `screenOrientation` 由 `fullSensor(0xa)` 改为 `user(0x2)`，仓库 `overlay/AndroidManifest.xml` 同步（MainActivity_ / RssArticleActivity / RssManageActivity / RssSettingsActivity 均 `user`，无 `fullSensor` 残留）。`user` 语义（AOSP `DisplayRotation.rotationForOrientation`）：旋转锁定时走 `mUserRotation`（关了自动旋转就不切）；未锁定时随传感器，反向竖屏 180° 对 `user` 且 `config_allowAllRotations=false`（手机）保持 `lastRotation`，不再出现倒置；`isValidRotationChoice` 同样排除 `ROTATION_180`。横竖屏外壳切换与文章页交接仍由配置变化驱动，无需额外开关判断。
  - 交接稳态：`RssFragment` 新增 `displayLandscapeNow()`（`WindowManager.getDefaultDisplay().getRealSize()` 读当前显示方向，独立于宿主旧 bounds 与可能滞后的 Activity 配置）；`onResume` 的 `host.post` 先 `updateOrientationMode()` + `consumePendingLandscapeArticle()`，仅当显示确已回竖屏才 `clearPendingLandscapeArticle()`（不再用 `isLandscapeNow()` 的旧尺寸判断）；`onLayoutChange` 的 `post` 在 `updateOrientationMode()` 后若 `!landscapeMode` 且显示为竖屏才丢弃 pending。有效旋转会在随后的 landscape 布局 pass 中被 `updateOrientationMode()`/`consumePendingLandscapeArticle()` 消费，旋转回来后再取消交接也不会遗留 pending。
  - `RssArticleActivity.handoffToLandscape()` 与 `RssFragment.updateOrientationMode()` 补充 `user` 方向语义注释。
- 验证（rss35 API 35；用 `adb emu sensor set acceleration` 注入真实重力姿态驱动系统旋转，不再用 `wm size` 伪造方向）：
  - 自动旋转开（`wm user-rotation free`，`accelerometer_rotation=1`）：竖屏首页 `(0,9.776,0)` → 倾斜 `(9.776,0,0)` 实测 `ROTATION_90`、`2400x1080`，首页切横屏三栏；返回竖屏正常。
  - 文章页竖屏 → 倾斜：交接 `MainActivity_` 进入横屏全屏分页（分页指示 `1 / 21`、无三栏 placeholder / 分类页签）；回正 `(0,9.776,0)` → `RssArticleActivity` 竖屏文章页。8 轮（2.5s 停留）与 5 轮（1.3s 快速往返）传感器横竖交替，每轮横屏均为全屏阅读（`placeholder=0, tabs=0`），无一次落入三栏列表；另一侧横屏 `ROTATION_270`（`(-9.776,0,0)`）同样交接并回正回竖屏文章页。
  - 锁定不切换：`wm user-rotation lock 0`（`accelerometer_rotation=0, user_rotation=0`）下文章页倾斜到横屏 → 实测仍 `ROTATION_0`、`topResumedActivity=RssArticleActivity`（竖屏文章页）；返回首页后倾斜同样保持 `ROTATION_0` 竖屏首页；`wm user-rotation free`（设备仍横置）→ 立刻 `ROTATION_90` 切横屏三栏。
  - 倒置稳定：横屏下注入倒置 `(0,-9.776,0)` → 保持 `ROTATION_90` 不倒置；竖屏文章页注入同一姿态 → 保持 `ROTATION_0`、文章页正立（未出现 `ROTATION_180`）。
  - 平板 2560×1600@320 深色：横屏三栏 → 点开文章右栏 → 旋到竖屏 `ROTATION_90 / 1600x2560` → 重开 `RssArticleActivity` 竖屏文章页；`wm user-rotation lock 1` 锁竖屏后回正传感器 → 保持 `ROTATION_90 / 1600x2560` 竖屏文章页；`wm user-rotation free` → `ROTATION_0 / 2560x1600` 交接横屏全屏分页（`1 / 7`）；全程 `FATAL EXCEPTION` 0 条。
- 单测：Unit50 更新 v7.2/v7.2ac 清单断言（`user`、无 `fullSensor`）并新增 `testV72ae`（4 条：构建清单与 overlay 均为 `user`、`displayLandscapeNow()` 用 `getRealSize`、不按旧 `isLandscapeNow()` 丢弃 pending、`user` 语义注释），`pass=1335 fail=0`。
- 产物：三处 APK 同步 `rss_signed_v72ae.apk`（20,016,186 字节，sha1 `54ad1991d8e732b4e7733f101087647ad63823a1`，sha256 `5a080a643766affed14f2cbf478ff22d885bb663d1c6d2852fb9b1fe181c3f26`，aapt `3079 / 5.6.50`）；截图 `work/shots/v72ae/` 与仓库 `screenshots/v72ae/` 各 16 张一致；两份报告一致；版本仍 5.6.50，未升版本未提交未推送。

## 三十、v7.2af 竖屏文章页右上角图标顺序调换 / 横屏 AI 总结面板遵循总开关（2026-12-26）

- 用户反馈：
  1. 「把竖屏文章页面右上角小图标调换一下顺序」；
  2. 「另外 ai 总结开关好像没有适配横屏」。
- 实现：
  - 竖屏标题栏（`RssArticleActivity`）：先添加「更多」（`tb.b(..., 1)` 占最右贴边位），再添加「AI 翻译」（`tb.b(..., 2)`，TitleBar 右侧列表插到最右项左侧），顶部两图标由「更多 · 翻译」调换为「翻译 · 更多」。
  - 横屏总开关：`RssFragment` 新增 `landAiAllowed()`（读取 `RssPrefs.aiEnabled`，与竖屏 `build()` 的 `if (RssPrefs.aiEnabled(this))` 同门控）与 `syncLandAiEnabled()`：`onResume` 调用以同步从设置返回后的开关变化；`setLandAiArticle` 按 `landArticle != null && aiOn` 决定面板显隐，关闭时同时停请求、隐藏阴影与页面磨砂并移除文章底部内边距；`refreshLandAi` / `onLandAiToggleClick` / `expandLandAi` / `requestLandAiSummary` 增加关闭守卫；`applyLandAiArticlePad`、`applyLandArticleChrome` 同步按开关门控。
- 验证（rss35 API 35）：
  - 竖屏 1080×2400@420：《宋代瓷器的颜色》顶部图标左侧为 AI 翻译、右侧为更多（uiautomator `更多` bounds x=971..1065 贴右缘）；点更多弹出文章菜单（分享 / 复制链接 / 标记未读 / 查看主页等）正常。
  - 横屏 2400×1080@420：文章全屏分页与退出全屏三栏均显示 AI 总结面板并可展开生成；在横屏侧栏进入设置 → 展开「AI 总结」→ 关闭「在文章页显示 AI 总结卡片」→ 返回：三栏面板消失、文章满高、无残留阴影与底部留白；重新开启后折叠面板恢复且可再次展开。全屏模式下关闭开关同样不显示面板，页码指示 `1 / 23` 在整屏居中。
  - 平板 2560×1600@320 深色：三栏打开文章 AI 面板正常；设置中关闭总开关返回后面板消失、文章满高；`FATAL EXCEPTION` 0 条。
  - 单测：Unit50 新增 `testV72af`（3 条：图标顺序、总开关门控、onResume 同步与请求/内边距/收缩守卫），`pass=1338 fail=0`。
- 截图：`work/shots/v72af/` 与 `smartisan-reader-rss/screenshots/v72af/` 各 12 张（手机亮色 9 张、平板深色 3 张），清单一致。

## 三十一、v7.2ag 竖屏 AI 总结卡片补全左右两侧阴影 / 2D 连续投影（2026-12-26）

- 用户反馈：「ai总结在竖屏的阴影表现不对，两边没阴影」。
- 根因：竖屏 `RssArticleActivity` 的 `PanelShadow` 仍是 v7.1 时代的 34dp 横带（`dp(20) + dp(14)`，只位于卡片顶边上下），剪影虽内缩 20dp 让上方 blur 落入左右边距，但卡片顶边以下沿高度的两侧完全没有阴影层，视觉上只有「顶上一道影」，浮起卡片的两侧发虚。
- 实现：
  - 竖屏阴影改为与横屏 `LandSheetShadow`（v7.2y）同构的单一 2D 圆角矩形投影：`PanelShadow(float density, float radius, float topZone, float leftZone, float rightZone, int color)`，剪影 `RectF(leftZone, topZone, Math.max(leftZone, w - rightZone), h + radius)` 绘于带留白的 1/4 位图再 `RssFrost.blur`（7dp 等效 sigma），`holeRect` 仍按卡片圆角轮廓裁空，只绘制玻璃外的半影。
  - 阴影 View 顶部 / 左右各外扩 `shadowPad = dp(24)`（`lpSh.leftMargin/rightMargin = panelInset - shadowPad`），高度随卡片 `(bottom - top) + aiShadowPad` 在 `onLayoutChange` 中同步，覆盖卡片整个高度；日 / 夜色值保持 `0x2c000000 / 0x52000000` 不变。
  - 新增 `syncAiShadow()` 将 `aiCard.getTranslationY()` 同步到阴影，在拖动跟随、回弹动画每帧、展开 / 收起与切文章复位处调用，保证阴影与卡片始终贴合不脱节。
- 验证（rss35 API 35）：
  - 手机 1080×2400@420 亮色：《宋代瓷器的颜色》折叠与展开状态卡片左右 20dp 边距均出现由卡边向外渐隐的柔和阴影（横向采样：屏幕边 255 → 卡边 239），展开后阴影沿整高两侧连续；标题栏下拉收起后阴影随卡片回落正常。
  - 手机深色：折叠 / 展开两侧阴影正常（屏幕边 27 → 卡边 24），横屏旋转再转回竖屏后阴影随重建卡片恢复；`FATAL EXCEPTION` 0 条。
  - 平板 2560×1600@320 深色：三栏 + 横屏文章（走 `LandSheetShadow`）显示不受影响；1600×2560 竖屏文章页卡片两侧阴影正常。
  - 单测：Unit50 新增 `testV72ag`（4 条：阴影 View 外扩、三段 zone 与 7dp blur、`syncAiShadow` 跟随高度与拖动、复位路径），并更新 v7.1h / v7.1j / v7.1l / v7.2ac 旧断言，`pass=1342 fail=0`。
- 截图：`work/shots/v72ag/` 与 `smartisan-reader-rss/screenshots/v72ag/` 各 8 张（手机亮色 3、手机深色 3、平板深色 2），清单一致。
- 产物：三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72ag.apk` = 顶层 `锤子阅读-RSS版.apk`，20,016,186 字节，sha1 `eb213e88078c146c5792d81812779520852c04a5`，sha256 `ef50d728349dc207a943c5bdfc770707b88a82436d4613a24a236e69b88cbc21`，aapt 仍 `5.6.52 / 3081`）；按默认约定未升版本号、未提交、未推送。

## 三十二、v7.2ah 收起态 AI 总结面板压低露出高度 / 展开按内容自适应（2026-12-26）

- 用户反馈：「总结面板露出的部分可以调低一点」「尤其是竖屏的时候」「文字不要有任何裁切，界面要协调」「我说的是收起的时候」「展开的时候按内容长度自适应」。
- 实现：
  - 竖屏收起态露出高度 60dp → 48dp：`AI_BAR_PAD_V = 8`、`AI_BAR_HEADER = 32`（原 12 + 36 + 12），卡片底部仍承接导航 insets；收起栏操作文字 `aiToggle` 纵向 padding 6 → 4dp，32dp 头部内上下各留 ~7px 余量，字体不做任何裁剪。
  - 展开态保持原 12dp 垂直内边距（`AI_EXP_PAD_V = 12`）：`animateAiBody` 在展开 / 收起动画中把卡片上下 padding 与正文高度、顶部间距一起从 8dp 平滑过渡到 12dp（中途反向从当前值续接）；`finishAiAnim` 落定对应状态，`resetAiForArticle` 复位收起态，`applyBottomInset` 保留当前 padding 只刷新底部 inset。
  - 展开高度继续按内容长度自适应（不设固定高度）：正文 `WRAP_CONTENT`，动画目标高度由 `measureWrapHeight(body, bodyWidth())` 实测；短摘要只占一行高度，长摘要向上生长；横屏仍以 55% 屏高为上限在面板内滚动。
  - 文章底部留白随收起栏收敛：`updateAiPad` 由 `60 + insetDp + 12` 改为 `AI_BAR_DP(48) + insetDp + 12`，初始占位 `96px → 84px`；末屏仍可滚到收起栏之上。
  - 横屏收起条 45dp → 39dp（`LAND_AI_BAR_PAD_V = 5`、`LAND_AI_BAR_HEADER = 30`、`LAND_AI_BAR_PAD_B = 4`，底部 inset 上限 10 → 8dp），`landAiToggle` 纵向 padding 6 → 4dp，`applyLandAiArticlePad` 改为 `LAND_AI_BAR_DP(39) + insetDp + 12`，`capLandAiScroll` 头部回落值 44 → 30dp。
- 验证（rss35 API 35）：
  - 竖屏手机 1080×2400@420 亮色：收起态卡片顶 y≈2211（48dp 条），「AI 总结」y2245–2303、「已生成 · 点击展开」y2239–2309（高 70px，位于 84px 头部内上下各 7px，无裁切）；展开后恢复 12dp 内边距，7 行摘要完整显示，末行在导航条之上；深色折叠 / 展开一致。
  - 展开自适应：短摘要（1 行）面板顶 y≈2082（高约 121dp）；默认 7 行 y≈1674（约 277dp）；长摘要 15 行向上生长至 y≈1334（约 406dp），末行「…几项更新与后续追踪线索。」完整显示无截断，短 / 长三档高度随内容变化。
  - 横屏手机 2400×1080 深色全屏：39dp 收起条文字完整，展开 7 行完整；平板 2560×1600@320 深色三栏：文章页收起 / 展开正常，末行完整；`FATAL EXCEPTION` 0。
  - 单测：Unit50 新增 `testV72ah`（4 条：竖屏 48dp 收起、横向 padding 过渡、展开 12dp、自适应高度），并同步旧断言，`pass=1345 fail=0`。
- 截图：`work/shots/v72ah/` 与 `smartisan-reader-rss/screenshots/v72ah/` 各 10 张（手机亮色收起 / 展开 / 短摘要 / 长摘要 4、手机深色竖屏收起 / 展开与横屏收起 / 展开 4、平板深色三栏文章收起 / 展开 2）。
- 产物：三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72ah.apk` = 顶层 `锤子阅读-RSS版.apk`，20,016,186 字节，sha1 `18467ec056a646f0837b8ea59144c997a70b07a9`，sha256 `28779b3d4af3bf5b9f18e70125200a75195aebd38ebff6fcd47912ad5a1f1cb2`，aapt 仍 `5.6.53 / 3082`，签名证书 SHA-1 `2c957481…` 不变）；按默认约定未升版本号、未提交、未推送。

## 三十三、v7.2ai AI 总结面板展开 / 收起动画流畅度优化（2026-12-26）

- 用户反馈：「展开收起不是很流畅，能不能再优化一下」。
- 根因（逐帧成本）：① 卡片每帧 `setLayoutParams` 改阴影 View 高度，在 `onLayoutChange` 里触发二次 relayout，并让 `PanelShadow` 按新高度重建 1/4 位图 + 重跑 3 遍高斯模糊（约 5 万像素/帧，UI 线程）；② `animateAiBody` 每帧 `aiCard.setPadding` 改垂直内边距，叠加一次 requestLayout；③ `FrostBg.draw` 每帧重建 3 个 `LinearGradient`（veil / sheen / rim）。
- 优化：
  - 阴影改为固定 bounds 的整页 View + 几何驱动 `PanelShadow`：剪影位图按窗口尺寸只构建一次（1/4 位图、7dp 等效模糊），`setCardGeometry(top, height)` 仅滑动缓存位图并裁切卡片圆角孔；每帧通过 `host.invalidate(dirty)` 只失效阴影移动带（旧 / 新卡片上下沿并集），不再 relayout、不再重模糊；卡片 `OnLayoutChangeListener` 仅调用 `syncAiShadow()` + `updateAiPad(false)`。
  - 卡片垂直内边距两种状态统一为收起态 8dp（`AI_BAR_PAD_V`）；展开态的额外 4dp 空气（总 12dp = `AI_EXP_PAD_V`）改由正文容器上下 margin 承担（`topMargin = AI_EXP_PAD_V`、`bottomMargin = AI_EXP_PAD_V - AI_BAR_PAD_V`），与高度同一条动画曲线逐帧插值；`animateAiBody` 不再 `aiCard.setPadding`，`finishAiAnim` / `resetAiForArticle` / `applyBottomInset` 同步。
  - `FrostBg` 的 veil / sheen / rim 改为单位高度（y 0..1）渐变在构造时各建一次，绘制时用复用的 `gradMatrix` 做 `setScale(1,h)+postTranslate(0,top)` 映射，逐帧零分配。
- 对照帧统计（rss35 API 35，软件 GPU，连续两次展开 / 收起）：旧版 50th 77ms / 90th 121ms / 95th 125ms / 99th 150ms、Slow UI 30；新版 50th 73ms / 90th 101ms / 95th 109ms / 99th 121ms、Slow UI 25（软件渲染器本身限制 janky 比例，真机收益来自去掉逐帧模糊 / 二次布局 / 渐变分配）。
- 视觉回归（rss35）：
  - 手机 1080×2400@420 亮色：收起态阴影顶带 255→234、左右沟槽 255→236 对称渐隐，展开态顶部与两侧连续；标题「AI 总结」/「收起·点击展开」与摘要末行无裁切（展开末行 y=2305）；拖拽回弹与拖拽收起后阴影均正常跟随。
  - 深色：收起 / 展开阴影 27→23；横屏旋转（`ROTATION_90`）与转回竖屏后状态与阴影恢复正常（竖屏沟槽仍 27→23）。
  - 平板 1600×2560@320 深色：收起 / 展开卡片阴影与圆角正常、摘要完整；横屏手机 2400×1080 三栏 / 全屏文章面板不受影响；`FATAL EXCEPTION` 0。
  - 单测：Unit50 更新 v7.1e / v7.1g / v7.1h / v7.1j / v7.1l / v7.2ac / v7.2ag / v7.2ah 旧断言并新增 `testV72ai`（4 条：布局监听不 relayout/重模糊、动画不 re-pad、位图按固定 bounds 缓存、渐变矩阵复用），`pass=1351 fail=0`。
- 截图：`work/shots/v72ai/` 与 `smartisan-reader-rss/screenshots/v72ai/` 各 10 张（手机亮色 4：收起 / 展开 / 拖拽回弹 / 拖拽收起；手机深色 4：收起 / 展开 / 横屏 / 转回竖屏；平板深色 2：收起 / 展开），清单一致。
- 产物：三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72ai.apk` = 顶层 `锤子阅读-RSS版.apk`，20,016,186 字节，sha1 `99dd8ded6d5c17fd735054c0efb12c3476ba2f9f`，sha256 `c62e4f5e1ff8baff831dfc44ba382c3558d4f9104d62e5498934b22b1cf88f5b`，aapt 仍 `5.6.53 / 3082`，签名证书 SHA-1 `2c957481…` 不变）；按默认约定未升版本号、未提交、未推送。

## 三十四、v7.2aj AI 总结生成完成后展开更优雅（2026-12-26）

- 用户反馈：「生成总结之后展开的过程能不能优雅一点，现在太突然了」。
- 根因：竖屏结果到达时 `onResult` 直接 `refreshAiCard()` 把正文从 2 行加载提示换成多行摘要，`aiBodyWrap` 为 `WRAP_CONTENT`，卡片在下一帧瞬间跳到最终高度（无动画）；`onAttempt` 重试文案变化、停止重试 / 错误态同样瞬跳。横屏虽有 v7.2ab 高度动画，但新文案不透明直接弹出、260ms 快启曲线偏急。
- 实现：
  - 竖屏新增独立内容动画 `aiContentAnim`（`settleAiExpandedContent` / `growAiContent` / `settleAiBodyRest` / `cancelAiContentAnim`）：结果 / 重试 / 停止 / 报错在展开态到达时，先探测新文案与实测高度并保留旧文案，旧加载文案在 100ms 内淡出（`SETTLE_OUT_MS`），随后换上新文案，把卡片高度从当前值按 320ms `easeSettle()`（`PathInterpolator(0.25f,0.1f,0.25f,1f)`，`SETTLE_IN_MS`）柔和长到实测高度（`measureWrapHeight`），新文案随进度淡入并上移 5dp 落位（`alpha = min(1, f*1.15)`、`translationY = lift*(1-f)`）；内容与高度不变时直接落位。
  - 动画与磨砂配合：增长前 `frostUseSnapshot(true)` 以新高度捕快照覆盖玻璃，结束回落 `WRAP_CONTENT` 并通知刷新；`aiContentAnim` 加入 onLayoutChange / frostLiveRunnable / frostUseLive / frostArmRunnable / onFrostReadyReported / frostRunnable 守卫，避免动画中途误切实时层；`animateAiBody` / `resetAiForArticle` / `onDestroy` 取消内容动画，点击展开 / 收起可随时无缝打断。
  - `requestAiSummary` 不再自行刷新卡片（文案切换统一交给展开态 settle 或点击展开时的 `refreshAiCard`）；`onAttempt` / `onResult` / 停止重试 / 错误重试分支在展开态走 `settleAiExpandedContent()`，收起态仍即时 `refreshAiCard()`。
  - 横屏 v7.2ab `settleLandAiExpandedContent`：新摘要改为随高度淡入（起始 alpha 0、`Math.min(1f, f*1.15)`），时长 260→300ms，高度曲线与玻璃 JS 同步改为 `PathInterpolator(0.25f,0.1f,0.25f,1f)` / `cubic-bezier(0.25,0.1,0.25,1)`。
- 验证（rss35 API 35，延迟 2s 的 mock）：
  - 手机 1080×2400@420 亮色抓帧：加载 → 过渡帧（半透明摘要、面板半高、标题已变「收起」）→ 完整展开，无单帧跳变，末行完整；深色同流程正常，无闪白 / 无残影。
  - 深色横屏 2400×1080 三栏：加载 → 过渡帧（摘要淡入、面板渐长）→ 展开，磨砂与阴影随高度连续；切回竖屏 / 收起正常。
  - 平板 1600×2560@320 深色竖屏：收起 / 加载 / 过渡 / 展开正常，摘要按平板宽度换行完整。
  - 中断：加载 → 停止服务连接失败自动重试 2 次后收缩为错误态（标签「点击重试」），无崩溃；`FATAL EXCEPTION` 0。
  - 单测 Unit50 更新 v7.1j / v7.2ab 断言并新增 `testV72aj` 5 条（双阶段淡出淡入与曲线、按实测高度落位、被打断 / 复位 / 销毁取消、requestAiSummary 不提前换文案、横屏淡入与新曲线），`pass=1356 fail=0`。
- 截图：`work/shots/v72aj/` 与 `smartisan-reader-rss/screenshots/v72aj/` 各 11 张（手机亮 4：收起 / 加载 / 过渡 / 展开；手机深色 3：加载 / 过渡 / 展开；手机深色横屏 2：过渡 / 展开；平板深色竖屏 2：收起 / 展开），清单一致。
- 产物：三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72aj.apk` = 顶层 `锤子阅读-RSS版.apk`，20,020,282 字节，sha1 `3d95db5f8fab4b3464dc2b240a07b0027e3ff766`，sha256 `a2b23085580c1b656c96d32999283d476c8ae244043b99d2da6b934fe3fe3237`，aapt 仍 `5.6.53 / 3082`，签名证书 SHA-1 `2c957481…` 不变）；按默认约定未升版本号、未提交、未推送。

## 三十五、v7.2ak 添加订阅弹窗新增精选中文 RSS 推荐与分类切换（2026-12-26）

- 用户诉求：添加订阅窗口加上优质中文 RSS 推荐，包含分类与 RSS 信息，清晰美观；窗口面积适当延展但不要撑太满；样式简洁；不要多余引导文案；横屏时窗口居中；推荐分类要有更好的切换方式。
- 新增 `RssRecommends.java`（纯数据 + `prettyUrl`，可单测）：5 个分类 18 个精选源，全部 https 且实网校验可抓取：
  - 科技数码：少数派 `sspai.com/feed`、爱范儿 `www.ifanr.com/feed`、IT之家 `www.ithome.com/rss`、数字尾巴 `www.dgtle.com/rss/dgtle.xml`、量子位 `www.qbitai.com/feed`
  - 商业深度：虎嗅 `www.huxiu.com/rss/0.xml`、钛媒体 `www.tmtpost.com/rss.xml`、界面新闻 `a.jiemian.com/index.php?m=article&a=rss`
  - 极客工具：奇客 Solidot `www.solidot.org/index.rss`、小众软件 `www.appinn.com/feed`、开源中国 `www.oschina.net/news/rss`
  - 编程技术：阮一峰的网络日志 `www.ruanyifeng.com/blog/atom.xml`、InfoQ 中文 `www.infoq.cn/feed`、掘金 `juejin.cn/rss`、博客园 `feed.cnblogs.com/blog/sitehome/rss`
  - 生活文化：机核 GCORES `www.gcores.com/rss`、什么值得买 `post.smzdm.com/feed`、月光博客 `www.williamlong.info/rss.xml`
- 添加订阅弹窗（`RssDialogs.showAddFeedDialog`）：
  - 链接模式默认在输入框下展示「精选推荐」：分类小标题（12.5sp 灰字加粗）→ 条目三行（15sp 标题 + 右侧无底色蓝色「＋」、12.5sp 简介、11.5sp 简化地址），行间细分割线、按压态；无彩色竖条、计数胶囊、「＋ 订阅」按钮与任何引导文案。
  - 分类切换（v7.2ak 迭代）：标题下新增一行可横向滑动的分类标签「全部 / 科技数码 / 商业深度 / 极客工具 / 编程技术 / 生活文化」（13.5sp，选中仅用 `accentText` 文字色 + 2dp 细下划线标示，未选 `meta` 灰字，按压 `pressBg(6)`，右侧渐隐提示可滑动，点选时自动将标签滚到中间）。默认「全部」按分组显示并保留分类小标题；点选某一分类后只显示该组条目且省略重复的分类小标题，列表回到顶部，弹窗高度随内容收缩/恢复（`fitResults` 沿用 240–360dp / 屏幕 36% 上限，手机竖屏约 297dp ≈ 4.5 行）。搜索模式隐藏整块推荐区（含标签行），切回「输入链接」时重开新弹窗恢复「全部」。
  - 矮屏适配：屏幕高度 < 480dp（如手机横屏 411dp）时隐藏「精选推荐」小标题并收紧标签内边距，由标签行直接充当区块标题，保证横屏下至少一条推荐与「确定 / 取消 / 搜索订阅源」按钮完整可见不被裁切。
  - 点击条目沿用搜索结果的两步订阅流程 `openSubscribeFromAddDialog` → `showSubscribeEditDialog`，预填名称 / RSS 地址 / 分类；从文件夹入口打开沿用该文件夹，否则默认归入推荐自带分类（实测订阅爱范儿自动落入「科技数码」并抓取 20 篇）。
  - 横屏居中：`RssDialog.showKeyboardOnDemand(activity, outer, true)` 走 `show(..., centerOnScreen=true)`，横屏左栏模式下窗口仍按面板宽度但相对于整屏水平居中（不再贴左边缘；实测 2400×1080 窗口 x 799–1601，中心 1200）。
  - 打开弹窗不再自动弹键盘（点输入框或切到「搜索订阅源」才弹起），避免键盘遮住推荐；「确定/取消/搜索订阅源」按钮保持可见。
  - 修复浮窗高度：Dialog 窗口首次 WRAP_CONTENT 定高后不再随内容长高，列表以扩展高度初始化、`fitResults` 增加 `shrinkDefer` 防止布局未落定时的旧高度误压缩，并把 `recHead`（标题 + 标签行）高度计入占位；从搜索切回链接模式重开新弹窗；取消订阅编辑后弹窗保持当前分类与滚动位置。
- 实测（rss35 API 35）：
  - 手机 1080×2400@420 亮色：打开为「全部」（标题 + 6 个标签首屏见 5 个 + 4.5 行列表 + 底边渐隐）→ 点「科技数码」仅显示 5 个源且无重复小标题 → 标签左滑见「生活文化」并点选（3 个源，弹窗高度收缩，按钮随之上移）→ 滑回「全部」几何恢复一致；点「机核 GCORES」打开订阅编辑（名称 机核 GCORES / `https://www.gcores.com/rss` / 分类 生活文化）→ 取消返回；切「搜索订阅源」推荐区与标签隐藏 → 搜索 `sspai` 得 4 条结果 → 点「输入链接」重开弹窗回到「全部」顶部。
  - 手机深色：打开「全部」与切「商业深度」（3 个源，弹窗收缩）层次清晰、下划线与文字对比正常。
  - 手机横屏 2400×1080 亮色：弹窗全屏居中，紧凑布局无标题行、标签 + 一条推荐 + 渐隐下一行可见，按钮完整；点「商业深度」正常筛选。
  - 平板 1600×2560@320 竖屏：亮色「全部」6 个标签一行完整显示；深色「全部」与「编程技术」（4 个源，弹窗收缩）正常。
  - `FATAL EXCEPTION` 0；Unit50 更新 v5.6.41 旧断言并新增 `testV72ak` 10 条断言（数据、样式、共用编辑流程、模式切换、高度、居中、分类切换、矮屏适配），`pass=1369 fail=0`。
- 截图 12 张：`work/shots/v72ak/` 与 `smartisan-reader-rss/screenshots/v72ak/`（`phone_light_01_portrait_all` / `02_portrait_topic` / `03_portrait_topic_last` / `04_subscribe_editor` / `05_search_mode` / `06_search_results` / `phone_dark_07_portrait_all` / `08_portrait_topic` / `tablet_dark_09_portrait_all` / `10_portrait_topic` / `phone_light_11_landscape_all` / `12_landscape_topic`），清单一致。
- 源码同步：`rss_src/com/smartisan/reader/rss/` 下的 `RssRecommends.java`（新增）、`RssDialogs.java`、`RssDialog.java`、`RssColors.java` 已同步仓库。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72ak.apk` = 顶层 `锤子阅读-RSS版.apk`，20,024,378 字节，sha1 `3c46bd110c166244f4b17090d92883cbafaa7a54`，sha256 `31a008257d8ee426c445bc27267060aab123a27719b372293d09ede390d3e208`，aapt 仍 `5.6.53 / 3082`，签名证书 SHA-1 `2c957481…` 不变）；按默认约定未升版本号、未提交、未推送。

## 三十六、v7.2al 精选推荐源内容排版定向优化（2026-12-27）

- 用户诉求：「这批订阅推荐得源内容都需要针对性优化一下排版」。针对 v7.2ak 推荐的 5 类 18 个中文源逐站排查正文 / 列表摘要 / 封面 / 抓取问题，全部做站点级清理与抓取修复（默认不升版本、不提交、不推送）。
- 新增 `RssSites.java`（站点规则中心：`hostKey` 归一主机名；`cleanTitle` / `cleanSummary` / `cleanCover` / `forceFullFetch` / `clean` 均按 host 定向处理，未知站点原样不动）：
  - 少数派（sspai）：删「利益相关声明」等营销 / 返利短段。
  - 爱范儿（ifanr）：列表摘要去掉尾部「#欢迎关注爱范儿官方微信公众号…」导流文案。
  - IT之家（ithome）：删 `/img/share/`、`img.ithome.com/img/share` 分享二维码图及空 figure。
  - 数字尾巴（dgtle）：正文图 `http→https`、`imageView2/2/w/600` 升 `w/1200` 提升清晰度。
  - 量子位（qbitai）：删 `.wx_img / .article_info`、与标题重复的 h1/h2、「量子位 | 公众号QbitAI」及「xx 发自 xx」byline、版权行。
  - 虎嗅（huxiu）：列表摘要去掉「本文来自微信公众号：…」及「作者 / 编辑 / 原文标题」元信息。
  - 钛媒体（tmtpost）：删正文及封面 `images.tmtpost.com/.../tkrss/*` 的「扫码下载 App」推广图（`cleanCover` 同步过滤旧缓存）；首段去掉「（本文作者为…，钛媒体经授权发布）」授权署名前缀，纯授权行整段删。
  - 界面新闻（jiemian）：删 `.article-img / .article-tips / .download / .msg / .word-news-main / .report / .original-tag` 与 logo / 通用推广图（`new-slogan`、`res.jiemian.com/assets`、`159350104126796300`）及 `.article-main` 内 hero；`RssFetcher.repairUrl` 修复 feed 里 `https:https://img...` 重复协议与 `www.jiemian.com/article/https://img...` 页面前缀（旧缓存封面也修复）；`cleanCover` 不再把三张默认「界面快报」品牌卡（`166989213487138900` / `164664253426029700` / `164664251748738900`）当封面。
  - 奇客 Solidot（solidot）：删站介 / 常见问题 / 版权导流短块、`xxx (n) 发表于 2024年…` 元信息行、「这里」「回复」交互残余及首尾空段。
  - 小众软件（appinn）：删提示注入短段（prompt junk）与「点击链接阅读原文」链接及空父块。
  - 开源中国（oschina）：新增 `RssOschina.java` 适配 SPA：news 走 `apiv1.oschina.net/oschinapi/new/detail?id=`，doc / thinkTank 走 `/api/thinkTank/detail?id=`；优先 `result.detail`，doc 以 `description` 分行渲染并补「来源：<a>」行。
  - 阮一峰（ruanyifeng）：删正文尾部「往年回顾」连续页脚行（≥2 行才删，避免误伤正文）与「文档信息 / 版权声明」块。
  - 博客园（cnblogs）：`cleanTitle` 去 ` - 作者` / ` - 博客园` 尾缀（RSS + Atom）；正文去 `【摘要】` 前缀、与标题相同的 h1/h2、位于 `.blogpost-body` / blockquote 前的摘要块。
  - 月光博客（williamlong）：删「顶一下 … 踩一下」投票块。
  - 什么值得买（smzdm）：`forceFullFetch` 强制全文抓取（不受 240 字摘要阈值限制）；正文删 `.referer-link` 来源角标（如重复「知乎」）；文章页抓取改 `RssFetcher.fetchPage`（桌面 Chrome UA `DESKTOP_UA` + 标准 HTML Accept），绕过源站对移动 UA 返回的 209 字节 WAF probe 空壳，实测取到 141,326 字节正文页并抽取约 2,142 字全文（feed 摘要仅 290 字）；抽取不到时仍回退原摘要。
  - InfoQ 中文 / 掘金 / 机核：通用排版已正常，纳入回归；不追加站点规则。
- 其他接线：`RssParser` 两处 RSS / Atom 解析均调用 `RssSites.cleanTitle` / `cleanSummary` / `cleanCover`，`abs()` 先 `repairUrl`；`RssFetcher` 新增 `repairUrl`（`resolve` 复用）与 `fetchPage`（`fetchInternal` 增加 UA 参数，默认仍为原 `UA`）；`RssLayout.apply` 封面先 `repairUrl` 再 `cleanCover`，`cleanup` 在 `normalizeImages` 之后、`markRoles` 之前调用 `RssSites.clean`；`RssStore.readItem` 读取旧缓存时也做 `cleanCover`，列表缩略图不再出现推广图。
- 验证：Unit50 **pass=1436 fail=0**（`testV72al` 覆盖站点规则、标题 / 摘要清洗、oschina API、repairUrl、fetchPage 本地回显 UA/Accept、封面过滤、源码接线等 60 余条断言）；离线解析 18 源 199 条 `junkHits=0`（仅 1 条 cnblogs 无作者字段的标题保留原样）；模拟器 rss35（API 35）平板 1600×2560@320：列表亮 / 深摘要干净、推广缩略图消失；逐源文章截图正常；什么值得买显示完整全文；钛媒体无 tkrss 推广图与推广封面；界面新闻图片正常且无 logo / 默认快报封面；深色什么值得买 / 界面；横屏三栏与文章正常；`FATAL EXCEPTION` 0。
- 截图 24 张：`work/shots/v72al/` 与 `smartisan-reader-rss/screenshots/v72al/`（`01_list_portrait_light` / `02_list_portrait_dark` / `03_list_landscape` / `04_article_landscape_shaoshu` / `05_shaoshu` … `22_williamlong` / `23_smzdm_dark` / `24_jiemian_dark`），清单一致。
- 源码同步：`rss_src` 新增 `RssSites.java`、`RssOschina.java`，修改 `RssFetcher.java`、`RssParser.java`、`RssLayout.java`、`RssService.java`、`RssStore.java`，已同步仓库工作区。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72al.apk` = 顶层 `锤子阅读-RSS版.apk`，20,028,474 字节，sha1 `7c97b21d3eb37516389687f4be0cac9445909cc5`，sha256 `2cc93f3a8366b213f1ece654824353169802de7d0786cd1120656abe4bd11dd6`，aapt 仍 `5.6.53 / 3082`，签名证书 SHA-1 `2c957481…` 不变）；按默认约定未升版本号、未提交、未推送。

## 三十七、v7.2am 界面新闻图文去重与排版细化（2026-12-27）

- 用户反馈：「界面新闻图文排版得再优化一下，图片有重复，排版也不够好」。
- 根因：
  - 同一张图在界面页面中出现多次：feed 封面 `_a580x330`、页面头图 `_a640x364`、正文内联图 `_a320xH`（或第二个 `.article-img` 再次放同一张带图注的图）；`RssLayout.sameImageUrl` 未识别 `_aNNNxNNN` 变体后缀，导致封面与正文重复。
  - 旧 `cleanJiemian` 把全部 `.article-img` 整块删掉，误删了带图注的内联 `.article-img`（如「电影《头脑特工队》截图（图源：豆瓣）」）。
  - 界面 RSS `author` 为 `jianli@jiemian.com(界面快报)`（月光博客为 `williamlong.info@gmail.com (williamlong)`），列表 / 正文直接显示邮箱；`RssParser` 与 `RssStore` 未做显示名清洗。
  - 导语在 `<div class="article-detail"><div class="summery">…</div></div>`（站点把 summary 拼成 summery），未命中 `SUBTITLE_TOKENS`，以普通正文显示；顶部署名块 `<blockquote><p>文 | 作者</p><p>编辑 | 某</p></blockquote>` / `218期主持人 丁欣雨` 被当引用块加左侧竖线；`.content-container / .article-main` 结构包裹使 header 角色不在顶层。
- 实现：
  - `RssSites.cleanCover`（jiemian）：过滤三张默认「界面快报」品牌卡；将真实封面 `a580x330` 升级为高分辨率 `a640x364`。
  - `RssSites.cleanAuthor`（通用）：识别 `邮箱(显示名)` 形式并只保留显示名；接入 `RssParser` RSS / Atom 两路、`RssLayout.apply` 与 `RssStore.readItem`（旧缓存列表也生效）。
  - `RssSites.clean` 增加带 `coverUrl` 的重载；`cleanJiemian` 重写：清理 `.article-tips/.download/.msg/.word-news-main/.report/.original-tag/.article-source/.j_ads/.jm_ad_detail/.line`；含 `h1` 的 `.article-img` 视为头图删除，其余 `.article-img` 转成 `<figure>` + `<figcaption>`；按资产 ID（去掉 `_aNNNxNNN` 后缀）去重：与封面同资产的正文图删除（带图注的 figure 例外，交给 `RssLayout` 作为 `rss-cover` 保留图注），正文同资产只留一张；清除 logo / `img-top` 等推广图；`.summery` → 顶层 `p.lede`（由 `markRoles` 标为 `rss-subtitle`）并拆掉 `.article-detail` 外壳；顶部署名 blockquote 扁平化，首条非编辑类元信息标为 `rss-byline`（支持 `文 | …`、`218期主持人 …` 等），编辑/责编/摄影等行由通用规则删除；最后拆掉 `.article-main / .content-container` 包裹层，让 subtitle / byline / cover 处于顶层。
  - `RssLayout`：`RssSites.clean(body, baseUrl, title, author, coverUrl)` 传入封面用于去重；`apply` 中先 `cleanAuthor`。
- 验证：
  - Unit50 **pass=1447 fail=0**；`testV72al` 新增 / 更新：邮箱作者清洗（界面 / 月光 / 普通名 / null）、封面 580→640、无封面时同资产去重、带图注封面 figure 保留图注且全页仅 1 张、非封面带图注 `.article-img` 保留为 figure+figcaption、`summery` 导语、署名 blockquote 扁平化与 `rss-byline`、layout/parser/store 接线。
  - 离线真实页面（15491751 / 15491809 / 15486159）：仅保留 1 张封面（640x364）与各不相同的正文配图（时评 4 图 = 封面 + 3 张独立内联图），图注完整。
  - 模拟器 rss35（API 35，1600×2560@320 平板竖屏，刷新全部 18 源）实测：列表署名显示「零售氪星球 / 丁欣雨 / 界面快报」；MUJI 深度稿（15492233）：标题 / 作者 / 导语 / 单张封面 / 正文标题层级清晰；聊天室（15486159）：导语 + 封面 + 居中图注「电影《头脑特工队》截图（图源：豆瓣）」+ 正文，`218期主持人 丁欣雨` 不再出现引用竖线，正文内联图与图注正常；快报（黎巴嫩真主党…）：无默认品牌封面、作者「界面快报」；深色模式版面正常；`FATAL EXCEPTION` 0。
- 截图 6 张：`work/shots/v72am/` 与 `smartisan-reader-rss/screenshots/v72am/`（`01_list_author_clean` / `02_muji_feature_top` / `03_chat_feature_cover_caption` / `04_chat_inline_images` / `05_chat_dark` / `06_newsflash`），清单一致。
- 源码同步：`RssSites.java`、`RssParser.java`、`RssLayout.java`、`RssStore.java` 已同步仓库工作区。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72am.apk` = 顶层 `锤子阅读-RSS版.apk`，20,032,570 字节，sha1 `f22ce5d80741c11521acf60024fe74ca6e41bbc8`，sha256 `7a2d8986837fd49e9420bf7d3f76e1b9dc384ef0532af72b882b378ee3917652`，aapt 仍 `5.6.53 / 3082`，签名证书 SHA-1 `2c957481…` 不变）；按默认约定未升版本号、未提交、未推送。

## 三十八、v7.2an 添加订阅窗口返回后缩小修复（2026-12-27）

- 用户反馈：「添加订阅窗口，在点击某个订阅源再返回，有可能会让窗口缩小，修复一下」。
- 根因：
  - 添加订阅窗口是 WRAP_CONTENT 浮动 Dialog。`fitResults` 原来用窗口自身高度 `outer.getHeight()` 计算缺口并压缩推荐列表 `lpScroll.height`；点击推荐源 / 搜索结果弹出「订阅编辑」并拉起软键盘时，背后的添加订阅窗口被压到键盘上方（横屏平板 1169→636px、竖屏手机 1621→1376px），`outer` 布局变化触发 `fitResults` 把列表按临时高度压到最小 80dp，返回后窗口内容沿用缩小后的高度，WRAP_CONTENT 窗口复测后停在矮高度（旧构建实测可由 1169px 缩到 753px）且不会自行长回。
  - 输入框唤起键盘后快速收起也存在同一竞态（旧构建复现 1169→753px，8 组时序中 0.1s / 0.2s 两组出现缩小或误关闭）。
- 修复（`RssDialogs.showAddFeedDialog` / `openSubscribeFromAddDialog`）：
  - `fitResults` 在订阅编辑窗打开期间（`picking[0]`）与返回后的 320ms 稳定期（`settle[0]`）直接返回，不把编辑窗键盘造成的临时高度记为列表高度。
  - 高度缺口改为对可见显示区域 `visH`（`getWindowVisibleDisplayFrame`，键盘上方真实可用高度）计算，不再对会随内容一起缩小的 `outer.getHeight()` 计算，打破「列表缩小 → 窗口缩小 → 缺口更大」的自锁反馈；保留最小 80dp 列表高度与按钮行完整可见。
  - 新增 `restoreAfterEditor`：编辑窗取消 / 返回 / 提交失败释放 `picking` 时重置 `lastVisH` / `lastWantH` / `shrinkDefer`，把 `lpScroll.height` 恢复为 `min(maxResultH, 自然高度)`，重设弹窗窗口高度为 WRAP_CONTENT 强制窗口重新包裹内容，并延迟 320ms 再跑一次 `fitResults`；推荐源行与搜索结果行两处入口均已接入 `openSubscribeFromAddDialog(..., restoreAfterEditor)`。
  - API 20+ 给 `outer` 增加 `OnApplyWindowInsetsListener`，键盘 / insets 变化后重新 `fitResults`，键盘收起后列表能恢复完整高度。
- 验证：
  - Unit50 **pass=1450 fail=0**：新增 `testV72an`（守卫顺序、可见区域缺口、恢复逻辑与窗口重包裹、两处入口、几何断言），原有 v5.6.41 断言同步更新为 `visH`。
  - 模拟器 rss35（API 35）实测：平板 1600×2560@320 横屏反复 8 组时序（0.15–2.0s）点击推荐源返回，窗口 frame 始终 `[480,207][2080,1376]`（1169px）且列表 / 按钮位置与打开时一致；竖屏返回（cancel / 快速 back-back）frame `[0,615][1600,1928]`（1313px）与打开时一致；手机横屏 2340×1080@420 单击返回 frame `[630,63][1710,1017]`（954px）与打开时一致；旧构建可复现的「点输入框后 0.1–0.2s 快速返回」竞态修复后 8 组时序全部保持 1169px；分类切换（生活文化 3 源卡片缩小、切回全部恢复 1222px 卡片高）正常；搜索 / 链接模式切换正常；`FATAL EXCEPTION` 0。
- 截图 6 张：`work/shots/v72an/` 与 `smartisan-reader-rss/screenshots/v72an/`（`01_add_dialog_landscape` / `02_editor_landscape` / `03_after_return_landscape` / `04_add_dialog_portrait` / `05_editor_portrait` / `06_after_return_portrait`），清单一致。
- 源码同步：`RssDialogs.java` 已同步仓库工作区。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72an.apk` = 顶层 `锤子阅读-RSS版.apk`，20,032,570 字节，sha1 `96bd1f1f5770be4e3c6d9fa7128773ca5cf9b9ec`，sha256 `ce7c7360f189d585a72686b82fef664b43d75fed9bafefba35c5ba42f6c33cda`，aapt 仍 `5.6.53 / 3082`）；按默认约定未升版本号、未提交、未推送。

## 三十九、v7.2ao 长按订阅源改为弹出管理菜单（2026-12-27）

- 用户反馈：「订阅管理页面，把长按订阅源删除改成长按订阅源弹出管理菜单」。
- 修改（`RssManageActivity.onItemLongClick`）：`TYPE_FEED` 长按由 `RssDialogs.confirmDeleteFeed` 改为 `RssDialogs.showFeedMenu(..., new Runnable(){ load(); })`，与点击订阅行 / 点右侧「⋯」一致，弹出管理菜单（查看主页 / 编辑订阅 / 删除订阅 / 复制订阅地址 / 打开网站）；删除仍走菜单内「删除订阅」→ 二次确认。文件夹长按仍弹文件夹菜单；类注释同步更新。
- 验证：Unit50 **pass=1456 fail=0**（新增 `testV72ao` 3 条：长按分支顺序与调用 showFeedMenu、管理页不再直接引用 confirmDeleteFeed、文件夹长按与菜单 5 项 / 删除确认保留；原 v5.6.45 「showFeedMenu 出现 2 次」断言更新为 3 次）。
- 模拟器 rss35（API 35，1600×2560@320）实测：横屏订阅管理展开「科技数码」长按「少数派」弹出管理菜单（标题「少数派」，5 项，删除订阅为警示红）；点「删除订阅」弹出「确定删除『少数派』及其文章吗？」二次确认，取消后订阅仍在；再长按选择「编辑订阅」正常打开编辑窗（名称 / 地址 / 分类预填）；竖屏重复长按与删除确认同样正常；`FATAL EXCEPTION` 0。
- 截图 5 张：`work/shots/v72ao/` 与 `smartisan-reader-rss/screenshots/v72ao/`（`01_manage_landscape` / `02_longpress_menu_landscape` / `03_delete_confirm_landscape` / `04_longpress_menu_portrait` / `05_delete_confirm_portrait`），清单一致。
- 源码同步：`RssManageActivity.java` 已同步仓库工作区。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72ao.apk` = 顶层 `锤子阅读-RSS版.apk`，20,032,570 字节，sha1 `4afc2358b6e1c2f3c95b1c6315704355ee6db380`，sha256 `f8448a823cfa589d56d677af2841a731de897013652502d61ffd92f79ecf6169`，aapt 仍 `5.6.53 / 3082`）；按默认约定未升版本号、未提交、未推送。

## 四十、v7.2ap 推荐列表长按查看主页预览（2026-12-27）

- 用户反馈：「订阅推荐列表，给推荐的源也加上查看主页」，并补充「不要加外显按钮，长按弹出菜单就行」。
- 实现：
  - `RssDialogs.showAddFeedDialog`：推荐行保持原样（名称 / 简介 / 地址 / 「＋」，无任何外显按钮）；`recRow.setOnLongClickListener` 弹出 `RssDialog.showMenu(activity, f.title, new String[]{"查看主页", "订阅"}, -1, ...)`——「查看主页」调用 `RssFeedDialog.showPreview(activity, f.title, f.url, f.category, null)`，「订阅」复用 `openSubscribeFromAddDialog`（打开预填编辑窗并保活/恢复高度）；单击行仍直接打开订阅编辑。搜索结果行不改。
  - `RssService.previewFeed(input)`：新增只读 `PreviewResult`（feedUrl / title / siteUrl / items），复用 `resolveFeed` 做抓取、发现与解析，但不查重、不写数据库。
  - `RssFeedDialog` 预览模式：`showPreview(title, feedUrl, category, onDismiss)`（`feedId=0, preview=true`）；`loadPreview / applyPreview / refreshPreview` 在内存里拉取并填充列表（条目 `id=0 / feedId=0`，不读写已读状态）；头部显示「分类 · 预览 · N 篇文章」；隐藏「标为已读」，保留「刷新」（重新抓取）；不翻页；点文章直接打开文章页（不带 feed 作用域，横屏沿用全屏阅读）；预览期间忽略 Bus 的 feeds/articles 变更事件；失败显示「预览加载失败」+ 重试；面板模式沿用 v7.2c 面板内弹窗宽度。
  - `RssAdapter.setPreviewMode`：预览列表隐藏未读圆点、标题保持未读高亮，不显示任何阅读进度。
- 验证：Unit50 **pass=1465 fail=0**（新增 `testV72ap`：长按菜单与无外显按钮 / 单击仍订阅 / 搜索行未改 / 预览源码与标题文案 / 点击不写 DB / adapter 样式 / `previewFeed` 不碰 RssStore；本地 HTTP 回显真实解析标题与 2 篇文章；原 v7.2an `restorePasses` 断言 2→3）。
- 模拟器 rss35（API 35，1600×2560@320）实测：竖屏与横屏（覆盖面板模式）长按「少数派」弹出菜单（标题 + 查看主页 / 订阅），选「查看主页」弹出预览页（封面色调 +「科技数码 · 预览 · 10 篇文章」+ 刷新 + 10 篇列表）；点文章正常打开（竖屏文章页、横屏全屏阅读），返回回到预览；刷新后保持 10 篇；关闭预览回到添加订阅列表（无外显按钮、高度不变）；长按选「订阅」打开预填编辑窗，取消后列表与高度正常；`FATAL EXCEPTION` 0。
- 截图 6 张：`work/shots/v72ap/` 与 `smartisan-reader-rss/screenshots/v72ap/`（`01_recommend_portrait` / `02_longpress_menu_portrait` / `03_preview_portrait` / `04_recommend_landscape` / `05_longpress_menu_landscape` / `06_preview_landscape`），清单一致。
- 源码同步：`RssDialogs.java`、`RssFeedDialog.java`、`RssService.java`、`RssAdapter.java` 已同步仓库工作区。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72ap.apk` = 顶层 `锤子阅读-RSS版.apk`，20,032,570 字节，sha1 `416cda7e58d2a9b0dcc899ee667e8881b848e9b9`，sha256 `ea3372b017fc430ff923d3ca773930bd477514bf30093fefcbd28fbce8aadecc`，aapt 仍 `5.6.53 / 3082`，签名证书 SHA-1 `2c957481…` 不变）；按默认约定未升版本号、未提交、未推送。

## 四十一、v7.2aq 横屏弹窗统一居中（2026-12-27）

- 用户反馈：「优化一下横屏弹窗的位置，应该统一位于界面中间」。
- 问题定位：`RssDialog.show` 在横屏左侧面板（订阅管理 / 设置 / 媒体主页）内仍按 v7.2b 用 `lp.x = -(screenW - cap) / 2` 把弹窗左移居中到面板上，而 v7.2ak 仅给「添加订阅」弹窗单独加了 `centerOnScreen` 开关居中到整屏——于是同一横屏界面里添加订阅弹窗在屏幕正中、长按菜单 / 删除确认 / 编辑订阅 / 预览主页等仍贴在左侧面板，位置不统一。
- 修改：
  - `RssDialog.show`：移除 `centerOnScreen` 参数与 `offsetX` 左移计算，统一 `lp.x = 0` + `Gravity.CENTER`，所有弹窗（确认框、输入框、多字段编辑、菜单、添加订阅、媒体主页预览）在横屏均位于整屏正中；面板内弹窗仍保持竖屏比例宽度（`cap = RssLandscape.panelWidth(activity)`），非面板横屏仍取屏幕短边。
  - `RssDialog.showKeyboardOnDemand`：去掉 `centerOnScreen` 重载，仅保留两参版本；`RssDialogs.showAddFeedDialog` 改调 `RssDialog.showKeyboardOnDemand(activity, outer)`。
- 验证：Unit50 **pass=1469 fail=0**（新增 `testV72aq` 4 条：无 `offsetX / centerOnScreen`、`lp.x = 0` 且 `Gravity.CENTER`、面板宽度规则保留、所有弹窗共用同一居中 builder；同步更新 v5.6.41 / v7.2b / v7.2ak 断言）。
- 模拟器 rss35（API 35，平板 1600×2560@320）横屏实测（`dumpsys window` frame 与截图双重核对，均 x = 920–1640 居中于 2560 屏）：
  - 添加订阅弹窗 `[920,207][1640,1376]`；长按推荐源菜单 `[920,590][1640,994]`；查看主页预览 `[920,95][1640,1488]`；订阅管理长按菜单 `[920,444][1640,1139]`；删除确认 `[920,611][1640,973]`；编辑订阅（键盘弹起）`[920,48][1640,684]`；分类选择 `[920,347][1640,1236]`；设置页清理已读确认 `[920,586][1640,998]`；
  - 主界面横屏搜索弹窗 `[480,169][2080,563]`（短边 1600 宽居中，未变）；添加订阅 → 点推荐源 → 编辑窗取消返回后仍为 `[920,207][1640,1376]`（v7.2an 恢复逻辑不受影响）；竖屏筛选菜单 `[0,1021][1600,1522]`（竖屏行为不变）；`FATAL EXCEPTION` 0。
- 截图 7 张：`work/shots/v72aq/` 与 `smartisan-reader-rss/screenshots/v72aq/`（`01_add_dialog_landscape` / `02_recommend_menu_landscape` / `03_preview_landscape` / `04_feed_menu_landscape` / `05_delete_confirm_landscape` / `06_edit_dialog_landscape` / `07_settings_confirm_landscape`），清单一致。
- 源码同步：`RssDialog.java`、`RssDialogs.java` 已同步仓库工作区。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72aq.apk` = 顶层 `锤子阅读-RSS版.apk`，20,032,570 字节，sha1 `5a0f3f2bc16b735cb6b3f4ce962a37c12c098d1b`，sha256 `2a9126bfbf2922132b289d94f7ea9a8f9086eaf5d7f923795ef97898ab9d64b0`，aapt 仍 `5.6.53 / 3082`）；按默认约定未升版本号、未提交、未推送。

## 四十二、v7.2ar 横竖屏旋转流畅化、横屏主题渐变过渡与文章排版实时生效（2026-12-28）

- 用户反馈：「1、横竖屏旋转不够流畅丝滑；2、横屏下主题切换过程，背景不够自然过渡；3、横屏下调整文章字号、字体和字重，文章文字没有实时生效」。
- 问题定位：
  - 旋转：旧实现只在宿主尺寸变化后的 layout 回调里切 shell，旋转瞬间旧 shell 仍按新尺寸重排一帧（旧包实测竖→横 / 横→竖中间帧出现被拉伸的旧界面）；每次切换销毁横屏 WebView 并重建整个横屏 shell，还带 240ms 淡入。
  - 主题：横屏设置是覆盖在主页之上的左侧面板，切换主题时 `rethemeBackgroundHome → refreshHome(home, true)` 同步刷新后台主页，右侧列表 / 文章区整屏瞬切；软件 `decor.draw` 快照也抓不到 WebView 硬件层。
  - 排版：横屏文章的字号 / 字体 / 字重 / 夜间配色在 `buildHtml` 时一次性写入 HTML，设置面板改动只写偏好并刷新面板，已打开的右侧文章不更新。
- 修改：
  - `RssFragment`：`onConfigurationChanged` 按 `newConfig.orientation` 直接 `switchOrientation(true/false)`，不再等 layout；`isLandscapeNow()` 优先 `WindowManager.getDefaultDisplay().getRealSize`；`switchOrientation` 去掉淡入动画，两个 shell 均保留实例（横→竖只把 `tabs` / `listContainer` 迁回竖屏布局并 `resetLandForPortrait` 休眠横屏 shell，WebView 不销毁），竖→横 `attachLandToShell` 复用原 shell 与 WebView；`onDestroyView` 统一置空横屏引用。
  - `RssTheme` / `RssThemeTransition`：横屏 `rethemeBackgroundHome` 走新增 `playPixel`——`PixelCopy.request(window, …)` 抓硬件合成帧，回调中执行 `refreshHome(home, false)` 并挂 860ms smootherstep 溶解层（`startVeil`），`GENS` 代际防连点旧回调；`rethemeBackgroundHome` 不再整页重载文章。
  - `RssLandscapeArticle` / `RssLandscapeGlass`：夜间配色始终输出可寻址 `<style id="rss-dark">`（白天为空串），新增 `darkCss / planCss / bodyClass / styleUpdateJs`；`styleUpdateJs` 原位改写 `#rss-plan`、`#rss-fonts`、`#rss-dark` 与 `body.className`，并调用 `window.__rssLandGlassRebuild()`（玻璃克隆重建）与 `window.__rssPager.relayout()`（分页重排）。
  - `RssSettingsActivity`：文章字号 / 字体 / 字重三处点击在 `applyPreview` 后调用 `RssTheme.notifyArticleStyleChanged()`。
  - `RssFragment.applyArticleStyleLive()`：以 `articleStyleSig`（字号档位 | 字体 | 字重 | 夜间）判重，后台线程生成 `styleUpdateJs`，主线程 `evalLandJs` 注入；`openArticleInPane` / `onPageFinished` / `onResume` / `applyLandscapeTheme` 补漏；`applyLandscapeTheme` 末尾不再 `openArticleInPane(landArticle)` 整页重载。
- 验证：
  - Unit50 **pass=1476 fail=0**（新增 `testV72ar` 5 条：onConfigurationChanged 直切 / 双 shell 保活不销毁 WebView / playPixel 溶解 / 可寻址样式块 / 三处排版点击实时刷新；更新 v7.2b 方向断言与 v7.2r 退场清理断言）。
  - 模拟器 rss35（API 35，手机 1080×2400@420）：竖→横 / 横→竖抓帧无拉伸过渡帧，旋转后 shell 直接落位；全屏分页（1/24）状态旋转往返正常回到对应页面；横屏设置内点「标准 / 特大」字号、「思源宋体 / 思源黑体」字体、「粗体」字重，右侧文章原地重排立即生效且不闪白；横屏设置切浅色 / 深色连续抓帧右侧主页经 860ms 渐变过渡（无瞬切，面板自带 dim 压暗保持）；平板 1600×2560@320 横竖屏与横屏文章正常；`FATAL EXCEPTION` 0。
- 截图 21 张：`work/shots/v72ar/` 与 `smartisan-reader-rss/screenshots/v72ar/`（旋转前后、字号 / 字体 / 字重实时、浅色 / 深色过渡帧、全屏旋转往返、平板三栏）。
- 源码同步：`RssFragment` / `RssLandscapeArticle` / `RssLandscapeGlass` / `RssSettingsActivity` / `RssTheme` / `RssThemeTransition` 已同步仓库工作区。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72ar.apk` = 顶层 `锤子阅读-RSS版.apk`，20,036,666 字节，sha1 `6196eab27a730379d607a84b3afccf7203439aa4`，sha256 `d9e85618727365f7b24d17dbc0ec915e4b34beaa39f4c5597e4c0f2951c5baed`，aapt 仍 `6.0.0 / 3083`）；按默认约定未升版本号、未提交、未推送。

## 四十三、v7.2as 修复 AI 请求 NoSuchMethodError（temperature 浮点重载）（2026-12-28）

- 用户反馈：「AI模块是不是有问题，没办法正常输出了」，错误提示「已自动重试 2 次仍失败：No virtual method put(Ljava/lang/String;F)Lorg/json/JSONObject; in class Lorg/json/JSONObject;」。
- 根因：`RssAi.chat` 中 `payload.put("temperature", temperature)` 的 `temperature` 为 `float`；重建的构建脚本 `/tmp/build50b.sh` 把桌面版 `/tmp/v46jars/json.jar`（含 `put(String, float)`）排在 `android.jar` 之前，javac 编译期选中桌面重载，生成 `invokevirtual JSONObject.put(String, float)` 字节码；Android 运行时的 `org.json.JSONObject` 没有 float 重载（只有 double / int / boolean / Object），请求一发出即抛 `NoSuchMethodError`，AI 总结与 AI 翻译共用 `chat()` 所以两者都失败。
- 修改：
  - `RssAi.java`：`payload.put("temperature", (double) temperature);`，显式按 Android 的 `put(String, double)` 重载编译（`javap` 校验 `RssAi.chat` 中 JSONObject.put 调用均为 `(String,Object)` / `(String,D)` / `(String,I)` / `(String,Z)`，无 `(String,F)`）。
  - 构建脚本 `/tmp/build50b.sh`：classpath 顺序改为 `android.jar` 在前、`/tmp/v46jars/json.jar` 在后，避免再次编译到桌面 json 独有重载。
- 验证：
  - Unit50 **pass=1478 fail=0**（新增 `testV72as` 2 条：temperature 显式 double、AI payload 仅使用 Android org.json 重载）。
  - 模拟器 rss35（API 35，手机 1080×2400@420）：安装 v7.2as，配置本地模拟 OpenAI 兼容接口（`http://10.0.2.2:18080/v1`）后：设置页保存 Key 自动获取模型列表成功；文章页展开 AI 总结，`POST /v1/chat/completions` 返回 200 并正常显示模拟总结文本（`temperature: 0.3` 序列化为 double）；点 AI 翻译逐段输出模拟译文，`POST /v1/chat/completions` 200；`FATAL EXCEPTION` 0。
- 截图 2 张：`work/shots/v72as/` 与 `smartisan-reader-rss/screenshots/v72as/`（`01_ai_summary_output` / `02_ai_translate_output`）。
- 源码同步：`RssAi.java` 已同步仓库工作区。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72as.apk` = 顶层 `锤子阅读-RSS版.apk`，20,036,666 字节，sha1 `e408f299e33c4a3c1f2fcb6a055cc47ea545ab48`，sha256 `ce900746b3ebca8a62b86014f90c127adb0ee5493ac403e930ca868016f83fae`，aapt 仍 `6.0.0 / 3083`）；按默认约定未升版本号、未提交、未推送。

## 四十四、v7.2at 文章详情页横竖屏旋转保持阅读位置、消除「重新加载」感（2026-12-28）

- 用户反馈：「在文章详情页面，由横屏转到竖屏时，页面不是旋转，而是重新加载的感觉，能不能优化一下」。
- 根因分析（4 点）：
  1. 横→竖时横屏文章由 `RssFragment` 承载，切回竖屏必须 `startActivity(RssArticleActivity)` 并重新 `renderArticle` + `loadDataWithBaseURL`，WebView 实例无法复用，必然有重排；能做的是让重排看起来像「旋转」而不是「重载」。
  2. 旧逻辑不携带阅读位置：竖屏新页总是从文章顶部开始（横屏在第 8/9 页，回竖屏却跳回开头），这是「重新加载」感的主要来源。
  3. 过渡期间 `switchOrientation(false)` 无条件 `root.setVisibility(View.VISIBLE)`，文章页打开前会先闪现一帧竖屏文章列表。
  4. 新页面加载完成后文字直接「弹出」，没有淡入过渡。
- 修改：
  - `RssLandscapeReader.java`：`updateInd()` 追加 `window.RssReader.onPagerPage(page+1, pages)` 回报；`__rssPager` 新增 `pages()` 方法。
  - `RssBus.java`：`PendingArticle` 新增 `progress` 字段；`requestLandscapeArticle` 增加带 `float progress` 的重载（clamp 到 [0,1]，<0 记 -1），旧签名委托为 -1。
  - `RssFragment.java`：新增 `landPagerPage / landPagerPages / landScrollY / landScrollMax / landStartProgress` 与 `landReadingProgress()`（全屏分页按 `(page-1)/(pages-1)`，三栏滚动按 `y/max`）；`LandReaderBridge` 新增 `onPagerPage` / `onLandScroll`；非分页模式注入 `LAND_PROGRESS_WATCH_JS`（scroll 节流 120ms 回报）；`scheduleLandStartProgress()` 在横屏文章页就绪后执行 `__rssPager.go(Math.round(prog*(n-1)))` 落到同进度页；`switchOrientation(false)` 计算 `carryProg` 并先 `root.setVisibility(View.GONE)`，`host.post` 内用 7 参 `RssArticleActivity.open(..., 0L, carryProg)` 打开竖屏页，异常分支恢复列表可见；`onResume` 兜底恢复 `root` 可见；`resetLandForPortrait()` / `openArticleInPane` 清理进度字段。
  - `RssArticleActivity.java`：新增 `EXTRA_START_PROGRESS` 与 7 参 `open(..., float startProgress)`（启动后 `overridePendingTransition(0, 0)` 去掉窗口动画）；`portraitProgress()` 回报竖屏滚动进度给 `handoffToLandscape()`；`onCreate` 读取进度并设 1800ms 截止；有起始进度时 `webView.setAlpha(0f)` 标记 `rotFadePending`；`onPageFinished` 主页面分支调用 `applyStartProgress()`（`scrollTo(0, maxY * p)` + 300ms 后校正）；`onMainPagePainted()` 首绘时 180ms 淡入 WebView；`showError()` 兜底恢复 alpha。
- 验证：
  - Unit50 **pass=1483 fail=0**（新增 `testV72at` 5 条：横→竖携带进度并隐藏列表、横屏回报进度、竖屏恢复进度且无窗口动画、竖→横携带进度且分页器跳页、首绘淡入）。
  - 模拟器 rss35（API 35，1080×2400@420 / 2400×1080）：竖屏滚到中段（约 70–80%）→ 切横屏落在 **8 / 9 页**（内容与竖屏位置对应）；横屏切回竖屏连拍 6 帧：加载期仅见「标题栏 + 空白 + AI 总结卡片」一帧（WebView alpha=0，列表未闪现），随后文字直接出现在同一中段位置（「由此，大空间成为丰富业态的载体…」）并淡入，未回顶部；再次横竖往返仍停在同一位置；点返回可正常回到文章列表（`root` 恢复可见）；未滚动文章横屏为 **1 / 9 页**、回竖屏在顶部；`FATAL EXCEPTION` 0。
- 截图 6 张：`work/shots/v72at/` 与 `smartisan-reader-rss/screenshots/v72at/`（`01_portrait_mid` / `02_landscape_page8` / `03_land_to_port_loading` / `04_portrait_restored` / `05_top_landscape_page1` / `06_back_to_list`）。
- 源码同步：`RssArticleActivity.java`、`RssFragment.java`、`RssBus.java`、`RssLandscapeReader.java` 已同步仓库工作区。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72at.apk` = 顶层 `锤子阅读-RSS版.apk`，20,040,762 字节，sha1 `19450788de7ff685f4c55ec90c7046e9b1e939ff`，sha256 `7611664a720d913698f9cbd693f2c2868f78d1a54e4aa2fac0253611019c64dc`，aapt 仍 `6.0.0 / 3083`）；按默认约定未升版本号、未提交、未推送。

## 四十五、v7.2au 横屏分页封面图圆角丢失修复（2026-12-28）

- 用户反馈：「旋转之后再转回图片圆角会丢失」。
- 复现与定位：
  - rss35 实测：竖屏文章封面图圆角正常；转到横屏（全屏分页）后封面图变为直角，内文图片（`figure.content-img-focus`）圆角正常；横→竖后竖屏页圆角正常（新页重建），再转回横屏仍是直角——即问题在横屏分页渲染的封面图 `figure.rss-cover img`。
  - 排查过程：离线用 `RssLayout.apply` 生成文章 HTML/CSS 确认 `figure.rss-cover img{width:100%!important;...;border-radius:12px!important}` 规则存在且桌面 Chrome 渲染圆角正常；通过临时改写模拟器数据库文章内容做设备内对照实验：① 给封面图加内联 `border-radius:24px!important` 仍为直角（排除级联/规则覆盖）；② 再加内联 `width:auto!important` 后 24px 圆角立即正常显示。
  - 根因：Android System WebView 124 在分页多列（`-webkit-column` + `will-change/transform`）中，对「`width:100%` 被 `max-height:48vh` 等比压缩」的替换元素（封面图）不绘制 `border-radius` 圆角；内文图片本身为 `width:auto` 所以不受影响。竖屏无 `max-height` 限制，封面圆角正常。
- 修改：`RssLandscapeReader.java` 分页 CSS 在通用 `img` 规则之后新增高优先级覆盖规则：
  `.rss-wrapper .content figure.rss-cover img{width:auto!important;max-width:100%!important;height:auto!important;max-height:48vh!important;display:block!important;margin:8px auto!important;border-radius:12px!important;}`
  大图在 48vh 限高下 `width:auto` 的显示尺寸与原 `width:100%` 被等比压缩后的结果一致（约 346×197 CSS px），同时恢复 12px 圆角；竖屏 CSS 未改动。
- 验证：
  - Unit50 **pass=1485 fail=0**（新增 `testV72au` 2 条：分页 CSS 含封面 `width:auto` 覆盖规则、覆盖规则位于通用 img 规则之后）。
  - 模拟器 rss35（API 35，WebView 124，1080×2400@420 / 2400×1080）：竖屏封面圆角正常 → 转横屏第 1 页封面 12px 圆角正常；横→竖→横往返后仍正常；第二篇带内文图文章（《开了五倍速的2026年…》24 页）第 1 页封面圆角正常、第 4 页内文图圆角正常；`FATAL EXCEPTION` 0。测试期间为定位问题临时改写的数据库内容已恢复为原始库。
- 截图 6 张：`work/shots/v72au/` 与 `smartisan-reader-rss/screenshots/v72au/`（`01_landscape_cover_rounded` / `02_landscape_after_roundtrip` / `03_portrait_cover_rounded` / `04_landscape_article2_cover` / `05_landscape_inline_rounded` / `06_landscape_article2_after_roundtrip`）。
- 源码同步：`RssLandscapeReader.java` 已同步仓库工作区。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72au.apk` = 顶层 `锤子阅读-RSS版.apk`，20,040,762 字节，sha1 `4fa19edc5585dac5db73f9d7f81244ff2e5c627a`，sha256 `4b3bc9439c7c3d5342e2431e472c2800ecffcff98c4d54f03eae65a59ff41df9`，aapt 仍 `6.0.0 / 3083`）；按默认约定未升版本号、未提交、未推送。

## 四十六、v7.2av 横屏文章全屏旋转偶发退出全屏修复（2026-12-28）

- 用户反馈：「文章全屏模式，旋转方向有概率退出全屏」。
- 复现与定位：
  - 在 rss35 上用传感器注入（竖↔横、横屏 90↔270 反向、快速折返、停留 0.0–1.5s、AI 面板展开态、冷启动交接、CPU 负载）做多轮旋转压测，未稳定复现；通过临时 `RSSROT` 埋点还原竖→横交接链路，日志显示 `consumePendingLandscapeArticle()` 在 `switchOrientation(true)` 内同步调用 `setLandFullscreen(true)`，此时 `landRoot` 尚未测量（w=0/h=0）或宿主窗口刚变更配置无 backing surface（`Window doesn't have a backing surface!`），PixelCopy 必然失败并回退 `legacy`，玻璃 live 时还要走 `hideLandGlassThen` 的 150ms 异步重入。
  - 逐条梳理全屏退出路径后确认根因是一组方向切换时序问题：① 竖→横交接进入全屏依赖异步抓帧/玻璃隐藏握手，状态可能被随后的旋转事件或异步回调覆盖；② `onConfigurationChanged` 直接按 `newConfig.orientation` 切壳，回调携带陈旧方向时会把横屏壳切到竖屏（`resetLandForPortrait()` 关闭全屏并把文章交回竖屏页）；③ 交接 pending 在 `onResume`/`layoutPost` 里只要 `!displayLandscapeNow()` 就立即清除，旋转瞬间的一次陈旧读数会丢掉交接，回到横屏后落在三栏列表；④ `switchOrientation(false)` 延迟打开竖屏文章页时若设备已转回横屏，原逻辑直接丢弃携带的文章；⑤ `switchOrientation(land==landscapeMode)` 重复横屏回调只刷新 chrome，不重新保证全屏态；⑥ PixelCopy 与玻璃隐藏握手没有代次校验，旧回调可能在新状态之后落地。
- 修改（`RssFragment.java`、`RssArticleActivity.java`）：
  - 新增 `enterLandFullscreenDirect()`：竖→横交接、横屏 feed 面板打开、以及折返场景直接同步 `applyLandFullscreenState(true)` + `injectPaged(true)` + `showLandMenuTemporarily()`，不再经过 PixelCopy / 玻璃隐藏握手；新增 `ensureLandFullscreenLayout()` 重新隐藏侧栏/标签栏/列表并恢复文章 WebView 可见。
  - `consumePendingLandscapeArticle()` 增加 `displayLandscapeNow()` 校验（显示仍为竖屏时保留 pending 等待下一次布局/回调）；`onConfigurationChanged` 统一用 `displayLandscapeOr(newConfig.orientation)`（显示旋转为准，读不到才回退配置）决定切壳方向；`switchOrientation(land==landscapeMode)` 在横屏全屏时调用 `ensureLandFullscreenLayout()` 并消费 pending。
  - 新增 `landPendingClearRun`（180ms 后二次确认显示仍为竖屏才清除 pending），替换原 `onResume`/`layoutPost` 的立即清除；`switchOrientation(false)` 的延迟打开竖屏页在 `landscapeMode` 已转回横屏时改为直接把携带文章重新打开为横屏全屏（或重新写入 pending 并消费）。
  - 全屏抓帧/玻璃隐藏握手增加 `landFsGen` / `landFsGrabGen` 代次校验，过期的 PixelCopy 回调与 `hideLandGlassThen` 回调不再翻转状态；`resetLandForPortrait()` / `onDestroyView()` 使代次失效。
  - `RssArticleActivity` 新增 `displayLandscapeNow()`：`onConfigurationChanged` 仅在显示确为横屏时才交接，`onCreate` 在显示已横屏时直接交接。
  - 移除全部临时 `RSSROT` 调试日志。
- 验证：
  - Unit50 **pass=1492 fail=0**（新增 `testV72av` 7 条：确定性交接进入全屏、重复横屏配置变更保持全屏、方向回调以显示旋转为准、pending 二次确认、折返保留文章、过期抓帧/玻璃隐藏回调不翻转状态、调试埋点已移除；同步更新受影响的 v7.2r/v7.2ac/v7.2ae/v7.2ar 源码字面量断言）。
  - 模拟器 rss35（API 35，WebView 124，1080×2400@420 / 2400×1080）：竖屏文章 → 横屏全屏 10 轮往返全部保持全屏（每次回到竖屏文章页）；横屏全屏反向横屏（ROTATION_270）连续翻转 6 次保持全屏；竖→横快速折返 9 档延迟（0.05–1.3s）全部落在全屏；随机方向/停留（0.9–2.4s）14 轮全部全屏；三栏路径：全屏返回键退出到三栏 → 竖屏（携带文章页）→ 横屏回全屏正常；无文章时三栏列表竖横往返正常；`FATAL EXCEPTION` 0。
- 截图 5 张：`work/shots/v72av/` 与 `smartisan-reader-rss/screenshots/v72av/`（`00_portrait_article` / `01_landscape_fullscreen` / `02_landscape_threepane` / `03_landscape_fullscreen_after_roundtrip` / `04_reverse_landscape_fullscreen`）。
- 源码同步：`RssFragment.java`、`RssArticleActivity.java` 已同步仓库工作区。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72av.apk` = 顶层 `锤子阅读-RSS版.apk`，20,040,762 字节，sha1 `4f496409a9577114a471cbc8235105ade2bd7256`，sha256 `465d062573a9eafa273e32e398d143a6c4f7461812c95fb7080480ad11256e68`，aapt 仍 `6.0.0 / 3083`）；按默认约定未升版本号、未提交、未推送。

## 一百二十五、v7.2bi IGN 中国视频页与少数派视频帖内联播放（2026-12-29）

- 用户请求：支持 IGN 中国视频页（`https://www.ign.com.cn/ygzyxjzclmovie/65019/dian-ying-yong-gan-zhe-you-xi-3shi-kong-shi-jie-pian-duan`）与少数派视频帖（`https://sspai.com/post/121807`）的片内视频播放；并询问是否每个站点都需要单独适配。
- 现状与方案：
  - IGN：RSS 仅摘要+缩略图，页面无 `<video>/<iframe>`，视频地址藏在播放器容器 `data-json` 的 `mediaFiles`（1080/720/480/360 四档公开 mp4）与 JSON-LD `VideoObject.contentUrl`；正文在 `#id_text`（段落未闭合、图片为 `data-src` + `data:` 占位）。新增 `RssIgn` 适配器：抓取页面→清理推荐位/分享按钮→修复懒加载图与未闭合段落→按 720/1080/480/360 优先级取 mp4 生成 `kind=direct` 视频卡片（海报取 `poster`，缺失回退 `og:image`）→ deck（`#id_deck`）作为副标题→卡片+副标题+正文。`RssService` 对 ign.com.cn 始终走结构化全文抓取（含已缓存旧摘要文章的打开时升级）。
  - 少数派：RSS 仅摘要，SSR 页面只有封面与播放按钮，播放器代码在公开文章 API `/api/v1/article/info/get?id=<id>` 的 `video_code`（本作为 B 站 `player.bilibili.com` iframe）。新增 `RssSspai` 适配器：仅对视频帖返回结果（`video_code` 支持 iframe / `<video>` / 裸 URL，`video_info` 作后备；非视频帖返回空串并在进程内缓存标记，继续走既有通用页面抓取，图文帖行为不变）；视频帖输出 `summary` 副标题 + `kind=embed` 卡片（标签「哔哩哔哩」，海报取 `banner`）+ API 正文。`RssService.needsFullContent` 对少数派文章在内容尚无视频卡片时触发检查，使旧缓存文章也能补上播放器。
  - 全屏兜底（`RssVideoActivity`）：模拟器实测 IGN 的 mp4 在原生 `MediaPlayer` 下于 1MB/2MB 处报 `MediaHTTPConnection: unexpected end of stream`（同一直链在 WebView `<video>` 内正常）。为直链模式增加「原生失败自动切换 WebView HTML5 播放器」兜底：释放播放器与 Surface、复用已有加载/错误层（`buildWebUi(false)`），以 `loadDataWithBaseURL` 载入 `<video controls autoplay playsinline poster src>` 页面，保留标题栏与「浏览器打开」，`loading/errorBox` 增加 `bringToFront()` 确保覆盖在 WebView 之上。对任意直链视频均生效，非 IGN 专用。
- 验证：
  - Unit50 **pass=1671 fail=0**（新增 `testV72bj` 16 条：IGN URL 识别/排除、视频页副标题与 720p 直链卡片/海报/正文、图文页无卡片与懒加载图修复/推荐位清理/未闭合段落、JSON-LD contentUrl 兜底、封面与海报同图去重、阅读顺序；`testV72bk` 12 条：少数派 URL/ID、B 站 embed 卡片与标签、海报绝对化、summary 副标题、正文与外链保留、顺序、图文帖返回空、`<video>` 直链、`video_info` 后备、布局保留）。
  - 真实页面抽检：IGN 目标视频页 800 字符输出含 `data-rss-video=.../1280/ign_cn-65019-1798513442.mp4`、`data-rss-kind="direct"`、副标题「现已定档2027年1月9日登陆国内院线」；《REPLIK》预告同样命中；IGN 图文帖（65021）无卡片且 5 图正常。少数派 API 视频帖输出 2602 字符含 B 站 embed 卡片与完整正文；图文帖 `post/120982` 返回空并标记为非视频帖。
  - 模拟器 rss35（API 35）：安装 v72bi，添加 IGN 中国订阅（40 篇）→ 打开《勇敢者游戏3：失控世界》片段：副标题 + 视频卡片（封面即卡片海报、无重复封面）→ 点卡片页内 `<video>` 播放（进度推进、MediaCodec h264 解码、`×` 恢复卡片）→ 点「全屏」原生报错后自动切到 WebView HTML5 播放器并播放；少数派刷新后打开《对话 INFTYLAB》：副标题 + 哔哩哔哩 embed 卡片 → 点卡片页内 iframe 播放（00:04/50:17）→ 点「全屏」进入 `RssVideoActivity` Web 播放器正常播放；少数派图文帖《App+1｜LightLog》仍走通用抓取、排版正常；`FATAL EXCEPTION` 0。
- 截图 6 张：`work/shots/v72bi/` 与 `smartisan-reader-rss/screenshots/v72bi/`（`00_ign_card` / `01_ign_inline_play` / `02_ign_fullscreen_fallback` / `03_sspai_card` / `04_sspai_inline_play` / `05_sspai_fullscreen`）。
- 通用化讨论（答用户问）：标准 `<video>/<source>/enclosure/og:video` 与常见 iframe（B 站/YouTube/腾讯/优酷/Vimeo）已通用；可进一步把 JSON-LD `VideoObject`（contentUrl/embedUrl）与页面内嵌 JSON 直链扫描做成通用 `RssVideoExtract` 层，站点适配器仅保留给机核（play-auth 令牌）、少数派（私有 API）这类特例；本轮未实施该通用层。
- 产物三处同步（`work/build/rss_signed_v72bi.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,069,434 字节，sha1 `99e50bafe846c0c707cdf7349b97155b097bfa71`，sha256 `6fdc1d2d75e6e117a9c17773c2036171aaab49c14d8f85964470a739b4b5ae20`，版本仍 `6.0.1 / 3084`）；源码 `RssIgn.java`、`RssSspai.java`、`RssService.java`、`RssVideoActivity.java` 已同步仓库镜像；按默认约定未升版本号、未提交、未推送。

## 一百二十四、v7.2bh 排版细节优化：标题层级、字号联动、长串对齐、链接对比度与图注（2026-12-29）

- 用户请求：对上一轮排版建议「落地」，并明确第 9 项（长竖图限高）不处理；本轮实施 P1 五项。
- 改动（`RssLayout.java`）：
  - 标题层级：文章标题 h1 由 21px/30px 提升为 24px/33px（按 fontScale 缩放），与 20px 的 h2 拉开 4px 级差。
  - 间距与辅助字号随字号档联动：段落间距 `margin=round(14×fontScale)`（xs/s/默认/xl/xxl = 11/12/14/16/18px），列表项间距、图片/引用/表格/视频/代码块外边距同步按比例；h2–h6 与 `p.rss-subhead` 上下间距乘 fontScale（默认档数值与原先完全一致）；图注 12px/18px → 13px/19px（下限 12px，xxl 为 16px/23px）；行内代码与 `pre` 由 app.css 固定的 13.5px/22px 改为 14px/22px 随档缩放（xxl 18px/29px）；表格 `th/td` 由固定 14px 改为 15px 随档缩放并设 `line-height:1.55`。
  - 长英文串对齐：`markUrlParagraphs` 新增纯文本长串检测 `LONG_ASCII_TOKEN_RE`（≥24 位连续 ASCII，路径/标识符/裸 URL），命中段落加 `.rss-url` 左对齐，避免中文两端对齐被拉伸；跳过图注、副标题、作者行与译文块等居中/特殊块。全量复扫命中 244 个中文段落（1.3%，73 篇）。
  - 链接：正文链接颜色由 `#4c75da`（白底 4.32:1，低于 WCAG AA 4.5:1）改为 `#3f66cc`（5.27:1），夜间维持 `#7fa3f0`（6.89:1）；统一加 1px 下划线、`text-underline-offset:3px` 与半透明下划线色，图片链接显式取消下划线；作者行与媒体回退链接仍保持无下划线。
  - 图注：字号 13px/19px（下限 12px）并随字号缩放。
- 验证：
  - Unit50 **pass=1643 fail=0**（更新图注断言 12px→13px；新增 `testV72bh` 11 条：标题与 h2 级差、标题缩放、段距三档缩放、标题间距缩放、图注三档、代码缩放、表格缩放与行高、日/夜链接颜色与下划线、图片链接无下划线、长英文串段落加 `rss-url`、普通中文段落不加）。
  - 五档字号 CSS 实测：h1 19.5/21/24/27/30px，段距 11/12/14/16/18px，图注 12/12/13/15/16px，代码 12/12/14/16/18px，表格 13/13/15/16/18px，均单调递增无跳变。
  - 全量 36 源真实管线回归：918 篇 renderErr=3（已知量子位空摘要），noTime=0、escTitles=0；`coverDupImg=0`、顶层重复段 0（`dupPara=9` 均为列表内结构性内容）。
  - 模拟器 rss35（API 35）：安装 v72bh，打开月光博客《深圳前海博物馆游记》确认 24px 标题与封面/内嵌图排版，打开《开了五倍速的2026年…》确认图注 13px 与段落节奏，打开阮一峰《科技爱好者周刊（第 425 期）》确认正文链接「语义化版本已死」呈加深蓝色并带下划线；`FATAL EXCEPTION` 0。
- 截图 3 张：`work/shots/v72bh/` 与 `smartisan-reader-rss/screenshots/v72bh/`（`00_title_24px` / `01_caption_13px` / `02_link_underline`）。
- 产物三处同步（`work/build/rss_signed_v72bh.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,065,338 字节，sha1 `00e49110f40054374ef0357ca580a48cd6ff8921`，sha256 `67acff09745d392ff4bca892f9243a250be56a771c830dac28d6ec964ddd2879`，版本仍 `6.0.1 / 3084`）；按默认约定未升版本号、未提交、未推送。

## 一百二十三、v7.2bg 正文图片显示、重复内容与副标题/小标题排版复检（2026-12-29）

- 用户请求：复检推荐源「有没有内容重复，副标题和小标题有没有优化排版」「正文图片有没有正常显示」。
- 复检发现（真实管线扫描 36 源 915 篇可渲染文章）：
  - 图片：共 5682 张正文图、640 篇文章含图；`http` 314 张（应用已开启 `usesCleartextTraffic` / `MIXED_CONTENT_ALWAYS_ALLOW`）、相对地址 0、空 src 0、data: 0、懒加载属性残留 0、srcset 残留 0；抽样 173 张（含全部 53 张 http 图）全部返回 image/* 且 HTTP 200。3 篇 feed 有图而渲染 0 图：钛媒体 4 篇唯一图为 `/tkrss/` App 下载二维码横幅（已被 `cleanCover`/junk 过滤正确移除），异次元软件世界 1 篇为封面 logo 与正文图同源（封面已展示）。
  - 重复内容：`h1` 残留 0、重复副标题/封面/作者 0；15 篇文章存在 16 处顶层正文段落完全重复（虎嗅 3、钛媒体 1、JavaGuide 3、DesignObserver 8 处 newsletter 样板、Yanko Design 1、游研社 1、36氪 1），其余重复位于 `li` 列表项（美团「论文类型」x12、JavaGuide 列表项）属结构性内容，不应去重。机核 2 篇《科隆在场》封面图与视频卡片海报同图重复输出 2 次。
  - 副标题：`RssLayout` 已有 `p.subtitle/standfirst/lede/dek/summary/.rss-subtitle` 识别与专属样式（居中、略大字号、底部细分割线），合成样例验证 `markRoles` 可正确打标；但 36 个真实源中仅 IT之家 3 篇带副标题类名，最终渲染 0 篇生成 `.rss-subtitle`；尝试用 `description` 补副标题的候选 152 条多为正文摘录或公众号引流语（如爱范儿「欢迎关注爱范儿官方微信公众号」、JavaGuide 推广语），判定噪声过大，不做启发式注入。
  - 小标题：渲染出 h2 1476、h3 704、h4 136，无空标题、无与文章标题重复的标题；但 53 篇文章正文首个标题为 h3（张鑫旭 5/5、爱范儿 10/20、Dezeen 23/50 等），CSS 中 h2=20px、h3=18px，导致首个小标题比后续 h2 更小、层级倒置。
- 改动（`RssLayout.java`）：
  - 新增 `normalizeHeadingLevels(Element)`：正文最浅标题层级大于 h2 时整体上移，使首个小标题恒为 h2（带左侧强调条 20px），更深层级保持相对顺序；已含 h2 的混排结构（如 indienova「推荐游戏」h3 引子 + 游戏名 h2）不强行提升。
  - 新增 `dedupeParagraphs(Element)`：仅删除顶层重复的完整正文段落（>=40 字、无媒体、父级非 `li/td/th/blockquote/figcaption/figure`），保留首次出现；列表项、表格、引用、图注不受影响。
  - `markRoles` 封面逻辑：当封面图与视频卡片海报同源（`coverInVideo`）时不再生成独立 `figure.rss-cover`，并移除正文中同源的普通内联副本，视频卡片保留海报。
- 验证：
  - Unit50 **pass=1631 fail=0**（新增 `testV72bg` 7 条：h3/h4 提升、h2/h3 保持不变、h3 先于 h2 不提升、重复段落只留一次、列表结构保留、短句重复保留、封面与视频海报不重复输出）。
  - 复扫 915 篇：`h3BeforeH2` 53 → 1（剩余 1 篇为 indienova 列表式结构，判定合理保留）；顶层重复段落 16 → 0（列表内结构性重复仍保留）；`coverDupImg` 2 → 0；`h1` 残留、空标题、标题重复均为 0。
  - 模拟器 rss35（API 35）：安装 v72bg，刷新机核订阅后打开《科隆在场》上集，顶部仅显示 1 张带「机核视频」标签的海报（原重复封面消失）；刷新月光博客后打开《深圳前海博物馆游记》，封面图与正文内嵌展品图均正常加载、圆角满宽显示，《中国2026年社会热点大事记》加粗段落小标题层级清晰；`FATAL EXCEPTION` 0。
- 截图 4 张：`work/shots/v72bg/` 与 `smartisan-reader-rss/screenshots/v72bg/`（`00_gcores_kelong_single_poster` / `01_williamlong_subheads` / `02_williamlong_cover_image` / `03_williamlong_inline_image`）。
- 产物三处同步（`work/build/rss_signed_v72bg.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,065,338 字节，sha1 `5b19eec39328ab5c930a302b58def90fef11e504`，sha256 `39d6ba1ba58fabc2354169d5793d9c9058384c43fcb72a255a7519232133ddf0`，版本仍 `6.0.1 / 3084`）；按默认约定未升版本号、未提交、未推送。

## 一百二十二、v7.2bf 全文质量判定、英文排印与高视频占比源实测（2026-12-29）

- 用户请求：「继续」承接 v7.2be 未纳入的 P2 三项。
- 改动：
  - `RssService.java`：新增 `isAppStub(String)`，识别短篇幅（<400 字）的「打开界面新闻APP，查看原文 / 打开客户端查看原文」等 App 引流截断样板；`fetchFullContent` 的有效全文判定由 `exPlain > plain + 80` 收紧为 `exPlain > plain + 80 && !isAppStub(exPlain)`，避免把 204 字导航+引流样板覆盖掉原 feed 摘要；合法短新闻与长文不受影响。
  - `RssLayout.java`：`appendBaseTypography` 新增 `latin` 参数，英文主导文章使用西文优先字体栈 `Roboto,"Helvetica Neue","Noto Sans",Arial,sans-serif`（Android 自带 Roboto），中文文章维持原 CJK 系统字体栈；读者自定义字体仍以 `!important` 优先，不破坏用户偏好。既有 `latin` 段落节奏（段距/行高/词距）保持不变。
  - `RssParser.java`：修复双重 HTML 转义标题（实测 Core77 feed 标题为 `&amp;amp;`，XML 解析后文章页显示 `&amp;` 字面量）；`parseRssItem` / `parseAtomEntry` 新增 `decodeDoubleEntities`，仅在含 `&` 时最多两轮解码，标题正确显示 `&`。
- 验证：
  - Unit50 **pass=1624 fail=0**（新增 `testV72bf` 10 条：App 引流样板拒绝 / 合法短新闻与长文不误伤 / null 安全 / 英文与中文主导判定 / 西文优先与 CJK 字体栈 / 自定义字体优先级 / RSS 与 Atom 双重转义标题解码）。
  - 真实管线复核：Core77、DesignObserver `isLatinDominant=true` 输出西文字体栈；少数派、爱范儿 `false` 保持 CJK 栈；界面新闻 204 字截断 `isAppStub=true`，36氪短讯 `false`；Core77 标题解码为 `Best Organizational Objects & Designs Spotted in 2026`。
  - 模拟器 rss35（API 35）：UI 订阅 Core77 拉取 15 篇（时间 `12-28 23:00 · Rain Noe` 正常），首篇英文正文与西文字体排印正常，5 个 imgur mp4 视频卡片显示黑底播放圆盘，点击后阅读页内展开原生 `<video>`（0:00 / 0:09 正常加载）与主题化「全屏」「×」按钮，「×」关闭恢复原卡片；重新订阅后文章页标题正确显示 `&`；UI 订阅 DesignObserver 拉取 12 篇（时间正常），含 YouTube 嵌入卡片的文章点击后页内展开 iframe 与「全屏」「×」控件（iframe 内容受模拟器网络限制未加载，属外部环境因素，App 层播放框架与控件正常）；两条测试订阅已删除，`FATAL EXCEPTION` 0，`theme_mode` 未改动。
- 截图 7 张：`work/shots/v72bf/` 与 `smartisan-reader-rss/screenshots/v72bf/`（`00_core77_feed` / `01_core77_article_latin_title` / `02_core77_video_card` / `03_core77_video_inline` / `04_core77_video_closed` / `05_designobserver_article` / `06_designobserver_youtube_inline`）。
- 源码同步：`RssLayout.java`、`RssService.java`、`RssParser.java` 已同步仓库工作区；两份 `eval/report.md` 新增本节。
- 产物三处同步（`work/build/rss_signed_v72bf.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,065,338 字节，sha1 `53503f7a0eeb9fa7bc692e60fc165285908d13b5`，sha256 `2d848759bb9a9cdb500730b0c43b07657114f5e967b12a2f406e5a16f68588a0`，版本仍 `6.0.1 / 3084`）；按默认约定未升版本号、未提交、未推送。

## 一百二十一、v7.2be 推荐源体检修复与时间字段解析兜底（2026-12-29）

- 用户请求：「还有哪方面可以优化的没有？」→「OK，开始优化」。本轮先对全部 37 个推荐源与解析/全文抓取路径做只读实测体检，再按确认范围落地 P0（推荐源维护）+ P1（时间解析修复）。
- 体检结论（实测事实）：
  - 有赞技术 `https://tech.youzan.com/rss/` 15 条全部发布于 2021-12 ~ 2022-10，停更约 4 年；channel `lastBuildDate` 为 2026-10 但条目未更新。
  - 界面新闻 `https://a.jiemian.com/index.php?m=article&a=rss` 30 条中 27 条短摘要，文章页在 `m.` 与 `www.` 均仅返回 71 字正文 +「打开界面新闻APP，查看原文」，通用全文抓取仅得 204 字。
  - 美团技术团队（10/10）与 Core77（15/15）`pubTime=0`：Core77 使用 `<a10:updated>`（RSS 2.0 中带 Atom 命名空间前缀），`RssParser.parseRssItem` 仅识别 `pubDate` / `dc:date`；美团技术团队 feed 无日期标签但链接含 `/2026/12/24/` 日期路径。
  - 其余 35 源全部 HTTP 200 且时效正常；少数派、量子位、InfoQ 中文、掘金、博客园、知识分子等短摘要源经真实全文抓取抽查均能得到完整正文。
- 改动：
  - `RssRecommends.java`：商业深度用 **36氪** `https://www.36kr.com/feed`（30 条当天更新、feed 全文 1064–10878 字、两次抓取稳定、排版干净）替换界面新闻；移除停更的有赞技术（编程技术仍余 7 个达标源）。总数 37 → 36，6 个分类不变，每组 ≥3。
  - `RssParser.java`：新增 `firstDateText(Element)` 按本地标签名优先匹配 `pubdate/published/date/updated/issued/created`（忽略命名空间前缀，兼容 `a10:updated`、`dc:date`），`parseRssItem`/`parseAtomEntry` 统一调用；新增 `public static long dateFromUrl(String)` 当 feed 无日期标签时从 URL `/YYYY/MM/DD/` 路径兜底解析（UTC）。
- 验证：
  - 真实 `RssParser.parse` 全量 37 源复测：美团技术团队 10/10、Core77 15/15 的 `pubTime` 全部恢复，NO_TIME 源归零；`a10:updated` 解析得 2026-12-28，URL 日期兜底得 2026-12-24。
  - Unit50 **pass=1614 fail=0**（新增 `testV72be` 7 条：清单 6 组 36 源 / 每组 ≥3 与商业 3 编程 7 / 36氪替换与界面新闻及有赞移除 / 命名空间日期解析 / URL 日期兜底 / 无效 URL 返回 0 / 36氪全文渲染；同步 `testV72ak` / `testV72az` / `testV72ba` / `testV72bb` / `testV72bc` 总数断言为 36 与旧源断言）。
  - 模拟器 rss35（API 35）：「添加订阅 → 精选推荐 → 商业深度」显示虎嗅/钛媒体/36氪；UI 订阅 36氪拉取 30 篇、列表时间显示「5分钟前/8分钟前」、文章正文与署名排版正常；「编程技术」推荐源不再含有赞技术；原有订阅的美团技术团队刷新后拉取 10 篇，文章时间显示 `12-24 08:00`、`12-10 08:00`、`12-03 08:00`（P1 真机生效）；测试订阅 36氪已删除，用户原有订阅（含界面新闻）未改动；`FATAL EXCEPTION` 0，`theme_mode` 未改动。
- 截图 5 张：`work/shots/v72be/` 与 `smartisan-reader-rss/screenshots/v72be/`（`00_add_dialog` / `01_biz_recommends_36kr` / `02_36kr_feed` / `03_36kr_article` / `04_code_recommends`）。
- 源码同步：`RssParser.java` 与 `RssRecommends.java` 已同步仓库工作区；两份 `eval/report.md` 新增本节。
- 产物三处同步（`work/build/rss_signed_v72be.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,065,338 字节，sha1 `c16123d0706f9e2775a6b92f64b3bee54f6b9822`，sha256 `ea11e85b41f2791622d0473d64b62fecbbf817b116d5da3c0b60ccf9c3ddba0f`，版本仍 `6.0.1 / 3084`）；按默认约定未升版本号、未提交、未推送。

## 一百二十、v7.2bc/v7.2bd 新增「设计美学」分类与英文设计源（2026-12-29）

- 用户请求：「把这批英文工业设计源挑几个加进推荐列表」→「其他设计范畴的内容也可以考虑」。
- 定向探测与真实 `RssParser` / `RssSites` / `RssLayout.apply` 管线复核：中文设计站点（优设、站酷、普象、设计癖、金点、设计邦中文）无公开可用 RSS；英文设计源中 5 个高全文密度源入选，另淘汰 Creative Bloq（25/25 短摘要 45–152 字）、Fast Company Design（15/15 短摘要 72–105 字）、ArchDaily Global（21/24 短摘要）。
- 新增第 6 个分类「设计美学」（`RssRecommends.java`，总数 30 → 37，分类 5 → 6），均为连续两次实抓稳定、全文完整、排版干净、近 1–2 周更新的英文源：
  - v7.2bc 工业 / 产品设计：Core77 `https://www.core77.com/feed`（15 条，15/15 全文带图，11 条视频卡片）、Yanko Design `https://www.yankodesign.com/feed/`（16 条，16/16 全文带图）、Dezeen `https://www.dezeen.com/feed/`（50 条，50/50 全文带图）。
  - v7.2bd 宽设计门类：designboom `https://www.designboom.com/feed/`（10 条，10/10 全文带图）、Wallpaper* `https://www.wallpaper.com/feeds.xml`（50 条，49/50 全文带图；由 `/rss` 302 规范化为 `/feeds.xml`）、Design Milk `https://www.design-milk.com/feed/`（12 条，12/12 全文带图）、DesignObserver `https://designobserver.com/feed`（12 条，12/12 全文，9 条视频卡片，设计评论与视觉文化）。
- 验证：
  - Unit50 **pass=1607 fail=0**（`testV72ak` / `testV72az` / `testV72ba` / `testV72bb` 总数与分组断言同步为 6 组 37 源；`testV72bc` 扩展至 10 条：6 组 37 源 / 每组 ≥3 / 7 个设计源分类与描述 / 淘汰源未混入 / 5 个代表源真实 `RssParser` + `RssLayout` 渲染）。
  - 模拟器 rss35（API 35）：「添加订阅 → 精选推荐」分类栏第 6 项「设计美学」可正常横滑并显示 7 个源与描述；UI 订阅 Core77 拉取 15 篇、首篇全文与圆角封面/署名排版正常；订阅 Wallpaper* 拉取 50 篇；测试后已删除两条测试订阅及其文章；`FATAL EXCEPTION` 0。
- 截图 6 张：`work/shots/v72bd/` 与 `smartisan-reader-rss/screenshots/v72bd/`（`00_add_dialog` / `01_design_tab_top` / `02_design_tab_bottom` / `03_design_tab_scrolled` / `04_core77_feed` / `05_core77_article`）。
- 源码同步：`RssRecommends.java` 已同步仓库工作区；两份 `eval/report.md` 新增本节。
- 产物三处同步（`work/build/rss_signed_v72bd.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,065,338 字节，sha1 `ddee5f4a9c73e1fff0781d74090f506728f4f05e`，sha256 `2291d8f6ab96982c6338f96e62259e50ef7810dfd28add9fa5789ef01f10f872`，版本仍 `6.0.1 / 3084`）；按默认约定未升版本号、未提交、未推送。

## 一百一十九、v7.2bb 生活文化优质源复核与新增（2026-12-29）

- 用户请求：「生活文化方面还有其他的吗」→「现在能用的这么少吗？」→「注意要优质」。随后追问「有没有工业设计相关的？」
- 打破了此前按常见域名猜 feed 路径的窄范围方式：下载并解析公开中文 RSS / OPML 清单（tidings、xluotong/chinese-rss-feeds、awesome-blogCN-feeds、AndyBoWu/rss），去重得 949 个唯一源、843 个直连候选，批量实抓验证得到 **381 个中文可用源**（`/tmp/opml_live.json`）；再按生活文化关键词与全文量筛出 149 个，精选 16 个用真实 `RssParser` / `RssSites` / `RssLayout.apply` 管线复核，并对入选源连续两次实抓确认稳定性与时效性。
- 新增 4 个机构级、全文完整、排版干净的「生活文化」源（`RssRecommends.java`，总数 26 → 30，5 个分类不变，生活文化 5 → 9）：
  - 游研社 `https://www.yystv.cn/rss/feed`（12 条、12/12 全文带图，1498–3554 字，含 1 条视频卡片；v7.2ba 曾因试探了错误路径误记为 468，本次定位到正确 feed 地址）。
  - 理想生活实验室 `https://www.toodaylab.com/feed`（20 条、20/20 全文带图，754–6279 字）。
  - indienova 独立精神 `https://indienova.com/feed/`（10 条、9/10 全文带图，2151–13930 字，含 3 条视频卡片）。
  - 摄影世界 `https://www.photoworld.com.cn/feed`（10 条、10/10 全文带图，2281–3919 字、每篇 9–12 图）。
- 按「宁缺毋滥」淘汰的候选（记录原因）：
  - 短摘要 / 空正文：书伴、Tripper Press、中新网文化、卢昌海、叉息的空中咖啡馆。
  - 主题不符：36氪、人人都是产品经理、土豆不好吃、宇宙的心弦、Tw93 Blog（个人博客）。
  - 排版 / 体积不达标：ArchDaily 中文（feed 17/24 为短摘要，文章页需强制全文抓取且含 `translation missing`、引用样板、「你知道吗」推广与 41–45 张图）、赫赫文王（6/10 短摘要及巨大表格）。
- 工业设计方向专项复核（回应用户追问）：381 个中文可用源中无独立工业设计源；定向探测优设（仅 1 条旧文）、站酷 / 普象 / 设计癖 / 金点设计奖 / 设计邦中文（均无有效条目）亦无可用中文工业设计 RSS。中文最接近的是本次新增的「理想生活实验室」以及已在榜的「少数派 / 数字尾巴 / 异次元软件世界」。英文工业设计源 Core77 / Dezeen / Yanko Design / designboom / Design Milk 均日更、全文、排版干净，已通过真实管线复核，是否加入待用户确认（推荐列表目前定位为国内中文源）。
- 验证：
  - Unit50 **pass=1597 fail=0**（`testV72ak` / `testV72az` / `testV72ba` 总数断言同步为 30；新增 `testV72bb` 8 条：清单 5 组 30 源 / 每组 ≥3 且生活文化 9 源 / 4 个新源分类与描述 / 淘汰源未混入 / 4 个新源真实 `RssParser` + `RssLayout` 渲染）。
  - 模拟器 rss35（API 35）：「订阅管理 → ＋ → 精选推荐 → 生活文化」正确显示 4 个新源与描述；UI 订阅「游研社」拉取 12 篇、打开首篇全文与排版正常；订阅「摄影世界」拉取 10 篇、打开首篇标题/署名/正文/圆角配图均正常；测试后已删除两条测试订阅及其文章；`FATAL EXCEPTION` 0。
- 截图 10 张：`work/shots/v72bb/` 与 `smartisan-reader-rss/screenshots/v72bb/`（`00_main` / `01_manage` / `02_recommends_tech` / `03_recommends_life_top` / `04_recommends_life_new` / `05_yystv_feed` / `06_yystv_article` / `07_add_photoworld` / `08_photoworld_feed` / `09_photoworld_article`）。
- 源码同步：`RssRecommends.java` 已同步仓库工作区；两份 `eval/report.md` 新增本节。
- 产物三处同步（`work/build/rss_signed_v72bb.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,065,338 字节，sha1 `61535989684eeed254056d3a353a6ac738576421`，sha256 `7e65b4c9edf7b2bb40645dc9e2013d82ca1fe063b5c89fdbc0f2d4138425cb21`，版本仍 `6.0.1 / 3084`）；按默认约定未升版本号、未提交、未推送。

## 一百一十八、v7.2ba 新增一批国内优质推荐订阅源与无封面视频播放按钮修复（2026-12-29）

- 用户请求：「再添加一批国内的优质内容源吧，同样要复核规范」。
- 复核规范（沿用 v7.2ak/v7.2az）：候选源逐一实抓（多次验证稳定性）→ 真实 `RssParser` / `RssSites` / `RssFetcher.extractArticle` / `RssLayout.apply` 管线体检（每源前 3 篇）→ 检查全文长度、图片、重复标题/段落、空标签、超大 data URI、视频与分类语义；入选源必须 https、描述准确、分类一致、无重复地址、每组 ≥3 个源。
- 体检淘汰的候选（记录原因）：新浪科技（停更旧闻、仅 139 字摘要）、SegmentFault（问答社区、多条仅 29 字）、Kubernetes 中文（124 字固定摘要、停更）、豆瓣电影/读书/音乐（feed 仅封面与打分，正文在 Draft.js JSON 截断片段且文章页反爬/仅 180 字摘要）、科学空间（feed 摘要 301–688 字且文章页 403）、36氪（feed 地址多数返回 HTML 页面、偶发可用不稳定）、游研社（468）、极客公园（403）、果壳/第一财经/华尔街见闻/优设/站酷等（无公开可用 RSS 或反爬）。
- 新增 8 个通过的优质源（`RssRecommends.java`，总数 18 → 26，5 个分类不变）：
  - 科技数码：超能网 `https://www.expreview.com/feed`（硬件评测，30 条、485–897 字摘要带图）、雷锋网 `https://www.leiphone.com/feed`（AI 与科技产业，20 条、全文 6000+ 字带图）。
  - 编程技术：美团技术团队 `https://tech.meituan.com/feed/`（10 条、全文 5000–7200 字带图）、有赞技术 `https://tech.youzan.com/rss/`（15 条、全文 3800–14900 字带图）、JavaGuide `https://javaguide.cn/rss.xml`（100 条、Java 后端与系统设计）、张鑫旭 `https://www.zhangxinxu.com/wordpress/feed/`（5 条、前端/CSS 全文笔记）。
  - 生活文化：游戏陀螺 `https://www.youxituoluo.com/feed`（游戏产业，30 条、全文 3300–4500 字带图与视频卡片）、知识分子 `https://www.zhishifenzi.com/rss`（科学人文，20 条、全文 3300–9100 字）。
- 顺带修复新增源暴露的既有缺陷：游戏陀螺等无封面视频卡片的纯 CSS 播放圆盘 `<span class="rss-video-play"></span>` 被 `RssLayout` 最终空标签清理误删（只显示黑底与「视频」标签）。已在空元素清理中保护 `.rss-video-play`，卡片恢复中央播放三角。
- 验证：
  - Unit50 **pass=1589 fail=0**（`testV72ak` 总数断言同步为 26；新增 `testV72ba` 7 条：清单 5 组 26 源 / 每组 ≥3 / 8 个新源分类与描述 / 淘汰源未混入 / 无封面视频卡片保留播放按钮）。
  - 模拟器 rss35：「添加订阅 → 精选推荐」三个分类均正确显示 8 个新源与描述；UI 订阅「游戏陀螺」成功并拉取 30 篇，打开文章排版正常，无封面视频卡片中央播放三角正常显示；订阅 JavaGuide（100 篇）与美团技术团队（10 篇）后下拉刷新均成功拉取，文章排版清晰、无重复标题/段落；`FATAL EXCEPTION` 0；测试后已删除测试订阅与文章、恢复 `theme_mode=light` 并关闭模拟器。
- 截图 8 张：`work/shots/v72ba/` 与 `smartisan-reader-rss/screenshots/v72ba/`（`01_recommends_tech_light` / `02_recommends_code_light` / `03_recommends_life_light` / `04_subscribe_editor_gamegyro` / `05_gamegyro_article_light` / `06_gamegyro_video_play_disc_fixed` / `07_javaguide_article_light` / `08_meituan_article_light`）。
- 源码同步：`RssRecommends.java`、`RssLayout.java` 已同步仓库工作区；两份 `eval/report.md` 新增本节。
- 产物三处同步（`work/build/rss_signed_v72ba.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,061,242 字节，sha1 `634c385a02c2be742de22adb14add4a652d8bf77`，sha256 `789d00ce31377d3c7bb15161590da6281c82a0539d3e7d7835e0248ad9b22436`，版本仍 `6.0.1 / 3084`）；按默认约定未升版本号、未提交、未推送。

## 一百一十七、v7.2az 推荐订阅源全量体检与适配优化（2026-12-29）

- 用户请求：「检查一下所有 推荐订阅源 看有没有需要优化添加支持的，处理一下」。
- 全量体检：对 `RssRecommends` 的 18 个推荐源逐一实抓 RSS/Atom，并用真实 `RssParser` / `RssSites` / `RssGcores` / `RssOschina` / `RssFetcher.extractArticle` / `RssLayout.apply` 走完整流程（每源前 3 篇），检查条目数、全文获取、重复标题/段落、图片、data URI、视频与营销样板。
- 发现与处理：
  1. **什么值得买订阅源失效**：`https://post.smzdm.com/feed/` 及所有 smzdm 地址均返回 202 + 瑞数 JS 探测页（`probe.js`），订阅后 0 篇文章。已将推荐列表中的「什么值得买」替换为「异次元软件世界」`https://feed.iplaysoft.com/`（生活文化，稳定 30 条、自带摘要且可抓全文），保留 `RssSites` 对 smzdm 文章页的既有适配不破坏旧测试。
  2. **量子位超大内联 base64 图**：`qbitai` 某篇早报在正文内嵌 6 张 `data:image/png;base64` 图（其中单张 2.4MB），导致 `extractArticle` 提取结果 2.47MB、`RssLayout.apply` 渲染 1.40MB。已在 `RssFetcher.extractArticle` 与 `RssLayout.normalizeImages` 双处剔除长度 > 65536 字符的超大 `data:` URI 图（保留小图标/雪碧图，父 `figure` 空则一并删除），该文数据库正文由 2,468,573 字节降至 45,073 字节，渲染 HTML 由 1,403,827 降至 44,231 字节。
  3. **量子位模板营销尾巴**：扩展 `RssSites.cleanQbitai`，移除 `.line_font` 版权条及「一键三连」「欢迎在评论区留下你的想法」「— 完 —」「点亮星标」「科技前沿进展每日见」等短营销段。
  4. **正文裸视频页链接支持页内播放**：扩展 `RssVideo.clickJs()` 点击委托，正文中指向 B 站（BV/av）、YouTube、腾讯、优酷、Vimeo 及机核 `/videos/<id>` 的裸链接点击后就地替换为 `.rss-video` 卡片并直接页内播放（机核走 `resolveGcores` 异步解析，失败则恢复原链接）；覆盖开源中国等仅在正文给出视频链接的推荐源。
- 其余 16 个源体检结果：虎嗅、钛媒体、界面新闻、奇客 Solidot、小众软件、开源中国、阮一峰、InfoQ、掘金、博客园、机核、月光博客、少数派、爱范儿、IT之家、数字尾巴均可正常解析，抽样文章无重复标题/段落、无残留空 `<source>`；开源中国走 `RssOschina.fetchHtml`、机核走 `RssGcores.fetchHtml` 结构化正文；全文抓取型源（少数派、量子位、InfoQ、掘金、博客园）均触发并成功补全。
- 验证：
  - Unit50 **pass=1582 fail=0**（新增 `testV72az` 7 条：推荐清单有效性与替换、超大 data URI 渲染剔除、量子位营销尾清理、裸视频链接转换、extractArticle 源头剔除；校验 JS 语法 `node --check` 通过）。
  - 模拟器 rss35：「添加订阅 → 生活文化」显示「异次元软件世界」，订阅后成功拉取 30 篇文章且排版正常；量子位问题文章抓全文后数据库正文 45,073 字节、页面无营销尾巴与重复；开源中国文章点击正文 B 站裸链接就地展开 B 站内联播放器；机核文章点击主视频卡片与底部「跳转下集」裸链接均页内播放（阿里云 H5 播放器）；爱范儿直链视频回归正常；`FATAL EXCEPTION` 0，测试后已恢复 `theme_mode=light`、清除测试订阅与临时文章并关闭模拟器。
- 截图 8 张：`work/shots/v72az/` 与 `smartisan-reader-rss/screenshots/v72az/`（`01_recommends_life_light` / `02_iplaysoft_subscribe_dialog` / `03_iplaysoft_article_light` / `04_qbitai_article_light` / `05_oschina_bili_inline_light` / `06_gcores_inline_light` / `07_gcores_bare_link_inline_light` / `08_ifanr_inline_regression_light`）。
- 源码同步：`RssRecommends.java`、`RssFetcher.java`、`RssLayout.java`、`RssSites.java`、`RssVideo.java` 已同步仓库工作区；两份 `eval/report.md` 新增本节。
- 产物三处同步（`work/build/rss_signed_v72az.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,061,242 字节，sha1 `c5bedaf13276c6ff0de26f7e06a977d19f4516ca`，sha256 `38b132efb21ad048c52b7ad01aae151855d304685b9d337173bbec864f4ed2e1`，版本仍 `6.0.1 / 3084`）；按默认约定未升版本号、未提交、未推送。

## 一百一十六、v7.2ay 机核视频页内播放（阿里云 VOD play-auth + H5 播放器）（2026-12-29）

- 用户追问：「就适配了爱范儿吗？」并给出机核视频文章《科隆在场》：变局中的游戏创作者｜上集（`https://www.gcores.com/videos/224116`）——即要求机核视频页也能在阅读页内直接播放，而不是跳全屏。
- 现状与方案：机核 `/videos/<id>` 的视频不是普通 mp4/m3u8，而是阿里云 VOD 私有加密资源（JSON:API 只有 `vod-file-id`，`/medias/protected/videos/<id>/play-auth` 返回 `play-auth` 令牌），无法用 `<video>` 直链播放，也不能作为普通视频页 iframe 嵌入（官方无 embed 路由，页面是完整 SPA）。方案：原生侧在后台线程拉取 `vid + play-auth`，回调给页面脚本，在视频卡片内用 `srcdoc` iframe 加载阿里云官方 H5 播放器（`g.alicdn.com/de/prismplayer/2.13.2/aliplayer-min.js` + CSS，`vid/playauth/useH5Prism/encryptType:1/autoplay`）就地播放；失败或令牌异常时仍自动兜底打开全屏 `RssVideoActivity` 页面播放器。
- 修改：
  - `RssGcores.java`：新增 `inlineAuth(String pageUrl)`（仅 `/videos/<id>`）：`fetchApi(videos/<id>/media)` 取 `vod-file-id` → `fetchJson(medias/protected/videos/<id>/play-auth)` 取 `play-auth` 与 `cover-url` → 返回 `{"vid","playauth","cover"}` JSON，失败返回空串。
  - `RssVideo.java`：`clickJs()` 扩展——`isGcores(u)` 命中 `page` 卡片时置 `data-rss-resolving` 令牌、标签改「加载中…」并调用桥 `resolveGcores(u, tok)`；全局 `window.RssVideoInline.resolve/fail` 接收结果：成功用 `gdoc(d)` 生成含阿里云播放器的 srcdoc 文档并 `openFrame`（复用内联 iframe 容器与「全屏」「×」按钮），失败 `restore` 后回退 `playVideo`；抽出 `addBtns/openFrame` 供 direct/embed/gcores 共用。
  - `RssArticleActivity.java`（`ScrollBridge`）与 `RssFragment.java`（`LandReaderBridge`）：新增 `@JavascriptInterface resolveGcores(url, token)`，后台线程调用 `RssGcores.inlineAuth`，UI 线程通过 `evaluateJavascript`（API<19 回退 `loadUrl("javascript:")`）回调 `window.RssVideoInline.resolve/fail`。
- 验证：
  - Unit50 **pass=1575 fail=0**（新增 `testV72ay` 6 条：机核适配器取 vid/play-auth、点击脚本异步解析与 `data-rss-resolving`、srcdoc 阿里云 H5 播放器配置、失败兜底 `playVideo`、竖屏/横屏桥 `resolveGcores`；同步更新 `testV72ax` 中 page 分支断言）。
  - 模拟器 rss35：打开机核《科隆在场》上集（文章 id 1666）→ 点击卡片：卡片内直接播放（进度 00:07 / 10:48，阿里云 H5 控件：暂停、音量、设置、进度条、全屏图标可用）；「×」停止并恢复封面卡片；「全屏」进入 `RssVideoActivity` 页面播放；横屏全屏分页阅读器第 1/2 页点击卡片同样页内播放且不翻页；`FATAL EXCEPTION` 0；测试后恢复竖屏并关闭模拟器。
- 截图 5 张：`work/shots/v72ay/` 与 `smartisan-reader-rss/screenshots/v72ay/`（`01_gcores_article_card_light` / `02_gcores_inline_playing_light` / `03_gcores_inline_closed_restored` / `04_gcores_inline_fullscreen_button` / `05_gcores_landscape_paged_inline`）。
- 源码同步：`RssGcores.java`、`RssVideo.java`、`RssArticleActivity.java`、`RssFragment.java` 已同步仓库工作区；两份 `eval/report.md` 新增本节。
- 产物三处同步（`work/build/rss_signed_v72ay.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,061,242 字节，sha1 `282c5a15451058eb977edf9525f56c305051d9c9`，sha256 `86495d43e0a04d3f14f9fb98bd2ff27aebe604bb187d127301b9554a30c5d6ed`，版本仍 `6.0.1 / 3084`）；按默认约定未升版本号、未提交、未推送。

## 一百一十五、v7.2ax Engadget 文章重复修复与阅读页内联视频播放（2026-12-28）

- 用户反馈：①「How to stop the endless spinning wheel on your MacBook Pro」这篇 Engadget 订阅源文章有重复现象；②「另外不能直接在阅读页面直接播放视频吗？跳转体验有点差」。
- 根因（三个叠加问题）：
  1. Engadget 封面/首图同图异名：订阅源 enclosure / `media:thumbnail` 为 `.../l-intro-<id>.jpg`（大图变体），正文首图为 `.../intro-<id>.jpg`，`RssLayout.imageStem` 只剥扩展名与尺寸后缀、未处理 `l-` 前缀，`sameImageUrl` 判为不同图 → 顶部出现 `figure.rss-cover`（l-intro）与正文首图（intro）两张同画面图；正文 `<figure><source></source><source></source><img/></figure>` 还残留空 `<source>` 占位。
  2. 构建/运行时 jsoup 版本错配（真机清理被静默中断）：构建与单测的 classpath 把新版 `jsoup.jar` 排在前，javac 针对新版 `Elements.get(int)` 返回 `Element` 的协变重载生成调用；真机 `classes2.dex` 里是旧版 jsoup（无该重载），`RssLayout.cleanup` 在 4a 处 `top.get(i)` 抛 `NoSuchMethodError`，被 `apply()` 的 `try/catch (Throwable ignored)` 吞掉 → 4a 之后的重复标题、正文署名、meta、空标签清理等步骤在真机上全部没有执行，所以应用内文章仍显示正文 `<h1>` 重复标题和残留「By」。
  3. 机核视频文章封面与视频卡片海报同图：封面逻辑跳过视频卡片内 `img`，找不到目标后另插一张 `figure.rss-cover`，与卡片海报形成两张相同图片。
- 修改：
  - `RssLayout.java`：`imageStem` 增加 Engadget 大图变体前缀归一（`^l-` 且余下 ≥12 字符才剥），尺寸/变体后缀补充 `[._-](sm|md|lg|xl)`；`sameImageUrl` 因而把 `l-intro-…` 与 `intro-…`（含 `.sm.webp` 变体）判为同图，封面归一到正文首图并移除重复图；最终 tidy 移除无 `src` 的 `<source>/<track>` 空标签；`markRoles` 封面步骤记录「封面已在视频卡片海报中」（`coverInVideo`），命中时不再额外插入封面图；CSS 新增内联播放器样式（`.rss-video.rss-video-active`、`.rss-inline-wrap/video/frame/btn/close/full`，16:9 卡片内铺满、黑底、`object-fit:contain`、右上角半透明胶囊「全屏」「×」）。
  - `RssVideo.java`：`clickJs()` 重写为「先页内播放、失败/未知视频页再兜底跳转」：direct → 卡片内展开 `<video controls autoplay playsinline poster>`；embed → 卡片内展开 `<iframe allowfullscreen allow="autoplay; fullscreen; encrypted-media; picture-in-picture">`；page → 将 B 站（BV/av）、YouTube（watch/youtu.be/shorts/live）、腾讯（x/page、x/cover）、优酷、Vimeo 视频页链接转换为对应内嵌播放器 URL 后页内播放；机核等未知视频页保留原 `playVideo` 全屏兜底；「×」停止并释放媒体、恢复封面卡片；「全屏」按钮调用桥打开 `RssVideoActivity` 全屏播放。
  - `RssArticleActivity.java`、`RssFragment.java`：文章 WebView（竖屏阅读页与横屏三栏/分页阅读器）设置 `setMediaPlaybackRequiresUserGesture(false)`，使卡片点击后内联播放器自动开始播放。
  - 构建与测试环境对齐真机：`/tmp/v46jars/jsoup-runtime.jar`（取 `classes2.jar` 旧版 jsoup 类 + 实体资源），`/tmp/rununit.sh`、`/tmp/build50b.sh` 改用该 jar，避免再次编译出真机不存在的方法引用。
- 验证：
  - Unit50 **pass=1569 fail=0**（新增 `testV72ax`：`imageStem` 归一源码断言、Engadget `l-intro`/`intro`/`.sm.webp` 归并为单图、不同 gallery 图不误并、短 `l-` 名不误并、空 `<source>` 清除、内联 JS/CSS/WebView 设置、机核封面与视频卡片海报同图不重复且不同封面仍保留；适配 6 条旧断言到真机旧版 jsoup 序列化输出：`<img ...>` 无自闭合斜杠、`class="rss-cap"` 无前导空格）。
  - 模拟器 rss35（API 35）：刷新 Engadget 订阅源（20 篇）后打开目标文章：封面只出现一次、无重复正文标题、无残留「By」、无 `<source>`；爱范儿直链文章（1304）卡片点击后页内展开视频并自动播放（00:09/01:00 原生控件可用）、「×」恢复封面卡片、「全屏」进入 `RssVideoActivity` 正常播放；爱范儿腾讯视频 embed（880）卡片点击后页内 iframe 播放（贴片广告后正片）；机核视频页文章（1680）封面与卡片合并为一张卡片、点击走全屏页面播放兜底；横屏全屏分页阅读器第 17/22 页点卡片页内播放且不翻页；深色主题（`theme_mode=dark`）内联播放正常；抽检少数派文章（1243）排版正常；`FATAL EXCEPTION` 0；测试后 `theme_mode` 已恢复 `light`，模拟器已关闭。
- 截图 8 张：`work/shots/v72ax/` 与 `smartisan-reader-rss/screenshots/v72ax/`（`01_engadget_fixed_light` / `02_inline_direct_playing_light` / `03_inline_closed_card_restored` / `04_inline_embed_tencent_light` / `05_inline_fullscreen_button` / `06_gcores_cover_card_dedup` / `07_landscape_paged_inline_play` / `08_inline_direct_dark`）。
- 源码同步：`RssLayout.java`、`RssVideo.java`、`RssArticleActivity.java`、`RssFragment.java` 已同步仓库工作区；两份 `eval/report.md` 新增本节。
- 产物三处同步（`work/build/rss_signed_v72ax.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,061,242 字节，sha1 `3641a072fc8aa108c72af34d60b00dd6b0b17ec7`，sha256 `cf7a453d291b45ecdf5897b1b94e74859cf4bcc311782c138583bc993c2fdff8`，版本仍 `6.0.1 / 3084`）；按默认约定未升版本号、未提交、未推送。

## 一百一十四、v7.2aw 文章视频播放支持与播放器主题化（2026-12-28）

- 用户请求：「有一些文章是视频内容，有没有可能支持一下播放？」，随后补充「注意视频播放器的交互元件风格也要适配界面风格」。
- 现状与方案：
  - 订阅源里的视频有四种形态：WordPress 的 `<video poster><source src=*.mp4>` 且常与 `<enclosure type="video/mp4">` 重复（爱范儿）；只有 enclosure / `media:content` 没有内联视频；第三方播放器 `<iframe>`（腾讯视频 `v.qq.com/txp/iframe/player.html`、YouTube、哔哩哔哩）；视频页链接（机核 `/videos/<id>`、B 站、YouTube、腾讯、优酷、Vimeo、西瓜、抖音）。原解析白名单会剥掉 `<video>` 的 src/poster、丢弃 iframe，`RssLayout.fallbackMedia` 只留不可播放的 `.rss-media` 占位。
  - 机核视频页 JSON:API 只有 `content/thumb/desc`，`/media` 返回加密播放资源（需阿里云播放器 SDK），拿不到直链；改为用应用内 WebView 加载原页面播放。
  - 统一为「视频卡片」：解析阶段把上述形态归一为 `div.rss-video[data-rss-video][data-rss-poster][data-rss-kind=direct|embed|page][data-rss-label]`，文章 WebView 不内嵌任何远程播放器；点击由注入脚本调用原生桥打开全屏播放器。
- 修改：
  - 新增 `RssVideo.java`（public 工具类，纯 JVM 可测）：`isHttp/absUrl/normKey/isPlayable/videoSource/embedInfo/isVideoPageUrl/pageLabel/cardElement/cardHtml/clickJs`；`clickJs()` 幂等注册捕获阶段点击委托，命中卡片 `preventDefault/stopPropagation` 后调 `(window.RssReader||window.RssScrollBridge).playVideo(u,p,l,k)`。
  - `RssParser.java`：白名单 `div` 保留 `data-rss-video/data-rss-poster/data-rss-kind/data-rss-label`；`convertVideoNodes` 将 `<video>`（src→source→a[href]）转 direct 卡片、已知播放器 iframe 转 embed 卡片、未知 iframe 仍丢弃、无源 `<video>` 丢弃；新增 `videoEnclosures`（`enclosure` / `media:content` / Atom `link[rel=enclosure]`，按 `normKey` 去重）与 `addVideoCards`（正文已有同 URL 卡片不重复插入，多余附件倒序前置；视频页链接且正文无 page 卡片时最前插 page 卡片）。
  - `RssLayout.java`：新增 `inVideoCard`，封面选取/同源去重/垃圾图清理/`canonicalizeHtml`/图注/重复图等循环跳过卡片内 `img`；顶部扫描跳过 `.rss-video`；`fallbackMedia` 将残留 `<video>` 转卡片（无源移除）；新增 `.rss-video` 卡片样式（16:9 圆角 12px 黑底、封面铺满、56px 播放圆盘 `rgba(0,0,0,.44)` + `inset 0 0 0 1px rgba(255,255,255,.35)` 细描边、左下角标签胶囊）；`detectContentType` 对 `.rss-video` 计 `scoreVideo += 3`。
  - `RssTranslate.java`：卡片及卡片内文本不参与翻译（`data-tr` 不打在卡片上）。
  - `RssGcores.java`：`URL_RE` 扩展 `(articles|radios|videos)`；`fetchHtml` 命中视频页走 `renderVideo`（Draft.js 正文或 `desc` 兜底，前置「机核视频」page 卡片）。
  - `RssArticleActivity.java` / `RssLandscapeArticle.java`：模板末尾注入 `RssVideo.clickJs()`；`ScrollBridge.playVideo` 打开播放器；`RssFragment.LandReaderBridge.playVideo` 横屏三栏同样桥接；`RssLandscapeReader` 分页脚本 `onEnd` 命中 `.rss-video` 时直接返回，点卡片不再同时切换菜单。
  - 新增 `RssVideoActivity.java`（`extends Activity`，全屏沉浸、黑底、`FLAG_KEEP_SCREEN_ON`、刘海安全区 padding）：直链模式 `TextureView + MediaPlayer`（自动播放、暂停/继续、SeekBar 拖动、缓冲/渲染态加载圈、播完停在末尾并可重播、音频焦点暂停、错误重试/浏览器打开、旋转不销毁 surface 并等比适配）；embed/page 模式视频 WebView（JS/DOM storage/第三方 cookie、`setMediaPlaybackRequiresUserGesture(false)`、`WebChromeClient.onShowCustomView/onHideCustomView` 支持网页全屏、同站导航留 WebView、异站按模式外开浏览器或拦截、顶栏「浏览器打开」）。两份 `AndroidManifest.xml` 注册 `RssVideoActivity`（`exported=false`、`hardwareAccelerated=true`、`screenOrientation="user"`、`Theme.Black.NoTitleBar.Fullscreen`）。
  - 主题化（应用设计语言适配）：`night = RssColors.isNight(this)`；网页播放器顶栏改为应用标题栏样式（`titleBarBg` 底色 + `divider` 细线 + `titleBarText` 返回/标题 + `accentText` 的「浏览器打开」+ 按压态 8dp 圆角底）；错误态改为应用对话框卡片（`dialogBg` 14dp 圆角 + `divider` 细描边 + `dialogTitle` 文案，主按钮 `accent`/`accentPressed` 8dp 圆角白字、次按钮 `dialogInputBg`/`dialogItemPressed`）；播放器圆钮（返回、中央播放、左下播放/暂停）改用 `sheetCloseFill/sheetCloseRing` 半透明墨色圆盘 + 细描边（与应用封面关闭圆钮同配方，含按压态）；进度条与加载圈用夜间强调文字色 `DARK_ACCENT_TEXT`（黑底在两种主题下均可读）；去除按钮焦点高亮；准备阶段只显示封面 + 加载圈，`onPrepared` 后才显示控制条。
- 验证：
  - Unit50 **pass=1554 fail=0**（新增 `testV72aw`：RssVideo 可播放/视频页/iframe 识别与卡片标记、点击脚本委托桥、`sanitize` 视频与腾讯/YouTube iframe 转卡片且未知 iframe 仍丢弃、feed 内联视频与重复 enclosure 只留一张卡、仅 enclosure / Atom enclosure / 视频页链接前置卡片、普通文章无卡片、`RssGcores.renderVideo` 卡片 + 正文与 desc 兜底、`RssLayout.apply` 保留卡片且海报只出现在卡片内、CSS 含卡片与圆盘细描边、`detectContentType` 计为 video、翻译跳过卡片、竖屏/横屏桥与分页脚本、播放器源码与两份清单注册、主题令牌断言；同步更新 3 条旧断言：无源 `<video>` 不再保留占位、CSS 不再含 `border-radius:0 !important`、机核 videos URL 改为匹配）。
  - 模拟器 rss35（API 35，WebView 124，1080×2400@420 / 2400×1080）：下拉刷新后新解析出 5 篇带卡片文章（爱范儿直链 7 段 mp4、爱范儿腾讯视频 iframe、机核视频页 3 篇）；直链：卡片（浅/深主题）→ 加载圈 → 自动播放（01:00）→ 暂停/继续、拖动到 00:43、播完停在 01:02 且可重播、横竖屏旋转保持播放、返回文章停在原位；embed：腾讯视频 iframe 加载并播放正片（含贴片广告后正片）；page：机核视频页加载并播放，网页全屏按钮进入全屏、返回恢复页面；横屏全屏分页阅读器第 2 页点卡片直接进播放器且不切换菜单；深色主题（`theme_mode=dark`）下网页顶栏、直链控件、错误卡片均为深色令牌；临时把首个视频链接替换为失效地址验证错误卡片（应用对话框样式），测试后恢复数据库内容与 `theme_mode=light`；`FATAL EXCEPTION` 0。
  - 过程中修复：`setVideoScalingMode` 在 MediaPlayer Idle 状态调用抛 `IllegalStateException`（`MediaPlayerNative: invoke failed: wrong state 1`）导致直接报错 → 移到 `onPrepared`；播完后 `tick` 读到复位位置 → `tick` 增加 `completed` 保护，完成时进度置满、时间显示总时长；圆钮出现系统焦点蓝圈 → 移除 `setFocusable` 与 focused 态。
- 截图 15 张：`work/shots/v72aw/` 与 `smartisan-reader-rss/screenshots/v72aw/`（`01_article_card_light` / `02_article_card_dark` / `03_direct_loading` / `04_direct_playing_light` / `05_direct_paused_light` / `06_direct_landscape` / `07_direct_playing_dark` / `08_embed_tencent_light` / `09_embed_tencent_dark` / `10_embed_tencent_playing` / `11_page_gcores_light` / `12_page_gcores_fullscreen` / `13_error_card_dark` / `14_landscape_reader_card` / `15_landscape_reader_player`）。
- 源码同步：`RssVideo.java`、`RssVideoActivity.java`（新增）与 `RssParser.java`、`RssLayout.java`、`RssTranslate.java`、`RssGcores.java`、`RssArticleActivity.java`、`RssLandscapeArticle.java`、`RssFragment.java`、`RssLandscapeReader.java` 已同步仓库工作区；两份 `AndroidManifest.xml`（`apktool_full/` 与 `overlay/`）同步注册 `RssVideoActivity`。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v72aw.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,057,146 字节，sha1 `6e85f18802af54dacfb8a4e2acb13d213848cdd4`，sha256 `57f0b8a089b46793b338fc5913933bd6a3637fc9329913f88ccc6ad509988157`，版本仍 `6.0.1 / 3084`）；按默认约定未升版本号、未提交、未推送。

## 一百二十七、v6.0.2（3085）发布汇总与 GitHub 同步（2026-12-29）

- 用户请求：「打包上传吧」——按项目发版约定升级版本号并发布 GitHub Release。
- 版本升级：`6.0.1 / 3084` → `6.0.2 / 3085`，五处同步（`RssSettingsActivity` 7 处、`RssUpdate.CURRENT_VERSION`、`apktool_full/apktool.yml`、`apktool_full/AndroidManifest.xml` 与 `overlay/AndroidManifest.xml` platformBuild、`overlay/apktool.yml`、`eval/Compare.java` 标签）；Unit50 版本断言同步（更新检查的 newer 基准前移为 v6.0.3），**pass=1688 fail=0**。
- 合并内容：v7.2aw–v7.2bj 共 20 个本地迭代，核心为文章视频播放与主题化、阅读页内联播放（机核 / IGN / 少数派）、通用 `RssVideoExtract` 层、推荐源扩充与排版细节优化（详见「一百一十四」至「一百二十六」节及 `CHANGELOG.md`）。
- 产物：`rss_signed_v602.apk` 20,073,530 字节，sha1 `7b830552990d8818a2681cb2d56f4d34d399f43a`，sha256 `70a1dd57aa0e0b888c17e57191dba83bab2b34d892a40a376cb9cdd93539fdbf`；aapt 校验 `versionCode=3085 / versionName=6.0.2`；apksigner v1/v2 均通过，证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 与历史版本一致；三处 APK 一致（`work/build/rss_signed_v602.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`）。
- 模拟器 rss35（API 35）：安装 v6.0.2，设置页关于卡片显示「版本 6.0.2」，`FATAL EXCEPTION` 0；截图 `screenshots/v602/phone_light_01_settings_version_602.png`。
- 仓库同步：源码镜像、两份 `AndroidManifest.xml` / `apktool.yml`、CHANGELOG v6.0.2 条目、README 徽章 / 下载名 / 差异表 / 版本历史、eval/README 索引、截图 `screenshots/v72aw`–`screenshots/v72bj` 与 `screenshots/v602`。

- GitHub 同步：release 提交 `328bd7b` + tag `v6.0.2` 已推送；Release v6.0.2（Latest，`v6.0.2 · 锤子阅读 RSS 版（3085）`）已发布，资产 `smartisan-reader-rss-6.0.2.apk` 回下校验 sha256 `70a1dd57aa0e0b888c17e57191dba83bab2b34d892a40a376cb9cdd93539fdbf` 一致；地址 https://github.com/BBBBQAQ/smartisan-reader-rss/releases/tag/v6.0.2

## 一百一十三、v6.0.1（3084）发布汇总与 GitHub 同步（2026-12-28）

- 用户要求「上传更新吧」。版本 6.0.0/3083 → 6.0.1/3084（五处同步：`RssSettingsActivity` 7 处、`RssUpdate.CURRENT_VERSION`、`apktool_full/apktool.yml`、`AndroidManifest.xml` platformBuild、`eval/Compare.java` 标签；overlay 清单与 `apktool.yml` 同步）；Unit50 版本断言同步（含 `isNewer` 用例），**pass=1492 fail=0**。
- 合并 v7.2ar–v7.2av：旋转流畅化与横屏主题 PixelCopy 溶解过渡、横屏字号 / 字体 / 字重实时生效（v7.2ar）；AI 请求 `NoSuchMethodError` 修复（v7.2as）；横竖屏旋转保持阅读位置（v7.2at）；横屏分页封面图圆角丢失修复（v7.2au）；文章全屏旋转方向偶发退出全屏修复（v7.2av）。
- 实测 rss35：设置页显示「版本 6.0.1」，FATAL EXCEPTION 0；旋转矩阵回归（竖↔横 10 轮、反向横屏 6 次、快速折返 9 档、随机 14 轮）均保持全屏。
- 产物三处同步（`work/build/v50test/signed.apk` = `work/build/rss_signed_v601.apk` = 顶层 `锤子阅读-RSS版.apk`，20,040,762 字节，sha1 `db3873b7f546a5923a177c0fb66192e1c3c50fad`，sha256 `b4e2d5112b1b25ffa8f38a27dfcda28ca8bbf9fb8cfed4647c996c5e1b97fc1a`，aapt 3084 / 6.0.1，证书 SHA-1 `2c957481…` 不变）。
- 仓库：release 提交 a0f6317（tag v6.0.1）已推送；Release v6.0.1（Latest，资产 `smartisan-reader-rss-6.0.1.apk`，回下哈希一致）；CHANGELOG / README / eval README / screenshots v72ar–v72av + v601 同步；docs 提交记录本节；两处记忆更新；模拟器参数重置并关闭。

## 一百一十二、v6.0.0（3083）发布汇总与 GitHub 同步（2026-12-27）

- 版本号：`5.6.53 / 3082` → `6.0.0 / 3083`（五处同步：`RssSettingsActivity` 7 处、`RssUpdate.CURRENT_VERSION`、`apktool_full/apktool.yml`、`AndroidManifest.xml` platformBuild、`eval/Compare.java` 标签）；Unit50 版本断言同步（`isNewer` 用例改指向 `v6.0.1` / `v6.1.0`，旧泛化断言改按 6.x），新增 `testV600`，`pass=1471 fail=0`。
- 合并内容（v7.2ah – v7.2aq 本地迭代统一随本版发布）：
  - AI 总结面板（v7.2ah / v7.2ai / v7.2aj）：收起态露出高度压低（竖屏 60→48dp、横屏 45→39dp），展开按内容自适应；展开 / 收起动画优化（阴影几何驱动缓存、不再逐帧模糊与二次布局、渐变矩阵复用）；生成完成后先淡出旧文案再按实测高度柔和展开、新文案淡入上移（横屏同步淡入与曲线）。
  - 添加订阅精选推荐（v7.2ak）：弹窗新增 5 个分类 18 个优质中文 RSS 源（科技数码 / 商业深度 / 极客工具 / 编程技术 / 生活文化），名称 / 简介 / 地址三行条目；一行可横滑分类标签（选中仅文字色 + 细下划线）；无多余引导文案；打开不自动弹键盘；点击走两步订阅（预填编辑窗，未从文件夹进入默认归入推荐分类）；矮屏隐藏区块标题并收紧布局。
  - 推荐源排版优化（v7.2al）：新增 `RssSites` / `RssOschina`，18 个推荐源逐站清理与抓取修复（什么值得买桌面 UA 抓全文、钛媒体推广图与封面、IT之家二维码、少数派声明、博客园标题摘要、数字尾巴 https 大图、月光博客投票栏、Solidot / 阮一峰页脚、虎嗅 / 爱范儿元信息、开源中国接口正文等），按需强制全文抓取。
  - 界面新闻图文（v7.2am）：`_aNNNxNNN` 资产 ID 去重、figure / figcaption 图注、`.summery` 导语转 lede、署名 blockquote 扁平化、作者邮箱清洗为显示名、默认快报品牌卡封面过滤。
  - 添加订阅窗口（v7.2an / v7.2aq）：进入编辑窗返回后窗口不再缩小（`picking` / `settle` 守卫、按可见区域 `visH` 计算缺口、恢复高度并重置 `WRAP_CONTENT`、insets 监听）；横屏所有弹窗统一居中于整屏中央（移除面板内左移偏移，保留竖屏比例宽度）。
  - 订阅管理与推荐预览（v7.2ao / v7.2ap）：长按订阅源改为弹出管理菜单（删除仍走二次确认）；推荐行不加外显按钮，长按弹出「查看主页 / 订阅」，查看主页为只读预览（内存抓取、不写数据库与已读状态、头部「预览 · N 篇文章」、保留刷新、点文章直开）。
- 验证（rss35 API 35）：安装新包后平板 1600×2560@320 横屏设置页与手机 1080×2400 竖屏设置页关于卡片均显示「版本 6.0.0」，`FATAL EXCEPTION` 0；横屏 8 类弹窗居中与推荐长按 / 预览 / 编辑 / 返回等沿用 v7.2an–v7.2aq 实测（见第三十八至四十一节）。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v600.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（20,032,570 字节，sha1 `4af4a5abf81fcb8248712e1c66347adbd1271141`，sha256 `aceb68425b43eb20a730a3b2b936ddd12bb8c1d50636b480c2034692d2f15ae9`，aapt `3083 / 6.0.0`，签名证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变）。
- 仓库同步：`rss_src`（新增 `RssRecommends` / `RssSites` / `RssOschina`，改动 `RssAdapter` / `RssArticleActivity` / `RssDialog` / `RssDialogs` / `RssFeedDialog` / `RssFetcher` / `RssFragment` / `RssLayout` / `RssManageActivity` / `RssParser` / `RssService` / `RssSettingsActivity` / `RssStore` / `RssUpdate`）、overlay（`AndroidManifest.xml`、`apktool.yml`）、eval（`Compare.java`、`README`、`report`）、`CHANGELOG.md`（v6.0.0 条目）、`README.md`（版本徽章 / 下载名 / 差异表 / 亮点 / 源码规模 52 文件约 3.3 万行）、`screenshots/v72ah` – `screenshots/v72aq` 与 `screenshots/v600`（2 张，手机竖屏与平板横屏设置页版本号）。
- GitHub：release 提交 `fb72647`（tag `v6.0.0`）已推送；Release https://github.com/BBBBQAQ/smartisan-reader-rss/releases/tag/v6.0.0 （Latest，资产 `smartisan-reader-rss-6.0.0.apk`，20,032,570 字节，回下 sha1 / sha256 与本地一致）；docs 提交记录本节。

## 一百一十一、v5.6.53（3082）发布汇总与 GitHub 同步（2026-12-26）

- 版本号：`5.6.52 / 3081` → `5.6.53 / 3082`（五处同步：`RssSettingsActivity` 7 处、`RssUpdate.CURRENT_VERSION`、`apktool_full/apktool.yml`、`AndroidManifest.xml` platformBuild、`eval/Compare.java` 标签）；Unit50 版本断言同步（`isNewer` 用例改指向 `v5.6.54`、`!isNewer` 指向 `v5.6.53`），`pass=1342 fail=0`。
- 合并内容：v7.2ag 竖屏 AI 总结卡片阴影修复（见第三十一节）——`PanelShadow` 2D 连续投影补全卡片左右两侧阴影并随卡片拖动 / 展开 / 收起同步。
- 验证（rss35 API 35）：安装新包后打开设置页滚动至底部，关于卡片显示「版本 5.6.53」，`FATAL EXCEPTION` 0；阴影行为沿用 v7.2ag 实测（手机亮 / 深色折叠与展开、下拉收起、横竖屏往返，平板三栏与竖屏）。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v5653.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（20,016,186 字节，sha1 `f34bff813e231f15b41e9b3a5a42c382a3c4f61e`，sha256 `805a7bb15fa224e72f0ab56fcb51aea96999d1ce2a5f286c5c72533b386042e5`，aapt `3082 / 5.6.53`，签名证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变）。
- 仓库同步：`rss_src`（`RssArticleActivity` / `RssSettingsActivity` / `RssUpdate`）、overlay（`AndroidManifest.xml`、`apktool.yml`）、eval（`Compare.java`、`README`、`report`）、`CHANGELOG.md`（v5.6.53 条目）、`README.md`（版本徽章 / 下载名 / 差异表 / 亮点）、`screenshots/v72ag`（8 张）与 `screenshots/v5653`（1 张，设置页版本号）。
- GitHub：release 提交 `370a53a`（tag `v5.6.53`）已推送；Release https://github.com/BBBBQAQ/smartisan-reader-rss/releases/tag/v5.6.53 （Latest，资产 `smartisan-reader-rss-5.6.53.apk`，20,016,186 字节，回下 sha1 / sha256 与本地一致）；docs 提交记录本节。

## 一百一十、v5.6.52（3081）发布汇总与 GitHub 同步：替换并撤下 v5.6.51（2026-12-26）

- 版本号：`5.6.51 / 3080` → `5.6.52 / 3081`（五处同步：`RssSettingsActivity` 7 处、`RssUpdate.CURRENT_VERSION`、`apktool_full/apktool.yml`、`AndroidManifest.xml` platformBuild、`eval/Compare.java` 标签）；Unit50 版本断言同步（`isNewer` 用例指向 `v5.6.53`），`pass=1338 fail=0`。
- 相对 v5.6.51 新增：竖屏文章页右上角「更多 / AI 翻译」图标顺序调换；横屏 AI 总结面板遵循「在文章页显示 AI 总结卡片」总开关（关闭隐藏面板 / 阴影 / 磨砂、停请求、去文章底部内边距，`onResume` 同步设置变化）。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v5652.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（20,016,186 字节，sha1 `f3c0d8dd635519d91166256c10c8989f21dbcd5d`，sha256 `7ce2063ed80c4c7a5016bc211f5ad2ab7bf2d0c4ebc9db77ce2052951187f49d`，aapt `3081 / 5.6.52`，四 Activity `screenOrientation=user(0x2)`，签名证书 SHA-1 `2c957481…` 不变）。
- 仓库同步：`rss_src`（`RssArticleActivity` / `RssFragment` / `RssSettingsActivity` / `RssUpdate`）、overlay（`AndroidManifest.xml`、`apktool.yml`）、eval（`Compare.java`、`README`、`report`）、`CHANGELOG.md`（v5.6.52 条目并注明撤下 v5.6.51）、`README.md`（版本徽章 / 下载名 / 差异表 / 亮点）、`screenshots/v72af`（12 张）。
- GitHub：撤下 Release v5.6.51 与远端 tag `v5.6.51`；发布 Release v5.6.52（Latest，资产 `smartisan-reader-rss-5.6.52.apk`，回下校验 sha256 一致）；release 提交与 tag `v5.6.52` 推送，docs 提交记录本节。

## 一百零九、v5.6.51（3080）发布汇总与 GitHub 同步（2026-12-26）

- 版本号：`5.6.50 / 3079` → `5.6.51 / 3080`（五处同步：`RssSettingsActivity` 关于卡片 7 处、`RssUpdate.CURRENT_VERSION`、`apktool_full/apktool.yml`、`AndroidManifest.xml` platformBuild、`eval/Compare.java` 标签）；Unit50 旧版本断言同步更新（`isNewer` 用例改指向 `v5.6.52`）。
- 合并内容（v7.1ag – v7.2ae 本地迭代统一随本版发布）：
  - 横屏多栏与平板适配（v7.2 – v7.2z）：横屏三栏（图标栏 / 竖排分类 / 列表 / 详情）、覆盖式订阅管理与设置面板（自适应宽度、贴边避让挖孔、面板内弹窗保持竖屏比例）、竖屏原版样式分类胶囊列宽自适应、全屏双页分页（跟手翻页、左对齐流式标题、页码）、悬浮工具栏（默认隐藏 / 轻点唤出 / 自动收起）、侧滑与返回键退出全屏、PixelCopy 实帧溶解全屏过渡；手机与平板分级尺寸公式覆盖 2400×1080、2772×1272@560、2520×1680、2560×1600@320。
  - 横屏 AI 与图片（v7.2s – v7.2ab）：横屏 AI 总结面板（普通三栏位于文章下方左右内收 20dp、全屏右半侧下方居中），半露出贴底造型、页面内克隆层实时磨砂 + 原生模糊快照兜底、圆角与投影一体化、与竖屏一致的质感与缓动；横屏 AI 翻译渐进译文与分页重排；共享 `RssImageProxy` 横屏图片代理（Referer / UA / 磁盘缓存），修复少数派等防盗链源；横屏下订阅源主页点文章直接进入全屏阅读。
  - 横竖屏翻译记忆与图标统一（v7.2ad）：`RssArticleActivity.TR_MANUAL_ON` 升级为跨方向共享选择（`sessionTranslateChoice` / `rememberSessionTranslate`），竖屏 `adoptRendered` 与 `onResume` 各分支、横屏 `openArticleInPane` / `toggleLandTranslate` 读写同一记忆；横屏悬浮工具栏图标取消 0.78 缩放并按 1.5dp 描边，与竖屏标题栏 36dp 图标统一。
  - 方向策略与交接稳态（v7.2ac / v7.2ae）：`RssArticleActivity` 支持随设备横竖屏切换并在退出时保持当前方向；四个 Activity 的 `screenOrientation` 最终统一为 `user(0x2)`（忽略 `fullSensor`，尊重系统自动旋转开关、关闭时不切换、避免 180° 倒置）；`RssFragment.displayLandscapeNow()` 以显示 `getRealSize` 判向，修复旋转交接中 pending 文章被旧宿主尺寸误清的竞态。
  - 内容与细节：竖屏 AI 总结面板左右 20dp 内收；深色主题磨砂高光减弱；长按菜单移除「字号」；iui.su「每日分享」源优化（`RssParser.isCounterImage` 过滤访问计数器图片、`extractImage` 跳过计数器图、`tidyMarkup` 清理正文计数器图与空段、`digestSummary` 以日期分节条目生成摘要替代模板）。
- 回归：Unit50 **pass=1335 fail=0**（新增 `testV72ae` 等）；模拟器 rss35（API 35）覆盖横屏手机 / 真机参数 / 平板深浅主题与竖屏回归、重力传感器自动旋转 / 锁定不切换 / 倒置稳定实测，`FATAL EXCEPTION` 0。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v5651.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（20,016,186 字节，sha1 `c43ebe3f74133379316233315226c3579b46f557`，sha256 `dad6e7ef772a0c555b920ddce2fb515b768bdefb418e08e67866cf2b51c0fe40`）；aapt 校验 `3080 / 5.6.51`、`RssArticleActivity screenOrientation=user(0x2)`；签名证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变。
- 仓库同步：`rss_src`（49 个 Java 文件，含新增 `RssLandscape` / `RssLandscapeArticle` / `RssLandscapeReader` / `RssLandscapeGlass` / `RssImageProxy` / `RssSideIcon` / `RssBackCompat`）、overlay（`AndroidManifest.xml` `user` 方向、`apktool.yml` 版本）、eval（`Compare` 标签、`README`、`report`）、`CHANGELOG`（v5.6.51 条目）、`README`（徽章 / 下载名 / 差异表新增横屏与平板一行 / 功能特性新增横屏与平板模式 / 横屏与平板预览 4 张 / 源码规模 / 版本亮点）、`screenshots/v71ag` – `v72ae`（29 组）。
- GitHub 同步：release 提交 `b7ccbff`（tag `v5.6.51`）已推送；Release https://github.com/BBBBQAQ/smartisan-reader-rss/releases/tag/v5.6.51 （Latest，资产 `smartisan-reader-rss-5.6.51.apk`，20,016,186 字节，sha256 `dad6e7ef…` 与本地一致，回下校验一致）；docs 提交记录本节。

## 一百零八、v5.6.50（3079）发布汇总与 GitHub 同步（2026-12-23）

- 版本号：`5.6.49 / 3078` → `5.6.50 / 3079`（五处同步：`RssSettingsActivity` 关于卡片 7 处、`RssUpdate.CURRENT_VERSION`、`apktool_full/apktool.yml`、`AndroidManifest.xml` platformBuild、`eval/Compare.java` 标签）。
- 合并内容（v7.1z – v7.1af 本地迭代统一随本版发布）：
  - v7.1z / v7.1ad 背景条纹底纹再调淡：`drawable-nodpi` / `drawable-night-nodpi` 256×16 双色 8px 硬边无缝瓦片，日 `243/240`、夜 `28/27`。
  - v7.1aa 首页分类栏阴影固定满强度常显，不再淡入；阴影层位于时间线之下，有订阅时静置被列表遮住、下拉刷新头展开才露出，无订阅空态直接可见，不压列表文字与图标。
  - v7.1ab 顶栏阴影浓度：`RssTopShadow` 峰值日 `0.055 → 0.075`、夜 `0.085 → 0.115`，边缘更清晰且无台阶。
  - v7.1ad 顶栏去硬线：移除设置 / 订阅管理 / 文章页 `topDivider`，四处顶栏改纯色 `RssColors.titleBarBg` + 隐藏 `TitleBar` 内部 `shadow_divider`（含 9-patch 底边线），边缘暂由阴影体现。
  - v7.1ae 恢复首页顶栏底部（标签栏上方）2px 发丝线（`shadow_divider` `VISIBLE`）；首页标签栏底部 `line_below_radiogroup` 仍 `GONE`。
  - v7.1af 设置 / 订阅管理 / 文章页在 `RssTopShadow` 之上重新叠加 `topDivider`（`divider_bg`，高 `bar_divider_height`），四处顶栏底部统一 2px 发丝线。
- 回归：Unit50 **pass=1223 fail=0**（新增 `testV71ae` / `testV71af` 等；版本断言同步至 `5.6.50 / 3079`）。模拟器 rss35 浅 / 深两套主题实测：首页、设置、订阅管理、文章页顶栏底 y189–190 均为 2px 发丝线（首页浅 240 / 深 25；设置 210 / 23.5；订阅管理 222.5 / 23.5；文章 227 / 20），发丝线下保留原平滑阴影；首页标签栏底部无发丝线；`FATAL EXCEPTION` 0。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v72.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha1 `74d8b5b5bd61fe814c4094ab61037cc07c948059`，sha256 `3197e82a882634d6c2f4f4b9b00cf132d3569a0ac71f243a600ee18bc704758a`）；aapt 校验 `3079 / 5.6.50`；签名证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变。
- 仓库同步：`rss_src`（`RssFragment` / `RssSystemBars` / `RssTopShadow` / `RssSettingsActivity` / `RssManageActivity` / `RssArticleActivity` / `RssUpdate` 等版本与阴影改动）、overlay（`apktool.yml` / `AndroidManifest.xml` 版本号、`drawable-nodpi` / `drawable-night-nodpi` 底纹）、eval（`Compare` 标签、`README`、`report`）、`CHANGELOG`、`README`、`screenshots/v71z`–`v71af`、`screenshots/v71ad_check`；tag `v5.6.50`，Release v5.6.50。

- GitHub 同步：release 提交 `2e248d8`（tag `v5.6.50`）已推送；Release https://github.com/BBBBQAQ/smartisan-reader-rss/releases/tag/v5.6.50 （Latest，资产 `smartisan-reader-rss-5.6.50.apk`，19,962,938 字节，sha256 `3197e82a…` 与本地一致）；docs 提交记录本节。

## 一百零七、v5.6.49（3078）发布汇总与 GitHub 同步（2026-12-23）

- 版本号：`5.6.48 / 3077` → `5.6.49 / 3078`（五处同步：`RssSettingsActivity` 关于卡片 7 处、`RssUpdate.CURRENT_VERSION`、`apktool_full/apktool.yml`、`AndroidManifest.xml` platformBuild、`eval/Compare.java` 标签）。
- 合并内容（v7.0 – v7.1y 本地迭代统一随本版发布）：
  - v7.0 通用排版规则：50 源调研与规则引擎升级（标题 / 副标题 / 作者行 / h2-h5 蓝条 / 封面图去重 / 署名与推广导语清理）。
  - v7.1 – v7.1b 底部 AI 总结面板磨砂玻璃（`RssFrost` 可分离盒式模糊、烘焙圆角与遮罩、节流刷新）；首图去重增强（同主机归一化 stem）。
  - v7.1q AI 翻译渐显：占位呼吸、译文多帧缓动展开、关闭原位收拢、滚动锚定、连点中断。
  - v7.1r – v7.1r5 首页筛选图标（全部 / 未读 / 已读，三档筛选贯穿首页与文章上下篇作用域）。
  - v7.1s – v7.1t 顶栏阴影重写为程序化渐变 + 8×8 Bayer 有序抖动；主题切换 860ms 舒缓过渡。
  - v7.1u – v7.1x 条纹底纹改为 nodpi 1:1 无缝瓦片（256×16，双色 8px 硬边：日 244/239、夜 28/26）。
  - v7.1y 首页分类栏下阴影仅在下拉刷新时随刷新头露出比例淡入，阴影位于列表之下，只覆盖底层背景与刷新头部、不压列表内容与刷新文字。
- 回归：Unit50 **pass=1211 fail=0**；Compare 在副本 `/tmp/cmp5649` 重跑（未覆盖工作区报告）：gcores / sspai / engadget 结论不变，sspai_full 因 v7.0 正文提取改进原文 plain 4569→4623、规则输出 4298→4352、图片 13→14（14/14 保全）；本报告第一部分（前 74 行）已替换为本次 Compare 输出。
- 产物：`work/build/v50test/signed.apk` = `work/build/rss_signed_v5649.apk` = `smartisan-reader/锤子阅读-RSS版.apk`（19,962,938 字节，sha1 `54e465dd6af2dd2f25f372ec07f4f77a0c1c0753`，sha256 `0bfb48b288896eb1e79713556910499dff75593ceeed485ba2a090c95ce2ab29`）；aapt 校验 `3078 / 5.6.49`；签名证书 SHA-1 `2c957481f80c67721282ce87591b06384e49506c` 不变。
- 仓库同步：rss_src（12 文件，含新增 `RssFilterButton` / `RssFrost` / `RssTopShadow`）、overlay（版本号 + nodpi 条纹瓦片，`apply_patches.py` 清理旧密度桶条纹）、eval（Compare / report / README）、CHANGELOG、README、`docs/layout-rules-v7.md`、screenshots v70–v71y；tag `v5.6.49`，Release v5.6.49。
- GitHub 同步：release 提交 `3234e78`（tag `v5.6.49`）已推送；Release https://github.com/BBBBQAQ/smartisan-reader-rss/releases/tag/v5.6.49 （Latest，资产 `smartisan-reader-rss-5.6.49.apk`，19,962,938 字节，哈希与本地构建一致）；docs 提交记录本节。

## 一百二十六、v7.2bj 通用视频抽取层 RssVideoExtract（2026-12-29）

- 用户请求：落地「把 JSON-LD `VideoObject` 与页面内嵌 JSON 直链扫描做成通用 `RssVideoExtract` 层，可覆盖大多数『页面内嵌 JSON 直链』站点，站点适配器只保留给令牌/API/加密类」。
- 实现（新增 `RssVideoExtract.java`）：
  - `extract(html, pageUrl)` 按优先级依次探测：`<video>/<source>` → 元素 `data-*` 结构化 JSON（非 generic，仅命中 `mediaFiles/contentUrl/playUrl/videoUrl/videoSrc/videoInfo` 等键）→ JSON-LD `VideoObject`（遍历全部 `script[type*=ld+json]`，支持 `@graph`/`@type` 数组、`contentUrl`/`embedUrl` 及对象/数组形式值）→ `og:video:secure_url` 等 meta → 已知播放器 iframe → 内联脚本结构化键 → 内联脚本引号内媒体扩展名兜底（`generic=true`）→ 元素 `data-*` 通用兜底；首个有效命中返回。多清晰度 `mediaFiles` 按 720/1080/480/360 优先，过滤广告/占位媒体域（`isJunkMedia`），海报缺失回退 `og:image`/`twitter:image`/订阅源配图。
  - `attachCard(bodyHtml, html, pageUrl, fallbackPoster)` 在通用全文分支把卡片插到正文前，并调用 `stripDuplicatePoster` 删除与卡片海报同图的 `figure.rss-cover`/`figure.rss-figure`，避免封面重复；`cardForPage` 提供独立的卡片 HTML 构造。
  - `RssService.fetchFullContent` 通用分支：保持「全文平文长度 > 摘要 +80 且非 `isAppStub`」的 `better` 判定不变（先比对再插卡，避免卡片影响长度比较），命中后调用 `RssVideoExtract.attachCard`。对已含 `data-rss-video` 的正文不重复插卡。
  - `RssIgn.renderPage` 改用 `RssVideoExtract.extract` 解析视频元数据，删除 IGN 专有的 `data-json.mediaFiles` / `contentUrl` 正则解析；仅保留 IGN 专属正文清理（`#id_text`、推荐位与懒加载图修复）、`#id_deck` 副标题与「IGN视频」标签。少数派（`RssSspai`）与机核适配器因依赖私有 API / 令牌，保持站点专用。
- 验证：
  - Unit50 **pass=1688 fail=0**（新增 `testV72bm` 17 条：JSON-LD `@graph` VideoObject 与缩略图、数组 `contentUrl` 优于 `embedUrl`、`embedUrl` → B 站 embed 与provider 标签、非 VideoObject 忽略、`<video><source>`、`og:video:secure_url`、已知 iframe、内联脚本 `videoUrl` 与 `\/` 转义、引号内裸 mp4 兜底、`data-*` `mediaFiles` 720 缺失回退 1080、广告域过滤、generic 扫描 opt-in、`cardForPage` 与海报回退、`attachCard` 去重）。
  - 真实页面抽检：IGN 目标视频页 `RssVideoExtract.extract` 命中 720p 直链 mp4 + `thumbnailUrl` 海报；IGN 图文页与少数派 SSR 页均返回 null（不误插卡片）；YouTube / B 站页面命中 `embed`（YouTube / 哔哩哔哩标签 + 海报）。IGN 适配器输出仍为副标题 + 「IGN视频」卡片 + 正文，无重复封面。
  - 36 源离线回归：918 篇，noTime=0、escTitles=0、renderErr=3（既有已知）、latinFeeds=7、vidCards=102，与 v7.2bi 基线一致。
  - 模拟器 rss35（API 35）：安装 v72bj，IGN《勇敢者游戏3：失控世界》片段卡片/页内 `<video>` 播放/全屏回退 WebView 播放器均正常；自建本地测试源（JSON-LD `VideoObject` 嵌套在 `NewsArticle.video` 中，无站点适配器）点开文章后自动插入 `kind=direct` 视频卡片、海报与正文封面无重复，点卡片页内 h264 解码播放，点「全屏」进入回退播放器正常播放；`FATAL EXCEPTION` 0。
- 截图 6 张：`work/shots/v72bj/` 与 `smartisan-reader-rss/screenshots/v72bj/`（`00_ign_card` / `01_ign_inline_play` / `02_ign_fullscreen_fallback` / `03_generic_jsonld_card` / `04_generic_inline_play` / `05_generic_fullscreen`）。
- 产物三处同步（`work/build/rss_signed_v72bj.apk` = 顶层 `锤子阅读-RSS版.apk` = 仓库 `build/锤子阅读-RSS版.apk`，20,073,530 字节，sha1 `b5dabb6957c2982801d42406e8cbd9ad51b04351`，sha256 `9962404e865ca8461f09126bcd5e01c4b57c4b798138980a9c8f277c7f48393f`，版本仍 `6.0.1 / 3084`）；源码 `RssVideoExtract.java`（新增）、`RssIgn.java`、`RssService.java` 已同步仓库镜像；按默认约定未升版本号、未提交、未推送。
