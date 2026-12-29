# 更新日志 · CHANGELOG

版本号规则：`versionName` 随功能迭代递增，`versionCode` 从 3000 起逐版 +1（当前 `6.0.2 / 3085`）。

> 说明：v1–v5.2 是项目的早期探索阶段（RSS 解析、首页列表、文章页、AI 重排版规则引擎、
> 字号拆分、内置思源字体、图注居中、深色模式等），本文件自 v5.3 起逐版记录。
> 更详细的逐版本验收记录见 [`eval/report.md`](eval/report.md)。

## v6.0.2 / 3085（2026-12-29）

- 版本号：`versionCode 3085 / versionName 6.0.2`（五处同步）。
- 文章视频播放与主题化（v7.2aw）：新增 `RssVideo` 卡片模型与 `RssVideoActivity` 全屏播放器（直链 TextureView+MediaPlayer，embed/page 视频 WebView），把 `<video>` / enclosure / 常见 iframe / 视频页链接统一归一为 `div.rss-video` 卡片；播放器顶栏、错误卡片、圆钮与进度条适配应用浅深主题令牌，两份清单注册播放器。
- 阅读页内联播放与机核视频（v7.2ax / v7.2ay）：点卡片在文章 WebView 内直接展开 `<video>` / `<iframe>` 播放，「×」恢复卡片、「全屏」进播放器；机核视频页走 `vod-file-id` + `play-auth` 与阿里云 prismplayer 2.13.2 页内播放；修复 Engadget 封面与正文同图重复、旧版 jsoup 真机 `NoSuchMethodError`。
- 站点适配器（v7.2bi）：新增 `RssIgn`（IGN 中国视频页 `data-json.mediaFiles` 720p 优先、deck 副标题、正文清理与懒图修复）与 `RssSspai`（少数派 `/api/v1/article/info/get` 视频帖 `video_code` B 站 embed + summary 副标题，图文帖保持通用抓取）；`RssVideoActivity` 直链模式原生失败自动回退 WebView HTML5 播放器。
- 通用视频抽取层（v7.2bj）：新增 `RssVideoExtract`，按序识别 `<video>/<source>`、元素 `data-*` 结构化 JSON、JSON-LD `VideoObject`（`@graph` / `contentUrl` / `embedUrl`）、`og:video`、已知 iframe、内联脚本结构化键与引号内媒体 URL 兜底；`RssService` 通用全文分支插卡并去除重复封面海报，`RssIgn` 复用该层，仅机核（令牌）与少数派（私有 API）保留专用适配器。
- 推荐源、排版与全文质量（v7.2az–v7.2bh）：新增「设计美学」分类与英文设计源、补充国内优质推荐源并全量体检；修复时间字段解析、双重转义标题、App 桩页判定、英文排印字体栈与长英文串左对齐；标题升至 24px、字号联动、链接对比度提升至 5.27:1 并加下划线、图注 13px、小标题层级归一化与顶层重复段去重。
- 回归：Unit50 **pass=1688 fail=0**（含版本同步断言）；36 源离线回归 918 篇与基线一致；模拟器 rss35（API 35）实测 IGN / 少数派 / 通用 JSON-LD 视频卡片、页内播放与全屏回退、排版与封面去重均正常，设置页显示「版本 6.0.2」，`FATAL EXCEPTION` 0；产物 20,073,530 字节，证书 SHA-1 `2c957481…` 不变；发布 Release v6.0.2。
- 截图：`screenshots/v72aw`–`screenshots/v72bj` 与 `screenshots/v602`。

## v6.0.1 / 3084（2026-12-28）

- 版本号：`versionCode 3084 / versionName 6.0.1`（五处同步）。
- 旋转流畅与横屏主题过渡（v7.2ar）：方向切换由 `onConfigurationChanged` 直接驱动、以显示旋转为准，不再等待布局；横屏主题切换改为 PixelCopy 实帧 + 860ms smootherstep 溶解；横屏下调整字号 / 字体 / 字重原位改写样式块并重排分页，实时生效。
- AI 请求修复（v7.2as）：`RssAi.chat` 温度参数改为 `(double)`，修复 Android `org.json` 缺少 `put(String,float)` 导致的 `NoSuchMethodError`，AI 总结与翻译恢复正常。
- 横竖屏阅读位置保持（v7.2at）：竖↔横切换携带阅读进度（横屏分页按页、竖屏按滚动比例）；横→竖期间隐藏列表避免闪现、新页 WebView 首绘淡入；竖→横落点直接跳到对应页。
- 横屏分页封面圆角（v7.2au）：分页 CSS 覆盖封面图为 `width:auto!important` 并保留 `border-radius:12px!important`，修复 WebView 124 分页多列下封面图旋转后圆角丢失。
- 全屏旋转稳定性（v7.2av）：竖→横交接进入全屏改为确定性同步；方向回调以显示旋转为准；pending 交接改为 180ms 二次确认才清除；快速折返不丢文章；PixelCopy 与玻璃隐藏回调加代次校验；修复横屏文章全屏下旋转方向偶发退出全屏。
- 回归：Unit50 **pass=1492 fail=0**（含版本同步断言）；模拟器 rss35（API 35，WebView 124）实测设置页显示「版本 6.0.1」、竖↔横往返 10 轮与反向横屏 / 快速折返 / 随机压力全屏保持、三栏往返与封面圆角正常，`FATAL EXCEPTION` 0；产物 20,040,762 字节，证书 SHA-1 `2c957481…` 不变；发布 Release v6.0.1。
- 截图：`screenshots/v72ar`–`screenshots/v72av` 与 `screenshots/v601`。

## v6.0.0 / 3083（2026-12-27）

- 版本号：`versionCode 3083 / versionName 6.0.0`（五处同步）。
- 添加订阅推荐（v7.2ak）：添加订阅弹窗新增「精选推荐」——5 个分类 18 个优质中文 RSS 源（科技数码 / 商业深度 / 极客工具 / 编程技术 / 生活文化），条目含名称、简介与简化地址；一行可横滑的分类标签（全部 / 各分类，选中仅文字色 + 细下划线）切换列表；无多余引导文案；打开不自动弹键盘；点击推荐源沿用搜索结果的两步订阅流程（预填编辑窗，未从文件夹进入时默认归入推荐分类）；矮屏（手机横屏）隐藏区块标题并收紧布局。
- 推荐源内容排版（v7.2al）：新增 `RssSites` 站点级清理与 `RssOschina` 接口正文，18 个推荐源逐站修复——什么值得买桌面 UA 绕过 WAF 抓取全文、钛媒体推广图与封面过滤、IT之家二维码过滤、少数派利益相关声明清理、博客园标题与摘要整理、数字尾巴图片升级 https 与大图、月光博客投票栏清理、Solidot 站介 / 回复清理、阮一峰往年回顾页脚清理、虎嗅与爱范儿元信息清理、开源中国 news / doc 接口正文等，并按需强制全文抓取。
- 界面新闻图文（v7.2am）：同一图片按 `_aNNNxNNN` 资产 ID 去重（封面 / 头图 / 正文内联只留一张）；带图注图片转 figure / figcaption；`.summery` 导语识别为 lede；头部署名 blockquote 扁平化；作者邮箱格式清洗为显示名；默认快报品牌卡封面过滤。
- 添加订阅弹窗修复（v7.2an / v7.2aq）：点击推荐源 / 搜索结果进入编辑窗再返回后窗口不再缩小（跳过键盘夹紧期间的高度计算、按可见区域重算列表高度、恢复窗口高度并重置 WRAP_CONTENT、监听 insets）；横屏所有弹窗（添加订阅 / 长按菜单 / 预览主页 / 删除确认 / 编辑订阅 / 设置确认等）统一居中于整屏中央，不再贴在左侧面板。
- 订阅管理与推荐预览（v7.2ao / v7.2ap）：订阅管理页长按订阅源改为弹出管理菜单（查看主页 / 编辑订阅 / 删除订阅 / 复制订阅地址 / 打开网站），删除仍走二次确认；推荐列表不加外显按钮，长按弹出「查看主页 / 订阅」，查看主页打开只读预览（内存抓取解析、不写数据库与已读状态、头部标注「预览 · N 篇文章」、保留刷新、点文章直接阅读）。
- AI 总结面板（v7.2ah / v7.2ai / v7.2aj）：收起态露出高度压低（竖屏 60→48dp、横屏 45→39dp），展开按内容自适应；展开 / 收起动画优化（阴影几何驱动缓存、不再逐帧模糊与二次布局、渐变矩阵复用）；生成完成后先淡出旧文案再按实测高度柔和展开、新文案淡入上移（横屏同步淡入与曲线）。
- 回归：Unit50 **pass=1471 fail=0**（含 `testV600` 版本同步断言）；模拟器 rss35（API 35）实测设置页显示「版本 6.0.0」、横屏弹窗居中与预览 / 编辑 / 返回流程正常，`FATAL EXCEPTION` 0；产物 20,032,570 字节，证书 SHA-1 `2c957481…` 不变；发布 Release v6.0.0。

## v5.6.53 / 3082（2026-12-26）

- 竖屏 AI 总结面板阴影响应修复（v7.2ag）：投影由仅覆盖卡片顶边的 34dp 横带改为与横屏 `LandSheetShadow` 同构的 2D 圆角投影，卡片顶边以下沿整高左右两侧均有向外渐隐的半影，按卡片圆角轮廓裁空后只绘制玻璃外的半影；阴影层顶部 / 左右各外扩 24dp，高度随卡片布局更新；新增 `syncAiShadow()` 在拖动跟随、回弹动画、展开 / 收起与切文章复位时同步位移。
- 版本号：`versionCode 3082 / versionName 5.6.53`（五处同步）。
- 回归：Unit50 **pass=1342 fail=0**（含 `testV72ag` 4 条与版本断言同步）；模拟器 rss35（API 35）实测竖屏手机亮 / 深色折叠与展开两侧阴影渐变、标题栏下拉收起跟随、横竖屏往返恢复，平板 2560×1600@320 三栏与 1600×2560 竖屏正常，`FATAL EXCEPTION` 0；设置页显示「版本 5.6.53」；产物 20,016,186 字节，证书 SHA-1 `2c957481…` 不变；发布 Release v5.6.53。
- 截图：`screenshots/v72ag`（8 张，阴影验证）与 `screenshots/v5653`（1 张，设置页版本号）。

