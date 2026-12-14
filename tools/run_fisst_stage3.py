"""Frozen FISST Stage 3 driver. Requires Python 3.11+, psutil, JDK 17 and compiled test classes."""
import argparse
import datetime
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import time

import psutil

from fisst_stage3_oracle import assess, manifest, PHASES

MAIN = 'com.cra.figaro.test.modernization.FisstScanStudy'


def now():
    return datetime.datetime.now(datetime.timezone.utc).isoformat()


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def memory(proc):
    if sys.platform == 'win32':
        return psutil.Process(proc.pid).memory_info().peak_wset
    lines = Path(f'/proc/{proc.pid}/status').read_text().splitlines()
    return int(next(line.split()[1] for line in lines if line.startswith('VmHWM:'))) * 1024


def run(key, cp):
    # Fresh JVM per repetition. JVM waits after cleanup for OS high-water inspection.
    start = time.monotonic()
    info = dict(key=key, utc=now(), failure=None)
    args = ['java', '-XX:-UsePerfData', '-Xmx6g', '-Xss6m', '-cp', cp, MAIN, *map(str, key)]
    with subprocess.Popen(args, stdout=subprocess.PIPE, stdin=subprocess.PIPE, text=True) as proc:
        try:
            import threading
            expired = threading.Event()
            def stop():
                expired.set()
                proc.kill()
            timer = threading.Timer(300, stop)
            timer.start()
            try:
                for line in proc.stdout:
                    if line.startswith('FISST '):
                        info.update(json.loads(line[6:]))
                        info['peakBytes'] = memory(proc)
                        proc.stdin.write('done\n')
                        proc.stdin.flush()
                        break
                    print(line, file=sys.stderr, end='')
                if proc.wait() or expired.is_set() or 'peakBytes' not in info:
                    raise RuntimeError('timeout' if expired.is_set() else 'incomplete JVM output')
            finally:
                timer.cancel()
        except BaseException as exc:
            if proc.poll() is None:
                proc.kill()
            info['failure'] = repr(exc)
    info['wallSeconds'] = time.monotonic()-start
    return info


def save(path, data):
    with path.open('x', encoding='utf-8') as out:
        grant(path)
        json.dump(data, out, indent=2, allow_nan=False)
        out.write('\n')


def grant(path):
    if os.name == 'nt':
        from validation_support import access
        access(path)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('phase', choices=PHASES)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    output, phase = args.output, args.phase
    cp = os.environ['FISST_CLASSPATH']
    root = Path(__file__).resolve().parents[1]
    source = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True).strip()
    if subprocess.check_output(['git', 'status', '--porcelain'], cwd=root):
        raise ValueError('Freeze the clean candidate before sampling')
    fixture = root/'Figaro/src/test/resources/fisst-stage3-v1.txt'
    inputs = {fixture.name: digest(fixture)}
    for name in cp.split(os.pathsep):
        path = Path(name)
        if path.is_file():
            inputs[path.name] = digest(path)
        else:
            if not path.is_dir():
                raise ValueError('Missing classpath entry')
            for item in sorted(path.rglob('*.class')):
                inputs[str(item.relative_to(path))] = digest(item)
    provenance = dict(commit=source, inputs=inputs, python=sys.version, psutil=psutil.__version__,
                      java=subprocess.check_output(['java', '-XX:-UsePerfData', '-version'], stderr=subprocess.STDOUT, text=True))
    if phase == 'qualification':
        save(output/'freeze.json', provenance)
    else:
        if provenance != json.loads((output/'freeze.json').read_text()):
            raise ValueError('Candidate or toolchain changed')
        previous = [json.loads(row) for row in (output/'qualification.jsonl').read_text().splitlines()]
        result = assess(previous, 'qualification')
        if not result['passed'] or result != json.loads((output/'qualification.json').read_text()):
            raise ValueError('Qualification not cleared')
    rows = []
    target = output/f'{phase}.jsonl'
    with target.open('x', encoding='utf-8') as stream:
        grant(target)
        for key in manifest():
            if key[0] != phase:
                continue
            row = run(key, cp)
            rows.append(row)
            stream.write(json.dumps(row, allow_nan=False)+'\n')
            stream.flush()
            if row['failure'] or row['peakBytes'] > 8*1024**3 or row['seconds'] > 300:
                raise RuntimeError(row)
            if len(rows) % 16 == 0:
                print(now(), phase, key[1:3], len(rows), flush=True)
    result = assess(rows, phase)
    save(output/f'{phase}.json', result)
    print(now(), phase, result['attempts'], result['passed'])
    return 0 if result['passed'] else 1


if __name__ == '__main__':
    sys.exit(main())
