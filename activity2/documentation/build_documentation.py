#!/usr/bin/env python
"""Build Activity2_Documentation.pdf from the plan data and the meeting minutes.

The document carries the four items the task sheet lists for the documentation
part, and nothing else:

    1. the team meeting minutes, as they were exported
    2. the Gantt chart
    3. the Sprint 2 backlog with its burn-down chart
    4. the representative Git commit log

Both charts are drawn from activity2/plan/backlog.csv, so they are redrawn
whenever a row of that file changes.

Run:  python build_documentation.py
"""

import csv
import os
import shutil
import subprocess
import sys
from datetime import date, datetime

import matplotlib
import pymupdf

matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import Patch

HERE = os.path.dirname(os.path.abspath(__file__))
ACT2 = os.path.dirname(HERE)
REPO = os.path.dirname(ACT2)
BUILD = os.path.join(HERE, "_build")
BACKLOG = os.path.join(ACT2, "plan", "backlog.csv")
MINUTES = os.path.join(ACT2, "minutes")
OUTPUT = os.path.join(ACT2, "Activity2_Documentation.pdf")
COMMITS_DIR = os.path.join(ACT2, "evidence", "screenshots", "commits")
COMMIT_LOGS = [
    ("feat-buyer-portal-merged.png", "ZHANG Jingren"),
    ("main-commits-seller-portal.png", "TSUI Wai Kin"),
    ("main-commits-admin-and-docs.png", "LI Linfeng"),
]
JOB = "Activity2_Documentation"

SPRINT_START = date(2026, 10, 28)
SUBMIT = date(2026, 11, 26)

BLUE = "#003974"
GOLD = "#A68137"
GREY = "#8A8A8A"
LIGHT = "#D9D6D1"

GROUP_COLOUR = {"1": "#B4523F", "2": "#3F6B4E", "3": BLUE, "9": GOLD}
GROUP_LABEL = {
    "1": "Task 1 -- Buyer Portal",
    "2": "Task 2 -- Seller Portal",
    "3": "Task 3 -- Admin Portal",
    "9": "Outside the brief",
}

REMAINING = [
    ("remaining_W1_2026-10-28_to_11-01", "1 Nov"),
    ("remaining_W2_2026-11-02_to_11-08", "8 Nov"),
    ("remaining_W3_2026-11-09_to_11-15", "15 Nov"),
    ("remaining_SUBMIT", "26 Nov"),
]


# ------------------------------------------------------------------ plan data

def load_rows():
    with open(BACKLOG, newline="", encoding="utf-8") as handle:
        return [row for row in csv.DictReader(handle)]


def tasks(rows):
    """Backlog rows, that is, the rows that carry a task id of the brief's form."""
    return [row for row in rows if row["task_id"] and not row["task_id"].isupper()]


def hours(value):
    value = (value or "").strip()
    return int(float(value)) if value else None


def starts(row):
    return datetime.strptime(row["start_date"], "%Y-%m-%d").date()


def ends(row):
    return datetime.strptime(row["end_date"], "%Y-%m-%d").date()


def scheduled(rows):
    return [row for row in tasks(rows) if (row["start_date"] or "").strip()]


# ---------------------------------------------------------------- Gantt chart

