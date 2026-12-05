#!/usr/bin/env python3
"""Rakit proyek Android "Sinau" dari jawaban Claude yang disimpan sebagai sinau.md."""
import re
import shutil
import subprocess
import sys
import urllib.request
from pathlib import Path

SRC = Path(sys.argv[1] if len(sys.argv) > 1 else "sinau.md")
OUT = Path(".")

REQUIRED = [
    "build.gradle.kts",
    "app/build.gradle.kts",
    "app/src/main/AndroidManifest.xml",
    "app/src/main/res/values/themes.xml",
] + [f"app/src/main/java/id/sinau/{p}" for p in [
    "SinauApp.kt", "MainActivity.kt",
    "data/CookieStore.kt", "data/EtholApi.kt", "data/Db.kt", "data/Repository.kt",
    "work/NotifWorker.kt",
    "ui/Theme.kt", "ui/Components.kt", "ui/LoginScreen.kt", "ui/TodayScreen.kt", "ui/Root.kt",
]]

EXTRA = {
    "settings.gradle.kts": """pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "Sinau"
include(":app")
""",
    "gradle.properties": """org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
""",
    "gradle/wrapper/gradle-wrapper.properties": r"""distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.11.1-bin.zip
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
""",
    ".gitignore": """.gradle/
.kotlin/
build/
local.properties
.idea/
*.iml
*.apk
captures/
.DS_Store
""",
    "app/src/main/res/values/colors.xml": """<resources>
    <color name="ic_bg">#FFCF33</color>
</resources>
""",
    "app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml": """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_bg" />
    <foreground android:drawable="@drawable/ic_launcher_fg" />
</adaptive-icon>
""",
    "app/src/main/res/drawable/ic_launcher_fg.xml": """<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="8"
        android:pathData="M54,36 A18,18 0 1,1 53.99,36 Z" />
    <path android:fillColor="#121212" android:pathData="M54,48 A6,6 0 1,1 53.99,48 Z" />
</vector>
""",
}


def write(rel, text):
    p = OUT / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(text, encoding="utf-8")


def fetch(url):
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/4.0"})
        with urllib.request.urlopen(req, timeout=30) as r:
            data = r.read()
        return data if len(data) > 1000 else None
    except Exception:
        return None


def extract_files():
    md = SRC.read_text(encoding="utf-8").replace("\r\n", "\n")
    found = {}
    pattern = r"^#{2,4}[ \t]+`([^`]+)`[^\n]*\n+```[^\n]*\n(.*?)\n```"
    for path, body in re.findall(pattern, md, re.M | re.S):
        path = path.strip()
        if path.startswith("java/"):
            path = "app/src/main/" + path
        found[path] = body.rstrip() + "\n"
    missing = [p for p in REQUIRED if p not in found]
    if missing:
        sys.exit("File tidak ketemu di sinau.md:\n  " + "\n  ".join(missing)
                 + "\nSalin jawaban Claude pakai tombol Copy (bukan blok manual), lalu coba lagi.")
    return found


def setup_font():
    font_dir = OUT / "app/src/main/res/font"
    font_dir.mkdir(parents=True, exist_ok=True)
    reg = bold = None
    css = fetch("https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;700")
    if css:
        urls = dict(re.findall(r"font-weight:\s*(\d+);.*?url\((https://[^)]+?\.ttf)\)", css.decode(), re.S))
        reg, bold = fetch(urls.get("400", "")), fetch(urls.get("700", ""))
    if not (reg and bold):
        var = fetch("https://raw.githubusercontent.com/google/fonts/main/ofl/plusjakartasans/PlusJakartaSans%5Bwght%5D.ttf")
        reg = bold = var
    if reg and bold:
        (font_dir / "plus_jakarta_sans_regular.ttf").write_bytes(reg)
        (font_dir / "plus_jakarta_sans_bold.ttf").write_bytes(bold)
        print("✓ Font Plus Jakarta Sans terpasang")
    else:
        theme = OUT / "app/src/main/java/id/sinau/ui/Theme.kt"
        t = re.sub(r"val Jakarta = FontFamily\(.*?\n\)", "val Jakarta = FontFamily.Default",
                   theme.read_text(encoding="utf-8"), flags=re.S)
        theme.write_text(t, encoding="utf-8")
        print("! Font gagal diunduh, sementara pakai font sistem")


def setup_keystore():
    """Kunci debug tetap → APK baru bisa dipasang menimpa yang lama tanpa uninstall."""
    ks = OUT / "app/debug.keystore"
    if not ks.exists() and shutil.which("keytool"):
        subprocess.run([
            "keytool", "-genkeypair", "-keystore", str(ks),
            "-storepass", "android", "-keypass", "android", "-alias", "androiddebugkey",
            "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
            "-dname", "CN=Android Debug,O=Android,C=US",
        ], check=True, capture_output=True)
    if not ks.exists():
        print("! keytool tidak ada, kunci debug dilewati")
        return
    gb = OUT / "app/build.gradle.kts"
    s = gb.read_text(encoding="utf-8")
    if "signingConfigs" not in s:
        s = s.replace("android {\n", """android {
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
""", 1)
        gb.write_text(s, encoding="utf-8")
    print("✓ Kunci debug tetap dipasang")


def main():
    found = extract_files()
    for p, body in {**found, **EXTRA}.items():
        write(p, body)
    print(f"✓ {len(found)} file kode + {len(EXTRA)} file proyek ditulis")
    setup_font()
    setup_keystore()
    print("✓ Selesai. Proyek siap di-build.")


if __name__ == "__main__":
    main()
