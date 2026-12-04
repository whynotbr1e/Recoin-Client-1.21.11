from pathlib import Path
import subprocess
import wave
import numpy as np
import imageio_ffmpeg

ROOT = Path(__file__).resolve().parents[1] / 'dist' / 'assets'
SR = 24000
SESSIONS = [
    ('midnight', 'После полуночи', 86, [48, 44, 51, 46], '#9ee8dd', '#182e45', '#6089ce', 0),
    ('afterglow', 'Тёплый свет', 102, [53, 48, 50, 46], '#f4bf9b', '#482a37', '#b16b91', 1),
    ('slow-motion', 'Замедлись', 72, [45, 48, 41, 43], '#c7b1f3', '#252642', '#8687d5', 2),
    ('orbital', 'Нулевая гравитация', 122, [48, 46, 44, 43], '#a6d8f3', '#132b49', '#5b95df', 3),
]

for slug, title, bpm, roots, light, dark, mid, style in SESSIONS:
    cover = f'''<svg xmlns="http://www.w3.org/2000/svg" width="800" height="800" viewBox="0 0 800 800">
    <defs><radialGradient id="bg"><stop stop-color="{mid}" stop-opacity=".7"/><stop offset=".8" stop-color="{dark}"/><stop offset="1" stop-color="#08151e"/></radialGradient>
    <linearGradient id="metal" x1="0" y1="0" x2="1" y2="1"><stop stop-color="{light}"/><stop offset=".19" stop-color="{mid}"/><stop offset=".37" stop-color="#e2f0e7"/><stop offset=".48" stop-color="{dark}"/><stop offset=".63" stop-color="{light}"/><stop offset=".82" stop-color="{mid}"/><stop offset="1" stop-color="#dae9e6"/></linearGradient>
    <radialGradient id="light"><stop stop-color="{light}" stop-opacity=".22"/><stop offset="1" stop-color="{light}" stop-opacity="0"/></radialGradient>
    <filter id="blur"><feGaussianBlur stdDeviation="28"/></filter><filter id="grain"><feTurbulence type="fractalNoise" baseFrequency=".7" numOctaves="3" stitchTiles="stitch"/><feColorMatrix type="saturate" values="0"/><feComponentTransfer><feFuncA type="linear" slope=".055"/></feComponentTransfer><feBlend mode="soft-light" in="SourceGraphic"/></filter></defs>
    <rect width="800" height="800" fill="url(#bg)"/>
    <ellipse cx="400" cy="530" rx="240" ry="80" fill="{light}" opacity=".12" filter="url(#blur)"/>
    <g transform="translate(400 390) rotate({-30 + style * 18})" fill="none">
    <ellipse rx="240" ry="235" stroke="{light}" opacity=".12" stroke-width="1"/>
    <ellipse rx="310" ry="295" stroke="{light}" opacity=".07" stroke-width="1"/>
    <ellipse rx="200" ry="135" transform="rotate(-24)" stroke="url(#metal)" stroke-width="73"/>
    <ellipse rx="192" ry="133" transform="rotate(-24)" stroke="{light}" opacity=".5" stroke-width="2"/>
    <ellipse rx="110" ry="215" transform="rotate(22)" stroke="url(#metal)" stroke-width="40" opacity=".9"/>
    <ellipse rx="130" ry="218" transform="rotate(22)" stroke="{light}" stroke-width="1" opacity=".2"/>
    </g><rect width="800" height="800" fill="url(#light)"/><rect width="800" height="800" filter="url(#grain)" opacity=".42"/>
    <path d="M40 60h20m-10-10v20M740 740h20m-10-10v20" stroke="{light}" opacity=".3"/>
    <text x="50" y="750" font-family="Arial,sans-serif" font-size="10" letter-spacing="5" fill="{light}" opacity=".6">RECOIN SESSIONS / 0{style+1}</text></svg>'''
    (ROOT / f'{slug}.svg').write_text(cover, encoding='utf-8')
    if style == 0:
        (ROOT / 'recoin-cover.svg').write_text(cover, encoding='utf-8')
    if (ROOT / f'{slug}.mp3').exists():
        continue
    rng = np.random.default_rng(1200 + style)
    beat = 60 / bpm
    duration = beat * 128
    signal = np.zeros(int((duration + 3) * SR), dtype=np.float64)

    def add(start, sound, gain=1):
        begin = int(start * SR)
        end = min(len(signal), begin + len(sound))
        if end > begin:
            signal[begin:end] += sound[:end-begin] * gain

    def note(midi, seconds, mellow=True):
        t = np.arange(int(seconds * SR)) / SR
        freq = 440 * 2 ** ((midi - 69) / 12)
        env = (1 - np.exp(-t * 25)) * np.exp(-t / (seconds * .38))
        tone = np.sin(2*np.pi*freq*t) + .24*np.sin(2*np.pi*freq*2*t + .25*np.sin(2*np.pi*3*t)) + .08*np.sin(2*np.pi*freq*3*t)
        return tone * env * (.12 if mellow else .19)

    for bar in range(32):
        chord_root = roots[(bar // 2) % 4]
        major = style in (1, 3)
        intervals = [0, 4 if major else 3, 7, 11 if major else 10, 14]
        for interval in intervals:
            add(bar * beat * 4 + rng.uniform(0, .023), note(chord_root + 12 + interval, beat*5), .75)
        for b in range(4):
            at = (bar*4+b)*beat
            if b in (0,2) or style == 3:
                t = np.arange(int(.3*SR))/SR
                kick = np.sin(2*np.pi*(45*t + 3.8*(1-np.exp(-t*35)))) * np.exp(-t*17)
                add(at, kick, .35)
            if b in (1,3):
                t=np.arange(int(.16*SR))/SR
                noise=rng.normal(0,1,len(t));noise=np.concatenate(([0], np.diff(noise)))
                add(at+.012, noise*np.exp(-t*33), .035)
                add(at, np.sin(2*np.pi*190*t)*np.exp(-t*30), .05)
            add(at, note(chord_root - 12, beat*.85, False), .95)
            for sub in range(2):
                t=np.arange(int(.07*SR))/SR
                noise=rng.normal(0,1,len(t));noise=np.concatenate(([0], np.diff(noise)))
                add(at+sub*beat*.5+(0.025 if sub else 0), noise*np.exp(-t*75), .014 if sub else .018)
            if bar % 4 in (1,3):
                melody_midi = chord_root+24+intervals[(bar+b+style)%len(intervals)]
                add(at+beat*.5,note(melody_midi,beat*1.4),.5)
                add(at+beat*.5+beat*.75,note(melody_midi,beat*1.4),.12)
    fade=int(SR*3)
    signal[:fade] *= np.linspace(0,1,fade)
    signal[-fade*2:] *= np.linspace(1,0,fade*2)
    signal=np.tanh(signal*1.2)
    signal=signal/(np.max(np.abs(signal))+.001)*.8
    delayed=np.concatenate((np.zeros(310),signal[:-310]))
    stereo=np.column_stack((signal*.9+delayed*.1,signal*.9-delayed*.1))
    pcm=(stereo*32767).astype('<i2')
    wav=ROOT/f'{slug}.wav'
    with wave.open(str(wav),'wb') as stream:
        stream.setnchannels(2);stream.setsampwidth(2);stream.setframerate(SR);stream.writeframes(pcm.tobytes())
    subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(),'-y','-loglevel','error','-i',str(wav),'-c:a','libmp3lame','-b:a','128k','-metadata',f'title={title}','-metadata','artist=Recoin Sessions',str(ROOT/f'{slug}.mp3')],check=True)
    try:
        wav.unlink()
    except PermissionError:
        pass
    print(f'{slug}: {duration:.1f}s')
