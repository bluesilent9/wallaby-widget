#!/usr/bin/env python3
"""Read-only Codex Reserve sampler. It never reads auth files or redeems a reset."""

import argparse
import fcntl
import html
import json
import math
import os
from pathlib import Path
import selectors
import shutil
import subprocess
import tempfile
import time

WEEK = 604800
DAY_MS = 86400000
FRESH_MS = 120000
RETRY_MS = 30000
STOPS = ((57, 232, 139), (255, 209, 102), (255, 80, 92))


def integer(value, low=0, high=2**53-1):
    return type(value) is int and low <= value <= high


def js_integer(value, low, high):
    return type(value) in (int, float) and math.isfinite(value) and low <= value <= high


def parse_result(result, now):
    if not isinstance(result, dict):
        return None
    buckets = result.get("rateLimitsByLimitId")
    root = buckets.get("codex") if isinstance(buckets, dict) else None
    fallback = result.get("rateLimits")
    if not isinstance(root, dict) and isinstance(fallback, dict):
        if fallback.get("limitId") in (None, "codex"):
            root = fallback
    if not isinstance(root, dict):
        return None
    weekly = next((w for w in (root.get("primary"), root.get("secondary"))
                   if isinstance(w, dict) and w.get("windowDurationMins") == WEEK // 60), None)
    if weekly is None:
        secondary = root.get("secondary")
        if isinstance(secondary, dict) and secondary.get("windowDurationMins") is None:
            weekly = secondary
    if weekly is None:
        return None
    used = weekly.get("usedPercent")
    if not js_integer(used, 0, 100):
        return None
    used = math.floor(used + 0.5)
    reset = weekly.get("resetsAt")
    credits = result.get("rateLimitResetCredits")
    count = credits.get("availableCount") if isinstance(credits, dict) else None
    return {
        "used": used,
        "resetsAt": reset if integer(reset, 1, (2**53-1)//1000) else None,
        "resetCount": count if integer(count) else None,
        "capturedAt": now,
    }


def reserve_points(used, reset_ms, captured):
    duration = reset_ms - captured
    if not 0 < duration <= WEEK * 1000:
        return None
    expected = math.floor(100 * (1 - duration / (WEEK * 1000)) + 0.5)
    return expected - used


def tooltip_details(snapshot, now):
    if not isinstance(snapshot, dict):
        return None
    used, captured = snapshot.get("used"), snapshot.get("capturedAt")
    if not integer(used, 0, 100) or not integer(captured, 1) or captured > now:
        return None
    reset, count = snapshot.get("resetsAt"), snapshot.get("resetCount")
    reset_ms = reset * 1000 if integer(reset, 1, (2**53-1)//1000) else None
    return {
        "used": used,
        "reserve": reserve_points(used, reset_ms, captured) if reset_ms is not None else None,
        "resetAt": reset_ms,
        "bankedResets": count if integer(count) else None,
    }


def record(snapshot, now):
    result = {"label": "—", "fraction": 0, "reverse": False, "capturedAt": 0}
    if not isinstance(snapshot, dict):
        return result, None
    used, captured = snapshot.get("used"), snapshot.get("capturedAt")
    if not integer(used, 0, 100) or not integer(captured, 1) or captured > now:
        return result, None
    result["capturedAt"] = captured
    count = snapshot.get("resetCount")
    if integer(count, 1):
        result.update(label=f"+{count}", fraction=used / 100)
        return result, None
    reset = snapshot.get("resetsAt")
    if not integer(reset, 1, (2**53-1)//1000):
        return result, None
    reset_ms = reset * 1000
    left = reset_ms - now
    if left <= 0:
        return result, None
    if left < DAY_MS:
        if used < 100:
            result.update(label=f"{used}%", fraction=used / 100)
            return result, reset_ms
        unit, suffix = (3600000, "h") if left >= 3600000 else (60000, "m") if left >= 60000 else (1000, "s")
        value = (left + unit - 1) // unit
        next_at = now + left - (value-1)*unit
        if unit > 1000 and value == 1:
            next_at = now + 1
        result.update(label=f"{value}{suffix}", fraction=1)
        return result, next_at
    reserve = reserve_points(used, reset_ms, captured)
    if reserve is None:
        return result, reset_ms - DAY_MS + 1
    label = f"+{reserve}%" if reserve > 0 else f"{reserve}%"
    result.update(label=label, fraction=abs(reserve) / 100, reverse=reserve < 0)
    return result, reset_ms - DAY_MS + 1


def palette(turn):
    turn = min(1, max(0, turn))
    index = min(1, int(turn * 2))
    mix = turn * 2 - index
    return tuple(round(a + mix * (b - a)) for a, b in zip(STOPS[index], STOPS[index + 1]))


def svg(display):
    fraction = display["fraction"]
    direction = -1 if display["reverse"] else 1
    parts = [
        '<svg xmlns="http://www.w3.org/2000/svg" width="312" height="312" viewBox="0 0 312 312">',
        '<circle cx="156" cy="156" r="134" fill="none" stroke="#17212d" opacity=".49" stroke-width="18"/>',
        '<circle cx="156" cy="156" r="134" fill="none" stroke="#f4f8ff" opacity=".42" stroke-width="9"/>',
    ]
    if fraction > 0:
        n = max(1, math.ceil(180 * fraction))
        def xy(turn):
            angle = (direction * turn - .25) * math.tau
            return (156 + 134 * math.cos(angle), 156 + 134 * math.sin(angle))
        for i in range(n):
            start = i / n * fraction
            end = min(fraction, (i + 1.08) / n * fraction)
            progress = (start + end) / 2
            r, g, b = palette(progress if direction > 0 else 1 - progress)
            x1, y1 = xy(start)
            x2, y2 = xy(end)
            parts.append(f'<path d="M{x1:.4f} {y1:.4f} A134 134 0 0 {int(direction > 0)} {x2:.4f} {y2:.4f}" fill="none" stroke="#{r:02x}{g:02x}{b:02x}" stroke-width="15"/>')
        if fraction < 1:
            for turn in (0, fraction):
                r, g, b = palette(turn if direction > 0 else 1 - turn)
                x, y = xy(turn)
                parts.append(f'<circle cx="{x:.4f}" cy="{y:.4f}" r="7.5" fill="#{r:02x}{g:02x}{b:02x}"/>')
    label = display["label"]
    size = min(78, 300 / max(1, len(label)))
    parts.append(f'<text x="156" y="{156+size*.35:.2f}" text-anchor="middle" font-family="sans-serif" font-weight="700" font-size="{size:.2f}" fill="#fff" stroke="#17212d" stroke-width="1.7" paint-order="stroke">{html.escape(label)}</text>')
    parts.append("</svg>")
    return "\n".join(parts)


def codex_path():
    paths = (shutil.which("codex"), "/usr/lib/chatgpt/resources/codex", str(Path.home()/".local/bin/codex"))
    return next((p for p in paths if p and os.path.isfile(p) and os.access(p, os.X_OK)), None)


def read_usage(bin_path):
    if not bin_path:
        return None
    process = subprocess.Popen([bin_path, "app-server"], stdin=subprocess.PIPE,
                               stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
    deadline = time.monotonic() + 12
    data = b""
    reader = selectors.DefaultSelector()
    reader.register(process.stdout, selectors.EVENT_READ)
    def send(method, request_id=None, params=None):
        msg = {"method": method}
        if request_id is not None:
            msg["id"] = request_id
        if params is not None:
            msg["params"] = params
        process.stdin.write((json.dumps(msg) + "\n").encode())
        process.stdin.flush()
    def receive(wanted):
        nonlocal data
        while time.monotonic() < deadline:
            while b"\n" in data:
                raw, data = data.split(b"\n", 1)
                try:
                    reply = json.loads(raw)
                except (ValueError, UnicodeError):
                    continue
                if isinstance(reply, dict) and reply.get("id") == wanted:
                    return reply.get("result")
            if not reader.select(max(0, deadline-time.monotonic())):
                return None
            chunk = os.read(process.stdout.fileno(), 65536)
            if not chunk or len(data)+len(chunk) > 4*1024**2:
                return None
            data += chunk
        return None
    try:
        send("initialize", 1, {"clientInfo": {"name": "codex_reserve", "title": "Codex Reserve", "version": "1.0"}})
        if not isinstance(receive(1), dict):
            return None
        send("initialized")
        send("account/rateLimits/read", 2)
        return receive(2)
    except OSError:
        return None
    finally:
        reader.close()
        process.terminate()
        try:
            process.wait(timeout=2)
        except subprocess.TimeoutExpired:
            process.kill()
            process.wait()
        process.stdin.close()
        process.stdout.close()


def atomic_write(path, data):
    fd, tmp = tempfile.mkstemp(dir=path.parent, prefix="."+path.name+"-")
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as out:
            out.write(data)
        os.replace(tmp, path)
    finally:
        if os.path.exists(tmp):
            os.unlink(tmp)


def read_json(path):
    try:
        with path.open(encoding="utf-8") as stream:
            return json.loads(stream.read(8192))
    except (OSError, ValueError, UnicodeError):
        return None


def valid_public(data):
    if not isinstance(data, dict) or set(data) != {"label", "fraction", "reverse", "capturedAt"}:
        return False
    import re
    return (isinstance(data["label"], str) and re.fullmatch(r"—|[+-]?[0-9]{1,16}%?|[0-9]{1,2}[hms]", data["label"])
            and js_integer(data["fraction"], 0, 1) and type(data["reverse"]) is bool
            and integer(data["capturedAt"]))


def cached_output(cache, fetch=True):
    cache.mkdir(parents=True, exist_ok=True, mode=0o700)
    now = int(time.time()*1000)
    previous = read_json(cache/"display.json")
    snapshot = read_json(cache/"snapshot.json")
    unavailable = False
    with (cache/"sample.lock").open("a", encoding="utf-8") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            view, repaint = record(snapshot, now)
            if not view["capturedAt"] and valid_public(previous):
                view = previous
            return {**view, "repaintAt": repaint, "refreshing": True, "details": tooltip_details(snapshot, now)}
        previous = read_json(cache/"display.json")
        snapshot = read_json(cache/"snapshot.json")
        last_attempt = read_json(cache/"attempt.json")
        captured = snapshot.get("capturedAt") if isinstance(snapshot, dict) else None
        last = last_attempt if integer(last_attempt) else 0
        try_due = last > now or now - last >= RETRY_MS
        fresh_due = not integer(captured, 1) or captured > now or now-captured >= FRESH_MS
        if fetch and try_due and fresh_due:
            atomic_write(cache/"attempt.json", json.dumps(now))
            latest = parse_result(read_usage(codex_path()), int(time.time()*1000))
            if latest:
                snapshot = latest
                atomic_write(cache/"snapshot.json", json.dumps(latest))
            else:
                unavailable = True
            now = int(time.time()*1000)
        view, repaint = record(snapshot, now)
        if view["label"] == "—" and valid_public(previous) and previous["label"] != "—" and (view["capturedAt"] == previous["capturedAt"] or not view["capturedAt"]):
            view = previous
        if view != previous or not (cache/"display.svg").is_file():
            atomic_write(cache/"display.svg", svg(view))
            atomic_write(cache/"display.json", json.dumps(view))
        return {**view, "repaintAt": repaint, "details": tooltip_details(snapshot, now),
                "stale": unavailable or bool(view["capturedAt"] and now-view["capturedAt"] >= 3*FRESH_MS)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cache-only", action="store_true", help="Do not start Codex or access the network")
    parser.add_argument("--quiet", action="store_true", help="Refresh the cache without printing the view")
    opts = parser.parse_args()
    cache = Path(os.environ.get("XDG_CACHE_HOME") or Path.home()/".cache")
    if not cache.is_absolute():
        cache = Path.home()/".cache"
    try:
        view = cached_output(cache/"codex-reserve", fetch=not opts.cache_only)
    except (OSError, ValueError):
        view, _ = record(None, 0)
        view["stale"] = True
    if not opts.quiet:
        print(json.dumps(view))


if __name__ == "__main__":
    main()
