#!/usr/bin/env python3
"""Summarize a BBDNS battery diagnostic log (Settings > Behavior > Export).

Usage: scripts/analyze_battery_log.py bbdns_battery_YYYY-MM-DD_HH-MM.txt

The battery log is a developer diagnostic, not a user feature: it is off by
default and nobody needs it for protection. Each "S" line covers the interval
since the previous one, with a single screen/charger state. The report splits
the time by screen on / screen off (charging excluded) and shows, per hour:
battery drain, how long the CPU was awake, BBDNS CPU time (and how much of it
is the Room/SQLite pool), event-loop wake-ups, packets, connection-log writes,
new flows and the busiest threads. It also ranks the most expensive intervals
and splits the report by configuration changes (logs/DoH on or off).
"""
import sys
from collections import Counter, defaultdict

# "awake" is the whole device, not BBDNS: it is the time the CPU did not sleep.
NUMERIC = ("dt awake cpu loops rck idle tin tinb tout toutb sock jni zwin "
           "allow block doh dohc dohf rx tx "
           "dblockn logw logd flows rdns gcc gct").split()

CONFIG_KEYS = ("doh", "speed_notif", "logs", "detailed_logs",
               "screen_off_block", "permanent_notif")

# Room's pool: one of the threads whose CPU the report attributes.
DISK_THREAD = "arch_disk_io_"


def parse(path):
    header, samples, events = [], [], []
    with open(path, encoding="utf-8", errors="replace") as f:
        for raw in f:
            line = raw.rstrip("\n")
            if line.startswith("#"):
                header.append(line)
                continue
            parts = line.split(" ")
            if len(parts) < 3:
                continue
            ts, kind, rest = parts[0], parts[1], parts[2:]
            fields = {"ts": ts, "line_kind": kind}
            for item in rest:
                if "=" in item:
                    k, v = item.split("=", 1)
                    fields[k] = v
            (samples if kind == "S" else events).append(fields)
    return header, samples, events


def num(fields, key):
    try:
        return int(fields.get(key, 0))
    except ValueError:
        return 0


def fmt_h(ms):
    return f"{ms / 3_600_000:.2f} h"


def threads_of(row):
    result = {}
    for item in row.get("thr", "-").split(","):
        if ":" in item:
            name, ms = item.rsplit(":", 1)
            if ms.isdigit():
                result[name] = int(ms)
    return result


def summarize(name, rows):
    total = defaultdict(int)
    threads = Counter()
    drain_pct = 0
    drain_uah = 0
    uah_jumps = 0
    prev = None
    last_row = rows[-1][1] if rows else None
    for prev_row, row in rows:
        for k in NUMERIC:
            total[k] += num(row, k)
        for thread, ms in threads_of(row).items():
            threads[thread] += ms
        # Battery used in the interval: charge counter is noisy on some
        # phones (it jumps up while discharging), so keep the signed net and
        # count the upward jumps instead of summing only the drops.
        if prev_row is not None:
            if row.get("chg") != "1":
                a, b = num(prev_row, "uah"), num(row, "uah")
                if a > 0 and b > 0:
                    delta = a - b
                    drain_uah += delta
                    if delta < 0:
                        uah_jumps += 1
            la, lb = num(prev_row, "bat"), num(row, "bat")
            if la >= lb >= 0:
                drain_pct += la - lb
    dt = total["dt"]
    print(f"\n== {name}: {len(rows)} intervals, {fmt_h(dt)}")
    if dt <= 0:
        return
    per_h = 3_600_000 / dt

    def rate(key):
        return total[key] * per_h

    drain = f"  battery drain     : {drain_pct * per_h:.2f} %/h"
    if drain_uah and rows[-1][1].get("chg") != "1":
        drain += f", {drain_uah * per_h / 1000:.1f} mAh/h net (charge counter"
        if uah_jumps:
            drain += f", {uah_jumps} upward jumps: sensor noisy"
        drain += ")"
    print(drain)
    print(f"  CPU awake (device): {100 * total['awake'] / dt:.1f} % of the time")
    print(f"  BBDNS CPU         : {rate('cpu') / 1000:.1f} s/h "
          f"({100 * total['cpu'] / max(total['awake'], 1):.2f} % of awake time)")
    disk_ms = threads.get(DISK_THREAD, 0)
    print(f"  Room/SQLite CPU   : {disk_ms * per_h / 1000:.1f} s/h "
          f"({100 * disk_ms / max(total['cpu'], 1):.0f} % of BBDNS CPU)")
    print(f"  loop wake-ups     : {rate('loops'):.0f}/h  (short 100 ms rechecks {rate('rck'):.0f}/h, "
          f"timeouts {rate('idle'):.0f}/h)")
    print(f"  zero-window ACKs  : {rate('zwin'):.0f}/h")
    print(f"  TUN in / out      : {rate('tin'):.0f} / {rate('tout'):.0f} pkt/h, "
          f"{rate('tinb') / 1e6:.2f} / {rate('toutb') / 1e6:.2f} MB/h")
    print(f"  socket events     : {rate('sock'):.0f}/h, JNI rule calls {rate('jni'):.0f}/h")
    print(f"  DNS allowed/block : {rate('allow'):.0f} / {rate('block'):.0f} per h, "
          f"{rate('dblockn'):.0f} new blocked names/h")
    print(f"  DoH net/cache/fail: {rate('doh'):.0f} / {rate('dohc'):.0f} / {rate('dohf'):.0f} per h")
    print(f"  app traffic rx/tx : {rate('rx') / 1e6:.2f} / {rate('tx') / 1e6:.2f} MB/h")
    print(f"  connection log    : {rate('logw'):.0f} rows/h written, "
          f"{rate('logd'):.0f}/h dropped, queue {num(last_row, 'logq')}")
    print(f"  new flows / rDNS  : {rate('flows'):.0f} / {rate('rdns'):.0f} per h, "
          f"GC {rate('gcc'):.1f}/h ({rate('gct'):.0f} ms/h)")
    if last_row is not None:
        print(f"  DB size / heap    : {num(last_row, 'dbk')} KB / "
              f"{num(last_row, 'heap')} MB, RSSI {num(last_row, 'rssi')}")
    if threads:
        print("  busiest threads   : " + ", ".join(
            f"{t} {ms * per_h / 1000:.1f}s/h" for t, ms in threads.most_common(8)))


