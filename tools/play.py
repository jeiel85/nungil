"""Plays the game by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder> [play | shell]
Two parts that do not need each other (CI runs them side by side): "play" is the lanes themselves, in other shapes of screen too, and a monkey; "shell" is what is around them: the studio's mark,
the title, its pages, the map of lanes, going on with a lane, the shop, the ads (Google's test ads) and the release build. Without a part named, both.
The slides made are read back from the app's own save, so a touch that only looks right does not pass.
Where the pieces lie is read from what the game tells a screen reader, and the shortest way out is worked out here again.
The debug build says to the log (tag "nungil") which screen is up ("screen logo -", "screen title -", "screen title settings", "screen map -", "screen play 12"),
what the ads do ("ads ready", "ads banner loaded", "ads between shown", ...) and what the shop knows ("shop closed NoPlay").
It is opened in the lane that was written down with --ez play true, without ads with --ez ads false, and with a full-screen ad due after the very first lane with --ez eager true.
Whether a test ad comes is up to the emulator's network, so both answers are taken.
"""
import queue, re, subprocess, sys, threading, time
from pathlib import Path

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3]); PART = sys.argv[4] if len(sys.argv) > 4 else ""
PKG = "com.jeiel85.nungil.debug"; ACT = "com.jeiel85.nungil.ui.MainActivity"; D = 2.625
OUT.mkdir(parents=True, exist_ok=True)

