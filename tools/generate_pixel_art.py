import os
import math
from PIL import Image, ImageDraw

ROOT = r"e:\cursorProject\mc-storage-wars\src\shell\resources\assets\storagewars\textures"
GUI_DIR = os.path.join(ROOT, "gui")
PORTRAIT_DIR = os.path.join(GUI_DIR, "portraits")
ITEM_DIR = os.path.join(ROOT, "item")
os.makedirs(PORTRAIT_DIR, exist_ok=True)
os.makedirs(ITEM_DIR, exist_ok=True)

def rgba(hex_col, a=255):
    if isinstance(hex_col, tuple):
        return hex_col if len(hex_col) == 4 else (*hex_col, a)
    h = hex_col.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)

def px(img, x, y, col, a=255):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((int(x), int(y)), rgba(col, a))

def rect(img, x0, y0, x1, y1, col, a=255):
    c = rgba(col, a)
    for y in range(int(y0), int(y1) + 1):
        for x in range(int(x0), int(x1) + 1):
            if 0 <= x < img.width and 0 <= y < img.height:
                img.putpixel((x, y), c)

def draw_9slice_panel(atlas, ox, oy, w, h, bg, outer_dark, edge_mid, edge_hi, edge_lo, rivet, inner_groove=None):
    # Base fill
    rect(atlas, ox + 1, oy + 1, ox + w - 2, oy + h - 2, bg)
    # Outer dark chamfered outline
    rect(atlas, ox + 1, oy, ox + w - 2, oy, outer_dark)
    rect(atlas, ox + 1, oy + h - 1, ox + w - 2, oy + h - 1, outer_dark)
    rect(atlas, ox, oy + 1, ox, oy + h - 2, outer_dark)
    rect(atlas, ox + w - 1, oy + 1, ox + w - 1, oy + h - 2, outer_dark)
    # 2px beveled trim ring
    rect(atlas, ox + 2, oy + 1, ox + w - 3, oy + 1, edge_hi)
    rect(atlas, ox + 1, oy + 2, ox + 1, oy + h - 3, edge_hi)
    rect(atlas, ox + 2, oy + h - 2, ox + w - 3, oy + h - 2, edge_lo)
    rect(atlas, ox + w - 2, oy + 2, ox + w - 2, oy + h - 3, edge_lo)
    rect(atlas, ox + 2, oy + 2, ox + w - 3, oy + 2, edge_mid)
    rect(atlas, ox + 2, oy + h - 3, ox + w - 3, oy + h - 3, edge_mid)
    rect(atlas, ox + 2, oy + 2, ox + 2, oy + h - 3, edge_mid)
    rect(atlas, ox + w - 3, oy + 2, ox + w - 3, oy + h - 3, edge_mid)
    if inner_groove:
        rect(atlas, ox + 3, oy + 3, ox + w - 4, oy + 3, inner_groove)
        rect(atlas, ox + 3, oy + 3, ox + 3, oy + h - 4, inner_groove)
    # Corner brass brackets & rivets (5x5 ornate corner pieces)
    for cx, cy, sx, sy in [(ox + 1, oy + 1, 1, 1), (ox + w - 2, oy + 1, -1, 1),
                           (ox + 1, oy + h - 2, 1, -1), (ox + w - 2, oy + h - 2, -1, -1)]:
        for i in range(4):
            px(atlas, cx + sx * i, cy, edge_hi)
            px(atlas, cx, cy + sy * i, edge_hi)
        px(atlas, cx + sx, cy + sy, rivet)
        px(atlas, cx + sx * 2, cy + sy, edge_mid)
        px(atlas, cx + sx, cy + sy * 2, edge_mid)

