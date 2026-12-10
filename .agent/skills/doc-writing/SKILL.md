---
name: 文档写作与审查
description: 写、审或批量治理 Markdown 文档时读。职责是把内容判到位并以可执行的句子落笔，覆盖类型路由、各类型参考结构、形状、句式、异味、审查、优化、压缩与规范集治理；防腐红线、通用排版与 skill 自身写法不在此处。
---

# 文档写作与审查

> 入口：按写作动作分流，判类型 → 落笔 → 定形状 → 改句子 → 扫异味 → 审查 → 优化 → 提密度 → 批量治理 → 门禁；命中「进」才读下钻
> 定位：guide 定禁止什么，本 skill 定怎样算写好与各类型文档各长什么样
> 不用它：防腐红线、通用排版、类型路由表 → [documentation.md](../../guides/documentation.md)；skill 自身写法 → [authoring.md](../authoring.md)

## 子技能

每块给是什么 / 何时用 / 何时不用 / 去哪看。各类型 reference 的结构是示例，节名随内容定。

- **[roles](references/roles.md)** — 读者与寿命判定、类型路由、覆盖范围之外与错位判据；进：新开一篇、类型不明、审查发现位置错位；不进：节内形状 → format，某类参考结构 → 对应 type
- **[type-story](references/type-story.md)** — 行为契约：谁能做、什么情境、得到什么、被什么阻止；进：新建或改 `doc/story/`；不进：机制与实现 → design，未定案需求 → evolution
- **[type-design](references/type-design.md)** — 是什么、怎么变、为什么；子域类与运作型结构；进：新建或改 `doc/design/`；不进：迁移步骤 → evolution，用户验收 → story
- **[type-evolution](references/type-evolution.md)** — 痛点、收益、迁移步骤，定案回写设计；进：提案、选型、迁移方案；不进：已成事实的设计 → design
- **[type-index](references/type-index.md)** — 目录 `README.md`，只导航不复述；进：新建目录、新增文件后补登记；不进：单篇自带的小节
- **[type-readme](references/type-readme.md)** — 对外门面与子模块操作 README；进：写或改根 README 与子模块 README；不进：目录索引 → type-index，契约类 → 对应 type
- **[type-5w3h](references/type-5w3h.md)** — 业务全景：为什么做、给谁、做到哪、边界与代价；进：写或改评审 / 立项全景；不进：契约 → story，机制 → design，进度 → todos
- **[format](references/format.md)** — 文档头、标题、段落、列表、表格、链接、篇幅与供 Agent 阅读的写法；进：落笔前定形状、审查结构层；不进：内容去留 → documentation.md
- **[sentences](references/sentences.md)** — 断言句、结论先行、条件与结果、可验证化、平行结构、定义句；进：一段话读不出动作；不进：识别信号 → health-and-anti-rot
- **[health-and-anti-rot](references/health-and-anti-rot.md)** — 文档腐化模式、识别信号、审查与治理判据及误报排除；进：扫候选、判删留、审成品、批量治理；不进：具体改法 → sentences、optimize、format
- **[optimize](references/optimize.md)** — 删、移、并、拆、换、链的判据；进：内容该留但形态不对；不进：删什么 → health-and-anti-rot
- **[compression](references/compression.md)** — 结构化、判据化、命名与索引等换承载技法；进：篇幅超预算而断言不能删；不进：内容该不该留 → health-and-anti-rot

## 红线

| # | 约束 | 违反时你会看到 |
|:--|:--|:--|
| ① | 先判该不该有，再判类型 | 为不该存在的文件挑结构；`doc-links reachability` 报孤立或内容与他篇重复 |
| ② | 一节只答一个问题，标题单独摘出能读 | 标题链读不成目录；出现单句成节 |
| ③ | 示例与符号先于结构文字核对 | 正文改顺了示例仍是旧签名；读者照抄对不上源码 |
| ④ | 命中状态词先判性质，不按词删 | 设计动机或边界声明被当成待办移除，读者失去取舍依据 |
| ⑤ | 改写不引入新事实 | 改后出现原文没有的数字、条件或承诺，指不出依据 |
| ⑥ | 一次只做一个动作并重读上下文 | `git diff` 整段重排；链接与术语在两处改法不一致 |

## 决策

| 你的情况 | 用哪个 | 该新建还是就地 |
|:--|:--|:--|
| 既有文档能承载这条内容 | 并进既有篇，必要时加一节 | 就地，不新开文件 |
| 内容有独立读者与独立寿命 | 按 roles 判类型，新建后在目录 `README.md` 登记 | 新建一篇，且先确认无既有篇可承载 |
| 同一概念他处已有定义 | 一句用途与链接 | 不新建节 |
| 一句话读不出动作 | 按 sentences 改写 | 就地，不补例子也不加节 |
| 断言都对但篇幅超 | 按 compression 换承载形式 | 就地，不新建文件 |
| 未定案需求、进度、排查过程 | 不进 story 与 design | 迁 `doc/evolution/`、`doc/todos.md`、git |

## 坑

| 反例 | 错在哪 | 正确做法 |
|:--|:--|:--|
| 示例引用不存在的类名、方法名或过期签名 | 符号不存在、类型不匹配；symbol 项报红 | 签名取自源码并在示例处标来源 |
| 把「暂不支持」的边界声明当待办删 | 语义反选；读者误以为能力不存在或以后会支持 | 先判性质，删前问读者据此能否判断能不能做 |
| 新增文件未登记索引，链接全绿但路径不可达 | 静默失效；reachability 才暴露 | 新增同步登记，删除同步删行 |
| story 里写类名表名，design 里写迁移步骤 | 职责错位；代码一改即失效，两篇都要维护 | 实现回代码，推敲进 evolution |
| 在通用判据句写本仓模块名 | 越权；换同类项目即失真，通用层被项目层占据 | 判据句只留换项目仍成立的约束，模块名进示例并标来源 |

子域级案例与逐行自查在各 reference 的「反例」。

## 自己验

- `.libci/devkit doc check`：frontmatter、链接、可达性、表格、符号，任一红即未完成
- `git diff` 逐段看：定点替换；新增数字与承诺能在旧文找到依据
- 标题链单独读一遍：能当目录；不能即有节没承诺内容
