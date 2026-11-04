#!/usr/bin/env python
"""Build Activity1_Final_Submission.tex/.pdf from the three members' markdown parts.

The three parts stay verbatim; only the front matter that every part repeated
(style notes, business rules, status model) is lifted into one shared Part II,
and the cross references are renumbered accordingly:

    old buyer Section 1 (style)          -> Section 3
    old buyer Section 2 (business rules) -> Section 4
    old buyer Section 3 (status model)   -> Section 5
    old buyer Section 6 (class diagram)  -> Section 2
    Task 1 / Task 2 / Task 3 specs       -> Sections 6 / 7 / 8

Run:  python build_submission_pdf.py          (writes the .tex and compiles it)
"""
import math
import os
import re
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ACT1 = os.path.dirname(HERE)
REPO = os.path.dirname(ACT1)
BUILD = os.path.join(HERE, "_build")

FIG_SRC = {
    "use-case-diagram.png": HERE,
    "class-diagram.png": os.path.join(ACT1, "Jingren"),
}

SRC = {
    "buyer": os.path.join(ACT1, "Jingren", "buyer-use-case-specifications.md"),
    "seller": os.path.join(ACT1, "ricky", "seller-use-case-specifications.md"),
    "admin": os.path.join(ACT1, "Linfeng", "admin-use-case-specifications.md"),
}
GROUP_INFO = os.path.join(REPO, "group-info.txt")
TEX = os.path.join(HERE, "Activity1_Final_Submission.tex")
JOB = "Activity1_Final_Submission"

TEXTWIDTH = 16.4  # cm, A4 minus the 2.3 cm margins

# ---------------------------------------------------------------- inline text

UNICODE = {
    "\u2014": r"\textemdash{}",
    "\u2013": r"\textendash{}",
    "\u2026": r"\textellipsis{}",
    "\u2192": r"\ensuremath{\rightarrow}",
    "\u00a0": "~",
}
ESCAPE = {
    "\\": r"\textbackslash{}",
    "{": r"\{",
    "}": r"\}",
    "$": r"\$",
    "&": r"\&",
    "#": r"\#",
    "%": r"\%",
    "_": r"\_",
    "~": r"\textasciitilde{}",
    "^": r"\textasciicircum{}",
}
EXT = re.compile(r"\{([A-Z][^{}\n]{0,70})\}")


def esc(text):
    return "".join(ESCAPE.get(ch, ch) for ch in text)


def esc_code(text):
    """Monospace run; angle brackets kept as two glyphs instead of a ligature."""
    text = (
        esc_unicode(text)
        .replace("<<", r"\textless\textless{}")
        .replace(">>", r"\textgreater\textgreater{}")
    )
    # "Admin -----> ( Use Case )": a dashed arrow that reads better as a real arrow.
    return re.sub(r"-{2,}>", r"$\\longrightarrow$", text)


def esc_unicode(text):
    """Escape LaTeX specials first, then turn the four non-ASCII glyphs into commands."""
    text = esc(text)
    for k, v in UNICODE.items():
        text = text.replace(k, v)
    return text


def plain(text):
    """Plain run: markdown escapes, extension points in braces, LaTeX specials."""
    text = text.replace("\\*", "*")
    out, pos = [], 0
    for m in EXT.finditer(text):
        out.append(esc_unicode(text[pos:m.start()]))
        out.append(r"\extinline{" + esc_unicode(m.group(1)) + "}")
        pos = m.end()
    out.append(esc_unicode(text[pos:]))
    return "".join(out)


TOKEN = re.compile(r"`([^`]+)`|\*\*(.+?)\*\*")


def inline(text):
    out, pos = [], 0
    for m in TOKEN.finditer(text):
        out.append(plain(text[pos:m.start()]))
        if m.group(1) is not None:
            out.append(r"\texttt{" + esc_code(m.group(1)) + "}")
        else:
            out.append(r"\textbf{" + inline(m.group(2)) + "}")
        pos = m.end()
    out.append(plain(text[pos:]))
    return "".join(out)


# ------------------------------------------------------------- table drawing

