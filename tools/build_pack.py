#!/usr/bin/env python3
"""
Генератор ресурспака Kazan Weapons (модели, текстуры, звуки, pack.mcmeta) -> resourcepack/ + ZIP.
Запуск:  python3 tools/build_pack.py [путь_к_zip]
Нужно: Python 3, Pillow, numpy, ffmpeg (для .ogg). Положение предметов в руке настраивается в блоке DISPLAY ниже.
"""
import json, math, os, random, shutil, subprocess, sys, wave, zipfile, hashlib
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'resourcepack')
ROOT = os.path.abspath(ROOT)
NS = 'kazanweapons'
A = os.path.join(ROOT, 'assets', NS)
rnd = random.Random(2000)

# ----------------------------------------------------------------- display (положение в руке/GUI)
HAND_MELEE = {
    'thirdperson_righthand': {'rotation': [0, -90, 10], 'translation': [0, 3.5, 0.5], 'scale': [0.85, 0.85, 0.85]},
    'thirdperson_lefthand': {'rotation': [0, 90, -10], 'translation': [0, 3.5, 0.5], 'scale': [0.85, 0.85, 0.85]},
    'firstperson_righthand': {'rotation': [0, -90, -20], 'translation': [1.13, 3.2, 1.13], 'scale': [0.68, 0.68, 0.68]},
    'firstperson_lefthand': {'rotation': [0, 90, 20], 'translation': [1.13, 3.2, 1.13], 'scale': [0.68, 0.68, 0.68]},
}
HAND_GUN = {
    'thirdperson_righthand': {'rotation': [0, -90, 90], 'translation': [0, 4, 0], 'scale': [0.8, 0.8, 0.8]},
    'thirdperson_lefthand': {'rotation': [0, 90, -90], 'translation': [0, 4, 0], 'scale': [0.8, 0.8, 0.8]},
    'firstperson_righthand': {'rotation': [0, -90, 0], 'translation': [1.1, 3.0, 1.0], 'scale': [0.7, 0.7, 0.7]},
    'firstperson_lefthand': {'rotation': [0, 90, 0], 'translation': [1.1, 3.0, 1.0], 'scale': [0.7, 0.7, 0.7]},
}
GUI_ROT_MELEE = [30, 45, -40]
GUI_ROT_GUN = [12, -28, 0]


def rot_matrix(rx, ry, rz):
    rx, ry, rz = map(math.radians, (rx, ry, rz))
    mx = np.array([[1, 0, 0], [0, math.cos(rx), -math.sin(rx)], [0, math.sin(rx), math.cos(rx)]])
    my = np.array([[math.cos(ry), 0, math.sin(ry)], [0, 1, 0], [-math.sin(ry), 0, math.cos(ry)]])
    mz = np.array([[math.cos(rz), -math.sin(rz), 0], [math.sin(rz), math.cos(rz), 0], [0, 0, 1]])
    return mx @ my @ mz


def bbox(elements):
    lo = [min(e['from'][i] for e in elements) for i in range(3)]
    hi = [max(e['to'][i] for e in elements) for i in range(3)]
    return lo, hi


def centered_display(elements, rotation, max_scale, fit):
    """Чтобы модель была по центру слота, смещаем translation с учётом поворота и масштаба."""
    lo, hi = bbox(elements)
    c = np.array([(lo[i] + hi[i]) / 2 - 8 for i in range(3)])
    ext = [hi[i] - lo[i] for i in range(3)]
    diag = math.sqrt(ext[0] ** 2 + ext[1] ** 2)
    s = min(max_scale, fit / max(diag, 1))
    t = -(rot_matrix(*rotation) @ (s * c))
    t = [max(-80, min(80, round(float(v), 2))) for v in t]
    return {'rotation': rotation, 'translation': t, 'scale': [round(s, 3)] * 3}


# ----------------------------------------------------------------- модели оружия
def box(a, b, c):
    return (a, b, c)

def C(x1, y1, x2, y2, z1, z2, c):
    return ((x1, y1, z1), (x2, y2, z2), c)

# палитры: список цветов (RGB); элементы ссылаются на индекс
WEAPONS = {}

