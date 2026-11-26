# Activity 2 — Documentation, source code and demo

Activity 2 of COMP 3111 F2026 has two parts. The **documentation part** is a single PDF submitted by the team leader. The **source code part** is the project itself, delivered as a zip on Canvas plus the repository link, and the evidence for it has to live inside this repository.

The task sheet is [`activity2-requirements.txt`](activity2-requirements.txt). Templates and samples supplied by the course are in [`templates/`](templates/); the required presentation format is the one shown in those templates, so do not invent a new layout. Leave them in place and do not edit or delete them.

## 1. Documentation part — one PDF per team

| Item | Requirement |
|---|---|
| Team meeting minutes | At least 3, following the format of [`templates/minutes-example1..4.pdf`](templates/) |
| Gantt chart | Format of [`templates/Gantt_Chart_Sample.pdf`](templates/Gantt_Chart_Sample.pdf) |
| Sprint 2 backlog with a burn-down chart | Use [`templates/burndown-chart-template.xlsx`](templates/burndown-chart-template.xlsx) |
| Representative Git commit log | Screenshots of the commit log on GitHub are acceptable |

All four items are integrated into one PDF. Only the team leader submits it.

## 2. Source code and demo part

The application must be fully functional, with every member's assigned task complete. The teaching assistants will clone this repository or unpack the submitted zip and test it locally.

This part requires, inside the repository:

- screenshots of the application running, with sample inputs and outputs;
- a report on the unit testing, 100% of the tests passing;
- a coverage report, more than 65% branch coverage;
- JavaDoc for the implemented tasks;
- supplementary notes in any format (PDF, slides, linked pages, screen recording): system characteristics, the "wow" factors, analysis of the algorithms, justifications for recommendation results, assumptions and limitations.

**When the screenshots are taken.** Once, before submission — not task by task. The task sheet lists "screenshots of the execution of the application showing sample inputs and outputs" as one delivery artefact among several; progress is recorded by the backlog, the burn-down chart and the commit log, not by screenshots. Take them in the integration week, once every portal runs end to end, and retake them if the code changes afterwards.

Organise them by capability rather than by task number, so that they show the system working as a whole: one complete flow (browse → listing detail → offer → deal → rating) says more than one picture per page.

A single still cannot show more than one step, so:

- a failed action can carry both input and output in one picture — the rejected value stays in the field and the message appears below it;
- a successful action usually replaces the screen, so its input goes in the caption instead;
- when a flow needs several steps, splice the pictures and label them (a), (b), … or record a short screen capture. The task sheet allows "screen capture, video clip" for the supplementary notes.

### What is in `evidence/`

```
evidence/
├── screenshots/                ← grouped by portal, then by screen
│   ├── homepage.png            ← the portal chooser, the first screen of the application
│   └── admin/
│       ├── login/              ← one picture per outcome: empty, wrong password, unknown user,
│       │                          wrong role, logout
│       ├── listing-review/     ← the queue, the detail dialog, approve, reject and its refusals
│       ├── manage-listings/    ← the list and its five filters, detail, edit, takedown, deletion,
│       │                          and the entry written on a seller's behalf
│       ├── manage-users/       ← the list and its filters, account detail, edit, deactivate,
│       │                          add, and the deletion both blocked and confirmed
│       ├── deals-record/       ← the table and its seven filters, and the detail dialog
│       ├── notifications/      ← the board, the category filter, both mark-read actions, a jump
│       ├── seller-ratings/     ← the list, four filters, details, hide and restore
│       ├── reports/            ← the queue, the detail dialog, dismiss and take down
│       └── profile/            ← the administrator's own name and password, with every refusal
├── output_csv/                 ← the file the deals screen exports, kept as the output it produces
├── surefire-summary.txt        ← the unit test report: command, revision, one line per class, total
├── jacoco-branch-coverage.csv  ← the JaCoCo report, copied verbatim from the build
├── coverage-summary.md         ← the same figures per package, and the threshold they are held to
└── javadoc-summary.md          ← how the JavaDoc is generated and which classes carry it
```

Every screen folder opens with `basic-view.png`, the screen as it is when first reached, and the
files after it name the state they show. A refused form keeps the rejected value in the field with
the message below it, so the picture holds both the input and the output.

