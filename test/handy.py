"""Bedient die echte App auf einem virtuellen Handy: einrichten, Uhr vorstellen, klingeln lassen, abhaken."""
import re, subprocess, sys, time, xml.etree.ElementTree as ET, os
from datetime import date, timedelta
os.makedirs('bilder', exist_ok=True)
PKG = 'plan25.rauchfrei'

def adb(*a, pruefe=True):
    r = subprocess.run(['adb', *a], capture_output=True, text=True, errors='replace')
    if pruefe and r.returncode: sys.exit(f'adb {a}: {r.stdout}{r.stderr}')
    return r.stdout
def sh(b, **k): return adb('shell', b, **k)
def bild(n):
    with open(f'bilder/{n}.png', 'wb') as f: f.write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
def vorn(): return PKG in sh('dumpsys activity activities | grep -i resumedactivity', pruefe=False)
def abstuerze(): # Abstürze und Hänger nur unserer App
    return sh('logcat -b crash -d', pruefe=False) if PKG in sh('logcat -b crash -d', pruefe=False) else sh(f'logcat -b events -d | grep am_anr | grep {PKG}', pruefe=False)
def ende(grund):
    with open('bilder/protokoll.txt', 'w', encoding='utf-8') as f: f.write(adb('logcat', '-b', 'all', '-d', pruefe=False))
    bild('fehler'); sys.exit(f'FEHLER: {grund}\n--- vorn: ' + sh('dumpsys activity activities | grep -i resumedactivity', pruefe=False) + '--- Protokoll:\n' + '\n'.join(log()[-15:]) + '\n--- Abstürze:\n' + abstuerze()[-4000:])
def oeffne():
    print(sh(f'am start -W -n {PKG}/.MainActivity 2>&1', pruefe=False), flush=True)
    for n in range(30):
        # Auf dem frischen virtuellen Handy starten die Google-Dienste neu und reißen Apps mit, die gerade WebView laden. Nur dann ein zweiter Versuch.
        if n == 8 and not vorn() and re.search(rf'am_kill.*{re.escape(PKG)}.*in dying proc com\.google', sh('logcat -b events -d', pruefe=False)):
            print('Google-Dienste haben die App mitbeendet, zweiter Start', flush=True); sh(f'am start -W -n {PKG}/.MainActivity')
        if vorn() and any(k.get('package') == PKG and k.get('text') for k in knoten()): return
        time.sleep(2)
    ende('App ist nicht nach vorn gekommen')
def knoten():
    for _ in range(6):
        sh('uiautomator dump /sdcard/d.xml', pruefe=False)
        x = adb('exec-out', 'cat', '/sdcard/d.xml', pruefe=False)
        try: return list(ET.fromstring(x[x.index('<'):]).iter('node'))
        except (ValueError, ET.ParseError): time.sleep(2)
    return []
def suche(t):
    for k in knoten():
        if t in (k.get('text') or '') + '|' + (k.get('content-desc') or ''):
            x1, y1, x2, y2 = map(int, re.findall(r'\d+', k.get('bounds')))
            if y2 - y1 > 8: return (x1 + x2) // 2, (y1 + y2) // 2
def tippe(t):
    for _ in range(8):
        p = suche(t)
        if p: sh(f'input tap {p[0]} {p[1]}'); time.sleep(1.5); return
        sh('input swipe 500 1300 500 700 300'); time.sleep(1)
    ende(f'nicht gefunden: {t}\n' + '\n'.join(k.get('text') for k in knoten() if k.get('text')))
def sperre(): # App zu, Handy gesperrt, Bildschirm aus und keine alte Meldung mehr offen
    sh('input keyevent HOME'); time.sleep(2); sh('am kill ' + PKG); sh('input keyevent SLEEP'); time.sleep(3)
    gleich((meldung(), bool(re.search(r'mWakefulness=(Asleep|Dozing)', sh('dumpsys power')))), (False, True), 'Handy liegt gesperrt da, Bildschirm aus')
def meldung(): return f'|{PKG}|1|' in sh('cmd notification list')
def log(): return [z.split('Plan25  :')[-1].split('Plan25:')[-1].strip() for z in adb('logcat', '-d', '-s', 'Plan25').splitlines() if 'Plan25' in z]
def klingel(): return [z for z in log() if z.startswith('klingelt')]
def warte(n, sek=60):
    for _ in range(sek):
        if len(klingel()) >= n: return
        time.sleep(1)
    ende(f'{n}. Klingeln fehlt')
def uhr(tag, zeit): sh(f"date {tag:%m%d}{zeit[:2]}{zeit[3:5]}{tag:%Y}.{zeit[6:]}"); time.sleep(2)
def gleich(a, b, was):
    if a != b: ende(f'{was}: erwartet {b}, war {a}')
    print('ok:', was, flush=True)

