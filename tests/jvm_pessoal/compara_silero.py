#!/usr/bin/env python3
"""Compara modelos do Silero VAD com gravações da casa, recortando como o app (PersonalWakeWord.kt).

Uso:
    python3 tests/jvm_pessoal/compara_silero.py <dados> <saida> [modelo.onnx ...]
<dados> (fora do repositório: gravações de voz nunca entram no Git):
    chamadas.wav + chamadas.json   "Hey Tony" pela casa e a lista [[início_s, duração_s], ...] de cada chamada
                                   (viram os exemplos, como no treino, e são avaliadas uma a uma sem o próprio exemplo)
    ruidosas/*.wav                 tentativas de chamada com barulho (TV, exaustor, longe): todas as falas são chamadas
    negativos/*.wav                conversa, TV, música: nenhuma fala é chamada
Modelos: por padrão, os do app (assets/personal/silero_vad.onnx = v4 e silero_vad_v6.onnx = v6).
Depois: java ... ComparaSileroKt <saida> v4 v6   (ver LEIA-ME.md)
Precisa de: pip install sherpa-onnx numpy scipy
"""
import glob, json, os, sys, time, wave
from math import gcd
import numpy as np
import sherpa_onnx

SR, PRE = 16000, 2400
RAIZ = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))


def ler(p):
    w = wave.open(p); sr = w.getframerate()
    a = np.frombuffer(w.readframes(w.getnframes()), np.int16).astype(np.float32) / 32768
    if w.getnchannels() > 1:
        a = a.reshape(-1, w.getnchannels()).mean(1)
    if sr != SR:
        from scipy.signal import resample_poly
        g = gcd(SR, sr); a = resample_poly(a, SR // g, sr // g).astype(np.float32)
    return a


def vad(modelo, limiar=0.4):
    # a mesma configuração do PersonalWakeWord.kt
    c = sherpa_onnx.VadModelConfig(); c.silero_vad.model = modelo; c.silero_vad.threshold = limiar
    c.silero_vad.min_silence_duration = 0.3; c.silero_vad.min_speech_duration = 0.25; c.silero_vad.window_size = 512
    c.silero_vad.max_speech_duration = 8; c.sample_rate = SR; c.num_threads = 1
    return sherpa_onnx.VoiceActivityDetector(c, buffer_size_in_seconds=30)


def recortar(modelo, a, pasta):
    v = vad(modelo); segs = []; t0 = time.process_time()
    for i in range(0, len(a), 1600):            # blocos de 100 ms, como o microfone do app
        v.accept_waveform(a[i:i + 1600])
        while not v.empty():
            s = v.front; segs.append((s.start, np.array(s.samples, np.float32))); v.pop()
    cpu = time.process_time() - t0
    os.makedirs(pasta, exist_ok=True)
    for f in glob.glob(pasta + "/*.f32"):
        os.remove(f)
    idx = []
    for k, (st, s) in enumerate(segs):
        a[max(0, st - PRE):st].astype("<f4").tofile(f"{pasta}/{k:03d}_antes.f32")
        s.astype("<f4").tofile(f"{pasta}/{k:03d}_seg.f32")
        idx.append({"k": k, "ini": round(st / SR, 2), "dur": round(len(s) / SR, 2)})
    json.dump(idx, open(f"{pasta}/indice.json", "w"))
    return len(segs), cpu


def main():
    dados, saida = sys.argv[1], sys.argv[2]
    modelos = sys.argv[3:] or [f"{RAIZ}/android/app/src/main/assets/personal/silero_vad.onnx",
                               f"{RAIZ}/android/app/src/main/assets/personal/silero_vad_v6.onnx"]
    grupos = {"chamadas": [f"{dados}/chamadas.wav"],
              "ruidosas": sorted(glob.glob(f"{dados}/ruidosas/*.wav")),
              "negativos": sorted(glob.glob(f"{dados}/negativos/*.wav"))}
    os.makedirs(saida, exist_ok=True)
    json.dump(json.load(open(f"{dados}/chamadas.json")), open(f"{saida}/chamadas.json", "w"))
    for m in modelos:
        nome = {"silero_vad.onnx": "v4", "silero_vad_v6.onnx": "v6"}.get(os.path.basename(m), os.path.splitext(os.path.basename(m))[0])
        for g, arquivos in grupos.items():
            for p in arquivos:
                n, cpu = recortar(m, ler(p), f"{saida}/{nome}/{g}/{os.path.splitext(os.path.basename(p))[0]}")
                print(f"{nome:4s} {g:9s} {os.path.basename(p):28s} {n:3d} falas  cpu {cpu:.2f} s")


if __name__ == "__main__":
    main()