def render_table(rows):
    cells = []
    for row in rows:
        if re.match(r"^\|[\s\-:|]+\|?$", row):
            continue
        cells.append([c.strip() for c in row.strip().strip("|").split("|")])
    if not cells:
        return ""
    ncol = max(len(r) for r in cells)
    cells = [r + [""] * (ncol - len(r)) for r in cells]

    maxlen, longest = [], []
    for j in range(ncol):
        widest = 0
        token = 0
        for r in cells:
            txt = re.sub(r"[`*]", "", r[j])
            widest = max(widest, len(txt))
            for word in re.split(r"[\s\-/]+", txt):
                token = max(token, len(word))
        maxlen.append(widest)
        longest.append(token)

    size = r"\footnotesize" if ncol >= 6 else r"\small"
    avail = TEXTWIDTH - (ncol - 1) * 0.2812  # two 4pt column gaps per join
    char = 0.155 if ncol >= 6 else 0.175  # rough cm per character at that size
    mins = [max(1.5, t * char + 0.12) for t in longest]
    if sum(mins) > avail:  # very wide table: give up on the minima
        mins = [m * avail / sum(mins) for m in mins]

    weights = [max(6.0, min(x, 70)) ** 0.85 for x in maxlen]
    total = sum(weights)
    widths = [max(m, avail * w / total) for w, m in zip(weights, mins)]
    for _ in range(60):  # pull the total back to avail without breaking a minimum
        diff = avail - sum(widths)
        if abs(diff) < 0.01:
            break
        free = [i for i in range(ncol) if diff > 0 or widths[i] > mins[i] + 1e-6]
        if not free:
            break
        share = diff / len(free)
        for i in free:
            widths[i] = max(mins[i] if diff < 0 else 0.0, widths[i] + share)
    widths = [math.floor(w * 100) / 100 for w in widths]  # never round upwards
    spec = "@{}" + "".join(
        r">{\raggedright\arraybackslash}p{%.2fcm}" % w for w in widths
    ) + "@{}"

    def row_latex(row, bold=False):
        out = []
        for cell in row:
            body = inline(cell)
            if bold and body:
                body = r"\textbf{" + body + "}"
            out.append(body)
        return " & ".join(out) + r" \\"

    head = row_latex(cells[0], bold=True)
    body = "\n".join(row_latex(r) for r in cells[1:])

    # Every table in the document fits on one page, so a plain tabular is used:
    # it is never split, and no page-break machinery can put the next heading
    # between a table's header and its body.
    return "\n".join(
        [
            r"\par\addvspace{3pt}\nopagebreak",
            r"{" + size,
            r"\begin{tabular}{" + spec + "}",
            r"\toprule",
            head,
            r"\midrule",
            body,
            r"\bottomrule",
            r"\end{tabular}",
            r"}\par\addvspace{4pt}",
        ]
    )


# ------------------------------------------------------------ markdown blocks

FIELD_LABELS = {
    "use case",
    "brief description",
    "use-case diagram",
    "use case diagram",
    "actor",
    "preconditions",
    "postconditions",
    "basic flow",
    "alternative flows",
}
STEP = re.compile(r"^(\d+(?:\.\d+)*\.)\s+(.*)$")
ALTF = re.compile(r"^(A\d+[.:])\s*(.*)$")


def is_special(line):
    s = line.strip()
    if not s:
        return True
    if s[0] == "#" or s[0] == "|":
        return True
    if s.startswith("- ") or s.startswith("**") or s.startswith("[["):
        return True
    if s.startswith("{") and s.endswith("}"):
        return True
    return bool(STEP.match(s))


