# Generates the Activity 1 figures for Jingren's part:
# - Buyer use-case diagram (partial, for the group diagram)
# - Domain class diagram for the whole HKUST Marketplace
import os
from PIL import ImageFont

OUT = os.path.dirname(os.path.abspath(__file__))
FONT_REG = r"C:\Windows\Fonts\segoeui.ttf"
FONT_BOLD = r"C:\Windows\Fonts\segoeuib.ttf"
FONT_ITALIC = r"C:\Windows\Fonts\segoeuii.ttf"
FONT_BI = r"C:\Windows\Fonts\segoeuiz.ttf"


def font(kind, size):
    path = {"r": FONT_REG, "b": FONT_BOLD, "i": FONT_ITALIC, "bi": FONT_BI}[kind]
    return ImageFont.truetype(path, size)


def text_width(kind, size, s):
    return font(kind, size).getlength(s)


def esc(s):
    return (
        s.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace('"', "&quot;")
    )


class Box:
    def __init__(self, key, title, attrs, ops, fill, stereotype="", abstract=False, enum=False):
        self.key = key
        self.title = title
        self.attrs = attrs
        self.ops = ops
        self.fill = fill
        self.stereotype = stereotype
        self.abstract = abstract
        self.enum = enum
        self.x = self.y = self.w = self.h = 0

    def measure(self):
        name_kind = "bi" if self.abstract else "b"
        lines = []
        if self.stereotype:
            lines.append(text_width("i", 13, self.stereotype))
        lines.append(text_width(name_kind, 16, self.title))
        for a in self.attrs:
            lines.append(text_width("r", 13, a))
        for o in self.ops:
            lines.append(text_width("r", 13, o))
        self.w = max(210, int(max(lines) + 28)) if lines else 210
        h = 10
        if self.stereotype:
            h += 18
        h += 24
        h += 8
        if self.attrs:
            h += 8 + len(self.attrs) * 18
        else:
            h += 16
        if self.ops:
            h += 8 + len(self.ops) * 18 + 6
        h += 8
        self.h = h

    def side_point(self, side, t=0.5):
        if side == "top":
            return (self.x + self.w * t, self.y)
        if side == "bottom":
            return (self.x + self.w * t, self.y + self.h)
        if side == "left":
            return (self.x, self.y + self.h * t)
        if side == "right":
            return (self.x + self.w, self.y + self.h * t)
        raise ValueError(side)

    def svg(self):
        name_style = 'font-family="Segoe UI" font-size="16" font-weight="700"'
        if self.abstract:
            name_style += ' font-style="italic"'
        parts = [
            f'<rect x="{self.x}" y="{self.y}" width="{self.w}" height="{self.h}" '
            f'rx="2" fill="{self.fill}" stroke="#1f2933" stroke-width="1.6"/>'
        ]
        y = self.y + 8
        if self.stereotype:
            parts.append(
                f'<text x="{self.x + self.w / 2}" y="{y + 13}" text-anchor="middle" '
                f'font-family="Segoe UI" font-size="13" font-style="italic" fill="#334">{esc(self.stereotype)}</text>'
            )
            y += 18
        parts.append(
            f'<text x="{self.x + self.w / 2}" y="{y + 16}" text-anchor="middle" {name_style} fill="#111">{esc(self.title)}</text>'
        )
        y += 24
        parts.append(
            f'<line x1="{self.x}" y1="{y}" x2="{self.x + self.w}" y2="{y}" stroke="#1f2933" stroke-width="1"/>'
        )
        y += 6
        if not self.attrs:
            y += 10
        for a in self.attrs:
            y += 18
            parts.append(
                f'<text x="{self.x + 12}" y="{y}" font-family="Segoe UI" font-size="13" fill="#1b1b1b">{esc(a)}</text>'
            )
        if self.ops:
            y += 8
            parts.append(
                f'<line x1="{self.x}" y1="{y}" x2="{self.x + self.w}" y2="{y}" stroke="#1f2933" stroke-width="1"/>'
            )
            for o in self.ops:
                y += 18
                parts.append(
                    f'<text x="{self.x + 12}" y="{y}" font-family="Segoe UI" font-size="13" fill="#1b1b1b">{esc(o)}</text>'
                )
        return "\n".join(parts)


def label(x, y, s, size=12, anchor="middle", kind="r"):
    """Dark text on a white plate. Stroke-halos are not used: the SVG renderer
    paints the stroke over the fill and would hide the words."""
    tw = text_width(kind, size, s)
    if anchor == "middle":
        left = x - tw / 2
    elif anchor == "start":
        left = x
    else:
        left = x - tw
    plate = (
        f'<rect x="{left - 3:.1f}" y="{y - size:.1f}" width="{tw + 6:.1f}" height="{size + 5:.1f}" '
        f'fill="#ffffff" stroke="none"/>'
    )
    weight = "700" if kind in ("b", "bi") else "400"
    italic = ' font-style="italic"' if kind in ("i", "bi") else ""
    text = (
        f'<text x="{x:.1f}" y="{y:.1f}" text-anchor="{anchor}" font-family="Segoe UI" '
        f'font-size="{size}" font-weight="{weight}"{italic} fill="#1b1b1b">{esc(s)}</text>'
    )
    return plate + text


