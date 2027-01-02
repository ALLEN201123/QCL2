"""Check launcher text against both palettes, including glass over extreme wallpapers."""
from pathlib import Path
from xml.etree import ElementTree as ET
import re

MAIN = Path(__file__).resolve().parents[2] / 'QCL/src/main'
RES = MAIN / 'res'
UI = MAIN / 'java/com/qcl/launcher/utils/ui'
FOREGROUNDS = ('colorPureBlack qcl_detail colorLinkBlue colorLinkBlueDark colorBrown q2_failure '
               'q2_caution flow_muted flow_warm flow_selected_text flow_accent flow_danger').split()
PANELS = ('qcl_card qcl_surface qcl_field qcl_selected qcl_pressed flow_tile flow_rail flow_banner '
          'flow_banner_end flow_weak flow_well flow_icon_plate flow_warning').split()

def rgb(s):
    return tuple(bytes.fromhex(s[-6:]))

def lum(pixel):
    v = (x / 255 for x in pixel)
    normalized = (c / 12.92 if c <= .04045 else ((c + .055) / 1.055) ** 2.4 for c in v)
    return .05 + sum(w * x for w, x in zip((.2126, .7152, .0722), normalized))

def ratio(fg, bg):
    a, b = lum(fg), lum(bg)
    return max(a, b) / min(a, b)

def overlay(bg, fg, alpha):
    return tuple(round((a * (255 - alpha) + b * alpha) / 255) for a, b in zip(bg, fg))

def check(mode):
    night = mode == 'values-night'
    directory = RES / mode
    colors = {e.get('name'): rgb(e.text) for e in ET.parse(directory / 'colors.xml').iter('color')
              if e.text.startswith('#')}
    styles = {s.get('name'): s for s in ET.parse(directory / 'themes.xml').iter('style')}
    for key in ('Theme.HelloMinecraftLauncherPocketEdition', 'QCLDialogTheme'):
        style = styles[key]
        assert ('Light.' in style.get('parent')) == (not night)
        items = {e.get('name'): e.text for e in style}
        assert items['android:forceDarkAllowed'] == 'false'
        for prop, color in [('Primary','colorPureBlack'), ('Secondary','qcl_detail'),
                            ('Hint','qcl_detail'), ('Link','colorLinkBlue')]:
            assert items['android:textColor' + prop] == '@color/' + color
    pairs = [(ratio(colors[f], colors[p]), f, p) for p in PANELS for f in FOREGROUNDS]
    for p in ('qcl_dialog_btn_fallback', 'qcl_dialog_btn_pressed'):
        pairs.append((ratio(colors['qcl_dialog_btn_text'], colors[p]), 'qcl_dialog_btn_text', p))

    # The extrema of a channel-wise blend occur on black or white. Check the four
    # shimmer stops as well as the no-highlight path for every glass surface.
    lens = (UI / 'LiquidGlass.java').read_text('utf-8')
    assert 'pressed ? 255' in lens and 'if (pressed) paint.setColor(pressedFill);' in lens
    assert 'bar ? 0xff164541 : palette.pressed' in lens
    stops = re.findall(r'0x([0-9A-Fa-f]{8})', lens.split('shimmer = new LinearGradient',1)[1].split('new float',1)[0])
    assert len(stops) == 8
    coverage = {'flow_banner': 236, 'qcl_surface': 214, 'flow_rail': 221, 'qcl_card': 230} if night else {
                'flow_banner': 245, 'qcl_surface': 238, 'flow_rail': 233, 'qcl_card': 237}
    for p, a in list(coverage.items()) + [('qcl_pressed', 255)]:
        for wallpaper in ((0, 0, 0), (255, 255, 255)):
            bg = overlay(wallpaper, colors[p], a)
            for stop in ['00000000'] + (stops[:4] if night else stops[4:]):
                lit = overlay(bg, rgb(stop), int(stop[:2], 16))
                for f in FOREGROUNDS:
                    pairs.append((ratio(colors[f], lit), f, p + '/' + stop))
    lowest, fg, panel = min(pairs)
    assert lowest >= 4.5, (mode, fg, panel, lowest)
    print(f'Contrast {mode}: {len(pairs)} pairs, minimum {lowest:.2f}:1 ({fg} on {panel})')

if __name__ == '__main__':
    for mode in ('values', 'values-night'):
        check(mode)
