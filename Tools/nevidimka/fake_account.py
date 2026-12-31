#!/usr/bin/env python3
"""Fills the data of a freshly started app with a made-up account and made-up chats.

Only for the launch test: the emulator is offline, so nothing of this ever reaches Telegram.
  fake_account.py cache4.db userconfing.xml
"""
import base64
import re
import sqlite3
import struct
import sys
import time

NOW = int(time.time())
SELF = 1001


def i32(v):
    return struct.pack('<I', v & 0xffffffff)


def i64(v):
    return struct.pack('<q', v)


def string(s):
    b = s.encode()
    head = bytes([len(b)]) if len(b) < 254 else b'\xfe' + len(b).to_bytes(3, 'little')
    b = head + b
    return b + bytes(-len(b) % 4)


def user(uid, name, last='', own=False, contact=False, mutual=False, bot=False, phone=''):
    flags = 1 | 2 | (4 if last else 0) | (16 if phone else 0)
    flags |= own << 10 | contact << 11 | mutual << 12 | bot << 14
    data = i32(0xd10d979a) + i32(flags) + i32(uid) + i64(uid * 7) + string(name)
    data += string(last) if last else b''
    data += string(phone) if phone else b''
    return data + (i32(1) if bot else b'')


def group(cid, title):
    return i32(0x41cbf256) + i32(0) + i64(cid) + string(title) + i32(0x37c1011c) + i32(12) + i32(NOW) + i32(1)


def channel(cid, title, supergroup):
    flags = 1 << 8 if supergroup else 1 << 5
    return i32(0x4b1b7506) + i32(flags) + i32(cid) + i64(cid * 7) + string(title) + i32(0x37c1011c) + i32(NOW) + i32(0)


def vector(*items):
    return i32(0x1cb5c415) + i32(len(items)) + b''.join(items)


def voice(mid):
    """A voice message of 7 seconds; its file does not exist."""
    waveform = bytes((k * 37) % 256 for k in range(63))
    attribute = i32(0x9852f9c6) + i32(1 << 10 | 1 << 2) + i32(7) + bytes([len(waveform)]) + waveform
    document = i32(0x8fd4c4d8) + i32(0) + i64(mid) + i64(1) + string('') + i32(NOW) + string('audio/ogg') + i64(20000) + i32(2)
    return i32(0x9cb070d7) + i32(1) + document + vector(attribute)


def message(mid, kind, peer, sender, date, text, out, media=b''):
    # kind: constructor of the peer
    link = text.startswith('https://')
    flags = (1 << 8 if sender else 0) | (2 if out else 0) | (1 << 14 if kind == 0xbddde532 and not sender else 0)
    flags |= (1 << 9 if media else 0) | (1 << 7 if link else 0)
    data = i32(0x44f9b43d) + i32(flags) + i32(mid) + (i32(sender) if sender else b'')
    data += i32(kind) + i32(peer) + i32(date) + string(text) + media
    data += vector(i32(0x6ed02538) + i32(0) + i32(len(text))) if link else b''
    return data + string('')


def group_info(cid, members):
    participants = vector(*(i32(0xc02d4007) + i64(uid) + i64(members[0]) + i32(NOW) for uid in members))
    return i32(0x2633421b) + i32(0) + i64(cid) + string('') + i32(0x3cbc93f8) + i64(cid) + participants + i32(1) + i32(0x99622c0c) + i32(0)


LINK = 'https://www.instagram.com/reel/TestLink1/'


USER, GROUP, CHANNEL = 0x9db1bc6d, 0xbad0e5bb, 0xbddde532