The test, coverage and JavaDoc figures are a snapshot of one run: each of the three files records
the command that produced it and the revision it was taken on, so a figure that disagrees with the
code can be traced to a stale copy rather than to a failing check.

## 3. Plan of work — sprint, backlog, Gantt chart, burn-down chart

### Timeline

The deadline is **26 November 2026, 23:59**. That leaves four working weeks.

| Week | Dates | Focus |
|---|---|---|
| Week 1 | Wed 28 Oct – Sun 1 Nov | Sprint planning, backlog fixed, implementation starts |
| Week 2 | Mon 2 Nov – Sun 8 Nov | Implementation continues, mid-sprint review |
| Week 3 | Mon 9 Nov – Sun 15 Nov | Integration, tests, coverage, documentation assembly |
| Week 4 | Mon 16 Nov – Sun 22 Nov | Integration, tests and coverage continue; documentation assembly |
| Final days | Mon 23 Nov – Thu 26 Nov, until 23:59 | Zip, final checks, Canvas submission |

### One sprint only

This phase is a **single sprint**, running from 28 October 2026 to the submission on 26 November 2026. The course template and the task sheet call it **Sprint 2**, so keep that name — we do not need a Sprint 1 document, and the backlog, the burn-down chart and the Gantt chart all describe this one sprint.

### Backlog

One backlog item per subtask of the project brief, **26 items for the brief's subtasks**, plus six rows for work that the brief does not list:

| Task | Subtasks | Items |
|---|---|---|
| Task 1 — Buyer Portal | 1.1 – 1.9 | 9 |
| Task 2 — Seller Portal | 2.1 – 2.8 | 8 |
| Task 3 — Admin Portal | 3.1 – 3.9 | 9 |
| Not in the brief | `9.0` – `9.5` | 6 |

Each row carries: **ID** (`1.3`, `2.5`, …), task name, owner, estimate in hours, priority, status, and the acceptance criterion quoted from the brief. Keeping the brief's own numbering means the backlog, the Gantt chart and the commit log can all be cross-checked against the requirements.

The `9.x` rows count as backlog rows like any other, but are numbered outside the brief on purpose. `9.0` records the reply of 4 November, which required the in-memory store to be replaced by SQLite behind repositories and services: that requirement is not one of the brief's subtasks, so it takes no row of Task 1 to Task 3 and carries the number of the work item it belongs to in the task list instead. The other five are work the brief does not name but the submission needs — the access guard, the demo seed data, the sample photos with their notes, the controller slimming, and the evidence archive. `9.0` is described in [`docs/data-layer-implementation-record.md`](docs/data-layer-implementation-record.md).

The **Sprint 2 backlog is those 32 rows** — 26 from the brief, 6 outside it — kept in [`plan/backlog.csv`](plan/backlog.csv) together with the owners, the estimates, the weekly remaining hours and the start and end dates. Both charts are drawn from that one file. All 26 brief subtasks have to be finished inside the sprint; the refactor was done on 4 and 5 November, at six hours.

### Burn-down chart

The data is kept in plain text in [`plan/backlog.csv`](plan/backlog.csv); the chart is produced from a copy of `templates/burndown-chart-template.xlsx` placed in `plan/`.

`plan/backlog.csv` columns: `task_id`, `task`, `owner`, `estimate_hours`, one `remaining_...` column per checkpoint in the sprint, then `start_date`, `end_date`, `duration_days` and `status`. The `remaining_...` columns are what the burn-down chart reads — add or remove date columns as needed. The `TOTAL` row sums the remaining hours per column and is what the burn-down line plots; the `IDEAL` row holds the straight line from the initial total down to zero at submission. Rows `MILESTONE-1` to `MILESTONE-3` have no hours and are used by the Gantt chart only.

In the spreadsheet: `A1` is `Sprint Tasks (Sprint Backlog)` with one task per row from row 2 down to row 33, one for each of the 32 backlog rows; the header row from `B1` onwards holds the week labels, which must be replaced with our own dates; each cell is the hours **remaining** for that task at the end of that period; row 34 is `Total hours`. The template ships with 23 task rows, so extend the table down to 32 before filling it in. It carries the sum formula in one cell only, so copy it across every column that holds data, and make the embedded chart's data range match those columns.

Practical points:

