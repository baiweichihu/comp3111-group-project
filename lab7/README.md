# Lab 7 — Unit testing (individual)

Lab 7 of COMP 3111 F2026 teaches unit testing and coverage reporting. The lab activity itself is practice; the **assignment is individual but is carried out in this team repository**.

## What the lab teaches

- How to write a unit test in four steps: input for the target function, expected outcome, invoke the function, compare the result with the expectation.
- The course uses **JUnit 5**. The sample project given in the lab still declares JUnit 4 — the JUnit 4 dependency is removed from `pom.xml` and the test imports are updated.
- How to generate a coverage report and how to read it: statement (instruction) coverage versus branch (decision) coverage. 100% coverage does not mean bug-free; below 50% means not enough testing effort.

## Practice part (not graded, not committed)

The practice project is cloned locally into IntelliJ IDEA from <https://github.com/usman1997/lab7>:

- `src/main/java/org/example/Library.java` — the code under test
- `src/test/java/org/example/LibraryTest.java` — the sample tests

That clone is a copy of a third-party repository. It stays on the local machine and is **not** committed here — this folder only holds our own work and notes.

## Assignment (individual, graded)

Each member, on their own new local branch for the lab (for example `lab_UnitTest`):

1. Select one or more classes of our own project and design a JUnit test case with **at least 2 tests**.
2. Run the tests and generate the test report and the coverage report.
3. Evaluate the effectiveness of the test case with reference to those two reports.

Submission is an **individual PDF** through Canvas, containing:

| Required content | Detail |
|---|---|
| Source code of the test case | Both the code being tested and the tests written for it, at least 2 tests |
| Test report | Showing all tests passed, 100% successful |
| Coverage report | Showing the coverage, at least 10% line coverage |

The document may be formatted freely as long as the three items above are present.

## Planned layout

```
lab7/
├── README.md
└── <member>/                   ← one folder per member
    ├── Lab7_<member>.pdf       ← the submitted PDF
    └── reports/                ← test report and coverage report exports
```

The test classes themselves are **not** kept in this folder: they must compile against the application, so they belong in the application's own test source tree (`src/test/java/...`). Each member adds them on their own lab branch.

---

# Lab 7 —— 单元测试（个人）（中文版）

COMP 3111 F2026 的 Lab 7 讲单元测试与覆盖率报告。Lab activity 本身是练习；**作业是个人完成，但在本团队仓库中进行**。

## 课程内容

- 单元测试四步：为目标函数写输入、写期望结果、用输入调用函数、把结果与期望比较。
- 课程使用 **JUnit 5**。Lab 提供的样例工程仍声明 JUnit 4 —— 需要从 `pom.xml` 中移除 JUnit 4 依赖并更新测试类的 import。
- 如何生成并阅读覆盖率报告：语句（指令）覆盖与分支（判定）覆盖的区别。100% 覆盖不等于没有 bug；低于 50% 说明测试投入不足。

## 练习部分（不计分，不入库）

练习工程在本地用 IntelliJ IDEA 从 <https://github.com/usman1997/lab7> 克隆：

- `src/main/java/org/example/Library.java` —— 被测代码
- `src/test/java/org/example/LibraryTest.java` —— 样例测试

那份克隆是第三方仓库的副本，只留在本机，**不**提交到这里 —— 本目录只放我们自己的产出与说明。

## 作业部分（个人，计分）

每位成员在自己的 lab 分支上（例如 `lab_UnitTest`）：

1. 从我们自己的项目中选一个或多个类，设计一个 JUnit 测试用例，**至少 2 个测试**。
2. 运行测试，生成测试报告与覆盖率报告。
3. 结合这两份报告评价测试用例的有效性。

提交方式：通过 Canvas 提交**个人 PDF**，内含：

| 必需内容 | 说明 |
|---|---|
| 测试用例源码 | 被测代码 + 自己写的测试，至少 2 个测试 |
| 测试报告 | 显示全部测试通过，100% 成功 |
| 覆盖率报告 | 显示覆盖率，行覆盖至少 10% |

只要包含以上三项，文档排版可自行决定。

## 计划结构

```
lab7/
├── README.md
└── <member>/                   ← 每人一个目录
    ├── Lab7_<member>.pdf       ← 提交的 PDF
    └── reports/                ← 测试报告与覆盖率报告导出
```

测试代码本身**不**放在本目录：它必须能对着应用编译，因此应放在应用自己的测试源码树（`src/test/java/...`）。每位成员在自己的 lab 分支上添加。
