"""Mide el rendimiento de Minfus en un celular, según metricas-rendimiento.md (tanda 1).

Hace los toques solo: no hay que usar el celular mientras corre. Nunca borra datos. Los recorridos del lector abren un
capítulo ya leído, que sube en el historial, y X-13 actualiza la biblioteca de verdad, por eso hay que pedirlo aparte.

    python medir.py --serie SERIE --revisar                       solo lee: comprueba que todo se pueda medir
    python medir.py --serie SERIE --obra "Título" --fuente Fuente    corre la tanda, sin X-13
    python medir.py --serie SERIE --solo X-02                     corre solo esos recorridos
"""
import argparse
import html
import json
import re
import statistics
import subprocess
import sys
import threading
import time
from datetime import datetime
from pathlib import Path

APP = 'io.github.jordansep.minfus'
LAUNCH_CPU_SECONDS = 6
IDLE_SECONDS = 300
FROZEN_FRAME_MS = 700

SETTLE_SECONDS = 8
# The library update gives up after this long
UPDATE_TIMEOUT_SECONDS = 1800

# The texts to look for on screen, in Spanish and in English
LIBRARY = ('Biblioteca', 'Library')
HISTORY = ('Historial', 'History')
BROWSE = ('Explorar', 'Browse')
MORE = ('Más', 'More')
MENU = ('Más opciones', 'More options')
UPDATE_LIBRARY = ('Actualizar biblioteca', 'Update library')
UNREAD = ('Sin leer', 'Unread')


class StepError(Exception):
    """The screen isn't the one a walk expects."""


class Phone:
    def __init__(self, serial):
        self.serial = serial
        width, height = re.findall(r'size: (\d+)x(\d+)', self.shell('wm size'))[-1]
        self.width, self.height = int(width), int(height)

    def shell(self, command):
        result = subprocess.run(['adb', '-s', self.serial, 'shell', command], capture_output=True, timeout=60)
        return result.stdout.decode(errors='replace')

    def pid(self):
        pids = self.shell(f'pidof {APP}').split()
        return pids[0] if pids else None

    def cpu_seconds(self, pid):
        stat = self.shell(f'cat /proc/{pid}/stat')
        ticks_per_second = 100
        ticks = parse_cpu_ticks(stat)
        return None if ticks is None else ticks / ticks_per_second

    def rss_mb(self, pid):
        match = re.search(r'VmRSS:\s+(\d+) kB', self.shell(f'cat /proc/{pid}/status'))
        return int(match[1]) / 1024 if match else None

    def pss_mb(self):
        match = re.search(r'TOTAL PSS:\s+(\d+)', self.shell(f'dumpsys meminfo {APP}'))
        return int(match[1]) / 1024 if match else None

    def nodes(self):
        """What the app shows, leaving out anything over it, such as the notifications, so nothing else gets tapped.

        Slow, and it makes the app work, so never while recording.
        """
        command = ['adb', '-s', self.serial, 'exec-out', 'uiautomator', 'dump', '/dev/tty']
        xml = subprocess.run(command, capture_output=True, timeout=60).stdout.decode(errors='replace')
        nodes = [Node(tag) for tag in re.findall(r'<node [^>]*>', xml)]
        return [node for node in nodes if node.package == APP]

    def find(self, labels, timeout=15, where=lambda node: True):
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            for node in self.nodes():
                if (node.text in labels or node.description in labels) and where(node):
                    return node
            time.sleep(0.5)
        raise StepError(f'No encontré {labels[0]!r} en la pantalla')

    def tap(self, node):
        self.shell(f'input tap {node.x} {node.y}')

    def swipe(self, start, end, millis=150):
        """Vertical, with [start] and [end] as fractions of the screen's height."""
        self.shell(f'input swipe {self.width // 2} {int(self.height * start)} '
                   f'{self.width // 2} {int(self.height * end)} {millis}')

    def back(self):
        self.shell('input keyevent BACK')

    def is_app_on_top(self):
        activities = self.shell('dumpsys activity activities')
        top = re.search(r'topResumedActivity=.*', activities)
        return bool(top) and f' {APP}/' in top[0]

    def is_updating(self):
        return 'SystemForegroundService' in self.shell(f'dumpsys activity services {APP}')

    def open_library(self):
        """Starts over, so each round finds the app in the same state."""
        self.shell(f'am force-stop {APP}')
        self.shell(f'am start -W -n {self.launcher()}')
        time.sleep(SETTLE_SECONDS)
        self.find(LIBRARY)

    def launcher(self):
        command = f'cmd package resolve-activity --brief -c android.intent.category.LAUNCHER {APP}'
        return self.shell(command).split()[-1]

    def frames(self):
        return parse_frames(self.shell(f'dumpsys gfxinfo {APP}'))