## v5.6.52 / 3081（2026-12-26）

> 本版替换并撤下 v5.6.51（3080）Release；v5.6.51 不再保留。

- 竖屏文章页：右上角两个图标调换顺序——「更多」（…）在最右贴边，「AI 翻译」在其左侧。
- 横屏 AI 总结面板：遵循设置里的「在文章页显示 AI 总结卡片」总开关（与竖屏一致）——关闭后横屏三栏与全屏均不显示面板、不发起摘要请求、文章底部不再预留面板内边距，返回横屏时即时同步；重新开启即恢复折叠面板。
- 横屏与平板适配（v7.2–v7.2z）：设备横屏自动进入多栏布局——左侧图标栏（订阅 / 搜索 / 设置 / 全屏）+ 竖排分类标签 + 文章列表 + 右侧详情；订阅管理与设置改为覆盖式面板滑出（按设备自适应宽度、贴边并适配挖孔、面板内弹窗保持竖屏比例居中）；分类选中胶囊沿用竖屏原版 9-patch 并按列宽自适应；全屏模式下文章左右双页分页、横向跟手翻页、左对齐流式标题与页码，悬浮工具栏（全屏 / AI 翻译 / 更多）默认隐藏、轻点唤出、自动收起；侧滑返回 / 返回键先退出全屏；全屏进出采用 PixelCopy 实帧溶解 + 微缩放过渡。
- 横屏 AI 能力：新增横屏 AI 总结面板（普通三栏位于文章下方且左右内收 20dp，全屏位于右半侧下方并居中），半露出贴底造型、页面内克隆层实时磨砂 + 原生模糊快照兜底、圆角与投影一体化，质感与动画曲线对齐竖屏；横屏 AI 翻译渐进注入译文并随分页重排；横竖屏共享翻译开关记忆（切换方向 / 重开文章保持最后状态）；横屏图片代理复用竖屏（带 Referer / UA / 磁盘缓存），修复少数派等防盗链源图片不显示；横屏下从订阅源主页点文章直接进入全屏阅读。
- 方向与旋转（v7.2ac / v7.2ae）：`RssArticleActivity` 支持随设备横竖屏切换并在退出时保持当前方向；全部页面 `screenOrientation` 使用 `user`，遵循系统自动旋转开关（关闭时不切换）且避免 180° 倒置，修复旋转交接中待处理文章被旧尺寸误清的竞态。
- 阅读与内容细节：竖屏 AI 总结面板左右各内收 20dp 与横屏统一；深色主题 AI 面板磨砂高光减弱；文章列表长按菜单移除「字号」项；横屏悬浮工具栏图标尺寸与 1.5dp 线宽与竖屏标题栏统一；iui.su「每日分享」源优化（过滤访问计数器图片、不再误作封面或残留正文，按日期分节生成列表摘要替代固定模板）。
- 版本号：`versionCode 3081 / versionName 5.6.52`（五处同步）。
- 回归：Unit50 **pass=1338 fail=0**；模拟器 rss35（API 35）覆盖手机横屏 2400×1080、真机参数 2772×1272@560、平板 2520×1680 / 2560×1600@320 深浅主题与竖屏 1080×2400 回归，并用重力传感器实测自动旋转、锁定不切换与倒置稳定，`FATAL EXCEPTION` 0；产物 20,016,186 字节，证书 SHA-1 `2c957481…` 不变；仓库同步 `rss_src`（49 个文件）、overlay、`eval/`、`screenshots/v71ag–v72af` 并发布 Release v5.6.52（撤下 v5.6.51）。

## v5.6.50 / 3079（2026-12-23）

- 首页分类栏阴影（v7.1aa）：改为固定满强度层、不再淡入；有订阅时静置被列表遮住、下拉刷新头展开时露出，无订阅空态在分类栏下常显；阴影位于时间线之下，不压列表文字与图标。
- 顶栏阴影浓度（v7.1ab）：`RssTopShadow` 峰值日 5.5% → 7.5%、夜 8.5% → 11.5%，边缘更清晰且无台阶。
- 底纹（v7.1z / v7.1ad）：条纹瓦片再调淡为日 `243/240`、夜 `28/27`（256×16 双色 8px 硬边，nodpi 1:1）。
- 顶栏发丝线（v7.1ad–v7.1af）：移除设置 / 订阅管理 / 文章页顶栏旧硬线，四处顶栏统一为 2px 发丝线叠加在柔和阴影上（首页保留 `TitleBar` 自带线，其余三页 `topDivider` 叠加）；首页标签栏底部 `line_below_radiogroup` 保持移除，仅由阴影过渡。
- 版本号：`versionCode 3079 / versionName 5.6.50`（五处同步）。
- 回归：Unit50 **pass=1223 fail=0**；模拟器 rss35 复测首页 / 设置 / 订阅管理 / 文章页浅深两套主题：四处顶栏 y189–190 均为 2px 发丝线（首页 240/25，设置 210/23.5，管理 222.5/23.5，文章 227/20），首页标签栏底部无发丝线，阴影平滑，`FATAL EXCEPTION` 0；产物 19,962,938 字节，证书 SHA-1 `2c957481…` 不变；仓库同步 `rss_src`、overlay（版本号与底纹）、`eval/`、`screenshots/v71z–v71af` 并发布 Release v5.6.50。

## v5.6.49 / 3078（2026-12-23）

- 阅读版面引擎 v7.0：基于 50 个中英文 RSS 源（392 条真实条目）的页面逻辑调研，统一通用排版规则——标题 21sp 居中、副标题带分隔线、作者行居中、h2–h5 左侧强调竖条、封面整栏圆角与正文图圆角；提取层补全 JSON-LD / og 元数据、去壳后打分定位正文、清理来源署名行 / 阅读时长 / 标签链接列表，并过滤页面顶部短署名与推广导语；首图去重增加同主机归一化文件名匹配（v7.1b）。
- 首页筛选：右上角三横条筛选图标切换「全部 / 未读 / 已读」（持久化 `home_read_filter`），空态文案与「查看全部」按钮，文章页上 / 下篇作用域同步按筛选档位判定。
- AI 翻译平滑展示（v7.1q）：已有译文缓存直接原地淡入；新译文按段缓动展开并淡入、占位呼吸、关闭原位收拢、滚动锚定不跳动、连点可中断。
- AI 总结面板磨砂玻璃（v7.1–v7.1p）：`RssFrost` 纯 JVM 可分离盒式模糊，收起态半透明玻璃随滚动实时更新，展开 / 收起平滑无白边无断层，切换上下篇随页滑动。
- 顶栏阴影与主题过渡（v7.1s–v7.1t）：新增 `RssTopShadow` 程序化二次 ease-out 渐变 + 8×8 Bayer 有序抖动（日间峰值 5.5% / 夜间 8.5%），首页 / 订阅管理 / 设置页统一；首页阴影置于时间线列表之下，仅在下拉刷新时随刷新头露出比例淡入、只覆盖底层背景与刷新头部（v7.1y）；主题切换过渡 620→860ms，亮度纱峰值下调（DIM 0.12 / WARM 0.08）。
- 背景条纹底纹锐化（v7.1u–v7.1x）：`stripes_background.png` 改放 `drawable-nodpi` / `drawable-night-nodpi`（1:1 物理像素，256×16 无缝瓦片，纯双色 8px 硬边），日间 `244/239`、夜间 `28/26`。
- 版本号：`versionCode 3078 / versionName 5.6.49`（五处同步）。
- 回归：Unit50 **pass=1211 fail=0**；Compare 在副本 `/tmp/cmp5649` 重跑（gcores / sspai / engadget 结论不变，sspai_full 原文 4623 字，规则输出 4352 字、图片 14/14 保全），报告前 74 行更新为本次输出；产物 19,962,938 字节，证书 SHA-1 `2c957481…` 不变；仓库同步 `rss_src`、overlay（nodpi 条纹瓦片与 `apply_patches.py` 清理旧密度桶条纹）、`eval/`、`docs/layout-rules-v7.md`、`screenshots/v70–v71y` 并发布 Release v5.6.49。

## v5.6.48 / 3077（2026-12-22）

- 设置页背景改用与主页相同的条纹底纹（日 / 夜平铺位图），滚动内容透明让底纹固定透出；窗口背景统一使用 `pageBg`，不再为设置页单独使用纯色底。
- 夜间顶栏下方阴影改为柔和暗影：重制 `drawable-night*/title_bar_shadow.png` 为纯黑渐变（顶部 α56≈22%，按 `(1-y/44)^1.7` 在 15dp 内衰减为零），替换原先的白色渐变提亮；日间阴影保持不变。
- 文章页段落翻译失败后可直接点击失败块重试缺失段落（`retryTranslate` JS 桥接 → 仅请求未译段落，成功块点击无副作用）；失败文案改为「翻译失败，点击重试」，失败配色更低调（日间 `#9c6259` / 夜间 `#b98f89`，仍满足 WCAG AA）。
- 设置页卡片晕影重做：全分辨率解析式高斯阴影（圆角矩形 SDF + `erfc` 尾部）+ 8×8 Bayer 量化感知抖动（`dither = 255/luma`，恰好一个输出灰阶），14dp 模糊在 16dp 边距内衰减为零，柔和细腻、无断层、无屏幕边缘裁切。
- 版本号：`versionCode 3077 / versionName 5.6.48`（五处同步）。
- 回归：Unit50 **pass=1100 fail=0**；Compare `v50/*.jsonl` 与上版逐字节一致；模拟器实测（关于卡片显示「版本 5.6.48」、点击版本号提示「已是最新版本」、设置页卡片晕影完整、夜间阴影与底纹正常）。

## v5.6.47 / 3076（2026-12-21）

