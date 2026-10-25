# COMP 3111 · HKUST Marketplace

Group project repository for COMP 3111 F2026.

Activity 1 is a requirements analysis of the HKUST Marketplace. The team submits one PDF. The class diagram and the use-case diagram are team items. The use-case specifications are individual items, one set for each role.

## Team

| Member | Allocated work |
|---|---|
| Linfeng | Admin use-case specifications and the team use-case diagram |
| Jingren | Buyer use-case specifications and the class diagram |
| Wai Kin | Seller use-case specifications, and a check of both diagrams |

## Branching rule

**Do not push to `main`.** `main` is protected by convention, not by a setting, so this only works if everyone follows it.

Every member works on their own branch and opens a pull request:

1. Branch off `main` with a descriptive name, e.g. `refactor/activity1-layout`, `feat/linfeng-usecase-diagram`, `feat/jingren-buyer-specs`.
2. Commit and push that branch.
3. Open a pull request into `main`. 
4. Pull `main` again before starting the next branch.

Never `git push origin main`, never force-push any branch, and do not merge your own pull request without a second pair of eyes.

## Repository structure

```
comp3111-group-project/
├── README.md                            ← this file
└── activity1/
    ├── CONVENTIONS.md                   ← writing rules for all members
    ├── activity1-requirements.txt       ← task sheet
    ├── UseCaseDetailedSpecification.pdf ← ASU Style 1 / Style 2 template
    ├── Jingren/                         ← Jingren's work
    │   ├── buyer-use-case-specifications.md
    │   ├── class-diagram.svg / .png     ← the team class diagram
    │   ├── build_diagrams.py            ← generates the class diagram SVG
    │   └── build_pdf.py                 ← builds Jingren's PDF (local artefact)
    ├── Linfeng/                         ← Linfeng's work
    │   ├── admin-use-case-specifications.md  ← the five admin specifications
    │   ├── use-case-list.md
    │   ├── diagram-rules.md             ← how the use-case diagram is drawn
    │   ├── use-case-diagram.drawio
    │   ├── use-case-diagram.png         ← exported use-case diagram
    │   ├── build_submission_pdf.py      ← merges the three parts into the LaTeX submission
    │   ├── Activity1_Final_Submission.tex  ← generated LaTeX source
    │   └── Activity1_Final_Submission.pdf  ← the team submission (62 pages)
    └── ricky/                           ← Wai Kin's work
        ├── seller-use-case-specifications.md
        └── Activity1_draft_not-for-submission.pdf ← earlier HTML-to-PDF assembly, kept for history only
```

Folder names are the member's own handle: `Jingren` = Jingren, `Linfeng` = Linfeng, `ricky` = Wai Kin.

## Before writing anything

Read [`activity1/CONVENTIONS.md`](activity1/CONVENTIONS.md). It is short and it fixes four things: no use-case generalization, ASU Style 1, merge use cases by business goal, and no Time actor.

## Use-case diagram

`activity1/Linfeng/use-case-diagram.drawio` is a draw.io file with four pages:

| Page | Content |
|---|---|
| 1 – All roles | The team diagram: 3 actors, 10 use cases, no relationships between use cases. Every actor association is a directed arrow (Association 3) pointing at the use case — see [`activity1/Linfeng/diagram-rules.md`](activity1/Linfeng/diagram-rules.md) |
| 2 – Buyer | Buyer fragment |
| 3 – Seller | Seller fragment |
| 4 – Admin | Admin fragment |

To open it, download [draw.io](https://www.drawio.com/) or use <https://app.diagrams.net/> and choose **File → Open**. Editing is done on page 1; the three fragments exist so each member can read their own part without the other 9 ovals getting in the way.

Export for the PDF: **File → Export as → PNG** at 300 dpi (or SVG). Keep the export in `activity1/Linfeng/` next to the `.drawio` file; the committed one is `use-case-diagram.png`.

## Regenerating Jingren's class diagram

```powershell
cd activity1/Jingren
python build_diagrams.py     # writes class-diagram.svg and its .png preview
python build_pdf.py          # writes Jingren_Activity1.pdf from the markdown + SVG figures
```

Both scripts resolve their paths from their own location, so they work from any working directory. They need `pillow` and `pymupdf`. `build_pdf.py` output is a local build artefact and is not committed.

## Building the submission PDF

```powershell
cd activity1/Linfeng
python build_submission_pdf.py       # writes the .tex and compiles it twice with xelatex
```

The script reads the three members' markdown files, lifts the front matter they repeat (style, business rules, status model) into one shared part, renumbers the cross references and runs `xelatex`. It needs `pillow`, `numpy` and a TeX Live installation with `xelatex`; the diagrams are trimmed of their white margins into `_build/` first, so `_build/` must exist next to the `.tex` when it is compiled by hand.

The graded artefact is `activity1/Linfeng/Activity1_Final_Submission.pdf`, and it is rebuilt from the markdown rather than edited by hand. `activity1/ricky/Activity1_draft_not-for-submission.pdf` is the earlier HTML-to-PDF assembly; it is kept for history only and must not be submitted. Team names, student IDs and e-mail addresses on the cover come from `group-info.txt` at the repository root.
