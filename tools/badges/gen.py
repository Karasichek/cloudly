#!/usr/bin/env python3
"""Render the README badges as Material 3 tonal SVGs (dark and light).

Usage: python3 tools/badges/gen.py
The version comes from app/build.gradle.kts, the download count from the
GitHub API when gh is available (otherwise the current badge is kept).
"""
import os
import re
import subprocess
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "docs", "badges")
FONT = "'Google Sans Flex','Google Sans','Segoe UI',Roboto,Helvetica,Arial,sans-serif"

ICONS = {
    "tag": ("0 -960 960 960", "m360-320-33 131q-3 13-13 21t-24 8q-19 0-31-15t-7-33l28-112H171q-20 0-32-15.5t-7-34.5q3-14 14-22t25-8h129l40-160H231q-20 0-32-15.5t-7-34.5q3-14 14-22t25-8h129l33-131q3-13 13-21t24-8q19 0 31 15t7 33l-28 112h160l33-131q3-13 13-21t24-8q19 0 31 15t7 33l-28 112h109q20 0 32 15.5t7 34.5q-3 14-14 22t-25 8H660l-40 160h109q20 0 32 15.5t7 34.5q-3 14-14 22t-25 8H600l-33 131q-3 13-13 21t-24 8q-19 0-31-15t-7-33l28-112H360Zm20-80h160l40-160H420l-40 160Z"),
    "download": ("0 -960 960 960", "M465-339.5q-7-2.5-13-8.5L308-492q-12-12-11.5-28t11.5-28q12-12 28.5-12.5T365-549l75 75v-286q0-17 11.5-28.5T480-800q17 0 28.5 11.5T520-760v286l75-75q12-12 28.5-11.5T652-548q11 12 11.5 28T652-492L508-348q-6 6-13 8.5t-15 2.5q-8 0-15-2.5ZM240-160q-33 0-56.5-23.5T160-240v-80q0-17 11.5-28.5T200-360q17 0 28.5 11.5T240-320v80h480v-80q0-17 11.5-28.5T760-360q17 0 28.5 11.5T800-320v80q0 33-23.5 56.5T720-160H240Z"),
    "balance": ("0 -960 960 960", "M120-120q-17 0-28.5-11.5T80-160q0-17 11.5-28.5T120-200h320v-447q-26-9-45-28t-28-45H240l110 258q5 11 6 22.5t-1 23.5q-9 46-49.5 71T220-320q-45 0-85.5-25T85-416q-2-12-1-23.5t6-22.5l110-258h-40q-17 0-28.5-11.5T120-760q0-17 11.5-28.5T160-800h207q12-35 43-57.5t70-22.5q39 0 70 22.5t43 57.5h207q17 0 28.5 11.5T840-760q0 17-11.5 28.5T800-720h-40l110 258q5 11 6 22.5t-1 23.5q-9 46-49.5 71T740-320q-45 0-85.5-25T605-416q-2-12-1-23.5t6-22.5l110-258H593q-9 26-28 45t-45 28v447h320q17 0 28.5 11.5T880-160q0 17-11.5 28.5T840-120H120Zm545-320h150l-75-174-75 174Zm-520 0h150l-75-174-75 174Zm335-280q17 0 28.5-11.5T520-760q0-17-11.5-28.5T480-800q-17 0-28.5 11.5T440-760q0 17 11.5 28.5T480-720Z"),
    "android": ("0 0 24 24", "M18.4395 5.5586c-.675 1.1664-1.352 2.3318-2.0274 3.498-.0366-.0155-.0742-.0286-.1113-.043-1.8249-.6957-3.484-.8-4.42-.787-1.8551.0185-3.3544.4643-4.2597.8203-.084-.1494-1.7526-3.021-2.0215-3.4864a1.1451 1.1451 0 0 0-.1406-.1914c-.3312-.364-.9054-.4859-1.379-.203-.475.282-.7136.9361-.3886 1.5019 1.9466 3.3696-.0966-.2158 1.9473 3.3593.0172.031-.4946.2642-1.3926 1.0177C2.8987 12.176.452 14.772 0 18.9902h24c-.119-1.1108-.3686-2.099-.7461-3.0683-.7438-1.9118-1.8435-3.2928-2.7402-4.1836a12.1048 12.1048 0 0 0-2.1309-1.6875c.6594-1.122 1.312-2.2559 1.9649-3.3848.2077-.3615.1886-.7956-.0079-1.1191a1.1001 1.1001 0 0 0-.8515-.5332c-.5225-.0536-.9392.3128-1.0488.5449zm-.0391 8.461c.3944.5926.324 1.3306-.1563 1.6503-.4799.3197-1.188.0985-1.582-.4941-.3944-.5927-.324-1.3307.1563-1.6504.4727-.315 1.1812-.1086 1.582.4941zM7.207 13.5273c.4803.3197.5506 1.0577.1563 1.6504-.394.5926-1.1038.8138-1.584.4941-.48-.3197-.5503-1.0577-.1563-1.6504.4008-.6021 1.1087-.8106 1.584-.4941z"),
    "kotlin": ("0 0 24 24", "M24 24H0V0h24L12 12Z"),
    "compose": ("0 0 24 24", "M12.135.003a2.577 2.577 0 0 0-1.42.344L2.55 5.06a2.577 2.577 0 0 0-.953.967l3.957 2.17a1.765 1.765 0 0 1 .603-.588l4.951-2.86a1.761 1.761 0 0 1 1.76 0l4.951 2.86a1.753 1.753 0 0 1 .526.46l3.921-2.265a2.577 2.577 0 0 0-.816-.744L13.291.347a2.577 2.577 0 0 0-1.152-.34Zm-.145 4.912a1.36 1.36 0 0 0-.68.182L6.36 7.953a1.345 1.345 0 0 0-.454.435l1.92 1.055a1.05 1.05 0 0 1 .31-.275l3.34-1.928a1.054 1.054 0 0 1 1.051 0l3.336 1.928a1.066 1.066 0 0 1 .238.199l.018-.01-.002-.002 1.877-1.08a1.353 1.353 0 0 0-.373-.322l-4.95-2.86a1.357 1.357 0 0 0-.68-.178Zm10.432 1.149-3.92 2.26a1.757 1.757 0 0 1 .2.812v5.715c0 .627-.332 1.21-.88 1.528l-4.95 2.86a1.761 1.761 0 0 1-.64.214v4.524a2.577 2.577 0 0 0 1.059-.313l8.162-4.713a2.577 2.577 0 0 0 1.289-2.23V7.297a2.577 2.577 0 0 0-.318-1.228Zm-20.937.238a2.577 2.577 0 0 0-.227.99v9.43c0 .918.491 1.767 1.293 2.229l8.162 4.713a2.57 2.57 0 0 0 1.225.336v-4.531a1.761 1.761 0 0 1-.833-.235L6.156 16.38a1.765 1.765 0 0 1-.877-1.528V9.136a1.776 1.776 0 0 1 .131-.676Zm16.67 2.223-1.89 1.092a1.058 1.058 0 0 1 .124.46v3.856c0 .378-.2.72-.526.907l-3.336 1.93a1.04 1.04 0 0 1-.295.107v2.17c.152-.027.304-.078.44-.157l4.949-2.859a1.36 1.36 0 0 0 .68-1.18V9.136a1.36 1.36 0 0 0-.147-.607Zm-12.387.13a1.36 1.36 0 0 0-.088.481v5.715a1.36 1.36 0 0 0 .68 1.18l4.95 2.86c.194.112.412.166.627.177v-2.174a1.054 1.054 0 0 1-.46-.123L8.14 14.843a1.054 1.054 0 0 1-.532-.908v-3.853a.99.99 0 0 1 .077-.38l-.034-.013z"),
    "terminal": ("0 -960 960 960", "M160-160q-33 0-56.5-23.5T80-240v-480q0-33 23.5-56.5T160-800h640q33 0 56.5 23.5T880-720v480q0 33-23.5 56.5T800-160H160Zm0-80h640v-400H160v400Zm187-200-76-76q-12-12-11.5-28t12.5-28q12-11 28-11.5t28 11.5l104 104q12 12 12 28t-12 28L328-308q-11 11-27.5 11.5T272-308q-11-11-11-28t11-28l75-76Zm173 160q-17 0-28.5-11.5T480-320q0-17 11.5-28.5T520-360h160q17 0 28.5 11.5T720-320q0 17-11.5 28.5T680-280H520Z"),
    "memory": ("0 -960 960 960", "M360-400v-160q0-17 11.5-28.5T400-600h160q17 0 28.5 11.5T600-560v160q0 17-11.5 28.5T560-360H400q-17 0-28.5-11.5T360-400Zm80-40h80v-80h-80v80Zm-80 280v-40h-80q-33 0-56.5-23.5T200-280v-80h-40q-17 0-28.5-11.5T120-400q0-17 11.5-28.5T160-440h40v-80h-40q-17 0-28.5-11.5T120-560q0-17 11.5-28.5T160-600h40v-80q0-33 23.5-56.5T280-760h80v-40q0-17 11.5-28.5T400-840q17 0 28.5 11.5T440-800v40h80v-40q0-17 11.5-28.5T560-840q17 0 28.5 11.5T600-800v40h80q33 0 56.5 23.5T760-680v80h40q17 0 28.5 11.5T840-560q0 17-11.5 28.5T800-520h-40v80h40q17 0 28.5 11.5T840-400q0 17-11.5 28.5T800-360h-40v80q0 33-23.5 56.5T680-200h-80v40q0 17-11.5 28.5T560-120q-17 0-28.5-11.5T520-160v-40h-80v40q0 17-11.5 28.5T400-120q-17 0-28.5-11.5T360-160Zm320-120v-400H280v400h400ZM480-480Z"),
    "info": ("0 -960 960 960", "M508.5-291.5Q520-303 520-320v-160q0-17-11.5-28.5T480-520q-17 0-28.5 11.5T440-480v160q0 17 11.5 28.5T480-280q17 0 28.5-11.5Zm0-320Q520-623 520-640t-11.5-28.5Q497-680 480-680t-28.5 11.5Q440-657 440-640t11.5 28.5Q463-600 480-600t28.5-11.5ZM480-80q-83 0-156-31.5T197-197q-54-54-85.5-127T80-480q0-83 31.5-156T197-763q54-54 127-85.5T480-880q83 0 156 31.5T763-763q54 54 85.5 127T880-480q0 83-31.5 156T763-197q-54 54-127 85.5T480-80Zm0-80q134 0 227-93t93-227q0-134-93-227t-227-93q-134 0-227 93t-93 227q0 134 93 227t227 93Zm0-320Z"),
}

