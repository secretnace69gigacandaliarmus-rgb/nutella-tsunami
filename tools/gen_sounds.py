"""Synthetisiert alle Sounds der Mod (komplett eigene Aufnahmen aus Rauschen und Oszillatoren)."""
import os
import subprocess
import numpy as np
from scipy import signal
from scipy.io import wavfile

SR = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "nutellatsunami", "sounds")
TMP = os.path.join(os.path.dirname(os.path.abspath(__file__)), "_tmp_wav")
os.makedirs(OUT, exist_ok=True)
os.makedirs(TMP, exist_ok=True)
rng = np.random.default_rng(42)


def sos_filter(x, kind, freq, order=4):
    sos = signal.butter(order, freq, btype=kind, fs=SR, output="sos")
    return signal.sosfiltfilt(sos, x)


def brown(n):
    w = rng.standard_normal(n)
    b = np.cumsum(w)
    b = sos_filter(b, "highpass", 12, 2)
    return b / (np.abs(b).max() + 1e-9)


def pink(n):
    w = rng.standard_normal(n)
    f = np.fft.rfft(w)
    freqs = np.fft.rfftfreq(n, 1 / SR)
    freqs[0] = 1
    f /= np.sqrt(freqs)
    p = np.fft.irfft(f, n)
    return p / (np.abs(p).max() + 1e-9)


def smooth_noise(n, rate_hz, seed_shift=0):
    """Langsame Zufallskurve 0..1 (fuer Lautstaerke-Schwankungen)."""
    k = max(4, int(n / SR * rate_hz) + 4)
    pts = rng.uniform(0, 1, k)
    x = np.linspace(0, k - 3, n)
    return np.interp(x, np.arange(k), pts)


def bubble(dur, f0, f1, amp):
    """Zaeh blubbernde Blase: aufsteigender Sinus-Chirp mit schnellem Abklingen."""
    n = int(dur * SR)
    t = np.arange(n) / SR
    freq = f0 * (f1 / f0) ** (t / dur)
    phase = 2 * np.pi * np.cumsum(freq) / SR
    env = (1 - np.exp(-t / 0.004)) * np.exp(-t / (dur * 0.35))
    return np.sin(phase) * env * amp


def add_bubbles(x, rate, fmin, fmax, amp, dur=(0.04, 0.14)):
    n = len(x)
    count = int(n / SR * rate)
    for _ in range(count):
        d = rng.uniform(*dur)
        f0 = rng.uniform(fmin, fmax)
        b = bubble(d, f0, f0 * rng.uniform(1.5, 2.4), amp * rng.uniform(0.3, 1.0))
        p = rng.integers(0, max(1, n - len(b)))
        x[p:p + len(b)] += b
    return x


def make_loop(x, fade_s=1.2):
    """Nahtlose Schleife: das Ende wird ueber den Anfang geblendet."""
    f = int(fade_s * SR)
    head = x[:f].copy()
    tail = x[-f:].copy()
    w = np.linspace(0, 1, f)
    w = 0.5 - 0.5 * np.cos(np.pi * w)
    mixed = tail * (1 - w) + head * w
    return np.concatenate([mixed, x[f:-f]])


def normalize(x, peak=0.92):
    return x / (np.abs(x).max() + 1e-9) * peak


def write(name, x):
    wav = os.path.join(TMP, name + ".wav")
    wavfile.write(wav, SR, (np.clip(x, -1, 1) * 32767).astype(np.int16))
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-ac", "1", "-c:a", "libvorbis", "-q:a", "5",
                    os.path.join(OUT, name + ".ogg")], check=True)