WEAPONS['bat'] = dict(kind='melee', oversized=True, palette=[
    (196, 150, 92), (120, 82, 48), (30, 30, 34), (92, 60, 34), (214, 172, 112)], parts=[
    C(6.8, -1, 9.2, 0.2, 6.8, 9.2, 3),        # набалдашник
    C(7.2, 0, 8.8, 6, 7.2, 8.8, 0),           # рукоять
    C(7.0, 0.8, 9.0, 4.6, 7.0, 9.0, 2),       # изолента
    C(6.6, 6, 9.4, 11, 6.6, 9.4, 0),          # конус
    C(6.0, 11, 10.0, 20, 6.0, 10.0, 0),       # ударная часть
    C(6.0, 13, 6.4, 18, 6.0, 10.0, 4),        # блик
    C(6.2, 20, 9.8, 21, 6.2, 9.8, 1),         # торец
    C(6.1, 15, 9.9, 15.6, 6.1, 9.9, 1),       # полоса
])

WEAPONS['knuckles'] = dict(kind='melee', oversized=False, palette=[
    (176, 180, 190), (96, 100, 110), (222, 226, 234), (192, 160, 80)], parts=[
    C(4.5, 5, 5.7, 7.2, 3.2, 12.8, 1),        # планка под ладонь
    C(5.7, 5.2, 7.2, 6.8, 3.2, 12.8, 0),      # основание
    C(7.2, 4.4, 9.2, 7.6, 3.2, 4.8, 0),       # кольцо 1
    C(7.2, 4.4, 9.2, 7.6, 5.5, 7.1, 0),       # кольцо 2
    C(7.2, 4.4, 9.2, 7.6, 7.8, 9.4, 0),       # кольцо 3
    C(7.2, 4.4, 9.2, 7.6, 10.1, 11.7, 0),     # кольцо 4
    C(9.2, 4.9, 10.4, 7.1, 3.4, 4.6, 2),      # шип 1
    C(9.2, 4.9, 10.4, 7.1, 5.7, 6.9, 2),      # шип 2
    C(9.2, 4.9, 10.4, 7.1, 8.0, 9.2, 2),      # шип 3
    C(9.2, 4.9, 10.4, 7.1, 10.3, 11.5, 2),    # шип 4
    C(5.7, 7.2, 9.2, 7.8, 3.2, 12.8, 3),      # латунная кромка
])

WEAPONS['knife'] = dict(kind='melee', oversized=False, palette=[
    (205, 212, 222), (34, 34, 38), (130, 136, 146), (200, 170, 80), (242, 246, 250)], parts=[
    C(7.2, 0.5, 8.8, 7.5, 7.3, 8.7, 1),       # рукоятка
    C(7.0, 7.5, 9.0, 8.5, 7.1, 8.9, 2),       # болстер
    C(7.5, 3.0, 8.5, 3.8, 8.7, 8.9, 3),       # заклёпка
    C(7.0, 8.5, 9.3, 13.5, 7.7, 8.3, 0),      # клинок
    C(7.6, 13.5, 9.3, 15.2, 7.7, 8.3, 0),     # остриё
    C(9.0, 8.8, 9.4, 14.0, 7.75, 8.25, 4),    # режущая кромка
])

WEAPONS['shiv'] = dict(kind='melee', oversized=False, palette=[
    (150, 140, 130), (62, 92, 130), (205, 205, 210), (100, 70, 55)], parts=[
    C(7.25, 0, 8.75, 6.5, 7.25, 8.75, 1),     # обмотка изолентой
    C(7.55, 6.5, 8.45, 14, 7.55, 8.45, 0),    # стержень
    C(7.75, 14, 8.25, 16.5, 7.75, 8.25, 2),   # заточенный конец
    C(7.6, 9, 8.4, 9.8, 7.6, 8.4, 3),         # ржавчина
])

WEAPONS['katana'] = dict(kind='melee', oversized=True, palette=[
    (215, 222, 232), (250, 252, 255), (28, 28, 36), (150, 30, 40), (60, 52, 40), (200, 165, 70)], parts=[
    C(7.35, -2, 8.65, 6.2, 7.35, 8.65, 2),    # цука (рукоять)
    C(7.25, -1.2, 8.75, -0.4, 7.25, 8.75, 3), # обмотка
    C(7.25, 1.2, 8.75, 2.0, 7.25, 8.75, 3),
    C(7.25, 3.6, 8.75, 4.4, 7.25, 8.75, 3),
    C(7.2, -2.6, 8.8, -2, 7.2, 8.8, 5),       # кашира
    C(5.8, 6.2, 10.2, 7.2, 5.8, 10.2, 4),     # цуба
    C(7.2, 7.2, 8.8, 8.4, 7.4, 8.6, 5),       # хабаки
    C(7.0, 8.4, 8.8, 30, 7.75, 8.25, 0),      # клинок
    C(8.8, 8.4, 9.1, 30, 7.82, 8.18, 1),      # лезвие
    C(7.0, 30, 9.1, 31.4, 7.82, 8.18, 1),     # остриё
])