adb('root'); adb('wait-for-device'); time.sleep(3)
sh('settings put global auto_time 0'); sh('settings put global auto_time_zone 0', pruefe=False)
sh('cmd alarm set-timezone Europe/Vienna', pruefe=False); sh('setprop persist.sys.timezone Europe/Vienna')
sh('settings put system time_12_24 24')
sh('settings put global hide_error_dialogs 1') # der Startbildschirm des virtuellen Handys hängt anfangs; unsere App prüft abstuerze()
sh('am wait-for-broadcast-idle', pruefe=False); time.sleep(30)
heute = date(2027, 1, 1); start = heute + timedelta(days=1); uhr(heute, '18:00:00')
adb('install', '-r', 'bau/rauchfrei-plan.apk'); adb('logcat', '-c')
oeffne(); time.sleep(2); bild('1-einrichten')

tippe('Nichts davon trifft auf mich zu'); tippe('Plan starten'); time.sleep(2)
for k in knoten(): # über die Kennung, denn „Allow“ steht auch in der Frage selbst
    if (k.get('resource-id') or '').endswith('permission_allow_button'):
        x1, y1, x2, y2 = map(int, re.findall(r'\d+', k.get('bounds')))
        sh(f'input tap {(x1 + x2) // 2} {(y1 + y2) // 2}'); time.sleep(2)
bild('2-vor-dem-start')
gleich('POST_NOTIFICATIONS: granted=true' in sh(f'dumpsys package {PKG}'), True, 'Benachrichtigungen erlaubt')
gleich(log()[-1], f'Wecker gestellt: {start}T09:30', 'erster Wecker am nächsten Tag um 9:30')

# App zu, Handy gesperrt
sperre()
uhr(start, '09:29:50'); warte(1); time.sleep(3); bild('3-klingelt-gesperrt')
gleich(klingel()[-1], 'klingelt: Tablette 1 von 6', 'klingelt um 9:30 bei gesperrtem Handy')
gleich(log()[-1], f'Wecker gestellt: {start}T09:40', 'nächstes Klingeln nach 10 Minuten')
gleich('raw/klingel' in sh('dumpsys notification --noredact'), True, 'Meldung mit eigenem Klingelton')
gleich(meldung(), True, 'Meldung ist da')
gleich(vorn(), True, 'App öffnet sich über dem Sperrbildschirm')
uhr(start, '09:39:50'); warte(2); uhr(start, '09:49:50'); warte(3)
print('ok: klingelt um 9:40 und 9:50 weiter', flush=True)

sh('input keyevent WAKEUP'); sh('wm dismiss-keyguard'); time.sleep(2)
oeffne(); time.sleep(2); bild('4-faellig')
tippe('Tablette 1 abhaken'); time.sleep(2); bild('5-abgehakt')
gleich(log()[-1].startswith(f'Wecker gestellt: {start}T11:5'), True, 'nach dem Abhaken um 9:50 erst 2 Stunden später')
gleich(meldung(), False, 'Meldung ist nach dem Abhaken weg')
vorher = len(klingel())
uhr(start, '10:00:30'); time.sleep(5); gleich(len(klingel()), vorher, 'Ruhe nach dem Abhaken')
tippe('Tablette 2 abhaken'); bild('6-zu-frueh'); gleich(bool(suche('Noch nicht nehmen')), True, 'zu früh wird gesperrt'); tippe('Okay, ich warte')
stand = sh(f'cat /data/data/{PKG}/shared_prefs/plan.xml')

# Neustart ohne die App zu öffnen
gleich(abstuerze(), '', 'kein Absturz vor dem Neustart')
adb('reboot'); time.sleep(20); adb('wait-for-device')
for _ in range(90):
    if sh('getprop sys.boot_completed', pruefe=False).strip() == '1': break
    time.sleep(2)
adb('root'); adb('wait-for-device'); time.sleep(5)
for _ in range(90):
    if any('Wecker gestellt' in z for z in log()): break
    time.sleep(2)
else: ende('nach dem Neustart wurde kein Wecker gestellt')
gleich(sh(f'cat /data/data/{PKG}/shared_prefs/plan.xml'), stand, 'Häkchen überleben den Neustart')
adb('logcat', '-c'); uhr(start, '11:49:00'); time.sleep(3)
ziel = [z for z in log() if 'Wecker' in z][-1][-5:]
uhr(start, f'{ziel[:3]}{int(ziel[3:]) - 1:02d}:50'); warte(1)
gleich(klingel()[-1], 'klingelt: Tablette 2 von 6', f'klingelt nach dem Neustart um {ziel}')

# Nächster Morgen, gestern nur 2 von 6 genommen: Die App öffnet sich über der Sperre und darf den Alarm nicht selbst abstellen
sh('input keyevent WAKEUP'); sh('wm dismiss-keyguard'); time.sleep(2); oeffne(); tippe('Tablette 2 abhaken'); time.sleep(2)
sperre(); adb('logcat', '-c')
morgen = start + timedelta(days=1); uhr(morgen, '09:29:50'); warte(1); time.sleep(10); bild('7-naechster-morgen')
gleich(klingel()[-1], 'klingelt: Tablette 1 von 6', 'klingelt am nächsten Morgen um 9:30')
gleich(vorn(), True, 'App öffnet sich auch am nächsten Morgen')
gleich(meldung(), True, 'Alarm bleibt stehen, bis abgehakt wird')
gleich(abstuerze(), '', 'kein Absturz nach dem Neustart')
print('ALLES BESTANDEN')