def render_md(lines):
    out = []
    i, n = 0, len(lines)
    depth = 0

    def close_flow():
        nonlocal depth
        while depth > 0:
            out.append(r"\end{flowlist}")
            depth -= 1

    while i < n:
        s = lines[i].strip()
        if not s:
            i += 1
            continue

        if s.startswith("#"):
            close_flow()
            level = len(s) - len(s.lstrip("#"))
            title = s.lstrip("#").strip()
            title = re.sub(r"^\d+(?:\.\d+)*\.?\s+", "", title)
            need = r"\needspace{9\baselineskip}" if level <= 2 else r"\needspace{9\baselineskip}"
            cmd = "section" if level <= 2 else "subsection"
            out.append(need + "\n" + "\\" + cmd + "{" + inline(title) + "}")
            i += 1
            continue

        if s.startswith("|"):
            close_flow()
            rows = []
            while i < n and lines[i].strip().startswith("|"):
                rows.append(lines[i].strip())
                i += 1
            out.append(render_table(rows))
            continue

        m = STEP.match(s)
        if m:
            want = len([p for p in m.group(1).rstrip(".").split(".") if p])
            while depth > want:
                out.append(r"\end{flowlist}")
                depth -= 1
            while depth < want:
                out.append(r"\begin{flowlist}")
                depth += 1
            out.append(
                r"\item[{\small\textsf{%s}}] %s" % (m.group(1), inline(m.group(2)))
            )
            i += 1
            continue

        if s.startswith("{") and s.endswith("}"):
            out.append(r"\extpoint{%s}" % esc_unicode(s[1:-1]))
            i += 1
            continue

        if s.startswith("- "):
            if depth > 0:
                out.append(r"\begin{itemize}[nosep,leftmargin=1.15em,topsep=1pt]")
            else:
                out.append(
                    r"\begin{itemize}[leftmargin=1.35em,topsep=2pt,itemsep=1.5pt,parsep=0pt]"
                )
            while i < n and lines[i].strip().startswith("- "):
                out.append(r"\item %s" % inline(lines[i].strip()[2:]))
                i += 1
            out.append(r"\end{itemize}")
            continue

        close_flow()
        chunk = [s]
        i += 1
        while i < n and lines[i].strip() and not is_special(lines[i]):
            chunk.append(lines[i].strip())
            i += 1
        text = " ".join(chunk)

        fm = re.match(r"^\*\*(.+?)\*\*(.*)$", text)
        if fm:
            label = fm.group(1).rstrip(":").strip()
            rest = fm.group(2).strip()
            if label.lower() in FIELD_LABELS:
                out.append(r"\ucfield{%s}" % inline(label))
                if rest:
                    out.append(inline(rest))
                continue
            am = ALTF.match(label)
            if am and rest.startswith("("):
                kind = rest.strip("() ")
                out.append(r"\altflow{%s}{%s}" % (inline(label), esc(kind)))
                continue
        out.append(inline(text) + r"\par")

    close_flow()
    return "\n".join(out)


# --------------------------------------------------------------- source parts

def read(path):
    with open(path, encoding="utf-8") as fh:
        return fh.read().splitlines()


BUYER = read(SRC["buyer"])
SELLER = read(SRC["seller"])
ADMIN = read(SRC["admin"])


def body(lines, prefix, stops=("## ",)):
    start = None
    for i, line in enumerate(lines):
        if line.startswith(prefix):
            start = i + 1
            break
    if start is None:
        raise SystemExit("heading not found: " + prefix)
    for j in range(start, len(lines)):
        if any(lines[j].startswith(stop) for stop in stops):
            return lines[start:j]
    return lines[start:]


def paragraphs(lines):
    out, cur = [], []
    for line in lines:
        if line.strip():
            cur.append(line)
        elif cur:
            out.append(cur)
            cur = []
    if cur:
        out.append(cur)
    return out


# ---------------------------------------------------------- reference rewrite

REF_RULES = [
    (r"Section 3\.(\d) of the buyer part", r"Section 5.\1"),
    (r"Section 3\.1\b", r"Section 5.1"),
    (r"Section 3\.2\b", r"Section 5.2"),
    (r"Section 3\.3\b", r"Section 5.3"),
    (r"Section 3\b", r"Section 5"),
    (r"Section 6\b of this file", r"Section 2"),
    (r"Section 6\b", r"Section 2"),
    (r"\bWai Kin's part\b", r"Section 7"),
    (r"\bJingren's part\b", r"Section 6"),
    (r"\bLinfeng's part\b", r"Section 8"),
    (r"written by Wai Kin as", r"written in Section 7 as"),
    (r"written by Jingren as", r"written in Section 6 as"),
    (r"`\.\./CONVENTIONS\.md` R3", r"Section 3.2"),
    (r"`\.\./CONVENTIONS\.md` R1", r"Section 3.3"),
    (r"Figure 1\b", "Figure ZZFIGCLASSZZ"),
]

FIG_SENTINEL = "ZZFIGCLASSZZ"


def rewrite(lines):
    out = []
    for line in lines:
        for pat, rep in REF_RULES:
            line = re.sub(pat, rep, line)
        out.append(line)
    return out


def part_body(lines):
    return render_md(rewrite(lines)).replace(FIG_SENTINEL, r"\ref{fig:class}")


