#!/usr/bin/env python3
"""Check an opt-in 1,1 BFI cadence CSV; this does not measure panel presentation."""
import csv
import sys


def check(path):
    with open(path) as source:
        rows = [r for r in csv.DictReader(line for line in source if not line.startswith("#"))
                if r["kind"] in ("native", "bfi") and int(r["target"]) > 0]
    assert len(rows) >= 200, "Record at least 200 blackout samples with the 1,1 pattern"
    targets = [int(r["target"]) for r in rows]
    steps = [round((b - a) / (1e9 / 120)) for a, b in zip(targets, targets[1:])]
    skipped = sum(max(0, step - 1) for step in steps)
    repeats = sum(a["black"] == b["black"] for a, b in zip(rows, rows[1:]))
    print(f"{len(rows)} blackout samples; {skipped} skipped 120 Hz slots; {repeats} repeated states")
    assert all(step > 0 for step in steps), "Duplicate or backward presentation targets"
    assert skipped / sum(steps) < .01, "More than 1% of blackout slots were skipped"
    assert repeats / len(steps) < .01, "More than 1% of 1,1 states failed to alternate"


if __name__ == "__main__":
    check(sys.argv[1])
