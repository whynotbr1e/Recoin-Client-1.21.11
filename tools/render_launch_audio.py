"""Render the startup cue from oscillators and filtered noise. Requires scipy and numpy."""
from pathlib import Path
import numpy as np
from scipy import signal
from scipy.io import wavfile

rate = 44100
time = np.arange(rate*12)/rate
rng = np.random.default_rng(274)
mix = np.zeros((len(time),2))
tau = 2*np.pi

def smooth(x):
    y = np.clip(x,0,1)
    return y*y*(3-2*y)

def air(low, high):
    filt = signal.butter(3, [low, high], fs=rate, output="sos", btype="bandpass")
    noise = signal.sosfilt(filt,rng.normal(size=len(time)))
    return noise/noise.std()

def add(x, pan=0):
    mix[:,0] += x*np.sqrt(.5-.5*pan)
    mix[:,1] += x*np.sqrt(.5+.5*pan)

def sine(freq):
    return np.sin(tau*freq*time)

# Low motor and two slightly detuned upper partials.
breath = smooth(time/1.3)*(1-smooth((time-6.48)/.62))
add((.15*sine(55)+.042*sine(110)+.018*sine(164.9))*breath)
for pan in [-.7,.7]:
    add((.021*sine(220+.43*pan)+.014*sine(329.63+.87*pan)+.018*air(45,155))*breath,pan)

# Sweeping air and a falling pitched component for each camera pass.
for at, width, direction, gain in [(1.25,.62,1,.52),(3.55,.42,-1,.94),(5.89,.46,1,1),(6.9,.22,-1,.68),(10.98,.39,1,.42)]:
    x = (time-at)/width
    gust = .053*air(96,740)+.014*air(1400,6100)+.053*np.sin(tau*(157*time-52*width*np.logaddexp(x,-x)))
    add(gain*gust*np.exp(-x*x),direction*.91*np.tanh(1.6*x))
lift = smooth((time-5.3)/1.78)*(1-smooth((time-7.09)/.105))
add(lift*(.048*air(230,2800)+.048*np.sin(tau*(137*time+59*(time-5.3)**2))))

# Individual latch clicks, the sub impact, then a soft E/A harmonic tail.
for at, pan, gain in [(7.06,-.55,.47),(7.14,.62,.59),(7.22,0,1)]:
    x = np.maximum(0,time-at)
    hit = smooth(x/.0008)
    clang = .13*air(1250,9300)*np.exp(-x*133)
    for f, amp, decay in [(712,.12,26),(1393,.058,18),(2130,.029,11),(3467,.027,22)]:
        clang += amp*np.sin(tau*f*x)*np.exp(-x*decay)
    add(gain*clang*hit,pan)
x = np.maximum(0,time-7.22)
add(smooth(x/.003)*(.66*np.sin(tau*(45*x+2.85*(1-np.exp(-x*36))))*np.exp(-x*3.15)
    +.19*air(54,420)*np.exp(-x*12)+.16*np.sin(tau*110*x)*np.exp(-x*5.8)))
for i,f in enumerate([55,110,164.81,220,329.63,493.88,659.25]):
    add(.105/(1+i*.44)*np.sin(tau*f*x)*smooth(x/(.08+.062*i))*np.exp(-x*(.68+.06*i)),.61*np.sin(i*2.1))
for i in range(2):
    ir = rng.normal(size=rate*2)*np.exp(-np.arange(rate*2)/rate*3.7)
    ir[:1100] = 0
    ir = signal.lfilter([.14],[1,-.86],ir)
    mix[:,i] += .21*signal.fftconvolve(mix[:,i],ir/np.linalg.norm(ir))[:len(time)]
mix *= (1-smooth((time-6.81)/.075)+smooth((time-7.045)/.013))[:,None]
mix *= (1-smooth((time-11.3)/.56))[:,None]
mix = np.tanh(mix*1.38)*.78
print('peak and rms dBFS',20*np.log10([np.abs(mix).max(),np.sqrt(np.mean(mix**2))]))
wavfile.write(Path("src/main/resources/assets/recoin/sounds/launch.wav"),rate,(mix*32767).astype('<i2'))
