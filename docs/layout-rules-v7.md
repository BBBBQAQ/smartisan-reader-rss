# v7.0 阅读版面优化：50 源页面逻辑调研与通用排版规则

> 适用版本：v5.6.48 之后的本地迭代（v7.0 排版优化，尚未升级版本号）
> 涉及代码：`rss_src/com/smartisan/reader/rss/RssFetcher.java`、`RssLayout.java`、`RssArticleActivity.java`
> 评估数据：50 个中英文 RSS 源、392 条真实条目、91 个在线页面（其中 38 条触发「页面全文抓取」）

---

## 一、目标

1. **保留文章核心内容**：封面、作者、标题 / 副标题、小标题、正文（含图片、图注、引用、列表）。
2. **面向本应用优化版面**：标题区与正文区层级分明，小标题有统一强调，正文节奏一致，日 / 夜两套配色都成立。
3. **过滤页面杂质**：广告、推广、相关推荐、分享、评论、导航、页脚、版权 / 图片来源、编辑署名、字号按钮、时间戳等不进入阅读区。

---

## 二、样本：50 个中英文 RSS 源

选取原则：中英文兼顾（中文 22 / 英文 28），覆盖新闻时政、科技消费、开发工程、网络安全、财经商业、游戏文化、设计艺术、科学健康、生活美食等领域；每个源取最新 8 条（部分源不足 8 条），共 **392 条**；对 feed 仅给摘要的条目再抓取原文页面（成功 91 个页面）。

领域分布：

| 领域 | 源数 | 代表源 |
|---|---|---|
| 国际 / 新闻 | 6 | BBC News、BBC 中文、NYT World、纽约时报中文网、NPR、Al Jazeera |
| 时政 / 社会 | 4 | 人民网、新华网、澎湃新闻、中国新闻网 |
| 科技 / 消费 / AI | 10 | 量子位、少数派、爱范儿、钛媒体、数字尾巴、The Verge、Engadget、Wired、Ars Technica、MIT Technology Review |
| 开发 / 软件 / 安全 / 基础设施 | 15 | Hacker News、GitHub Blog、CSS-Tricks、Smashing Magazine、Martin Fowler、博客园、开源中国、V2EX、Cloudflare Blog、BleepingComputer、Krebs on Security、小众软件、异次元软件世界、InfoQ 中文、阮一峰的网络日志 |
| 财经 / 商业 | 4 | CNBC、FT 中文网、Bloomberg Markets、MarketWatch |
| 游戏 / 文化 / 设计 / 思想 | 6 | 机核、触乐、游研社、Dezeen、Colossal、Aeon |
| 科学 / 健康 / 航天 | 4 | STAT News、Quanta Magazine、NASA、Space.com |
| 生活 / 美食 | 1 | Eater |

逐源评估明细（每条目经真实链路：feed 内容清洗 → 必要时页面抓取取更长者 → 封面选取 → `RssLayout.apply`）：

