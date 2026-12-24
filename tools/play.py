"""Plays the game by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder>
The slides made are read back from the app's own save, so a touch that only looks right does not pass.
Where the pieces lie is read from what the game tells a screen reader, and the shortest way out is worked out here again.
"""
import re, subprocess, sys, time
from pathlib import Path

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3])
PKG = "com.jeiel85.nungil.debug"; D = 2.625
OUT.mkdir(parents=True, exist_ok=True)

def adb(*a, raw=False, wait=240):
    # A command the emulator never answers is named at once, instead of holding the whole run until its time is up.
    try: r = subprocess.run(["adb", *a], capture_output=True, check=True, timeout=wait).stdout
    except subprocess.TimeoutExpired: print(f"FAILED adb {' '.join(a)[:90]} gave no answer in {wait} s", flush=True); raise
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true")
def steps(): m = re.search(r'name="log">([^<]*)<', save()); return [s for s in (m[1] if m else "").split(",") if s]
def number(): m = re.search(r'name="lane" value="(\d+)"', save()); return int(m[1]) if m else 1
def screen(tries=3):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the game: it is told to wait, and the screen is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if not m or not tries: return xml
    x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1)
    return screen(tries - 1)
def drag(a, b, ms=260): sh(f"input swipe {int(a[0])} {int(a[1])} {int(b[0])} {int(b[1])} {ms}"); time.sleep(.5)
def tap(p): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(.7)
def check(ok, what, seconds=6):
    """ok may be a function: it is then asked again for a few seconds. The game writes its save a moment after the screen shows the change,
    and on a slow emulator that moment can outlast the pause after a tap."""
    if callable(ok):
        end = time.time() + seconds; good = ok()
        while not good and time.time() < end: time.sleep(.5); good = ok()
        ok = good
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok: shot("failed"); raise SystemExit(what)
def wait(f, seconds=4):
    """What f gives, asked again for a few seconds while it gives nothing: the save and the screen reader's tree both lag a little behind a touch."""
    end = time.time() + seconds; v = f()
    while not v and time.time() < end: time.sleep(.5); v = f()
    return v
def press(p, done, what, seconds=8):
    """Taps p and waits for done. The emulator now and then loses a tap while the game is still warming up: it is then tapped once more, and that is said."""
    tap(p)
    if not wait(done, seconds): print("a second tap for:", what, flush=True); tap(p)
    check(done, what, seconds)
BULB = "하나 밀어 주기"; W = 1080; bar, gap = 60 * D, 20 * D; top, low = 128, 63
def measure(xml):
    """Where things are is taken from the game's own screen: the bars of the emulator are not always there, and then everything lies a little lower."""
    global top, low, H, bulb, again
    b = re.search(rf'content-desc="{BULB}"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml); t = re.search(r'text="\d+번째 [^"]*"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if b and t and abs((int(b[1]) + int(b[3])) / 2 - (W - 40 * D)) < 4:
        low = round(2400 - 30 * D - (int(b[2]) + int(b[4])) / 2); top = round((int(t[2]) + int(t[4])) / 2 - 30 * D)
    H = 2400 - top - low; bulb = (W - 16 * D - 24 * D, 2400 - low - 30 * D); again = (bulb[0] - 48 * D, bulb[1])
    print("bars", top, low, flush=True)
def start(n=None):
    sh(f"am force-stop {PKG}")
    if n:
        xml = f'<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><int name="lane" value="{n}" /></map>'
        subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'mkdir -p shared_prefs; cat > shared_prefs/play.xml'"], input=xml.encode(), check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.nungil.ui.MainActivity"); began = time.time()
    while "번째 눈길" not in screen():
        if time.time() - began > 40: check(False, "the game came up")
    time.sleep(1); measure(screen())

adb("install", "-r", DEBUG)
sh("settings put global hide_error_dialogs 1")  # dialogs about other apps of the emulator would cover the game
sh("cmd overlay enable com.android.internal.systemui.navbar.gestural || true"); time.sleep(3)
def settle(limit=90):
    """For a minute or so after the emulator says it is up it is still busy starting its own apps, and a touch or a save can then come seconds late.
    The game is started once the processors are mostly idle; after `limit` seconds it is started anyway. How idle they were is said either way."""
    def idle():
        try: a = [int(v) for v in sh("head -1 /proc/stat").split()[1:9]]; time.sleep(2); b = [int(v) for v in sh("head -1 /proc/stat").split()[1:9]]
        except (ValueError, subprocess.CalledProcessError): return None
        d = [y - x for x, y in zip(a, b)]; return d[3] / max(1, sum(d))
    began = time.time(); share = idle()
    while share is not None and share < .6 and time.time() - began < limit: time.sleep(3); share = idle()
    print("how busy the emulator is could not be read" if share is None else f"the emulator was {share:.0%} idle after {time.time() - began:.0f} s", flush=True)