def polyline(points, dashed=False, width=1.4):
    pts = " ".join(f"{x:.1f},{y:.1f}" for x, y in points)
    dash = ' stroke-dasharray="7 4"' if dashed else ""
    return (
        f'<polyline points="{pts}" fill="none" stroke="#1f2933" stroke-width="{width}" '
        f'stroke-linejoin="round"{dash}/>'
    )


def arrow_head(tip, base_center, hollow=True, size=11):
    # triangle pointing toward tip, base centered at base_center direction
    import math

    dx, dy = tip[0] - base_center[0], tip[1] - base_center[1]
    length = math.hypot(dx, dy) or 1
    ux, uy = dx / length, dy / length
    px, py = -uy, ux
    b1 = (tip[0] - ux * size + px * size * 0.62, tip[1] - uy * size + py * size * 0.62)
    b2 = (tip[0] - ux * size - px * size * 0.62, tip[1] - uy * size - py * size * 0.62)
    fill = "#ffffff" if hollow else "#1f2933"
    return (
        f'<polygon points="{tip[0]:.1f},{tip[1]:.1f} {b1[0]:.1f},{b1[1]:.1f} {b2[0]:.1f},{b2[1]:.1f}" '
        f'fill="{fill}" stroke="#1f2933" stroke-width="1.3"/>'
    )


def diamond(at, toward, filled=True, size=12):
    import math

    dx, dy = toward[0] - at[0], toward[1] - at[1]
    length = math.hypot(dx, dy) or 1
    ux, uy = dx / length, dy / length
    px, py = -uy, ux
    p1 = at
    p2 = (at[0] + ux * size + px * size * 0.55, at[1] + uy * size + py * size * 0.55)
    p3 = (at[0] + ux * size * 2, at[1] + uy * size * 2)
    p4 = (at[0] + ux * size - px * size * 0.55, at[1] + uy * size - py * size * 0.55)
    fill = "#1f2933" if filled else "#ffffff"
    return (
        f'<polygon points="{p1[0]:.1f},{p1[1]:.1f} {p2[0]:.1f},{p2[1]:.1f} '
        f'{p3[0]:.1f},{p3[1]:.1f} {p4[0]:.1f},{p4[1]:.1f}" fill="{fill}" stroke="#1f2933" stroke-width="1.2"/>'
    )