def cropped(name, pad=14):
    """Copy of a diagram with its white margins trimmed (the source file is untouched)."""
    os.makedirs(BUILD, exist_ok=True)
    out = os.path.join(BUILD, os.path.splitext(name)[0] + "-crop.png")
    if os.path.exists(out) and os.path.getmtime(out) > os.path.getmtime(os.path.join(FIG_SRC[name], name)):
        return "_build/" + os.path.basename(out)
    from PIL import Image
    import numpy as np

    im = Image.open(os.path.join(FIG_SRC[name], name)).convert("RGB")
    arr = np.asarray(im)
    mask = (arr < 246).any(axis=2)
    ys, xs = np.where(mask)
    box = (
        max(0, int(xs.min()) - pad),
        max(0, int(ys.min()) - pad),
        min(arr.shape[1], int(xs.max()) + pad + 1),
        min(arr.shape[0], int(ys.max()) + pad + 1),
    )
    im.crop(box).save(out)
    print("cropped %s %s -> %s" % (name, im.size, box))
    return "_build/" + os.path.basename(out)


# ------------------------------------------------------------------ preamble

PREAMBLE = r"""\documentclass[11pt,a4paper]{article}
\usepackage[a4paper,left=2.3cm,right=2.3cm,top=2.7cm,bottom=2.4cm,headheight=22pt,headsep=11pt,footskip=1.1cm]{geometry}
\usepackage{fontspec}
\setmainfont{TeX Gyre Pagella}
\setsansfont{TeX Gyre Heros}
\setmonofont{Latin Modern Mono}[Scale=0.92]
\usepackage{xcolor}
\definecolor{hkblue}{HTML}{003974}
\definecolor{hkgold}{HTML}{A68137}
\definecolor{hkdeepgold}{HTML}{7A5C22}
\definecolor{graytxt}{HTML}{565656}
\definecolor{lightrule}{HTML}{D9D6D1}
\usepackage{graphicx}
\graphicspath{{./}{../Jingren/}}
\usepackage{booktabs}
\usepackage{longtable}
\usepackage{array}
\usepackage{tabularx}
\usepackage{enumitem}
\usepackage{needspace}
\usepackage{float}
\usepackage{fancyhdr}
\usepackage[font=small,labelfont={sf,bf,color=hkblue},textfont=small,justification=raggedright]{caption}
\usepackage{titlesec}
\usepackage{titletoc}
\usepackage[hidelinks]{hyperref}
\hypersetup{colorlinks=true,linkcolor=hkblue,citecolor=hkblue,urlcolor=hkblue,
  pdftitle={HKUST Marketplace - Activity 1 Requirements Analysis},
  pdfauthor={LI Linfeng, ZHANG Jingren, TSUI Wai Kin},
  pdfsubject={COMP 3111 Activity 1},pdfkeywords={HKUST Marketplace, use cases, class diagram}}

\setlength{\parindent}{0pt}
\setlength{\parskip}{4.5pt plus 1pt minus 0.5pt}
\tolerance=1400
\emergencystretch=2.5em
\widowpenalty=1000
\clubpenalty=1000
\renewcommand{\arraystretch}{1.14}
\setlength{\tabcolsep}{4pt}
\setlength{\LTleft}{0pt}
\setlength{\LTright}{0pt}
\setlength{\LTpre}{0pt}
\setlength{\LTpost}{0pt}

\titleformat{\part}[display]
  {\normalfont\sffamily}
  {\color{hkgold}\large\bfseries\MakeUppercase{Part \thepart}}
  {10pt}
  {\color{hkblue}\Huge\bfseries}
\titlespacing*{\part}{0pt}{10pt}{30pt}

\titleformat{\section}
  {\normalfont\sffamily\Large\bfseries\color{hkblue}}{\thesection}{0.55em}{}
  [{\vspace{-0.55em}\color{hkgold}\rule{\textwidth}{0.9pt}}]
\titlespacing*{\section}{0pt}{16pt}{11pt}

\titleformat{\subsection}
  {\normalfont\sffamily\large\bfseries\color{hkblue}}{\thesubsection}{0.5em}{}
\titlespacing*{\subsection}{0pt}{15pt}{6pt}

\titlecontents{part}[0pt]
  {\addvspace{6pt}\sffamily\bfseries\color{hkblue}\large}
  {\thecontentslabel\quad}{}{\hfill\contentspage}
\titlecontents{section}[0pt]
  {\addvspace{3pt}\sffamily\bfseries\color{hkblue}}
  {\thecontentslabel\quad}{}{\titlerule*[0.7em]{.}\contentspage}
\titlecontents{subsection}[1.55em]
  {\addvspace{0pt}\sffamily\footnotesize}
  {\thecontentslabel\quad}{}{\titlerule*[0.7em]{.}\contentspage}

\pagestyle{fancy}
\fancyhf{}
\renewcommand{\headrulewidth}{0.4pt}
\renewcommand{\headrule}{\hbox to\headwidth{\color{lightrule}\leaders\hrule height \headrulewidth\hfill}}
\fancyhead[L]{\sffamily\footnotesize\color{graytxt}COMP 3111 \textperiodcentered{} Group 49 \textperiodcentered{} HKUST Marketplace}
\fancyhead[R]{\sffamily\footnotesize\color{graytxt}Activity 1 \textemdash{} Requirements Analysis}
\fancyfoot[C]{\sffamily\footnotesize\color{graytxt}\thepage}

\newcommand{\ucfield}[1]{\par\addvspace{8pt}\needspace{2\baselineskip}\noindent
  {\sffamily\bfseries\small\color{hkdeepgold}\MakeUppercase{#1}}\par\addvspace{0.5pt}}
\newcommand{\extpoint}[1]{\par\addvspace{1pt}\noindent\hspace*{1.4em}%
  {\small\sffamily\color{hkdeepgold}\textbraceleft\,#1\,\textbraceright}\par\addvspace{-1pt}}
\newcommand{\extinline}[1]{{\small\sffamily\color{hkdeepgold}\textbraceleft\,#1\,\textbraceright}}
\newcommand{\altflow}[2]{\par\addvspace{10pt}\needspace{3\baselineskip}\noindent
  {\sffamily\bfseries\color{hkblue}#1}\enspace{\sffamily\small\itshape\color{graytxt}(#2)}\par\addvspace{1pt}}
\newcommand{\attrib}[1]{\par\addvspace{2pt}\noindent{\sffamily\small\itshape\color{graytxt}#1}\par\addvspace{6pt}}

\newlist{flowlist}{itemize}{4}
\setlist[flowlist,1]{label={},leftmargin=1.8em,labelwidth=1.6em,labelsep=0.4em,align=left,
  topsep=3pt,itemsep=2.5pt,parsep=0pt,partopsep=0pt}
\setlist[flowlist,2]{leftmargin=2.1em,labelwidth=2.1em,itemsep=2pt}
\setlist[flowlist,3]{leftmargin=2.5em,labelwidth=2.5em,itemsep=1.5pt}
\setlist[flowlist,4]{leftmargin=2.5em,labelwidth=2.5em,itemsep=1.5pt}

\begin{document}
"""


