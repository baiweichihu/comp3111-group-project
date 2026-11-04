#!/usr/bin/env python
"""Build use-case-diagram.drawio and use-case-diagram.png from one list of use cases.

Granularity is one use case per task of the project brief, plus Chat (Project
Brief, no task number).  Every oval belongs to one actor, except Chat, which the
buyer and the seller both take part in.  The brief revised on 2026-11-04 has 27
tasks (1.1-1.10, 2.1-2.9, 3.1-3.8), so the figure carries 28 ovals.

Page 1 keeps one column per actor with the actor on the left of its own column,
so the associations fan out inside a narrow empty band and never cross an oval.
Chat sits at the top of the buyer column; the seller reaches it along the gap
between the buyer column and its own.

Run:  python build_use_case_diagram.py      (writes both files next to this script)
"""
import os

HERE = os.path.dirname(os.path.abspath(__file__))
DRAWIO = os.path.join(HERE, "use-case-diagram.drawio")
PNG = os.path.join(HERE, "use-case-diagram.png")

# (id, name, tasks, actors)
USE_CASES = [
    ("UC-X01", "Chat", "Project Brief", ["buyer", "seller"]),
    ("UC-B01", "Register", "1.1", ["buyer"]),
    ("UC-B02", "Log In", "1.2", ["buyer"]),
    ("UC-B03", "Browse Listings", "1.3", ["buyer"]),
    ("UC-B04", "View Listing Details", "1.4", ["buyer"]),
    ("UC-B05", "Send Offer or Claim", "1.5", ["buyer"]),
    ("UC-B06", "Track My Deals", "1.6", ["buyer"]),
    ("UC-B07", "Manage Profile", "1.7", ["buyer"]),
    ("UC-B08", "View Notifications", "1.8", ["buyer"]),
    ("UC-B09", "View Deal History", "1.9", ["buyer"]),
    ("UC-B10", "Rate Seller", "1.10", ["buyer"]),
    ("UC-S01", "Register", "2.1", ["seller"]),
    ("UC-S02", "Log In", "2.2", ["seller"]),
    ("UC-S03", "Create Listing", "2.3", ["seller"]),
    ("UC-S04", "Manage My Listings", "2.4", ["seller"]),
    ("UC-S05", "Handle Offers", "2.5", ["seller"]),
    ("UC-S06", "Manage Profile", "2.6", ["seller"]),
    ("UC-S07", "View Notifications", "2.7", ["seller"]),
    ("UC-S08", "View Statistics", "2.8", ["seller"]),
    ("UC-S09", "Handle Reviews", "2.9", ["seller"]),
    ("UC-A01", "Log In", "3.1", ["admin"]),
    ("UC-A02", "Review a Listing", "3.2", ["admin"]),
    ("UC-A03", "Manage Users", "3.3", ["admin"]),
    ("UC-A04", "Manage Own Profile", "3.4", ["admin"]),
    ("UC-A05", "View All Deals", "3.5", ["admin"]),
    ("UC-A06", "View Notifications", "3.6", ["admin"]),
    ("UC-A07", "Manage All Listings", "3.7", ["admin"]),
    ("UC-A08", "View Seller Ratings", "3.8", ["admin"]),
]

ACTORS = [("buyer", "Buyer"), ("seller", "Seller"), ("admin", "Admin")]

# ---------------------------------------------------------------- page 1 layout
COL_X = {"buyer": 150, "seller": 470, "admin": 790}   # left edge of the oval column
ELL_W, ELL_H, STEP = 150, 44, 58
COL_TOP = 150
ACTOR_GAP = 80           # actor centre sits this far left of its column
FRAME_Y, FRAME_H = 130, 700
FRAME_PAD = 20           # frame edge left and right of its column
PAGE = (990, 880)


def column_use_cases(side):
    """Use cases this actor takes part in, in list order (Chat is in two columns)."""
    if side == "admin":
        return [u for u in USE_CASES if u[3] == [side]]
    return [u for u in USE_CASES if side in u[3]]


def oval_positions():
    """id -> (x, y) on page 1."""
    pos = {}
    for side in ("buyer", "seller", "admin"):
        y = COL_TOP
        for uc in column_use_cases(side):
            pos.setdefault(uc[0], (COL_X[side], y))
            y += STEP
    return pos


def actor_anchor(side):
    """(cx, top) of the actor on page 1, vertically centred on its column."""
    n = len(column_use_cases(side))
    centre = COL_TOP + (n * STEP - STEP + ELL_H) / 2
    return COL_X[side] - ACTOR_GAP, centre - 30