def build_classes():
    C = {}

    def add(**kwargs):
        b = Box(**kwargs)
        b.measure()
        C[b.key] = b

    add(
        key="user",
        title="User",
        stereotype="<<abstract>>",
        abstract=True,
        fill="#e7f0fb",
        attrs=[
            "username: String {unique}",
            "fullName: String",
            "passwordHash: String",
            "active: Boolean",
            "createdAt: DateTime",
        ],
        ops=[
            "+ authenticate(password): Boolean",
            "+ updateFullName(name)",
            "+ changePassword(old, new)",
            "+ setActive(active)",
        ],
    )
    add(
        key="buyer",
        title="Buyer",
        fill="#e7f0fb",
        attrs=["residenceHall: String [0..1]"],
        ops=[
            "+ register(details)",
            "+ browse(criteria): Listing[*]",
            "+ placeSaleOffer(listing, price)",
            "+ requestBorrow(listing, period)",
            "+ claimGiveaway(listing)",
            "+ returnItem(deal)",
            "+ markDealComplete(deal)",
            "+ rateSeller(deal, stars, text)",
            "+ reportListing(listing, reason)",
        ],
    )
    add(
        key="seller",
        title="Seller",
        fill="#e7f0fb",
        attrs=[
            "bio: String [0..1]",
            "preferredMeetups: String [*]",
            "/averageRating: Real",
        ],
        ops=[
            "+ register(details)",
            "+ createListing(details): Listing",
            "+ updateListing(listing)",
            "+ withdrawListing(listing)",
            "+ acceptOffer(offer)",
            "+ declineOffer(offer)",
            "+ counterOffer(offer, terms)",
            "+ replyToReview(review, text)",
        ],
    )
    add(
        key="admin",
        title="Admin",
        fill="#e7f0fb",
        attrs=["{seeded account, no self-registration}"],
        ops=[
            "+ approveListing(listing)",
            "+ rejectListing(listing, reason)",
            "+ removeListing(listing, reason)",
            "+ addListingFor(seller, details)",
            "+ deactivateOrDelete(user)",
            "+ hideReview(review)",
        ],
    )
    add(
        key="listing",
        title="Listing",
        fill="#e5f6ec",
        attrs=[
            "listingId: String",
            "title: String",
            "description: String",
            "category: ItemCategory",
            "condition: ItemCondition",
            "type: ListingType",
            "status: ListingStatus",
            "price: Decimal [0..1]",
            "lendingDuration: Duration [0..1]",
            "meetupLocation: MeetupLocation",
            "postedAt: DateTime",
            "reviewedAt: DateTime [0..1]",
            "rejectionReason: String [0..1]",
            "removalReason: String [0..1]",
            "viewCount: Integer",
        ],
        ops=[
            "+ incrementViewCount()",
            "+ isAvailable(): Boolean",
            "+ updateStatus(status, reason)",
        ],
    )
    add(
        key="photo",
        title="Photo",
        fill="#e5f6ec",
        attrs=[
            "photoId: String",
            "imagePath: String",
            "displayOrder: Integer {1..6}",
        ],
        ops=[],
    )
    add(
        key="offer",
        title="Offer",
        stereotype="<<abstract>>",
        abstract=True,
        fill="#fff4df",
        attrs=[
            "offerId: String",
            "status: OfferStatus",
            "createdAt: DateTime",
        ],
        ops=[
            "+ accept()",
            "+ decline()",
            "+ withdraw()",
        ],
    )
    add(
        key="sale",
        title="SaleOffer",
        fill="#fff4df",
        attrs=[
            "proposedPrice: Decimal",
            "counterPrice: Decimal [0..1]",
        ],
        ops=["+ counter(newPrice)"],
    )
    add(
        key="borrow",
        title="BorrowRequest",
        fill="#fff4df",
        attrs=[
            "proposedStart: DateTime",
            "proposedEnd: DateTime",
            "counterStart: DateTime [0..1]",
            "counterEnd: DateTime [0..1]",
        ],
        ops=["+ counter(start, end)"],
    )
    add(
        key="claim",
        title="Claim",
        fill="#fff4df",
        attrs=["{no counter; first stored claim wins}"],
        ops=[],
    )
    add(
        key="deal",
        title="Deal",
        fill="#f3e9fb",
        attrs=[
            "dealId: String",
            "dealType: DealType",
            "status: DealStatus",
            "startAt: DateTime",
            "dueAt: DateTime [0..1]",
            "completedAt: DateTime [0..1]",
        ],
        ops=[
            "+ markComplete()",
            "+ returnItem()",
            "+ autoReturnIfExpired()",
        ],
    )
    add(
        key="chat",
        title="ChatThread",
        fill="#f4f4f5",
        attrs=["threadId: String"],
        ops=[
            "+ sendMessage(sender, text): Message",
            "+ search(keyword): Message[*]",
        ],
    )
    add(
        key="message",
        title="Message",
        fill="#f4f4f5",
        attrs=[
            "messageId: String",
            "body: String",
            "sentAt: DateTime",
            "sender: User",
        ],
        ops=[],
    )
    add(
        key="note",
        title="Notification",
        fill="#f4f4f5",
        attrs=[
            "notificationId: String",
            "title: String",
            "body: String",
            "category: NotificationCategory",
            "timestamp: DateTime",
            "read: Boolean",
        ],
        ops=["+ markRead()"],
    )
    add(
        key="review",
        title="Review",
        fill="#fde8ef",
        attrs=[
            "reviewId: String",
            "rating: Integer {1..5}",
            "comment: String",
            "sellerReply: String [0..1]",
            "hidden: Boolean",
            "createdAt: DateTime",
        ],
        ops=[
            "+ addReply(text)",
            "+ hide()",
        ],
    )
    add(
        key="report",
        title="ListingReport",
        fill="#fde8ef",
        attrs=[
            "reportId: String",
            "reason: String",
            "status: String",
            "createdAt: DateTime",
        ],
        ops=[],
    )

    enums = [
        ("ItemCategory", ["Electronics", "Books", "Furniture", "Clothing", "Sports", "Kitchen", "Stationery", "Other"]),
        ("ItemCondition", ["New", "LikeNew", "Used", "ForParts"]),
        ("ListingType", ["Sell", "Lend", "Giveaway"]),
        ("ListingStatus", ["PendingReview", "Live", "Rejected", "Reserved", "Sold", "Lent", "Given", "Removed"]),
        ("MeetupLocation", ["NorthGate", "SouthGate", "Library", "UniversityCenter", "AcademicBuilding", "ResidenceHalls", "OffCampus"]),
        ("OfferStatus", ["Pending", "Countered", "Accepted", "Declined", "Withdrawn"]),
        ("DealType", ["Bought", "Borrowed", "Received"]),
        ("DealStatus", ["InProgress", "Completed", "Returned", "Cancelled"]),
        ("NotificationCategory", ["Offer", "Chat", "Reminder", "Listing", "Rating", "Account", "System"]),
    ]
    for name, lits in enums:
        add(
            key="enum_" + name,
            title=name,
            stereotype="<<enumeration>>",
            enum=True,
            fill="#fffceb",
            attrs=lits,
            ops=[],
        )
    return C