ACCENT = {
    "light": ("#6E5CF0", "#FFFFFF", "#EADDFF", "#21005D"),
    "dark": ("#D0BCFF", "#21005D", "#4F378B", "#EADDFF"),
}

SPLIT = [
    ("release", "release", "tag"),
    ("downloads", "downloads", "download"),
    ("android", "Android", "android"),
    ("license", "license", "balance"),
]

PILLS = [
    ("kotlin", None, "kotlin"),      # from libs.versions.toml (kotlin)
    ("compose", None, "compose"),    # from libs.versions.toml (composeBom)
    ("opencode", "OpenCode 1.19.5", "terminal"),  # the version the in-app updater runs; OC_VERSION is only the first-install pin
]

H = 32
FS = 12


def textw(s):
    total = 0.0
    for ch in s:
        if ch == " ":
            total += 3.6
        elif ch.isdigit():
            total += 7.0
        elif ch.isupper():
            total += 7.6
        elif ch in "·":
            total += 4.2
        elif ch in ".,:'":
            total += 3.6
        elif ch in "+-/":
            total += 6.8
        else:
            total += 6.4
    return round(total + 1.0, 2)


def esc(s):
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def rr(x, y, w, h, tl, tr, br, bl):
    return (
        f"M{x + tl:.2f} {y:.2f}H{x + w - tr:.2f}A{tr:.2f} {tr:.2f} 0 0 1 {x + w:.2f} {y + tr:.2f}"
        f"V{y + h - br:.2f}A{br:.2f} {br:.2f} 0 0 1 {x + w - br:.2f} {y + h:.2f}"
        f"H{x + bl:.2f}A{bl:.2f} {bl:.2f} 0 0 1 {x:.2f} {y + h - bl:.2f}"
        f"V{y + tl:.2f}A{tl:.2f} {tl:.2f} 0 0 1 {x + tl:.2f} {y:.2f}Z"
    )


