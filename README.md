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
  <a href="https://github.com/BBBBQAQ/smartisan-reader-rss/releases/latest"><img src="https://img.shields.io/badge/version-6.0.2%20(3085)-4c75da" alt="v6.0.2"></a>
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

新增功能全部以独立模块 `com.smartisan.reader.rss` 编写（57 个文件、约 3.8 万行 Java），
编译为 `classes3.dex` 后注入原版 APK；原版仅保留界面骨架、WebView 与少量基础组件，
其余登录、推送、统计、播放器等组件均已移除。

### 下载安装

前往 [Releases](https://github.com/BBBBQAQ/smartisan-reader-rss/releases/latest) 下载最新安装包（如 `smartisan-reader-rss-6.0.2.apk`）：

- 支持 **Android 5.0+**（minSdk 17）；首次安装直接安装即可，若之前装过不同签名版本需先卸载
  （会清空本地数据，可先在「设置 → 订阅数据」导出 OPML 备份）。
- 校验：`shasum -a 1 smartisan-reader-rss-6.0.2.apk` 应与 Release 说明中的 SHA-1 一致。
- 也可以按下方[「构建指南」](#构建指南)从源码自行构建。

### 与原版的差异与升级

| 维度 | 原版 锤子阅读 2.0.2 | 锤子阅读 · RSS 版 6.0.2 |
|---|---|---|
| 定位 | 资讯聚合 + 账号 + 推送 + 商城 | **纯 RSS 阅读器** |
| 账号 | 需要登录 | 无需登录，零账户、零云端 |
| 内容来源 | 官方推荐频道 | 任意 RSS / Atom 订阅；粘贴网站地址可自动发现订阅源；支持关键词搜索订阅源；添加订阅内置 5 类 18 个精选中文 RSS 推荐（可按分类切换，长按查看主页预览） |
| 订阅组织 | 单一列表 | 分类文件夹：新建 / 重命名 / 排序 / 删除；OPML 导入导出 |
| 首页 | 原版信息流 | 分类标签 + 未读角标、筛选（全部 / 未读 / 已读）、关键词搜索、下拉刷新、分页加载、返回保持位置 |
| 订阅源主页 | 无独立入口 | 订阅源「查看主页」弹窗式媒体主页：封面报头（最新文章首图，无图时随机传统色纯色封面＋思源宋体标题与文章计数）、「标为已读」「刷新」胶囊操作栏、本源文章列表；上下篇限定在本源内 |
| 文章排版 | 官方正文 | **规则排版引擎**：正文提取、图片保全与图注、广告 / 分享 / 导航噪音清理、代码块、表格自适应不重叠、中文两端对齐、引用、小标题层级统一 |
| 上下篇 | 返回列表再点下一篇 | 文章页顶部下拉读上一篇、尾部上滑读下一篇：随页 1:1 平滚、双页零重载交接、居中胶囊提示（带柔和晕影）；只看未读模式下按进入时的有序序列判定，来回切换不跳篇 |
| 横屏与平板 | 仅竖屏 | 横屏自动切换多栏布局：侧栏图标 + 竖排分类 + 列表 + 详情，手机 / 平板自适应；全屏双页分页阅读、横向跟手翻页、分页封面圆角；横竖屏旋转保持阅读位置、横屏主题渐变过渡、字号 / 字体 / 字重实时生效；横屏 AI 总结与翻译面板；横竖屏翻译状态保持；方位遵循系统自动旋转开关 |
| 弹窗 | 无独立弹窗样式 | 所有弹窗统一 16dp 内容槽位、紧凑高度；四周半分辨率位图自绘柔和晕影，浅 / 深色随主题；横屏统一居中于屏幕中央 |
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

- **任意 RSS / Atom**：粘贴订阅链接，或直接粘贴网站地址自动发现订阅源；支持关键词搜索公开订阅源；添加订阅弹窗内置 5 类 18 个精选中文 RSS 推荐，按分类切换，点击即可订阅、长按可查看主页预览。
- **分类文件夹**：订阅按分类整理，文件夹可新建、重命名、排序、删除，首页标签顺序同步；OPML 导入去重、导出保留分类。
- **订阅源主页**：以弹窗卡片展示单个订阅的封面报头与本源文章列表，支持一键「标为已读」「刷新」，上下篇只在本源内切换；推荐列表长按亦可只读预览主页。
- **高效刷新**：ETag / Last-Modified 条件请求与 304 复用，最多 4 线程并发，单个订阅保留最近 200 篇。
- **后台定时刷新**：关 / 30 分钟 / 1 小时 / 6 小时 / 24 小时，开机自动恢复，未联网时跳过。

### 阅读体验

- **首页**：分类标签带未读角标，支持「全部 / 未读 / 已读」筛选、文章搜索、下拉刷新、分页加载，阅读返回保持位置。
- **规则排版引擎**：无需 AI，自动提取正文、保留图片与图注、清理广告与分享噪音，统一字号行高、引用、代码块、表格与小标题层级；对机核、Discourse 论坛做了专项还原。
- **上下篇连续阅读**：文章顶部下拉读上一篇、尾部上滑读下一篇，随页 1:1 平滚、零重载交接；严格按进入时的分类与筛选顺序判定，不漏篇、不跳篇。
- **横屏与平板模式**：设备横屏自动进入三栏（图标栏 / 竖排分类 / 列表 / 详情），订阅管理与设置以覆盖式面板滑出并按设备自适应宽度；全屏模式双页分页、横向跟手翻页、悬浮工具栏按需显隐，支持侧滑返回退出全屏；横屏 AI 总结面板半露出贴底、实时磨砂与原生模糊兜底，横屏 AI 翻译与竖屏共享开关状态；方向遵循系统自动旋转开关（关闭时保持当前方向）。
- **字体与主题**：内置思源黑体 / 思源宋体，列表与文章字号各自五档、字重可调；跟随系统 / 浅色 / 深色完整适配，全界面沉浸式系统栏。
- **桌面小部件**：「锤子阅读 · 未读」4×2 卡片，展示未读数与头条文章，点击直达，随主题切换浅 / 深色。
- **AI 能力（可选，默认关闭）**：AI 总结与 AI 翻译（常开 / 手动），自备 OpenAI 兼容接口，结果本地持久化缓存。

### 数据与设置

- 本地 SQLite 单文件，数据不出本机；除订阅刷新与 AI 请求外不联网，无登录、无推送、无广告、无统计。
- 设置页集中管理主题、字体、AI、订阅数据（OPML）、存储（图片缓存与已读清理）、后台刷新与版本更新检查。

---

## 界面预览

<table>
  <tr>
    <td align="center"><img src="screenshots/demo/01_home_light.png" width="220"></td>
    <td align="center"><img src="screenshots/demo/02_article_light.png" width="220"></td>
    <td align="center"><img src="screenshots/demo/03_ai_summary.png" width="220"></td>
    <td align="center"><img src="screenshots/demo/04_manage.png" width="220"></td>
  </tr>
  <tr>
    <td align="center">首页 · 分类未读角标与图文列表</td>
    <td align="center">文章页 · 规则排版与图注</td>
    <td align="center">AI 总结 · 磨砂玻璃面板</td>
    <td align="center">订阅管理 · 分类文件夹</td>
  </tr>
  <tr>
    <td align="center"><img src="screenshots/demo/05_home_dark.png" width="220"></td>
    <td align="center"><img src="screenshots/demo/06_article_dark.png" width="220"></td>
    <td align="center"><img src="screenshots/demo/07_settings.png" width="220"></td>
    <td align="center"><img src="screenshots/demo/08_about.png" width="220"></td>
  </tr>
  <tr>
    <td align="center">首页 · 深色模式</td>
    <td align="center">文章页 · 深色模式</td>
    <td align="center">设置 · 主题与字体</td>
    <td align="center">关于 · 版本与更新</td>
  </tr>
</table>

> 截图为实机界面（演示订阅与文章为虚构内容），仅展示核心功能；逐版本验收截图见 [`eval/report.md`](eval/report.md)。

### 横屏与平板

<table>
  <tr>
    <td align="center"><img src="screenshots/v72ae/phone_light_09_land_pane_article.png" width="340"></td>
    <td align="center"><img src="screenshots/v72ae/tablet_dark_01_home_land.png" width="340"></td>
  </tr>
  <tr>
    <td align="center">手机横屏 · 三栏布局与文章详情</td>
    <td align="center">平板横屏 · 深色三栏</td>
  </tr>
  <tr>
    <td align="center"><img src="screenshots/v72z/2520_light_full_expand.png" width="340"></td>
    <td align="center"><img src="screenshots/v72z/2772_light_normal_expand.png" width="340"></td>
  </tr>
  <tr>
    <td align="center">平板横屏全屏分页 · AI 总结面板展开</td>
    <td align="center">横屏三栏 · AI 总结面板展开</td>
  </tr>
</table>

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
build/out/锤子阅读-RSS版-6.0.2.apk
```

- `rss_src/`：本项目编写的全部 Java 源码（`com.smartisan.reader.rss`，52 个文件，约 3.3 万行）。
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
`build/out/锤子阅读-RSS版-6.0.2.apk`。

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
│       ├── RssLandscape.java / RssLandscapeArticle.java / RssLandscapeReader.java / RssLandscapeGlass.java  # 横屏多栏、全屏分页、实时磨砂
│       ├── RssImageProxy.java        # 文章图片代理（Referer / UA / 磁盘缓存，竖横屏共用）
│       ├── RssSideIcon.java          # 横屏侧栏与悬浮工具栏图标
│       ├── RssBackCompat.java        # 预测性返回与侧滑退出全屏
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
│       ├── RssRecommends.java        # 精选中文 RSS 推荐数据（5 类 18 源）
│       ├── RssSites.java / RssOschina.java  # 推荐源站点级排版清理与开源中国接口正文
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
    └── report.md             # 逐版本验收报告（v5.3 – v6.0.2）
```

---

## 版本历史

当前版本 **v6.0.2（3085）**。完整逐版本记录见 [`CHANGELOG.md`](CHANGELOG.md)，
逐版本验收记录见 [`eval/report.md`](eval/report.md)。

近期亮点：

- **v6.0.2**：文章视频播放与阅读页内联播放（直链 / iframe / 机核 play-auth / IGN 中国 / 少数派视频帖），通用 `RssVideoExtract` 层覆盖 JSON-LD `VideoObject` 与页面内嵌 JSON 直链、原生播放失败自动回退 WebView HTML5 播放器；排版细节优化（24px 标题、字号联动、链接对比度与下划线、图注 13px、小标题层级归一化、重复段去重）；推荐源与英文设计源扩充、全文质量判定与时间解析修复；
- **v6.0.1**：横竖屏旋转保持阅读位置（横屏分页按页、竖屏按滚动比例），旋转更顺滑；横屏主题切换 PixelCopy 实帧溶解过渡，横屏调字号 / 字体 / 字重实时重排；修复横屏分页封面图旋转后圆角丢失、文章全屏模式旋转方向偶发退出全屏；修复 AI 总结 / 翻译请求 `NoSuchMethodError`；
- **v6.0.0**：添加订阅弹窗新增 5 类 18 个精选中文 RSS 推荐（分类标签切换、点击订阅、长按查看主页预览），18 个推荐源逐站排版与抓取优化（什么值得买桌面 UA 抓取全文、界面新闻图文去重与导语 / 署名整理等）；AI 总结面板收起态更低调、展开按内容自适应，生成后柔和展开；添加订阅窗口从编辑窗返回后不再缩小；横屏全部弹窗统一居中于屏幕中央；订阅管理页长按订阅源改为弹出管理菜单；
- **v5.6.53**：竖屏 AI 总结面板补全左右两侧阴影——投影由仅覆盖卡片顶边的横带改为与横屏同构的 2D 连续投影，随卡片拖动 / 展开 / 收起同步；
- **v5.6.52**：竖屏文章页右上角图标顺序调换；横屏 AI 总结面板遵循总开关；横屏与平板适配（三栏布局、全屏双页分页、横屏 AI 总结 / 翻译面板、悬浮工具栏、侧滑退出全屏、跟随系统自动旋转）；竖屏 AI 面板内收与长按菜单精简；横屏翻译状态跨方向保持；横屏图片代理修复少数派等防盗链源；iui.su「每日分享」源优化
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