def layout(C):
    # Column, row. Gaps are reserved for connectors so lines do not cross boxes.
    grid = {
        (2, 0): "user",
        (4, 0): "note",
        (0, 1): "buyer",
        (2, 1): "seller",
        (4, 1): "admin",
        (0, 2): "photo",
        (1, 2): "listing",
        (3, 2): "offer",
        (5, 2): "chat",
        (0, 3): "review",
        (1, 3): "deal",
        (2, 3): "sale",
        (3, 3): "borrow",
        (4, 3): "claim",
        (5, 3): "message",
        (0, 4): "report",
    }
    col_gap = 118
    row_gap = 108
    margin_x = 90
    margin_y = 132

    cols = 6
    rows = 5
    col_w = [0] * cols
    row_h = [0] * rows
    for (c, r), key in grid.items():
        col_w[c] = max(col_w[c], C[key].w)
        row_h[r] = max(row_h[r], C[key].h)

    col_x = []
    x = margin_x
    for c in range(cols):
        col_x.append(x)
        x += col_w[c] + col_gap
    row_y = []
    y = margin_y
    for r in range(rows):
        row_y.append(y)
        y += row_h[r] + row_gap

    pos = {}
    for (c, r), key in grid.items():
        b = C[key]
        b.x = col_x[c] + (col_w[c] - b.w) / 2
        b.y = row_y[r] + (row_h[r] - b.h) / 2
        pos[key] = (c, r)

    # Gutter center-lines, including one outside the grid on every side.
    vg = [margin_x - col_gap / 2]
    for c in range(cols - 1):
        vg.append(col_x[c] + col_w[c] + col_gap / 2)
    vg.append(col_x[-1] + col_w[-1] + col_gap / 2)
    hg = [margin_y - row_gap / 2]
    for r in range(rows - 1):
        hg.append(row_y[r] + row_h[r] + row_gap / 2)
    hg.append(row_y[-1] + row_h[-1] + row_gap / 2)

    content_right = vg[-1] + 40
    content_bottom = hg[-1] + 24

    enum_keys = [k for k in C if k.startswith("enum_")]
    enum_y = content_bottom + 28
    ex = margin_x
    ey = enum_y
    max_row_h = 0
    right_limit = max(content_right, 1500)
    for key in enum_keys:
        b = C[key]
        if ex + b.w > right_limit and ex > margin_x:
            ex = margin_x
            ey += max_row_h + 18
            max_row_h = 0
        b.x = ex
        b.y = ey
        ex += b.w + 18
        max_row_h = max(max_row_h, b.h)
        content_right = max(content_right, b.x + b.w + 40)

    width = int(content_right + 36)
    height = int(ey + max_row_h + 48)
    return {
        "width": width,
        "height": height,
        "grid": grid,
        "pos": pos,
        "vg": vg,
        "hg": hg,
        "enum_top": enum_y,
    }


def point_inside(box, x, y, pad=2):
    return box.x + pad < x < box.x + box.w - pad and box.y + pad < y < box.y + box.h - pad


def segment_hits_box(p1, p2, box):
    for t in (0.2, 0.4, 0.5, 0.6, 0.8):
        x = p1[0] + (p2[0] - p1[0]) * t
        y = p1[1] + (p2[1] - p1[1]) * t
        if point_inside(box, x, y):
            return True
    return False


def segment_clear(p1, p2, boxes, ignore):
    for b in boxes:
        if b.key in ignore:
            continue
        if segment_hits_box(p1, p2, b):
            return False
    return True


def dedupe(points):
    out = []
    for p in points:
        if not out or abs(out[-1][0] - p[0]) > 0.4 or abs(out[-1][1] - p[1]) > 0.4:
            out.append(p)
    return out


def gutter_index(side, col, row):
    if side == "left":
        return ("v", col)
    if side == "right":
        return ("v", col + 1)
    if side == "top":
        return ("h", row)
    return ("h", row + 1)


def attach_to_gutter(box, side, t, vg, hg, dx, dy):
    """Short stub from the box border into the adjacent gutter, then onto
    the nearest gutter intersection. The stub stays in the empty gap."""
    px, py = box.side_point(side, t)
    # caller passes col, row via closure — handled in route_around
    return px, py