WEAPONS['baton'] = dict(kind='melee', oversized=True, palette=[
    (62, 66, 74), (24, 24, 28), (98, 104, 114), (140, 146, 156), (118, 124, 134)], parts=[
    C(7.1, 0, 8.9, 6.5, 7.1, 8.9, 1),         # рукоять
    C(6.9, 1, 9.1, 1.6, 6.9, 9.1, 0),         # рёбра
    C(6.9, 3, 9.1, 3.6, 6.9, 9.1, 0),
    C(6.9, 5, 9.1, 5.6, 6.9, 9.1, 0),
    C(6.7, 6.5, 9.3, 10, 6.7, 9.3, 2),        # муфта
    C(6.3, 10, 9.7, 19, 6.3, 9.7, 0),         # ствол дубинки
    C(6.2, 19, 9.8, 20.5, 6.2, 9.8, 3),       # наконечник
    C(6.3, 11, 6.7, 18, 6.3, 9.7, 4),         # блик
    C(9.3, 3.2, 12.2, 4.4, 7.3, 8.7, 1),      # боковая рукоять
    C(11.4, 3.2, 12.2, 8.4, 7.3, 8.7, 1),
])

WEAPONS['pistol'] = dict(kind='gun', oversized=False, palette=[
    (58, 62, 70), (40, 42, 48), (30, 30, 34), (205, 205, 210), (92, 96, 104)], parts=[
    C(3, 8.5, 13, 10.6, 7, 9, 0),             # затвор
    C(13, 8.9, 14.6, 10.0, 7.5, 8.5, 4),      # дульный срез
    C(3, 7.4, 10, 8.5, 7, 9, 1),              # рамка
    C(4.2, 3.8, 6.6, 7.4, 7, 9, 2),           # рукоять верх
    C(3.4, 1.8, 5.8, 3.8, 7, 9, 2),           # рукоять низ
    C(6.4, 6.0, 8.8, 7.4, 7.3, 8.7, 1),       # скоба спуска
    C(6.8, 6.4, 7.3, 7.6, 7.6, 8.4, 4),       # спуск
    C(3.2, 10.6, 4.2, 11.4, 7.5, 8.5, 3),     # целик
    C(12.4, 10.6, 13.2, 11.3, 7.6, 8.4, 3),   # мушка
    C(5, 8.8, 8, 9.2, 6.8, 7.0, 4),           # насечки
])

WEAPONS['revolver'] = dict(kind='gun', oversized=False, palette=[
    (52, 58, 70), (125, 130, 140), (190, 150, 70), (110, 68, 40), (70, 74, 84), (150, 150, 155)], parts=[
    C(6, 9, 15.5, 10.6, 7.3, 8.7, 0),         # ствол
    C(6, 7.8, 13, 8.8, 7.6, 8.4, 4),          # подствольная планка
    C(5, 7.6, 8.4, 10.6, 6.4, 9.6, 1),        # барабан
    C(5.8, 8.3, 7.6, 9.9, 6.2, 6.6, 2),       # патрон
    C(3.5, 7.5, 6, 10.6, 7, 9, 4),            # рамка
    C(3, 10.6, 4.3, 11.9, 7.5, 8.5, 5),       # курок
    C(3.2, 4.2, 5.4, 7.8, 7, 9, 3),           # рукоять верх
    C(2.2, 2.0, 4.4, 4.2, 7, 9, 3),           # рукоять низ
    C(4.8, 6.0, 7.2, 7.4, 7.3, 8.7, 4),       # скоба
    C(5.4, 6.4, 5.9, 7.6, 7.6, 8.4, 5),       # спуск
    C(15.0, 10.6, 15.8, 11.4, 7.7, 8.3, 5),   # мушка
])