| # | 源 | 分类 | 语言 | 条目 | 页面抓取 | 封面 | 副标题 | 作者行 | 清除噪音块 |
|---|---|---|---|---|---|---|---|---|---|
| 1 | 量子位 | AI/科技 | 中文 | 8 | 2 | 2 | 0 | 0 | 0 |
| 2 | STAT News | 健康/医疗 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 3 | CSS-Tricks | 前端/开发 | 英文 | 8 | 2 | 2 | 1 | 0 | 0 |
| 4 | Smashing Magazine | 前端/设计 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 5 | Al Jazeera | 国际/新闻 | 英文 | 8 | 2 | 2 | 1 | 0 | 0 |
| 6 | BBC News | 国际/新闻 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 7 | NPR News | 国际/新闻 | 英文 | 8 | 1 | 8 | 0 | 0 | 0 |
| 8 | NYT World | 国际/新闻 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 9 | BBC中文 | 国际/新闻 | 中文 | 8 | 2 | 8 | 1 | 1 | 0 |
| 10 | 纽约时报中文网 | 国际/新闻 | 中文 | 8 | 2 | 8 | 2 | 0 | 0 |
| 11 | Dezeen | 建筑/设计 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 12 | GitHub Blog | 开发/开源 | 英文 | 8 | 0 | 3 | 0 | 0 | 0 |
| 13 | 博客园 | 开发/技术 | 中文 | 8 | 2 | 2 | 0 | 0 | 0 |
| 14 | 开源中国 | 开源/开发 | 中文 | 8 | 0 | 0 | 0 | 0 | 0 |
| 15 | Aeon | 思想/文化 | 英文 | 8 | 2 | 8 | 1 | 0 | 0 |
| 16 | Hacker News | 技术/社区 | 英文 | 8 | 2 | 2 | 2 | 0 | 0 |
| 17 | 阮一峰的网络日志 | 技术/随笔 | 中文 | 3 | 0 | 3 | 0 | 0 | 0 |
| 18 | Quanta Magazine | 数学/物理/生物 | 英文 | 5 | 0 | 5 | 0 | 0 | 0 |
| 19 | 数字尾巴 | 数码/生活 | 中文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 20 | 人民网 | 时政/新闻 | 中文 | 8 | 0 | 3 | 0 | 0 | 0 |
| 21 | 新华网 | 时政/新闻 | 中文 | 8 | 2 | 2 | 2 | 0 | 0 |
| 22 | 澎湃新闻 | 时政/社会 | 中文 | 8 | 0 | 4 | 0 | 0 | 0 |
| 23 | Martin Fowler | 架构/工程 | 英文 | 8 | 0 | 2 | 0 | 0 | 0 |
| 24 | 触乐 | 游戏/文化 | 中文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 25 | 机核 | 游戏/文化 | 中文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 26 | 游研社 | 游戏/文化 | 中文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 27 | 中国新闻网 | 社会/新闻 | 中文 | 8 | 2 | 2 | 0 | 0 | 0 |
| 28 | V2EX | 社区/技术 | 中文 | 8 | 2 | 5 | 2 | 0 | 0 |
| 29 | 钛媒体 | 科技/商业 | 中文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 30 | 少数派 | 科技/效率 | 中文 | 8 | 2 | 2 | 0 | 0 | 0 |
| 31 | Wired | 科技/文化 | 英文 | 8 | 2 | 8 | 2 | 0 | 36 |
| 32 | Engadget | 科技/消费 | 英文 | 8 | 2 | 8 | 2 | 0 | 0 |
| 33 | The Verge | 科技/消费 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 34 | 爱范儿 | 科技/消费 | 中文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 35 | Ars Technica | 科技/深度 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 36 | MIT Technology Review | 科技/趋势 | 英文 | 8 | 0 | 4 | 0 | 0 | 0 |
| 37 | Cloudflare Blog | 网络/基础设施 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 38 | BleepingComputer | 网络安全 | 英文 | 8 | 2 | 2 | 0 | 0 | 0 |
| 39 | Krebs on Security | 网络安全 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 40 | Eater | 美食/餐饮 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 41 | Space.com | 航天/天文 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 42 | NASA | 航天/科学 | 英文 | 8 | 0 | 7 | 0 | 0 | 1 |
| 43 | Colossal | 艺术/设计 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 44 | CNBC | 财经/商业 | 英文 | 8 | 2 | 2 | 2 | 2 | 0 |
| 45 | FT中文网 | 财经/商业 | 中文 | 8 | 2 | 2 | 2 | 0 | 0 |
| 46 | Bloomberg Markets | 财经/市场 | 英文 | 8 | 0 | 0 | 0 | 0 | 0 |
| 47 | MarketWatch | 财经/市场 | 英文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 48 | 小众软件 | 软件/工具 | 中文 | 8 | 0 | 8 | 0 | 0 | 0 |
| 49 | 异次元软件世界 | 软件/工具 | 中文 | 8 | 1 | 8 | 0 | 0 | 0 |
| 50 | InfoQ中文 | 软件工程 | 中文 | 8 | 2 | 2 | 1 | 0 | 0 |