- 设置页关于卡片：「发现新版本」提示并入版本号同一行「版本 5.6.47 · 发现新版本 vX.Y.Z」（强调色、整行可点直达 Release 页），不再单独占一行；普通 / 检查中 / 提示态切换与点击动作顺序修正（先装检查监听再发起检查，避免缓存命中时提示点击被覆盖回重新检查）。
- AI 翻译新增「忽略系统语言」子选项（位于「翻译模式 → 翻译常开」下，默认关闭）：
  - 关闭（默认）：与系统语言相同的文章也照常翻译，保持原有行为；开启：跳过与系统语言相同的内容，保持原文、不发起翻译请求（标题栏翻译按钮仍可手动启用）。
  - 离线文字系统判定 `RssLang`（汉字 / 假名 / 谚文 / 拉丁 / 西里尔 / 阿拉伯 / 天城 / 泰 / 希腊 / 希伯来，样本字母不足或未知语言保守不跳过）；设置页与文章页 `onResume` 实时响应切换。
  - 布局：说明文字位于子选项上方，子选项为带独立分隔线的标准设置行（「忽略系统语言　开启 / 关闭」），仅「翻译常开」显示、「手动启用」隐藏，分隔线间距与相邻行一致。
- 版本号：`versionCode 3076 / versionName 5.6.47`（五处同步）。
- 回归：Unit50 **pass=1081 fail=0**；Compare `v50/*.jsonl` 与上版逐字节一致；模拟器实测（关于卡片版本行单行更新提示与点击打开 Release、AI 翻译子选项显隐 / 切换 / 持久化、模拟 OpenAI 接口验证跳过与翻译行为）。

## v5.6.46 / 3075（2026-12-21）

- 主题切换加入「开灯 / 关灯」柔和过渡（`RssThemeTransition` + `RssMotion.smootherstep`）：
  - 切换时用 `decor.draw(canvas)` 冻结旧画面快照，在原有 Activity 内换好新主题，旧快照以 `smootherstep` 曲线在 620ms 内淡出，新主题自下而上显现；过渡中段叠加半正弦亮度纱（变深色压暗 15%，变浅色暖白 10%，`0xfffff1d8`），首尾为 0 不影响正常画面；溶解结束后再切换系统栏图标；快速连点先取消旧过渡不叠层、不泄漏；纯视图层效果，不重建 Activity。
  - 设置页主题分段按钮先行翻转：点击立即切换胶囊选中态（旧配色下），快照与整页重建经 `scheduleThemeTransition()`（`OnPreDrawListener` → 下一帧绘制后执行 + 64ms 兜底）延后，按钮不再慢一拍；`RssPrefs.setThemeMode` 改用 `apply()` 异步落盘。
  - 全局同步换肤：`RssTheme` 记录主页（`noteHome` + 弱引用），设置页应用新主题后立即 `rethemeBackgroundHome()` 对后台主页原地换肤并标记已应用；`refreshInPlace` 主页分支改为同步刷新，从设置页返回主页首帧即为新主题，不再二次过渡。
- 版本号：`versionCode 3075 / versionName 5.6.46`（五处同步）。
- 回归：Unit50 **pass=1070 fail=0**；Compare `v50/*.jsonl` 与上版逐字节一致；模拟器实测（设置页浅↔深双向 10× 放慢连拍逐帧采样：首帧胶囊已翻转、背景 620ms 单调平滑溶解无闪帧；0.12s 快速连点无崩溃且终态一致；返回主页首帧即新主题）。

## v5.6.45 / 3074（2026-12-21）

- 新增订阅源「媒体主页」弹窗（取代 v5.6.44 的全屏独立页）：
  - 入口：订阅管理订阅源菜单「查看主页」（首项）、文章页右上角「更多」菜单「查看主页」（首项）、首页 / 弹窗内文章长按菜单「查看主页」（首项）。
  - 结构：一张 14dp 圆角卡片，外层 24dp 侧边距 + 柔和光晕，背景压暗 0.56；自上而下为封面报头区（158dp）→ 胶囊操作栏 → 本源文章列表。
  - 封面报头区：取本源最新文章首张配图 `CENTER_CROP` 铺满，底部 108dp 渐变遮罩，左下 25sp 思源宋体粗体标题 + 12.5sp 副标题（分类 · 文章数 · 未读数，失败时提示上次刷新失败）；无图时随机从八种传统色（遠州鼠 / 落栗 / 蘇芳 / 石竹 / 枯草 / 柳煤竹茶 / 錆青磁 / 鳩羽紫）取一色作纯色封面（相邻不重复），不压黑色渐变遮罩，标题与副标题以白字＋淡墨投影直接绘制（与照片封面一致）；卡片背景改为两段式圆角 `SheetBackdrop`，纯色封面圆角不再有白边；文本框取消子视图裁剪并增加顶部留白，标题投影不再被裁切。右上角半透明深墨圆盘「×」关闭按钮（白色字形 + 浅色描边 + 阴影，亮 / 暗封面均可辨）。
  - 胶囊操作栏：「标为已读」（强调色胶囊）与「刷新」（幽灵胶囊）带与设置卡片一致的柔和晕影（半分辨率位图自绘，晕影留白 14dp 不裁切），按压缩放 0.94 / 回弹 1.0 动效。
  - 文章列表：复用首页行样式并隐藏源名，40 篇 / 页上拉加载，下拉仅刷新本源；「标为已读」确认后把本源全部未读标为已读；空态 / 错误态使用 RSS 强调色按钮；长按弹出文章菜单；点击文章进入文章页时携带本源作用域，上 / 下篇只在本源内移动。
  - 联动：同一时间仅一个弹窗，按宿主 Activity 校验（从文章页打开的弹窗与文章页返回键 / onResume 协作）；弹窗关闭后通知订阅管理刷新未读数。
- 设置页底部版本号支持点击检查更新：点击后显示「版本 5.6.45 · 检查中…」，直接请求 GitHub Releases（绕过缓存与失败节流）；发现新版显示「发现新版本 vX · 点击查看」并 Toast，已是最新 / 检查失败分别给出提示。
- 版本号：`versionCode 3074 / versionName 5.6.45`（五处同步）。
- 回归：Unit50 **pass=1062 fail=0**；Compare `v50/*.jsonl` 与上版逐字节一致；模拟器实测（订阅管理 / 文章页 / 首页长按入口打开媒体主页、有图与纯色封面亮暗两态、无遮罩无白边、标题投影完整、胶囊按压、标为已读、按源刷新与分页、本源上下篇、空态、点击版本号检查更新）全部通过。

## v5.6.44 / 3073（2026-12-21）

- 订阅源独立内容页（内部迭代版本，未单独发布）：订阅管理订阅源菜单新增「查看内容」入口，进入该源全屏文章列表（分页 / 下拉仅刷新本源 / 标为已读 / 空态错误态）；文章页上 / 下篇作用域按源限定（`RssStore.getScopeArticleIdsForFeed` + `RssArticleActivity` 的 feed 作用域重载）。
- 该形态随后在 v5.6.45 改为弹窗式「媒体主页」，入口、按源刷新、分页与上下篇作用域逻辑沿用。
- 版本号：`versionCode 3073 / versionName 5.6.44`（五处同步）。
- 回归：Unit50 pass=1042 fail=0；Compare 字节一致；模拟器实测通过。

## v5.6.43 / 3072（2026-12-21）

- 修复「翻译后返回列表再次进入，部分段落的译文消失」：
  - 根因一：重进文章时只在缓存**全量**（`trMap.size() >= trParas.size()`）的情况下逐段注入；部分缓存被当作「未缓存」直接 `startTranslate()`，而 `startTranslate()` 只请求缺失段落并注入新结果，从不注入已有缓存段 → 之前已译好的段落重进后不再出现。
  - 根因二：`persistTranslations()` 在后台线程并发写整份快照，`RssStore.saveTranslations` 直接覆盖；旧线程的旧快照可能覆盖新快照，丢掉刚译完的段落。
  - 修复一：`RssArticleActivity` 新增 `restoreTranslations()`——先注入 `trMap` 中所有已有译文（无论缓存是否完整），再检测缺失并调用 `startTranslate()` 补齐；`pageLoading` 期间返回，由 `onPageFinished` 再次调用。`adoptRendered`、`applyReload`、`applyInPlaceUpgrade`、`onPageFinished`、`toggleTranslate` 五个调用点统一改用 `restoreTranslations()`。
  - 修复二：`RssStore.saveTranslations` 在同一 `tr_sig` 下与库中旧缓存 `decodeMap` → `putAll` → `encodeMap` 合并写回，并发快照不再丢段落。
- 版本号：`versionCode 3072 / versionName 5.6.43`（五处同步）。
- 回归：Unit50 **pass=1023 fail=0**（新增 `testV5643`）；Compare `v50/*.jsonl` 与上版字节一致；模拟器实测 `tr_slow` 中途返回造成部分缓存（如 `[0,1]`、`[0,1,2]`）后重进：已缓存段落立即显示、缺失段落自动补翻，最终 31/31，`tr_cache` 单调增长（3→29→31、3→21→31、2→31）；全量缓存重进立即 31/31；v5.6.42 回归（热启动早点击、手动关闭隔离）通过。

## v5.6.42 / 3071（2026-12-21）

- 修复「文章使用翻译后返回列表，再次进入有一定概率无法启用翻译」：
  - 根因一：手动翻译模式下每次进入文章都按全局默认重置为关闭，未记住用户在该文章的手动开关。
  - 根因二：页面尚未加载完就点击翻译按钮时，点击被 `!loaded` 直接吞掉。
  - 根因三：异步加载回调（`onPageFinished`）与页面切换/原地升级竞争，过期回调可能把旧页面状态写回。
  - 修复：新增会话级 `TR_MANUAL_ON`（LRU 64，按文章 key 记忆手动开关，`adoptRendered` 优先采用）；新增 `trPending`（承接加载前点击，加载完成后 `adoptRendered` 采纳）；新增 `pageLoading` + `pageGen` 代际守卫（`loadPageInto` 递增代际并置 `pageLoading=true`，`startTranslate` / `injectTranslation` 在加载期间直接返回，`onPageFinished` 忽略过期回调，`promoteNow` 清理标志并递增代际）。
