#!/usr/bin/env python3
"""Terapkan file-file dari update.md (jawaban Claude) ke repo, lalu hapus update.md."""
import re
import sys
from pathlib import Path

SRC = Path(sys.argv[1] if len(sys.argv) > 1 else "update.md")
md = SRC.read_text(encoding="utf-8").replace("\r\n", "\n")
pattern = r"^#{2,4}[ \t]+`([^`]+)`[^\n]*\n+```[^\n]*\n(.*?)\n```"

written = []
for path, body in re.findall(pattern, md, re.M | re.S):
    path = path.strip()
    if path.startswith("java/"):
        path = "app/src/main/" + path
    p = Path(path)
    if p.is_absolute() or ".." in p.parts or path.startswith(".github/"):
        print(f"  lewati {path}")
        continue
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(body.rstrip() + "\n", encoding="utf-8")
    written.append(path)

if not written:
    sys.exit("Tidak ada file di update.md. Salin jawaban Claude pakai tombol Copy.")

# Kalau font belum terpasang, pakai font sistem supaya build tetap jalan
theme = Path("app/src/main/java/id/sinau/ui/Theme.kt")
if theme.exists() and not Path("app/src/main/res/font/plus_jakarta_sans_regular.ttf").exists():
    t = re.sub(r"val Jakarta = FontFamily\(.*?\n\)", "val Jakarta = FontFamily.Default",
               theme.read_text(encoding="utf-8"), flags=re.S)
    theme.write_text(t, encoding="utf-8")

SRC.unlink()
print(f"✓ {len(written)} file diperbarui:")
for w in written:
    print("  " + w)