> 说明：「封面」指最终输出带封面图（来自 feed 附件 / media / feed 首图 / 正文首图 / 页面 `og:image`）；「作者行」指 feed 无作者时由正文或页面元数据补出的 `.rss-byline`（feed 自带作者时，作者行与 feed 作者去重，不重复显示）；Wired 的 36 个噪音块为页面内的推荐卡 / 订阅推广 / 广告模块，均被过滤。

---

## 三、页面逻辑分析

### 3.1 三种内容供给方式

| 类型 | 占比（392 条） | 特征 | 处理 |
|---|---|---|---|
| A. feed 即全文 | 354 条（90%） | `content:encoded` 或 `description` 含完整正文 | 直接清洗 + 排版；正文过短（去标签 < 240 字）且有链接时再抓页面，取更长者 |
| B. feed 摘要 + 页面正文 | 38 条触发页面抓取（部分为 A 类短条目补充） | feed 只有一两段导语或摘要 | `extractArticle` 抓页面、去壳、定位正文容器、补角色 |
| C. 纯标题链接 | 少数（如部分社区源） | feed 无正文 | 保留标题 + 列表页跳转，阅读页抓取页面 |

### 3.2 页面结构共性

对 91 个真实页面逐一分析后，主流结构可归为四层：

```
[站点壳] 顶栏 / 导航 / 面包屑 / 分享条 / 侧栏 / 页脚
  └─ [文章头] 栏目名 · 标题 · 副标题（standfirst / dek / lede）
              · 作者行（byline）· 时间 / 阅读时长 / 来源
              · 封面图（hero / lead figure）
       └─ [正文容器] article-body / entry-content / post-content / rich_media_content /
                     story-body / articlePage_content / article__main__content / JSON-LD articleBody
            └─ [正文尾] 图片来源 / 版权 · 编辑署名（责编 / 统筹 / 监制）· 标签 · 作者卡
                        · 相关推荐 / 热门 / 评论 / 订阅 / 下载 App
```

中文门户（人民网、新华网、中新网、澎湃）常见「正文容器类名不含语义 → 打分退化为最大文本块」；英文媒体（BBC、NYT、WIRED、Verge）大量使用 CSS Modules 哈希类名，只能依靠 `data-testid` / `data-component` / 语义标签（`article`、`figure`、`time`）与 JSON-LD 判断。

### 3.3 杂质清单（实测出现频率最高）

| 类别 | 典型形态 | 出现源示例 |
|---|---|---|
| 导航 / 面包屑 / 页脚 | `nav`、`rm_nav`、`header`/`footer` 类、`SkipLinkWrapper` | 人民网、BBC、中新网 |
| 相关推荐 / 热门 | `related-story`、`recommend`、`相关阅读`、`更多新闻`、`Read Later`、`熱讀` | BBC、Dezeen、中新网、网易系 |
| 分享 / 互动 | 分享按钮条、评论区、`comments`、`分享让更多人看到` | 人民网、新华网 |
| 推广 / 订阅 / 下载 | `promo`、`newsletter`、`subscribe`、`下载App`、`openapp` | WIRED、InfoQ、门户站 |
| AI 摘要 | `ai-summary`、`summary-title/content` | InfoQ 中文 |
| 版权 / 图片来源 | `圖像來源，Getty Images`、`版权所有`、`credit` 类名 | BBC、Engadget |
| 时间 / 阅读时长 | `Published …`、`READ TIME`、`2 min read`、`2026年12月22日 10:52　来源：…` | BBC、NASA、中新网 |
| 编辑署名 / 出品 | `策划｜Tina`、`编译｜林绮蓓`、`作者：曲克`、`总监制丨张三`、`（责编：…）` | InfoQ、中新网、门户站 |
| 字号 / 工具栏 | `font_size`、`change_font`、`bigger_font` | 门户站 |

---

## 四、通用排版规则