def render_gantt(rows, path):
    bars = scheduled(rows)
    bar_height = [ends(row) for row in bars]
    order = sorted(range(len(bars)), key=lambda i: (bars[i]["start_date"], bars[i]["task_id"]))

    figure, axes = plt.subplots(figsize=(10.0, max(7.0, 0.30 * len(bars) + 1.8)))
    span = (SUBMIT - SPRINT_START).days + 1

    for position, index in enumerate(order):
        row = bars[index]
        offset = (starts(row) - SPRINT_START).days
        width = (bar_height[index] - starts(row)).days + 1
        group = row["task_id"].split(".")[0]
        axes.barh(position, width, left=offset, height=0.56,
                  color=GROUP_COLOUR.get(group, GREY), zorder=3)

    axes.set_yticks(range(len(order)))
    axes.set_yticklabels([f'{bars[i]["task_id"]}  {bars[i]["task"]}' for i in order], fontsize=8)
    axes.invert_yaxis()
    axes.set_xlim(0, span)
    axes.set_ylim(len(order) - 0.4, -0.9)

    ticks, labels = [], []
    day = SPRINT_START
    while day <= SUBMIT:
        ticks.append((day - SPRINT_START).days)
        labels.append(day.strftime("%d %b"))
        day = date.fromordinal(day.toordinal() + 7)
    axes.set_xticks(ticks)
    axes.set_xticklabels(labels, fontsize=8)
    axes.tick_params(axis="x", length=0, pad=6)

    for tick in ticks:
        axes.axvline(tick, color=LIGHT, linewidth=0.8, zorder=1)
    axes.axvline(span - 1, color=GOLD, linewidth=1.2, zorder=2)

    for side in ("top", "right"):
        axes.spines[side].set_visible(False)
    for side in ("left", "bottom"):
        axes.spines[side].set_color(LIGHT)
    axes.tick_params(axis="y", length=0)
    axes.set_xlabel("Sprint 2: 28 October to 26 November 2026", fontsize=8.5, color=GREY)

    groups = {row["task_id"].split(".")[0] for row in bars}
    axes.legend(handles=[Patch(color=GROUP_COLOUR.get(g, GREY), label=GROUP_LABEL.get(g, g))
                         for g in sorted(groups)],
                loc="upper center", bbox_to_anchor=(0.5, -0.14), frameon=False,
                fontsize=8.5, ncol=len(groups))

    figure.tight_layout()
    figure.savefig(path, format="pdf")
    plt.close(figure)


# ------------------------------------------------------------ burn-down chart

def render_burndown(rows, path):
    totals, estimated = [], []
    for column, _ in REMAINING:
        total = 0
        for row in tasks(rows):
            value = hours(row[column])
            if value is not None:
                total += value
        totals.append(total)
    for row in tasks(rows):
        if hours(row["estimate_hours"]) is not None:
            estimated.append(row["task_id"])

    start_total = sum(hours(row["estimate_hours"]) or 0 for row in tasks(rows))
    points = ["28 Oct"] + [label for _, label in REMAINING]
    actual = [start_total] + totals
    ideal = [start_total] + [start_total * (1 - (i + 1) / len(REMAINING)) for i in range(len(REMAINING))]

    figure, axes = plt.subplots(figsize=(6.4, 3.4))
    axes.plot(range(len(points)), actual, marker="o", markersize=4.5, color=BLUE, zorder=3,
              label="Remaining hours")
    axes.plot(range(len(points)), ideal, linestyle="--", linewidth=1.1, color=GREY, zorder=2,
              label="Ideal")
    axes.set_xticks(range(len(points)))
    axes.set_xticklabels(points, fontsize=8.5)
    axes.set_ylabel("Hours remaining", fontsize=8.5, color=GREY)
    axes.set_ylim(0, start_total * 1.12)
    axes.grid(axis="y", color=LIGHT, linewidth=0.8, zorder=1)
    axes.set_axisbelow(True)
    for side in ("top", "right"):
        axes.spines[side].set_visible(False)
    for side in ("left", "bottom"):
        axes.spines[side].set_color(LIGHT)
    axes.tick_params(labelsize=8.5, length=0)
    axes.legend(frameon=False, fontsize=8.5, loc="upper right")

    if len(estimated) < len(tasks(rows)):
        axes.annotate(
            f"{len(estimated)} of {len(tasks(rows))} rows carry an estimate; "
            "the rest are those of the seller portal",
            xy=(0, -0.30), xycoords="axes fraction", fontsize=7.2, color=GREY)

    figure.tight_layout()
    figure.savefig(path, format="pdf")
    plt.close(figure)


