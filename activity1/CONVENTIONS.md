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

## R3 · 用例按业务流程合并，不按屏幕拆

依据COMP3111课上练习九 `E09.pdf`：Citygas 一个完整计费系统，答案只有 3 个用例（`Bill Customer` / `Process Payment` / `Terminate Account`）。

- 一个用例 = actor 的**一个业务目标**，不是一屏、不是一个子任务。
- 同一流程内的变体用 Basic Flow 的分支表达，**不拆成多个用例**。
- 一个用例**可以服务多个 actor**（Citygas 的 `Bill Customer` 就是）。
- 屏幕类操作（浏览、查看详情、查看通知、查看历史、改资料）**不单独成用例**，是别的用例的步骤。

---

## R4 · Time 不作为 Actor

- Actor 是系统的**外部**交互方；定时器是系统内部组件，不进用例图。
- 时间驱动的行为（借用到期自动归还、到期提醒）写成相关用例流程中**系统自主执行的一步**，不单独成用例。