规则分三层：**提取层（RssFetcher）** 决定「抓什么」；**角色层（RssLayout.markRoles）** 决定「谁是封面 / 作者 / 副标题」；**清理层（RssLayout.cleanup + CSS）** 决定「删什么、怎么排」。

### 4.1 提取层：`RssFetcher.extractArticle(html, baseUrl)`

1. **元数据先行**（`readMeta`）：解析 JSON-LD（`headline` / `description` / `image` / `author` / `articleBody` / `datePublished`，支持 `@graph` 与嵌套 `author`）、`og:title` / `og:description` / `og:image`、`meta[name=author]`、`<time>`；作者若等于站点名（`hostLabel` 命中或纯数字）则丢弃。
2. **先删壳再打分**（`removeChrome`）：对 `div/section/aside/nav/footer/header/ul/ol/form`，类名 / id 命中 `EX_NOISE_RE`（share / related / recommend / comment / newsletter / promo / breadcrumb / sidebar / paywall / outbrain / nav / footer / header / copyright / summary / ai-summary / readtime 等）或 `data-*` / `aria-*` 命中 `ATTR_NOISE_RE` 的节点删除；**含正文容器（`containsArticleBody`）或长段落混合容器不删**，避免误伤正文包装层。
3. **正文容器定位**（`scoreElement`）：对候选元素按「段落文字长度 + 标点密度 + `p` 数量 + 语义类名（`EX_CONTENT_RE` / `EX_CONTENT_TAGS`）+ `itemprop=articleBody`」打分；若 JSON-LD 提供 `articleBody` 且页面有对应容器则优先；否则取最高分容器。
4. **容器内再清洗**（`cleanBodyChrome`）：
   - 删除 `form`、`isAttrNoise`、`isCreditLine`（`圖像來源…` / `Credit` / `copyright` 类）、`isMetaTimeLine`（`Published/Updated/…`、`閱讀時間`、`YYYY-MM-DD` 日期行、`来源：…`）、强噪音类名且 ≤120 字的小块（分享、字号、AI 摘要、版权）；
   - 链接列表清理：`ul/ol/div/section` 中链接文字占主体（≥55%）或纯列表（≥6 链、无长段）时删除；
   - 保留正文中的长段落、图片、图注、引用、表格、代码块。
5. **角色补全**：从 `readMeta` / `findAuthor`（`[rel=author]`、`[class*=byline] [class*=author]`、`[class*=Contributor_author]` 等）取作者，`cleanAuthorName` 清理；在正文前按规范插入
   - `<p class="rss-subtitle">`（`description` 非空且正文未包含时）
   - `<p class="rss-byline">`（有作者时）
   - `<figure class="rss-cover"><img src=…></figure>`（`og:image` / JSON-LD image 且正文未包含同图时）。
6. 输出经 `RssParser.sanitize` 白名单清洗。

### 4.2 角色层：`RssLayout.markRoles(body, title, author, coverUrl)`

