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

3 个 actor、28 个用例、**29 条关联全部是 actor 主动发起**，因此 29 条全部为带箭头。

主图（Page 1）29 条：Buyer 11 条、Seller 10 条、Admin 8 条；三个分角色页 11 + 10 + 8 条，共 58 条，全部 `endArrow=open`。

`UC-X01 Chat` 是唯一由两个 actor 参与的用例：图上只有**一个椭圆**，Buyer 与 Seller 各连一条线。除此之外每个椭圆只连一个 actor。

**被评价的一方不连评价用例。** `UC-B10 Rate Seller` 只连 Buyer；卖家在评价这件事上的目标是另一件事（处理已收到的评价），对应 `UC-S09 Handle Reviews`，单独一个椭圆。2026-11-03 的评分反馈明确指出过这一点。

本项目目前**没有**"actor 被动接受系统行为"的用例——到期提醒、审核结果、下架通知等都是别的用例流程里的系统步骤，不是独立用例，所以连直线的那条规则暂时用不上。若评审后新增了纯接收型用例，那条关联才画成直线。

---

## D2 · 与本规则配套的既有约定

- 用例之间**不画任何箭头**（无 generalization、无 `<<extend>>`、无 `<<include>>`），见 CONVENTIONS R1。
- 共享用例在图上**只画一个椭圆**，参与它的每个 actor 各连一条线。
- 一个角色一列，actor 在自己那一列的左侧、垂直居中，连线呈扇形落在该列各椭圆的**左缘中点**。扇形只经过列左侧的空白带，因此没有连线穿过椭圆。
- **每个角色一个系统边界框**，actor 落在该框**之外**（UML 要求 actor 在系统外部）。三个框标同名 `HKUST Marketplace`，表示同一系统的三个部分。旧版只有一个大框，Seller 与 Admin 的小人被包在框内，2026-11-03 由用户指出后改掉。
- `Chat` 排在 Buyer 列首位，Buyer 连它的左缘；Seller 连它的**右缘**，走 Buyer 列与 Seller 列之间的空白带。
- 图的布局由 [`build_use_case_diagram.py`](build_use_case_diagram.py) 计算，`.drawio` 与 `.png` 由它一次生成，两者不会走形。改图改这个脚本，不在 draw.io 里手改。