def route_around(a, side_a, ta, b, side_b, tb, pos, vg, hg, dx, dy):
    ca, ra = pos[a.key]
    cb, rb = pos[b.key]
    pa = a.side_point(side_a, ta)
    pb = b.side_point(side_b, tb)
    ga = gutter_index(side_a, ca, ra)
    gb = gutter_index(side_b, cb, rb)

    def join(box_pt, gutter):
        kind, idx = gutter
        if kind == "v":
            gx = vg[idx] + dx
            stub = (gx, box_pt[1])
            hj = min(range(len(hg)), key=lambda j: abs((hg[j] + dy) - box_pt[1]))
            node = (idx, hj)
            corner = (gx, hg[hj] + dy)
            return [box_pt, stub, corner], node
        gy = hg[idx] + dy
        stub = (box_pt[0], gy)
        vi = min(range(len(vg)), key=lambda i: abs((vg[i] + dx) - box_pt[0]))
        node = (vi, idx)
        corner = (vg[vi] + dx, gy)
        return [box_pt, stub, corner], node

    src_pts, start = join(pa, ga)
    dst_pts, goal = join(pb, gb)

    from collections import deque

    q = deque([start])
    prev = {start: None}
    found = None
    nvi, nhj = len(vg), len(hg)
    while q:
        cur = q.popleft()
        if cur == goal:
            found = cur
            break
        vi, hj = cur
        for nxt in ((vi + 1, hj), (vi - 1, hj), (vi, hj + 1), (vi, hj - 1)):
            if 0 <= nxt[0] < nvi and 0 <= nxt[1] < nhj and nxt not in prev:
                prev[nxt] = cur
                q.append(nxt)
    if found is None:
        return dedupe([pa, pb])

    nodes = []
    cur = found
    while cur is not None:
        nodes.append(cur)
        cur = prev[cur]
    nodes.reverse()
    mid = [(vg[vi] + dx, hg[hj] + dy) for vi, hj in nodes]
    points = src_pts + mid[1:] + list(reversed(dst_pts))[1:]
    return dedupe(points)


def draw_gen(parts, parent, children):
    px, py = parent.side_point("bottom", 0.5)
    child_pts = [c.side_point("top", 0.5) for c in children]
    tops = [p[1] for p in child_pts]
    bus_y = (py + min(tops)) / 2
    xs = [p[0] for p in child_pts] + [px]
    parts.append(polyline([(min(xs), bus_y), (max(xs), bus_y)]))
    for cx, cy in child_pts:
        parts.append(polyline([(cx, cy), (cx, bus_y)]))
    parts.append(polyline([(px, bus_y), (px, py + 13)]))
    parts.append(arrow_head((px, py), (px, bus_y), hollow=True, size=13))


def place_end_label(parts, points, text, at_start):
    if len(points) < 2 or not text:
        return
    if at_start:
        p, q = points[0], points[1]
        # if the stub is tiny, use the next segment for a stable direction
        if len(points) > 2 and abs(p[0] - q[0]) + abs(p[1] - q[1]) < 30:
            q = points[2]
    else:
        p, q = points[-1], points[-2]
        if len(points) > 2 and abs(p[0] - q[0]) + abs(p[1] - q[1]) < 30:
            q = points[-3]
    dx, dy = q[0] - p[0], q[1] - p[1]
    length = (dx * dx + dy * dy) ** 0.5 or 1
    ux, uy = dx / length, dy / length
    px, py = -uy, ux
    x = p[0] + ux * 18 + px * 14
    y = p[1] + uy * 14 + py * 14
    parts.append(label(x, y + 4, text, size=13, kind="b"))


def place_name(parts, points, text, boxes):
    if not text or len(points) < 2:
        return
    best_i, best_len = 0, -1
    for i in range(len(points) - 1):
        dx = points[i + 1][0] - points[i][0]
        dy = points[i + 1][1] - points[i][1]
        length = (dx * dx + dy * dy) ** 0.5
        if length > best_len:
            best_len = length
            best_i = i
    if best_len < 48:
        return
    p, q = points[best_i], points[best_i + 1]
    dx, dy = q[0] - p[0], q[1] - p[1]
    length = (dx * dx + dy * dy) ** 0.5 or 1
    mx, my = (p[0] + q[0]) / 2, (p[1] + q[1]) / 2
    px, py = -dy / length, dx / length
    x, y = mx + px * 12, my + py * 12 - 2
    for b in boxes:
        if point_inside(b, x, y, pad=-4):
            x, y = mx - px * 12, my - py * 12 - 2
            break
    parts.append(label(x, y, text, size=12, kind="i"))