| 角色 | 判定规则 | 输出 |
|---|---|---|
| 副标题 `.rss-subtitle` | 顶部区域（`nearTop`）的 `p/div`，类名含 `subtitle/standfirst/lede/dek/summary/desc/abstract`，或为标题后第一段「导语」且长度适中、非正文长段；不误标含多个 `p` 的容器 | 加类 `.rss-subtitle` |
| 作者行 `.rss-byline` | 类名含 `byline/author/writer`、文本命中 `By …` / `文 / 作者 / 撰文 / 编译 / 策划 / 编辑 …`（`BYLINE_TEXT_RE`、`CREDIT_ROLE_RE`）；`cleanByline` 去掉日期、时间、前缀与尾部职称；与 feed 作者 `sameAuthor` 时去重（只留一处） | 先清空旧类再 `addClass("rss-byline")`（规避 jsoup 1.7.3 `attr("class")` 缓存 bug） |
| 封面 `figure.rss-cover` | 条目 `image`（enclosure → media → feed 首图 → 正文首图 → 页面 `og:image`），或正文首个满足 `COVER_CLASS_RE`（cover / hero / lead-image / featured-image / post-thumbnail / main-image …）的图；`isUsableCover` 排除 logo / 图标 / 像素图 / 广告位；`sameImageUrl` 按完整 URL、UUID、以及「同主机 + 归一化文件名主干」去重（v7.1b：剥扩展名与 `.640`/`.1200`/`-1024x1024`/`-1920-80`/`@2x`/`-scaled` 等尺寸后缀，主干 ≥12 字符才生效，不剥 `_0122` 类序号），正文已有同图则不再重复置顶（IGN enclosure `..._5dp1.jpg` 与正文 `..._5dp1.640.jpg` 合并为一张封面） | 包装为 `<figure class="rss-cover">`，若原图在空 `<p>` 内则移到 `p` 前并删除空 `p`（避免 `<p>` 嵌 `<figure>` 非法结构） |
| 顶部署名 / 编译行 | 顶部 6 个块内的短行（≤80 字、无图 / 表 / 列表 / 引用）命中 `CREDIT_ROLE_RE`（策划 / 编译 / 编辑 / 责编 / 统筹 / 摄影 / 来源 / 原标题 …）或 `BYLINE_TEXT_RE` | 删除 |
| 导语推广段 | 角色之后的首个叶块若命中 `PROMO_LEAD_RE`（「关注我们」「下载 App」「扫码」「订阅」等） | 删除（`firstLeafBlockAfterRoles` 下钻包装层） |

### 4.3 清理层：`RssLayout.cleanup` + 样式

- **相关推荐 / 导航 / 推广 / 作者卡 / 标签 / 占位**：`isRelated`、`isNavLike`、`isPromo`、`AUTHOR_CARD_RE`、`TAG_RE`、`PLACEHOLDER_RE` 等按「类名 token（含复合类名分段匹配）+ 链接密度 + 标题形态」判定；短文章保护（正文含长段时不误删）。
- **图片来源 / 版权行**：`CREDIT_RE` 匹配中英文来源行（`圖像來源` / `图片来源` / `Image source` / `Credit` / `©` / `Copyright`），保留图片本体、删说明行。
- **编辑署名尾行**：`CREDIT_TAIL_RE` 匹配 `总监制丨…`、`策划｜…`、`编辑：…`、`（责编：…）`、`分享让更多人看到`、`2 min read` 等 ≤80 字尾行。
- **样式规则（`RssLayout.css`）**：
  - 标题 `h1`：21sp 居中，下距 14px；作者行 `.rss-author/.rss-byline`：13sp 居中、淡色；
  - 副标题 `.rss-subtitle`：正文 +1sp、字重 500、居中，下沿一条 1px 分隔线，与正文拉开 18px 以上；
  - 小标题：`h2` 20sp / `h3` 18sp / `h4` 17sp / `h5-h6` 16.5sp，左侧 3px / 2.5px / 2px 强调竖条（日间 `#4067cc`、夜间 `#7fa3f0`），上下留白随层级递减；粗体段落 `p.rss-subhead` 作为段首引导；
  - 封面 `figure.rss-cover`：整栏宽、12px 圆角、上 16px 下 20px 留白；正文图 10px 圆角；图注 12sp 居中；
  - 正文：中文两端对齐（`text-justify: inter-ideograph`），英文自然左对齐；引用左侧细线无底色；表格、代码块、列表沿用统一间距。

---

## 五、评估结果

### 5.1 392 条真实条目端到端统计

| 指标 | 数值 |
|---|---|
| 条目总数 | 392（50 源） |
| 走页面抓取（page 模式） | 38 |
| 带封面 | 276（70.4%） |
| 带副标题 | 21 |
| 无 feed 作者时补出作者行 | 3（page 模式且正文 / 元数据有作者） |
| 清除的噪音块 | 37 |
| 清除的噪音文本行 | 133 |
| 正文字数（去标签）中位比 out/src | 1.00（347/392 在 0.85–1.25 区间） |
| 正文平均字数（src → out） | 2604 → 3095（page 模式补全全文后增加） |