class Node:
    def __init__(self, tag):
        def attribute(name):
            # A value holding double quotes comes in single ones
            return html.unescape(re.search(rf""" {name}=(["'])(.*?)\1""", tag)[2])

        self.text = attribute('text')
        self.description = attribute('content-desc')
        self.package = attribute('package')
        self.is_clickable = attribute('clickable') == 'true'
        self.left, self.top, self.right, self.bottom = map(int, re.findall(r'\d+', attribute('bounds')))
        self.x = (self.left + self.right) // 2
        self.y = (self.top + self.bottom) // 2

    def contains(self, other):
        return self.top <= other.y <= self.bottom and self.left <= other.x <= self.right


def parse_cpu_ticks(stat):
    # The process name, in parentheses, can hold spaces
    fields = stat.rpartition(')')[2].split()
    return int(fields[11]) + int(fields[12]) if len(fields) > 12 else None


def parse_frames(text):
    total = re.search(r'Total frames rendered: (\d+)', text)
    if not total:
        return None
    janky = re.search(r'^Janky frames: (\d+)', text, re.M)
    percentiles = {f'p{p}_ms': int(ms) for p, ms in re.findall(r'^(50|90|95|99)th percentile: (\d+)ms', text, re.M)}
    histogram_line = re.search(r'^HISTOGRAM: (.+)$', text, re.M)
    pairs = re.findall(r'(\d+)ms=(\d+)', histogram_line[1]) if histogram_line else []
    drawn = [(int(ms), int(count)) for ms, count in pairs if int(count) > 0]
    frame_count = int(total[1])
    return {
        'cuadros': frame_count,
        'tarde_%': round(100 * int(janky[1]) / frame_count, 2) if janky and frame_count else None,
        **percentiles,
        'peor_ms': max((ms for ms, _ in drawn), default=None),
        'congelados': sum(count for ms, count in drawn if ms >= FROZEN_FRAME_MS),
    }


def parse_fully_drawn(log):
    matches = re.findall(rf'Fully drawn {re.escape(APP)}/\S+: \+(?:(\d+)s)?(\d+)ms', log)
    if not matches:
        return None
    seconds, millis = matches[-1]
    return int(seconds or 0) * 1000 + int(millis)


def context(phone):
    battery = phone.shell('dumpsys battery')
    package = phone.shell(f'dumpsys package {APP}')
    dexopt = phone.shell('dumpsys package dexopt').partition(f'[{APP}]')[2]

    def find(pattern, text):
        match = re.search(pattern, text)
        return match[1] if match else None

    return {
        'fecha': datetime.now().isoformat(timespec='minutes'),
        'modelo': phone.shell('getprop ro.product.model').strip(),
        'android': phone.shell('getprop ro.build.version.release').strip(),
        'version': find(r'versionName=(\S+)', package),
        'version_code': find(r'versionCode=(\d+)', package),
        # Every release keeps Mihon's version, so only these tell one build from another
        'instalada': find(r'lastUpdateTime=(\S+ \S+)', package),
        'huella_apk': phone.shell(f'sha256sum $(pm path {APP} | grep base.apk | cut -d: -f2)')[:12],
        'compilacion': find(r'status=([\w-]+)', dexopt),
        'bateria_%': find(r'level: (\d+)', battery),
        'temperatura_c': int(find(r'temperature: (\d+)', battery) or 0) / 10,
        'ahorro_de_bateria': phone.shell('settings get global low_power').strip() == '1',
    }


def exits(phone):
    """The app's past exits: only when and why, since the rest can hold private details."""
    text = phone.shell(f'dumpsys activity exit-info {APP}')
    return [
        {'cuando': when, 'motivo': reason, 'detalle': detail}
        for when, reason, detail in re.findall(
            r'timestamp=(\S+ \S+).*?reason=\d+ \(([^)]*)\) subreason=\d+ \(([^)]*)\)', text, re.S
        )
    ]