def icon(name, x, y, size, color):
    vb, d = ICONS[name]
    minx, miny, vw, vh = [float(v) for v in vb.split()]
    s = size / vw
    tx = x - minx * s
    ty = y - miny * s
    return f'<path transform="translate({tx:.3f} {ty:.3f}) scale({s:.6f})" fill="{color}" d="{d}"/>'


def text(x, y, s, color, width):
    return (
        f'<text x="{x:.2f}" y="{y:.2f}" font-family="{FONT}" font-size="{FS}" font-weight="600" '
        f'fill="{color}" textLength="{width:.2f}" lengthAdjust="spacingAndGlyphs">{esc(s)}</text>'
    )


def split_svg(label, value, ic, dark):
    label_bg, label_fg, val_bg, val_fg = ACCENT["dark" if dark else "light"]
    tw = textw(label)
    vw = textw(value)
    wl = 42 + tw
    wv = 20 + vw
    total = wl + 3 + wv
    x0 = wl + 3
    body = [
        f'<path fill="{label_bg}" d="{rr(0, 0, wl, H, 16, 5, 5, 16)}"/>',
        f'<path fill="{val_bg}" d="{rr(x0, 0, wv, H, 5, 16, 16, 5)}"/>',
        icon(ic, 10, 8, 16, label_fg),
        text(32, 20.5, label, label_fg, tw),
        text(x0 + 10, 20.5, value, val_fg, vw),
    ]
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{total:.0f}" height="{H}" '
        f'viewBox="0 0 {total:.2f} {H}" role="img" aria-label="{esc(label)}: {esc(value)}">'
        + "".join(body)
        + "</svg>\n"
    )