### 5.2 典型问题与修复（按源）

| 源 | 问题 | 修复 |
|---|---|---|
| 人民网 | 页面提取成导航（`rm_nav` 未识别），输出仅 261 字；meta 作者为数字 `105694` | `EX_NOISE_RE` 增加 header/footer/nav 全词与 `rm_*`、attr 噪音；纯数字作者丢弃；正文恢复 |
| 中新网 | 短文章因「更多精彩内容请进入…」被当相关推荐整段删除；作者为 `chinanews`；`曲克` 署名重复；时间行含全角空格 | `isRelated` 要求标题命中或高链接密度；站点名作者过滤（`hostLabel`）；`BYLINE_TEXT_RE` + 清旧类；空白归一化 `\u00a0`/`\u3000` |
| BBC 中文 | 作者行缺失；`圖像來源，Getty Images` 残留；`ReadTime/閱讀時間`、`Published` 残留；封面重复出现 | `findAuthor` 增 `[data-testid*=byline]` 组合选择器；`CREDIT_RE` 支持中文来源前缀 + `copyright` 类；`isMetaTimeLine` + readtime/timestamp token；`sameImageUrl` UUID 去重 |
| InfoQ 中文 | AI 摘要、版权块、`编译｜林绮蓓`、`策划｜Tina` 残留 | `summary-*` / `ai-summary` / `copyright` 入强噪音；`CREDIT_ROLE_RE` 顶部删署名 |
| Dezeen | `related-story__body` 未被识别为推荐 | `isRelated` 对 token 子串含 `related`/`recommend` 亦判为推荐（≤500 字且非受保护） |
| NASA | 复合类名 `hds-secondary-navigation`；`2 min read` 残留 | `hasSegmentToken` 覆盖导航 token；`CREDIT_TAIL_RE` 增阅读时长 |
| 少数派（sspai） | Matrix 导语包在 `div.article__main__content` 内未被删 | 导语清理改用 `firstLeafBlockAfterRoles` 下钻包装层 |
| Engadget / Verge | credit 包装图被误当封面；旧 byline 断言与新规范不符 | 精简 `COVER_CLASS_RE`；byline 保留规范行并更新断言 |
| WIRED | 页面内 19 / 17 个推荐 / 订阅模块；付费墙导语需保留 | 推荐 / 订阅模块按 `isRelated`/`isPromo` 清除；付费墙导语段保留 |

### 5.3 回归验证

- **单元测试**：`Unit50` 新增 `testV70`（覆盖副标题 / 作者行 / 封面 figure / 正文保留 / 导航-推荐-评论-页脚清理 / credit 与字号清理 / 站点名作者拒绝 / 短文章保留 / 封面 UUID 去重 / `<p>` 不嵌 `<figure>` / CSS 规则存在等），`RESULT pass=1115 fail=0`。
- **Compare 回归**：与 v5.6.48 对比，`gcores`、`sspai`、`engadget` 的 `v50/*.jsonl` 逐字节一致（SAME）；`sspai_full` 保持 `14 → 14/14` 图片、噪音 `4 → 0`。
- **模拟器实测**（`rss35`，Android 15）：排版测试文章显示标题居中、作者行居中、副标题带分隔线、`h2`/`h3` 左侧蓝色竖条、封面 / 正文图圆角、末尾「总监制丨张三」「分享让更多人看到」被过滤；普通文章无回归。截图见 `screenshots/v70/`。

---

## 六、已知边界

- 极少数站点用图片承载正文（公众号长图、漫画）时，提取器只能保留图片与图注，无法还原文字。
- 部分站点付费墙将正文截断为摘要，规则保留可得的导语段，不尝试绕过付费墙。
- 纯标题链接型 feed（无正文、无页面可抓）仍只显示标题与跳转，不属于排版规则范围。
- 角色标注依赖类名 / 文本启发式，遇到全新站点结构时可能漏标副标题或作者行，但不影响正文完整性与杂质过滤。