- 添加订阅弹窗按钮顺序调整为「确定、取消、搜索订阅源 / 输入链接」（搜索模式为「搜索、取消、输入链接」）。
- 来源显示：曾评估在文章页增加来源行，确认文末已有来源后按用户要求完整回退，未保留改动。
- 版本号：`versionCode 3071 / versionName 5.6.42`（五处同步）。
- 回归：Unit50 **pass=1013 fail=0**（新增 `testV5642`）；Compare `v50/*.jsonl` 字节一致；模拟器实测列表→文章→翻译 31 段→返回→再进入自动恢复且按钮显示「关闭 AI 翻译」，热启动 0.08s 早点击成功，手动关闭后返回保持关闭且不影响其他文章，添加订阅弹窗链接 / 搜索模式按钮顺序与键盘弹出时布局完整。

## v5.6.41 / 3070（2026-12-20）

- 修复「只看未读」模式下文章页上一篇 / 下一篇来回切换时加载的文章不断漂移（跳篇）：
  - 根因：每次打开或切到一篇文章都会 `setRead(id, true)`，未读集合随每次切换收缩；原实现每次都用 `getAdjacentArticle` 重新执行「最近的未读」SQL（`IFNULL(a.read,0)=0 OR a.id=?`），刚读过的文章被排除，于是 5→上一篇 4、再下一篇跳过已读的 5 到 6、再上一篇又从 6 回 4，来回切换落点不断变化。正常模式（无 `unreadOnly`）SQL 结果稳定，不受影响。
  - `RssStore` 新增 `getScopeArticleIds(category, keyword, unreadOnly, includeId)`：按列表同一过滤与排序（`pub_time DESC, id DESC`）一次性抓取该作用域的有序 id 序列；`includeId` 把刚打开（已被标已读）的当前文章保留在序列中，保持它在未读列表里的原位置。
  - `RssStore` 新增 `getNeighborInSequence(ids, currentId, dir)`：在序列内取 `index ∓ 1`，越界返回 null，不再依赖已读状态的动态 SQL。
  - `RssArticleActivity` 新增 `scopeOrder` 字段与 `resolveNeighbor()`：`load()` 在 `setRead` 后抓取一次序列，`prepareIncoming()` 复用同一序列解析目标的 prev / next；无序列（如小部件直接启动）回退旧 `getAdjacentArticle`。序列在 Activity 生命周期内固定，上下篇成为稳定的线性路径，来回切换不再漂移。
