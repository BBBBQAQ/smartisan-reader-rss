<p align="center">
  <img src="assets/banner.png" alt="锤子阅读 · RSS 版 —— 优雅阅读永不过时" width="100%">
</p>

<p align="center">
  <b>锤子阅读 · RSS 版</b> —— 优雅阅读永不过时
  <br>
  <sub>Smartisan Reader · RSS Edition</sub>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-5.0%2B%20(API%2017)-3ddc84?logo=android&logoColor=white" alt="Android 5.0+">
  <a href="https://github.com/BBBBQAQ/smartisan-reader-rss/releases/latest"><img src="https://img.shields.io/badge/version-5.6.50%20(3079)-4c75da" alt="v5.6.50"></a>
  <img src="https://img.shields.io/badge/package-com.bbbbqaq.smartisan.reader-8a8072" alt="package">
  <img src="https://img.shields.io/badge/license-MIT-b25b3c" alt="MIT">
</p>

---

> [!IMPORTANT]
> **声明**：本项目为非官方社区项目，与原版「锤子阅读」及原权利人无任何关联，仅供学习、研究与技术交流，**禁止任何商业用途**。仓库不包含原版 APK 及其完整反编译产物，构建需自行合法获取原版安装包；下载或自行构建的安装包请于 24 小时内删除。如权利人认为本项目内容（含补丁片段、名称引用、Release 产物等）侵犯合法权益，请通过 [Issues](https://github.com/BBBBQAQ/smartisan-reader-rss/issues) 联系，核实后将立即移除相关内容与 Release 产物。完整条款见 [`NOTICE.md`](NOTICE.md)。

## 写在前面 · 优雅阅读永不过时

> 好的阅读器不争夺你的注意力，它只是安静地把一篇文章排好，
> 然后把剩下的时间，还给文字本身。

很多年前，「锤子阅读」用克制的排版、舒服的字距和图片，让人重新相信手机上也可以认真地读完一篇文章，后来的事情大家都知道了，改名、停运。

**锤子阅读 · RSS 版** 想做的事很简单：把原版最打动人的部分完整地留下来 ——
干净的标题、舒展的正文、恰好的留白、夜里也能安静读完的深色模式，
去掉噪音，换上一套完整的、属于 RSS 的引擎：
自己的订阅、自己的分类、自己的阅读节奏。

互联网最初的样子是 RSS：没有算法，没有信息流，你订阅什么，就读到什么。
**优雅阅读永不过时** —— 信息可以嘈杂，但阅读的姿态和仪式感值得被认真对待。

---

## 这是什么

**锤子阅读 · RSS 版**（包名 `com.bbbbqaq.smartisan.reader`）基于原版「锤子阅读」2.0.2 深度改造，
是一个**纯 RSS 阅读器**：不登录、不推送、无广告、无统计，数据全部保存在本机 SQLite。

新增功能全部以独立模块 `com.smartisan.reader.rss` 编写（约 2.0 万行 Java），
编译为 `classes3.dex` 后注入原版 APK；原版仅保留界面骨架、WebView 与少量基础组件，
其余登录、推送、统计、播放器等组件均已移除。

### 下载安装

前往 [Releases](https://github.com/BBBBQAQ/smartisan-reader-rss/releases/latest) 下载最新安装包（如 `smartisan-reader-rss-5.6.50.apk`）：

- 支持 **Android 5.0+**（minSdk 17）；首次安装直接安装即可，若之前装过不同签名版本需先卸载
  （会清空本地数据，可先在「设置 → 订阅数据」导出 OPML 备份）。
- 校验：`shasum -a 1 smartisan-reader-rss-5.6.50.apk` 应与 Release 说明中的 SHA-1 一致。
- 也可以按下方[「构建指南」](#构建指南)从源码自行构建。

### 与原版的差异与升级

| 维度 | 原版 锤子阅读 2.0.2 | 锤子阅读 · RSS 版 5.6.50 |
|---|---|---|
| 定位 | 资讯聚合 + 账号 + 推送 + 商城 | **纯 RSS 阅读器** |
| 账号 | 需要登录 | 无需登录，零账户、零云端 |
| 内容来源 | 官方推荐频道 | 任意 RSS / Atom 订阅；粘贴网站地址可自动发现订阅源；支持关键词搜索订阅源 |
| 订阅组织 | 单一列表 | 分类文件夹：新建 / 重命名 / 排序 / 删除；OPML 导入导出 |
| 首页 | 原版信息流 | 分类标签 + 未读角标、筛选（全部 / 未读 / 已读）、关键词搜索、下拉刷新、分页加载、返回保持位置 |
| 订阅源主页 | 无独立入口 | 订阅源「查看主页」弹窗式媒体主页：封面报头（最新文章首图，无图时随机传统色纯色封面＋思源宋体标题与文章计数）、「标为已读」「刷新」胶囊操作栏、本源文章列表；上下篇限定在本源内 |
| 文章排版 | 官方正文 | **规则排版引擎**：正文提取、图片保全与图注、广告 / 分享 / 导航噪音清理、代码块、表格自适应不重叠、中文两端对齐、引用、小标题层级统一 |
| 上下篇 | 返回列表再点下一篇 | 文章页顶部下拉读上一篇、尾部上滑读下一篇：随页 1:1 平滚、双页零重载交接、居中胶囊提示（带柔和晕影）；只看未读模式下按进入时的有序序列判定，来回切换不跳篇 |
| 弹窗 | 无独立弹窗样式 | 所有弹窗统一 16dp 内容槽位、紧凑高度；四周半分辨率位图自绘柔和晕影，浅 / 深色随主题 |
| 字体 | 系统默认 | 内置思源黑体 / 思源宋体，字号五档分别可调，文章页内可快捷切换 |
| 外观 | 浅色 | 跟随系统 / 浅色 / 深色，夜间模式完整适配列表、文章与弹窗；全界面 edge-to-edge 沉浸系统栏，文本对比度按 WCAG 2.1 校准（≥ 4.5:1） |
| 刷新 | 在线拉取 | 条件请求（ETag / Last-Modified）与 304 复用、最多 4 线程并发、单源保留 200 篇并只清理已读旧文 |
| 后台 | 推送服务 | 后台定时刷新（关 / 30 分 / 1 时 / 6 时 / 24 时），开机自恢复，离线自动跳过 |
| 桌面小部件 | 无 | 「锤子阅读 · 未读」4×2 卡片：未读数、头条与第二条未读，点击直达文章，随主题切换浅 / 深色 |
| AI | 无 | 可选 AI 总结与 AI 翻译（自备 OpenAI 兼容接口，默认关闭，结果本地缓存） |
| 存储 | 无管理入口 | 设置页「存储管理」：图片缓存（缩略图 24 MB + 文章图片 32 MB）统计与清空、已读文章清理并收缩数据库 |
| 依赖与体积 | 推送 / 统计 / 播放器等 SDK 与 18 MB 原生库 | 权限精简、移除原生库与推送组件，无第三方统计 |
| 包名 | `com.smartisan.reader` | `com.bbbbqaq.smartisan.reader` |

---

## 功能特性

### 订阅与更新

- **添加订阅**：粘贴 RSS / Atom 链接，或直接粘贴网站地址自动发现 feed；支持在弹窗内切换「搜索订阅源」按关键词检索公开源，点选结果后进入编辑确认。弹窗按钮顺序为「确定、取消、搜索订阅源 / 输入链接」。
- **分类文件夹**：订阅管理内按分类展示，文件夹默认收起；支持新建、重命名、排序、删除，首页标签顺序与之一致。
- **订阅管理**：条目右滑菜单、分类文件夹菜单、按范围标为已读、编辑 / 删除 / 复制链接 / 浏览器打开；订阅源菜单首项「查看主页」打开该源的媒体主页弹窗。
- **高效刷新**：ETag / Last-Modified 条件请求，304 不重复下载；最多 4 线程并发；单个订阅保留最近 200 篇，超出只清理已读旧文。
- **后台定时刷新**：关闭 / 每 30 分钟 / 每 1 小时 / 每 6 小时 / 每 24 小时；系统重启后自动恢复调度；未联网时跳过且不记录失败。
- **OPML**：导出保留分类结构；导入自动去重、逐条刷新。

### 阅读体验

- **首页**：分类标签带未读角标（`全部 (4)` / `文学 (3)` …），切换时原版 9-patch 选中块平滑滑动、文字颜色渐变、按压层缓入缓出（手指滑出即释放，外观与原版一致）；右上角三横条筛选图标切换「全部 / 未读 / 已读」（持久化，空态给出「查看全部」按钮），文章搜索，下拉刷新，分页加载，从文章返回保持滚动位置。
- **订阅源主页（媒体主页）**：从订阅管理订阅源菜单、文章页右上角「更多」菜单或文章长按菜单的「查看主页」打开弹窗：14dp 圆角卡片，封面报头区取本源最新文章首图（无图时从八种传统色随机取纯色底，不压黑色遮罩，标题与副标题以白字＋淡墨投影直接绘制），配思源宋体标题与「分类 · 文章数 · 未读数」副标题，右上角为半透明圆盘关闭钮；下方「标为已读」「刷新」胶囊带柔和晕影与按压缩放回弹，文章列表隐藏源名、按源下拉刷新、40 篇分页，点击进入文章后上 / 下篇只在本源内移动。
- **排版引擎**：规则驱动、无 AI 也能用。自动提取正文、保留全部图片与图注、清理广告与分享噪音、统一字号行高与段落间距，支持代码块、表格自适应不重叠、中文段落两端对齐、引用、小标题层级；v7.0 通用排版规则统一标题 21sp 居中、副标题带分隔线、作者行居中、h2–h5 左侧强调竖条、封面整栏圆角与正文图圆角，并清理来源署名行、阅读时长与推广导语；针对**机核（Gcores）**文章 / 电台通过公开 JSON:API 还原 Draft.js 结构化正文、图集逐图与图注，针对 **Discourse 论坛**（如发现频道）帖子规范列表项、压平 onebox 链接卡片并清理尾部模板与空标题。
- **字体与字号**：主页列表字号、文章页字号各自五档（特小 → 特大）；文章字体可选跟随系统 / 思源黑体 / 思源宋体（思源字体下自动优化中文字距）；文章字重可调；设置页预览实时联动；文章页右上「更多 → 字号」可原地切换。
- **深色模式**：跟随系统 / 浅色 / 深色，全界面夜间配色；设置、管理、文章与首页均采用 edge-to-edge 沉浸系统栏（透明状态栏 / 导航栏，图标深浅随主题），设计令牌统一对比度（WCAG 2.1）与圆角 / 阴影层级；设置页与主页共用同一套条纹底纹（256×16 纯双色 8px 硬边无缝瓦片，1:1 物理像素：日间 244/239、夜间 28/26）；顶栏阴影为程序化二次 ease-out 渐变 + 8×8 Bayer 有序抖动（日间峰值 5.5% / 夜间 8.5%），首页分类栏下阴影置于列表之下，仅在下拉刷新时随刷新头露出比例淡入、只覆盖底层背景与刷新头部（静置无阴影，不压列表与刷新图标文字）；设置页卡片晕影采用全分辨率解析式高斯阴影 + 8×8 Bayer 抖动，柔和细腻无断层、无屏幕边缘裁切；主题切换带「开灯 / 关灯」柔和过渡——点击分段按钮先翻转，旧画面冻结快照后按 `smootherstep` 曲线 860ms 淡出，中段叠半正弦亮度纱（变深压暗 12% / 变浅暖白 8%），结束后系统栏图标再切换；主页在切换当下同步换肤，返回主页不再二次过渡。
- **桌面小部件**：「锤子阅读 · 未读」4×2 卡片，展示未读数、头条未读与第二条未读，点击直达文章或打开首页，随主题自动切换浅 / 深色。
- **图片缓存与懒加载**：列表缩略图圆角显示，内存 + 磁盘两级缓存（上限 24 MB）；文章正文图片独立磁盘缓存（上限 32 MB），重开文章或切换字号 / 主题时命中缓存不再重复下载，并启用懒加载只在滚动时请求可见图片。
- **上下篇连续阅读**：文章页顶部下拉读上一篇、尾部上滑读下一篇，上/下一篇按进入文章时的分类标签、搜索与「全部 / 未读 / 已读」筛选作用域判定（进入文章页时一次性抓取该作用域的有序 id 序列并保留当前文章，序列在页面生命周期内固定，未读 / 已读筛选下即使文章状态在会话内变化，来回切换也沿同一线性路径，不跳篇、不漂移）；新文章以 1:1 跟手随页平滚进入，双页对称、提交即角色互换零重载（无卡顿、无白屏），达到 22% 页高或轻扫（> 650px/s）提交、否则柔和归位；「进入上一篇 / 进入下一篇」胶囊按实测高度垂直居中于两篇内容之间的留白，并随切页一起滚出，胶囊带与设置卡片一致的柔和晕影；首 / 末篇为阻尼回弹 + 「已经是第一篇 / 已经是最后一篇」边缘提示。
- **弹窗样式**：菜单、确认、输入框、订阅表单等所有弹窗内容统一对齐 16dp 槽位、收紧高度（更紧凑），四周采用半分辨率位图自绘柔和晕影，浅 / 深色随主题，不依赖平台 elevation 阴影。
- **渐进加载**：打开文章先立即显示订阅源已有内容，摘要型订阅源在后台限时抓取原文并原地升级为全文，慢速或不稳定的原站不再卡住首屏；机核链接优先经站点 API 补全结构化正文，不受摘要长度门槛限制。
- **AI 能力（可选，默认关闭）**：AI 总结、AI 翻译（翻译模式：常开 / 手动启用；翻译常开下可设「忽略系统语言」开启 / 关闭——开启时跳过与系统语言相同的内容，保持原文、不发起翻译请求，默认关闭一律翻译）。接口地址、API Key、模型均由用户自备，支持任何 OpenAI 兼容接口；译文与总结本地持久化，再次打开无需重新请求；手动翻译按文章记住开关，加载完成前的点击会在页面就绪后生效；部分翻译的缓存重进时先恢复已有译文再补翻缺失段落；已有译文原地淡入，新译文按段落缓动展开并淡入、占位呼吸、关闭原位收拢，滚动锚定不跳动、连点可中断；翻译失败的段落块可点击重试（仅重新请求缺失段落），失败文案与配色低调克制；底部 AI 总结面板收起态为实时磨砂玻璃（模糊随滚动内容更新，展开 / 收起平滑，切换上下篇随页滑动）。

### 数据与设置

- 本地 SQLite 单文件数据库，纯离线可用（除订阅刷新与 AI 请求外不联网）。
- 设置页：主题、字体设置（含实时预览）、AI 总结、AI 翻译、订阅数据（OPML）、存储管理、后台刷新、关于；底部版本号可点击立即检查更新（显示「检查中…」，已是最新 / 发现新版本 / 检查失败均有反馈）。
- 关于卡片：圆角应用图标、产品名「锤子阅读 · RSS 版」、「版本 5.6.50」独立成行（点击版本号可立即检查更新；检测到 GitHub 有更新版本时，版本号行直接显示「版本 5.6.50 · 发现新版本 vX.Y.Z」，整行可点打开对应 Release 页，不额外占行）、slogan「优雅阅读永不过时」，以及可点击打开的 GitHub 仓库地址。

---

## 界面预览

<table>
  <tr>
    <td align="center"><img src="screenshots/home-light.png" width="220"></td>
    <td align="center"><img src="screenshots/article-light.png" width="220"></td>
    <td align="center"><img src="screenshots/manage-light.png" width="220"></td>
    <td align="center"><img src="screenshots/settings-general.png" width="220"></td>
  </tr>
  <tr>
    <td align="center">首页 · 分类未读角标与图文列表</td>
    <td align="center">文章页 · 规则排版与图注</td>
    <td align="center">订阅管理 · 分类文件夹</td>
    <td align="center">设置 · 主题与字体</td>
  </tr>
  <tr>
    <td align="center"><img src="screenshots/home-dark.png" width="220"></td>
    <td align="center"><img src="screenshots/article-dark.png" width="220"></td>
    <td align="center"><img src="screenshots/settings-about.png" width="220"></td>
    <td align="center"><img src="assets/icon.png" width="110"></td>
  </tr>
  <tr>
    <td align="center">首页 · 深色模式</td>
    <td align="center">文章页 · 深色模式</td>
    <td align="center">设置 · 存储 / 后台刷新 / 关于</td>
    <td align="center">应用图标</td>
  </tr>
</table>

<table>
  <tr>
    <td align="center"><img src="screenshots/v5645/feed_home_photo_cover.png" width="220"></td>
    <td align="center"><img src="screenshots/v5645/feed_home_solid_light.png" width="220"></td>
    <td align="center"><img src="screenshots/v5645/feed_home_solid_dark.png" width="220"></td>
  </tr>
  <tr>
    <td align="center">订阅源主页 · 封面为最新文章配图</td>
    <td align="center">订阅源主页 · 纯色传统色封面（亮色）</td>
    <td align="center">订阅源主页 · 纯色传统色封面（深色）</td>
  </tr>
</table>

<table>
  <tr>
    <td align="center"><img src="screenshots/v5646/theme_pill_flips_first_light.png" width="220"></td>
    <td align="center"><img src="screenshots/v5646/theme_dissolve_mid_light_to_dark.png" width="220"></td>
    <td align="center"><img src="screenshots/v5646/home_already_light_on_return.png" width="220"></td>
  </tr>
  <tr>
    <td align="center">主题切换 · 按钮先翻转（页面仍为浅色）</td>
    <td align="center">主题切换 · 柔和溶解中间帧</td>
    <td align="center">返回主页 · 首帧已是新主题</td>
  </tr>
</table>

<table>
  <tr>
    <td align="center"><img src="screenshots/v5647/ai_tr_ignore_sys_lang.png" width="220"></td>
    <td align="center"><img src="screenshots/v5647/update_hint_inline.png" width="220"></td>
    <td align="center"><img src="screenshots/v5647/about_version_5647.png" width="220"></td>
  </tr>
  <tr>
    <td align="center">AI 翻译 · 「忽略系统语言」子选项</td>
    <td align="center">关于卡片 · 版本行内联「发现新版本」</td>
    <td align="center">关于卡片 · 版本 5.6.50</td>
  </tr>
</table>

<table>
  <tr>
    <td align="center"><img src="screenshots/v5648/about_version_5648_dark.png" width="220"></td>
    <td align="center"><img src="screenshots/v5648/about_check_latest_5648.png" width="220"></td>
    <td align="center"><img src="screenshots/v5647/card_halo_dark_top.png" width="220"></td>
  </tr>
  <tr>
    <td align="center">设置页 · 关于卡片与卡片晕影（版本 5.6.50）</td>
    <td align="center">点击版本号 · 检查更新（已是最新版本）</td>
    <td align="center">设置页卡片晕影 · 深色</td>
  </tr>
</table>

<table>
  <tr>
    <td align="center"><img src="screenshots/v71y/01_home_light_rest.png" width="220"></td>
    <td align="center"><img src="screenshots/v71y/03_home_light_pull.png" width="220"></td>
    <td align="center"><img src="screenshots/v71r5/01_home_light.png" width="220"></td>
  </tr>
  <tr>
    <td align="center">首页 · 静置时分类栏下无阴影</td>
    <td align="center">首页 · 下拉刷新时阴影随头部淡入</td>
    <td align="center">首页 · 筛选图标（全部 / 未读 / 已读）</td>
  </tr>
</table>

> 截图中的订阅与文章为演示用的虚构内容，用于展示排版效果。

---

## 构建指南

### 构建原理

本仓库**不包含**原版 APK 及其反编译产物，而是以「增量」形式组织：

```
原版 APK (自备)
   │  apktool d
   ▼
反编译工程  ──▶  apply_patches.py：拷贝 overlay/ + 应用 patches/ + 删除 lib/
   │
   │  dex2jar（原版 classes.dex / classes2.dex → 引用 jar）
   │  javac（rss_src/*.java → .class）→ d8（→ classes3.dex）
   ▼
apktool b → 注入 classes3.dex → zipalign → apksigner
   ▼
build/out/锤子阅读-RSS版-5.6.50.apk
```

- `rss_src/`：本项目编写的全部 Java 源码（`com.smartisan.reader.rss`，42 个文件，约 2.3 万行）。
- `overlay/`：写入反编译工程的配置与资源 —— 精简后的 `AndroidManifest.xml`、`apktool.yml`、
  新增的选择器与图标（含夜间版、自适应应用图标）、`layout-night` / `values-night`、思源字体、桌面小部件布局与资源、一个新增 smali 内部类，
  以及 11 枚重新绘制的标题栏图标。
- `patches/`：两枚 unified diff 补丁 —— 网页排版 CSS 与分类标签 selector、10 个 smali 挂钩点
  （Application 精简、Activity 生命周期接入、标题栏适配等）。

### 前置依赖

| 依赖 | 说明 |
|---|---|
| 原版「锤子阅读」APK | 2.0.2 / versionCode 1514，包名 `com.smartisan.reader`。请自行合法获取，不随仓库提供 |
| JDK | 8 及以上（`javac`、`keytool`） |
| Android SDK | `platforms;android-35`（编译引用）、`platforms;android-28`（d8 `--lib`，缺失时可用 35 替代）、`build-tools`（`d8` / `zipalign` / `apksigner`） |
| apktool | **3.0.3**（补丁基于该版本的反编译输出，建议保持版本一致） |
| dex2jar | dex-tools v2.4，提供 `d2j-dex2jar.sh`：[下载地址](https://github.com/pxb1988/dex2jar/releases) |
| Python | 3.x（运行 `scripts/apply_patches.py`） |

### 一键构建（推荐）

```bash
export ANDROID_HOME="$HOME/android-sdk"      # Android SDK 根目录
export JAVA_HOME=/path/to/jdk                # JDK 8+

ORIG_APK=/path/to/原版锤子阅读.apk \
DEX2JAR_BIN=/path/to/dex-tools-v2.4/d2j-dex2jar.sh \
bash scripts/build.sh
```

脚本会依次完成：反编译原版 APK → 打补丁 → 生成引用 jar → 编译 `rss_src` → `d8` →
`apktool b` → 注入 `classes3.dex` → `zipalign` → 签名，并输出
`build/out/锤子阅读-RSS版-5.6.50.apk`。

- 首次构建若 `keystore/rss.keystore` 不存在，会自动用 `keytool` 生成一个（不入库）；
  也可用环境变量 `KEYSTORE` 指定已有密钥，`KEY_ALIAS` / `KEY_PASS` 默认 `rss` / `android`。
- 中间产物都在 `build/` 下：`build/dec`（打补丁后的反编译工程）、`build/refjar`（引用 jar）、
  `build/work`、`build/out`。删除 `build/dec` 后重新运行可从头反编译。

### 手动步骤

<details>
<summary>展开查看逐步命令</summary>

```bash
# 0) 准备工作
mkdir -p build/dec build/refjar build/work/dex build/work/classes build/work/d8 build/out

# 1) 反编译原版 APK 并应用补丁（overlay + patches + 删除 lib/）
apktool d -f -o build/dec /path/to/原版锤子阅读.apk
python3 scripts/apply_patches.py build/dec

# 2) 用 dex2jar 把原版 dex 转成编译引用 jar
unzip -o /path/to/原版锤子阅读.apk 'classes*.dex' -d build/work/dex
/path/to/dex-tools-v2.4/d2j-dex2jar.sh build/work/dex/classes.dex  -o build/refjar/classes.jar
/path/to/dex-tools-v2.4/d2j-dex2jar.sh build/work/dex/classes2.dex -o build/refjar/classes2.jar

# 3) 编译 rss_src 并转为 classes3.dex
javac --release 8 -parameters -encoding UTF-8 \
  -cp "$ANDROID_HOME/platforms/android-35/android.jar:build/refjar/classes.jar:build/refjar/classes2.jar" \
  -d build/work/classes rss_src/com/smartisan/reader/rss/*.java
d8 --min-api 17 --lib "$ANDROID_HOME/platforms/android-28/android.jar" \
  --classpath build/refjar/classes.jar --classpath build/refjar/classes2.jar \
  --output build/work/d8 $(find build/work/classes -name "*.class")

# 4) 回编译 APK 并注入 classes3.dex
apktool b build/dec -o build/out/unsigned.apk
cp build/out/unsigned.apk build/out/with_dex.apk
cp build/work/d8/classes.dex build/out/classes3.dex
(cd build/out && zip -q -X with_dex.apk classes3.dex)

# 5) 对齐并签名
zipalign -f -p 4 build/out/with_dex.apk build/out/aligned.apk
keytool -genkeypair -keystore keystore/rss.keystore -alias rss \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass android -keypass android \
  -dname "CN=SmartisanReaderRSS, OU=Dev, O=Dev, L=CN, ST=CN, C=CN"
apksigner sign --ks keystore/rss.keystore --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias rss --out build/out/signed.apk build/out/aligned.apk
```

</details>

### 常见问题

- **补丁应用失败**：请确认 apktool 为 3.0.3 且原版 APK 版本为 2.0.2（versionCode 1514），
  不同 apktool 版本或不同原版 APK 的 smali 行号可能不一致。
- **d8 报 `WindowInsets$Type was not found` 警告**：属于 Android 31+ 接口 desugaring 的提示，
  不影响产物生成。
- **`find: ...` 参数过多异常**：macOS 自带 bash 3.2 下通常不会触发，Linux 如遇到可改用 `-exec d8 ... {} +` 或直接使用一键脚本。
- **安装到 Android 14+**：产物 targetSdk 为 35，组件已补齐 `exported` 声明；不同签名的安装包无法互相覆盖，
  升级时请卸载旧版（会清空本地数据，可先导出 OPML）。

---

## 仓库结构

```
.
├── README.md                 # 项目介绍
├── CHANGELOG.md              # 逐版本更新日志
├── LICENSE                   # MIT（原创代码与文档）
├── NOTICE.md                 # 版权与免责声明
├── assets/                   # README 横幅、应用图标
├── screenshots/              # 界面截图
├── rss_src/                  # 自研 Java 源码（com.smartisan.reader.rss）
│   └── com/smartisan/reader/rss/
│       ├── RssFragment.java          # 首页（分类标签、未读、搜索、分页）
│       ├── RssAdapter.java           # 列表适配器
│       ├── RssArticleActivity.java   # 文章页（WebView 排版、AI 面板、上下篇切换）
│       ├── RssArticleNav.java        # 上下篇手势规则（阻尼 / 提交阈值 / 时长 / 提示透明度，纯逻辑）
│       ├── RssSystemBars.java        # edge-to-edge 系统栏与 inset 监听
│       ├── RssColors.java            # 浅 / 深色令牌与 WCAG 对比度计算
│       ├── RssTabStrip.java          # 分类标签栏：选中块滑动、文字渐变、按压缓动
│       ├── RssMotion.java            # 克制缓动曲线（easeOutCubic / easeLerp / blendColor）
│       ├── RssWidgetProvider.java    # 桌面小部件「锤子阅读 · 未读」
│       ├── RssManageActivity.java    # 订阅管理
│       ├── RssSettingsActivity.java  # 设置页
│       ├── RssLayout.java            # 规则排版引擎（正文提取 / 清理 / 样式）
│       ├── RssParser.java            # RSS 2.0 / Atom 解析
│       ├── RssFetcher.java           # HTTP 请求（条件请求 / 字符集处理）
│       ├── RssService.java           # 刷新、抓取正文、并发调度
│       ├── RssGcores.java            # 机核文章 / 电台 JSON:API 正文适配
│       ├── RssStore.java             # SQLite 存储与查询
│       ├── RssPrefs.java             # 偏好设置
│       ├── RssAi.java / RssTranslate.java  # AI 总结 / AI 翻译
│       ├── RssOpml.java              # OPML 导入导出
│       ├── RssAutoRefresh.java / RssRefreshReceiver.java / RssBootReceiver.java  # 后台定时刷新
│       ├── RssDiskCache.java / ImgLoader.java  # 缩略图与文章图片缓存
│       ├── RssDialog.java / RssDialogs.java    # 弹窗与交互
│       ├── RssFeedDialog.java        # 订阅源「媒体主页」弹窗（封面报头、操作栏、本源文章列表）
│       ├── RssThemeTransition.java   # 主题切换「开灯 / 关灯」快照溶解过渡
│       └── ...
├── overlay/                  # 应用补丁时写入反编译工程的配置与资源
├── patches/                  # unified diff 补丁（CSS / selector / smali）
├── scripts/
│   ├── apply_patches.py      # 应用 overlay 与 patches、移除 lib/
│   └── build.sh              # 一键构建脚本
├── docs/
│   ├── design-notes-v5.md    # v5.0 重排版引擎设计评审
│   └── layout-rules-v7.md    # v7.0 阅读版面优化：50 源页面逻辑调研与通用排版规则
└── eval/
    ├── README.md             # 验收说明
    └── report.md             # 逐版本验收报告（v5.3 – v5.6.50）
```

---

## 版本历史

当前版本 **v5.6.50（3079）**。完整逐版本记录见 [`CHANGELOG.md`](CHANGELOG.md)，
逐版本验收记录见 [`eval/report.md`](eval/report.md)。

近期亮点：

- **v5.6.50**：顶栏阴影固定满强度常显（不再淡入：有订阅时静置被列表遮住、下拉刷新才露出，无订阅空态常显），峰值日 7.5% / 夜 11.5%；首页分类栏、设置、订阅管理、文章页顶栏底部统一 2px 发丝线（首页顶栏保留，其余三页叠加在柔和阴影之上），首页标签栏底部发丝线移除、仅留阴影；背景条纹底纹再调淡至日 243/240、夜 28/27
- **v5.6.49**：阅读版面优化（50 源调研与通用排版规则：副标题 / 作者行 / 小标题蓝条 / 封面与正文图圆角 / 署名行与推广导语清理，首图同主机文件名归一化去重）、底部 AI 总结面板实时磨砂玻璃、AI 翻译渐显与滚动锚定、首页三横条筛选图标（全部 / 未读 / 已读）、顶栏阴影重写为程序化渐变 + Bayer 抖动（首页阴影仅下拉刷新时淡入且不压列表）、背景条纹底纹锐化为 1:1 双色硬边瓦片（日 244/239、夜 28/26）、主题切换过渡放缓至 860ms
- **v5.6.x**：设置页卡片晕影重做（全分辨率解析式高斯阴影 + 8×8 Bayer 抖动，无断层无裁切）、设置页与主页统一条纹底纹、夜间顶栏下方柔和暗影、翻译失败块点击重试与低调失败配色、关于卡片版本号行内联「发现新版本」单行提示（整行可点直达 Release）、AI 翻译「忽略系统语言」子选项（离线文字系统判定，开启时跳过同语言文章）、主题切换「开灯 / 关灯」柔和过渡（按钮先行翻转、620ms smootherstep 快照溶解与半正弦亮度纱、系统栏延迟切换、主页切换当下同步换肤返回不再二次过渡）、订阅源媒体主页弹窗（「查看主页」：封面报头 / 随机传统色纯色封面 / 胶囊操作栏 / 本源文章列表与上下篇作用域）、设置页点击版本号检查更新、修复手动翻译返回再进入丢失与加载前点击被吞（按文章记忆开关、承接待处理点击、页面加载代际守卫）、修复部分翻译缓存重进后译文消失（先注入已有译文再补翻缺失，缓存同签名合并写回）、添加订阅弹窗按钮顺序调整为确定 / 取消 / 搜索订阅源、修复「只看未读」模式下上下篇来回切换跳篇（进入文章页时抓取作用域有序序列，按序列取邻）、文章页上下篇连续阅读（顶部下拉读上一篇、尾部上滑读下一篇，作用域跟随分类 / 搜索 / 只看未读，随页 1:1 平滚进入、双页对称零重载交接，胶囊提示在两篇留白间垂直居中并随切页滚出）、切换胶囊与全部弹窗改用半分辨率位图自绘柔和晕影（替换平台 elevation 阴影）、弹窗内容统一 16dp 槽位并收紧高度、设置页 / 订阅管理页顶栏阴影改为叠加层（阴影半透明覆盖在滚动内容之上，消除下方纯色裁切带）、主题切换原地重建无抖动（设置页 / 首页不再 recreate，保留滚动位置）、关于卡片新版本更新提示、设置页卡片视觉统一（四边 12dp 内边距、半分辨率位图柔和光晕、文字墨迹到卡片四边等距）、首页分类标签克制动效（原版 9-patch 选中块平滑滑动 + 文字渐变 + 按压缓动 / 单帧泵 / 滑出即释放）、桌面小部件「锤子阅读 · 未读」、全界面 edge-to-edge 沉浸系统栏与 WCAG 对比度 / 圆角阴影统一、文章渐进加载与原文抓取限时、文章图片磁盘缓存与懒加载、文章排版升级（表格、两端对齐、对比度与标题层级）、机核文章 / 电台结构化正文适配、Discourse 论坛帖子排版修复、AI 翻译覆盖标题、思源中文字距优化、字体预览实时联动、新应用图标与自适应图标、关于卡片改版、菜单顺序调整、空态按钮统一、包名更换
- **v5.5.x**：OPML 导入导出、分类未读角标、后台定时刷新、文章页快捷字号、只看未读、存储管理、条件请求与并发刷新
- **v5.4.x**：订阅分类文件夹、AI 翻译、预览图比例修正
- **v5.3.x**：统一订阅源排版风格的规则排版引擎

---

## 许可与声明

- **原创部分**：`rss_src/` 源码、`scripts/`、`patches/`、`overlay/` 中新增或替换的资源、文档与图片，
  采用 [MIT License](LICENSE) 开源。
- **非官方项目**：「锤子阅读」的原始代码、资源、名称与图标等权利归原权利人所有。
  本项目为**非官方社区修改版**，与原作者及原权利人无任何关联、合作或背书关系；
  仓库不包含原版 APK 及其完整反编译产物，构建所需原版安装包请自行合法获取。
- **仅供学习交流**：本项目仅供学习、研究与技术交流使用，**禁止任何商业用途**；
  不得将本项目或其构建产物用于售卖、付费分发、引流变现，或二次分发从原版 APK 提取的任何内容。
- **限时删除**：下载或自行构建的安装包请于 24 小时内删除；如喜爱原版设计，请支持正版。
- **侵权通知**：如权利人认为本项目任何内容侵犯其合法权益，请通过
  [Issues](https://github.com/BBBBQAQ/smartisan-reader-rss/issues) 联系；
  核实后将立即移除或下架相关内容（包括 Release 中的构建产物）。
- **无担保**：本项目按「现状」提供，不附带任何明示或默示担保；
  因使用、修改或分发本项目产生的任何直接或间接责任与损失，均由使用者自行承担。
- 完整声明、字体授权（思源黑体 / 思源宋体，SIL OFL 1.1）与致谢见 [`NOTICE.md`](NOTICE.md)。

---

<p align="center">
  <sub>优雅阅读永不过时 · Made with care for RSS</sub>
</p>