# --------------------------------------------------------------------- cover

def team_rows():
    rows = []
    roles = {
        "lliel": ("LI Linfeng", "Admin use case specifications (Task 3); team use-case diagram; submission PDF"),
        "jzhanghg": ("ZHANG Jingren", "Buyer use case specifications (Task 1); domain class diagram"),
        "wktsuiaf": ("TSUI Wai Kin", "Seller use case specifications (Task 2); review of both diagrams"),
    }
    with open(GROUP_INFO, encoding="utf-8") as fh:
        for line in fh:
            line = line.strip()
            if not line:
                continue
            fields = [f.strip() for f in line.split(",")]
            email = fields[-1]
            sid = fields[-2]
            if sid in ("-", "", "TBD"):
                sid = "TBD"
            key = email.split("@")[0].lower()
            name, work = roles.get(key, (fields[0], ""))
            rows.append((name, sid, email, work))
    return rows


def cover():
    rows = "\n".join(
        "%s & %s & \\texttt{\\small %s} & %s \\\\" % (n, sid, esc(e), esc(w))
        for n, sid, e, w in team_rows()
    )
    return r"""
\thispagestyle{empty}
\noindent\colorbox{hkblue}{\parbox{\dimexpr\linewidth-2\fboxsep\relax}{%
  \color{white}\sffamily\small COMP~3111\quad Software Engineering\hfill Group 49\quad\textperiodcentered\quad Fall 2026}}

\vspace{3.4cm}

{\sffamily\Huge\bfseries\color{hkblue} HKUST Marketplace\par}

\vspace{12pt}
{\sffamily\LARGE\color{black!82} Activity 1 \textemdash{} Requirements Analysis\par}

\vspace{7pt}
{\sffamily\large\bfseries\color{hkgold} Group 49\par}

\vspace{16pt}
{\color{hkgold}\rule{\textwidth}{1.4pt}}\par
\vspace{7pt}
{\sffamily\normalsize\color{graytxt}
  Use-case diagram\quad\textperiodcentered\quad Domain class diagram\quad\textperiodcentered\quad
  Use case specifications for the three tasks\par}

\vspace{2.4cm}

{\sffamily\bfseries\color{hkblue} Team\par}
\vspace{4pt}
\small
\begin{tabularx}{\textwidth}{@{}>{\raggedright\arraybackslash}p{3.2cm} p{1.9cm} p{4.1cm} >{\raggedright\arraybackslash}X@{}}
\toprule
\textbf{Member} & \textbf{Student ID} & \textbf{ITSC email} & \textbf{Work allocated} \\
\midrule
""" + rows + r"""
\bottomrule
\end{tabularx}

\vspace{14pt}

{\sffamily\bfseries\color{hkblue} Deliverables and ownership\par}
\vspace{4pt}
\small
\begin{tabularx}{\textwidth}{@{}>{\raggedright\arraybackslash}X l >{\raggedright\arraybackslash}p{3.6cm}@{}}
\toprule
\textbf{Deliverable} & \textbf{Scoring} & \textbf{Owner} \\
\midrule
Use-case diagram (Figure~\ref{fig:usecase}) & Team & LI Linfeng \\
Domain class diagram (Figure~\ref{fig:class}) & Team & ZHANG Jingren \\
Review of both diagrams (Figures~\ref{fig:usecase} and~\ref{fig:class}) & Team & TSUI Wai Kin \\
Use case specifications, Task 1 --- Buyer (Section~\ref{sec:t1}) & Individual & ZHANG Jingren \\
Use case specifications, Task 2 --- Seller (Section~\ref{sec:t2}) & Individual & TSUI Wai Kin \\
Use case specifications, Task 3 --- Admin (Section~\ref{sec:t3}) & Individual & LI Linfeng \\
This submission PDF, assembly and typesetting & --- & LI Linfeng \\
\bottomrule
\end{tabularx}

\vfill
{\sffamily\small\color{graytxt}
  Specification style: ASU Style~1, no subflows\hfill 4 November 2026\par}
\clearpage

\pagenumbering{roman}
\tableofcontents
\clearpage
\pagenumbering{arabic}
"""


