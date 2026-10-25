# 用例图绘制规则

适用于 [`use-case-diagram.drawio`](use-case-diagram.drawio)。用例划分与规约格式见 [`../CONVENTIONS.md`](../CONVENTIONS.md)。

---

## D1 · 关联线的箭头方向

| 情形 | 画法 |
|---|---|
| **Actor 主动发起的用例** | **带箭头的关联线**（Association 3），箭头指向用例 |
| **Actor 被动接受系统行为的用例** | **无箭头的直线** |

判据：把这条关联读成"actor 主动去做 X"，读得通就画箭头；读不通（actor 只是被系统推着接收）就画直线。

### 在 draw.io 里怎么设

选中连线 → 右侧 **Style** 面板 → **Line → End Arrow** 选 `open`；或右键 **Edit Style**，把 `endArrow=none` 改成 `endArrow=open`。

- 箭头端永远在**用例**一侧。
- 不用实心箭头（`block`），那是 UML 里流/消息的写法。

### 本图当前状态

3 个 actor、10 个用例、**17 条关联全部是 actor 主动发起**，因此 17 条全部为带箭头。

主图（Page 1）17 条：Buyer 6 条、Seller 6 条、Admin 5 条；三个分角色页 6 + 6 + 5 条，共 34 条，全部 `endArrow=open`。

`UC-C5 Fulfil Deal` 和 `UC-C3`、`UC-C4` 一样由 Buyer 与 Seller 共用：两个 actor 各连一条线，图上只有**一个椭圆**。它与 `UC-S1 Provide Item` 之间也**不画任何箭头**——挂牌结束后的议价与交接是另一个用例，不是 include 也不是 extend。

本项目目前**没有**"actor 被动接受系统行为"的用例——到期提醒、审核结果、下架通知等都是别的用例流程里的系统步骤，不是独立用例，所以连直线的那条规则暂时用不上。若评审后新增了纯接收型用例，那条关联才画成直线。

---

## D2 · 与本规则配套的既有约定

- 用例之间**不画任何箭头**（无 generalization、无 `<<extend>>`、无 `<<include>>`），见 CONVENTIONS R1。
- 共享用例在图上**只画一个椭圆**，参与它的每个 actor 各连一条线。
- 连线终点接在椭圆**左缘中点**；所有用例排成一列，保证没有任何连线穿过椭圆。