WEAPONS['smg'] = dict(kind='gun', oversized=False, palette=[
    (52, 54, 58), (74, 76, 82), (38, 40, 44), (30, 30, 32), (120, 122, 128), (90, 92, 98)], parts=[
    C(2, 7, 11, 10, 7, 9, 0),                 # корпус
    C(3, 10, 10, 10.8, 7.4, 8.6, 1),          # верхняя планка
    C(11, 7.6, 16, 9.8, 7.3, 8.7, 1),         # кожух ствола
    C(16, 8.2, 17.4, 9.2, 7.7, 8.3, 5),       # дульный срез
    C(6.2, 0.8, 8.4, 7, 7.3, 8.7, 2),         # магазин
    C(3.0, 3.2, 5.2, 7, 7.2, 8.8, 3),         # рукоять
    C(5.6, 5.8, 8.6, 7, 7.5, 8.5, 0),         # скоба
    C(-3, 8.2, 2, 9.2, 7.5, 8.5, 4),          # проволочный приклад
    C(-3, 6.0, -2.2, 9.2, 7.5, 8.5, 4),
    C(11.5, 8.2, 15.5, 9.2, 7.0, 7.3, 5),     # вентиляция
])

WEAPONS['shotgun'] = dict(kind='gun', oversized=True, palette=[
    (50, 54, 60), (140, 92, 52), (100, 64, 36), (70, 74, 82), (64, 68, 76), (150, 150, 155)], parts=[
    C(8, 9.4, 22, 10.8, 7.4, 8.6, 0),         # ствол
    C(8, 8.0, 20, 9.2, 7.5, 8.5, 4),          # трубка магазина
    C(11, 7.2, 16, 9.0, 7.0, 9.0, 1),         # цевьё (помпа)
    C(11, 7.2, 12, 9.0, 7.0, 9.0, 2),         # рёбра цевья
    C(3, 7.5, 9, 11, 7, 9, 3),                # ствольная коробка
    C(-6, 6.0, 3, 10, 7.2, 8.8, 1),           # шейка приклада
    C(-9, 4.5, -6, 10, 7, 9, 2),              # затыльник
    C(4.5, 5.8, 7, 7.5, 7.4, 8.6, 3),         # скоба
    C(5.4, 6.2, 5.9, 7.6, 7.6, 8.4, 5),       # спуск
    C(21.2, 10.8, 22, 11.5, 7.7, 8.3, 5),     # мушка
])

WEAPONS['rifle'] = dict(kind='gun', oversized=True, palette=[
    (56, 58, 62), (150, 96, 52), (44, 46, 50), (40, 42, 46), (110, 70, 40), (90, 92, 98), (200, 200, 205), (120, 76, 42)], parts=[
    C(2, 7.5, 12, 10.5, 7, 9, 0),             # ствольная коробка
    C(12, 7.8, 19, 10, 7.2, 8.8, 1),          # цевьё
    C(12, 10.0, 18.6, 10.8, 7.4, 8.6, 2),     # газовая трубка
    C(19, 8.6, 23, 9.6, 7.6, 8.4, 2),         # ствол
    C(23, 8.3, 24.5, 9.9, 7.4, 8.6, 5),       # дульный тормоз
    C(7, 3.0, 9.2, 7.5, 7.4, 8.6, 3),         # магазин
    C(8.2, 0.8, 10.4, 3.2, 7.4, 8.6, 3),      # изгиб магазина
    C(3.5, 3.0, 5.5, 7.5, 7.2, 8.8, 4),       # рукоять
    C(5.6, 6.0, 7.2, 7.5, 7.5, 8.5, 0),       # скоба
    C(-7, 6.0, 2, 9.5, 7.3, 8.7, 7),          # приклад
    C(-9, 5.0, -7, 10, 7.1, 8.9, 7),          # затыльник
    C(20, 9.6, 20.8, 11.2, 7.8, 8.2, 6),      # мушка
    C(9, 10.5, 10.5, 11.5, 7.6, 8.4, 6),      # целик
])

AMMO = {
    'pistol': dict(box=(70, 74, 60), cap=(205, 170, 80), n=4, tall=3),
    'revolver': dict(box=(90, 60, 40), cap=(196, 120, 60), n=3, tall=4),
    'shotgun': dict(box=(70, 40, 40), cap=(190, 40, 40), n=3, tall=5),
    'rifle': dict(box=(58, 72, 52), cap=(210, 180, 90), n=4, tall=6),
}

