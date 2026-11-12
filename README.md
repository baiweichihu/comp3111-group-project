# COMP 3111 F2026 · HKUST Marketplace

Group project repository for COMP 3111 (F2026). The team is building a campus marketplace for HKUST — one application serving three roles: **buyer**, **seller** and **administrator**. Java only. Three members, one main task each.

- Rules for team members and for AI agents: [`AGENTS.md`](AGENTS.md)
- Each activity and each lab has its own README; this file only covers the project as a whole.

## Project scope

| Task | Portal | Owner | Core capability |
|---|---|---|---|
| Task 1 | Buyer Portal | Jingren | Register, log in, browse and search listings, send an offer / borrow request / claim, manage ongoing deals, deal history, rate sellers, notification board |
| Task 2 | Seller Portal | Wai Kin | Register, log in, post an item (sell / lend / giveaway), manage listings, respond to requests, profile, notification board, statistics, handle reviews |
| Task 3 | Admin Portal | Linfeng | Log in only (no registration), review listings, manage all users, manage all listings, all deals, platform-wide seller ratings, notification board |

The authoritative requirements are the course brief plus the task sheets kept in the repository: [`activity1/activity1-requirements.txt`](activity1/activity1-requirements.txt) and [`activity2/activity2-requirements.txt`](activity2/activity2-requirements.txt).

## Team

| Member | Folder | Main task | Activity 1 contribution |
|---|---|---|---|
| Linfeng | `Linfeng` | Task 3 — Admin Portal | Admin use-case specifications, team use-case diagram |
| Jingren | `Jingren` | Task 1 — Buyer Portal | Buyer use-case specifications, class diagram |
| Wai Kin | `ricky` | Task 2 — Seller Portal | Seller use-case specifications, check of both diagrams |

Names, student IDs and e-mail addresses are kept in [`group-info.txt`](group-info.txt), which is the only place they live.

## Deliverables and progress

| Deliverable | Content | Location | Status |
|---|---|---|---|
| Activity 1 — requirements analysis | Class diagram, use-case diagram and use-case specifications for all three roles, integrated into one PDF | [`activity1/`](activity1/README.md) | Submitted |
| Activity 2 — documentation | At least 3 team meeting minutes, a Gantt chart, a Sprint 2 backlog with a burn-down chart, representative Git commit log | [`activity2/`](activity2/README.md) | In progress — deadline 26 Nov 2026, 23:59 |
| Activity 2 — source code and demo | Runnable Java application, screenshots of sample inputs and outputs, unit test report (100% pass), coverage report (> 65% branch coverage), JavaDoc, supplementary notes | [`app/`](app/README.md) + [`activity2/`](activity2/README.md) | In progress |
| Lab 7 — unit testing (individual) | JUnit test case (at least 2 tests), test report, coverage report, submitted as a PDF per member | [`lab7/`](lab7/README.md) | |
| Final submission | Project zip, repository link, and a README with install and run instructions | Repository root | Not started |

## Repository structure

```
comp3111-group-project/
├── README.md                       ← this file (project-level, English then Chinese)
├── AGENTS.md                       ← rules for members and AI agents
├── group-info.txt                  ← names, student IDs, e-mail addresses
├── .gitignore
├── app/                            ← the application; see app/README.md
│   ├── README.md
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd / .mvn/
│   └── src/main/ (java, resources), src/test/java
├── activity1/                      ← requirements analysis; see activity1/README.md
│   ├── README.md
│   ├── CONVENTIONS.md
│   ├── activity1-requirements.txt
│   ├── UseCaseDetailedSpecification.pdf
│   ├── Jingren/
│   ├── Linfeng/
│   └── ricky/
├── activity2/                      ← documentation, source code, demo; see activity2/README.md
│   ├── README.md
│   ├── activity2-requirements.txt
│   ├── templates/                  ← course templates and samples (not to be edited)
│   ├── minutes/                    ← weekly meeting notes
│   ├── plan/                       ← burn-down and Gantt chart data
│   ├── docs/                       ← notes kept in the repository
│   └── evidence/                   ← screenshots, test and coverage reports, JavaDoc
└── lab7/                           ← individual unit-testing lab; see lab7/README.md
    └── README.md
```

Folder names inside `activity1/` are the member's own handle: `Linfeng` = Linfeng, `Jingren` = Jingren, `ricky` = Wai Kin. The application is a JavaFX 21 + Maven project and lives in [`app/`](app/README.md).

## Repository rules

**Do not push to `main`.** `main` is protected by convention, not by a setting, so this only works if everyone follows it.

1. Pull `main` before starting anything.
2. Branch off `main` with a prefixed, descriptive name: `feat/`, `fix/`, `docs/`, `refactor/`, `chore/`. Examples: `refactor/activity1-layout`, `feat/linfeng-usecase-diagram`, `feat/jingren-buyer-specs`.
3. Commit and push that branch, then open a pull request into `main`.
4. Pull `main` again before starting the next branch.

Never `git push origin main`, never force-push any branch, and never rewrite a branch that has already been pushed.