- 订阅搜索弹窗：结果列表按可用高度动态收缩（`fitResults`），键盘弹出时底部按钮不再被压扁；删除从未填充的 `modeRow` 空条。
- 移除 `RssDialog` / `RssArticleActivity`（CapsuleHint）/ `RssSettingsActivity` 三处 `if (Build.VERSION.SDK_INT >= 21)` 的 `setShadowLayer` 守卫（软件 Canvas 全 API 可用）。
- 版本号：`versionCode 3070 / versionName 5.6.41`（`apktool.yml`、`AndroidManifest.xml`、关于卡片、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java` 同步）。
- 回归：Unit50 **pass=997 fail=0**（新增导航序列修复断言并同步旧断言）；Compare `v50/*.jsonl` 与上版字节一致；模拟器实测只看未读开启时从 id5 往返 `4↔5` 稳定、连续下篇 6→7→8→9→10 不跳篇、从首篇连续下篇 1→2→3→4→5→6 再上一篇回 5，正常模式 5↔4 稳定。

## v5.6.40 / 3069（2026-12-20）

- 统一收紧全部弹窗：内容对齐 16dp 单槽位、高度更紧凑（菜单类约 −13%，确认 / 输入类约 −11%）：
  - 卡片内边距 `16dp 水平 / 12dp 垂直`（原四边 16dp）；标题、正文、输入框、分隔线、表单标签、复选框行、按钮行不再额外叠加 8dp 水平缩进，统一落在 16dp 内容槽位。
  - 标题非居中 `(0,2,0,8)` / 居中 `(4,2,4,10)`；正文 `(0,0,0,12)`；输入框 `(12,9,12,9)`（高约 39dp）；输入壳与表单壳 `(0,2,0,8)`；字段标签去 2dp 缩进、字段间距 10→8dp、标签到输入框 5→4dp；复选框行 `(10,6,10,6)` 去掉左右 8dp margin。
  - 按钮 `(12,7,12,7)`、`minHeight 32dp`（原 14/9/36）；按钮行 `(0,6,0,2)` 右缘齐 16dp。
  - 菜单项 `(16,12,16,12)`（每项高约 51→45dp）；分隔线 `divider(0,0)` 与内容同槽位（原内缩 16dp）；删除底部 6dp 占位，卡片底不再多出 22dp。
  - `RssDialogs.showAddFeedDialog`：body `(0,2,0,8)`、`urlTip` / `searchStatus` 去 2dp 缩进、结果分隔线 `divider(0,0)`。
  - 晕影、圆角 14dp、描边、24dp 侧边距与 `HaloFrame` 机制（v5.6.39）保持不变。
- 版本号：`versionCode 3069 / versionName 5.6.40`（`apktool.yml`、`AndroidManifest.xml`、关于卡片、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java` 同步）。
- 回归：Unit50 **pass=978 fail=0**（新增 `testV5640`）；Compare `v50/*.jsonl` 字节一致；模拟器实测文件夹菜单 946×791px（原 909，−13%）、分隔线距卡边 43px≈16dp、删除确认 480→429px、重命名输入 460→406px、编辑订阅 946×836px，顶底留白对称。

## v5.6.39 / 3068（2026-12-20）

- 弹窗四周阴影改为自绘柔和晕影，替换平台 `elevation` 阴影：
  - 根因：`elevation 10dp` 阴影依附卡片 RenderNode，主光偏右下、左上偏淡，且 `wrapInMargin` 垂直仅留 16dp，`WRAP_CONTENT` 弹窗窗口把底部扩散裁成水平硬边。
  - `RssDialog` 去掉 `setElevation`；`wrapInMargin` 返回自定义 `HaloFrame extends FrameLayout`：`onDraw` 先画晕影，`dispatchDraw` 再画卡片本体。
  - 复用设置页 `CardBox` 配方：软件 Canvas 以 0.5× 半分辨率 `setShadowLayer` 一次绘制圆角矩形（圆角 14dp 同 `cardBg()`）并缓存 ARGB 位图（尺寸变化重建、`onDetachedFromWindow` 回收），硬件 Canvas 以 `FILTER_BITMAP_FLAG` 画回全尺寸。
  - 参数：`HALO_BLUR = 16dp`、`HALO_DY = 3dp`，浅色 `0x30000000`（19% 黑）/ 夜间 `0x66000000`（40% 黑）；外层垂直 padding 16→22dp（水平 24dp 不变），四周渐隐完整无裁剪。
- 版本号：`versionCode 3068 / versionName 5.6.39`；Unit50 **pass=959 fail=0**（新增 `testV5639`）；模拟器实测菜单卡片背景 139–140、近边 130–132（暗 8–9 级）、约 40–50px 四向对称渐隐，与设置页卡片同观感。

## v5.6.38 / 3067（2026-12-20）

- 文章页上下篇切换胶囊加上与设置卡片一致的柔和晕影：
  - `RssArticleActivity` 新增内部类 `CapsuleHint extends TextView`，复用设置页 `CardBox` 配方：`HALO_BLUR = 12dp`、`HALO_DY = 2dp`、浅色 `0x0f000000` / 夜间 `0x40000000`、圆角 16dp；半分辨率（0.5×）软件 Canvas `setShadowLayer` 一次绘制并缓存，`draw()` 先画晕影再画胶囊本体，尺寸变化重建、`onDetachedFromWindow` 回收。
  - 视图四周预留 `HALO_PAD = 12dp`：`hintBg()` 经 `InsetDrawable` 内缩，胶囊本身尺寸 / 圆角 / 描边不变；`setPadding` 须在 `setBackgroundDrawable` 之后（否则被背景 padding 覆盖）。
  - 槽位与几何：`topMargin = dp(30 - HALO_PAD)`、`applyPagerOffset` 公式抵消边距，胶囊实际位置与 v5.6.37 一致；提交出画行程按含晕影整高计算，随切页一起滚出。
- 版本号：`versionCode 3067 / versionName 5.6.38`；Unit50 **pass=944 fail=0**（新增 `testV5638`）；模拟器实测白底 255→边缘 247–248（约 7–8 级 / 30px 渐隐），与设置卡片 242→234 同观感。

## v5.6.37 / 3066（2026-12-20）

- 文章上下篇切换：胶囊提示随提交回弹完全滚出视口，不再在换页后滞留淡出：
  - 根因：提交回弹结束时接缝到达舞台边缘，胶囊仍按居中公式停在边缘约半颗高度，直到动画结束进入 `onPagerCommitted` 才 `hideNavHintQuick()` 在已换页后原地淡出，观感割裂。
  - `applyPagerOffset(offset)` 拆为单参委托 + `applyPagerOffset(offset, exitP)`；`exitP` 为提交回弹进度（0..1），拖拽与取消回弹传 0，原有居中和取消行为不变。
  - 出画推移 `exit = sign * (h / 2 + 2dp) * min(1, exitP)`（PREV 向下、NEXT 向上，沿用实测胶囊高度 `h`）叠加到 `translationY`；`exitP = 1` 时胶囊整体越过舞台边缘 2dp、被完全裁切。
  - `animatePagerTo` 更新回调仅在 `commit` 时传入 `getAnimatedFraction()`（满幅拖拽 `from == to` 也能推进）；`onPagerCommitted` 改 `hideNavHintNow()`（动画结束时已出画，落地直接收起）；取消路径保留 `hideNavHintQuick()`。
- 版本号：`versionCode 3066 / versionName 5.6.37`（`apktool.yml`、`AndroidManifest.xml`、关于卡片、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java` 同步）。
- 回归：Unit50 **pass=928 fail=0**（新增 `testV5637` 重载 / 提交进度 / 推移公式与几何边界 / 提交立即收起 / 取消快速淡出断言）；Compare `v50/*.jsonl` 字节一致；10 倍动画时长逐帧截图验证 PREV / NEXT 胶囊在动画结束前完全滚出（舞台内额外胶囊像素归零），落地无残影，1x 实时正常。

## v5.6.36 / 3065（2026-12-20）

- 「进入上一篇」预览钉到上一篇文末，修复胶囊压住被截断正文：
  - 根因：暂存预览页（`incomingWeb`）从未滚动——`DIR_NEXT` 方向它从底部进入、显示页顶正确；`DIR_PREV` 方向接缝处露出的却是首屏被页底硬切的半截正文，没有页脚留白，胶囊居中必压字；提交后新页停在开头也与拖动所见不一致。
  - 新增 `PIN_BOTTOM_SCRIPT` / `withBottomPin(html)`，仅 `DIR_PREV` 暂存页在 `</body>` 前注入钉底脚本：加载即 `scrollTo(0, scrollHeight)`，`load`（捕获，覆盖懒加载图片）/ `resize` / `scroll` / `ResizeObserver` 自动重钉，`window.__rssPinBottomStop()` 释放。
  - `prepareIncoming` 按方向注入；复用已就绪暂存页为 PREV 时再钉一次；`onStagingPainted` 显示 / 晋升前再钉；`promoteNow` / `fallbackPromote` 在接管前释放；新增 `evalJs(WebView, js)` 重载。
  - 无页脚文章追加 `<style id="rss-tail">.rss-wrapper{padding-bottom:36px !important;}</style>` 补齐收尾留白。
  - `showNavHint` 预先 `measure` 胶囊（`getHeight()` / `getMeasuredHeight()` / `dp(30)` 回退）；居中公式校准为 `seamY + dp(1) - h / 2 - dp(30)`。
  - 行为：PREV 成为连续流转——拖动时上一篇末尾（末段正文 + 页脚「来源 / 查看原文」+ 36dp 留白）从接缝上方向上展开，提交落在上一篇末尾，继续上滑读上一篇正文。
- 版本号：`versionCode 3065 / versionName 5.6.36`。
- 回归：Unit50 **pass=911 fail=0**（新增 `testV5636`）；模拟器实测胶囊上下间隙各 67px、中心偏差 0px，刚打开即快速下拉的 `promotePending` 路径同样正确。

## v5.6.35 / 3064（2026-12-20）

- 切换胶囊在两篇内容间垂直居中：按实测高度定位 `translationY = seamY + dp(2) - h / 2 - dp(30)`（布局顶距 30dp），胶囊中心落在页脚留白与标题留白间隙中点（约接缝下方 2dp），不压正文 / 标题。
- 版本号：`versionCode 3064 / versionName 5.6.35`；Unit50 **pass=892 fail=0**；模拟器逐像素验证偏差约 0.5dp。

## v5.6.34 / 3063（2026-12-20）

- 切换胶囊收进页眉留白，不再覆盖正文 / 标题：拖动时置为 `seamY - dp(30) + dp(4)`（接缝下方 4dp 的新页页眉留白内，随两页平移并由舞台裁切）；提交时 `hideNavHintQuick()` 在留白内溶出。
- 版本号：`versionCode 3063 / versionName 5.6.34`；Unit50 **pass=894 fail=0**。

## v5.6.33 / 3062（2026-12-20）

- 切换胶囊改为附着接缝随新内容展开 / 收起：新增 `positionNavHint(gravity)`，预览拖拽时胶囊钉在两页接缝并随拖拽平移（下拉在接缝下方 2dp、上滑在接缝上方 12dp），由 `PagerStage` 边界自然裁切；首 / 末篇边缘提示仍停顶部 30dp / 底部 26dp 原槽位。提交立即 `hideNavHintNow()`，取消 `hideNavHintQuick()` 淡出。
- 版本号：`versionCode 3062 / versionName 5.6.33`；Unit50 **pass=894 fail=0**。

## v5.6.32 / 3061（2026-12-20）

- 文章切换过渡标识统一为顶部胶囊：移除 v5.6.31 的 42dp 载入缓冲带（呼吸圆点、进度细线、分隔线）与两页衔接阴影（日 / 夜渐变），只保留纯页面平滚；复用「已经是第一篇」胶囊样式（`panelBg` 圆角 16dp + 0.5dp `divider` 描边 + 12.5sp `meta` 字），拖拽显示「进入上一篇 / 进入下一篇」，透明度 `hintAlpha(offset, 64dp)` 缓入；无相邻篇时同位置显示边缘提示。
- `RssArticleNav` 移除 `bandLabel / bandAlpha / bandFill`，新增 `hintLabel / hintAlpha`。
- 版本号：`versionCode 3061 / versionName 5.6.32`；Unit50 **pass=893 fail=0**。

## v5.6.31 / 3060（2026-12-20）

- 文章切换卡顿优化——双页对称 `PagePane` 架构，提交即角色互换零重载：
  - 暂存页与主页同构（独立 WebView、页面底色加载遮罩、按文章 Referer 的图片拦截、带 owner 的 `ScrollBridge`、回调按 `wv == webView / incomingWeb` 动态分流）。
  - `prepareIncoming` 在后台线程一次完成相邻文章渲染与作用域邻居解析（`Rendered`）；`promoteNow` 只交换引用并 `adoptRendered` 接管，不再 `loadDataWithBaseURL` 重载或二次拼装；慢页走 `promotePending` + 2.5s 看门狗 `fallbackPromote`。
  - 滚动上报经 150ms 去抖再决定暂存方向，主页面首绘 320ms 后 / 晋级后 480ms 才启动下一轮暂存；`aiGen / trGen` 代数隔离迟到回调。
  - 曾加入「进入上 / 下一篇」42dp 载入缓冲带，v5.6.32 按反馈移除。
- 版本号：`versionCode 3060 / versionName 5.6.31`；Unit50 **pass=894 fail=0**。

## v5.6.30 / 3059（2026-12-20）

- 文章页顶部下滑读上一篇 / 尾部上滑读下一篇：
  - 列表作用域：`RssFragment` 打开文章时传入 `currentCategory / keyword / unreadOnly`；`RssStore.getAdjacentArticle` 在相同过滤条件与 `pub_time DESC, id DESC` 排序下按 `(pub_time, id)` 取相邻篇（只看未读时保留当前篇位置，搜索关键词同样生效）。
  - 手势与平滚：`PagerStage` + `ScrollBridge`（页面脚本上报 `scrollY / maxScroll`）；滚到顶 / 底后继续下拉 / 上滑超过 8dp 接管，上 / 下一篇以 1:1 跟手平滚进入；取消或不足 22% 页高（且速度 ≤ 650px/s）按 `RssArticleNav.settleDuration`（170–320ms，无过冲回弹）柔和归位，达到阈值或轻扫 > 650px/s 提交。
  - 首 / 末篇阻尼 `rubberBand`（上限 min(12% 页高, 72dp)）+ 边缘提示胶囊「已经是第一篇 / 已经是最后一篇」。
  - 新增纯规则类 `RssArticleNav.java`（`rubberBand / shouldCommit / settleDuration / previewDirection / progress`，无 Android 依赖）。
- 版本号：`versionCode 3059 / versionName 5.6.30`；Unit50 **pass=861 fail=0**。

## v5.6.29 / 3058（2026-12-20）

- 设置页与订阅管理页顶栏阴影改为叠加层，消除阴影下方纯色覆盖带：
  - 根因：`titlebar.xml` 中 15dp 的 `title_bar_shadow` 占位留在 `titleRoot` 内，下方滚动容器通过 `BELOW titleRoot` 从占位底部开始，阴影区域底层实际是根布局纯色背景，滚动内容在阴影底部被硬裁断。
  - `RssSettingsActivity` / `RssManageActivity`：移除 `titleRoot` 内的 `title_bar_shadow` 占位并 `setClipChildren(false)`；新增 `topShadow`（`RssTheme.drawable(title_bar_shadow)`，随主题解析）与 `topDivider`（`divider_bg`，高 `bar_divider_height`）作为叠加层置于滚动内容之上（`BELOW titleRoot`，不可点击 / 聚焦）。
  - `RssScrollView` / 订阅管理 `ListView` 保持 `clipToPadding=false`，顶部 padding 设为 `title_bar_shadow_height`（系统栏 insets 回调同步），首行位置不变，滚动时卡片 / 订阅行从半透明阴影下穿过。
- 版本号：`versionCode 3058 / versionName 5.6.29`（`apktool.yml`、`AndroidManifest.xml`、关于卡片、`RssUpdate.CURRENT_VERSION`、`eval/Compare.java` 同步）。
- 回归：Unit50 **pass=822 fail=0**（新增 `testV5628` 阴影叠加层 / 顶部 padding 断言、`testV5629` 版本四处与更新提示边界）；Compare `v50/*.jsonl` 字节一致、报告前 74 行仅版本号差异；模拟器实测设置页与订阅管理页滚动内容从阴影下穿过、深浅色与主题切换正常；关于卡片显示「版本 5.6.29」，`FATAL EXCEPTION / too large = 0`。

## v5.6.27 / 3056（2026-12-20）

- 主题切换消除抖动（原地重建，不再 `Activity.recreate()`）：
  - 新增 `RssTheme`：设置页 `rebuildPageKeepingScroll()` 重新 setContentView 并保留滚动位置；首页原地刷新系统栏、标题栏背景 / 文字色与左右图标（反射 `TitleBar` 私有图标列表）、`RssFragment.applyTheme()`、`RssAdapter` 按 `night` 重建行背景；其余页回退 recreate 且 `overridePendingTransition(0, 0)`。
  - 新增 `RssScrollView.restoreScrollY(y)`：首个 `onLayout` 内容高度可用时直接 `scrollTo`，首帧即定位到原滚动位置；`BaseActivity.onResume → syncTheme` 优先原地刷新并通过 `RssPrefs.noteThemeApplied` 防止返回首页时二次重建。
  - `RssPrefs.themedContext(base)` 按 `theme_mode` 生成对应夜间配置的 Context，标题栏、返回键、Tab 指示条、列表行背景、设置页根背景等资源统一按目标主题解析；`RssColors.isNight` 在「跟随系统」时改读 `RssPrefs.systemNight()`，避免旧 Resources 配置。
  - 设置页点击主题：仅当昼夜状态实际变化才原地重建，否则只更新选中样式；AI / 翻译提示词编辑同样改为原地重建并保留滚动位置。
- 状态栏图标随主题同步：`RssSystemBars.updateLightStatusBar` 在 Android 11+ 同时同步 decor 的 `SYSTEM_UI_FLAG_LIGHT_STATUS_BAR / LIGHT_NAVIGATION_BAR`，修复深色模式深底深字（v5.6.26 已存在）。
- 关于卡片新增新版本更新提示：
  - 新增 `RssUpdate`：请求 GitHub `releases/latest`（`RssFetcher.fetchJson`，`Accept: application/json`），解析 `tag_name` / `html_url`，按数值分段与 `CURRENT_VERSION = "5.6.27"` 比较（如 `v5.10.0 > v5.9.9`）；成功缓存 6 小时，失败 60 秒冷却并回退旧缓存。
  - 有新版本时在「版本 5.6.27」下方显示蓝色「发现新版本 vX.Y.Z · 点击查看」，点击 `ACTION_VIEW` 打开 Release 页；无更新 / 请求失败 / 当前为最新时隐藏。
- 版本号四处同步为 **3056 / 5.6.27**（`apktool.yml`、`AndroidManifest.xml`、`RssSettingsActivity`、`eval/Compare.java`）。
- 回归：Unit50 **pass=798 fail=0**（旧版本断言更新为 5.6.27 / 3056，新增 `testV5627`）；Compare `v50/*.jsonl` 字节一致、前 74 行仅版本号差异；模拟器实测：设置页滚动 150px 后 深色→浅色→深色 录屏 19 帧单帧直达无黑 / 白帧、切换前后对齐 dy=0，返回首页 39 帧全程深色无浅色闪入；深浅色状态栏图标与列表行背景正确；真实 GitHub 请求缓存 v5.6.26 不提示，注入 v5.99.0 后提示出现且点击打开浏览器；`FATAL EXCEPTION / too large = 0`。

## v5.6.26 / 3055（2026-12-19）

- 设置页间距整体收紧一档（紧凑约 30%，节奏比例不变）：
  - 令牌新值：`SPACE_FIRST_TOP 20 → 14`、`SPACE_SECTION_TOP 24 → 16`、`SPACE_SECTION_BOTTOM 10 → 8`、`SPACE_HINT_TOP 8 → 6`、`SPACE_HINT_BOTTOM 10 → 8`、`SPACE_PAGE_BOTTOM 24 → 20`、`SPACE_GROUP 16 → 12`、`SPACE_LABEL_CONTROL 8 → 6`、`SPACE_GROUP_AFTER_DIVIDER 12 → 10`。
  - 墨迹距：标题栏 → 首节 32dp（原 38）、标题 → 卡片 23dp（原 25）、卡片 / 提示 → 下一节 31dp（原 39–41）、卡片 → 提示 22dp（原 24–25）；卡内 label → 控件 6dp、控件 → label 12dp、分隔线 → label 10dp。
  - v5.6.24 的卡片四边 12dp 内边距、光晕与圆角参数未动；调用点结构、配色、功能逻辑不变。
- 回归：Unit50 **pass=771 fail=0**（v5.6.24 / v5.6.25 版本断言更新为 3055 / 5.6.26，v5.6.25 令牌数值断言改为收紧值，新增 `testV5626` 10 条断言）；Compare `v50/*.jsonl` 字节一致、前 74 行仅版本号差异；模拟器实测浅 / 夜间间距一致，`too large / FATAL = 0`。

## v5.6.25 / 3054（2026-12-19）

- 设置页垂直间距：统一模块节奏（标题 / 卡片 / 提示 / 卡内分组）：
  - **新增节奏令牌**：`SPACE_FIRST_TOP = 20f`（标题栏 → 首节标题）、`SPACE_SECTION_TOP = 24f`（上一模块 → 节标题）、`SPACE_SECTION_BOTTOM = 10f`（节标题 → 本卡）、`SPACE_HINT_TOP = 8f`（卡片 → 提示）、`SPACE_HINT_BOTTOM = 10f`（提示 → 下一节标题）、`SPACE_PAGE_BOTTOM = 24f`（页尾）、`SPACE_GROUP = 16f`（卡内分组）、`SPACE_LABEL_CONTROL = 8f`（label → 控件）、`SPACE_GROUP_AFTER_DIVIDER = 12f`（分隔线 → label）；注释写明墨迹测量口径与 12dp 光晕预留的换算。
  - **标题节奏一致**：8 处节标题全部改用令牌（首节 `SPACE_FIRST_TOP`，其余 `SPACE_SECTION_TOP / SPACE_SECTION_BOTTOM`，不再有 `dp(18)/dp(26)/dp(10)` 原始字面量）；`collapsibleHeader` 删除 `line.setMinimumHeight(dp(30))`，AI 总结 / AI 翻译折叠标题与普通标题同高（容器 148px）。
  - **提示统一**：新增 `hintLp(padH)`（左右 `padH + 4` 与标题同栏、`topMargin = SPACE_HINT_TOP`、`bottomMargin = SPACE_HINT_BOTTOM`），5 处 hint 全走该方法并 `setIncludeFontPadding(false)`，消除默认字体留白导致的间距失真。
  - **卡内分组统一**：字体卡与翻译卡 label → 分段控件用 `SPACE_LABEL_CONTROL`；控件 / 预览 → 下一 label、预览面板上方、分隔线上方用 `SPACE_GROUP`；分隔线后 label 用 `SPACE_GROUP_AFTER_DIVIDER`。v5.6.24 的 12dp 卡内边距、光晕与圆角参数未动。
- 回归：Unit50 **pass=758 fail=0**（版本断言更新为 5.6.25 / 3054，新增 `testV5625` 26 条断言）；Compare `v50/*.jsonl` 字节一致、前 74 行仅版本号差异；模拟器实测墨迹距：标题栏 → 首节 38dp、标题 → 卡片 25dp、卡片 / 提示 → 下一节 39–41dp、卡片 → 提示 24–25dp，卡内 label → 控件 8dp、控件 → label 16dp；浅 / 夜间一致，`too large / FATAL = 0`。

## v5.6.24 / 3053（2026-12-19）

- 设置页卡片：文字到四边统一 12dp + 光晕改半分辨率位图（修复字体设置卡片消失）：
  - **字体卡消失根因**：v5.6.23 的 `CardBox` 整卡 `LAYER_TYPE_SOFTWARE`，字体卡高度超一屏，软件层需 12,666,376 B > 系统上限 9,331,200 B，系统丢弃整卡（logcat `too large to fit into a software layer`）。
  - **光晕**：移除软件层；`CardBox.onDraw()` 先由 `buildHalo(w,h)` 把光晕画进半分辨率 ARGB_8888 位图（软件画布 `setShadowLayer`），再在硬件画布 `drawBitmap(haloCache, ..., FILTER_BITMAP_FLAG)` 缩放绘制；位图按尺寸缓存并在 `onDetachedFromWindow()` 回收；卡片表面由独立 `surfacePaint` 绘制。光晕令牌（模糊 12dp / 下偏 2dp / 浅色 `0x0f000000` / 夜间 `0x40000000` / 预留 12dp）与圆角值未改。
  - **文字到四边 12dp**：`settingRow` 删除 48dp 最小高度与垂直居中，行自身 `setPadding(0, pad, 0, pad)`（新增 `CARD_ROW_PAD_V = 12f`），标题与值 `setIncludeFontPadding(false)`；卡片主体 `inner.setPadding(pad, 0, pad, 0)` 只负责左右 12dp，上下 12dp 由首 / 尾子项承担：行卡片首尾行自带、主题 / 字体 / 关于 body 四边 12dp、翻译卡 `trBody.setPadding(12,12,12,0)`。
- 回归：Unit50 新增 v5.6.24 断言并修正旧断言，**pass=732 fail=0**；Compare `v50/*.jsonl` 字节一致、前 74 行仅版本号差异；模拟器实测字体卡完整恢复、`too large / FATAL = 0`，行卡片文字墨迹到四边 35–39px（12dp ≈ 33px）、主题轨道四边 33px，光晕浅 / 深色观感保留。

## v5.6.23 / 3052（2026-12-19）

- 设置页卡片：四边统一内边距 + 柔和均匀光晕（后被 v5.6.24 修正：行垂直居中未改、整卡软件层导致字体卡消失）：
  - 删除 `CARD_PAD_H / CARD_PAD_V` 与 `CARD_ELEVATION / setElevation`，新增单一令牌 `CARD_PAD = 12f`；`card()` 改为外层 `CardBox`（预留 `CARD_SHADOW_PAD = 12f` 光晕空间）+ 内层 `LinearLayout`（四边 12dp，`box.setTag(inner)` + `cardBody(card)` 取回）；`aboutBox` 内边距归零。
  - 光晕：`CardBox.onDraw()` 以 `Paint.setShadowLayer` 画模糊阴影（半径 12dp / 下偏 2dp / 浅色 6% 黑 / 夜间 25% 黑），全部卡片共用同一组参数。

## v5.6.22 / 3051（2026-12-19）

- 设置页卡片收紧上下留白、阴影调淡（后被 v5.6.23 取代）：
  - 新增 `CARD_PAD_H = 14f` / `CARD_PAD_V = 10f`；`card()` 无参统一 8 张卡片内边距；`CARD_ELEVATION` 2f → 1f；`settingRow` 最小高度 50dp → 48dp；OPML / 存储双行卡片内分隔线上边距 4dp → 2dp；`aboutBox` 内边距改为 `8/8/8/10`。
- 回归：Unit50 **pass=699 fail=0**；Compare `v50/*.jsonl` 字节一致。

## v5.6.21 / 3050（2026-12-19）

- 分类标签按压反馈细化（承接 v5.6.20 克制版，外观与原版 9-patch 保持一致）：
  - **缓动**：`RssMotion` 新增 `easeLerp(from, to, t)`；按压透明度由线性插值改为 `easeOutCubic`，淡入 90ms / 淡出 160ms，与选中块滑动共用同一条曲线。
  - **单帧泵**：`RssTabStrip` 新增 `frameScheduled` + `scheduleFrame()`，避免多处直接投递帧造成同帧多次推进；`onDetachedFromWindow` 同步复位。
  - **按压状态机**：新增 `touchIndex` 与 `insideTab(index, x, y)`（6dp slop）；手指滑出标签即按取消释放、滑回标签内恢复淡入，`UP` / `CANCEL` 清状态并淡出，标签内轻微抖动不打断按压层。
- 回归：Unit50 新增 29 项断言，**pass=665 fail=0**；Compare 前 74 行仅版本号差异、`v50/*.jsonl` 字节一致；模拟器浅 / 深色按压态、滑出释放、滑回恢复、抬手淡出与切换均实测通过，`FATAL EXCEPTION = 0`。

## v5.6.20 / 3049（2026-12-19）

- 首页分类标签：克制的滑动选中动效（外观与原版一致，只加过渡，不新造渐变 / 描边 / 投影 / 弹跳）：
  - 新增 `RssMotion`（纯 JVM：`clamp01` / `easeOutCubic` / `lerp` / `blendColor`）与 `RssTabStrip extends RadioGroup`；`RssFragment.replaceTabStrip()` 原位替换 `RadioGroup`，保留 `R.id.interest_radiogroup` 与布局参数，构造时显式横向排列。
  - `dispatchDraw` 在文字下方绘制原版 9-patch 选中块（`explore_category_btn_selected`，夜间 `#3A3A3A`）与按压层（`explore_category_btn_press`）；切换时选中块 220ms `easeOutCubic` 平滑滑动（无过冲），离开 / 进入标签文字 180ms 颜色渐变（浅 `#4067CC` ↔ `#666666`、深 `#7FA3F0` ↔ `#B3B3B3`）；重建后直接对齐不播放动画。
  - `RssColors` 新增 `tabText(ctx)` / `tabSelectedText(ctx)`；标签项 `rb.setBackground(null)`，去除旧 selector。
- 回归：Unit50 新增 25 项断言，**pass=636 fail=0**；Compare 前 74 行仅版本号差异、`v50/*.jsonl` 字节一致；模拟器浅 / 深几何、文字色、切换中间帧与按压态实测通过。

## v5.6.19 / 3048（2026-12-19）

- 其余页面 / 组件旧样式审计与统一（对比度、圆角、阴影全部走设计令牌）：
  - **空态 / 错误态文字**：`RssColors.statePrimary / stateSecondary`（旧 `0x33000000` / `0x1f000000`，约 1.6:1 / 1.3:1）改为复用 `titleRead` / `meta`；`RssFragment` 对首页空态 `can_not_get_data` / `please_connect_net` 同步设色，无需修改原壳 `state.xml`。
  - **首页**：「未读」筛选文字由 `accent` 改为 `accentText`（夜间 `#7FA3F0`）；空态按钮圆角 4dp → 8dp，按压色改用新令牌 `accentPressed`（浅 `#3559B8` / 深 `#3D66C8`）；列表缩略图圆角 10dp → 8dp。
  - **文章页**：AI 总结卡片顶角 12dp → 14dp、底色改 `panelBg`、描边改 `divider`；错误态按钮改为 8dp 圆角 + 按压态 StateList；正文 CSS 浅色强调色 `#4c75da` → `#4067cc`（白底 5.21:1），夜间页脚 `#808080` → `#a0a0a0`。
  - **对话框**：`RssDialog` / `RssDialogs` 卡片 12dp → 14dp（`dialogBg` + `divider`），输入框 / 按钮 / 选项行 / 胶囊 / 搜索行 / AI 按钮圆角统一为 8dp。
  - **桌面小部件**：布局默认文字色与强调色更新为 `#6B6B6B` / `#4067CC`，夜间蓝点 `#4470D4`，未读数文字改用 `accentText`，次条改用 `titleRead`。
- 回归：Unit50 新增 10 项断言（更新 3 项 CSS 断言），**pass=605 fail=0**；Compare 前 74 行仅版本号差异，`v50/*.jsonl` 字节一致。

## v5.6.18 / 3047（2026-12-19）

- 首页 edge-to-edge 系统栏：
  - `RssSystemBars.apply(Activity)` 检测到 `R.id.title_bar_normal`（首页壳）时改走新增 `applyShell()`：复用 `apply(activity, pageBg)` 实现状态栏 / 导航栏透明与深浅图标，隐藏 `line_above_titlebar`，内容根背景设为 `titleBarBg`（浅 `#FFFFFF` / 深 `#1B1B1B`），标题栏与分类标签栏顶部让出状态栏 inset；其余原壳页面仍走 `legacyApply()`。
  - `applyWindowBackground(Activity)` 由黑 / `#141414` 改为 `RssColors.pageBg`，避免透明状态栏下露出黑条。
  - `RssFragment` 新增 `applyBottomInset()`：列表（`HeaderListView`）与空态视图 `clipToPadding=false` 并将导航栏 inset 计入底部 padding，滚动内容可延伸到透明导航栏下，滚到底时末行停在导航栏上方。
- 回归：Unit50 **pass=595 fail=0**；Compare 前 74 行仅版本号差异；模拟器浅色顶部 `#FFFFFF` 无缝、底部条纹铺到导航栏下，夜间顶部 `#1B1B1B` / 底部 `#1C1C1C`。

## v5.6.17 / 3046（2026-12-19）

- 设置 / 订阅管理 / 文章三页 edge-to-edge 沉浸、对比度计算与圆角阴影统一：
  - **系统栏**：新增 `RssSystemBars.apply(Activity, int pageBg)`（窗口背景 = 页面底色；状态栏 / 导航栏透明，API 30+ `setDecorFitsSystemWindows(false)`，API 21–29 兼容；图标深浅随主题，API < 29 导航栏以 `pageBg` 着色）与 `listen(View, InsetsListener)`（统一上报四向 inset，合并刘海安全区）。三页新增状态栏背板、标题栏 `topMargin` 让出状态栏、隐藏 `line_above_titlebar`、底部按导航栏 inset 加 padding；保留旧 `apply(Activity)` / `applyWindowBackground(Activity)` 供原壳 smali 调用。
  - **对比度（WCAG 2.1）**：`RssColors` 新增 `luminance()` / `contrastRatio()` 并重算令牌——浅色 `summary #5C5C5C`、`meta / hint #6B6B6B`、`accent #4067CC`；深色 `summary #A6A6A6`、`meta / hint #A0A0A0`、`accent #4470D4`、`accentText #7FA3F0`、`titleRead #B3B3B3`；新增 `accentText` / `panelBg` / `titleBarBg`，全部正文文本组合 ≥ 4.5:1，白字在强调填充上 ≥ 4.5:1。
  - **圆角与阴影**：设置页固化令牌——卡片 14dp（统一 2dp 柔和阴影）、内嵌面板 / 分段轨道 10dp（轨道内边距 2dp、选中胶囊 8dp 同心）、控件 / 缩略图 8dp、小节强调条 1.5dp 药丸；内嵌面板与轨道保持平面，阴影只留给卡片。
- 回归：Unit50 新增 44 项断言（对比度工具函数与全部令牌阈值），**pass=595 fail=0**；Compare 仅版本号差异，`v50/*.jsonl` 字节一致。

## v5.6.16 / 3045（2026-12-19）

- 新增桌面小部件「锤子阅读 · 未读」（4×2，可水平 / 垂直缩放）：
  - **外观**：18dp 圆角、1dp 发丝描边（浅色白底 `#FFFFFF` / `#0F000000`，深色炭黑 `#232323` / `#1FFFFFFF`）；品牌行（主题蓝圆点 +「锤子阅读 · RSS」+ 未读数）、分隔线、头条未读（16sp 最多 2 行）与「来源 · 相对时间」、第二条未读紧凑行；高度 ≥ 165dp 才显示第二条；无文章时显示空态文案；配色随主题模式切换。
  - **交互**：点击头条 / 元信息直达对应文章（`PendingIntent` 以 `smartisanreader://widget/article/<id>` 作为唯一 data URI），点击其余区域打开首页；兼容 API 17–35。
  - **实现**：新增 `RssWidgetProvider`（`scene()` 展示模型、单线程合并刷新、按名称解析布局与资源，不依赖编译期 R 符号）；新增 `layout/rss_widget.xml`、`xml/rss_widget_info.xml`、`values/rss_widget.xml`、`drawable/rss_widget_{bg,divider,accent}_{light,dark}.xml` 与 `drawable-nodpi/rss_widget_preview.png`；Manifest 注册 `RssWidgetProvider` 接收器；`RssStore` / `RssService` 在订阅与已读状态变化后请求刷新，另有系统 30 分钟周期更新；`RssAdapter.formatTime(long, long)` 增加显式 now 重载。
- 回归：Unit50 新增 22 项断言，**pass=551 fail=0**；模拟器验证桌面小部件浅 / 深色、点击已读联动、全部已读与空态。

## v5.6.15 / 3044（2026-12-19）

- Discourse 论坛 / 发现频道帖子排版修复：
  - **列表项不再拆段**：`wrapLooseText()` 对 `<li>` 不再逐文本节点包 `<p>`，混合内联标记（`<strong>项名</strong>：说明`）整体包进同一个 `<p>`，「项名」与说明、编号与正文不再断开。
  - **「扫码」误删修复**：`PROMO_RE` 中裸「扫码 / 扫一扫」改为带行动号召的短语（扫码关注、扫码进群、扫码领取、微信扫一扫等），保留「扫码登录 / 扫码成功」类正文；多 `<li>` 列表仅当每项都是推广时才整块删除，否则逐项判断。
  - **论坛尾部模板清理**：新增 `POSTS_SUMMARY_RE` 清理「N 个帖子 - N 位参与者」；`isReadMoreLine()` 增加「阅读完整话题 / 阅读完整主题 / 查看完整话题 / 阅读完整帖子」等；final tidy 删除空 `h1-h6`。
  - **onebox 链接卡片规范化**：新增 `normalizeOneboxes()`，`aside.onebox` 压平为「标题 — 描述」链接段落，保留下载 / 官网链接，去掉 256px 头像大图与重复 h3 标题。
- 回归：Unit50 新增 13 项断言，**pass=529 fail=0**；Compare 仅 `sspai_full` 文本因列表项合并少 1 个块间换行（文本无缺失）。

## v5.6.14 / 3043（2026-12-19）

- 机核长整页摘要适配修复：
  - `needsFullContent()` 对机核链接不再判断摘要长度，一律进入正文补全流程。
  - `fetchFullContent()` 对机核链接跳过 240 字门槛；API 返回的结构化正文非空且与库中内容不同则直接采纳并写库（原内容保留在 `raw_content`），相同则跳过不重复重绘；API 失败回退通用提取时仍沿用原门槛。
  - `RssGcores.render()`：正文不含图片时，把 API 的 `thumb` 作为头图 `<figure>` 前置（电台封面）。
- 回归：Unit50 新增 7 项断言，**pass=516 fail=0**。

## v5.6.13 / 3042（2026-12-19）

- 机核（gcores.com）文章 / 电台页面适配：
  - **新增 `RssGcores` 站点适配器**：识别 `/articles/<id>`、`/radios/<id>`，经公开 JSON:API `gapi/v1/...`（`Accept: application/vnd.api+json`）取回 Draft.js 结构化正文并转为语义 HTML——段落、`h2–h5` 标题、有序 / 无序列表、引用、代码块、单图与图集（逐图 `<figure>` + `<figcaption>`）、`LINK` 实体区间链接、挂件跳过、`
`→`<br/>`。
  - **网络层**：`RssFetcher.fetchApi()`（连接 8s / 读取 12s / 总时限 15s）；`extractArticle()` 候选容器加入 `articlePage_content`，通用回退路径也能正确提取机核正文。
  - **正文补全**：`RssService.fetchFullContent()` 对机核链接优先走适配器，空结果回退 `fetchQuick` + 通用提取；结构化正文只要不短于原摘要即采纳。
  - **排版清理**：`RssLayout.cleanup()` 将 Draft.js 叶子段落 `div.public-DraftStyleDefault-block` 提升为 `<p>`；移除轮播与标签噪音 `button.slick-arrow`、`ul.slick-dots`、`.gallery_indexOf`、`.originalPage_labels`、`.originalPage_btmTags`；修复仅含 `<br>` 子元素的段落被误判为全加粗小标题的问题。
- 回归：Unit50 新增 33 项断言，**pass=509 fail=0**；Compare 前 74 行与原报告仅版本标签差异。

## v5.6.12 / 3041（2026-12-19）

- 文章加载性能优化：
  - **渐进式正文加载**：打开文章立即渲染订阅源已有内容；摘要型订阅源在后台 thread 限时抓取原文，
    成功后原地升级为全文，失败静默保留摘要，慢速或不可达的原站不再阻塞首屏；
    切换字号 / 主题触发的重排不再重复抓取原文。
  - **原文抓取限时**：新增 `RssFetcher.fetchQuick()`（连接 6s / 读取 8s / 总时限 12s），
    防止慢速持续传输长时间占用线程。
  - **首帧即隐藏加载遮罩**：`onPageCommitVisible` 主文档绘制后即隐藏 loading，慢图片在下方继续加载。
  - **文章图片磁盘缓存**：独立 `article_img_cache`（上限 32 MB），重开文章与切换字号 / 主题时
    命中缓存不再重新下载；存储管理统计与清理合并缩略图（24 MB）与文章图片（32 MB）。
  - **图片懒加载**：渲染时给 `<img>` 添加 `loading="lazy" decoding="async"`，只请求首屏可见图片。

## v5.6.11 / 3040（2026-12-19）

- 文章排版升级：窄屏下表格单元格不再重叠错位；中文正文段落两端对齐（长链接段落保持左对齐）；
  辅助文字对比度提高（浅色 `#6f6f6f` / 深色 `#9a9a9a`），图注统一 12px；
  h4 调整为 17px、h5/h6 调整为 16.5px；平板 / 横屏正文栏宽限制 608px 并居中。

## v5.6.10 / 3039（2026-12-19）

- 改用自适应图标（Android 8.0+）：白色底板 + 居中卡片前景，修复桌面图标显示偏小的问题。

## v5.6.9 / 3038（2026-12-19）

- 更换全新应用图标（SMART 卡片），同步更新分享图标与 README 素材。

## v5.6.8 / 3037（2026-12-19）

- 修复设置页切换文章字体（含「跟随系统」）时预览框不实时变化的问题；
  字重预览使用真实的 300 / 400 / 500 / 700 字重，并同步思源字体的中文字距。

## v5.6.7 / 3036（2026-12-19）

- AI 翻译覆盖文章标题；去掉译文块的「AI 译文」标注，译文直接跟随原文排版。

## v5.6.6 / 3035（2026-12-19）

- 思源黑体 / 思源宋体下适度加宽中文字距（正文 0.04em、标题 0.02em），排版更舒展。

## v5.6.5 / 3034（2026-12-19）

- 文章页「更多」菜单顺序调整为：标记未读/已读 → 字号 → 复制文章链接 → 用浏览器打开原文 → 分享。

## v5.6.4 / 3033（2026-12-19）

- 设置页「关于」卡片改版：版本号独立成行显示为「版本 X」，下方新增仓库地址（点击打开 GitHub 仓库）。

## v5.6.3 / 3032（2026-12-19）

- 修复「添加订阅」弹窗单行输入框提示语被截断的问题：hint 精简为「输入 RSS / Atom 链接或网站地址」，
  下方新增一行常驻小字「粘贴网站地址会自动发现订阅源」，搜索模式切换时自动隐藏/恢复。

## v5.6.2 / 3031（2026-12-19）

- 首页无订阅空态按钮告别旧版灰色描边小药丸，统一为强调色扁平圆角按钮（浅色 `#4c75da` / 深色 `#5b86e5`，
  与文章页重试按钮一致），同时覆盖「添加订阅 / 刷新 / 查看全部」全部首页空态。

## v5.6.1 / 3030（2026-12-19）

- 去掉设置页最底部的页脚文案；关于卡片的产品名改为「锤子阅读 · RSS 版 5.6.1」（含版本号）。

## v5.6.0 / 3029（2026-12-19）

- 设置页底部新增「关于」模块：圆角应用图标、产品名、「优雅阅读永不过时」slogan，深浅色自适应。

## v5.5.9 / 3028（2026-12-19）

- 应用包名由 `com.gao.reader` 更换为 `com.bbbbqaq.smartisan.reader`；
  同步更新 FileProvider authority、通知渠道 ID 及 smali 中的包名引用。

## v5.5.8 / 3027（2026-12-19）

- 文章页「更多」菜单新增「字号」快捷切换（五档，原地重排不退出文章页）。
- 首页新增「只看未读」筛选，与分类、搜索、分页组合生效，并有专属空态。
- 设置页新增「存储管理」：显示并清空缩略图磁盘缓存、清理已读文章并收缩数据库。
- 后台定时刷新支持开机自恢复（`BOOT_COMPLETED` 等）与联网预检（离线时跳过且不产生失败记录）。

## v5.5.7 / 3026（2026-12-19）

- 新增 OPML 订阅导入导出（通过系统文件选择器，导出保留分类）。
- 首页分类标签显示未读角标（如 `全部 (4)`），随已读状态实时更新。
- 新增后台定时刷新：关闭 / 30 分钟 / 1 小时 / 6 小时 / 24 小时，使用 `AlarmManager` 非精确闹钟。

## v5.5.6 / 3025（2026-12-18）

- 刷新链路重构：ETag / Last-Modified 条件请求与 304 复用、最多 4 线程并发刷新。
- 单订阅保留最近 200 篇文章，超出部分只清理已读旧文，未读永不删除。
- 列表缩略图磁盘缓存（`img_cache/`，上限 24 MB）并清理死代码。

## v5.5.5 / 3024（2026-12-18）

- 首页返回保持滚动位置与已加载分页；AI 译文与 AI 总结持久化到文章行。
- 订阅管理支持按范围（全部 / 单分类）标为已读；首页标题栏新增文章搜索入口。
- 首页标题栏图标统一尺寸与风格；订阅管理文件夹默认收起。

## v5.5.4 / 3023（2026-12-18）

- 首页左上订阅图标换新；未读蓝点移至文字之后；AI 面板折叠原地切换无闪烁。
- 设置页 AI 翻译模式拆分为「翻译常开 / 手动启用」；主页与文章页字号预览框样式统一。

## v5.5.3 / 3022（2026-12-18）

- 「分类管理」迁入文件夹菜单；搜索订阅结果先进入订阅编辑弹窗预览再确认。
- 订阅管理支持分类排序并同步首页标签顺序；修复 AI 面板点击内容误收起、展开时页面跳顶等交互问题。

## v5.5.2 / 3021（2026-12-18）

- 订阅管理条目右侧操作区重排，未读点与操作列对齐，视觉不再紧凑。

## v5.5.1 / 3020（2026-12-18）

- 添加订阅弹窗在无搜索结果时自动收窄，不再保留空白结果区。

## v5.5.0 / 3019（2026-12-18）

- 添加订阅弹窗新增「搜索订阅源」模式：按关键词搜索公开订阅源，点击结果先编辑再订阅。
- AI 翻译默认关闭、点击启用；翻译图标加粗。

## v5.4.1 / 3018（2026-12-18）

- 一批反馈修复：设置页 AI 翻译值行去掉「沿用」前缀、翻译图标加粗、手机示意图规整。

## v5.4.0 / 3017（2026-12-18）

- 新增订阅分类文件夹（新建 / 重命名 / 排序 / 删除）。
- 新增 AI 翻译（自备 OpenAI 兼容接口，默认关闭）；预览图比例修正。

## v5.3.5 → v5.3（2026-12-18）

- **v5.3.5**：列表缩略图圆角；清理 AI 重排版残留逻辑。
- **v5.3.4**：设置页间距修正；列表配图圆角；锤子 T1 示例预览。
- **v5.3.3**：设置界面层级优化（分组标题、卡片化）。
- **v5.3.2**：分类面包屑过滤与图片 credit 图注修复。
- **v5.3.1**：正文小标题层级强化。
- **v5.3**：统一订阅源排版风格 —— 规则引擎（正文提取、图片保全、噪音清理、代码块、表格、引用），
  不再依赖 AI 也能获得一致的阅读体验；文章排版与字体设置上线。

## 早期版本（v1 – v5.2）

- 将原版锤子阅读逆向改造为纯 RSS 阅读器：`com.smartisan.reader.rss` 自研模块注入 `classes3.dex`。
- 自建 RSS / Atom 解析、SQLite 存储、订阅管理、文章排版与阅读界面、深色模式、
  思源黑体 / 思源宋体字体切换、字号拆分、AI 重排版与 AI 总结等基础能力。