def frame(side):
    """(x, y, w, h) of the system boundary around one column.

    Each actor column gets its own boundary so that every actor stays outside the
    system, as UML requires.  The three frames carry the same name: they are the
    same system, drawn in three parts.
    """
    return (COL_X[side] - FRAME_PAD, FRAME_Y, ELL_W + 2 * FRAME_PAD, FRAME_H)


# ------------------------------------------------------------------- drawio io

def esc(text):
    return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def cell(cid, value, style, x, y, w, h):
    return (
        '        <mxCell id="%s" value="%s" style="%s" vertex="1" parent="1">\n'
        '          <mxGeometry x="%g" y="%g" width="%g" height="%g" as="geometry" />\n'
        "        </mxCell>" % (cid, esc(value), style, x, y, w, h)
    )


def edge(cid, src, tgt, entry_right=False):
    entry = "1" if entry_right else "0"
    style = (
        "endArrow=open;html=1;rounded=0;exitX=1;exitY=0.5;exitDx=0;exitDy=0;"
        "entryX=%s;entryY=0.5;entryDx=0;entryDy=0;" % entry
    )
    return (
        '        <mxCell id="%s" style="%s" edge="1" parent="1" source="%s" target="%s">\n'
        '          <mxGeometry relative="1" as="geometry" />\n'
        "        </mxCell>" % (cid, style, src, tgt)
    )


ELL_STYLE = "ellipse;whiteSpace=wrap;html=1;fontSize=12;"
ACTOR_STYLE = (
    "shape=umlActor;verticalLabelPosition=bottom;verticalAlign=top;html=1;"
    "outlineConnect=0;fontSize=13;fontStyle=1;"
)
FRAME_STYLE = (
    "rounded=0;whiteSpace=wrap;html=1;fillColor=none;strokeColor=#4D4D4D;"
    "strokeWidth=2;verticalAlign=top;align=center;fontStyle=1;fontSize=14;spacingTop=8;"
)
TITLE_STYLE = (
    "text;html=1;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;"
    "whiteSpace=wrap;rounded=0;fontSize=18;fontStyle=1;"
)
SUB_STYLE = (
    "text;html=1;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;"
    "whiteSpace=wrap;rounded=0;fontSize=12;fontColor=#52606D;"
)


def page_all():
    pos = oval_positions()
    out = [
        '  <diagram id="uc-all" name="1-All roles">\n'
        '    <mxGraphModel dx="1400" dy="900" grid="1" gridSize="10" guides="1" '
        'tooltips="1" connect="1" arrows="1" fold="1" page="1" pageScale="1" '
        'pageWidth="%d" pageHeight="%d" math="0" shadow="0">\n'
        "      <root>\n"
        '        <mxCell id="0" />\n'
        '        <mxCell id="1" parent="0" />' % PAGE
    ]
    out.append(
        cell("all-title", "HKUST Marketplace — Use-Case Diagram (Activity 1)",
             TITLE_STYLE, 90, 24, 640, 30)
    )
    out.append(
        cell("all-sub", "3 actors · 28 use cases · one use case per task",
             SUB_STYLE, 90, 56, 640, 20)
    )
    for side, _ in ACTORS:
        out.append(cell("all-sys-" + side, "HKUST Marketplace", FRAME_STYLE, *frame(side)))
    for side, name in ACTORS:
        cx, top = actor_anchor(side)
        out.append(cell("all-" + side, name, ACTOR_STYLE, cx - 20, top, 40, 70))
    for uc in USE_CASES:
        x, y = pos[uc[0]]
        out.append(cell("all-" + uc[0].lower(), uc[0] + "<br>" + uc[1],
                        ELL_STYLE, x, y, ELL_W, ELL_H))
    n = 0
    for side, _ in ACTORS:
        for uc in column_use_cases(side):
            n += 1
            out.append(
                edge("all-e%02d" % n, "all-" + side, "all-" + uc[0].lower(),
                     entry_right=(side == "seller" and uc[0] == "UC-X01"))
            )
    out.append("      </root>\n    </mxGraphModel>\n  </diagram>")
    return "\n".join(out)


