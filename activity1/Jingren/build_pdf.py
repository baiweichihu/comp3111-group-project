"""Build Jingren_Activity1.pdf from the markdown specification and the SVG figures."""
import html
import os
import re

import pymupdf

HERE = os.path.dirname(os.path.abspath(__file__))
MD_PATH = os.path.join(HERE, "buyer-use-case-specifications.md")
OUT_PATH = os.path.join(HERE, "Jingren_Activity1.pdf")

CSS = """
@font-face {font-family: bodyfont; src: url("C:/Windows/Fonts/segoeui.ttf");}
@font-face {font-family: bodyfont; src: url("C:/Windows/Fonts/segoeuib.ttf"); font-weight: 700;}
@font-face {font-family: codefont; src: url("C:/Windows/Fonts/consola.ttf");}
body {font-family: bodyfont, sans-serif; font-size: 11pt; line-height: 1.38; color: #1c1917;}
h1 {font-size: 22pt; margin: 0 0 2pt 0; color: #111;}
h2 {font-size: 15pt; margin: 16pt 0 6pt 0; color: #111; border-bottom: 0.8pt solid #d6d3d1; padding-bottom: 2pt;}
h3 {font-size: 12.5pt; margin: 13pt 0 4pt 0; color: #1e3a5f;}
p {margin: 0 0 6pt 0;}
p.step {margin: 0 0 3pt 0;}
p.ext {font-family: codefont, monospace; color: #1e3a5f; margin: 1pt 0 1pt 14pt; font-size: 10.5pt;}
ul, ol {margin: 2pt 0 8pt 18pt; padding: 0;}
li {margin: 0 0 2pt 0;}
table {border-collapse: collapse; width: 100%; margin: 4pt 0 10pt 0;}
th, td {border: 0.6pt solid #d6d3d1; padding: 3pt 4pt; font-size: 9pt; vertical-align: top;}
th {background-color: #f5f5f4; font-weight: 700;}
code {font-family: codefont, monospace; font-size: 10pt;}
"""


def inline(text):
    s = html.escape(text.strip())
    s = re.sub(r"\*\*(.+?)\*\*", r"<b>\1</b>", s)
    s = re.sub(r"`([^`]+)`", r"<code>\1</code>", s)
    return s


def md_to_html(md):
    lines = md.splitlines()
    parts = []
    i = 0
    n = len(lines)

    def is_special(line):
        s = line.lstrip()
        return (
            s.startswith("#")
            or s.startswith("|")
            or s.startswith("- ")
            or s.startswith("[[FIGURE:")
            or re.match(r"\d+\.\s", s)
            or (s.startswith("{") and s.endswith("}"))
        )

    while i < n:
        raw = lines[i]
        line = raw.rstrip()
        if not line.strip():
            i += 1
            continue
        if line.startswith("[[FIGURE:") and line.endswith("]]"):
            name = line[len("[[FIGURE:") : -2]
            parts.append(("figure", name))
            i += 1
            continue
        if line.startswith("# "):
            parts.append(("html", f"<h1>{inline(line[2:])}</h1>"))
            i += 1
            continue
        if line.startswith("## "):
            parts.append(("html", f"<h2>{inline(line[3:])}</h2>"))
            i += 1
            continue
        if line.startswith("### "):
            parts.append(("html", f"<h3>{inline(line[4:])}</h3>"))
            i += 1
            continue
        stripped = line.strip()
        if stripped.startswith("{") and stripped.endswith("}"):
            parts.append(("html", f'<p class="ext">{inline(stripped)}</p>'))
            i += 1
            continue
        if line.startswith("|"):
            rows = []
            while i < n and lines[i].strip().startswith("|"):
                rows.append(lines[i].strip())
                i += 1
            cells = []
            for row in rows:
                if re.match(r"^\|\s*-+", row):
                    continue
                cols = [c.strip() for c in row.strip("|").split("|")]
                cells.append(cols)
            if not cells:
                continue
            head, body = cells[0], cells[1:]
            buf = ["<table><thead><tr>"]
            for col in head:
                buf.append(f"<th>{inline(col)}</th>")
            buf.append("</tr></thead><tbody>")
            for row in body:
                buf.append("<tr>")
                for col in row:
                    buf.append(f"<td>{inline(col)}</td>")
                buf.append("</tr>")
            buf.append("</tbody></table>")
            parts.append(("html", "".join(buf)))
            continue
        if stripped.startswith("- "):
            buf = ["<ul>"]
            while i < n and lines[i].strip().startswith("- "):
                buf.append(f"<li>{inline(lines[i].strip()[2:])}</li>")
                i += 1
            buf.append("</ul>")
            parts.append(("html", "".join(buf)))
            continue
        if re.match(r"\d+\.\s", stripped):
            # Keep the written numbers. An HTML ordered list would restart
            # at 1 after each extension point.
            while i < n and re.match(r"\s*\d+\.\s", lines[i]):
                parts.append(("html", f"<p class=\"step\">{inline(lines[i].strip())}</p>"))
                i += 1
                if i < n and lines[i].startswith("    - "):
                    buf = ["<ul>"]
                    while i < n and lines[i].strip().startswith("- "):
                        buf.append(f"<li>{inline(lines[i].strip()[2:])}</li>")
                        i += 1
                    buf.append("</ul>")
                    parts.append(("html", "".join(buf)))
            continue
        # Paragraph: consume following plain lines.
        chunk = [line.strip()]
        i += 1
        while i < n and lines[i].strip() and not is_special(lines[i]):
            chunk.append(lines[i].strip())
            i += 1
        parts.append(("html", f"<p>{inline(' '.join(chunk))}</p>"))
    return parts


