#!/usr/bin/env python3
"""Small helper of the launch test: finds things on the screen of the emulator by their text.

  ui.py tap TEXT     taps the first element with this text or description
  ui.py hold TEXT    long tap
  ui.py texts        prints every text on the screen
  ui.py expect A B   fails unless all the texts are on the screen
  ui.py absent A B   fails if one of the texts is on the screen
  ui.py any A B      fails if none of the texts is on the screen
  ui.py link TEXT    taps a link in a message, near its beginning
  ui.py row N A B    fails unless the elements stand side by side from left to right, each at least N pixels wide
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.run(['adb', *args], capture_output=True, timeout=60).stdout.decode('utf-8', 'replace')


def screen():
    for _ in range(4):
        adb('shell', 'rm', '-f', '/sdcard/ui.xml')
        adb('shell', 'uiautomator', 'dump', '/sdcard/ui.xml')
        xml = adb('exec-out', 'cat', '/sdcard/ui.xml')
        if '<hierarchy' in xml:
            return [(n.get('text') or '', n.get('content-desc') or '', n.get('bounds')) for n in ET.fromstring(xml[xml.index('<'):]).iter('node')]
        time.sleep(2)
    sys.exit('The screen could not be read')


def find(nodes, wanted):
    wanted = wanted.lower()
    for same in (True, False):
        for text, desc, bounds in nodes:
            for value in (text.lower(), desc.lower()):
                if value and (value == wanted if same else wanted in value):
                    return bounds
    return None


def main(command, *args):
    nodes = screen()
    if command == 'texts':
        print('\n'.join(' | '.join(filter(None, (t, d))) for t, d, _ in nodes if t or d))
    elif command in ('tap', 'hold'):
        bounds = find(nodes, args[0])
        if not bounds:
            sys.exit(f'Not on the screen: {args[0]}')
        x1, y1, x2, y2 = map(int, re.findall(r'\d+', bounds))
        x, y = str((x1 + x2) // 2), str((y1 + y2) // 2)
        adb('shell', 'input', 'swipe', x, y, x, y, '900' if command == 'hold' else '40')
    elif command == 'link':
        found = [list(map(int, re.findall(r'\d+', b))) for t, d, b in nodes if args[0].lower() in f'{t} {d}'.lower()]
        if not found:
            sys.exit(f'Not on the screen: {args[0]}')
        x1, y1, x2, y2 = min(found, key=lambda b: (b[2] - b[0]) * (b[3] - b[1]))
        print('link at', x1, y1, x2, y2)
        x, y = str(x1 + (x2 - x1) * 35 // 100), str((y1 + y2) // 2)
        adb('shell', 'input', 'swipe', x, y, x, y, '40')
    elif command == 'row':
        end = 0
        for name in args[1:]:
            bounds = find(nodes, name)
            if not bounds:
                sys.exit(f'Not on the screen: {name}')
            x1, y1, x2, y2 = map(int, re.findall(r'\d+', bounds))
            print(name, x1, y1, x2, y2)
            if x1 < end or x2 - x1 < int(args[0]):
                sys.exit(f'{name} overlaps its neighbour or is too narrow')
            end = x2
    elif command == 'any':
        if not any(find(nodes, a) for a in args):
            sys.exit(f'None of these is here: {", ".join(args)}')
    else:
        wrong = [a for a in args if bool(find(nodes, a)) != (command == 'expect')]
        if wrong:
            sys.exit(f'{"Missing" if command == "expect" else "Must not be here"}: {", ".join(wrong)}')


if __name__ == '__main__':
    main(*sys.argv[1:])
