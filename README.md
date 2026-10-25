# Activity 1 — Jingren 的部分

这是 COMP 3111 HKUST Marketplace 小组作业 Activity 1 里 Jingren 负责的内容。

- Buyer 的 14 个用例规格，写法是课程讲义的 Style 1，没有 subflow
- 给组员合并用的 Buyer 用例图（虚线箭头是 extend）
- 整个系统的领域类图（Buyer、Seller、Admin 都在里面，因为类图归 Jingren）

Seller 的用例由 Wai Kin 写。Admin 的用例和最后合并成一张的用例图由 Linfeng 写。

## 你现在可以交的文件

`Jingren_Activity1.pdf` 是这一部分合成后的一份文件。组员的规格到了之后，可以再合成一份小组总文件。

规格原文在 `buyer-use-case-specifications.md`，改完文字后运行：

```text
python build_diagrams.py
python build_pdf.py
```

## 需要和组员统一的内容

规格第 2 节和第 3 节是全组共用的：

- 密码规则 BR-1（Seller 和 Admin 也要用同一套）
- 用户名规则
- Listing、Offer、Deal 的状态怎么变
- 赠送物品：第一个 claim 成功，listing 变成 Reserved，卖家之后还能接受或拒绝

用例名字不要改。第 4 节的 extend 表就是和 Linfeng 那张总用例图对齐的约定。

## 怎么交

Activity 1 在 Canvas 交一个 PDF，截止 10 月 25 日 23:59。每组只交一次。

这一份小组 PDF 里要有：

- 开头写上小组信息和三个人的分工
- 类图（小组分）
- 用例图（小组分）
- 三个角色的用例规格（每人自己的分数）

`Jingren_Activity1.pdf` 是 Jingren 这一部分，还不是可以上传的小组总文件。Wai Kin 的 Seller 规格和 Linfeng 的 Admin 规格、总用例图到齐之后，再合成那一份。