def write_story(html_body, path):
    story = pymupdf.Story(html=html_body, user_css=CSS)
    writer = pymupdf.DocumentWriter(path)
    mediabox = pymupdf.paper_rect("a4")
    where = mediabox + (48, 46, -48, -42)
    more = 1
    while more:
        device = writer.begin_page(mediabox)
        more, _ = story.place(where)
        story.draw(device)
        writer.end_page()
    writer.close()


def append_pdf(dst, src_path):
    src = pymupdf.open(src_path)
    dst.insert_pdf(src)
    src.close()


def append_figure(dst, svg_name):
    path = os.path.join(HERE, svg_name)
    src = pymupdf.open(path)
    pdf = pymupdf.open("pdf", src.convert_to_pdf())
    src.close()
    rect = pdf[0].rect
    # SVG page units match the drawing. Scale so 15px labels stay near 10pt.
    scale = 0.72 if "use-case" in svg_name else 0.60
    width = rect.width * scale
    height = rect.height * scale
    page = dst.new_page(width=width + 36, height=height + 36)
    page.show_pdf_page(pymupdf.Rect(18, 18, 18 + width, 18 + height), pdf, 0)
    pdf.close()
    return page


def add_footers(doc):
    for i, page in enumerate(doc):
        label = f"COMP 3111   HKUST Marketplace   Activity 1   Jingren   {i + 1}"
        page.insert_text(
            pymupdf.Point(36, page.rect.height - 16),
            label,
            fontsize=8,
            fontname="helv",
            color=(0.35, 0.35, 0.35),
        )


def main():
    md = open(MD_PATH, encoding="utf-8").read()
    blocks = md_to_html(md)
    doc = pymupdf.open()
    chunk = []
    temp_i = 0

    def flush():
        nonlocal temp_i
        if not chunk:
            return
        temp_i += 1
        temp = os.path.join(HERE, f"_part_{temp_i}.pdf")
        body = "<html><body>" + "".join(chunk) + "</body></html>"
        write_story(body, temp)
        append_pdf(doc, temp)
        os.remove(temp)
        chunk.clear()

    for kind, payload in blocks:
        if kind == "html":
            chunk.append(payload)
        else:
            flush()
            append_figure(doc, payload)
    flush()
    add_footers(doc)
    doc.set_metadata(
        {
            "title": "HKUST Marketplace — Activity 1 (Jingren)",
            "author": "Jingren",
            "subject": "COMP 3111 buyer use case specifications and domain class diagram",
        }
    )
    doc.save(OUT_PATH, garbage=4, deflate=True)
    print("pages", doc.page_count, "->", OUT_PATH)
    doc.close()


if __name__ == "__main__":
    main()
