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

## Planned layout

```
activity2/
├── README.md                      ← this file
├── activity2-requirements.txt     ← task sheet
├── templates/                     ← course templates and samples (do not edit or delete)
│   ├── minutes-example1..4.pdf
│   ├── Gantt_Chart_Sample.pdf
│   └── burndown-chart-template.xlsx
├── minutes/                       ← the team's own meeting minutes
├── plan/                          ← Gantt chart, Sprint 2 backlog, burn-down data
├── evidence/                      ← execution screenshots, test report, coverage report, JavaDoc
└── Activity2_Documentation.pdf    ← the single integrated PDF submitted on Canvas
```

Directories marked above do not exist yet; create them when the corresponding work starts, and keep generated PDFs that are only build output out of the repository.

## Status

Not started. The application source code does not exist yet, so the source code and demo part cannot begin until the build tool is fixed and the skeleton is in place.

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

## 计划结构

```
activity2/
├── README.md                      ← 本文件
├── activity2-requirements.txt     ← 任务书
├── templates/                     ← 课程模板与样例（不要修改或删除）
│   ├── minutes-example1..4.pdf
│   ├── Gantt_Chart_Sample.pdf
│   └── burndown-chart-template.xlsx
├── minutes/                       ← 团队自己的会议纪要
├── plan/                          ← 甘特图、Sprint 2 backlog、燃尽图数据
├── evidence/                      ← 运行截图、测试报告、覆盖率报告、JavaDoc
└── Activity2_Documentation.pdf    ← 提交到 Canvas 的那一份整合 PDF
```

上述标注的目录目前还不存在；对应工作开始时再创建。纯构建产物的 PDF 不要入库。

## 状态

未开始。应用源码尚不存在，因此在构建工具确定、骨架就位之前，源码与演示部分无法开始。