# ------------------------------------------------------------------ sections

def usecase_table():
    rows = [
        ("UC-B01", "Register", "Buyer", "1.1", "6.1, REGISTER"),
        ("UC-B02", "Log In", "Buyer", "1.2", "6.1, SIGN IN"),
        ("UC-B03", "Browse Listings", "Buyer", "1.3", "6.6, steps 1--4"),
        ("UC-B04", "View Listing Details", "Buyer", "1.4", "6.6, listing detail"),
        ("UC-B05", "Send Offer or Claim", "Buyer", "1.5", "6.6, step 5"),
        ("UC-B06", "Track My Deals", "Buyer", "1.6", "6.5, MY DEALS"),
        ("UC-B07", "Manage Profile", "Buyer", "1.7", "6.1, EDIT PROFILE"),
        ("UC-B08", "View Notifications", "Buyer", "1.8", "6.2"),
        ("UC-B09", "View Deal History", "Buyer", "1.9", "6.5, HISTORY"),
        ("UC-B10", "Rate Seller", "Buyer", "1.10", "6.4"),
        ("UC-S01", "Register", "Seller", "2.1", "7.1, REGISTER"),
        ("UC-S02", "Log In", "Seller", "2.2", "7.1, SIGN IN"),
        ("UC-S03", "Create Listing", "Seller", "2.3", "7.6, CREATE"),
        ("UC-S04", "Manage My Listings", "Seller", "2.4", "7.6, MAINTAIN"),
        ("UC-S05", "Handle Offers and Requests", "Seller", "2.5", "7.6, OFFERS"),
        ("UC-S06", "Manage Profile", "Seller", "2.6", "7.1, EDIT PROFILE"),
        ("UC-S07", "View Notifications", "Seller", "2.7", "7.2"),
        ("UC-S08", "View Statistics", "Seller", "2.8", "7.6, VIEW STATS"),
        ("UC-S09", "Handle Reviews", "Seller", "2.9", "7.4"),
        ("UC-A01", "Log In", "Admin", "3.1", "8.1, SIGN IN"),
        ("UC-A02", "Review a Listing", "Admin", "3.2", "8.3, REVIEW"),
        ("UC-A03", "Manage Users", "Admin", "3.3", "8.4"),
        ("UC-A04", "Manage Own Profile", "Admin", "3.4", "8.1, EDIT PROFILE"),
        ("UC-A05", "View All Deals", "Admin", "3.5", "8.5, DEALS"),
        ("UC-A06", "View Notifications", "Admin", "3.6", "8.2"),
        ("UC-A07", "Manage All Listings", "Admin", "3.7", "8.3, BROWSE ALL"),
        ("UC-A08", "View Seller Ratings", "Admin", "3.8", "8.5, RATINGS"),
        ("UC-X01", "Chat", "Buyer, Seller", "Brief", "6.3, 7.3"),
    ]
    body = "\n".join(
        "\\texttt{%s} & %s & %s & %s & %s \\\\" % r for r in rows
    )
    return r"""\begin{tabular}{@{}p{1.35cm}>{\raggedright\arraybackslash}p{3.3cm}%
>{\raggedright\arraybackslash}p{2.35cm}p{1.35cm}%
>{\raggedright\arraybackslash\hyphenpenalty=10000\exhyphenpenalty=10000}p{6.2cm}@{}}
\toprule
\textbf{ID} & \textbf{Use case} & \textbf{Actor} & \textbf{Task} & \textbf{Where it is specified} \\
\midrule
""" + body + r"""
\bottomrule
\end{tabular}"""


