"""Original mono engine and mechanical sound effects. Requires numpy and soundfile."""
from pathlib import Path
import numpy as np
import soundfile as sf

out = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/recoin/sounds/bike'
out.mkdir(exist_ok=True, parents=True)
sr = 44100
rng = np.random.default_rng(103)

def save(name, wave):
    wave -= wave.mean()
    wave = np.tanh(wave * 1.35)
    sf.write(out / (name+'.ogg'), wave * .84 / max(abs(wave)), sr, subtype='VORBIS')

def noise(t, hz):
    grid = np.linspace(0, len(t)/sr, int(len(t)*hz/sr)+1)
    samples = rng.normal(size=len(grid))
    samples[-1] = samples[0]
    return np.interp(t, grid, samples)

for name, pulses in [('idle', 27), ('drive', 83), ('rev', 136)]:
    t = np.arange(2*sr)/sr
    phase = t*pulses/2 + .035*np.sin(2*np.pi*t*3)+.016*np.sin(2*np.pi*t*7.5)
    # Single cylinder four-stroke: one exhaust event per two revolutions.
    a = 2*np.pi*phase
    wave = sum(np.sin(a*k+.32*k**1.3) * (.65*np.exp(-((k*pulses/2-108)/60)**2)
           + .18*np.exp(-((k*pulses/2-340)/160)**2) + .055*np.exp(-((k*pulses/2-910)/330)**2))
           for k in range(1, int(2900/pulses)))
    air = noise(t,3300)*.09+noise(t,850)*.16
    wave = wave*.34*(1+.09*noise(t,12)) + air*(.17+.83*(.5+.5*np.cos(a))**6)
    save(name,wave)

for name,duration in [('start',.57),('shift',.14),('landing',.31),('stop',.38)]:
    t=np.arange(int(sr*duration))/sr
    a=t/duration
    if name=='start':
        wave=(.3*np.sin(6.283*(165*t+150*t*t))+.38*noise(t,1600))*(.54+.46*np.cos(6.283*13*t))
        wave+=.65*np.sin(6.283*(47*t+65*t*t))*a
    elif name=='shift':
        wave=(noise(t,4800)*.68+np.sin(6.283*620*t)*.28)*(np.exp(-t*80)+.8*np.exp(-abs(t-.058)*86))
    elif name=='landing':
        wave=(.8*np.sin(6.283*(103*t-98*t*t))+.45*noise(t,690)+.23*noise(t,4100))*np.exp(-a*5)
    else:
        wave=(np.sin(6.283*(106*t-105*t*t))+.32*noise(t,1200))*(.55+.45*np.cos(6.283*9*t))
    save(name,wave*np.minimum(t*1100,1)*(1-a)**1.3)