def launches(phone, rounds):
    component = phone.launcher()
    results = {'frio': [], 'caliente_ms': []}
    # The first round warms up the phone and is dropped
    for index in range(rounds + 1):
        phone.shell(f'am force-stop {APP}')
        time.sleep(2)
        phone_time = phone.shell("date '+%m-%d %H:%M:%S.000'").strip()
        first_frame = re.search(r'TotalTime: (\d+)', phone.shell(f'am start -W -n {component}'))
        time.sleep(LAUNCH_CPU_SECONDS)
        cpu = phone.cpu_seconds(phone.pid())
        log = phone.shell(f"logcat -d -t '{phone_time}' -s ActivityTaskManager:I")
        phone.shell('am start -a android.intent.action.MAIN -c android.intent.category.HOME')
        time.sleep(2)
        hot = re.search(r'TotalTime: (\d+)', phone.shell(f'am start -W -n {component}'))
        if index == 0:
            continue
        results['frio'].append({
            'primer_cuadro_ms': int(first_frame[1]) if first_frame else None,
            'biblioteca_visible_ms': parse_fully_drawn(log),
            'procesador_s': cpu,
        })
        if hot:
            results['caliente_ms'].append(int(hot[1]))
        print(f'  arranque {index}/{rounds}: {results["frio"][-1]}')
    return results


def record(phone, wait):
    """Records the app until [wait] returns. A process that dies midway leaves the round without numbers."""
    pid = phone.pid()
    if pid is None:
        return {'error': 'Minfus no está abierta'}
    phone.shell(f'dumpsys gfxinfo {APP} reset')
    cpu_before = phone.cpu_seconds(pid)
    peak_rss = [0.0]
    stop = threading.Event()

    def watch_memory():
        while not stop.wait(1):
            peak_rss[0] = max(peak_rss[0], phone.rss_mb(pid) or 0)

    watcher = threading.Thread(target=watch_memory, daemon=True)
    watcher.start()
    started = time.monotonic()
    wait()
    seconds = time.monotonic() - started
    stop.set()
    watcher.join()

    if phone.pid() != pid:
        return {'error': 'Minfus se cerró durante la vuelta'}
    cpu_after = phone.cpu_seconds(pid)
    # Before meminfo, which pauses the app
    frames = phone.frames() or {}
    return {
        'duracion_s': round(seconds, 1),
        'procesador_s': round(cpu_after - cpu_before, 2),
        **frames,
        'memoria_max_mb': round(peak_rss[0]),
        'memoria_final_mb': round(phone.pss_mb() or 0),
    }


def tab(phone, labels):
    return phone.find(labels, where=lambda node: node.y > phone.height * 0.85)


def history_cover(phone, title):
    phone.tap(tab(phone, HISTORY))
    time.sleep(2)
    row = phone.find((title,))
    covers = [n for n in phone.nodes() if n.is_clickable and n.right < row.left and n.top <= row.y <= n.bottom]
    if not covers:
        raise StepError('No encontré la portada de la obra en Historial')
    return covers[0]


def read_chapter(phone, title):
    """A read chapter well below the newest ones, so reading past its end stays among read chapters."""
    phone.tap(history_cover(phone, title))
    time.sleep(4)
    for _ in range(2):
        phone.swipe(0.7, 0.2, 300)
        time.sleep(1.5)
    nodes = phone.nodes()
    rows = [n for n in nodes if n.is_clickable and n.left == 0 and n.right == phone.width
            and phone.height * 0.3 < n.y < phone.height * 0.8]
    for row in rows:
        inside = [n for n in nodes if n is not row and row.contains(n)]
        is_untouched = not any(n.description in UNREAD or re.match(r'(Pág|Page)', n.text) for n in inside)
        if is_untouched and any(re.search(r'\d', n.text) for n in inside):
            return row
    raise StepError('No encontré un capítulo ya leído')


# Each walk gets the app ready and returns the gestures to record