def top_intervals(rows, limit=5):
    """Most expensive intervals, per hour so long and short samples compare."""
    scored = []
    for row in rows:
        dt = num(row, "dt")
        if dt < 20_000:
            continue
        cpu = num(row, "cpu") * 3_600_000 / dt
        disk = threads_of(row).get(DISK_THREAD, 0) * 3_600_000 / dt
        scored.append((cpu, disk, row))
    if not scored:
        return
    print("\n== most expensive intervals")
    by_cpu = sorted(scored, key=lambda item: item[0], reverse=True)[:limit]
    print("  by BBDNS CPU:")
    for cpu, disk, row in by_cpu:
        print(f"    {row['ts'][:19]} scr={row.get('scr')} chg={row.get('chg')} "
              f"cpu={cpu / 1000:.0f}s/h disk={disk / 1000:.0f}s/h "
              f"jni={num(row, 'jni')} q={num(row, 'allow') + num(row, 'block')} "
              f"logw={num(row, 'logw')} flows={num(row, 'flows')}")
    by_disk = sorted(scored, key=lambda item: item[1], reverse=True)[:limit]
    print("  by Room/SQLite time:")
    for cpu, disk, row in by_disk:
        print(f"    {row['ts'][:19]} scr={row.get('scr')} chg={row.get('chg')} "
              f"disk={disk / 1000:.0f}s/h cpu={cpu / 1000:.0f}s/h "
              f"jni={num(row, 'jni')} q={num(row, 'allow') + num(row, 'block')} "
              f"logw={num(row, 'logw')} flows={num(row, 'flows')}")


def config_of(event):
    return " ".join(f"{k}={event.get(k, '0')}" for k in CONFIG_KEYS)


def apply_configs(samples, events):
    """Attach the configuration active at each sample; dedupe repeats."""
    changes = []
    current = None
    for event in events:
        if event.get("event") not in ("start", "settings"):
            continue
        cfg = config_of(event)
        if cfg != current:
            changes.append((event["ts"], cfg))
            current = cfg
    current = changes[0][1] if changes else None
    index = 0
    for row in samples:
        while index < len(changes) and changes[index][0] <= row["ts"]:
            current = changes[index][1]
            index += 1
        row["cfg"] = current
    return changes


