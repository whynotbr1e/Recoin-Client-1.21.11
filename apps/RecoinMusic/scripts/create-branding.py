from pathlib import Path
from PIL import Image, ImageDraw
import json
import numpy as np

app = Path(__file__).resolve().parents[1]
fonts = app.parents[1] / 'src/main/resources/assets/minecraft/fonts'
metadata = json.loads((fonts / 'combined-icons.json').read_text(encoding='utf-8'))
glyph = next(item for item in metadata['glyphs'] if item['unicode'] == 0xE108)
bounds = glyph['atlasBounds']
atlas = Image.open(fonts / 'combined-icons.png').convert('RGB')
width, height = bounds['right']-bounds['left'], bounds['top']-bounds['bottom']
scale = 512/max(width,height)
size = (round(width*scale),round(height*scale))
extent = (bounds['left'],atlas.height-bounds['top'],bounds['right'],atlas.height-bounds['bottom'])
channels = [np.asarray(channel.convert('F').transform(size,Image.Transform.EXTENT,extent,Image.Resampling.BICUBIC)) for channel in atlas.split()]
distance = np.median(np.stack(channels,axis=2)/255,axis=2)-.5
alpha = np.rint(np.clip(distance*metadata['atlas']['distanceRange']*scale+.5,0,1)*255).astype(np.uint8)
source = Image.new('RGBA',size,'white')
source.putalpha(Image.fromarray(alpha))
source = source.crop(source.getbbox())
mark = source.copy()
mark.thumbnail((512, 512), Image.Resampling.LANCZOS)
mark.save(app / 'dist/assets/recoin-mark.png')
icon = Image.new('RGBA', (512, 512))
ImageDraw.Draw(icon).rounded_rectangle((0, 0, 511, 511), radius=116, fill='#142329')
source.thumbnail((380, 340), Image.Resampling.LANCZOS)
color = Image.new('RGBA', source.size, '#9ee8dd')
color.putalpha(source.getchannel('A'))
icon.alpha_composite(color, ((512-source.width)//2, (512-source.height)//2))
icon.save(app / 'desktop/icon.png')
icon.save(app / 'desktop/icon.ico', sizes=[(16,16),(24,24),(32,32),(48,48),(64,64),(128,128),(256,256)])
icon.save(app / 'dist/assets/favicon.png')