def adb(*a, raw=False, wait=240):
    # A command the emulator never answers is named at once, instead of holding the whole run until its time is up.
    try: r = subprocess.run(["adb", *a], capture_output=True, check=True, timeout=wait).stdout
    except subprocess.TimeoutExpired: print(f"FAILED adb {' '.join(a)[:90]} gave no answer in {wait} s", flush=True); raise
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true") if PKG.endswith(".debug") else ""
def steps(): m = re.search(r'name="log">([^<]*)<', save()); return [s for s in (m[1] if m else "").split(",") if s]
def trail(): m = re.search(r'name="trail">([^<]*)<', save()); return m[1] if m else None
def flag(name): m = re.search(rf'name="{name}" value="(true|false)"', save()); return None if m is None else m[1] == "true"
def number(): m = re.search(r'name="lane" value="(\d+)"', save()); return int(m[1]) if m else 1
def turn(way):
    """Turns the emulator (1: on its side, 0: upright). Now and then it takes no notice: then it is asked again, and that is said."""
    for k in range(6):
        sh(f"settings put system accelerometer_rotation 0; settings put system user_rotation {way}; wm user-rotation lock {way} 2>/dev/null || true"); end = time.time() + 8
        while time.time() < end:
            m = re.search(r"mCurrentRotation=(?:ROTATION_)?(\d+)", sh("dumpsys window displays")); time.sleep(1)
            if m and (int(m[1]) in (1, 90)) == (way == 1): return
        print("the emulator was asked again to turn", flush=True)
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
def nodes(xml):
    """Everything on the screen that has words to it, as (its words, its box)."""
    return [(re.sub(r"&#10;|&amp;", " ", m[1] or m[2]), tuple(int(v) for v in m.groups()[2:])) for m in re.finditer(r'text="([^"]*)" [^>]*?content-desc="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml) if m[1] or m[2]]
def find(words, xml=None, starts=False):
    """The middle of what has these words, or None."""
    b = next((b for w, b in nodes(xml or screen()) if (w.startswith(words) if starts else w == words)), None)
    return b and ((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
def named(words, xml=None, starts=False): return find(words, xml, starts) is not None
def shown(words, xml=None): return any(words in w for w, b in nodes(xml or screen()))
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
    sh(f"am start -W -n {PKG}/{ACT} --ez play true --ez ads false"); began = time.time()
    while not any(w in screen() for w in (BULB, "다음 눈길로")):
        if time.time() - began > 40: check(False, "the game came up")
    time.sleep(1); measure(screen())

sh("settings put secure immersive_mode_confirmations confirmed")  # the system's note about full screens would lie over the ad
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

def the_lanes():
    settle(); start()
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
    check(lambda: trail() == "1;3", "the trail has the lane, with its three slides"); check(named("눈송이 3개"), "three snowflakes for the shortest way")
    x, y = find("다음 눈길로"); tap((x, y)); check(lambda: number() == 2, "the next lane came")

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
    for size in ("2400x1080", "1080x420", "420x1080"):  # a phone on its side, and a sliver of a split screen both ways
        sh(f"wm size {size}"); time.sleep(3); start(21); shot(f"size-{size}")
        w, h = map(int, size.split("x"))
        for x, y in ((.3, .6), (.7, .8), (.5, .5), (.2, .5)): tap((x * w, y * h))

def the_monkey():
    sh("wm size reset"); time.sleep(3); start(23)
    print(sh(f"monkey -p {PKG} -s 7 --throttle 15 --pct-touch 45 --pct-motion 45 --pct-rotation 5 --pct-syskeys 0 --pct-appswitch 5 --ignore-security-exceptions 3000 2>&1 | tail -3"))
    sh("cmd statusbar collapse")  # the monkey sometimes leaves the shade of the system open over the game

class Log:
    """What the debug build says as it happens: which screen is up, what the ads and the shop do."""
    def __init__(self):
        subprocess.run(["adb", "logcat", "-c"], check=False, timeout=60)
        self.p = subprocess.Popen(["adb", "logcat", "-v", "raw", "-s", "nungil:D"], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
        self.q = queue.Queue(); self.all = []
        threading.Thread(target=self.read, daemon=True).start()
    def read(self):
        for line in self.p.stdout: self.q.put(line.decode("utf-8", "replace").strip())
    def note(self):
        """A mark: how much was said up to now."""
        while not self.q.empty(): self.all.append(self.q.get())
        return len(self.all)
    def heard(self, words, seconds, mark=0):
        """The first thing said since the mark that begins with one of these words (parted by |), or None when nothing did in time."""
        end = time.time() + seconds
        while True:
            self.note(); got = next((l for l in self.all[mark:] if any(l.startswith(w) for w in words.split("|"))), None)
            if got or time.time() > end: return got
            time.sleep(.2)
log = None
MENU = ("눈길", "눈길 지도", "놀이 방법", "설정", "만든 이들"); CLOSED = ("이 기기에서는 Play 결제를 쓸 수 없어요.", "아직 판매를 시작하지 않았어요.", "Play 스토어에 닿지 못했어요.")

def title(xml=None):
    """The title's parts and where they are, once all of them are there: its name, the red board, and the rest of the menu."""
    n = nodes(xml or screen()); out = {w: b for w, b in n if w in MENU or w == "게임 시작" or w.startswith("이어 가기")}
    return out if all(w in out for w in MENU) and len(out) == len(MENU) + 1 else None
def opened(what, extras="--ez ads false"):
    """Opens the game as a player does, and waits for the title."""
    mark = log.note(); sh("input keyevent 3"); sh(f"am force-stop {PKG}"); sh(f"am start -n {PKG}/{ACT} {extras}")
    check(lambda: title() is not None, f"{what}: the title comes up", 60); return title()
def goto(words, then, what, starts=False, seconds=10):
    """Touches what has these words, and waits for the game to say that the screen it leads to is up. (A touch the emulator loses is made once more, and that is said.)"""
    p = wait(lambda: find(words, starts=starts), 8); check(p is not None, f"{what}: {words} is there to be touched"); mark = log.note(); tap(p)
    if log.heard(then, seconds / 2, mark) is None: print("a second tap for:", what, flush=True); p = find(words, starts=starts); p and tap(p)
    check(log.heard(then, seconds, mark) is not None, what)
def back(then, what): mark = log.note(); sh("input keyevent 4"); check(log.heard(then, 8, mark) is not None, what)
def front(): return PKG + "/" in sh("dumpsys activity activities | grep topResumed || true")
def inside(t, wide, high):
    """Whether every part is on the screen, and none lies on another."""
    b = list(t.values()); return all(0 <= x0 < x1 <= wide and 0 <= y0 < y1 <= high for x0, y0, x1, y1 in b) and not any(p[0] < q[2] - 2 and q[0] < p[2] - 2 and p[1] < q[3] - 2 and q[1] < p[3] - 2 for k, p in enumerate(b) for q in b[k + 1:])
def ways():
    """How the pieces lie now: the field's measures for dragging, and the shortest way out from here."""
    ps = pieces(); order = sorted(ps); at = {i: ps[i][3] for i in order}; return ps, at, solve(ps, tuple(at[i] for i in order))
def slide(ps, at, i, to):
    """Drags piece i to where it begins at `to`, by its own box on the screen."""
    x0, y0, x1, y1 = ps[i][4]; c = ((x1 - x0) if ps[i][0] else (y1 - y0)) / ps[i][2]; x, y = (x0 + x1) / 2, (y0 + y1) / 2; d = (to - at[i]) * c
    drag((x, y), (x + d, y) if ps[i][0] else (x, y + d), 450)
def lane_out(what):
    """Makes the shortest way out of the lane that is up, slide by slide."""
    ps, at, way = ways(); check(way is not None, f"{what}: there is a way out")
    for i, to in way:
        slide(ps, at, i, to); at[i] = to
        if (i, to) != way[-1]:
            check(lambda: pieces()[i][3] == to, f"{what}: piece {i} lies at {to}"); ps = pieces()
    check(lambda: named("다음 눈길로"), f"{what}: the sled is out", 15); return len(way)

def the_shell():
    # Opened as a player opens it: the studio's mark, the title, and the pages of its menu.
    high = 2400; mark = log.note(); sh("input keyevent 3"); sh(f"am force-stop {PKG}"); subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'rm -f shared_prefs/play.xml'"], check=True)
    sh(f"am start -n {PKG}/{ACT} --ez ads false"); check(log.heard("screen logo", 40, mark) is not None, "opened, the studio's mark is shown"); shot("0-logo")
    check(log.heard("screen title -", 20, mark) is not None, "the title follows by itself"); check(lambda: title() is not None, "it has the game's name and its menu", 40); time.sleep(1.5); t0 = title(); shot("0-title")
    check("게임 시작" in t0 and inside(t0, W, high), f"a first title: 게임 시작, all of it on the screen, and nothing on anything else ({t0})")
    goto("놀이 방법", "screen title how", "how to play"); check(lambda: shown("썰매를 내보내요") and shown("전구를 누르면") and named("돌아가기"), "its lessons are there"); shot("0-how"); check(not named("게임 시작"), "under an open page the title is not there to be read or touched"); back("screen title -", "back closes the page")
    # The settings: what is set is written down; the ads cannot be bought off here (the emulator has no Play to buy from), and that is what is said: nothing is ever shown as bought that was not.
    goto("설정", "screen title settings", "the settings"); check(lambda: shown("소리") and shown("진동"), "sound, shakes"); shot("0-settings")
    for name, key, then in (("진동", "feel", False), ("소리", "sound", False), ("소리", "sound", True), ("갈 수 있는 데까지 보여 주기", "guide", False), ("갈 수 있는 데까지 보여 주기", "guide", True)):
        tap(find(name)); check(lambda: flag(key) is then, f"{name} is turned {'on' if then else 'off'}, and written down")
    check(shown("아직 없어요"), "no lane was passed yet"); shut = log.heard("shop closed|shop open|shop owned|shop waiting", 40); check(shut is not None and shut.startswith("shop closed"), f"the shop has asked Play and cannot sell here: {shut}")
    check(lambda: any(shown(w) for w in CLOSED), "the settings say why it cannot be bought"); x = screen()
    check(not shown("광고를 지웠어요", x) and not shown("에 사기", x) and flag("noads") is None, "nothing is shown as bought, and there is no price to buy at")
    tap(find("구매 복원")); time.sleep(2); x = screen(); check(any(shown(w, x) for w in CLOSED) and not shown("광고를 지웠어요", x) and flag("noads") is not True, "asking Play again changes nothing: still not bought")
    # The way to the privacy policy is at the page's foot: it opens the policy on the web, or writes out its address where nothing can open it.
    sh(f"input swipe {W // 2} {int(high * .75)} {W // 2} {int(high * .3)} 400"); time.sleep(1); check(lambda: named("개인정보처리방침"), "the way to the privacy policy is there"); shot("0-settings-policy")
    tap(find("개인정보처리방침")); check(lambda: not front() or shown("nungil/privacy.html"), "it goes to the policy")
    if not front(): sh("input keyevent 4")
    check(lambda: front() and named("개인정보처리방침"), "and the settings are still there after it"); sh(f"input swipe {W // 2} {int(high * .3)} {W // 2} {int(high * .85)} 400"); time.sleep(1)
    goto("돌아가기", "screen title -", "the arrow closes the page")
    goto("만든 이들", "screen title credits", "the credits"); check(lambda: shown("EL Studio") and shown("이미지 생성 AI"), "who made it, and how"); shot("0-credits"); back("screen title -", "back closes it")

    # The map before anything was played: only the first lane is open, and its card says what is known of it.
    goto("눈길 지도", "screen map -", "the map"); check(lambda: named("0곳 지남, 눈송이 0개") and named("1번째 눈길, 지금 여기") and named("2번째 눈길, 아직 못 가요"), "only the first lane is open"); shot("0-map")
    tap(find("2번째 눈길, 아직 못 가요")); time.sleep(1); check(not named("가기") and not named("닫기"), "a lane that is not open yet does nothing")
    tap(find("1번째 눈길, 지금 여기")); check(lambda: named("가장 짧은 길 3번") and named("아직 안 가 봤어요") and named("가기"), "the first lane's card"); time.sleep(.5); shot("0-card"); tap(find("닫기")); check(lambda: named("눈길 지도") and not named("가기"), "it closes"); back("screen title -", "back leads to the title")

    # The first lane: begun, stopped, left, gone on with (also after the game was closed), and passed by the shortest way.
    goto("게임 시작", "screen play 1", "게임 시작"); check(lambda: named(BULB), "the first lane"); ps, at, way = ways(); i, to = way[0]; was = at[i]; slide(ps, at, i, to); check(lambda: steps() == [f"{i}:{was}:{to}"], "a first slide, written down")
    tap(find("잠깐 멈춤")); check(lambda: all(named(w) for w in ("계속하기", "처음부터 다시", "놀이 방법", "소리", "눈길 지도", "처음 화면으로")), "the pause sheet"); check(not named(BULB) and not shown("썰매, "), "under it the lane is not there to be read or touched"); shot("0-pause")
    tap(find("놀이 방법")); check(lambda: shown("잡고 끌면") and named("닫기"), "the rules"); shot("0-rules"); sh("input keyevent 4"); check(lambda: named(BULB), "back closes them")
    sh("input keyevent 4"); check(lambda: named("계속하기"), "back stops the lane for a moment"); tap(find("계속하기")); check(lambda: named(BULB) and pieces()[i][3] == to, "계속하기 goes on where it was")
    sh("input keyevent 4"); check(lambda: named("계속하기"), "stopped again"); goto("처음 화면으로", "screen title -", "처음 화면으로"); check(lambda: "이어 가기. 1번째" in (title() or {}), "the title offers to go on with the lane"); shot("0-going")
    t1 = opened("closed and opened again"); check("이어 가기. 1번째" in t1, "still there to go on with"); goto("이어 가기. 1번째", "screen play 1", "이어 가기"); check(lambda: steps() == [f"{i}:{was}:{to}"] and pieces()[i][3] == to, "the same lane, as it was left")
    n = lane_out("the first lane"); check(n == len(way) - 1, f"{n} slides more"); check(lambda: trail() == f"1;{len(way)}" and named("눈송이 3개") and shown("가장 짧은 길이었어요"), "the shortest way: three snowflakes, and written down"); shot("0-end")
    goto("눈길 지도", "screen map -", "from there to the map"); check(lambda: named("1곳 지남, 눈송이 3개") and named("1번째 눈길, 눈송이 3개") and named("2번째 눈길, 지금 여기") and named("3번째 눈길, 아직 못 가요"), "the map has it, and the next lane is open"); shot("0-map-2")
    # Gone back to and passed by a longer way, a lane keeps its best; the way goes on from the furthest lane.
    tap(find("1번째 눈길, 눈송이 3개")); check(lambda: named("내 기록 3번"), "the card has the best"); goto("다시 가기", "screen play 1", "다시 가기"); check(lambda: named(BULB) and steps() == [], "the first lane, anew")
    ps, at, way = ways(); order = sorted(ps); extra = None
    for k, to in slides(ps, tuple(at[i] for i in order)):
        lies = tuple(to if j == k else at[i] for j, i in enumerate(order)); rest = solve(ps, lies)
        if order[k] != rest[0][0] and len(rest) == len(way): extra = (order[k], to); break
    check(extra is not None, "there is a slide that does not help"); slide(ps, at, *extra); check(lambda: len(steps()) == 1, "it was made"); lane_out("the longer way")
    check(lambda: named("눈송이 2개") and shown("가장 짧게는 3번이에요") and trail() == "1;3", "two snowflakes for it, and the best stays what it was"); goto("다음 눈길로", "screen play 2", "다음 눈길로")
    # Passed with help, a lane counts as passed and no more.
    k = 0
    while not named("다음 눈길로") and k < 40:
        n = len(steps()); p = find(BULB); k += 1
        if p: tap(p); wait(lambda: len(steps()) > n or named("다음 눈길로"), 8)
    check(lambda: named("눈송이 0개") and shown("전구를 쓴 길은 기록에 남지 않아요") and trail() == "1;3,0", "help led out of the second lane: no snowflake, and no best"); sh("input keyevent 4"); check(lambda: "이어 가기. 3번째" in (title() or {}), "back leads to the title, which goes on with the third", 12)
    # Forgetting it all is asked about first.
    goto("설정", "screen title settings", "the settings"); check(lambda: named("2곳 · 눈송이 3개"), "what was passed is there"); tap(find("기록 지우기")); check(lambda: named("기록을 지울까요?"), "wiping it is asked about first"); shot("0-wipe"); tap(find("닫기")); time.sleep(.8); check(trail() == "1;3,0", "닫기 keeps it")
    tap(find("기록 지우기")); check(lambda: named("기록을 지울까요?"), "asked again"); tap(find("지우기")); check(lambda: trail() == "1;" and number() == 1 and shown("아직 없어요"), "지우기 wipes it"); back("screen title -", "to the title"); check(lambda: "게임 시작" in (title() or {}), "it begins with the first lane again")
    sh("input keyevent 4"); check(lambda: not front(), "back on the title leaves the game")

    # The title in other shapes of screen. (Turned on its side, the game first comes up upright: what counts is how it lies once it is still.)
    def shape(what, wide, high):
        opened(what); check(lambda: (lambda t: t is not None and inside(t, wide, high))(title()), f"{what}: the title's name and its menu are all on the screen, and none of it lies on another part", 25); time.sleep(1); shot("title-" + what.replace(" ", "-"))
        goto("눈길 지도", "screen map -", f"{what}: the map"); check(lambda: named("1번째 눈길, 지금 여기"), f"{what}: it has the first lane"); shot("map-" + what.replace(" ", "-"))
    sh("wm size 720x1280; wm density 320"); time.sleep(2); shape("a small phone", 720, 1280)
    sh("wm size reset; wm density reset"); time.sleep(3); opened("before it is turned"); turn(1); time.sleep(12); shape("on its side", high, W)
    turn(0); time.sleep(3); sh("settings put system font_scale 1.3"); time.sleep(9); shape("large letters", W, high)
    sh("settings put system font_scale 1.0"); time.sleep(1)

def the_ads():
    # With the ads on (Google's test ads). Whether one comes is up to the emulator's network: both answers are taken, but one has to come, and the game has to go on either way.
    mark = log.note(); opened("with ads", extras=""); check(log.heard("ads ready", 90, mark) is not None, "the ads are started"); band = log.heard("ads banner loaded|ads banner none", 90, mark); check(band is not None, f"the band at the title's foot is answered: {band}"); time.sleep(2); shot("8-ads-title"); print("note", band, flush=True)
    check(lambda: (lambda t: t is not None and inside(t, W, 2400))(title()), "the title's menu is all there with the band")
    # A lane passed, with a full-screen ad due after it: it comes when 다음 눈길로 is touched, and the next lane is up when it is closed.
    mark = log.note(); opened("with an ad due", extras="--ez eager true"); goto("게임 시작", "screen play 1", "게임 시작"); full = log.heard("ads between loaded|ads between none", 90, mark); check(full is not None, f"the full-screen ad is answered: {full}"); print("note", full, flush=True)
    check(lambda: named(BULB), "the first lane"); lane_out("with ads"); shot("8-end"); time.sleep(1)
    mark = log.note(); tap(find("다음 눈길로")); came = log.heard("ads between shown", 20 if full == "ads between loaded" else 6, mark); check(came is not None or full != "ads between loaded", "다음 눈길로: the ad that was ready is shown first")
    if came:
        time.sleep(3); shot("8-ads-between"); check(number() == 1 and log.heard("screen play 2", .1, mark) is None, "the next lane is not up under it")
        # (A test ad is closed with back; if it is one that cannot be, with its own button.)
        for k in range(8):
            if log.heard("ads between closed", 1, mark): break
            sh("input keyevent 4"); time.sleep(3)
            if log.heard("ads between closed", 1, mark): break
            p = next((((b[0] + b[2]) / 2, (b[1] + b[3]) / 2) for w, b in nodes(screen()) if "close" in w.lower() or "닫기" in w or w == "Got it"), None)
            if p: tap(p); time.sleep(1.3)
        check(log.heard("ads between closed", 5, mark) is not None, "the ad can be closed")
    check(log.heard("screen play 2", 15, mark) is not None, "and the next lane comes"); check(lambda: named(BULB) and front(), "it is up, and the game is in front", 20)

def the_release():
    global PKG
    # The release build says nothing to the log: it opens on the title (with the ads on, as players have it), and the first lane is played to its end.
    adb("uninstall", PKG); adb("install", "-r", RELEASE); PKG = "com.jeiel85.nungil"; mark = log.note()
    opened("the release build"); time.sleep(3); shot("9-release-title"); tap(find("게임 시작")); check(lambda: named(BULB), "게임 시작 leads to the first lane", 15); time.sleep(1); lane_out("the release build"); check(lambda: named("눈송이 3개"), "three snowflakes in the release build"); shot("9-release")
    check(log.note() == mark, "the release build writes nothing to the log")

def crashed():
    # Other apps on the emulator crash too, so keep every trace but judge only by this game's.
    crashes = adb("logcat", "-b", "crash", "-d"); (OUT / "crashes.txt").write_text(crashes, "utf-8")
    check("com.jeiel85.nungil" not in crashes, "the game never crashed")

if PART in ("", "play"): the_lanes(); the_monkey()
if PART in ("", "shell"): log = Log(); settle(); the_shell(); the_ads(); the_release()
crashed(); print("all good", flush=True)