def pill_svg(value, ic, dark):
    _, _, bg, fg = ACCENT["dark" if dark else "light"]
    tw = textw(value)
    total = 48 + tw
    body = [
        f'<path fill="{bg}" d="{rr(0, 0, total, H, 16, 16, 16, 16)}"/>',
        icon(ic, 12, 8, 16, fg),
        text(34, 20.5, value, fg, tw),
    ]
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{total:.0f}" height="{H}" '
        f'viewBox="0 0 {total:.2f} {H}" role="img" aria-label="{esc(value)}">'
        + "".join(body)
        + "</svg>\n"
    )


def version():
    gradle = open(os.path.join(ROOT, "app", "build.gradle.kts"), encoding="utf-8").read()
    # build.gradle.kts: versionName = findProperty("versionName") as String? ?: "x.y.z"
    # (or a plain versionName = "x.y.z" when the fallback was inlined).
    m = re.search(r'versionName\s*=\s*"([^"]+)"', gradle) or re.search(r'versionName\s*=.*?:\s*"([^"]+)"', gradle)
    return "v" + m.group(1)


def toml_version(key):
    t = open(os.path.join(ROOT, "gradle", "libs.versions.toml"), encoding="utf-8").read()
    return re.search(rf'^{key}\s*=\s*"([^"]+)"', t, re.M).group(1)


def downloads():
    try:
        out = subprocess.run(
            ["gh", "api", "repos/Karasichek/cloudly/releases", "--paginate",
             "-q", "[.[].assets[].download_count] | add"],
            capture_output=True, text=True, timeout=30,
        )
        if out.returncode == 0 and out.stdout.strip().isdigit():
            return out.stdout.strip()
    except Exception:
        pass
    try:
        s = open(os.path.join(OUT, "downloads-light.svg"), encoding="utf-8").read()
        return re.search(r">([0-9]+)</text></svg>", s).group(1)
    except Exception:
        return "0"


def main():
    os.makedirs(OUT, exist_ok=True)
    values = {
        "release": version(),
        "downloads": downloads(),
        "android": "8+",
        "license": "MIT",
    }
    for name, label, ic in SPLIT:
        for dark in (True, False):
            svg = split_svg(label, values[name], ic, dark)
            open(os.path.join(OUT, f"{name}-{'dark' if dark else 'light'}.svg"), "w", encoding="utf-8").write(svg)
    pills = [
        (name, ("Kotlin " + toml_version("kotlin") if name == "kotlin" else
                "Compose " + toml_version("composeBom") if name == "compose" else value), ic)
        for name, value, ic in PILLS
    ]
    for name, value, ic in pills:
        for dark in (True, False):
            svg = pill_svg(value, ic, dark)
            open(os.path.join(OUT, f"{name}-{'dark' if dark else 'light'}.svg"), "w", encoding="utf-8").write(svg)
    print(f"wrote {len(SPLIT) + len(PILLS)} badges x2 to docs/badges (release {values['release']}, downloads {values['downloads']})")


if __name__ == "__main__":
    main()