def draw_link(parts, labels, C, info, src, sside, st, dst, dside, dt, m1, m2, name, kind, lane):
    a, b = C[src], C[dst]
    pa = a.side_point(sside, st)
    pb = b.side_point(dside, dt)
    straight = (abs(pa[0] - pb[0]) < 2 or abs(pa[1] - pb[1]) < 2) and segment_clear(
        pa, pb, C.values(), {src, dst}
    )
    if straight:
        pts = [pa, pb]
    else:
        dx = dy = lane * 10
        pts = route_around(a, sside, st, b, dside, dt, info["pos"], info["vg"], info["hg"], dx, dy)
    # Keep composition diamonds and they sit on the destination border.
    end, prev = pts[-1], pts[-2]
    if kind == "comp":
        import math

        vx, vy = prev[0] - end[0], prev[1] - end[1]
        vlen = math.hypot(vx, vy) or 1
        outer = (end[0] + vx / vlen * 22, end[1] + vy / vlen * 22)
        pts = pts[:-1] + [outer]
        parts.append(polyline(pts))
        parts.append(diamond(end, prev, filled=True, size=11))
    else:
        parts.append(polyline(pts))
    # Flag a connector that still cuts through some other class.
    for i in range(len(pts) - 1):
        for box in C.values():
            if box.key in (src, dst):
                continue
            if segment_hits_box(pts[i], pts[i + 1], box):
                print("CROSS", name or kind, src, "->", dst, "through", box.key)
    place_end_label(labels, pts, m1, at_start=True)
    place_end_label(labels, pts, m2, at_start=False)
    # Names on a long gutter route land far from the two classes. Keep a name
    # only when the line runs directly between them. The full list is in the report.
    if straight:
        place_name(labels, pts, name, C.values())


def class_diagram_svg():
    C = build_classes()
    info = layout(C)
    width, height = info["width"], info["height"]
    parts = [
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}">',
        '<rect width="100%" height="100%" fill="#ffffff"/>',
        '<text x="36" y="34" font-family="Segoe UI" font-size="26" font-weight="700" fill="#111">HKUST Marketplace — Domain Class Diagram</text>',
        '<text x="36" y="56" font-family="Segoe UI" font-size="14" fill="#333">Activity 1 · Jingren · analysis model. Italic name = abstract. /attribute = derived.</text>',
    ]
    # Legend drawn with real (unstroked) text.
    lx, ly = 36, 70
    parts.append(f'<line x1="{lx}" y1="{ly+10}" x2="{lx+36}" y2="{ly+10}" stroke="#1f2933" stroke-width="1.5"/>')
    parts.append(arrow_head((lx + 36, ly + 10), (lx, ly + 10), hollow=True, size=10))
    parts.append(label(lx + 44, ly + 14, "generalization", size=13, anchor="start"))
    parts.append(diamond((lx + 180, ly + 10), (lx + 210, ly + 10), filled=True, size=8))
    parts.append(label(lx + 214, ly + 14, "composition", size=13, anchor="start"))
    parts.append(f'<line x1="{lx+330}" y1="{ly+10}" x2="{lx+370}" y2="{ly+10}" stroke="#1f2933" stroke-width="1.5"/>')
    parts.append(label(lx + 378, ly + 14, "association", size=13, anchor="start"))
    parts.append(label(lx + 500, ly + 14, "Numbers are multiplicities.", size=13, anchor="start"))

    link_svg = []
    label_svg = []
    draw_gen(link_svg, C["user"], [C["buyer"], C["seller"], C["admin"]])
    draw_gen(link_svg, C["offer"], [C["sale"], C["borrow"], C["claim"]])

    links = [
        # src, side, t, dst, side, t, mult at src, mult at dst, name, kind
        ("photo", "right", 0.50, "listing", "left", 0.22, "0..6", "1", "contains", "comp"),
        ("message", "top", 0.50, "chat", "bottom", 0.50, "0..*", "1", "contains", "comp"),
        ("seller", "bottom", 0.35, "listing", "top", 0.62, "1", "0..*", "posts", "assoc"),
        ("listing", "right", 0.30, "offer", "left", 0.40, "1", "0..*", "receives", "assoc"),
        ("buyer", "right", 0.78, "offer", "left", 0.75, "1", "0..*", "places", "assoc"),
        ("offer", "bottom", 0.22, "deal", "top", 0.62, "1", "0..1", "results in", "assoc"),
        ("listing", "bottom", 0.50, "deal", "top", 0.50, "1", "0..1", "fulfilled by", "assoc"),
        ("buyer", "bottom", 0.28, "deal", "left", 0.35, "1", "0..*", "agrees", "assoc"),
        ("seller", "bottom", 0.70, "deal", "right", 0.30, "1", "0..*", "agrees", "assoc"),
        ("buyer", "right", 0.30, "chat", "left", 0.30, "1", "0..*", "opens", "assoc"),
        ("seller", "right", 0.45, "chat", "top", 0.40, "1", "0..*", "joins", "assoc"),
        ("listing", "right", 0.72, "chat", "left", 0.70, "1", "0..*", "discusses", "assoc"),
        ("user", "right", 0.45, "note", "left", 0.45, "1", "0..*", "receives", "assoc"),
        ("buyer", "bottom", 0.72, "review", "top", 0.50, "1", "0..*", "writes", "assoc"),
        ("seller", "bottom", 0.50, "review", "right", 0.28, "1", "0..*", "receives", "assoc"),
        ("deal", "left", 0.62, "review", "right", 0.62, "1", "0..1", "evaluated by", "assoc"),
        ("buyer", "left", 0.80, "report", "left", 0.40, "1", "0..*", "files", "assoc"),
        ("listing", "bottom", 0.22, "report", "right", 0.45, "1", "0..*", "targets", "assoc"),
    ]
    for i, item in enumerate(links):
        lane = (i % 5) - 2
        draw_link(link_svg, label_svg, C, info, *item, lane)

    parts.extend(link_svg)
    for b in C.values():
        parts.append(b.svg())
    parts.extend(label_svg)

    enum_top = info["enum_top"] - 8
    parts.append(
        f'<text x="36" y="{enum_top}" font-family="Segoe UI" font-size="16" font-weight="700" fill="#111">'
        "Enumerations — predefined lists used by the attributes above</text>"
    )
    parts.append("</svg>")
    svg = "\n".join(parts)
    path = os.path.join(OUT, "class-diagram.svg")
    with open(path, "w", encoding="utf-8") as f:
        f.write(svg)
    print("class diagram", width, height)
    return path