def draw_button_states(atlas, bx, base_y, pal):
    # pal: (top_hi, body_top, body_bot, bot_sh, border_dark, corner_accent)
    for st_idx, shift in enumerate([0, 1, 2, 3]): # 0=normal,1=hover,2=pressed,3=disabled
        oy = base_y + st_idx * 18
        w, h = 48, 18
        if shift == 3:
            c_out, c_hi, c_t, c_b, c_lo, c_acc = "#12151B", "#39404F", "#282D38", "#1F232C", "#161920", "#4A5263"
        elif shift == 2:
            c_out, c_hi, c_t, c_b, c_lo, c_acc = pal[4], pal[3], pal[2], pal[1], pal[0], pal[5]
        elif shift == 1:
            c_out, c_hi, c_t, c_b, c_lo, c_acc = pal[4], "#FFF6C8", pal[0], pal[1], pal[3], "#FFFFFF"
        else:
            c_out, c_hi, c_t, c_b, c_lo, c_acc = pal[4], pal[0], pal[1], pal[2], pal[3], pal[5]

        # Outer chamfered frame
        rect(atlas, bx + 1, oy, bx + w - 2, oy, c_out)
        rect(atlas, bx + 1, oy + h - 1, bx + w - 2, oy + h - 1, c_out)
        rect(atlas, bx, oy + 1, bx, oy + h - 2, c_out)
        rect(atlas, bx + w - 1, oy + 1, bx + w - 1, oy + h - 2, c_out)

        # Vertical gradient body
        for yy in range(2, h - 2):
            t = (yy - 2) / max(1, h - 5)
            r0, g0, b0, _ = rgba(c_t)
            r1, g1, b1, _ = rgba(c_b)
            col = (int(r0 + (r1 - r0) * t), int(g0 + (g1 - g0) * t), int(b0 + (b1 - b0) * t), 255)
            rect(atlas, bx + 2, oy + yy, bx + w - 3, oy + yy, col)

        # Bevel highlight & shadow
        rect(atlas, bx + 2, oy + 1, bx + w - 3, oy + 1, c_hi)
        rect(atlas, bx + 1, oy + 2, bx + 1, oy + h - 3, c_hi if shift != 2 else c_lo)
        rect(atlas, bx + 2, oy + h - 2, bx + w - 3, oy + h - 2, c_lo)
        rect(atlas, bx + w - 2, oy + 2, bx + w - 2, oy + h - 3, c_lo)
        # Corner sparkle dots
        px(atlas, bx + 2, oy + 2, c_acc)
        px(atlas, bx + w - 3, oy + 2, c_acc)
        px(atlas, bx + 2, oy + h - 3, c_lo)
        px(atlas, bx + w - 3, oy + h - 3, c_lo)

