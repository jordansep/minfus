"""Mide cuánto tarda en verse cada pantalla de Minfus, con los datos de red y el procesador que usa.

Graba la pantalla y busca el momento en que deja de cambiar, así que cuenta lo que se ve, con sus animaciones. El reloj
empieza en el primer cambio después del toque. Grabar también gasta: sirve para comparar versiones medidas igual.
Hace los toques solo, como medir.py. Necesita ffmpeg y numpy.

    python cargas.py --serie SERIE --obra "Título" --capitulo "Chapter 100" --fuente Fuente --buscar "texto"
"""
import argparse
import json
import re
import statistics
import subprocess
import sys
import time
from datetime import datetime
from pathlib import Path

import numpy as np

import medir

WIDTH, HEIGHT = 108, 240
BLOCK = 6
# The clock and the navigation bar change on their own
TOP, BOTTOM = 12, 228
CHANGED = 12
REMOTE_VIDEO = '/data/local/tmp/minfus-carga.mp4'


def network_bytes(phone, uid):
    text = phone.shell('dumpsys netstats')
    match = re.search(rf'^\s*{uid} (\d+) \d+ (\d+) \d+\s*$', text, re.M)
    return (int(match[1]), int(match[2])) if match else (0, 0)


def read_frames(path):
    """The frames as small grey images, with the second each was shown."""
    probe = subprocess.run(
        ['ffprobe', '-v', 'error', '-select_streams', 'v', '-show_entries', 'frame=pts_time', '-of', 'csv=p=0', path],
        capture_output=True, text=True, check=True)
    times = [float(line.strip(',')) for line in probe.stdout.split()]
    raw = subprocess.run(
        ['ffmpeg', '-v', 'error', '-i', path, '-fps_mode', 'passthrough', '-vf', f'scale={WIDTH}:{HEIGHT}',
         '-pix_fmt', 'gray', '-f', 'rawvideo', '-'],
        capture_output=True, check=True).stdout
    frames = np.frombuffer(raw, np.uint8).reshape(-1, HEIGHT, WIDTH)[:, TOP:BOTTOM].astype(np.int16)
    count = min(len(times), len(frames))
    return times[:count], frames[:count]


def load_times(times, frames):
    """When half and nearly all of what changes looks as it ends up, in ms from the first change."""

    def blocks(difference):
        rows, columns = difference.shape[0] // BLOCK, difference.shape[1] // BLOCK
        cut = difference[:rows * BLOCK, :columns * BLOCK]
        return cut.reshape(rows, BLOCK, columns, BLOCK).mean(axis=(1, 3)) > CHANGED

    first, last = frames[0], frames[-1]
    changing = blocks(np.abs(last - first))
    if changing.sum() < 10:
        return None
    start = next(i for i, frame in enumerate(frames) if blocks(np.abs(frame - first)).sum() >= 3)
    settled = np.array([1 - (blocks(np.abs(frame - last)) & changing).sum() / changing.sum() for frame in frames])

    def since(share):
        # The last moment below the share, so a passing match doesn't count
        below = np.nonzero(settled[start:] < share)[0]
        index = start + (below[-1] + 1 if len(below) else 0)
        return round((times[min(index, len(times) - 1)] - times[start]) * 1000)

    return {'mitad_ms': since(0.5), 'completa_ms': since(0.97)}


def measure(phone, uid, seconds, act, video):
    recorder = subprocess.Popen(['adb', '-s', phone.serial, 'shell', 'screenrecord', '--size', '540x1200',
                                 '--bit-rate', '6000000', '--time-limit', str(seconds + 3), REMOTE_VIDEO])
    time.sleep(2)
    pid = phone.pid()
    cpu, received = phone.cpu_seconds(pid) if pid else 0, network_bytes(phone, uid)
    act()
    recorder.wait(timeout=seconds + 60)
    after = network_bytes(phone, uid)
    end_pid = phone.pid()
    if end_pid is None or (pid and end_pid != pid):
        return {'error': 'Minfus se cerró'}
    if not any(node.text or node.description for node in phone.nodes()):
        return {'error': 'Algo tapó a Minfus'}
    result = {
        'procesador_s': round(phone.cpu_seconds(end_pid) - cpu, 2),
        'bajado_kb': round((after[0] - received[0]) / 1000),
        'subido_kb': round((after[1] - received[1]) / 1000),
    }
    subprocess.run(['adb', '-s', phone.serial, 'pull', REMOTE_VIDEO, str(video)], capture_output=True, check=True)
    found = load_times(*read_frames(str(video)))
    video.unlink()
    return {'error': 'La pantalla no cambió'} if found is None else {**found, **result}


def open_details(phone, args):
    phone.open_library()
    return medir.history_cover(phone, args.obra)


def find_chapter(phone, args):
    phone.tap(open_details(phone, args))
    time.sleep(4)
    for _ in range(12):
        found = [n for n in phone.nodes() if n.text == args.capitulo and n.y < phone.height * 0.85]
        if found:
            return found[0]
        phone.swipe(0.7, 0.35, 500)
        time.sleep(1)
    raise medir.StepError('No encontré el capítulo pedido')


# Each load gets the app ready and returns what starts it

def load_start(phone, args):
    phone.shell(f'am force-stop {medir.APP}')
    phone.shell('am start -a android.intent.action.MAIN -c android.intent.category.HOME')
    launcher = phone.launcher()
    time.sleep(2)
    return lambda: phone.shell(f'am start -n {launcher}')


