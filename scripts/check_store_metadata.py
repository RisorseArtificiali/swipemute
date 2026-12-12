#!/usr/bin/env python3
"""Checks fastlane/metadata/android against the Play Store limits, for every language.

Each language needs a title, a short and a full description, and a changelog for the versionCode
in app/build.gradle.kts. Phone screenshots, where present, must be 2 to 8 PNGs without alpha, up to
8 MB, with sides of 320 to 3840 px and the long side at most twice the short one (third-party guides
give 2:1; Google's help page only recommends 9:16, so the stricter limit stays). featureGraphic.png
and icon.png, where present, must have their exact sizes. Exits 1 and prints every problem when one is found.
"""

import re
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
METADATA = ROOT / "fastlane/metadata/android"
LIMITS = {"title.txt": 30, "short_description.txt": 80, "full_description.txt": 4000}
CHANGELOG_LIMIT = 500
PHONE_SIDE = (320, 3840)
PHONE_COUNT = (2, 8)
PHONE_BYTES = 8 * 1024 * 1024
EXACT_IMAGES = {"featureGraphic.png": ((1024, 500), False), "icon.png": ((512, 512), True)}
PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"


def version_code() -> int:
    gradle = (ROOT / "app/build.gradle.kts").read_text()
    match = re.search(r"versionCode\s*=\s*(\d+)", gradle)
    if match is None:
        sys.exit("versionCode not found in app/build.gradle.kts")
    return int(match.group(1))


def png_header(path: Path) -> tuple[int, int, bool] | None:
    """Width, height and whether the PNG has an alpha channel, or None if it is not a readable PNG."""
    with path.open("rb") as f:
        header = f.read(26)
    if len(header) < 26 or header[:8] != PNG_SIGNATURE or header[12:16] != b"IHDR":
        return None
    width, height = struct.unpack(">II", header[16:24])
    return width, height, header[25] in (4, 6)


def image_problems(lang: Path) -> list[str]:
    """Phone screenshots (PNG only, which is what this repo ships) and the exact-size store images."""
    problems = []
    shots = sorted(p for p in lang.glob("images/phoneScreenshots/*") if p.is_file() and not p.name.startswith("."))
    if shots and not PHONE_COUNT[0] <= len(shots) <= PHONE_COUNT[1]:
        problems.append(f"{lang.name}: {len(shots)} phone screenshots, allowed {PHONE_COUNT[0]} to {PHONE_COUNT[1]}")
    for path in shots:
        name = f"{lang.name}/{path.relative_to(lang)}"
        header = png_header(path)
        if header is None:
            problems.append(f"{name}: not a readable PNG")
            continue
        width, height, alpha = header
        short, long = sorted((width, height))
        low, high = PHONE_SIDE
        if short < low or long > high or long > 2 * short:
            problems.append(f"{name}: {width}x{height}, sides must be {low} to {high} px, long side at most twice the short")
        if alpha:
            problems.append(f"{name}: has an alpha channel, Play wants 24-bit PNG")
        if path.stat().st_size > PHONE_BYTES:
            problems.append(f"{name}: larger than 8 MB")
    for filename, (size, alpha_allowed) in EXACT_IMAGES.items():
        path = lang / "images" / filename
        if not path.is_file():
            continue
        header = png_header(path)
        if header is None or header[:2] != size or (header[2] and not alpha_allowed):
            problems.append(f"{lang.name}/images/{filename}: must be a {size[0]}x{size[1]} PNG" + ("" if alpha_allowed else " without alpha"))
    return problems


def main() -> int:
    code = version_code()
    problems = []
    languages = sorted(p for p in METADATA.iterdir() if p.is_dir())
    if not languages:
        problems.append(f"no language folder in {METADATA}")
    for lang in languages:
        files = {**LIMITS, f"changelogs/{code}.txt": CHANGELOG_LIMIT}
        for name, limit in files.items():
            path = lang / name
            if not path.is_file():
                problems.append(f"{lang.name}: missing {name}")
                continue
            length = len(path.read_text(encoding="utf-8").rstrip("\n"))
            if length == 0 or length > limit:
                problems.append(f"{lang.name}/{name}: {length} characters, allowed 1 to {limit}")
        problems += image_problems(lang)
    for problem in problems:
        print(problem)
    print(f"{len(languages)} languages, versionCode {code}, {len(problems)} problems")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