DIRS = ['north', 'east', 'south', 'west', 'up', 'down']


def clampc(v):
    return max(0, min(255, int(v)))


def make_texture(name, palette):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
    px = img.load()
    for i, base in enumerate(palette):
        sx, sy = (i % 4) * 4, (i // 4) * 4
        for y in range(4):
            for x in range(4):
                n = rnd.randint(-9, 9)
                col = (clampc(base[0] + n), clampc(base[1] + n), clampc(base[2] + n), 255)
                px[sx + x, sy + y] = col
    img.save(os.path.join(A, 'textures', 'item', name + '.png'))


def uv_of(i):
    sx, sy = (i % 4) * 4, (i // 4) * 4
    return [sx, sy, sx + 4, sy + 4]


def build_model(wid, spec):
    elements = []
    for (a, b, ci) in spec['parts']:
        assert all(a[i] < b[i] for i in range(3)), (wid, a, b)
        assert all(-16 <= v <= 32 for v in (*a, *b)), (wid, a, b)
        el = {'from': list(a), 'to': list(b), 'faces': {d: {'uv': uv_of(ci), 'texture': '#0'} for d in DIRS}}
        elements.append(el)
    gun = spec['kind'] == 'gun'
    display = dict(HAND_GUN if gun else HAND_MELEE)
    gui_rot = GUI_ROT_GUN if gun else GUI_ROT_MELEE
    display['gui'] = centered_display(elements, gui_rot, 1.3, 13.0)
    display['ground'] = {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.5, 0.5, 0.5]}
    fx = centered_display(elements, [0, 90 if gun else 0, 0 if gun else -35], 1.0, 11.0)
    display['fixed'] = fx
    model = {
        'textures': {'0': f'{NS}:item/{wid}', 'particle': f'{NS}:item/{wid}'},
        'elements': elements,
        'display': display,
    }
    with open(os.path.join(A, 'models', 'item', wid + '.json'), 'w') as f:
        json.dump(model, f, indent=1)
    definition = {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{wid}'},
                  'oversized_in_gui': bool(spec['oversized'])}
    if gun:
        definition['hand_animation_on_swap'] = False
    with open(os.path.join(A, 'items', wid + '.json'), 'w') as f:
        json.dump(definition, f, indent=1)


def make_ammo_icon(t, spec):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    bx = spec['box']
    d.rectangle([1, 8, 14, 14], fill=bx + (255,), outline=tuple(int(v * 0.6) for v in bx) + (255,))
    d.rectangle([2, 9, 13, 10], fill=tuple(min(255, int(v * 1.25)) for v in bx) + (255,))
    n, tall, cap = spec['n'], spec['tall'], spec['cap']
    step = 12 // n
    for i in range(n):
        x = 2 + i * step + (step - 3) // 2
        top = 8 - tall
        d.rectangle([x, top + 1, x + 2, 8], fill=cap + (255,))
        d.rectangle([x, top, x + 2, top], fill=tuple(min(255, int(v * 1.2)) for v in cap) + (255,))
        d.point((x, top + 2), fill=(255, 255, 255, 120))
    img.save(os.path.join(A, 'textures', 'item', f'ammo_{t}.png'))
    with open(os.path.join(A, 'models', 'item', f'ammo_{t}.json'), 'w') as f:
        json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/ammo_{t}'}}, f, indent=1)
    with open(os.path.join(A, 'items', f'ammo_{t}.json'), 'w') as f:
        json.dump({'model': {'type': 'minecraft:model', 'model': f'{NS}:item/ammo_{t}'}}, f, indent=1)


# ----------------------------------------------------------------- звуки
SR = 44100


def t_axis(dur):
    return np.arange(int(SR * dur)) / SR


def lowpass(x, cutoff):
    spec = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(len(x), 1 / SR)
    spec *= 1.0 / (1.0 + (freqs / cutoff) ** 4)
    return np.fft.irfft(spec, len(x))


def highpass(x, cutoff):
    return x - lowpass(x, cutoff)


def noise(n):
    return np.array([rnd.gauss(0, 1) for _ in range(n)])


def tail(x, delay, gain, times):
    out = np.copy(x)
    d = int(SR * delay)
    for k in range(1, times + 1):
        sh = np.zeros_like(x)
        sh[d * k:] = x[:len(x) - d * k] * (gain ** k)
        out += lowpass(sh, 2500)
    return out


def shot_sound(dur, cutoff, thump, thump_dec, decay, crack, echo):
    t = t_axis(dur)
    n = len(t)
    body = lowpass(noise(n), cutoff) * np.exp(-t / decay)
    f = 40 + (thump - 40) * np.exp(-t / 0.03)
    thump_w = np.sin(2 * math.pi * np.cumsum(f) / SR) * np.exp(-t / thump_dec)
    cr = highpass(noise(n), 3000) * np.exp(-t / 0.008) * crack
    x = body * 1.0 + thump_w * 0.9 + cr
    if echo:
        x = tail(x, 0.07, 0.35, 3)
    return x


def click(freq=2400, dec=0.006, amp=1.0, dur=0.05):
    t = t_axis(dur)
    n = len(t)
    return (np.sin(2 * math.pi * freq * t) * 0.6 + highpass(noise(n), 1500) * 0.5) * np.exp(-t / dec) * amp


def place(base, snd, at):
    i = int(at * SR)
    end = min(len(base), i + len(snd))
    base[i:end] += snd[:end - i]


def seq(dur, items):
    x = np.zeros(int(SR * dur))
    for (snd, at) in items:
        place(x, snd, at)
    return x


def thunk(freq=170, dec=0.05, dur=0.18, amp=1.0):
    t = t_axis(dur)
    return np.sin(2 * math.pi * freq * t) * np.exp(-t / dec) * amp + lowpass(noise(len(t)), 700) * np.exp(-t / 0.02) * 0.4


def swish(dur=0.14, lo=500, hi=3500, amp=0.7):
    t = t_axis(dur)
    n = len(t)
    x = highpass(lowpass(noise(n), hi), lo) * np.sin(math.pi * t / dur) * amp
    return x


SOUNDS = {
    'pistol_shot': lambda: shot_sound(0.55, 5200, 150, 0.05, 0.09, 0.9, True),
    'revolver_shot': lambda: shot_sound(0.8, 3800, 110, 0.09, 0.14, 1.0, True),
    'smg_shot': lambda: shot_sound(0.3, 6500, 190, 0.03, 0.05, 0.9, False),
    'shotgun_shot': lambda: shot_sound(0.95, 2800, 85, 0.12, 0.2, 1.1, True),
    'rifle_shot': lambda: shot_sound(0.7, 4200, 130, 0.07, 0.12, 1.0, True),
    'empty': lambda: seq(0.12, [(click(3000, 0.004, 0.9), 0.0)]),
    'mag_out': lambda: seq(0.4, [(click(1800, 0.01, 0.9), 0.0), (thunk(260, 0.03, 0.12, 0.5), 0.1), (swish(0.1, 700, 3000, 0.3), 0.2)]),
    'mag_in': lambda: seq(0.4, [(swish(0.09, 700, 3000, 0.3), 0.0), (thunk(150, 0.05, 0.2, 0.9), 0.1), (click(2400, 0.008, 0.8), 0.19)]),
    'cylinder_open': lambda: seq(0.5, [(click(1500, 0.012, 0.9), 0.0), (click(2200, 0.006, 0.6), 0.12), (click(2200, 0.006, 0.6), 0.17), (click(2200, 0.006, 0.6), 0.22)]),
    'cylinder_close': lambda: seq(0.4, [(thunk(220, 0.03, 0.12, 0.7), 0.0), (click(2800, 0.01, 0.9), 0.05)]),
    'shell_load': lambda: seq(0.5, [(click(3200, 0.006, 0.7), 0.0), (thunk(300, 0.02, 0.08, 0.4), 0.02), (click(3000, 0.006, 0.7), 0.22), (thunk(300, 0.02, 0.08, 0.4), 0.24)]),
    'pump': lambda: seq(0.6, [(swish(0.12, 400, 2500, 0.5), 0.0), (click(1400, 0.012, 1.0), 0.1), (swish(0.1, 400, 2500, 0.5), 0.26), (click(1700, 0.012, 1.0), 0.34)]),
}
SOUND_EVENTS = {
    'gun.pistol.shot': 'pistol_shot', 'gun.revolver.shot': 'revolver_shot', 'gun.smg.shot': 'smg_shot',
    'gun.shotgun.shot': 'shotgun_shot', 'gun.rifle.shot': 'rifle_shot', 'gun.empty': 'empty',
    'gun.mag.out': 'mag_out', 'gun.mag.in': 'mag_in', 'gun.cylinder.open': 'cylinder_open',
    'gun.cylinder.close': 'cylinder_close', 'gun.shell.load': 'shell_load', 'gun.pump': 'pump',
}


def write_sound(name, data):
    peak = float(np.max(np.abs(data))) or 1.0
    data = data / peak * 0.9
    fade = int(SR * 0.004)
    data[-fade:] *= np.linspace(1, 0, fade)
    pcm = (data * 32767).astype('<i2')
    wav = os.path.join('/tmp', name + '.wav')
    with wave.open(wav, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    out = os.path.join(A, 'sounds', 'gun', name + '.ogg')
    r = subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-ac', '1', '-c:a', 'libvorbis', '-q:a', '4', out],
                       capture_output=True, text=True)
    if r.returncode != 0:
        raise SystemExit('ffmpeg (libvorbis) failed: ' + r.stderr)
    os.remove(wav)


# ----------------------------------------------------------------- сборка
def main():
    out_zip = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, '..', 'KazanWeapons-ResourcePack.zip')
    out_zip = os.path.abspath(out_zip)
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    for sub in ('textures/item', 'models/item', 'items', 'sounds/gun'):
        os.makedirs(os.path.join(A, sub))

    for wid, spec in WEAPONS.items():
        make_texture(wid, spec['palette'])
        build_model(wid, spec)
    for t, spec in AMMO.items():
        make_ammo_icon(t, spec)

    for name, fn in SOUNDS.items():
        write_sound(name, fn())
    events = {ev: {'sounds': [f'{NS}:gun/{f}'], 'subtitle': 'kazanweapons.subtitle.' + ev} for ev, f in SOUND_EVENTS.items()}
    for ev in events:
        del events[ev]['subtitle']
    with open(os.path.join(A, 'sounds.json'), 'w') as f:
        json.dump(events, f, indent=1)

    with open(os.path.join(ROOT, 'pack.mcmeta'), 'w', encoding='utf-8') as f:
        json.dump({'pack': {'description': 'Kazan Weapons — оружие для RP (Paper 1.21.11)',
                            'min_format': 75, 'max_format': 75}}, f, ensure_ascii=False, indent=1)

    icon = Image.new('RGBA', (64, 64), (22, 22, 26, 255))
    d = ImageDraw.Draw(icon)
    d.rectangle([4, 4, 59, 59], outline=(179, 32, 42, 255), width=3)
    d.text((18, 26), 'KAZAN', fill=(230, 230, 235, 255))
    d.text((14, 38), 'WEAPONS', fill=(179, 32, 42, 255))
    icon.save(os.path.join(ROOT, 'pack.png'))

    validate()

    if os.path.exists(out_zip):
        os.remove(out_zip)
    with zipfile.ZipFile(out_zip, 'w', zipfile.ZIP_DEFLATED) as z:
        for base, _, files in sorted(os.walk(ROOT)):
            for fn in sorted(files):
                full = os.path.join(base, fn)
                arc = os.path.relpath(full, ROOT).replace(os.sep, '/')
                zi = zipfile.ZipInfo(arc, date_time=(2026, 1, 1, 0, 0, 0))
                zi.compress_type = zipfile.ZIP_DEFLATED
                with open(full, 'rb') as fh:
                    z.writestr(zi, fh.read())
    sha1 = hashlib.sha1(open(out_zip, 'rb').read()).hexdigest()
    print('ZIP:', out_zip, os.path.getsize(out_zip), 'bytes')
    print('SHA1:', sha1)


def validate():
    ids = list(WEAPONS) + [f'ammo_{t}' for t in AMMO]
    for i in ids:
        for rel in (f'items/{i}.json', f'models/item/{i}.json'):
            json.load(open(os.path.join(A, rel)))
        png = Image.open(os.path.join(A, 'textures', 'item', i + '.png'))
        assert png.size == (16, 16), i
    json.load(open(os.path.join(A, 'sounds.json')))
    for f in set(SOUND_EVENTS.values()):
        assert os.path.getsize(os.path.join(A, 'sounds', 'gun', f + '.ogg')) > 500, f
    print('validate OK:', len(ids), 'items,', len(SOUND_EVENTS), 'sound events')


if __name__ == '__main__':
    main()