def summarize_configs(samples):
    groups = defaultdict(list)
    for row in samples:
        if "dt" in row and row.get("cfg"):
            groups[row["cfg"]].append((None, row))
    significant = [(cfg, rows) for cfg, rows in groups.items()
                   if len(rows) >= 5 and sum(num(r, "dt") for _, r in rows) >= 300_000]
    if len(significant) < 2:
        return
    print("\n== by configuration")
    for cfg, rows in significant:
        dt = sum(num(r, "dt") for _, r in rows)
        drain_pct = 0
        for (_, a), (_, b) in zip(rows, rows[1:]):
            la, lb = num(a, "bat"), num(b, "bat")
            if a.get("chg") != "1" and la >= lb >= 0:
                drain_pct += la - lb
        print(f"\n== {cfg}: {fmt_h(dt)}")
        print(f"  drain {drain_pct * 3_600_000 / dt:.2f} %/h, "
              f"awake {100 * sum(num(r, 'awake') for _, r in rows) / dt:.1f} %, "
              f"BBDNS CPU {sum(num(r, 'cpu') for _, r in rows) * 3_600_000 / dt / 1000:.1f} s/h, "
              f"log rows {sum(num(r, 'logw') for _, r in rows) * 3_600_000 / dt:.0f}/h, "
              f"flows {sum(num(r, 'flows') for _, r in rows) * 3_600_000 / dt:.0f}/h")


def main():
    if len(sys.argv) != 2:
        print(__doc__)
        sys.exit(1)
    header, samples, events = parse(sys.argv[1])
    for line in header:
        print(line)
    if not samples:
        print("No samples in the log.")
        return
    print(f"\nFrom {samples[0]['ts']} to {samples[-1]['ts']}: {len(samples)} samples, {len(events)} events")
    print("Note: 'CPU awake' is the whole device, not BBDNS. Compare it with "
          "BBDNS CPU to see how much of the drain the app can explain.")

    apply_configs(samples, events)

    groups = defaultdict(list)
    prev = None
    for row in samples:
        # A first sample after start/clear has no deltas.
        if "dt" in row:
            if row.get("chg") == "1":
                key = "charging"
            elif row.get("scr") == "1":
                key = "screen on"
            elif row.get("doze") == "1":
                key = "screen off, Doze"
            else:
                key = "screen off, not in Doze"
            groups[key].append((prev, row))
            if row.get("chg") != "1" and row.get("scr") != "1":
                groups["screen off (all)"].append((prev, row))
        prev = row
    for key in ("screen off (all)", "screen off, Doze", "screen off, not in Doze", "screen on", "charging"):
        if groups.get(key):
            summarize(key, groups[key])

    summarize_configs(samples)

    sessions = [(num(r, "tcp"), num(r, "udp")) for r in samples if "tcp" in r]
    if sessions:
        print(f"\nSessions: max TCP {max(s[0] for s in sessions)}, max UDP {max(s[1] for s in sessions)}")

    top_intervals([r for r in samples if "dt" in r])

    details = [e for e in events if e.get("event") == "sample_detail"]
    if details:
        print(f"\n== automatic detail lines for expensive intervals: {len(details)}")
        for e in details[:10]:
            print(f"  {e['ts'][:19]} cpu={e.get('cpu')} disk={e.get('disk')} "
                  f"logq={e.get('logq')} logw={e.get('logw')} logd={e.get('logd')} "
                  f"flows={e.get('flows')} dbk={e.get('dbk')} heap={e.get('heap')}")

    counts = Counter(e.get("event", "?") for e in events if e.get("event") != "sample_detail")
    print("Events: " + ", ".join(f"{k}={v}" for k, v in counts.most_common()))

    # Empty epoll timeouts are only suspicious when the tunnel carried almost
    # nothing: under real traffic the loop legitimately waits 100 ms between
    # bursts, so a plain "idle > 300" flags every download. A zero-window
    # keep-alive (zwin) is a spin regardless of traffic.
    spins = [r for r in samples
             if num(r, "zwin") > 0
             or (num(r, "idle") > 300
                 and num(r, "tin") + num(r, "tout") < 200
                 and num(r, "loops") > 5 * (num(r, "tin") + num(r, "tout")))]
    if spins:
        print(f"\nWARNING: {len(spins)} intervals where the event loop spun "
              "(empty wake-ups with no TUN traffic, or TCP flows with a full window):")
        for r in spins[:10]:
            print(f"  {r['ts']} scr={r.get('scr')} rck={r.get('rck')} idle={r.get('idle')} "
                  f"zwin={r.get('zwin')} tcp={r.get('tcp')}")


if __name__ == "__main__":
    main()
