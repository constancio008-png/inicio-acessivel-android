#!/usr/bin/env python3
"""Gera efeitos WAV PCM signed 24-bit / 48 kHz sem bibliotecas externas."""
import math, os, random, struct, wave

RATE = 48000
OUT = os.path.join(os.path.dirname(__file__), "..", "audio")
os.makedirs(OUT, exist_ok=True)
random.seed(20261204)

def write_pcm24(name, samples):
    path = os.path.join(OUT, name)
    with wave.open(path, "wb") as wav:
        wav.setnchannels(1)
        wav.setsampwidth(3)
        wav.setframerate(RATE)
        frames = bytearray()
        for value in samples:
            value = max(-0.999999, min(0.999999, float(value)))
            n = int(value * 8388607)
            if n < 0:
                n += 1 << 24
            frames.extend((n & 255, (n >> 8) & 255, (n >> 16) & 255))
        wav.writeframes(frames)
    print(f"{path}: PCM24 mono {RATE} Hz")

def envelope(t, duration, attack=0.02, release=0.2):
    return min(1.0, t/max(attack, 1e-5), max(0.0, (duration-t)/max(release,1e-5)))

def tone(duration, start_hz, end_hz=None, kind="sine", gain=0.4, lowpass=0.0):
    count = int(RATE * duration)
    out, phase, filtered = [], 0.0, 0.0
    end_hz = end_hz or start_hz
    for i in range(count):
        t = i / RATE
        f = start_hz + (end_hz-start_hz) * (t/duration)
        phase += 2*math.pi*f/RATE
        if kind == "triangle":
            raw = 2/math.pi * math.asin(math.sin(phase))
        elif kind == "square":
            raw = 1.0 if math.sin(phase) >= 0 else -1.0
        else:
            raw = math.sin(phase)
        if lowpass:
            alpha = lowpass / (lowpass + RATE/(2*math.pi))
            filtered += alpha * (raw-filtered)
            raw = filtered
        out.append(raw * gain * envelope(t,duration))
    return out

def noise(duration, gain=0.2, cutoff=1200):
    count = int(RATE*duration)
    out, filtered = [], 0.0
    alpha = cutoff / (cutoff + RATE/(2*math.pi))
    for i in range(count):
        filtered += alpha * (random.uniform(-1,1)-filtered)
        out.append(filtered * gain * envelope(i/RATE,duration,0.01,0.25))
    return out

def mix(*tracks):
    size = max(map(len,tracks))
    out = [0.0]*size
    for track in tracks:
        for i, sample in enumerate(track):
            out[i] += sample
    peak = max(0.001, max(abs(x) for x in out))
    return [x * min(1.0,0.88/peak) for x in out]

write_pcm24("locate.wav", mix(tone(.42,660,990,gain=.38), tone(.42,990,1320,gain=.18)))
write_pcm24("denied.wav", mix(tone(.28,190,120,gain=.55,lowpass=900), tone(.28,95,70,gain=.20)))
write_pcm24("success.wav", mix(tone(.9,440,880,gain=.32), tone(.9,554,1108,gain=.22), tone(.9,659,1318,gain=.18)))
for index, base in enumerate([330,392,294,262,440], start=1):
    beacon = mix(tone(1.8,base,base*1.5,gain=.35), tone(1.8,base*2.01,base*2.4,gain=.12))
    write_pcm24(f"beacon_{index:02d}.wav", beacon)
# Modern atmospheric bed: layered low drones and filtered air, not chiptune.
for index, base in enumerate([55,49,62,46,58], start=1):
    bed = mix(tone(5.0,base,base*1.03,gain=.22,lowpass=180),
              tone(5.0,base*1.5,base*1.48,gain=.10,lowpass=420),
              noise(5.0,gain=.10,cutoff=700))
    write_pcm24(f"ambience_{index:02d}.wav", bed)