- Update it **once a week on a fixed day**, from the real state of the work. Do not fill it in at the end: a line that only drops on the last day is obviously backfilled.
- Add a second series for the **ideal line** (from the initial total hours straight down to zero on 26 November) so the actual line can be judged against a plan.

### Gantt chart

Follow the layout of `templates/Gantt_Chart_Sample.pdf`: a title bar, week columns subdivided into `M T W T F` day cells, rows grouped by Task 1 / Task 2 / Task 3 with a fourth group for the six rows outside the brief, one activity per row, one coloured bar per activity spanning its start and end day, plus milestone rows (Activity 1 submitted, integration done, final submission). Drawing it in PowerPoint over a table is the fastest way to match the sample's look.

Its inputs are the same 32 backlog rows, read from the `owner`, `start_date`, `end_date` and `duration_days` columns of [`plan/backlog.csv`](plan/backlog.csv). The Gantt chart is **not** derived from the burn-down chart, and the burn-down chart is not derived from it: both are views of the same backlog, one showing the schedule, the other showing progress. The only numbers that must agree between them are the task names and the total estimated hours.

All four artefacts must stay consistent with each other: activity names in the Gantt chart, IDs in the backlog, dates in the meeting minutes and the timing of the commit log are read side by side by the graders.

### Meetings

Three meetings during the sprint. Markdown drafts of the minutes are kept locally in `minutes/` and are git-ignored; what enters the submission is the exported PDF, laid out after the course template.

| Meeting | Date | Focus | Output |
|---|---|---|---|
| 1 | Wed 28 Oct | Requirements walk-through, sprint and backlog fixed, test and git setup agreed | Backlog with owners and estimates, division of work |
| 2 | Sun 8 Nov | Progress, blockers, burn-down update, UI and data-model alignment | Updated backlog status, first commit-log screenshots |
| 3 | Wed 25 Nov | Demonstration of the admin and buyer portals, the defects found, the design of the seller part and the submission plan | Fixed buyer defects, seller design, plan for the last day |

### Status

Documentation part: the three sets of minutes are in `minutes/`, laid out after the course template and compiled with `xelatex`. They are merged with the backlog, its burn-down chart, the Gantt chart and the commit log into the single PDF in `Activity2_Documentation.pdf`; both charts are drawn from `plan/backlog.csv`.