def main(db_path, prefs_path):
    db = sqlite3.connect(db_path)
    users = {SELF: user(SELF, 'Test', 'Account', own=True, contact=True, phone='70000000000')}
    chats, dialogs = {}, []
    for i in range(14):
        uid = 2000 + i
        users[uid] = user(uid, 'Zinaida' if i == 3 else f'Friend {i + 1}', contact=i % 3 != 2, mutual=i % 3 == 0)
        dialogs.append((uid, USER, uid, uid))
    for i in range(12):
        chats[3000 + i] = group(3000 + i, f'Group {i + 1}') if i % 2 else channel(3000 + i, f'Supergroup {i + 1}', True)
        dialogs.append((-(3000 + i), GROUP if i % 2 else CHANNEL, 3000 + i, 2000))
    for i in range(8):
        chats[4000 + i] = channel(4000 + i, f'Channel {i + 1}', False)
        dialogs.append((-(4000 + i), CHANNEL, 4000 + i, 0))
    for i in range(3):
        uid = 5000 + i
        users[uid] = user(uid, f'Helper {i + 1}', bot=True)
        dialogs.append((uid, USER, uid, uid))
    # one more chat in the archive
    users[2100] = user(2100, 'Archived friend', contact=True)
    dialogs.append((2100, USER, 2100, 2100))

    for uid, data in users.items():
        db.execute('REPLACE INTO users VALUES(?, ?, ?, ?)', (uid, f'user {uid}', NOW - 60, data))
    for cid, data in chats.items():
        db.execute('REPLACE INTO chats VALUES(?, ?, ?)', (cid, f'chat {cid}', data))
        if cid < 4000 and cid % 2:
            # the members of a group: some of them have written nothing
            info = group_info(cid, [2000, 2001, 2002, 2003, 2004, SELF])
            db.execute('REPLACE INTO chat_settings_v2 VALUES(?, ?, 0, 0, 0, 0, 6)', (cid, info))
    db.execute('REPLACE INTO contacts VALUES(?, ?)', (2000, 1))
    mid = 100
    for n, (did, kind, peer, sender) in enumerate(dialogs):
        for k in range(12):
            mid += 1
            date = NOW - n * 1500 - (12 - k) * 60
            out = kind == USER and k % 3 == 1
            text, media = f'Message {k + 1} of the test', b''
            if kind != USER and sender:
                # a group: several members, another language, a voice message and a link
                out = k == 5
                sender = 2000 + k % 3
                text = '' if k == 10 else LINK if k == 11 else f'Привет! Это проверочное сообщение номер {k + 1}'
                media = voice(mid) if k == 10 else b''
            data = message(mid, kind, peer, SELF if out else sender, date, text, out, media)
            row = dict(mid=mid, uid=did, read_state=1 if k < 10 else 0, send_state=0, date=date, data=data, out=int(out), ttl=0,
                       media=-1, imp=0, mention=0, forwards=0, thread_reply_id=0, is_channel=int(kind == CHANNEL),
                       reply_to_message_id=0, group_id=0, reply_to_story_id=0)
            db.execute(f'REPLACE INTO messages_v2({", ".join(row)}) VALUES({", ".join("?" * len(row))})', list(row.values()))
        row = dict(did=did, date=date, unread_count=2 if n % 3 == 0 else 0, last_mid=mid, inbox_max=mid - 2, outbox_max=mid,
                   last_mid_i=0, unread_count_i=0, pts=1, date_i=0, pinned=2 if n == 3 else 1 if n == 5 else 0, flags=0,
                   folder_id=1 if did == 2100 else 0, unread_reactions=0, last_mid_group=None, ttl_period=0, unread_poll_votes=0)
        db.execute(f'REPLACE INTO dialogs({", ".join(row)}) VALUES({", ".join("?" * len(row))})', list(row.values()))
    db.commit()
    db.execute('PRAGMA wal_checkpoint(TRUNCATE)')
    db.close()

    with open(prefs_path, encoding='utf-8') as f:
        prefs = f.read()
    prefs = re.sub(r'\s*<string name="user">.*?</string>', '', prefs, flags=re.S)
    prefs = prefs.replace('<map />', '<map>\n</map>')
    own = base64.b64encode(users[SELF]).decode()
    prefs = prefs.replace('</map>', f'    <string name="user">{own}</string>\n</map>')
    if own not in prefs:
        sys.exit('The preferences have an unknown format')
    with open(prefs_path, 'w', encoding='utf-8') as f:
        f.write(prefs)
    print(f'{len(dialogs)} chats written')


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