# ------------------------------------------------------------------ LaTeX side

ESCAPE = {"&": r"\&", "%": r"\%", "$": r"\$", "#": r"\#", "_": r"\_",
          "{": r"\{", "}": r"\}", "~": r"\textasciitilde{}"}


def tex(text):
    return "".join(ESCAPE.get(ch, ch) for ch in text)


def backlog_table(rows):
    lines = []
    for row in tasks(rows):
        estimate = hours(row["estimate_hours"])
        lines.append(
            "{} & {} & {} & {} & {}\\\\".format(
                tex(row["task_id"]),
                tex(row["task"]) if row["task"] else r"\textcolor{lightrule}{\dotfill}",
                tex(row["owner"]) if row["owner"] else "",
                estimate if estimate is not None else "",
                tex(row["status"]) if row["status"] else "",
            )
        )
    return "\n".join(lines)


def minutes_pages():
    """Render every minutes PDF to an image, so that the pages flow with the text.

    Including the PDFs as pages would force each of them onto a page of its own and
    leave the section heading stranded on the page before it.
    """
    found = []
    for folder in sorted(os.listdir(MINUTES)):
        directory = os.path.join(MINUTES, folder)
        if not os.path.isdir(directory):
            continue
        for name in sorted(os.listdir(directory)):
            if not name.endswith(".pdf"):
                continue
            document = pymupdf.open(os.path.join(directory, name))
            for number, page in enumerate(document, start=1):
                image = os.path.join(BUILD, "minutes-%s-%d.png" % (folder, number))
                page.get_pixmap(dpi=200).save(image)
                found.append(image)
            document.close()
    return found


PREAMBLE = r"""\documentclass[10pt,a4paper]{article}

\usepackage[a4paper,left=2.2cm,right=2.2cm,top=1.9cm,bottom=1.7cm,headheight=17pt,headsep=8pt,footskip=0.8cm]{geometry}
\usepackage{fontspec}
\setmainfont{TeX Gyre Pagella}
\setsansfont{TeX Gyre Heros}
\setmonofont{Latin Modern Mono}[Scale=0.88]
\usepackage{xcolor}
\definecolor{hkblue}{HTML}{003974}
\definecolor{hkgold}{HTML}{A68137}
\definecolor{hkdeepgold}{HTML}{7A5C22}
\definecolor{graytxt}{HTML}{565656}
\definecolor{lightrule}{HTML}{D9D6D1}
\usepackage{array}
\usepackage{tabularx}
\usepackage{xltabular}
\usepackage{booktabs}
\usepackage{titlesec}
\usepackage{fancyhdr}
\usepackage{graphicx}
\usepackage[hidelinks]{hyperref}
\hypersetup{colorlinks=true,linkcolor=hkblue,urlcolor=hkblue,
  pdftitle={COMP 3111 Group 49 - Activity 2 Documentation},
  pdfauthor={LI Linfeng, ZHANG Jingren, TSUI Wai Kin},
  pdfsubject={COMP 3111 Activity 2}}

\setlength{\parindent}{0pt}
\setlength{\parskip}{2pt}
\renewcommand{\arraystretch}{1.14}
\setlength{\tabcolsep}{5pt}

\titleformat{\section}
  {\normalfont\sffamily\large\bfseries\color{hkblue}}{\thesection.}{0.5em}{}
  [{\vspace{-0.42em}\color{hkgold}\rule{\textwidth}{0.7pt}}]
\titlespacing*{\section}{0pt}{10pt}{6.5pt}

\pagestyle{fancy}
\fancyhf{}
\renewcommand{\headrulewidth}{0.4pt}
\renewcommand{\headrule}{\hbox to\headwidth{\color{lightrule}\leaders\hrule height \headrulewidth\hfill}}
\fancyhead[L]{\sffamily\footnotesize\color{graytxt}Group 49}
\fancyhead[R]{\sffamily\footnotesize\color{graytxt}\thepage}

\newcommand{\thead}[1]{{\sffamily\bfseries\footnotesize\color{hkblue}#1}}
\newcommand{\pending}[1]{{\footnotesize\color{graytxt}#1}}

\begin{document}

\begin{flushleft}
{\sffamily\footnotesize\color{graytxt}Group 49\quad\textperiodcentered\quad HKUST Marketplace}\par
\vspace{7pt}
{\sffamily\normalsize COMP 3111: Introduction to Software Engineering\par}
\vspace{1pt}
{\sffamily\Large\bfseries\color{hkblue} Activity 2 Documentation\par}
\vspace{1pt}
{\sffamily\large\color{hkdeepgold} HKUST Marketplace\par}
\vspace{4pt}
{\color{hkgold}\rule{\textwidth}{1pt}}
\end{flushleft}

\vspace{2pt}
"""