Source code part: implemented on top of SQLite, behind repositories and services, as the reply of 4 November requires. All three portals are complete; the seller portal was merged on 26 November (PR #59). `.\mvnw.cmd -o clean test` runs 16 test classes and 225 cases, all passing. The branch coverage in [`evidence/`](evidence/) is the snapshot of 26 November at `c89b7c3` — 67.3% (1040 / 1545) over the packages that need no toolkit — and is regenerated before submission. The screenshots, the exported file and the three reports are in [`evidence/`](evidence/), described in section 2.

## Planned layout

```
activity2/
├── README.md                      ← this file
├── activity2-requirements.txt     ← task sheet
├── templates/                     ← course templates and samples (do not edit or delete)
│   ├── minutes-example1..4.pdf
│   ├── Gantt_Chart_Sample.pdf
│   └── burndown-chart-template.xlsx
├── minutes/                       ← meeting notes (markdown drafts are git-ignored)
│   ├── meeting-01/                ← 2026-10-28, the sprint kick-off
│   │   ├── 2026-10-28-meeting-01.tex
│   │   └── 2026-10-28-meeting-01.pdf
│   ├── meeting-02/                ← 2026-11-08, the mid-sprint review
│   └── meeting-03/                ← 2026-11-25, the last meeting before the submission
├── plan/                          ← plain-text input for the two charts
│   └── backlog.csv
├── evidence/                      ← screenshots, exported CSV, test report, coverage, JavaDoc
│                                     (laid out in section 2)
└── Activity2_Documentation.pdf    ← the single integrated PDF submitted on Canvas
```

`plan/` and `evidence/` are in place; `Activity2_Documentation.pdf` is added when the parts are merged. Keep pure build output out of the repository.

---

# Activity 2 —— 文档、源码与演示（中文版）

COMP 3111 F2026 的 Activity 2 分两部分。**文档部分**是一份由组长提交的 PDF。**源码部分**是项目本身：以 ZIP 形式提交到 Canvas 并附仓库链接，且相关证据必须留在本仓库内。

任务书见 [`activity2-requirements.txt`](activity2-requirements.txt)。课程提供的模板与样例统一放在 [`templates/`](templates/)；展示格式必须沿用模板，不要自创新版式。模板保持原位，不要修改或删除。

## 一、文档部分 —— 每组一份 PDF

| 项目 | 要求 |
|---|---|
| 团队会议纪要 | 至少 3 份，格式参照 [`templates/minutes-example1..4.pdf`](templates/) |
| 甘特图 | 格式参照 [`templates/Gantt_Chart_Sample.pdf`](templates/Gantt_Chart_Sample.pdf) |
| Sprint 2 backlog 与燃尽图 | 使用 [`templates/burndown-chart-template.xlsx`](templates/burndown-chart-template.xlsx) |
| 代表性 Git commit log | GitHub 上的 commit log 截图即可 |

四项整合为一份 PDF，只由组长提交。

## 二、源码与演示部分

应用必须完全可用，且每位成员分工内的任务都已完成。助教会克隆本仓库或解压提交的 ZIP，在本机实测。

仓库内需要提供：

- 应用运行截图，含示例输入与输出；
- 单元测试报告，测试 100% 通过；
- 覆盖率报告，分支覆盖超过 65%；
- 已实现任务的 JavaDoc；
- 补充说明（格式不限：PDF、PPT、在线页面、录屏均可）：系统特性、亮点（WoW factors）、算法分析、推荐结果的依据、假设与局限。

**截图的时机。** 交付前统一截一次，不按任务分批。任务书要求的「应用运行截图，含示例输入与输出」是交付物之一，进度留痕由 backlog、燃尽图与 commit log 负责，不靠截图。截取时间放在整合周，待三个门户的流程都能端到端跑通之后再进行；若之后又改了代码，需要重截。

截图按系统能力组织，而不是按任务编号，以体现系统整体可用：一条完整流程（浏览 → 商品详情 → 报价 → 成交 → 评价）比每页一张更能说明问题。

一张静态图承载不了多个动作，因此：

- 失败动作可以让输入与输出出现在同一张图里 —— 被拒绝的值仍留在输入框，提示显示在下方；
- 成功动作通常会切走当前界面，其输入写入图注；
- 需要体现多个步骤时，把若干张图拼接并标注 (a)、(b)……，或录一段简短屏幕录像；任务书对补充说明明确允许「录屏、视频片段」。

### `evidence/` 里有什么

```
evidence/
├── screenshots/                ← 先按门户分，再按页面分
│   ├── homepage.png            ← 门户选择页，应用的第一屏
│   └── admin/
│       ├── login/              ← 每种结果一张：空值、密码错、用户名不存在、角色不符、登出
│       ├── listing-review/     ← 队列、详情框、批准、驳回及其各类拒绝
│       ├── manage-listings/    ← 列表与五个筛选、详情、编辑、下架、删除，以及代卖家新增
│       ├── manage-users/       ← 列表与筛选、账号详情、编辑、停用、新增，删除的被阻塞与确认
│       ├── deals-record/       ← 表格与七个筛选、详情框
│       ├── notifications/      ← 通知板、分类筛选、两个已读动作、一次跳转
│       ├── seller-ratings/     ← 列表、四个筛选、详情、隐藏与恢复
│       ├── reports/            ← 队列、详情框、忽略与下架
│       └── profile/            ← 管理员自己的全名与密码，含各类拒绝
├── output_csv/                 ← 交易页导出的文件，作为它产生的输出保留
├── surefire-summary.txt        ← 单测报告：命令、revision、逐类一行、合计
├── jacoco-branch-coverage.csv  ← JaCoCo 报告，从构建产物原样复制
├── coverage-summary.md         ← 同批数字按包列出，并写明对它们适用的门槛
└── javadoc-summary.md          ← JavaDoc 如何生成、哪些类带注释
```

每个页面目录的第一张是 `basic-view.png`，即刚进入该页时的样子，其后各张按所展示的状态命名。被拒绝的表单会把不合格的值留在输入框、提示显示在下方，因此一张图同时含有输入与输出。

测试、覆盖率与 JavaDoc 三份数字是同一次运行的快照：三个文件都写明了产生它的命令与当时的 revision，所以数字与代码不一致时，可以判断是副本过期，而不是某项检查没通过。

## 三、工作安排 —— sprint、backlog、甘特图、燃尽图

### 时间轴

截止时间是 **2026 年 11 月 26 日 23:59**，可用时间只有四周。

| 周次 | 日期 | 重点 |
|---|---|---|
| Week 1 | 10 月 28 日（周三）– 11 月 1 日（周日） | Sprint 规划、backlog 定稿、开始实现 |
| Week 2 | 11 月 2 日 – 11 月 8 日 | 继续实现、中期检查 |
| Week 3 | 11 月 9 日 – 11 月 15 日 | 联调、测试与覆盖率、文档整合 |
| Week 4 | 11 月 16 日 – 11 月 22 日 | 继续联调、测试与覆盖率，文档整合 |
| 最后几天 | 11 月 23 日 – 11 月 26 日，23:59 前 | 打包 ZIP、终检、Canvas 提交 |

### 只有一个 Sprint

这一阶段是**一个 Sprint**，从 2026 年 10 月 28 日到 11 月 26 日提交。课程模板与任务书都称它为 **Sprint 2**，沿用这个名字即可 —— 我们不需要写 Sprint 1 的文档，backlog、燃尽图、甘特图描述的都是这一个 Sprint。

### Backlog

按项目 brief 的子任务拆，**brief 的子任务共 26 条**，另加六行 brief 未列的工作：

| 主任务 | 子任务 | 条数 |
|---|---|---|
| Task 1 —— 买家门户 | 1.1 – 1.9 | 9 |
| Task 2 —— 卖家门户 | 2.1 – 2.8 | 8 |
| Task 3 —— 管理员门户 | 3.1 – 3.9 | 9 |
| brief 未列 | `9.0` – `9.5` | 6 |

每行包含：**ID**（`1.3`、`2.5` …）、任务名、负责人、估算工时、优先级、状态，以及从 brief 原文摘出的验收标准。沿用 brief 自己的编号，backlog、甘特图、commit log 才能和需求逐条对应。

`9.x` 这几行和其它行一样算 backlog 行，但有意编在 brief 编号之外。`9.0` 记的是 11 月 4 日的答复要求：把内存单例换成 SQLite，并加上 repository 与 service 分层。这一项不属于 brief 的子任务，因此不占用 Task 1 到 Task 3 的任何一行，改用它在任务台账中所属工作项的编号。其余五行是 brief 没有点名、但本次提交需要做的工作 —— 权限守卫、演示种子数据、样例照片与其说明、控制器瘦身、证据归档。`9.0` 的细节见 [`docs/data-layer-implementation-record.md`](docs/data-layer-implementation-record.md)。

**Sprint 2 backlog 就是这 32 行** —— brief 的 26 条，加 brief 之外的 6 条 —— 连同负责人、估算、每周剩余工时与起止日期一起记在 [`plan/backlog.csv`](plan/backlog.csv)，两张图都从这一个文件生成。brief 的 26 条都必须在本次 Sprint 内完成；数据层重构已于 11 月 4 日至 5 日完成，用时 6 小时。

### 燃尽图

数据以纯文本保存在 [`plan/backlog.csv`](plan/backlog.csv)，图由 `templates/burndown-chart-template.xlsx` 复制到 `plan/` 后生成。

`plan/backlog.csv` 的列：`task_id`、`task`、`owner`、`estimate_hours`，之后每个检查点一列 `remaining_...`，再往后是 `start_date`、`end_date`、`duration_days`、`status`。燃尽图读的是那几列 `remaining_...`，日期列按需增删。`TOTAL` 行按列汇总剩余工时，就是燃尽曲线要画的数值；`IDEAL` 行是从起始总量直线降到提交日 0 的理想线。`MILESTONE-1` 到 `MILESTONE-3` 三行没有工时，只给甘特图用。

表格里：`A1` 是 `Sprint Tasks (Sprint Backlog)`，第 2 行到第 33 行每行一个 Sprint 任务，对应 backlog 的 32 行；从 `B1` 起的表头行填我们的周次标签；每个格子填「该任务在该时段末的**剩余工时**」；第 34 行是 `Total hours`。模板自带 23 个任务行，填之前先把表体拉到 32 行。模板只在一个格子里给了求和公式，必须复制到每一个有数据的列，并让内嵌图表的数据区与这些列一致。

几个实操要点：

- **每周固定一天更新一次**，填真实状态。不要最后补填 —— 只在最后一天下降的曲线一眼就能看出是事后编的。
- 再加一条**理想线**（从起始总工时直线降到 11 月 26 日的 0）作为第二个序列，实际线才有对照。

### 甘特图

版式照 `templates/Gantt_Chart_Sample.pdf`：标题条、按周分组并细分到 `M T W T F` 每天一列的横轴、按 Task 1 / Task 2 / Task 3 外加 brief 之外那 6 条的分组且每行一个 activity 的纵轴、每个活动一条跨起止日期的彩色横条，再加里程碑行（Activity 1 已提交、联调完成、最终提交）。用 PowerPoint 在表格上直接画，是还原样例观感最快的做法。

它的输入是同一份 32 行 backlog，负责人与起止日期读的是 [`plan/backlog.csv`](plan/backlog.csv) 的 `owner`、`start_date`、`end_date`、`duration_days` 四列。甘特图**不是**从燃尽图推导出来的，燃尽图也不是从它推导的：两者都是同一份 backlog 的视图，一个显示排期，一个显示进度。两者之间唯一必须一致的是任务名与总估算工时。

四份产物之间要自洽：甘特图里的活动名、backlog 里的 ID、会议纪要里的日期、commit log 的时间段，助教是并排对照着看的。

### 会议

共三次。纪要草稿以 markdown 保存在 `minutes/`，并已加入 `.gitignore`；最终提交的是按课程模板导出的 PDF。

| 会议 | 日期 | 主题 | 产出 |
|---|---|---|---|
| 1 | 10 月 28 日（周三） | 过需求、定 Sprint 与 backlog、定测试与 Git 基建 | 带负责人与估算的 backlog、分工表 |
| 2 | 11 月 8 日（周日） | 进度与阻塞、更新燃尽图、统一界面与数据模型 | 更新后的 backlog 状态、第一批 commit log 截图 |
| 3 | 11 月 25 日（周三） | admin 与 buyer 两个门户的演示、演示中发现的缺陷、seller 部分的实现方案与提交计划 | 修好的 buyer 缺陷、seller 实现方案、最后一天的安排 |

### 状态

文档部分：三份会议纪要已齐，均在 `minutes/`，按课程模板排版、用 `xelatex` 编译。它们与 backlog、燃尽图、甘特图和 commit log 一并合入 `Activity2_Documentation.pdf`；两张图都由 `plan/backlog.csv` 生成。

源码部分：已在 SQLite 之上、经 repository 与 service 分层实现，即 11 月 4 日答复的要求。三个门户均已完成，卖家门户于 11 月 26 日合并（PR #59）。`.\mvnw.cmd -o clean test` 跑 16 个测试类、225 个用例，全绿。`evidence/` 里的分支覆盖是 11 月 26 日、`c89b7c3` 的快照 —— 不需要 JavaFX toolkit 的那些包为 67.3%（1040 / 1545）—— 提交前重生成。截图、导出的文件与三份报告都在 [`evidence/`](evidence/)，构成见第二节。

## 计划结构

```
activity2/
├── README.md                      ← 本文件
├── activity2-requirements.txt     ← 任务书
├── templates/                     ← 课程模板与样例（不要修改或删除）
│   ├── minutes-example1..4.pdf
│   ├── Gantt_Chart_Sample.pdf
│   └── burndown-chart-template.xlsx
├── minutes/                       ← 会议纪要（markdown 草稿不入库）
│   ├── meeting-01/                ← 2026-10-28，Sprint 启动会
│   │   ├── 2026-10-28-meeting-01.tex
│   │   └── 2026-10-28-meeting-01.pdf
│   ├── meeting-02/                ← 2026-11-08，中期检查会
│   └── meeting-03/                ← 2026-11-25，提交前的最后一次会议
├── plan/                          ← 两张图的纯文本输入
│   └── backlog.csv
├── evidence/                      ← 截图、导出的 CSV、单测报告、覆盖率、JavaDoc
│                                     （目录构成见第二节）
└── Activity2_Documentation.pdf    ← 提交到 Canvas 的那一份整合 PDF
```

`plan/` 与 `evidence/` 已建好；`Activity2_Documentation.pdf` 在各部分合并后再加入。纯构建产物不要入库。
