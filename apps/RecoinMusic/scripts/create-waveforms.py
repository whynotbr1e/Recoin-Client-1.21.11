from pathlib import Path
import subprocess
import json
import numpy as np
import imageio_ffmpeg

assets = Path(__file__).resolve().parents[1] / 'dist' / 'assets'
for name in ('reference', 'midnight', 'afterglow', 'slow-motion', 'orbital'):
    source = assets / (name + '.mp3')
    decoded = subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(), '-v', 'error', '-i', str(source), '-ac', '1', '-ar', '2000', '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    audio = np.frombuffer(decoded, dtype='<f4')
    count = 800
    peaks = [float(np.max(np.abs(part))) if part.size else 0 for part in np.array_split(audio, count)]
    scale = max(max(peaks), .001)
    (assets / (name + '.wave.json')).write_text(json.dumps({'samples': [round(value / scale, 4) for value in peaks]}, separators=(',', ':')), encoding='utf-8')
    print(name, count)