def part_one():
    class_raw = body(BUYER, "## 6. Domain class diagram")
    marker = next(i for i, l in enumerate(class_raw) if l.startswith("[[FIGURE:"))
    intro = [l for l in class_raw[:marker] if not l.startswith("**Figure 1.**")]
    rest = class_raw[marker + 1:]

    fig_uc = r"""
\clearpage
\begin{figure}[H]
  \centering
  \includegraphics[width=\textwidth,height=0.86\textheight,keepaspectratio]{%s}
  \caption{Use-case diagram of the HKUST Marketplace: three actors and twenty-eight use cases,
  one per task of the brief plus Chat. Each association is drawn as an arrow from the actor to
  the use case. The three frames are the same system, drawn once per actor so that every actor
  stays outside the system boundary.}
  \label{fig:usecase}
\end{figure}
\clearpage
""" % cropped("use-case-diagram.png")

    fig_cls = r"""
\begin{figure}[H]
  \centering
  \includegraphics[width=\textwidth]{%s}
  \caption{Domain class diagram of the whole marketplace. A hollow triangle is
  generalization; a filled diamond is composition, drawn at the whole; a plain line is an
  association. The number next to a class is how many objects of that class take part.}
  \label{fig:class}
\end{figure}
\clearpage
""" % cropped("class-diagram.png")

    return "\n".join(
        [
            r"\clearpage",
            r"\part{Team deliverables}",
            r"\section{Use-case diagram}\label{sec:usecase}",
            r"""The system has three actors --- Buyer, Seller, and Admin --- and twenty-eight use
cases: one for each of the twenty-seven tasks of the brief, plus Chat, which the Project Brief
requires and no task number covers. Twenty-seven of the ovals belong to a single actor. Chat is
the only shared one; it appears once, with an association from the buyer and one from the
seller. The last column of the table gives the section and the activity that specify each
oval.""",
            r"\par\addvspace{3pt}{\small",
            usecase_table(),
            r"}\par\addvspace{8pt}",
            r"""No two ovals are joined. There is no \texttt{<<include>>}, no \texttt{<<extend>>},
and no generalization between use cases, on the diagram or in the specifications that follow:
a variant that would otherwise need an extension is written as a branch of the basic flow or
as an alternative flow of the same use case. No actor generalization is used, and no Time
actor appears --- a timer is internal to the system, so time-driven behaviour is a system step
inside the use case that owns it.""",
            fig_uc,
            r"\section{Domain class diagram}\label{sec:class}",
            part_body(intro),
            fig_cls,
            part_body(rest),
        ]
    )