def page_one_actor(side, name, index):
    cases = column_use_cases(side)
    width = 560
    height = max(len(cases) * STEP + 200, 420)
    out = [
        '  <diagram id="uc-%s" name="%d-%s">\n'
        '    <mxGraphModel dx="1400" dy="900" grid="1" gridSize="10" guides="1" '
        'tooltips="1" connect="1" arrows="1" fold="1" page="1" pageScale="1" '
        'pageWidth="%d" pageHeight="%d" math="0" shadow="0">\n'
        "      <root>\n"
        '        <mxCell id="0" />\n'
        '        <mxCell id="1" parent="0" />' % (side, index, name, width, height)
    ]
    out.append(
        cell("%s-title" % side[0], "%s — use cases" % name, TITLE_STYLE, 50, 24, 480, 30)
    )
    out.append(
        cell("%s-sys" % side[0], "HKUST Marketplace", FRAME_STYLE, 120, 110, 400, height - 150)
    )
    y = 150
    actor_top = 150 + (len(cases) * STEP - STEP + ELL_H) / 2 - 30
    out.append(
        cell("%s-actor" % side[0], name, ACTOR_STYLE, 70 - 20, actor_top, 40, 70)
    )
    for uc in cases:
        out.append(
            cell("%s-%s" % (side[0], uc[0].lower()), uc[1],
                 ELL_STYLE, 220, y, 200, ELL_H)
        )
        y += STEP
    for i, uc in enumerate(cases, 1):
        out.append(
            edge("%s-e%02d" % (side[0], i), "%s-actor" % side[0],
                 "%s-%s" % (side[0], uc[0].lower()))
        )
    out.append("      </root>\n    </mxGraphModel>\n  </diagram>")
    return "\n".join(out)


def write_drawio():
    pages = [page_all()]
    for i, (side, name) in enumerate(ACTORS, start=2):
        pages.append(page_one_actor(side, name, i))
    text = (
        '<mxfile host="app.diagrams.net" agent="build_use_case_diagram.py" '
        'version="24.7.17" type="device">\n' + "\n".join(pages) + "\n</mxfile>\n"
    )
    with open(DRAWIO, "w", encoding="utf-8", newline="\n") as fh:
        fh.write(text)
    print("wrote", DRAWIO)


# --------------------------------------------------------------------- render

def write_png():
    import matplotlib

    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from matplotlib.patches import Ellipse, FancyArrowPatch

    W, H = PAGE
    fig = plt.figure(figsize=(W / 96, H / 96), dpi=192)
    ax = fig.add_axes([0, 0, 1, 1])
    ax.set_xlim(0, W)
    ax.set_ylim(H, 0)
    ax.axis("off")

    for side, _ in ACTORS:
        fx, fy, fw, fh = frame(side)
        ax.add_patch(
            plt.Rectangle((fx, fy), fw, fh, fill=False, ec="#4D4D4D", lw=1.4, zorder=1)
        )
        ax.text(fx + fw / 2, fy + 8, "HKUST Marketplace", ha="center", va="top",
                fontsize=7, fontweight="bold", zorder=2)
    ax.text(60, 32, "HKUST Marketplace — Use-Case Diagram (Activity 1)",
            ha="left", va="center", fontsize=11, fontweight="bold")
    ax.text(60, 62, "3 actors · 28 use cases · one use case per task",
            ha="left", va="center", fontsize=7.5, color="#52606D")

    pos = oval_positions()
    for uc in USE_CASES:
        x, y = pos[uc[0]]
        cx, cy = x + ELL_W / 2, y + ELL_H / 2
        ax.add_patch(
            Ellipse((cx, cy), ELL_W, ELL_H, facecolor="white",
                    edgecolor="black", lw=1.0, zorder=2)
        )
        ax.text(cx, cy - 5, uc[0], ha="center", va="center",
                fontsize=7.0, color="#52606D", zorder=4)
        ax.text(cx, cy + 7, uc[1], ha="center", va="center",
                fontsize=8.6, zorder=4)

    for side, name in ACTORS:
        cx, top = actor_anchor(side)
        ax.add_patch(plt.Circle((cx, top + 8), 7, fill=False, ec="black", lw=1.0, zorder=3))
        ax.plot([cx, cx], [top + 15, top + 38], color="black", lw=1.0, zorder=3)
        ax.plot([cx - 13, cx + 13], [top + 23, top + 23], color="black", lw=1.0, zorder=3)
        ax.plot([cx, cx - 11], [top + 38, top + 54], color="black", lw=1.0, zorder=3)
        ax.plot([cx, cx + 11], [top + 38, top + 54], color="black", lw=1.0, zorder=3)
        ax.text(cx, top + 62, name, ha="center", va="top", fontsize=7.5,
                fontweight="bold")
        for uc in column_use_cases(side):
            x, y = pos[uc[0]]
            right = side == "seller" and uc[0] == "UC-X01"
            ax.add_patch(
                FancyArrowPatch(
                    (cx + 14, top + 23),
                    (x + (0 if not right else ELL_W), y + ELL_H / 2),
                    arrowstyle="-|>", mutation_scale=7, lw=0.8,
                    color="black", shrinkA=0, shrinkB=0, zorder=1.5,
                )
            )

    fig.savefig(PNG, dpi=192, facecolor="white")
    plt.close(fig)
    print("wrote", PNG)


def main():
    write_drawio()
    write_png()


if __name__ == "__main__":
    main()
