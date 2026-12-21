"""Review WorkspaceTest captures, including dialogs outside the activity decor."""

import argparse
from pathlib import Path
import struct


def at_edge(start, length, origin, extent):
    # An accessibility node may report just the visible part of a scrolling item.
    return length < 48 and extent > length and (
        abs(start - origin) <= 1 or abs(start + length - origin - extent) <= 1)


def inspect(path):
    clicks = 0
    issues = []
    edges = []
    scrolls = []
    for row in path.read_text(encoding="utf-8").splitlines():
        kind, _, action, size, location, label = row.split()
        w, h = map(int, size.split("x"))
        x, y = map(int, location.split(","))
        if kind.endswith("ScrollView"):
            scrolls.append((x, y, w, h))
        if action != "click":
            continue
        clicks += 1
        if label != "named":
            issues.append(f"missing label on {kind}")
        if min(w, h) < 48:
            edge = any(at_edge(x, w, left, width) or at_edge(y, h, top, height)
                       for left, top, width, height in scrolls)
            (edges if edge else issues).append(f"{kind} {size} at {location}")
    return clicks, issues, edges


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("directory", type=Path)
    cli.add_argument("pixels", help="Screenshot size, for example 1272x585")
    cli.add_argument("screens", nargs="+", help="Basenames captured in the current run only")
    args = cli.parse_args()
    expected = tuple(map(int, args.pixels.split("x")))
    total = clips = flags = 0
    for name in sorted(set(args.screens)):
        if Path(name).name != name or Path(name).suffix or name in ("", ".", ".."):
            cli.error("Pass only screenshot basenames, without extensions")
        base = args.directory / name
        if not all(base.with_suffix(ext).is_file() for ext in (".png", ".txt", ".targets")):
            print(f"CHECK {name} incomplete capture")
            flags += 1
            continue
        with base.with_suffix(".png").open("rb") as png:
            header = png.read(24)
        if len(header) != 24 or header[:8] != b"\x89PNG\r\n\x1a\n" or struct.unpack(">II", header[16:]) != expected:
            cli.error(f"Unexpected capture dimensions or format for {name}")
        count, issues, edges = inspect(base.with_suffix(".txt"))
        rows = base.with_suffix(".targets").read_text(encoding="utf-8").splitlines()
        if not rows or not count:
            issues.append("no activity or active-window clicks recorded")
        for row in rows:
            if not row.startswith("OK "):
                issues.append(f"activity {row}")
        for issue in issues:
            print(f"CHECK {name} {issue}")
        for edge in edges:
            print(f"REVIEW scroll boundary {name} {edge}")
        total += count
        clips += len(edges)
        flags += len(issues)
    print(f"{total} active clicks, {flags} checks, {clips} possible scroll fragments")
    # A scroll boundary can coincide with a genuinely undersized item.
    # Require review of these observations too, never infer an accessibility pass.
    return 1 if flags else 2 if clips else 0


if __name__ == "__main__":
    raise SystemExit(main())
