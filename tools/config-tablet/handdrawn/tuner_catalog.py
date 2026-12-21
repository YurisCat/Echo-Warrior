"""Map the native tablet's fields to the artist's grid and the packed game texture."""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
MODEL = ROOT / "common/src/client/java/com/yuriscat/echowarrior/client/tuner/TunerModel.java"
SIZE = (384, 224)
FIRST_X, FIRST_Y, STEP = 128, 32, 32
COUNTS = (8, 6, 7, 6, 8, 6)
ATLAS_SIZE = (max(COUNTS) * 16, len(COUNTS) * 16)


def drawing_pos(page, column):
    return FIRST_X + STEP * (column - 1), FIRST_Y + STEP * page


def icon_box(page, column):
    x, y = 16 * (column - 1), 16 * page
    return x, y, x + 16, y + 16


def fields():
    model = MODEL.read_text(encoding="utf8")
    body = model.split("List<Field> FIELDS = List.of(", 1)[1].split(");", 1)[0]
    seen = set()
    for row in body.splitlines():
        if not row.strip() or row.strip().startswith("//"):
            continue
        match = re.match(r'\s*(mult|whole|flag|choice|new Field|percent)\((?:(\d+), )?"([^"]+)", (\d+),', row)
        if not match:
            raise ValueError(f"Cannot identify a tablet field: {row}")
        kind, section, field, col = match.groups()
        # percent() is the only helper that supplies its own section.
        page, column = int(section or 4) // 2, int(col)
        if not (0 <= page < len(COUNTS) and 1 <= column <= COUNTS[page]) or (page, column) in seen:
            raise ValueError(f"Invalid or repeated icon for {field}: {page}, {column}")
        seen.add((page, column))
        yield page, field, column, kind
    if len(seen) != sum(COUNTS):
        raise ValueError(f"Only {len(seen)} of {sum(COUNTS)} tablet icons are mapped")