def walk_tabs(phone, args):
    phone.open_library()
    more, library = tab(phone, MORE), tab(phone, LIBRARY)

    def gestures():
        for _ in range(5):
            phone.tap(more)
            time.sleep(1.5)
            phone.tap(library)
            time.sleep(1.5)
    return gestures


def walk_library(phone, args):
    phone.open_library()

    def gestures():
        for _ in range(14):
            phone.swipe(0.75, 0.25)
        # Fewer than down: pulling the list past its top would start a library update
        for _ in range(11):
            phone.swipe(0.25, 0.75)
        time.sleep(1)
    return gestures


def walk_details(phone, args):
    phone.open_library()
    cover = history_cover(phone, args.obra)

    def gestures():
        phone.tap(cover)
        time.sleep(4)
        for _ in range(5):
            phone.swipe(0.7, 0.25)
            time.sleep(0.5)
    return gestures


def walk_open_chapter(phone, args):
    phone.open_library()
    chapter = read_chapter(phone, args.obra)

    def gestures():
        phone.tap(chapter)
        time.sleep(8)
    return gestures


def open_reader(phone, args):
    phone.open_library()
    phone.tap(read_chapter(phone, args.obra))
    time.sleep(SETTLE_SECONDS)


def walk_read(phone, args):
    open_reader(phone, args)

    def gestures():
        for _ in range(20):
            phone.swipe(0.7, 0.3, 400)
            time.sleep(3)
    return gestures


def walk_long_strip(phone, args):
    open_reader(phone, args)

    def gestures():
        for _ in range(30):
            phone.swipe(0.8, 0.2)
        time.sleep(1)
    return gestures


def walk_browse(phone, args):
    phone.open_library()
    phone.tap(tab(phone, BROWSE))
    time.sleep(2)
    source = phone.find((args.fuente,))

    def gestures():
        phone.tap(source)
        time.sleep(6)
        for _ in range(5):
            phone.swipe(0.75, 0.25)
            time.sleep(2.5)
    return gestures


def walk_update(phone, args):
    phone.open_library()
    phone.tap(phone.find(MENU))
    time.sleep(1)
    update = phone.find(UPDATE_LIBRARY)

    def gestures():
        phone.tap(update)
        time.sleep(5)
        deadline = time.monotonic() + UPDATE_TIMEOUT_SECONDS
        while phone.is_updating() and time.monotonic() < deadline:
            time.sleep(2)
    return gestures


# id: name, walk, rounds, what it needs
WALKS = {
    'X-01': ('Volver a la biblioteca, 5 veces', walk_tabs, 5, None),
    'X-02': ('Deslizar la biblioteca', walk_library, 5, None),
    'X-04': ('Abrir una ficha y deslizar sus capítulos', walk_details, 5, 'obra'),
    'X-06': ('Abrir un capítulo leído', walk_open_chapter, 5, 'obra'),
    'X-07': ('Leer despacio, 20 avances', walk_read, 3, 'obra'),
    'X-08': ('Deslizar rápido el capítulo', walk_long_strip, 3, 'obra'),
    'X-10': ('Explorar una extensión', walk_browse, 5, 'fuente'),
}
UPDATE_ID = 'X-13'
UPDATE_WALK = ('Actualizar la biblioteca', walk_update, 1, None)


def walk(phone, prepare, rounds, args):
    """Runs a walk, dropping its first round, which warms up the caches. Fails after two bad rounds."""
    is_warmed_up = rounds == 1
    results, failures = [], 0
    while len(results) < rounds and failures < 2:
        try:
            result = record(phone, prepare(phone, args))
            if 'error' not in result and not phone.is_app_on_top():
                result = {'error': 'Minfus dejó de estar en pantalla'}
        except StepError as error:
            result = {'error': str(error)}
        if 'error' in result:
            failures += 1
            print(f'  descartada: {result["error"]}', flush=True)
        elif not is_warmed_up:
            is_warmed_up = True
        else:
            results.append(result)
            print(f'  vuelta {len(results)}/{rounds}: {result}', flush=True)
    return results


def summary(rounds):
    """The median and the range of each number over the rounds."""
    keys = [key for key in (rounds[0] if rounds else {}) if key != 'error']
    rows = {}
    for key in keys:
        values = [r[key] for r in rounds if r.get(key) is not None]
        if values:
            rows[key] = {'mediana': round(statistics.median(values), 2), 'min': min(values), 'max': max(values)}
    return rows


