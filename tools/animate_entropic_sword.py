"""Write geckolib/animations/item/entropic_sword.animation.json (animation.entropic_sword.idle).

Usage (any Python 3):  python tools/animate_entropic_sword.py

Cycle of docs/specs/entropic_sword_design.md, 88 ticks = 4.4 s, seamless loop:
  0    .. 72 %  shards breathe and tremble (phase-shifted, zero at both ends); iris looks left and right
  72   .. 85 %  lids close; shards stay at rest
  85   .. 88 %  flash slot (VFX, Codex); the eye snaps open at 86.5 %
Guard, grip and pommel never move.

Shards never scale: the user removed the suction-and-burst (shrink toward the eye, then return) on 2026-12-04,
to keep the pieces free for a future skill animation.
Positions are in .geo.json units with the .geo.json sign of X (GeckoLib mirrors pivots and offsets alike).
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import entropic_sword_layout as L  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "cosmic-zionic", "src", "main", "resources", "assets", "cosmiczionic",
                   "geckolib", "animations", "item", L.NAME + ".animation.json")

LENGTH = 4.4
T_BREATH = 0.72 * LENGTH     # 3.168
T_CLOSED = 0.85 * LENGTH     # 3.740: lids shut
T_BURST = 0.86 * LENGTH      # 3.784: lids start to open
T_OPEN = 0.865 * LENGTH      # 3.806: eye snaps open (within the 85..88 % flash slot)
T_OVER = 0.91 * LENGTH       # 4.004: pupil settles after the flash
LID_OPEN = [0.55, L.LID_OPEN_SCALE, 0.30]   # lids folded under the orbit rim (x, y, z scale)
BREATH_AMP, BREATH_LIFT, TREMBLE_DEG = 0.16, 0.06, 1.6
STEP = 0.176                 # breathing key spacing: 18 keys over the 3.168 s window


def r(v):
    return round(v, 4)


def key(vec, lerp="catmullrom"):
    return {"vector": [r(v) for v in vec], "lerp_mode": lerp}


def channel(keys):
    return {f"{t:.4f}".rstrip("0").rstrip(".") if t else "0.0": v for t, v in sorted(keys.items())}


def shard_tracks(name, index):
    cx, cy, _ = L.shard_pivot(name)
    side = 0.0 if name == "shard_tip" else (-1.0 if cx < 0 else 1.0)
    phase = index * 2.0 * math.pi / len(L.PIECE_ORDER) + (0.9 if side > 0 else 0.0)
    pos, rot = {}, {}
    n = round(T_BREATH / STEP)
    for i in range(n + 1):
        t = T_BREATH * i / n
        env = math.sin(math.pi * t / T_BREATH)          # zero at 0 and at the end of the breathing window
        w = math.sin(2.0 * math.pi * 2.0 * t / T_BREATH + phase)
        dx = side * BREATH_AMP * env * (0.5 + 0.5 * w)  # outward only: never toward the spine
        dy = BREATH_LIFT * env * math.sin(2.0 * math.pi * 3.0 * t / T_BREATH + 2.0 * phase)
        if side == 0.0:                                 # the tip breathes along the blade
            dx, dy = 0.0, BREATH_AMP * 0.8 * env * (0.5 + 0.5 * w)
        tremble = TREMBLE_DEG * env * math.sin(2.0 * math.pi * 7.0 * t / T_BREATH + 3.0 * phase)
        pos[t] = key([dx, dy, 0.0])
        rot[t] = key([0.0, 0.0, tremble])

    # rest from the end of the breathing to the loop point; linear on both ends so nothing bulges in between
    for t in (T_BREATH, LENGTH):
        pos[t] = key([0.0, 0.0, 0.0], "linear")
        rot[t] = key([0.0, 0.0, 0.0], "linear")
    return {"position": channel(pos), "rotation": channel(rot)}


def eye_tracks():
    look = L.IRIS_LOOK
    iris_pos = {0.0: key([0, 0, 0]), 0.45: key([0, 0, 0]), 0.80: key([-look, 0.05, 0]), 1.35: key([-look, 0.05, 0]),
                1.80: key([look, -0.04, 0]), 2.40: key([look, -0.04, 0]), 2.80: key([0, 0, 0]),
                LENGTH: key([0, 0, 0])}
    # the pupil narrows as the eye closes and is wide right after the flash
    iris_scl = {0.0: key([1, 1, 1]), T_BREATH: key([1, 1, 1]), T_CLOSED: key([0.92, 0.92, 1], "linear"),
                T_OPEN: key([1.12, 1.12, 1], "linear"), T_OVER: key([1.05, 1.05, 1]), LENGTH: key([1, 1, 1])}
    closed = [1.0, 1.0, 1.0]
    lid = {0.0: key(LID_OPEN, "linear"), T_BREATH: key(LID_OPEN, "linear"),
           T_BREATH + 0.18: key([0.62, 0.30, 0.65]), T_CLOSED: key(closed, "linear"),
           T_BURST: key(closed, "linear"), T_OPEN: key(LID_OPEN, "linear"), LENGTH: key(LID_OPEN, "linear")}
    return ({"position": channel(iris_pos), "scale": channel(iris_scl)},
            {"scale": channel(lid)}, {"scale": channel(dict(lid))})


def build():
    bones = {}
    iris, top, bottom = eye_tracks()
    bones["eye_iris"] = iris
    bones["eye_lid_top"] = top
    bones["eye_lid_bottom"] = bottom
    for i, name in enumerate(L.PIECE_ORDER):         # shards and chips share the breathing
        bones[name] = shard_tracks(name, i)
    return {"format_version": "1.8.0", "animations": {
        f"animation.{L.NAME}.idle": {"loop": True, "animation_length": LENGTH, "bones": bones}}}


def main():
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(build(), f, indent=1)
    print("wrote", os.path.relpath(OUT, ROOT))
    print("keys (s): breath 0..%.3f, lids closed %.3f, open %.3f, loop %.1f" % (T_BREATH, T_CLOSED, T_OPEN, LENGTH))


if __name__ == "__main__":
    main()
