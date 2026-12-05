"""Write geckolib/animations/item/sgardian_sword.animation.json (animation.sgardian_sword.idle).

Usage (any Python 3):  python tools/animate_sgardian_sword.py

Cycle of docs/specs/sgardian_sword_design.md: 88 ticks = 4.4 s, seamless loop, position and rotation only (no
scale channel: no piece changes size). The blade, the arms, the grip and the black hole do not move.

  ring_amber, ring_rose   one full orbit per cycle around each ring's own normal (opposite directions); the planet
                          rides on the ring
  grip_helix_a / _b       one full turn per cycle around the grip axis (the double helix climbs)
  guard_shard_l / _r      drift (position) plus a small roll, opposite phases
  pommel_claws_l / _r     drift outward from the glass and back, plus a small lift, opposite phases

GeckoLib 5 convention (read from geckolib-neoforge-26.1.2-5.5.3: ActorBoneAnimationKeyframe negates rotation x and
y, RenderUtil applies Z * Y * X, the model is mirrored in x): a keyframe [rx, ry, rz] (degrees) turns the model by
Rz(-rz) * Ry(ry) * Rx(-rx) in .geo.json space; position keyframes are .geo.json offsets.
"""
import json
import math
import os
import sys

_TOOLS = os.path.dirname(os.path.abspath(__file__))
if _TOOLS not in sys.path:
    sys.path.insert(0, _TOOLS)
import sgardian_sword_layout as L  # noqa: E402

ROOT = os.path.dirname(_TOOLS)
OUT = os.path.join(ROOT, "cosmic-zionic", "src", "main", "resources", "assets", "cosmiczionic",
                   "geckolib", "animations", "item", L.NAME + ".animation.json")
LENGTH = L.LENGTH
ORBIT_KEYS = 36                  # one key every 10 degrees of orbit (linear between keys)
DRIFT_KEYS = 8                   # catmull-rom keys of the drift curves


def r(v):
    return round(v, 4)


def key(vec, lerp="catmullrom"):
    return {"vector": [r(v) for v in vec], "lerp_mode": lerp}


def channel(keys):
    return {f"{t:.4f}".rstrip("0").rstrip(".") if t else "0.0": v for t, v in sorted(keys.items())}


# ------------------------------------------------------------------ rotation helpers (model space, 3x3 lists)
def axis_angle(n, a):
    x, y, z = n
    c, s, k = math.cos(a), math.sin(a), 1 - math.cos(a)
    return [[c + x * x * k, x * y * k - z * s, x * z * k + y * s],
            [y * x * k + z * s, c + y * y * k, y * z * k - x * s],
            [z * x * k - y * s, z * y * k + x * s, c + z * z * k]]


def euler_zyx(m):
    """(A, B, C) radians with m = Rz(A) * Ry(B) * Rx(C)."""
    b = math.asin(max(-1.0, min(1.0, -m[2][0])))
    return math.atan2(m[1][0], m[0][0]), b, math.atan2(m[2][1], m[2][2])


def to_keyframe(m):
    """GeckoLib rotation keyframe (degrees) that turns the model by the model-space matrix m."""
    a, b, c = euler_zyx(m)
    return [-math.degrees(c), math.degrees(b), -math.degrees(a)]


def unwrap(seq):
    out = [list(seq[0])]
    for v in seq[1:]:
        out.append([x + 360.0 * round((p - x) / 360.0) for x, p in zip(v, out[-1])])
    return out


def orbit_track(name, turns):
    _, _, n = L.ring_axes(name)
    frames = [to_keyframe(axis_angle(n, 2 * math.pi * turns * i / ORBIT_KEYS)) for i in range(ORBIT_KEYS + 1)]
    frames = unwrap(frames)
    return {"rotation": channel({LENGTH * i / ORBIT_KEYS: key(v, "linear") for i, v in enumerate(frames)})}


def spin_track(turns):
    return {"rotation": channel({0.0: key([0, 0, 0], "linear"), LENGTH: key([0, 360.0 * turns, 0], "linear")})}


def drift_track(fn):
    """fn(u) -> (position, rotation) for u in [0, 1); sampled into a seamless catmull-rom loop."""
    pos, rot = {}, {}
    for i in range(DRIFT_KEYS + 1):
        p, q = fn((i % DRIFT_KEYS) / DRIFT_KEYS)
        t = LENGTH * i / DRIFT_KEYS
        pos[t], rot[t] = key(p), key(q)
    return {"position": channel(pos), "rotation": channel(rot)}


def shard(side):
    ph = 0.0 if side < 0 else math.pi

    def fn(u):
        a = 2 * math.pi * u + ph
        return ([side * 0.14 * math.sin(a), 0.18 * math.sin(a + 0.8), 0.0], [0.0, 0.0, 4.0 * math.sin(a + 1.6)])
    return fn


def claws(side):
    ph = 0.0 if side < 0 else math.pi

    def fn(u):
        a = 2 * math.pi * u + ph
        out = 0.05 * (1 - math.cos(a))            # 0 .. 0.10 u outward: never toward the glass
        return [side * out, 0.07 * math.sin(a), 0.0], [0.0, 0.0, 0.0]
    return fn


def build():
    bones = {
        "ring_amber": orbit_track("ring_amber", 1),
        "ring_rose": orbit_track("ring_rose", -1),
        "grip_helix_a": spin_track(1),
        "grip_helix_b": spin_track(1),
    }
    for name, side in L.SHARDS.items():
        bones[name] = drift_track(shard(side))
    for name, side in L.CLAWS.items():
        bones[name] = drift_track(claws(side))
    return {"format_version": "1.8.0", "animations": {
        f"animation.{L.NAME}.idle": {"loop": True, "animation_length": LENGTH, "bones": bones}}}


if __name__ == "__main__":
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(build(), f, indent=1)
    print("wrote", OUT)
