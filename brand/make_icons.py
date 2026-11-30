# Makes the What's Up logo files: a speech bubble with a pointed top-left tail and the Cznnect mark in the middle.
import cairosvg, os
GREEN = '#1daa61'
OUTER = 'M12 6H52A6 6 0 0 1 58 12V52A6 6 0 0 1 52 58H12A6 6 0 0 1 6 52V12A6 6 0 0 1 12 6Z'
HOLE  = 'M19 16A3 3 0 0 0 16 19V45A3 3 0 0 0 19 48H45A3 3 0 0 0 48 45V19A3 3 0 0 0 45 16Z'
BUBBLE = 'M12 14L57.46 18.16A38 38 0 1 1 16.16 59.46Z'

def bubble(bub, mark):
    """Bubble + Cznnect mark, drawn in a 0..100 box (bubble spans roughly 8..95)."""
    return f'''
<defs><clipPath id="o"><path d="{OUTER}"/></clipPath></defs>
<path d="{BUBBLE}" fill="{bub}" stroke="{bub}" stroke-width="3" stroke-linejoin="round"/>
<g transform="translate(36.3 38.3) scale(.55)">
  <path d="{OUTER}{HOLE}" fill="{mark}" fill-rule="evenodd"/>
  <g clip-path="url(#o)"><path d="M0 64L64 0" stroke="{mark}" stroke-width="10"/></g>
</g>'''

def canvas(size_units, bg, shape, bub, mark, scale):
    # Centre the bubble (its box is about 8..95, centre 51.5) in the canvas at the given scale.
    c = size_units / 2
    inner = bubble(bub, mark)
    bgsvg = ''
    if shape == 'square': bgsvg = f'<rect width="{size_units}" height="{size_units}" rx="{size_units*0.22}" fill="{bg}"/>'
    elif shape == 'circle': bgsvg = f'<circle cx="{c}" cy="{c}" r="{c}" fill="{bg}"/>'
    elif shape == 'full': bgsvg = f'<rect width="{size_units}" height="{size_units}" fill="{bg}"/>'
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size_units} {size_units}">{bgsvg}'
            f'<g transform="translate({c} {c}) scale({scale}) translate(-53 -55)">{inner}</g></svg>')

def png(svg, px, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    cairosvg.svg2png(bytestring=svg.encode(), write_to=path, output_width=px, output_height=px)

res = 'android-icons/res'
# Adaptive icon: green background colour + white bubble with a green mark, kept inside the safe zone.
fg = canvas(108, None, 'none', '#ffffff', GREEN, 0.64)
for d, px in [('mdpi',108),('hdpi',162),('xhdpi',216),('xxhdpi',324),('xxxhdpi',432)]:
    png(fg, px, f'{res}/mipmap-{d}/ic_launcher_foreground.png')
# Older phones: the whole icon as one picture.
sq = canvas(100, GREEN, 'square', '#ffffff', GREEN, 0.74)
rd = canvas(100, GREEN, 'circle', '#ffffff', GREEN, 0.66)
for d, px in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    png(sq, px, f'{res}/mipmap-{d}/ic_launcher.png')
    png(rd, px, f'{res}/mipmap-{d}/ic_launcher_round.png')
open(f'{res}/values/ic_launcher_background.xml','w').write(
    f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">{GREEN.upper()}</color>\n</resources>\n')
# Preview + a standalone logo file
png(canvas(100, GREEN, 'square', '#ffffff', GREEN, 0.74), 512, 'brand/whatsup-icon-512.png')
open('brand/whatsup-logo.svg','w').write(canvas(100, GREEN, 'square', '#ffffff', GREEN, 0.74))
print('ok')
