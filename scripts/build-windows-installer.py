#!/usr/bin/env python3
"""Crea installer Windows .exe (SFX 7-Zip) con JRE Windows incluso.

jpackage non può produrre EXE/MSI cross-compiling da Linux: questo script
scarica un JRE Windows Temurin, prepara lo stage applicativo e genera un
Setup.exe autoestraente installabile su Windows 10/11 x64.
"""

from __future__ import annotations

import os
import shutil
import subprocess
import textwrap
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TOOLS = ROOT / ".tools"
JAVA_HOME = next(TOOLS.glob("jdk-25*"))
MAVEN = TOOLS / "apache-maven-3.9.9" / "bin" / "mvn"
DIST = ROOT / "dist" / "windows"
STAGE = DIST / "stage"
CACHE = TOOLS / "windows-cache"
WEB_OUT = ROOT / "web" / "pacchetto windows"
APP_NAME = "FatturazionePMI"
VERSION = "1.0.0"
VENDOR = "Nexsite"

# Temurin 25 Windows x64 JRE (API Adoptium)
ADOPTIUM_API = (
    "https://api.adoptium.net/v3/binary/latest/25/ga/windows/x64/jre/hotspot/normal/eclipse"
    "?project=jdk"
)
# LZMA SDK include il modulo SFX installer (7zSD.sfx)
LZMA_SDK = (
    "https://github.com/ip7z/7zip/releases/download/25.01/lzma2501.7z"
)


def run(cmd: list[str], **kwargs) -> None:
    print("+", " ".join(str(c) for c in cmd), flush=True)
    subprocess.run(cmd, check=True, **kwargs)


def download(url: str, dest: Path) -> None:
    dest.parent.mkdir(parents=True, exist_ok=True)
    if dest.exists() and dest.stat().st_size > 1_000_000:
        print(f"cache hit: {dest}", flush=True)
        return
    print(f"download: {url}", flush=True)
    req = urllib.request.Request(url, headers={"User-Agent": "fatturazione-pmi-builder/1.0"})
    with urllib.request.urlopen(req, timeout=600) as resp, dest.open("wb") as out:
        shutil.copyfileobj(resp, out)
    print(f"saved: {dest} ({dest.stat().st_size} bytes)", flush=True)


def ensure_jar() -> Path:
    jar = ROOT / "target" / "fatturazione.jar"
    env = os.environ.copy()
    env["JAVA_HOME"] = str(JAVA_HOME)
    env["PATH"] = f"{JAVA_HOME}/bin:{MAVEN.parent}:{env.get('PATH', '')}"
    if not jar.exists():
        run([str(MAVEN), "-q", "-DskipTests", "package"], cwd=ROOT, env=env)
    if not jar.exists():
        raise SystemExit("JAR non trovato dopo il build Maven.")
    return jar


def extract_windows_jre() -> Path:
    CACHE.mkdir(parents=True, exist_ok=True)
    archive = CACHE / "temurin-25-jre-windows-x64.zip"
    jre_root = CACHE / "jre-windows"
    if not (jre_root / "bin" / "java.exe").exists():
        download(ADOPTIUM_API, archive)
        if jre_root.exists():
            shutil.rmtree(jre_root)
        jre_root.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(archive) as zf:
            zf.extractall(jre_root)
        # Temurin zip ha una cartella top-level tipo jdk-25+xx-jre
        children = [p for p in jre_root.iterdir() if p.is_dir()]
        if len(children) == 1 and not (jre_root / "bin" / "java.exe").exists():
            nested = children[0]
            for item in nested.iterdir():
                shutil.move(str(item), jre_root / item.name)
            nested.rmdir()
    if not (jre_root / "bin" / "java.exe").exists():
        raise SystemExit(f"JRE Windows non valido in {jre_root}")
    return jre_root


def ensure_7z_sfx() -> Path:
    CACHE.mkdir(parents=True, exist_ok=True)
    archive = CACHE / "lzma-sdk.7z"
    sfx = CACHE / "7zSD.sfx"
    if not sfx.exists():
        download(LZMA_SDK, archive)
        run(["7z", "x", "-y", f"-o{CACHE / 'lzma'}", str(archive), "bin/7zSD.sfx"])
        candidate = CACHE / "lzma" / "bin" / "7zSD.sfx"
        if candidate.exists():
            shutil.copy2(candidate, sfx)
    if not sfx.exists():
        raise SystemExit("7zSD.sfx non trovato dopo l'estrazione del LZMA SDK.")
    return sfx


