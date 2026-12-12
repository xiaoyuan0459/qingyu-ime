"""Read the same 17 x 17 layout as LX17PinYinUtils, excluding the single-key hints."""

import re
from pathlib import Path

KEY_TABLE = (Path(__file__).resolve().parents[1] / "imesdk/src/main/java/com/qingyu"
             / "inputmethod/util/LX17PinYinUtils.kt")


def load_pairs():
    source = KEY_TABLE.read_text(encoding="utf-8")
    match = re.search(r'const val lx17PinyinMap = """(.*?)"""', source, re.S)
    if not match:
        raise ValueError("Missing lx17PinyinMap")
    columns, *rows = (line.strip() for line in match[1].strip().splitlines())
    if not re.fullmatch("[A-Z]{17}", columns) or len(set(columns)) != 17 or len(rows) != 17:
        raise ValueError("Expected 17 distinct keys and 17 rows")
    codes = {}
    for key, row in zip(columns, rows, strict=True):
        cells = row.split(" ")
        if len(cells) != 19 or cells[0] != key:
            raise ValueError(f"Malformed row for {key}")
        for suffix, cell in zip(columns, cells[2:], strict=True):
            if cell == "-":
                continue
            if not re.fullmatch("[a-z]+(,[a-z]+)*", cell):
                raise ValueError(f"Malformed cell for {key + suffix}")
            for sound in cell.split(","):
                codes.setdefault(sound, set()).add(key + suffix)
    return codes
