"""Render the exact in-app policy as a standalone, tracker-free public page."""
from html import escape
from pathlib import Path
root = Path(__file__).resolve().parents[1]
source = (root / 'app/src/main/res/raw/privacy.txt').read_text(encoding='utf8')
target = root / 'site/client/public/ark-companion/privacy.html'
target.parent.mkdir(exist_ok=True, parents=True)
content = []
for line in source.splitlines():
    if line.startswith('# '):
        tag = 'h2' if content else 'h1'
        body = escape(line[2:])
    else:
        tag = 'p'
        body = escape(line).replace('contact@ark-am.com', '<a href="mailto:contact@ark-am.com">contact@ark-am.com</a>')
    content.append(f'<{tag}>{body}</{tag}>')
target.write_text('''<!doctype html>
<html lang="en"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Ark-Link privacy policy | Ark-am LLC</title>
<meta name="description" content="How Ark-Link for Android uses permissions and data for Phone Dialer, Phone Sound Mode and Phone Voice Commands on Pebble.">
<link rel="canonical" href="https://ark-am.com/ark-companion/privacy.html">
<style>
*{box-sizing:border-box}
body{margin:0;color:#17223c;background:#f6f8ff;font:17px/1.68 system-ui,sans-serif}
main,header,footer{width:min(43rem,88%);margin:auto}
header{padding:2rem 0 1.1rem;border-bottom:1px solid #cdd5ee;color:#2948ce;font-weight:670}
header span{float:right;color:#53607b;font-weight:500}
h1,h2{letter-spacing:-.035em;line-height:1.16}
h1{font-size:clamp(2.1rem,7vw,3.4rem);margin:2rem 0 1.2rem}
h2{font-size:1.5rem;margin:2.4rem 0 .65rem}
p{margin:.8rem 0;color:#394763}a{color:#2948ce;text-underline-offset:.2em}
footer{margin:2rem auto 4rem;padding-top:1rem;border-top:1px solid #cdd5ee}
@media(prefers-color-scheme:dark){body{background:#11151f;color:#f7f9ff}header,a{color:#abc1ff}header span,p{color:#c3cce5}}
</style></head>
<body><header>Ark-am LLC <span>Privacy policy</span></header>
<main>
''' + '\n'.join(content) + '''
</main><footer><a href="https://ark-am.com/projects/pebble-apps">Pebble apps by Ark-am</a></footer></body></html>
''', encoding='utf8')
