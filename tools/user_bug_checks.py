#!/usr/bin/env python3
"""Targeted static checks for user-visible bug patterns (pure Python, no JVM).

Runs in CI so regressions of known bug classes are caught without local tooling.
Exit code 1 if any check fails.
"""
import re, sys, pathlib

ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/dev/codex/ui"

failures = []

def scan(pattern, label, ignore_lines=()):
    """Report files/lines matching a regex pattern."""
    rx = re.compile(pattern)
    for path in SRC.rglob("*.kt"):
        for i, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
            if any(tok in line for tok in ignore_lines):
                continue
            if rx.search(line):
                failures.append(f"{label}: {path.name}:{i}: {line.strip()}")

# 1. LazyColumn key falling back to hashCode() (not unique/stable).
scan(r"key\s*=\s*\{[^}]*hashCode\(\)", "hashCode as LazyColumn key")

# 2. Local `var X by remember` shadowing a function parameter named X.
#    Heuristic: a `fun ...(X: ...)` whose body redeclares `var X by remember`.
for path in SRC.rglob("*.kt"):
    text = path.read_text(encoding="utf-8")
    for m in re.finditer(r"fun\s+\w+\(([^)]*)\)", text):
        params = set(re.findall(r"\b(\w+)\s*:", m.group(1)))
        if not params:
            continue
        body_start = m.end()
        body = text[body_start:body_start + 4000]
        for name in params:
            if re.search(rf"\bvar {re.escape(name)} by remember", body):
                failures.append(f"param shadowed by remember: {path.name}: fun {m.group(0).split('(')[0]} param '{name}'")

# 3. Exact `it.text == text` match (would miss trailing whitespace) — but only
#    when it is clearly a user-bubble reconciliation, i.e. contains 'local-'.
scan(r"it\.text\s*==\s*text", "exact text == match (trim before comparing)")

if failures:
    print("user_bug_checks FAILED:")
    for f in failures:
        print("  -", f)
    sys.exit(1)
print("user_bug_checks passed")
