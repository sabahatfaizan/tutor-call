# Makes the WhatsUp logo files: a WhatsApp-style ring bubble (tail bottom-left) with the Cznnect mark in the middle.
import cairosvg, os, math
GREEN = '#25d366'
WHITE = '#ffffff'
OUTER = 'M12 6H52A6 6 0 0 1 58 12V52A6 6 0 0 1 52 58H12A6 6 0 0 1 6 52V12A6 6 0 0 1 12 6Z'
HOLE  = 'M19 16A3 3 0 0 0 16 19V45A3 3 0 0 0 19 48H45A3 3 0 0 0 48 45V19A3 3 0 0 0 45 16Z'

# Bubble drawn in a 740 box: ring centre line is a circle, with a tail whose tip points to the bottom-left.
CX, CY, R, RING = 372, 370, 210, 36
TIP = (172, 572)
def _bubble_path():
    tx, ty = TIP
    pts = [(CX + R*math.cos(math.radians(a)), CY + R*math.sin(math.radians(a))) for a in (147, 117)]
    (x1, y1), (x2, y2) = pts          # where the tail meets the ring: left side, then bottom side
    return f'M{tx:.1f} {ty:.1f}L{x1:.1f} {y1:.1f}A{R} {R} 0 1 1 {x2:.1f} {y2:.1f}Z'
BUBBLE = _bubble_path()
BOX_C, BOX_SIZE = (370, 370), 463      # bubble's visual centre and width in the 740 box

def bubble(bub, mark):
    s = 3.3                              # Cznnect mark (64 box) scale
    mx, my = 372 - 32*s, 372 - 32*s
    return f'''
<defs><clipPath id="o"><path d="{OUTER}"/></clipPath></defs>
<path d="{BUBBLE}" fill="none" stroke="{bub}" stroke-width="{RING}" stroke-linejoin="miter" stroke-miterlimit="8"/>
<g transform="translate({mx} {my}) scale({s})">
  <path d="{OUTER}{HOLE}" fill="{mark}" fill-rule="evenodd"/>
  <g clip-path="url(#o)"><path d="M0 64L64 0" stroke="{mark}" stroke-width="10"/></g>
</g>'''

def canvas(size_units, bg, shape, bub, mark, frac):
    c = size_units / 2
    scale = size_units * frac / BOX_SIZE
    bgsvg = ''
    if shape == 'square': bgsvg = f'<rect width="{size_units}" height="{size_units}" rx="{size_units*0.22}" fill="{bg}"/>'
    elif shape == 'circle': bgsvg = f'<circle cx="{c}" cy="{c}" r="{c}" fill="{bg}"/>'
    elif shape == 'full': bgsvg = f'<rect width="{size_units}" height="{size_units}" fill="{bg}"/>'
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size_units} {size_units}">{bgsvg}'
            f'<g transform="translate({c} {c}) scale({scale}) translate({-BOX_C[0]} {-BOX_C[1]})">{bubble(bub, mark)}</g></svg>')

def png(svg, px, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    cairosvg.svg2png(bytestring=svg.encode(), write_to=path, output_width=px, output_height=px)

res = 'android-icons/res'
# Adaptive icon: green background colour + white bubble and mark, kept inside the safe zone.
fg = canvas(108, None, 'none', WHITE, WHITE, 0.58)
for d, px in [('mdpi',108),('hdpi',162),('xhdpi',216),('xxhdpi',324),('xxxhdpi',432)]:
    png(fg, px, f'{res}/mipmap-{d}/ic_launcher_foreground.png')
# Older phones: the whole icon as one picture.
sq = canvas(100, GREEN, 'square', WHITE, WHITE, 0.66)
rd = canvas(100, GREEN, 'circle', WHITE, WHITE, 0.58)
for d, px in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    png(sq, px, f'{res}/mipmap-{d}/ic_launcher.png')
    png(rd, px, f'{res}/mipmap-{d}/ic_launcher_round.png')
open(f'{res}/values/ic_launcher_background.xml','w').write(
    f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">{GREEN.upper()}</color>\n</resources>\n')
# Preview + a standalone logo file
png(canvas(100, GREEN, 'square', WHITE, WHITE, 0.66), 512, 'brand/whatsup-icon-512.png')
open('brand/whatsup-logo.svg','w').write(canvas(100, GREEN, 'square', WHITE, WHITE, 0.66))
print('ok')