def write_report(path, data):
    lines = ['# Resultados de rendimiento', '']
    lines += [f'- {key}: {value}' for key, value in data['contexto'].items()]
    sections = [('Arranque en frío', data.get('arranque', {}).get('frio', []))]
    hot = data.get('arranque', {}).get('caliente_ms', [])
    sections.append(('Arranque en caliente', [{'primer_cuadro_ms': ms} for ms in hot]))
    sections += [(f'{key} · {value["nombre"]}', value['vueltas']) for key, value in data['recorridos'].items()]
    for title, rounds in sections:
        if not rounds:
            continue
        lines += ['', f'## {title} ({len(rounds)} vueltas)', '', '| Medida | Mediana | Mínimo | Máximo |',
                  '| --- | --- | --- | --- |']
        lines += [f'| {k} | {v["mediana"]} | {v["min"]} | {v["max"]} |' for k, v in summary(rounds).items()]
    lines += ['', '## Cierres registrados por Android', '']
    lines += [f'- {e["cuando"]}: {e["motivo"]} ({e["detalle"]})' for e in data['cierres']] or ['Ninguno.']
    path.write_text('\n'.join(lines) + '\n', encoding='utf-8')


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--serie', required=True)
    parser.add_argument('--revisar', action='store_true')
    parser.add_argument('--solo', nargs='*', help='ids de recorridos; ARRANQUE, QUIETA y X-13 también valen')
    parser.add_argument('--obra', help='título de una obra de Historial con más de 20 capítulos leídos; no se guarda')
    parser.add_argument('--fuente', help='extensión para X-10; no se guarda')
    parser.add_argument('--arranques', type=int, default=10)
    parser.add_argument('--salida', type=Path, default=Path(__file__).parent / 'resultados')
    args = parser.parse_args()

    phone = Phone(args.serie)
    data = {'contexto': context(phone), 'cierres': exits(phone), 'recorridos': {}}
    print(json.dumps(data['contexto'], ensure_ascii=False, indent=2))
    if data['contexto']['ahorro_de_bateria']:
        print('AVISO: el ahorro de batería está activado y cambia los resultados.')
    if data['contexto']['compilacion'] != 'speed-profile':
        print('AVISO: la app no está precompilada; no compares con mediciones que sí lo estén.')

    if args.revisar:
        pid = phone.pid()
        reading = {
            'procesador_s': pid and phone.cpu_seconds(pid),
            'memoria_residente_mb': pid and phone.rss_mb(pid),
            'cuadros': phone.frames(),
            'cierres': data['cierres'],
        }
        print(json.dumps(reading, ensure_ascii=False, indent=2))
        return

    def wanted(identifier):
        return not args.solo or identifier in args.solo

    args.salida.mkdir(parents=True, exist_ok=True)
    base = args.salida / datetime.now().strftime('%Y%m%d-%H%M')

    def save():
        base.with_suffix('.json').write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding='utf-8')
        write_report(base.with_suffix('.md'), data)

    if wanted('ARRANQUE'):
        print('\nArranque', flush=True)
        data['arranque'] = launches(phone, args.arranques)
        save()
    walks = dict(WALKS)
    if args.solo and UPDATE_ID in args.solo:
        walks[UPDATE_ID] = UPDATE_WALK
    for identifier, (name, prepare, rounds, needed) in walks.items():
        if not wanted(identifier):
            continue
        print(f'\n{identifier} · {name}', flush=True)
        if needed and not getattr(args, needed):
            print(f'  salteado: falta --{needed}')
            continue
        data['recorridos'][identifier] = {'nombre': name, 'vueltas': walk(phone, prepare, rounds, args)}
        save()
    if wanted('QUIETA'):
        print('\nP-02 · App quieta, 5 minutos', flush=True)
        phone.open_library()
        idle = record(phone, lambda: time.sleep(IDLE_SECONDS))
        data['recorridos']['P-02'] = {'nombre': 'App quieta', 'vueltas': [] if 'error' in idle else [idle]}
        print(f'  {idle}')
        save()
    print(f'\nListo: {base.with_suffix(".md")}')


if __name__ == '__main__':
    main()