# ------------------------------------------------------------ Erdbeben-Grollen (Aufbau-Phase)
def rumble():
    n = int(10 * SR)
    t = np.arange(n) / SR
    low = sos_filter(brown(n), "lowpass", 110) * 1.0
    sub = np.zeros(n)
    for f in (27.0, 33.5, 41.0):
        sub += np.sin(2 * np.pi * f * t + rng.uniform(0, 6)) * (0.4 + 0.6 * smooth_noise(n, 1.2))
    sub *= 0.35
    grind = sos_filter(rng.standard_normal(n), "bandpass", [180, 700]) * 0.25
    grind *= smooth_noise(n, 3.0) ** 3
    cracks = np.zeros(n)
    for _ in range(18):
        p = rng.integers(0, n - SR // 2)
        d = int(rng.uniform(0.05, 0.25) * SR)
        burst = sos_filter(rng.standard_normal(d), "bandpass", [90, 900]) * np.exp(-np.arange(d) / (d * 0.25))
        cracks[p:p + d] += burst * rng.uniform(0.2, 0.6)
    x = low * (0.7 + 0.3 * smooth_noise(n, 0.6)) + sub + grind + cracks * 0.5
    x = sos_filter(x, "lowpass", 1800)
    write("tsunami_rumble", normalize(make_loop(x)))


# ------------------------------------------------------------ Tosen der Welle (Schleife, dick und zaehfluessig)
def roar():
    n = int(12 * SR)
    mass = sos_filter(pink(n), "bandpass", [55, 2600]) * 1.0
    surge = 0.55 + 0.45 * smooth_noise(n, 0.35)
    deep = sos_filter(brown(n), "lowpass", 90) * 0.9
    slosh = np.zeros(n)
    for _ in range(40):
        d = int(rng.uniform(0.25, 0.9) * SR)
        p = rng.integers(0, n - d)
        env = np.sin(np.linspace(0, np.pi, d)) ** 2
        lo = rng.uniform(220, 450)
        burst = sos_filter(rng.standard_normal(d), "bandpass", [lo, lo * 3.2]) * env
        slosh[p:p + d] += burst * rng.uniform(0.3, 0.8)
    gloop = add_bubbles(np.zeros(n), 55, 70, 240, 0.55)
    gloop = sos_filter(gloop, "lowpass", 1400)
    x = mass * surge * 0.9 + deep + slosh * 0.35 + gloop * 0.8
    x = sos_filter(x, "lowpass", 5200)
    write("tsunami_roar", normalize(make_loop(x, 1.5)))


# ------------------------------------------------------------ Einsturz / Aufprall
def crash():
    n = int(7 * SR)
    t = np.arange(n) / SR
    boom_f = 48 * np.exp(-t / 1.6) + 26
    boom = np.sin(2 * np.pi * np.cumsum(boom_f) / SR) * np.exp(-t / 1.1)
    thud = sos_filter(rng.standard_normal(n), "lowpass", 220) * np.exp(-t / 0.35) * 2.5
    splash = rng.standard_normal(n)
    env = (1 - np.exp(-t / 0.04)) * np.exp(-t / 1.6)
    splash_lo = sos_filter(splash, "lowpass", 900) * env
    splash_hi = sos_filter(splash, "bandpass", [900, 4200]) * (1 - np.exp(-t / 0.03)) * np.exp(-t / 0.5)
    gloop = add_bubbles(np.zeros(n), 70, 60, 200, 0.9, dur=(0.05, 0.2))
    gloop *= np.exp(-np.maximum(t - 0.6, 0) / 2.2) * (t > 0.3)
    rumble_tail = sos_filter(brown(n), "lowpass", 100) * np.exp(-t / 2.5) * 0.8
    x = boom * 1.2 + thud + splash_lo * 1.3 + splash_hi * 0.5 + gloop * 0.7 + rumble_tail
    x[: int(0.004 * SR)] *= np.linspace(0, 1, int(0.004 * SR))
    write("tsunami_crash", normalize(x, 0.97))


# ------------------------------------------------------------ Kleine Platscher (Tropfen, Schicht)
def splats():
    for i in range(3):
        n = int(0.6 * SR)
        t = np.arange(n) / SR
        lo = rng.uniform(180, 320)
        burst = sos_filter(rng.standard_normal(n), "bandpass", [lo, lo * 4]) * np.exp(-t / 0.045)
        body = sos_filter(rng.standard_normal(n), "lowpass", 300) * np.exp(-t / 0.08) * 0.8
        x = burst + body
        for _ in range(2):
            b = bubble(rng.uniform(0.06, 0.12), rng.uniform(110, 200), rng.uniform(260, 420), 0.7)
            p = int(rng.uniform(0.02, 0.15) * SR)
            x[p:p + len(b)] += b
        x[: int(0.002 * SR)] *= np.linspace(0, 1, int(0.002 * SR))
        write(f"nutella_splat{i + 1}", normalize(x, 0.85))


if __name__ == "__main__":
    rumble()
    roar()
    crash()
    splats()
    for f in sorted(os.listdir(OUT)):
        print(f, os.path.getsize(os.path.join(OUT, f)))