def oval(cx, cy, rx, ry, title, code):
    return "\n".join(
        [
            f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="#ffffff" stroke="#1f2933" stroke-width="1.7"/>',
            f'<text x="{cx}" y="{cy - 2}" text-anchor="middle" font-family="Segoe UI" font-size="15" font-weight="700" fill="#111">{esc(title)}</text>',
            f'<text x="{cx}" y="{cy + 16}" text-anchor="middle" font-family="Segoe UI" font-size="12" fill="#52606d">{esc(code)}</text>',
        ]
    )


def use_case_diagram_svg():
    items = [
        ("UC-B1", "Register as Buyer"),
        ("UC-B2", "Log In"),
        ("UC-B3", "Browse Marketplace"),
        ("UC-B4", "View Listing Details"),
        ("UC-B5", "Make an Offer"),
        ("UC-B6", "Request to Borrow"),
        ("UC-B7", "Claim a Giveaway"),
        ("UC-B8", "Chat with Seller"),
        ("UC-B9", "Manage My Deals"),
        ("UC-B10", "Update Profile"),
        ("UC-B11", "View Notifications"),
        ("UC-B12", "View Deal History"),
        ("UC-B13", "Rate a Seller"),
        ("UC-B14", "Report a Listing"),
    ]
    extends = [
        ("UC-B4", "UC-B3", "buyer selects a listing"),
        ("UC-B5", "UC-B4", "type = Sell and Live"),
        ("UC-B6", "UC-B4", "type = Lend and Live"),
        ("UC-B7", "UC-B4", "type = Giveaway and Live"),
        ("UC-B8", "UC-B4", "opens chat from the listing"),
        ("UC-B14", "UC-B4", "reports the listing"),
        ("UC-B4", "UC-B9", "reopens a deal"),
        ("UC-B8", "UC-B9", "opens chat from My Deals"),
        ("UC-B13", "UC-B9", "prompt after the deal ends"),
        ("UC-B13", "UC-B12", "rates from history"),
    ]

    spacing = 78
    top = 168
    cx = 470
    rx = 128
    ry = 30
    centers = {}
    for i, (code, _title) in enumerate(items):
        centers[code] = (cx, top + i * spacing)

    last_y = top + (len(items) - 1) * spacing
    W, H = 1680, last_y + 90
    parts = [
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">',
        f'<rect width="{W}" height="{H}" fill="#ffffff"/>',
        '<text x="36" y="34" font-family="Segoe UI" font-size="22" font-weight="700" fill="#111">Buyer use cases — fragment for the group use-case diagram</text>',
        '<text x="36" y="56" font-family="Segoe UI" font-size="13" fill="#333">Solid lines: the Buyer initiates the use case. Dashed arrows: &lt;&lt;extend&gt;&gt;, pointing at the base use case. Log In is a precondition of the later use cases, not an include.</text>',
    ]

    bound_l, bound_r = 250, 980
    bound_t, bound_b = 84, last_y + 48
    parts.append(
        f'<rect x="{bound_l}" y="{bound_t}" width="{bound_r - bound_l}" height="{bound_b - bound_t}" '
        f'rx="8" fill="#fcfcfd" stroke="#1f2933" stroke-width="1.8"/>'
    )
    parts.append(
        '<text x="615" y="106" text-anchor="middle" font-family="Segoe UI" font-size="15" font-weight="700" fill="#111">HKUST Marketplace</text>'
    )

    ax, ay = 120, (bound_t + bound_b) / 2
    parts.append(f'<circle cx="{ax}" cy="{ay - 78}" r="16" fill="#fff" stroke="#1f2933" stroke-width="2"/>')
    parts.append(f'<line x1="{ax}" y1="{ay - 62}" x2="{ax}" y2="{ay - 16}" stroke="#1f2933" stroke-width="2"/>')
    parts.append(f'<line x1="{ax - 24}" y1="{ay - 42}" x2="{ax + 24}" y2="{ay - 42}" stroke="#1f2933" stroke-width="2"/>')
    parts.append(f'<line x1="{ax}" y1="{ay - 16}" x2="{ax - 20}" y2="{ay + 22}" stroke="#1f2933" stroke-width="2"/>')
    parts.append(f'<line x1="{ax}" y1="{ay - 16}" x2="{ax + 20}" y2="{ay + 22}" stroke="#1f2933" stroke-width="2"/>')
    parts.append(
        f'<text x="{ax}" y="{ay + 46}" text-anchor="middle" font-family="Segoe UI" font-size="16" font-weight="700">Buyer</text>'
    )

    # Actor associations under the ovals, stopping at the left rim so they do not cross ovals.
    hand = (ax + 24, ay - 42)
    for code, (ocx, ocy) in centers.items():
        parts.append(polyline([hand, (ocx - rx, ocy)], width=1.05))

    for code, title in items:
        ocx, ocy = centers[code]
        parts.append(oval(ocx, ocy, rx, ry, title, code))

    # Extend arrows travel in the channel to the right of the column.
    lane_of = {}
    for i, (src, dst, _cond) in enumerate(extends):
        lane_of[(src, dst)] = i
    for src, dst, _cond in extends:
        lane = lane_of[(src, dst)]
        x1, y1 = centers[src]
        x2, y2 = centers[dst]
        channel = cx + rx + 36 + (lane % 5) * 14
        p_src = (x1 + rx, y1)
        p_dst = (x2 + rx, y2)
        parts.append(polyline([p_src, (channel, y1), (channel, y2), p_dst], dashed=True, width=1.25))
        # Arrow at the base use case, coming in from the right.
        parts.append(arrow_head(p_dst, (channel, y2), hollow=True, size=11))

    # Condition table
    tx = 1020
    parts.append(
        f'<text x="{tx}" y="110" font-family="Segoe UI" font-size="15" font-weight="700" fill="#111">&lt;&lt;extend&gt;&gt; conditions</text>'
    )
    headers = ("Extending use case", "Base use case", "When")
    colw = (210, 180, 230)
    y = 132
    x = tx
    for i, h in enumerate(headers):
        parts.append(
            f'<text x="{x}" y="{y}" font-family="Segoe UI" font-size="12" font-weight="700" fill="#111">{esc(h)}</text>'
        )
        x += colw[i]
    parts.append(f'<line x1="{tx}" y1="{y + 6}" x2="{tx + sum(colw)}" y2="{y + 6}" stroke="#1f2933" stroke-width="1"/>')
    name = {code: title for code, title in items}
    y = 156
    for src, dst, cond in extends:
        vals = (name[src], name[dst], cond)
        x = tx
        for i, val in enumerate(vals):
            parts.append(
                f'<text x="{x}" y="{y}" font-family="Segoe UI" font-size="12" fill="#1b1b1b">{esc(val)}</text>'
            )
            x += colw[i]
        y += 22

    note_y = y + 18
    parts.append(
        f'<text x="{tx}" y="{note_y}" font-family="Segoe UI" font-size="12" fill="#333">Search, filter, and sort are steps inside</text>'
    )
    parts.append(
        f'<text x="{tx}" y="{note_y + 18}" font-family="Segoe UI" font-size="12" fill="#333">Browse Marketplace, not separate use cases.</text>'
    )
    parts.append(
        f'<text x="{tx}" y="{note_y + 40}" font-family="Segoe UI" font-size="12" fill="#333">Seller and Admin use cases are added by</text>'
    )
    parts.append(
        f'<text x="{tx}" y="{note_y + 58}" font-family="Segoe UI" font-size="12" fill="#333">the other members on this same diagram.</text>'
    )

    parts.append("</svg>")
    path = os.path.join(OUT, "buyer-use-case-diagram.svg")
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(parts))
    print("use case diagram", W, H)
    return path


def svg_to_png(svg_path, png_path, zoom=1.0):
    import pymupdf

    doc = pymupdf.open(svg_path)
    page = doc[0]
    pix = page.get_pixmap(matrix=pymupdf.Matrix(zoom, zoom), alpha=False)
    pix.save(png_path)
    doc.close()
    print("wrote", png_path, pix.width, pix.height)


if __name__ == "__main__":
    class_svg = class_diagram_svg()
    uc_svg = use_case_diagram_svg()
    svg_to_png(class_svg, os.path.join(OUT, "class-diagram.png"), zoom=1.15)
    svg_to_png(uc_svg, os.path.join(OUT, "buyer-use-case-diagram.png"), zoom=1.35)