def write_stage(jar: Path, jre: Path) -> Path:
    if STAGE.exists():
        shutil.rmtree(STAGE)
    app_dir = STAGE / APP_NAME
    app_dir.mkdir(parents=True)

    # Runtime Windows
    shutil.copytree(jre, app_dir / "runtime", symlinks=False)

    # App
    (app_dir / "app").mkdir()
    shutil.copy2(jar, app_dir / "app" / "fatturazione.jar")

    icon = ROOT / "src" / "main" / "resources" / "app-icon-256.png"
    if icon.exists():
        shutil.copy2(icon, app_dir / "app" / "app-icon.png")

    launcher = app_dir / f"{APP_NAME}.bat"
    launcher.write_text(
        textwrap.dedent(
            f"""\
            @echo off
            setlocal
            set "HERE=%~dp0"
            set "JAVA=%HERE%runtime\\bin\\java.exe"
            if not exist "%JAVA%" (
              echo Runtime Java non trovato.
              pause
              exit /b 1
            )
            start "" "%JAVA%" --enable-native-access=ALL-UNNAMED -jar "%HERE%app\\fatturazione.jar"
            endlocal
            """
        ),
        encoding="utf-8",
        newline="\r\n",
    )

    # Script installazione scorciatoie (eseguito dopo estrazione SFX)
    install = app_dir / "install-shortcuts.bat"
    install.write_text(
        textwrap.dedent(
            f"""\
            @echo off
            setlocal EnableExtensions
            set "APPDIR=%~dp0"
            set "STARTMENU=%APPDATA%\\Microsoft\\Windows\\Start Menu\\Programs\\{VENDOR}"
            mkdir "%STARTMENU%" >nul 2>&1
            powershell -NoProfile -Command ^
              "$s=(New-Object -ComObject WScript.Shell).CreateShortcut('%STARTMENU%\\{APP_NAME}.lnk');" ^
              "$s.TargetPath='%APPDIR%{APP_NAME}.bat';" ^
              "$s.WorkingDirectory='%APPDIR%';" ^
              "$s.Description='Fatturazione PMI';" ^
              "$s.Save()"
            powershell -NoProfile -Command ^
              "$s=(New-Object -ComObject WScript.Shell).CreateShortcut('%USERPROFILE%\\Desktop\\{APP_NAME}.lnk');" ^
              "$s.TargetPath='%APPDIR%{APP_NAME}.bat';" ^
              "$s.WorkingDirectory='%APPDIR%';" ^
              "$s.Description='Fatturazione PMI';" ^
              "$s.Save()"
            start "" "%APPDIR%{APP_NAME}.bat"
            endlocal
            """
        ),
        encoding="utf-8",
        newline="\r\n",
    )

    readme = app_dir / "LEGGIMI.txt"
    readme.write_text(
        textwrap.dedent(
            f"""\
            Fatturazione PMI {VERSION}
            {VENDOR}

            Requisiti:
            - Windows 10/11 a 64 bit
            - MySQL 8 o MariaDB 10.6 in esecuzione

            Avvio:
            - Usa il collegamento nel menu Start / Desktop
            - oppure esegui {APP_NAME}.bat

            Il runtime Java Windows è già incluso nella cartella runtime\\.
            """
        ),
        encoding="utf-8",
        newline="\r\n",
    )
    return STAGE


def build_sfx(stage: Path, sfx: Path) -> Path:
    DIST.mkdir(parents=True, exist_ok=True)
    archive = DIST / f"{APP_NAME}-payload.7z"
    config = DIST / "sfx-config.txt"
    setup = DIST / f"{APP_NAME}-Setup-{VERSION}.exe"

    if archive.exists():
        archive.unlink()
    run(["7z", "a", "-t7z", "-mx=7", str(archive), f"{stage / APP_NAME}/*"])

    config.write_text(
        textwrap.dedent(
            f"""\
            ;!@Install@!UTF-8!
            Title="{APP_NAME} {VERSION}"
            BeginPrompt="Installare Fatturazione PMI {VERSION} su questo PC?"
            ExtractTitle="Estrazione in corso…"
            ExtractDialogText="Fatturazione PMI"
            InstallPath="%LocalAppData%\\{APP_NAME}"
            RunProgram="install-shortcuts.bat"
            ;!@InstallEnd@!
            """
        ),
        encoding="utf-8",
        newline="\r\n",
    )

    # Concatena modulo SFX + config + archivio → EXE Windows
    with setup.open("wb") as out:
        out.write(sfx.read_bytes())
        out.write(config.read_bytes())
        out.write(archive.read_bytes())

    print(f"SETUP -> {setup} ({setup.stat().st_size} bytes)", flush=True)
    return setup


def publish(setup: Path) -> Path:
    WEB_OUT.mkdir(parents=True, exist_ok=True)
    dest = WEB_OUT / f"{APP_NAME}-Setup.exe"
    shutil.copy2(setup, dest)
    # Rimuovi eventuale duplicato legacy
    legacy = WEB_OUT / f"{APP_NAME}.exe"
    if legacy.exists():
        legacy.unlink()
    print(f"WEB -> {dest}", flush=True)
    return dest


def main() -> None:
    jar = ensure_jar()
    jre = extract_windows_jre()
    sfx = ensure_7z_sfx()
    stage = write_stage(jar, jre)
    setup = build_sfx(stage, sfx)
    publish(setup)


if __name__ == "__main__":
    main()