settle(); start()

def pieces(xml=None):
    """The pieces as number -> [lies across, its row or column, how long, where it begins, its box on the screen]: the sled is 0."""
    xml = xml or screen(); out = {}
    for m in re.finditer(r'content-desc="(썰매|통나무 (\d+)), (\d+)행 (\d+)열부터 (가로|세로) (\d)칸"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
        across = m[5] == "가로"; row, col = int(m[3]) - 1, int(m[4]) - 1
        out[int(m[2] or 0)] = [across, row if across else col, int(m[6]), col if across else row, tuple(int(m[k]) for k in (7, 8, 9, 10))]
    if 0 not in out: check(False, "the field tells a screen reader where the sled lies")
    return out
def slides(ps, at):
    """Every slide that can be made when the pieces begin at `at`, as (which of them in order, where it comes to lie)."""
    order = sorted(ps); grid = set()
    for k, i in enumerate(order):
        for d in range(ps[i][2]): grid.add((ps[i][1], at[k] + d) if ps[i][0] else (at[k] + d, ps[i][1]))
    for k, i in enumerate(order):
        across, line, long = ps[i][:3]
        def free(o): return 0 <= o < 6 and ((line, o) if across else (o, line)) not in grid
        lo = hi = at[k]
        while free(lo - 1): lo -= 1
        while free(hi + long): hi += 1
        for to in range(lo, hi + 1):
            if to != at[k]: yield k, to
def solve(ps, at):
    """The fewest slides that bring the sled to the right edge, as (piece, where it comes to lie), worked out here without the game's help."""
    order = sorted(ps); seen = {at: None}; queue = [at]; head = 0
    while head < len(queue):
        now = queue[head]; head += 1
        if now[0] + ps[0][2] == 6:
            way = []
            while seen[now]: now, move = seen[now]; way.append(move)
            return way[::-1]
        for k, to in slides(ps, now):
            nxt = now[:k] + (to,) + now[k + 1:]
            if nxt not in seen: seen[nxt] = (now, (order[k], to)); queue.append(nxt)
    return None

shot("1-start")
ps = pieces(); order = sorted(ps); at = {i: ps[i][3] for i in order}
c = (ps[0][4][2] - ps[0][4][0]) / ps[0][2]; left = ps[0][4][0] - ps[0][3] * c; upper = ps[0][4][1] - ps[0][1] * c
check(ps[0][0] and ps[0][2] == 2 and c > 100 and order == list(range(len(ps))), f"the first lane has a sled and {len(ps) - 1} logs, on cells {c:.0f} wide")
def lying(): return tuple(at[i] for i in order)
way = solve(ps, lying()); check(way is not None and len(way) == 3, f"worked out here, the shortest way out takes {len(way or [])} slides")
def middle(i):
    across, line, long = ps[i][:3]
    return (left + (at[i] + long / 2) * c, upper + (line + .5) * c) if across else (left + (line + .5) * c, upper + (at[i] + long / 2) * c)
def push(i, to, ms=450):
    """Drags piece i by as many cells as it takes to begin at `to`."""
    x, y = middle(i); d = (to - at[i]) * c; drag((x, y), (x + d, y) if ps[i][0] else (x, y + d), ms)
can = list(slides(ps, lying()))
# A piece pushed against another, or against the bank, stays where it is.
stuck = next(((order[k], at[order[k]] + d) for k in range(len(order)) for d in (-1, 1) if (k, at[order[k]] + d) not in can and 0 <= at[order[k]] + d <= 6 - ps[order[k]][2]), None)
if stuck: push(*stuck); time.sleep(1.5); check(steps() == [], f"piece {stuck[0]} pushed against what lies in its way stayed where it was")
else: print("every piece of the first lane can move both ways: nothing to push against", flush=True)
# A piece dragged along its length comes to rest where it is let go; pushed on, it is still the one slide, and pushed back it is none.
i, to = way[0]; home = at[i]
push(i, to); check(lambda: steps() == [f"{i}:{home}:{to}"], f"piece {i} was slid from {home} to {to}"); at[i] = to
check(lambda: pieces()[i][3] == to, "and the field tells where it lies now")
press(again, lambda: steps() == [], "the button took the slide back"); at[i] = home
far = next(((order[k], t) for k, t in can if abs(t - at[order[k]]) >= 2), None)
if far:
    j, t = far; was = at[j]; near = was + (1 if t > was else -1)
    push(j, near); check(lambda: steps() == [f"{j}:{was}:{near}"], f"piece {j} was slid one cell"); at[j] = near
    push(j, t); check(lambda: steps() == [f"{j}:{was}:{t}"], "slid on, it is still the one slide"); at[j] = t
    push(j, was); check(lambda: steps() == [], "and slid back to where it lay, it is no slide at all"); at[j] = was
else: print("no piece of the first lane has two cells of room: sliding on was not tried", flush=True)
push(i, to); check(lambda: steps() == [f"{i}:{home}:{to}"], "the first slide of the way out was made again"); at[i] = to
start(); check(lambda: steps() == [f"{i}:{home}:{to}"] and pieces()[i][3] == to, "the field is as it was after a restart"); shot("2-sliding")
for j, t in way[1:]:
    n = len(steps()); was = at[j]; push(j, t); check(lambda: steps()[n:] == [f"{j}:{was}:{t}"], f"piece {j} was slid from {was} to {t}"); at[j] = t
check(lambda: "다음 눈길로" in screen() and "3번 밀어" in screen() and "가장 짧은 길이었어요" in screen(), "the sled went out after the three slides worked out here, and the game calls it the shortest way")
time.sleep(2); shot("3-done")
tap((540, 2400 - low - 24 * D - 28 * D)); time.sleep(1.5); check(lambda: number() == 2, "the next lane came")

def helped(times, what):
    """Presses help so many times, each press waiting for its slide to be written down."""
    for k in range(times):
        n = len(steps()); press(bulb, lambda: len(steps()) > n or "다음 눈길로" in screen(), f"{what}: help made slide {k + 1}", 12)
for n in (2, 7, 12, 16, 22, 26):
    start(n); helped(3, f"lane {n}"); time.sleep(1); shot(f"lane-{n:02d}")
# Help alone leads out of a long lane in exactly as many slides as the lane says is fewest.
for n, par in ((30, 12), (60, 22)):
    start(n); helped(par, f"lane {n}")
    check(lambda: "다음 눈길로" in screen() and f"{par}번 밀어" in screen() and "가장 짧은 길이었어요" in screen(), f"help led out of lane {n} in its {par} slides")
shot("lane-60-done")
start(14); tap((1080 - 8 * D - 24 * D, top + 30 * D)); time.sleep(6); shot("4-album")
for size in ("2400x1080", "1080x420", "420x1080"):  # a phone on its side, and a sliver of a split screen both ways
    sh(f"wm size {size}"); time.sleep(3); start(21); shot(f"size-{size}")
    w, h = map(int, size.split("x"))
    for x, y in ((.3, .6), (.7, .8), (.5, .5), (.2, .5)): tap((x * w, y * h))
sh("wm size reset"); time.sleep(3); start(23)
print(sh(f"monkey -p {PKG} -s 7 --throttle 15 --pct-touch 45 --pct-motion 45 --pct-rotation 5 --pct-syskeys 0 --pct-appswitch 5 --ignore-security-exceptions 3000 2>&1 | tail -3"))
sh("cmd statusbar collapse")  # the monkey sometimes leaves the shade of the system open over the game
# Other apps on the emulator crash too, so keep every trace but judge only by this game's.
crashes = adb("logcat", "-b", "crash", "-d"); (OUT / "crashes.txt").write_text(crashes, "utf-8")
check(f"Process: {PKG}" not in crashes and f">>> {PKG} <<<" not in crashes, "the game never crashed"); print(adb("logcat", "-d", "-s", "Nungil:W")[-300:])
sh("input keyevent 3"); time.sleep(1)  # home first: what the monkey left open is not in the way of the next start
adb("install", "-r", RELEASE); sh("am start -n com.jeiel85.nungil/.ui.MainActivity")
check(lambda: "com.jeiel85.nungil/" in sh("dumpsys activity activities | grep topResumed || true"), "the shrunk release build runs", 30); time.sleep(3); shot("5-release")
