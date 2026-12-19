"""Bake the three Bezier paths as signed distances in 1/64 texel units.
Run from the project root with numpy, scipy and Pillow installed.
"""
from pathlib import Path
import re
import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import distance_transform_edt
from scipy.spatial import cKDTree

root = Path("src/main/resources/assets/recoin/textures")
svg = (root / "logo/recoin_logo.svg").read_text()
paths = re.findall(r"M([-0-9.C ]+)Z", svg)
assert len(paths) == 3
w, h = 1280, 768
atlas = np.zeros((3*h, w, 3), dtype=np.uint8)
for i, path in enumerate(paths):
    points = np.fromstring(path.replace("C", " "), sep=" ").reshape(-1, 2)
    t = np.linspace(0, 1, 257)[:, None]
    weights = np.hstack(((1-t)**3, 3*t*(1-t)**2, 3*t*t*(1-t), t**3))
    curve = np.vstack([weights @ points[j:j+4] for j in range(0, len(points)-1, 3)])
    xy = (curve - [437.5, 222.5]) * (2048 / 875) + [w, h]
    mask = Image.new("L", (w*2, h*2))
    ImageDraw.Draw(mask).polygon(list(map(tuple, xy)), fill=1)
    inside = np.asarray(mask).astype(bool)
    dist = distance_transform_edt(~inside) - distance_transform_edt(inside)
    dist = (dist - .5*np.sign(dist)).reshape(h, 2, w, 2).mean(axis=(1,3))*.5
    # Resolve the bevel directly against the curve, avoiding stair steps
    # in its normals when viewed close to the surface.
    segments = np.diff(xy, axis=0) / 2
    keep = np.linalg.norm(segments, axis=1) > 1e-6
    starts, segments = xy[:-1][keep]/2, segments[keep]
    tree = cKDTree(starts + segments/2)
    rows, cols = np.where(abs(dist) < 30)
    for start in range(0, len(rows), 8192):
        selection = slice(start, start+8192)
        y, x = rows[selection], cols[selection]
        query = np.column_stack((x+.5, y+.5))
        _, ids = tree.query(query, k=8)
        offset, v = query[:,None]-starts[ids], segments[ids]
        fraction = np.clip((offset*v).sum(2)/(v*v).sum(2), 0, 1)
        gap = np.linalg.norm(offset-v*fraction[:,:,None],axis=2).min(1)
        dist[y,x] = np.where(dist[y,x] < 0, -gap, gap)
    fixed = np.clip(np.rint(dist*64)+32768, 0, 65535).astype(np.uint16)
    atlas[i*h:(i+1)*h,:,0] = fixed >> 8
    atlas[i*h:(i+1)*h,:,1] = fixed & 255
Image.fromarray(atlas).save(root / "gui/launch_strokes.png")