**Folders.** One top-level folder per activity or lab, and each of them has its own README. Inside an activity, each member writes only in their own folder; the other members' folders and the shared files (`README.md`, `AGENTS.md`, `group-info.txt`, and the README of each activity or lab) are changed deliberately, not as a side effect.

**Another member's part — ask first, no exceptions.** You must not change anything another member is responsible for without that member's explicit agreement, obtained **before** you start. This is not a formality. Three people share one repository and one grade, so an unannounced change can break work someone is in the middle of, contradict a rule their documents have already committed to, or send two versions of the same rule to the grader. The rule covers their folder inside an activity, the documents they authored (use-case specifications, diagrams, meeting minutes), and the code of their own main task inside `app/` — `app/` is shared by all three of us, so "the file is not in anyone's folder" is **not** a licence to edit their task. Get the agreement first, in writing (an issue, a chat message or a pull-request comment), and record in the pull request what changed, why, and who agreed. A change to another member's part made without that prior agreement is a rule violation: it is reverted rather than merged, and telling the owner afterwards does not make it acceptable.

**What must not be committed.** Build artefacts and intermediate output (`_build/`, `__pycache__/`, `*.aux`, `*.log`, `*.toc`, `*.synctex.gz`), locally generated PDFs, editor folders, and anything holding credentials or personal data. Files that are already committed stay where they are.

**Commits.** English, imperative mood, one concern per commit.

## Running the application

The application lives in [`app/`](app/README.md): JavaFX 21 on Maven, needing JDK 17 or newer. Maven itself does not have to be installed — the project ships the Maven Wrapper.

```powershell
cd app
.\mvnw.cmd clean javafx:run     # Windows
./mvnw clean javafx:run         # macOS / Linux
```

The first run downloads Maven and the dependencies, so it needs a network connection. Demo accounts, running it from IntelliJ IDEA or VS Code, and troubleshooting are in [`app/README.md`](app/README.md).

All data is kept in one SQLite file at `app/data/marketplace.db`: the application opens it at start-up, brings the schema up to date, fills a fresh one with the demonstration data, and the file is excluded from git. Passwords are stored as PBKDF2 hashes (Task 3.1), and the role checks run in the controllers, because the project has no API layer.

---

# COMP 3111 F2026 · HKUST Marketplace（中文版）

COMP 3111（F2026）课程小组项目仓库。我们要为香港科技大学做一套校园 Marketplace —— 一个应用同时服务 **买家（Buyer）**、**卖家（Seller）** 与 **管理员（Admin）** 三类角色。只允许使用 Java。组内三人，每人一个主任务。

- 成员与 AI agent 都必须遵守的规则：[`AGENTS.md`](AGENTS.md)
- 每个 activity 与每个 lab 都有自己的 README；本文件只讲项目整体。

## 项目内容

| 主任务 | 门户 | 负责人 | 核心能力 |
|---|---|---|---|
| Task 1 | 买家门户 | Jingren | 注册、登录、浏览与搜索商品、提交报价/借用申请/领取、管理进行中的交易、交易历史、评价卖家、通知板 |
| Task 2 | 卖家门户 | Wai Kin | 注册、登录、发布商品（出售/出借/赠送）、管理商品、回应请求、个人资料、通知板、数据统计、处理评价 |
| Task 3 | 管理员门户 | Linfeng | 仅登录（无注册）、审核商品、管理全部用户、管理全部商品、全部交易、平台卖家评分总览、通知板 |

需求的唯一依据是课程 brief 以及仓库内的两份任务书：[`activity1/activity1-requirements.txt`](activity1/activity1-requirements.txt) 与 [`activity2/activity2-requirements.txt`](activity2/activity2-requirements.txt)。

## 分工

| 成员 | 目录 | 主任务 | Activity 1 分工 |
|---|---|---|---|
| Linfeng | `Linfeng` | Task 3 —— 管理员门户 | 管理员用例规约、团队用例图 |
| Jingren | `Jingren` | Task 1 —— 买家门户 | 买家用例规约、类图 |
| Wai Kin | `ricky` | Task 2 —— 卖家门户 | 卖家用例规约、两张图的检查 |

姓名、学号与邮箱只保存在 [`group-info.txt`](group-info.txt) 一处。

## 交付物与进度

| 交付物 | 内容 | 位置 | 状态 |
|---|---|---|---|
| Activity 1 —— 需求分析 | 类图、用例图，以及买家/卖家/管理员三套用例规约，整合为一份 PDF | [`activity1/`](activity1/README.md) | 已提交 |
| Activity 2 —— 文档部分 | 至少 3 份团队会议纪要、甘特图、Sprint 2 backlog 与燃尽图、代表性 Git commit log | [`activity2/`](activity2/README.md) | 进行中 —— 截止 2026-11-26 23:59 |
| Activity 2 —— 源码与演示 | 可运行的 Java 应用、示例输入输出的运行截图、单元测试报告（100% 通过）、覆盖率报告（分支覆盖 > 65%）、JavaDoc、补充说明 | [`app/`](app/README.md) + [`activity2/`](activity2/README.md) | 进行中 |
| Lab 7 —— 单元测试（个人） | JUnit 测试用例（至少 2 个测试）、测试报告、覆盖率报告，每人提交一份 PDF | [`lab7/`](lab7/README.md) | |
| 最终提交 | 项目 ZIP、仓库链接，以及写明安装与运行步骤的 README | 仓库根目录 | 未开始 |