def load_tab(labels):
    def prepare(phone, args):
        phone.open_library()
        node = medir.tab(phone, labels)
        return lambda: phone.tap(node)
    return prepare


def load_library_again(phone, args):
    phone.open_library()
    library = medir.tab(phone, medir.LIBRARY)
    phone.tap(medir.tab(phone, medir.MORE))
    time.sleep(2)
    return lambda: phone.tap(library)


def load_inside(first_labels, labels):
    def prepare(phone, args):
        phone.open_library()
        phone.tap(medir.tab(phone, first_labels))
        time.sleep(2)
        node = phone.find(labels, where=lambda n: n.y < phone.height * 0.85)
        return lambda: phone.tap(node)
    return prepare


def load_details(phone, args):
    cover = open_details(phone, args)
    return lambda: phone.tap(cover)


def load_chapter(phone, args):
    chapter = find_chapter(phone, args)
    return lambda: phone.tap(chapter)


def load_source(phone, args):
    return load_inside(medir.BROWSE, (args.fuente,))(phone, args)


def load_global_search(phone, args):
    phone.open_library()
    phone.tap(medir.tab(phone, medir.BROWSE))
    time.sleep(2)
    phone.tap(phone.find(('Búsqueda global', 'Global search')))
    time.sleep(2)
    phone.tap(phone.find(('Todos', 'All')))
    phone.tap(phone.find(('Buscar…', 'Search…')))
    time.sleep(1)
    phone.shell(f"input text '{args.buscar.replace(' ', '%s')}'")
    time.sleep(1)
    return lambda: phone.shell('input keyevent ENTER')


# id: name, load, seconds recorded, rounds, what it needs
LOADS = {
    'C-ARRANQUE': ('Abrir la app en frío', load_start, 8, 5, ()),
    'C-BIBLIOTECA': ('Volver a la biblioteca', load_library_again, 4, 5, ()),
    'C-ACTUALIZACIONES': ('Abrir Actualizaciones', load_tab(('Actualizaciones', 'Updates')), 5, 5, ()),
    'C-HISTORIAL': ('Abrir Historial', load_tab(medir.HISTORY), 5, 5, ()),
    'C-EXTENSIONES': ('Abrir Extensiones', load_inside(medir.BROWSE, ('Extensiones', 'Extensions')), 6, 5, ()),
    'C-ESTADISTICAS': ('Abrir Estadísticas', load_inside(medir.MORE, ('Estadísticas', 'Statistics')), 5, 5, ()),
    'C-FICHA': ('Abrir una ficha', load_details, 6, 5, ('obra',)),
    'C-CAPITULO': ('Abrir un capítulo, siempre el mismo', load_chapter, 15, 5, ('obra', 'capitulo')),
    'C-FUENTE': ('Abrir una extensión', load_source, 15, 5, ('fuente',)),
    'C-BUSQUEDA': ('Búsqueda global en todas las extensiones', load_global_search, 60, 2, ('buscar',)),
}


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--serie', required=True)
    parser.add_argument('--solo', nargs='*')
    parser.add_argument('--obra', help='título de una obra de Historial; no se guarda')
    parser.add_argument('--capitulo', help='nombre exacto de un capítulo ya leído de esa obra; no se guarda')
    parser.add_argument('--fuente', help='extensión; no se guarda')
    parser.add_argument('--buscar', help='texto de la búsqueda global, sin tildes; no se guarda')
    parser.add_argument('--vueltas', type=int, help='en lugar de las de cada carga')
    parser.add_argument('--salida', type=Path, default=Path(__file__).parent / 'resultados')
    args = parser.parse_args()

    phone = medir.Phone(args.serie)
    uid = re.search(r'userId=(\d+)', phone.shell(f'dumpsys package {medir.APP}'))[1]
    data = {'contexto': medir.context(phone), 'cierres': medir.exits(phone), 'recorridos': {}}
    print(json.dumps(data['contexto'], ensure_ascii=False), flush=True)
    args.salida.mkdir(parents=True, exist_ok=True)
    base = args.salida / datetime.now().strftime('cargas-%Y%m%d-%H%M')

    for identifier, (name, prepare, seconds, rounds, needed) in LOADS.items():
        if args.solo and identifier not in args.solo:
            continue
        if any(not getattr(args, option) for option in needed):
            print(f'{identifier}: salteado, falta {needed}', flush=True)
            continue
        print(f'\n{identifier} · {name}', flush=True)
        results, failures = [], 0
        rounds = args.vueltas or rounds
        while len(results) < rounds and failures < 3:
            try:
                result = measure(phone, uid, seconds, prepare(phone, args), base.with_suffix('.mp4'))
            except (medir.StepError, subprocess.SubprocessError) as error:
                result = {'error': str(error)[:200]}
            print(f'  {result}', flush=True)
            if 'error' in result:
                failures += 1
            else:
                results.append(result)
        data['recorridos'][identifier] = {'nombre': name, 'vueltas': results}
        base.with_suffix('.json').write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding='utf-8')
        medir.write_report(base.with_suffix('.md'), data)
        for key in ('mitad_ms', 'completa_ms'):
            if results:
                print(f'  mediana {key}: {statistics.median(r[key] for r in results)}', flush=True)
    phone.shell('am start -a android.intent.action.MAIN -c android.intent.category.HOME')
    print(f'\nListo: {base.with_suffix(".md")}', flush=True)


if __name__ == '__main__':
    main()