TITLE_SECTIONS = r"""
\section{Team meeting minutes}

"""

GANTT_SECTION = r"""
\newpage

\section{Gantt chart}

\begin{center}
\includegraphics[width=\textwidth]{gantt.pdf}
\end{center}

\pending{One bar per backlog row that carries a start and an end date. Rows added later are drawn
into the same figure by \texttt{documentation/build\_documentation.py}.}
"""


def main():
    rows = load_rows()
    os.makedirs(BUILD, exist_ok=True)

    gantt = os.path.join(BUILD, "gantt.pdf")
    burndown = os.path.join(BUILD, "burndown.pdf")
    render_gantt(rows, gantt)
    render_burndown(rows, burndown)
    for name, _ in COMMIT_LOGS:
        shutil.copyfile(os.path.join(COMMITS_DIR, name), os.path.join(BUILD, name))

    pages = minutes_pages()

    body = [PREAMBLE, TITLE_SECTIONS]
    for page in pages:
        body.append("\\begin{center}\n\\includegraphics[width=0.84\\textwidth]{%s}\n\\end{center}\n\n"
                    % os.path.basename(page))
    body.append(GANTT_SECTION)
    body.append(r"""
\newpage

\section{Sprint 2 backlog with burn-down chart}

\begin{center}
\includegraphics[width=0.70\textwidth]{burndown.pdf}
\end{center}

\vspace{2pt}

\noindent
{\renewcommand{\arraystretch}{1.04}
\begin{xltabular}{\textwidth}{@{}>{\raggedright\arraybackslash}p{1.3cm} X >{\raggedleft\arraybackslash}p{2.1cm} >{\raggedleft\arraybackslash}p{1.6cm} >{\raggedleft\arraybackslash}p{1.5cm}@{}}
\toprule
\thead{ID} & \thead{Task} & \thead{Owner} & \thead{Estimate} & \thead{Status}\\
\midrule
\endhead
""")
    body.append(backlog_table(rows))
    body.append(r"""
\bottomrule
\end{xltabular}}

""")
    body.append(r"""
\newpage

\section{Representative Git commit log}

""")
    for name, caption in COMMIT_LOGS:
        body.append(r"""\begin{center}
\includegraphics[width=\textwidth]{%s}\par
\vspace{4pt}
{\sffamily\small %s}
\end{center}

""" % (name, caption))
    body.append("\n\\end{document}\n")

    source = os.path.join(BUILD, JOB + ".tex")
    with open(source, "w", encoding="utf-8") as handle:
        handle.write("".join(body))

    for _ in range(2):
        result = subprocess.run(["xelatex", "-interaction=nonstopmode", "-halt-on-error", JOB + ".tex"],
                                cwd=BUILD, capture_output=True, text=True)
        if result.returncode != 0:
            sys.stderr.write(result.stdout[-3000:])
            sys.exit("xelatex failed")

    shutil.copyfile(os.path.join(BUILD, JOB + ".pdf"), OUTPUT)
    print("wrote", OUTPUT)


if __name__ == "__main__":
    main()