## 仓库结构

```
comp3111-group-project/
├── README.md                       ← 本文件（项目级，英文在上、中文在下）
├── AGENTS.md                       ← 成员与 AI agent 的规则
├── group-info.txt                  ← 姓名、学号、邮箱
├── .gitignore
├── app/                            ← 应用本体；见 app/README.md
│   ├── README.md
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd / .mvn/
│   └── src/main/（java、resources），src/test/java
├── activity1/                      ← 需求分析；见 activity1/README.md
│   ├── README.md
│   ├── CONVENTIONS.md
│   ├── activity1-requirements.txt
│   ├── UseCaseDetailedSpecification.pdf
│   ├── Jingren/
│   ├── Linfeng/
│   └── ricky/
├── activity2/                      ← 文档、源码与演示；见 activity2/README.md
│   ├── README.md
│   ├── activity2-requirements.txt
│   ├── templates/                  ← 课程模板与样例（不要修改）
│   ├── minutes/                    ← 每周会议纪要
│   ├── plan/                       ← 燃尽图与甘特图的数据
│   ├── docs/                       ← 留在仓库内的说明文档
│   └── evidence/                   ← 运行截图、测试与覆盖率报告、JavaDoc
└── lab7/                           ← 个人单元测试 lab；见 lab7/README.md
    └── README.md
```

`activity1/` 下的目录名就是成员自己的 handle：`Linfeng` = Linfeng，`Jingren` = Jingren，`ricky` = Wai Kin。应用是 JavaFX 21 + Maven 工程，放在 [`app/`](app/README.md)。

## 仓库规则

**不要往 `main` 推送。** `main` 靠约定保护，而不是靠仓库设置，所以只有每个人都遵守才有意义。

1. 动手前先拉取 `main`。
2. 从 `main` 切出带前缀、名字能说明意图的分支：`feat/`、`fix/`、`docs/`、`refactor/`、`chore/`。例如 `refactor/activity1-layout`、`feat/linfeng-usecase-diagram`、`feat/jingren-buyer-specs`。
3. 在该分支上提交并推送，然后向 `main` 开 pull request。
4. 开始下一个分支前再次拉取 `main`。

永远不要 `git push origin main`，永远不要 force-push 任何分支，也不要改写已经推送过的分支。

**目录。** 每个 activity 或 lab 一个顶层目录，且各自带一个 README。在 activity 内部，每个人只写自己的目录；别人的目录与共享文件（`README.md`、`AGENTS.md`、`group-info.txt`，以及各 activity / lab 的 README）必须有意识地修改，不能顺手带上。

**别人的部分 —— 先问，没有例外。** 未经该成员在动工**之前**明确同意，不得改动任何由其他成员负责的内容。这不是走形式：三个人共用同一个仓库、同一个分数，一个没打招呼的改动可能打断别人正在写的东西、与其文档里已经定下的规则互相矛盾，或者把同一条规则的两种版本交给助教。范围包括：他们在 activity 下的目录、他们撰写的文档（用例规约、图表、会议纪要），以及 `app/` 中属于他们主任务的代码 —— `app/` 是三人共用的，“这个文件不在任何人的目录里”**不**构成可以改别人任务的理由。必须先取得书面同意（issue、聊天记录或 pull request 评论），并在 pull request 中写明改了什么、为什么改、由谁同意。未经事先同意就改动他人部分属于违反约定：该改动会被回退而不是合并，事后告知本人也不能让它变得可接受。

**不要提交的内容。** 构建产物与中间输出（`_build/`、`__pycache__/`、`*.aux`、`*.log`、`*.toc`、`*.synctex.gz`）、本地生成的 PDF、编辑器目录，以及任何含凭证或个人数据的文件。已经提交的文件保持原样。

**提交信息。** 英文、祈使句、一次提交只做一件事。

## 运行应用

应用在 [`app/`](app/README.md)：JavaFX 21 + Maven，需要 JDK 17 或更高版本。无需预装 Maven —— 工程自带 Maven Wrapper。

```powershell
cd app
.\mvnw.cmd clean javafx:run     # Windows
./mvnw clean javafx:run         # macOS / Linux
```

首次运行会自动下载 Maven 与依赖，需要联网。演示账号、在 IntelliJ IDEA / VS Code 中运行的方法以及故障排查见 [`app/README.md`](app/README.md)。

应用的数据保存在 `app/data/marketplace.db` 这一个 SQLite 文件中：启动时打开该文件、把表结构升级到当前版本、在空库中写入演示数据，该文件不入库。密码自 Task 3.1 起以 PBKDF2 哈希存储；角色校验在控制器中完成，因为本项目没有 API 层。