def build_ui_atlas():
    atlas = Image.new("RGBA", (256, 256), (0, 0, 0, 0))

    # 1. Panels (y=0..47)
    # Brass & Dark Walnut (Host Console)
    draw_9slice_panel(atlas, 0, 0, 48, 48, "#15121A", "#09070C", "#B08238", "#F7D372", "#6A471B", "#FFF1A8", "#0E0B12")
    # Emerald & Armored Steel (Auction / Pawn)
    draw_9slice_panel(atlas, 48, 0, 48, 48, "#10161F", "#070A0F", "#2D9B72", "#6BF0B4", "#174E3E", "#C4FFE3", "#0B1017")
    # Warm Sepia Dossier Card
    draw_9slice_panel(atlas, 96, 0, 48, 48, "#1E1916", "#0D0A09", "#7C6344", "#CFA974", "#473725", "#FFE5B4", "#16120F")
    # Subtle ruled paper lines inside Dossier center
    for ry in range(10, 40, 6):
        rect(atlas, 101, ry, 138, ry, "#251F1A")
    # Dark Slate Slot Card
    draw_9slice_panel(atlas, 144, 0, 48, 48, "#191E2A", "#0B0E14", "#46526E", "#7C8EB6", "#272E3F", "#B6C7E8", "#131722")
    # Crimson PK / Alert Frame
    draw_9slice_panel(atlas, 192, 0, 48, 48, "#1D1116", "#0B0608", "#B33949", "#FF7582", "#591A24", "#FFC4CA", "#140B0F")

    # 2. Five Button Skins (y=48..119)
    draw_button_states(atlas, 0, 48, ("#FFE27A", "#D99928", "#9B6215", "#5C3609", "#241304", "#FFF5C0"))     # Brass Gold
    draw_button_states(atlas, 48, 48, ("#79F7B4", "#289E68", "#186C48", "#0D402B", "#071E14", "#C4FFE2"))    # Emerald
    draw_button_states(atlas, 96, 48, ("#FF828C", "#BA3344", "#821F2D", "#4A0F19", "#1F060A", "#FFC4CA"))    # Crimson
    draw_button_states(atlas, 144, 48, ("#D99EFF", "#8747BD", "#5C2B87", "#361754", "#160824", "#F0D4FF"))   # Amethyst
    draw_button_states(atlas, 192, 48, ("#8EA0BF", "#434F69", "#2B3447", "#19202D", "#0B0E15", "#CBD8ED"))   # Slate

    # 3. 16x16 Pixel Icons (y=128)
    # 0: Small Gavel
    rect(atlas, 4, 130, 10, 134, "#B87430")
    rect(atlas, 5, 131, 9, 133, "#E59D4B")
    rect(atlas, 4, 130, 4, 134, "#FFE073")
    rect(atlas, 10, 130, 10, 134, "#FFE073")
    for i in range(7):
        px(atlas, 7 + i, 135 + i, "#6B3C1B")
        px(atlas, 8 + i, 135 + i, "#8F5328")
    # 16: Coin Stack
    for cy, w in [(140, 7), (138, 7), (136, 6), (134, 6), (132, 5)]:
        ox = 16 + (16 - w) // 2
        rect(atlas, ox, cy, ox + w - 1, cy + 1, "#D6941E")
        rect(atlas, ox + 1, cy, ox + w - 2, cy, "#FFE76B")
    # 32: Peek Eye
    rect(atlas, 35, 134, 44, 137, "#E8D5FF")
    rect(atlas, 34, 135, 45, 136, "#FFFFFF")
    rect(atlas, 38, 134, 41, 137, "#9D4EDD")
    rect(atlas, 39, 135, 40, 136, "#240046")
    px(atlas, 39, 134, "#FFFFFF")
    # 48: Pawn Balance Scale
    rect(atlas, 55, 130, 56, 141, "#D49B38")
    rect(atlas, 52, 141, 59, 142, "#9B681C")
    rect(atlas, 50, 131, 61, 132, "#FFE07D")
    px(atlas, 50, 133, "#AAB7CC"); px(atlas, 51, 134, "#AAB7CC"); px(atlas, 49, 134, "#AAB7CC")
    rect(atlas, 49, 135, 52, 136, "#E3AC44")
    px(atlas, 61, 133, "#AAB7CC"); px(atlas, 60, 134, "#AAB7CC"); px(atlas, 62, 134, "#AAB7CC")
    rect(atlas, 59, 135, 62, 136, "#E3AC44")
    # 64: Crossed Swords
    for i in range(9):
        px(atlas, 67 + i, 130 + i, "#E2E8F0")
        px(atlas, 75 - i, 130 + i, "#CBD5E1")
    for i in range(3):
        px(atlas, 67 + i, 139 - i, "#D97706")
        px(atlas, 75 - i, 139 - i, "#D97706")
    # 80: Brass Padlock
    rect(atlas, 85, 130, 90, 134, "#94A3B8")
    rect(atlas, 86, 131, 89, 134, (0, 0, 0, 0))
    rect(atlas, 84, 135, 91, 141, "#D99B26")
    rect(atlas, 85, 135, 90, 136, "#FFE27A")
    px(atlas, 87, 137, "#241605"); px(atlas, 88, 137, "#241605"); px(atlas, 87, 138, "#241605")
    # 96: Compass
    rect(atlas, 99, 130, 108, 139, "#D49B38")
    rect(atlas, 100, 131, 107, 138, "#1E293B")
    px(atlas, 104, 133, "#EF4444"); px(atlas, 105, 132, "#EF4444")
    px(atlas, 103, 135, "#38BDF8"); px(atlas, 102, 136, "#38BDF8")
    px(atlas, 104, 134, "#FFFFFF")
    # 112: Radar / Magnifier
    rect(atlas, 114, 130, 121, 137, "#64748B")
    rect(atlas, 115, 131, 120, 136, "#38BDF8")
    px(atlas, 116, 132, "#E0F2FE")
    for i in range(4): px(atlas, 121 + i, 137 + i, "#A16207")
    # 128: Crown Trophy
    rect(atlas, 130, 138, 141, 140, "#F59E0B")
    rect(atlas, 131, 135, 140, 138, "#FBBF24")
    px(atlas, 131, 133, "#FDE047"); px(atlas, 135, 132, "#FDE047"); px(atlas, 136, 132, "#FDE047"); px(atlas, 140, 133, "#FDE047")
    px(atlas, 135, 136, "#EF4444"); px(atlas, 133, 136, "#38BDF8"); px(atlas, 138, 136, "#38BDF8")

    # 4. Large 32x32 Hero Gavel (0, 144) for animated Auction Hammer Strike!
    # Head tilted cleanly at slight rest angle, handle going bottom-right
    rect(atlas, 6, 150, 19, 159, "#5C3317")
    rect(atlas, 7, 151, 18, 158, "#9C5A25")
    rect(atlas, 8, 152, 17, 154, "#C77D3B")
    rect(atlas, 6, 150, 7, 159, "#F6C95E") # left brass band
    rect(atlas, 18, 150, 19, 159, "#F6C95E") # right brass band
    px(atlas, 7, 152, "#FFF5B8"); px(atlas, 18, 152, "#FFF5B8")
    for i in range(14):
        rect(atlas, 13 + i, 159 + i, 15 + i, 160 + i, "#6B3B1A")
        px(atlas, 14 + i, 159 + i, "#A96331")
    rect(atlas, 25, 171, 28, 174, "#F6C95E")

    # Sparkle Stars (32..95, y=144) 4 frames of 16x16
    frames = [
        [(8,8)],
        [(8,8),(8,6),(8,10),(6,8),(10,8)],
        [(8,8),(8,5),(8,11),(5,8),(11,8),(7,7),(9,7),(7,9),(9,9)],
        [(8,4),(8,12),(4,8),(12,8),(6,6),(10,10),(10,6),(6,10)]
    ]
    for fi, pts in enumerate(frames):
        ox = 32 + fi * 16
        for dx, dy in pts:
            px(atlas, ox + dx, 144 + dy, "#FFF3A1" if (dx + dy) % 2 == 0 else "#FFBE3B")

    atlas.save(os.path.join(GUI_DIR, "ui_atlas.png"))
    print("Saved ui_atlas.png")


