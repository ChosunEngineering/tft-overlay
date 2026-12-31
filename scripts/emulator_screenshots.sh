#!/usr/bin/env bash
# Captures README screenshots from the real APK on an Android emulator.
# Run by .github/workflows/emulator-screenshots.yml (adb already connected).
# Loads sample game data, starts the overlay, opens each tab and screencaps it.
set -u
PKG=com.chosunengineering.tftoverlay
# the Java package (namespace) kept its original name, so the class needs its full name
MAIN=$PKG/com.xanfiend.tftoverlay.MainActivity
OUT=docs/screenshots
mkdir -p "$OUT"

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell appops set $PKG SYSTEM_ALERT_WINDOW allow
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell settings put system accelerometer_rotation 0
# the emulator is slow enough that the launcher throws "isn't responding"
# dialogs, which cover the app — suppress them (test-harness setting)
adb shell settings put global hide_error_dialogs 1
adb shell settings put secure show_first_crash_dialog 0

shot(){ sleep 2; adb exec-out screencap -p > "$OUT/$1.png"; echo "saved $1"; }

# a sample deck, the same thing a player would pick by hand
deck(){
  python3 - <<'PY'
import json
from xml.sax.saxutils import escape
def u(n,r,s,i=(),m=""): return {"n":n,"r":r,"s":s,"i":list(i),"m":m}
units=[u("KaiSa",1,3,["Infinity Edge","Last Whisper","Giant Slayer"],"뒷줄 왼쪽 구석, 옆에 브라움"),
 u("Aurora",2,2),u("Senna",2,2,["Guinsoo's Rageblade"]),u("Braum",3,2,["Warmog's Armor","Gargoyle Stoneplate"]),
 u("KSante",3,2,["Bramble Vest"]),u("Mel",4,1),u("Lucian",4,2),u("Gnar",4,2)]
head="<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n"
open('/tmp/tft_deck.xml','w',encoding='utf-8').write(head+'<string name="title">예시 덱</string>\n<string name="units">'+escape(json.dumps(units,ensure_ascii=False))+'</string>\n</map>\n')
open('/tmp/tft_pool.xml','w').write(head+'<int name="cfg_paneltimeout" value="0" />\n<boolean name="cfg_privacy_seen" value="true" />\n</map>\n')
PY
  adb shell am force-stop $PKG
  adb shell "run-as $PKG mkdir -p shared_prefs"
  for f in tft_deck tft_pool; do adb shell "run-as $PKG sh -c 'cat > shared_prefs/$f.xml'" < /tmp/$f.xml; done
}

# tap the on-screen element whose text contains $1 (via a UI dump);
# any leftover "isn't responding" dialog is dismissed first
tap_text(){
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -q "t responding" /tmp/ui.xml; then echo "dismissing ANR dialog"; tap_text_once "Wait"; sleep 2; fi
  tap_text_once "$1"
}
tap_text_once(){
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  local xy
  xy=$(python3 - "$1" <<'PY'
import re,sys
s=open('/tmp/ui.xml',encoding='utf-8').read()
for m in re.finditer(r'<node [^>]*>',s):
    n=m.group(0)
    t=re.search(r'text="([^"]*)"',n)
    if t and sys.argv[1] in t.group(1):
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
        x1,y1,x2,y2=map(int,b.groups()); print((x1+x2)//2,(y1+y2)//2); break
PY
)
  if [ -n "$xy" ]; then adb shell input tap $xy; else echo "not found: $1"; fi
}

# tap the row holding text $1 near its right end, where the side list can't cover it
tap_row(){
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  local xy
  xy=$(python3 - "$1" <<'PY'
import re,sys
s=open('/tmp/ui.xml',encoding='utf-8').read()
W=int(re.search(r'bounds="\[0,0\]\[(\d+),',s).group(1))
for m in re.finditer(r'<node [^>]*>',s):
    n=m.group(0)
    if 'text="%s"'%sys.argv[1] in n:
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
        print(W*8//10,(int(b.group(2))+int(b.group(4)))//2); break
PY
)
  if [ -n "$xy" ]; then adb shell input tap $xy; else echo "not found: $1"; fi
}

# The overlay is not in the UI dump, so find its parts in a fresh screenshot:
# the first row is the only white block, the two buttons sit on the raised strip
# below it. $1 = first | recipes | all
tap_list(){
  adb exec-out screencap -p > /tmp/s.png
  local xy
  xy=$(python3 - "$1" <<'PY'
import sys
from PIL import Image
im=Image.open('/tmp/s.png').convert('RGB'); w,h=im.size; px=im.load()
near=lambda p,c: all(abs(a-b)<4 for a,b in zip(p,c))
def block(c,x0,x1,y0,y1,least):
    # only lines that are filled for a good part of their width, so text doesn't count
    rows=[]
    for y in range(y0,y1,2):
        xs=[x for x in range(x0,x1,3) if near(px[x,y],c)]
        if len(xs)*3>least: rows.append((y,min(xs),max(xs)))
        elif rows: break
    return (rows[0][1],rows[0][0],rows[0][2],rows[-1][0]) if rows else None
r=block((244,247,249),0,w//2,h//4,h,w//12)
if r:
    # the first row reads as a few strips between its two text lines: start from its top
    x,y=(r[0]+r[2])//2, r[1]+20
    if sys.argv[1]=='first': print(x,y)
    else:
        f=block((42,58,72),r[0],r[2],r[3]+10,h,(r[2]-r[0])*7//10)
        if f: print(f[0]+(f[2]-f[0])*(1 if sys.argv[1]=='recipes' else 3)//4,f[1]+40)
PY
)
  if [ -n "$xy" ]; then echo "$1 at $xy"; adb shell input tap $xy; else echo "list not found: $1"; fi
}

python3 -m pip install -q pillow 2>/dev/null || true
adb shell cmd locale set-app-locales $PKG --user 0 --locales ko-KR

# the app itself, portrait
adb shell settings put system user_rotation 0
deck
adb shell am start -n $MAIN
sleep 5
shot launch
tap_text "내 덱"
shot app-deck
adb shell input keyevent KEYCODE_BACK
sleep 1

# The overlay, landscape like the game. The home screen won't rotate, so the
# app's own plain trait page is the backdrop.
tap_text "오버레이 시작"            # starts the overlay, app goes to the background
sleep 4
adb shell am start -n $MAIN
sleep 2
tap_row "특성"
sleep 1
adb shell settings put system user_rotation 1
sleep 4
shot list
tap_list first
shot card
tap_list first                     # the same row again closes the card
sleep 1
tap_list recipes
shot items
tap_list all
shot deck
adb logcat -d -s AndroidRuntime:E | tail -40
ls -la "$OUT"
