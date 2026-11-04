# Activity 1 · 写作规范

## R1 · 用例之间禁止 generalization

- **禁止**在两个 use case 之间画空心三角箭头。
- **Actor 之间允许** generalization（本项目用不上）。
- **类图的继承不受限制**，现有 `User → Buyer/Seller/Admin`、`Offer → SaleOffer/BorrowRequest/Claim` 保留。

替代写法：相似用例**合并成一个**，差异写进 Basic Flow 的 `If X activity is selected` 分支，而不是泛化出父子用例。

---

## R2 · 规约一律用 ASU Style 1

小节顺序固定：

```
Use Case / Brief Description / Use-case Diagram
/ Basic Flow / Alternative Flows
```

- 扩展点写成 `{Title Case}`，**单独占一行**。
- 备选流第一行必须点名扩展点：`At {扩展点} if <条件>，`；最后一行写明 `resumed at {扩展点}` 或 `The use case ends.`。
- **不写 Subflows 小节**（那是 Style 2，写了就是混用两种风格）。
- 额外增加 `Actor` / `Preconditions` / `Postconditions` 三个小节 —— 三个人都要加。

---

## R3 · 一个 task 一个用例

2026-11-03 的 Activity 1 评分反馈否掉了先前「按业务目标合并」的做法：

> Your use case diagram is not correct; you have merged a lot of actions into 1 action, which is not correct; also seller->rate seller should not be an action.

用例粒度据此改为任务粒度。

- 一个 `docs/detailed_project_requirements.md` 里的 task 对应图上一个椭圆。共 28 个：27 个 task（1.1–1.10、2.1–2.9、3.1–3.8），加 `Chat`（Project Brief 有要求、无 task 编号）。
- 两个 task **不共用一个椭圆**。评价卖家（1.10）与处理已收到的评价（2.9）都涉及同一条 review 记录，但分属两个 actor 的两个目标，是两个椭圆。
- 一个 task **不拆成两个椭圆**。task 内部的步骤是 Basic Flow 的分支：2.3 的三种挂牌类型、1.5 的 offer / borrow / claim、3.2 的队列 / 详情 / 通过 / 拒绝 / 理由。

> 2026-11-04：课程详细需求更新（`docs/detailed_project_requirements.md` 为最新版），Task 1 增至 1.1–1.10、Task 2 增至 2.1–2.9，子任务共 27 个。本图因此由 26 个椭圆改为 28 个，编号随之重排（旧 1.4 报价 → 新 1.5；旧 1.9 评价 → 新 1.10；旧 2.5 资料 → 新 2.6；旧 2.7 统计 → 新 2.8；旧 2.8 处理评价 → 新 2.9）。
- 用例之间**不画任何关系**（R1）。先后依赖写成 Precondition。
- **只有发起该用例的 actor 与它相连。** 被动参与的一方另立属于自身目标的用例：卖家不连 `Rate Seller`，而连 `Handle Reviews`。
- 共享用例只剩 `Chat`：一个椭圆，Buyer 与 Seller 各连一条。
- 四条判据（有自己的触发事件、留下可观测结果、可脱离别的用例独立开始与结束、不是别的用例的一步）只用于判断一个 task 内部是否还要细分，**不再用于把多个 task 合成一个椭圆**。评分单位是 task，粒度以 task 为准。
- 规约仍按角色与业务目标组织（6 / 6 / 5 份），一份规约覆盖多个椭圆。椭圆到规约章节的对应写在 `Linfeng/use-case-list.md` 与提交件第 1 节的表里。

---

## R4 · Time 不作为 Actor

- Actor 是系统的**外部**交互方；定时器是系统内部组件，不进用例图。
- 时间驱动的行为（借用到期自动归还、到期提醒）写成相关用例流程中**系统自主执行的一步**，不单独成用例。