def make_portrait(pid, bg1, bg2, draw_fn):
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 255))
    # Subtle radial-ish dithered portrait backdrop + dark vignette border
    c1, c2 = rgba(bg1), rgba(bg2)
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 15.5, y - 13.5) / 22.0
            t = min(1.0, max(0.0, d))
            r = int(c1[0] * (1 - t) + c2[0] * t)
            g = int(c1[1] * (1 - t) + c2[1] * t)
            b = int(c1[2] * (1 - t) + c2[2] * t)
            if x == 0 or y == 0 or x == 31 or y == 31:
                r, g, b = r // 2, g // 2, b // 2
            img.putpixel((x, y), (r, g, b, 255))
    draw_fn(img)
    img.save(os.path.join(PORTRAIT_DIR, f"{pid}.png"))

def draw_head_base(img, skin="#F2C29B", shadow="#C98F6B", hair="#3B271D", eye="#1E1A24", shirt="#4A5568", collar="#E2E8F0"):
    # Rounded Shaded Shoulders & Torso with dark chromatic outline
    s_dark = (max(0, rgba(shirt)[0] - 42), max(0, rgba(shirt)[1] - 42), max(0, rgba(shirt)[2] - 42), 255)
    s_hi = (min(255, rgba(shirt)[0] + 24), min(255, rgba(shirt)[1] + 24), min(255, rgba(shirt)[2] + 24), 255)
    rect(img, 7, 23, 24, 31, "#18141E")
    rect(img, 6, 25, 25, 31, "#18141E")
    rect(img, 8, 24, 23, 31, shirt)
    rect(img, 7, 25, 24, 31, shirt)
    rect(img, 8, 24, 23, 24, s_hi)
    rect(img, 8, 26, 9, 31, s_dark)
    rect(img, 22, 26, 23, 31, s_dark)
    # Neck
    rect(img, 12, 20, 19, 24, "#18141E")
    rect(img, 13, 20, 18, 23, shadow)
    rect(img, 14, 21, 17, 23, skin)
    if collar:
        rect(img, 12, 23, 14, 26, collar)
        rect(img, 17, 23, 19, 26, collar)
    # Rounded Head silhouette (never erase background pixels!)
    rect(img, 10, 8, 21, 20, "#1E161A")
    rect(img, 9, 9, 22, 19, "#1E161A")
    rect(img, 10, 9, 21, 19, skin)
    rect(img, 10, 18, 21, 19, shadow)
    px(img, 10, 19, "#1E161A"); px(img, 21, 19, "#1E161A")
    px(img, 10, 9, shadow); px(img, 21, 9, shadow)
    # Ears
    rect(img, 8, 13, 9, 15, "#1E161A"); px(img, 9, 14, skin); px(img, 9, 15, shadow)
    rect(img, 22, 13, 23, 15, "#1E161A"); px(img, 22, 14, skin); px(img, 22, 15, shadow)
    # Eyes + whites + specular glint
    rect(img, 12, 14, 13, 15, eye); px(img, 11, 14, "#FFFFFF"); px(img, 12, 14, "#FFFFFF")
    rect(img, 18, 14, 19, 15, eye); px(img, 20, 14, "#FFFFFF"); px(img, 18, 14, "#FFFFFF")
    # Hair cap
    if hair:
        rect(img, 9, 6, 22, 10, hair)
        rect(img, 10, 5, 21, 7, hair)
        px(img, 10, 10, hair); px(img, 21, 10, hair)
        px(img, 9, 11, hair); px(img, 22, 11, hair)

