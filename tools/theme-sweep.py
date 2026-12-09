#!/usr/bin/env python3
"""Runs the legibility gate over a range of themes in parallel, one render each, and prints a line per theme.

tools/theme-check.sh is the gate for a theme being worked on: it prints the whole per-element report. This is the
catalogue sweep, where the question is only which themes fail and which is worst, so it runs several renders at once
on separate X displays and keeps one summary line each.
"""
import argparse, json, os, re, shutil, subprocess, sys, tempfile, threading, time, queue

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
HOME = os.path.expanduser("~")


def classpath():
    jfx = os.environ.get("JFX", os.path.join(HOME, "jfx"))
    libs = os.environ.get("LIBS", os.path.join(HOME, "libs"))
    fx = [os.path.join(jfx, f) for f in os.listdir(jfx) if re.match(r"javafx-.*17\.0\.13-linux\.jar$", f)]
    jars = [os.path.join(libs, f) for f in os.listdir(libs) if f.endswith(".jar")]
    return ":".join([os.path.join(ROOT, "build", "ryxo.jar")] + sorted(fx) + sorted(jars))


def clear_display(display):
    """Make sure the display is free: kill an orphaned Xvfb from an interrupted run, then drop its lock."""
    lock = "/tmp/.X%d-lock" % display
    pid = None
    try:
        with open(lock, encoding="utf-8", errors="replace") as handle:
            pid = int(handle.read().strip())
    except (OSError, ValueError):
        pid = None
    if pid:
        try:
            with open("/proc/%d/cmdline" % pid, "rb") as handle:
                cmd = handle.read().split(b"\0")
            if cmd and b"Xvfb" in cmd[0]:
                os.kill(pid, 15)
                time.sleep(1.0)
        except OSError:
            pass
    try:
        os.unlink(lock)
    except OSError:
        pass


def run_theme_once(number, display, java, cp, size, minimum, strip_map, out_dir, delay):
    clear_display(display)
    xvfb = subprocess.Popen(["Xvfb", ":%d" % display, "-screen", "0", "1440x1200x24"],
                            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    render = os.path.join(out_dir, "render-%d.png" % number)
    rects = os.path.join(out_dir, "rects-%d.json" % number)
    log = os.path.join(out_dir, "run-%d.log" % number)
    try:
        time.sleep(1.0)
        env = dict(os.environ, DISPLAY=":%d" % display)
        with open(log, "w") as handle:
            subprocess.run([java, "-Dprism.order=sw",
                            "-Ddsx.home=" + os.path.join(out_dir, "home-%d" % number),
                            "-Ddsx.debug.bounds=1", "-Ddsx.debug.wall=1",
                            "-Ddsx.debug.rects=" + rects, "-cp", cp, "com.dsx.ui.Main",
                            "--snapshot=" + render, "--snapshot-delay=%s" % delay, "--exit-after-snapshot",
                            "--nav=desktop", "--desk-theme=%d" % number, "--size=" + size],
                           env=env, stdout=handle, stderr=subprocess.STDOUT, timeout=90)
    finally:
        xvfb.terminate()
        try:
            xvfb.wait(timeout=10)
        except subprocess.TimeoutExpired:
            xvfb.kill()
    if not os.path.exists(rects):
        return (number, None, "no render", 0.0)
    viewport = ""
    with open(log, encoding="utf-8", errors="replace") as handle:
        for line in handle:
            if line.startswith("VIEWPORT "):
                viewport = line.split(" ", 1)[1].strip().replace(" ", ",")
                break
    args = [sys.executable, "-W", "ignore", os.path.join(ROOT, "tools", "theme-legibility.py"),
            render, rects, "--min", str(minimum)]
    if viewport:
        args += ["--viewport", viewport]
    strip = strip_map.get(str(number))
    if strip:
        args += ["--reserved", "%s,%s" % (strip[0], strip[1])]
    proc = subprocess.run(args, capture_output=True, text=True)
    worst = 0.0
    cls = ""
    for line in proc.stdout.splitlines():
        match = re.match(r"(FAIL|ok  )\s+([\d.]+):1\s+(\S+)", line)
        if match:
            worst = max(worst, float(match.group(2)))
            if not cls:
                cls = match.group(3)
    return (number, proc.returncode == 0, cls, worst)


def run_theme(number, display, java, cp, size, minimum, strip_map, out_dir, delay):
    """One retry: a display collision or an interrupted run must not be reported as a theme failure."""
    first = run_theme_once(number, display, java, cp, size, minimum, strip_map, out_dir, delay)
    if first[1]:
        return first
    clear_display(display)
    second = run_theme_once(number, display, java, cp, size, minimum, strip_map, out_dir, delay)
    if second[1]:
        return (number, True, second[2] + " (after 1 retry)", second[3])
    return (number, False, "%s; retried once, failed again: %s" % (first[2], second[2]), second[3])


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--from", dest="start", type=int, required=True)
    parser.add_argument("--to", dest="end", type=int, required=True)
    parser.add_argument("--workers", type=int, default=8)
    parser.add_argument("--size", default="1280x1000")  # the gate size; theme-check.sh uses the same
    parser.add_argument("--min", dest="minimum", type=float, default=5.5)
    parser.add_argument("--first-display", type=int, default=90)
    parser.add_argument("--delay", default="6", help="seconds the app waits before it snapshots a theme")
    options = parser.parse_args()

    java = os.path.join(os.environ.get("JH", os.path.join(HOME, "jdk", "jdk-17.0.21.1+2")), "bin", "java")
    cp = classpath()
    strip_map = {}
    artwork = os.path.join(ROOT, "tools", "theme-artwork.json")
    if os.path.exists(artwork):
        strip_map = json.load(open(artwork)).get("reserved", {})
    out_dir = tempfile.mkdtemp(prefix="sweep-")
    numbers = list(range(options.start, options.end + 1))
    work = queue.Queue()
    for n in numbers:
        work.put(n)
    results = {}
    guard = threading.Lock()

    def worker(index):
        display = options.first_display + index
        while True:
            try:
                number = work.get_nowait()
            except queue.Empty:
                return
            try:
                result = run_theme(number, display, java, cp, options.size, options.minimum, strip_map, out_dir,
                                   options.delay)
            except Exception as error:  # a crashed render is a failure of that theme, not of the sweep
                result = (number, False, "error: %s" % error, 0.0)
            with guard:
                results[number] = result
                print("%4d  %-6s %5.2f  %s" % (number, "PASS" if result[1] else "FAIL", result[3], result[2]),
                      flush=True)

    threads = [threading.Thread(target=worker, args=(i,)) for i in range(options.workers)]
    for t in threads:
        t.start()
    for t in threads:
        t.join()
    shutil.rmtree(out_dir, ignore_errors=True)

    failing = sorted(n for n, r in results.items() if not r[1])
    worst = min(results.values(), key=lambda r: r[3]) if results else None
    print()
    print("swept %d themes, %d fail at %.1f:1" % (len(results), len(failing), options.minimum))
    if failing:
        print("failing: " + " ".join(str(n) for n in failing))
    if worst:
        print("worst: theme %d at %.2f:1 (%s)" % (worst[0], worst[3], worst[2]))
    return 0 if not failing else 1


if __name__ == "__main__":
    sys.exit(main())