def part_two():
    buyer_style = paragraphs(body(BUYER, "## 1. Style used by the whole group"))
    common_style = part_body([l for p in buyer_style[:2] for l in p + [""]])

    br_shared = paragraphs(body(BUYER, "## 2. Business rules"))
    br_admin = paragraphs(body(ADMIN, "### 2.2 Rules added by the admin part", ("## ", "### ")))
    br_seller = paragraphs(body(SELLER, "### 2.2 Rules added by the seller part", ("## ", "### ")))

    status = body(BUYER, "## 3. Status model")

    def par_block(paras):
        return part_body([l for p in paras for l in p + [""]])

    return "\n".join(
        [
            r"\clearpage",
            r"\part{Shared specification framework}",
            r"\section{Style used by the whole group}\label{sec:style}",
            r"\subsection{The template}",
            common_style,
            r"""\subsection{Granularity: one oval per task}""",
            r"""The diagram carries one oval per task of the brief, plus Chat. A task is never
split between two ovals and two tasks never share one: rating a seller (Task 1.10) and
handling the reviews a seller receives (Task 2.9) are the goals of two different actors and
are therefore two ovals, even though both concern one review record. The steps that a task is
made of stay inside its oval --- the three listing types of Task 2.3, the offer, the borrow
request and the claim of Task 1.5, the accept, decline and counter actions of Task 2.5, and the
queue, the detail view, the approval, the rejection and the reason field of Task 3.2 are
branches of one flow each.

The specifications group the ovals of one actor into one document per business goal, so a
single specification covers several ovals; the last column of the table in Section~1 gives the
correspondence between an oval and the section that specifies it.""",
            r"""\subsection{No relationships between use cases}""",
            r"""The twenty-eight use cases of Figure~\ref{fig:usecase} are independent: there is
no \texttt{<<include>>}, no \texttt{<<extend>>}, and no generalization between them, and no
subflow section is written. Every specification keeps the same extra headings --- Actor,
Preconditions, Postconditions --- and every alternative flow is marked \emph{variant} or
\emph{exception}, so the three parts describe use cases the same way.""",
            r"\section{Business rules}\label{sec:br}",
            r"""BR-1 to BR-17 are shared by all three roles. BR-18 to BR-29 were added by the
administrator part, and BR-30 to BR-40 by the seller part; together they fix the rule set of
the system.""",
            r"\subsection{Shared rules: BR-1 to BR-17}",
            par_block(br_shared[1:]),
            r"\subsection{Rules added by the administrator part: BR-18 to BR-29}",
            par_block(br_admin),
            r"\subsection{Rules added by the seller part: BR-30 to BR-40}",
            par_block(br_seller),
            r"\section{Status model}\label{sec:status}",
            part_body(status),
        ]
    )


TASKS = [
    # part title, section title, label, owner, spec heading, source, role noun
    ("Task 1 \\textemdash{} Buyer", "Buyer use case specifications", "t1",
     "Individual work of ZHANG Jingren.", "## 5. Detailed specifications", "buyer"),
    ("Task 2 \\textemdash{} Seller", "Seller use case specifications", "t2",
     "Individual work of TSUI Wai Kin.", "## 5. Detailed specifications", "seller"),
    ("Task 3 \\textemdash{} Admin", "Admin use case specifications", "t3",
     "Individual work of LI Linfeng.", "## 4. Detailed specifications", "admin"),
]


def task_part(part_title, sec_title, label, owner, spec_heading, key):
    """One task part: attribution, the role's granularity notes, then the specs."""
    src = {"buyer": BUYER, "seller": SELLER, "admin": ADMIN}[key]
    style = paragraphs(body(src, "## 1. Style used by the whole group"))
    preamble = [l for p in style[2:] for l in p + [""]]
    return "\n".join(
        [
            r"\clearpage",
            r"\part{" + part_title + r"}",
            r"\section{" + sec_title + r"}\label{sec:" + label + r"}",
            r"\attrib{" + owner + r"}",
            part_body(preamble),
            part_body(body(src, spec_heading)),
        ]
    )


def main():
    doc = [PREAMBLE, cover(), part_one(), part_two()]
    doc.extend(task_part(*t) for t in TASKS)
    doc.append("\n\\end{document}\n")

    text = "\n\n".join(doc)
    with open(TEX, "w", encoding="utf-8") as fh:
        fh.write(text)
    print("wrote", TEX, len(text.splitlines()), "lines")

    if "--tex-only" in sys.argv:
        return 0
    for _ in range(2):
        proc = subprocess.run(
            ["xelatex", "-interaction=nonstopmode", "-halt-on-error", JOB + ".tex"],
            cwd=HERE,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
        )
        if proc.returncode != 0:
            out = proc.stdout.decode("utf-8", "replace")
            print(out[-4000:])
            return proc.returncode
    print("built", os.path.join(HERE, JOB + ".pdf"))
    return 0


if __name__ == "__main__":
    sys.exit(main())