def build_all_portraits():
    # 1. butcher: bloody apron + cleaver + stern brow
    def p_butcher(img):
        draw_head_base(img, skin="#E5A985", shadow="#B57554", hair="#2C2220", shirt="#D8D4D0", collar=None)
        rect(img, 11, 24, 20, 31, "#EAE6E1") # apron
        px(img, 12, 26, "#A61C24"); px(img, 13, 27, "#B91C1C"); px(img, 18, 28, "#991B1B") # blood flecks
        rect(img, 11, 12, 14, 12, "#241918"); rect(img, 17, 12, 20, 12, "#241918") # brows
        rect(img, 13, 17, 18, 18, "#3D2B24") # mustache
        # Cleaver held on right
        rect(img, 24, 12, 28, 20, "#CBD5E1"); rect(img, 24, 12, 24, 20, "#FFFFFF"); px(img, 27, 13, "#DC2626")
        rect(img, 25, 21, 27, 26, "#6B3B1A")
    make_portrait("butcher", "#4A1C1C", "#190B0C", p_butcher)

    # 2. adventurer: fedora hat + teal scarf + torch warm light
    def p_adv(img):
        draw_head_base(img, skin="#F2C29B", shadow="#C48962", hair="#543824", shirt="#2E6B4E", collar="#D97706")
        rect(img, 11, 22, 20, 25, "#D97706"); rect(img, 18, 24, 20, 29, "#B45309") # explorer scarf
        rect(img, 6, 8, 25, 9, "#784421"); rect(img, 10, 4, 21, 8, "#965A2C"); rect(img, 10, 7, 21, 7, "#D97706") # hat
        rect(img, 14, 17, 17, 17, "#8C5239") # smirk
    make_portrait("adventurer", "#204A38", "#0C1E17", p_adv)

    # 3. pet_shop: warm hoodie with cat ears + tiny orange kitty perched on shoulder
    def p_pet(img):
        draw_head_base(img, skin="#FFE0C4", shadow="#DBA988", hair="#F59E0B", shirt="#F97316", collar="#FEF3C7")
        px(img, 10, 5, "#D97706"); px(img, 11, 4, "#F59E0B"); px(img, 21, 5, "#D97706"); px(img, 20, 4, "#F59E0B") # cat-ear headband
        rect(img, 12, 16, 13, 16, "#FDA4AF"); rect(img, 18, 16, 19, 16, "#FDA4AF") # blush
        # Little puppy/kitten on right shoulder
        rect(img, 22, 19, 27, 24, "#FCD34D"); px(img, 22, 18, "#D97706"); px(img, 27, 18, "#D97706")
        px(img, 23, 21, "#1E293B"); px(img, 26, 21, "#1E293B"); px(img, 24, 22, "#EF4444")
    make_portrait("pet_shop", "#5E4315", "#1F1607", p_pet)

    # 4. magician: purple top hat + glowing monocle + cape
    def p_mag(img):
        draw_head_base(img, skin="#F7D3B5", shadow="#C49A82", hair="#2E1065", shirt="#4C1D95", collar="#C084FC")
        rect(img, 6, 8, 25, 9, "#3B0764"); rect(img, 10, 2, 21, 8, "#581C87"); rect(img, 10, 7, 21, 7, "#FACC15") # top hat
        # Monocle
        rect(img, 17, 13, 20, 16, "#FDE047"); px(img, 18, 14, "#38BDF8"); px(img, 19, 15, "#BAE6FD")
        px(img, 20, 17, "#FACC15"); px(img, 20, 18, "#FACC15")
        # Sparkle wand tip
        px(img, 5, 16, "#E879F9"); px(img, 6, 15, "#FFFFFF"); px(img, 5, 14, "#E879F9"); px(img, 4, 15, "#E879F9")
    make_portrait("magician", "#431D66", "#160824", p_mag)

    # 5. angler: wide straw hat + blue vest + fish hook/rod
    def p_ang(img):
        draw_head_base(img, skin="#E5AD84", shadow="#B57A54", hair="#475569", shirt="#0284C7", collar="#7DD3FC")
        rect(img, 5, 8, 26, 9, "#EAB308"); rect(img, 9, 5, 22, 8, "#FACC15"); rect(img, 9, 7, 22, 7, "#0369A1")
        rect(img, 13, 17, 18, 18, "#64748B") # weathered beard stubble
        rect(img, 14, 18, 17, 19, "#94A3B8")
        for i in range(10): px(img, 27 - i // 3, 12 + i, "#A16207")
        px(img, 26, 22, "#38BDF8"); px(img, 27, 23, "#E0F2FE")
    make_portrait("angler", "#154866", "#071A26", p_ang)

    # 6. miner: yellow helmet + glowing headlamp + soot smudges
    def p_min(img):
        draw_head_base(img, skin="#DFAC88", shadow="#AD7758", hair="#334155", shirt="#1E293B", collar="#64748B")
        rect(img, 9, 5, 22, 10, "#FACC15"); rect(img, 8, 9, 23, 10, "#CA8A04") # hard hat
        rect(img, 14, 6, 17, 8, "#FEF08A"); rect(img, 15, 7, 16, 7, "#FFFFFF") # lamp
        px(img, 11, 16, "#475569"); px(img, 20, 17, "#475569") # soot
        rect(img, 24, 16, 28, 17, "#2DD4BF"); rect(img, 26, 18, 26, 27, "#78350F") # diamond pickaxe
    make_portrait("miner", "#134E4A", "#071E1D", p_min)

    # 7. antique_dealer: fancy gold-rimmed sunglasses + crimson coat + sly grin
    def p_ant(img):
        draw_head_base(img, skin="#F2C8A2", shadow="#C4926B", hair="#1F2937", shirt="#7F1D1D", collar="#FBBF24")
        rect(img, 11, 13, 14, 15, "#F59E0B"); rect(img, 17, 13, 20, 15, "#F59E0B")
        px(img, 12, 14, "#1E293B"); px(img, 13, 14, "#38BDF8"); px(img, 18, 14, "#1E293B"); px(img, 19, 14, "#38BDF8")
        rect(img, 15, 14, 16, 14, "#FDE047") # bridge
        rect(img, 13, 17, 18, 17, "#7C2D12")
    make_portrait("antique_dealer", "#593D10", "#1E1404", p_ant)

    # 8. alchemist: magenta wild hair + glowing cyan/pink goggles + potion flask
    def p_alc(img):
        draw_head_base(img, skin="#F5CDB8", shadow="#C7927D", hair="#BE185D", shirt="#4A044E", collar="#F472B6")
        rect(img, 8, 7, 23, 11, "#DB2777")
        rect(img, 10, 12, 14, 15, "#475569"); rect(img, 17, 12, 21, 15, "#475569") # goggles
        rect(img, 11, 13, 13, 14, "#22D3EE"); rect(img, 18, 13, 20, 14, "#F472B6")
        # Glowing bottle
        rect(img, 24, 21, 27, 25, "#38BDF8"); rect(img, 25, 19, 26, 20, "#CBD5E1"); px(img, 25, 23, "#E879F9")
    make_portrait("alchemist", "#591544", "#1F0718", p_alc)

    # 9. blacksmith: beard + leather apron + glowing furnace spark & hammer
    def p_blk(img):
        draw_head_base(img, skin="#D99B75", shadow="#A66B49", hair="#3E2723", shirt="#78350F", collar="#475569")
        rect(img, 10, 16, 21, 21, "#271C19") # heavy beard
        rect(img, 12, 17, 19, 19, "#3E2723")
        rect(img, 10, 10, 21, 11, "#B91C1C") # headband
        rect(img, 24, 15, 28, 18, "#64748B"); rect(img, 26, 19, 26, 27, "#78350F") # hammer
        px(img, 5, 22, "#F97316"); px(img, 6, 18, "#FACC15")
    make_portrait("blacksmith", "#3E2723", "#140D0B", p_blk)

    # 10. gambler: tilted fedora + poker dice + red tie
    def p_gam(img):
        draw_head_base(img, skin="#F2C8A5", shadow="#BF8D69", hair="#111827", shirt="#1E293B", collar="#FFFFFF")
        rect(img, 15, 23, 16, 29, "#DC2626") # tie
        rect(img, 7, 8, 24, 9, "#1F2937"); rect(img, 10, 5, 21, 8, "#374151"); rect(img, 10, 7, 21, 7, "#EF4444")
        # Floating die on left
        rect(img, 3, 18, 7, 22, "#FFFFFF"); px(img, 4, 19, "#DC2626"); px(img, 6, 21, "#DC2626")
    make_portrait("gambler", "#59152B", "#1C060E", p_gam)

    # 11. assassin: dark cowl hood + glowing cyan eyes + crimson scarf mask
    def p_ass(img):
        draw_head_base(img, skin="#475569", shadow="#1E293B", hair=None, shirt="#0F172A", collar=None)
        rect(img, 8, 6, 23, 21, "#1E293B")
        rect(img, 10, 11, 21, 16, "#0F172A") # deep shadow face
        rect(img, 12, 13, 13, 14, "#38BDF8"); rect(img, 18, 13, 19, 14, "#38BDF8") # glowing slit eyes
        rect(img, 10, 16, 21, 21, "#881337") # crimson face wrap
        for i in range(8): px(img, 24 + i // 2, 23 - i, "#E2E8F0") # blade
    make_portrait("assassin", "#1E293B", "#090D16", p_ass)

    # 12. collector: round glasses + quirky green beret + stacked gold & emerald glints
    def p_col(img):
        draw_head_base(img, skin="#F5CCA6", shadow="#C4966F", hair="#713F12", shirt="#365314", collar="#D9F99D")
        rect(img, 9, 5, 22, 9, "#4D7C0F"); px(img, 15, 4, "#84CC16") # beret
        # Big round specs
        rect(img, 10, 12, 14, 16, "#FACC15"); rect(img, 17, 12, 21, 16, "#FACC15")
        rect(img, 11, 13, 13, 15, "#E0F2FE"); rect(img, 18, 13, 20, 15, "#E0F2FE")
        px(img, 12, 14, "#1E293B"); px(img, 19, 14, "#1E293B")
        px(img, 15, 14, "#FACC15"); px(img, 16, 14, "#FACC15")
        # Emerald & gold apple glint
        rect(img, 24, 21, 27, 25, "#10B981"); px(img, 25, 22, "#A7F3D0")
    make_portrait("collector", "#264718", "#0C1A07", p_col)

    print("Saved 12 portraits")

def build_items():
    # 1. Host Tablet (Brass-bezel slate tablet showing golden warehouse icon)
    t = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rect(t, 2, 1, 13, 14, "#3B2810")
    rect(t, 3, 2, 12, 13, "#F5B841")
    rect(t, 4, 3, 11, 12, "#131926")
    rect(t, 5, 5, 10, 6, "#FFE073")
    rect(t, 5, 8, 9, 8, "#38BDF8")
    rect(t, 5, 10, 10, 10, "#4ADE80")
    px(t, 7, 13, "#FFF3B8")
    t.save(os.path.join(ITEM_DIR, "host_tablet.png"))

    # 2. Lot Wand (Gavel-topped brass surveyor wand)
    w = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for i in range(9):
        px(w, 2 + i, 13 - i, "#6B3B1A")
        px(w, 3 + i, 13 - i, "#9C5A25")
    rect(w, 8, 2, 13, 6, "#D97706")
    rect(w, 9, 3, 12, 5, "#FFE066")
    px(w, 12, 2, "#38BDF8"); px(w, 13, 3, "#BAE6FD")
    w.save(os.path.join(ITEM_DIR, "lot_wand.png"))

    # 3. Cash Checks ($100 emerald, $300 sapphire, $500 royal gold)
    for fname, c_rim, c_bg, c_hi in [
        ("cash_100.png", "#15803D", "#22C55E", "#DCFCE7"),
        ("cash_300.png", "#0369A1", "#38BDF8", "#E0F2FE"),
        ("cash_500.png", "#B45309", "#FACC15", "#FEF9C3"),
    ]:
        c = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        rect(c, 1, 4, 14, 11, "#18181B")
        rect(c, 2, 5, 13, 10, c_rim)
        rect(c, 3, 6, 12, 9, c_bg)
        rect(c, 6, 6, 9, 9, c_hi)
        px(c, 7, 7, c_rim); px(c, 8, 8, c_rim)
        px(c, 3, 5, "#FFFFFF"); px(c, 12, 10, "#FFFFFF")
        c.save(os.path.join(ITEM_DIR, fname))
    print("Saved 5 upgraded item textures")

if __name__ == "__main__":
    build_ui_atlas()
    build_all_portraits()
    build_items()
