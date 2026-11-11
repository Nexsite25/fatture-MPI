#!/usr/bin/env python3
"""Crea pacchetti .deb e .rpm di Fatturazione PMI con installer stile macOS."""

from __future__ import annotations

import os
import shutil
import subprocess
import textwrap
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TOOLS = ROOT / ".tools"
JAVA_HOME = next(TOOLS.glob("jdk-25*"))
NFPM = TOOLS / "nfpm" / "nfpm"
DIST = ROOT / "dist" / "linux"
APPIMAGE = DIST / "appimage" / "FatturazionePMI"
INSTALLER_SRC = DIST / "installer" / "macos_style_installer.py"
WEB_DEB = ROOT / "web" / "pacchetto linux" / "pacchetto-deb"
WEB_RPM = ROOT / "web" / "pacchetto linux" / "pacchetto-rpm"
PKG_NAME = "fatturazione-pmi"
APP_NAME = "FatturazionePMI"
VERSION = "1.0.0"
SUMMARY = "Gestionale di fatturazione per piccole e medie imprese"
VENDOR = "Nexsite"


def run(cmd: list[str], **kwargs) -> None:
    print("+", " ".join(cmd), flush=True)
    subprocess.run(cmd, check=True, **kwargs)


def ensure_app_image() -> None:
    env = os.environ.copy()
    env["JAVA_HOME"] = str(JAVA_HOME)
    env["PATH"] = f"{JAVA_HOME}/bin:{env.get('PATH', '')}"

    input_dir = DIST / "input"
    input_dir.mkdir(parents=True, exist_ok=True)
    jar = ROOT / "target" / "fatturazione.jar"
    if not jar.is_file():
        raise SystemExit(f"JAR mancante: {jar}")
    shutil.copy2(jar, input_dir / "fatturazione.jar")

    if APPIMAGE.exists():
        shutil.rmtree(APPIMAGE)
    (DIST / "appimage").mkdir(parents=True, exist_ok=True)

    run(
        [
            str(JAVA_HOME / "bin" / "jpackage"),
            "--name",
            APP_NAME,
            "--app-version",
            VERSION,
            "--input",
            str(input_dir),
            "--main-jar",
            "fatturazione.jar",
            "--main-class",
            "com.pmi.fatture.Main",
            "--type",
            "app-image",
            "--dest",
            str(DIST / "appimage"),
            "--icon",
            str(ROOT / "src" / "main" / "resources" / "app-icon-256.png"),
            "--java-options",
            "--enable-native-access=ALL-UNNAMED",
            "--vendor",
            VENDOR,
            "--copyright",
            "Copyright 2026 Nexsite",
            "--description",
            SUMMARY,
        ],
        env=env,
    )


def embed_macos_installer() -> None:
    dest_dir = APPIMAGE / "lib" / "installer"
    dest_dir.mkdir(parents=True, exist_ok=True)
    shutil.copy2(INSTALLER_SRC, dest_dir / "macos_style_installer.py")

    # Branding asset for the GTK installer
    icon = APPIMAGE / "lib" / "FatturazionePMI.png"
    if icon.is_file():
        shutil.copy2(icon, dest_dir / "app-icon.png")

    wrapper = APPIMAGE / "bin" / "FatturazionePMI-Installer"
    wrapper.write_text(
        textwrap.dedent(
            """\
            #!/bin/sh
            set -eu
            HERE="$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)"
            export FATTURAZIONE_INSTALLER_ROOT="$HERE"
            export FATTURAZIONE_PREFIX="${FATTURAZIONE_PREFIX:-/opt/fatturazione-pmi}"
            exec python3 "$HERE/lib/installer/macos_style_installer.py" "$@"
            """
        ),
        encoding="utf-8",
    )
    wrapper.chmod(0o755)

    # Ensure main launcher is executable
    (APPIMAGE / "bin" / APP_NAME).chmod(0o755)


def write_desktop_files(stage: Path) -> None:
    apps = stage / "usr" / "share" / "applications"
    icons = stage / "usr" / "share" / "icons" / "hicolor" / "256x256" / "apps"
    apps.mkdir(parents=True, exist_ok=True)
    icons.mkdir(parents=True, exist_ok=True)

    (apps / f"{PKG_NAME}.desktop").write_text(
        textwrap.dedent(
            f"""\
            [Desktop Entry]
            Version=1.0
            Name=Fatturazione PMI
            Comment={SUMMARY}
            Exec=/opt/{PKG_NAME}/bin/{APP_NAME}
            Icon={PKG_NAME}
            Terminal=false
            Type=Application
            Categories=Office;Finance;
            StartupWMClass=FatturazionePMI
            """
        ),
        encoding="utf-8",
    )
    (apps / f"{PKG_NAME}-installer.desktop").write_text(
        textwrap.dedent(
            f"""\
            [Desktop Entry]
            Version=1.0
            Name=Fatturazione PMI Installer
            Comment=Installer personalizzato stile macOS
            Exec=/opt/{PKG_NAME}/bin/FatturazionePMI-Installer --welcome-only
            Icon={PKG_NAME}
            Terminal=false
            Type=Application
            Categories=System;Settings;
            """
        ),
        encoding="utf-8",
    )
    shutil.copy2(APPIMAGE / "lib" / "FatturazionePMI.png", icons / f"{PKG_NAME}.png")


def stage_payload() -> Path:
    stage = DIST / "nfpm-stage"
    if stage.exists():
        shutil.rmtree(stage)
    opt = stage / "opt" / PKG_NAME
    opt.parent.mkdir(parents=True, exist_ok=True)
    # Dereference Java runtime symlinks so nfpm/dpkg don't hit content collisions.
    run(["cp", "-a", "--dereference", str(APPIMAGE), str(opt)])
    # Restore launcher execute bits lost when copying through some FS paths.
    for name in (APP_NAME, "FatturazionePMI-Installer"):
        path = opt / "bin" / name
        if path.exists():
            path.chmod(0o755)
    write_desktop_files(stage)
    return stage


def write_nfpm_config(stage: Path, package_format: str, outfile: Path) -> Path:
    cfg = DIST / f"nfpm-{package_format}.yaml"
    scripts = DIST / "nfpm-scripts"
    scripts.mkdir(parents=True, exist_ok=True)
    postinstall = scripts / "postinstall.sh"
    postinstall.write_text(
        textwrap.dedent(
            """\
            #!/bin/sh
            set -e
            chmod 755 /opt/fatturazione-pmi/bin/FatturazionePMI || true
            chmod 755 /opt/fatturazione-pmi/bin/FatturazionePMI-Installer || true
            if command -v update-desktop-database >/dev/null 2>&1; then
              update-desktop-database -q /usr/share/applications || true
            fi
            if command -v gtk-update-icon-cache >/dev/null 2>&1; then
              gtk-update-icon-cache -q /usr/share/icons/hicolor || true
            fi
            exit 0
            """
        ),
        encoding="utf-8",
    )
    postinstall.chmod(0o755)

    depends_deb = [
        "python3",
        "python3-gi",
        "gir1.2-gtk-3.0",
        "libasound2t64 | libasound2",
        "libc6",
        "libx11-6",
        "libxext6",
        "libxi6",
        "libxrender1",
        "libxtst6",
        "xdg-utils",
    ]
    depends_rpm = [
        "python3",
        "python3-gobject",
        "gtk3",
        "alsa-lib",
        "libX11",
        "libXext",
        "libXi",
        "libXrender",
        "libXtst",
        "xdg-utils",
    ]

    depends = depends_deb if package_format == "deb" else depends_rpm
    cfg.write_text(
        f"""name: {PKG_NAME}
arch: {"amd64" if package_format == "deb" else "amd64"}
platform: linux
version: "{VERSION}"
release: "1"
section: office
priority: optional
maintainer: {VENDOR} <support@nexsite.it>
description: |
  {SUMMARY}.
  Include runtime Java incorporato e installer grafico personalizzato
  ispirato al DMG macOS (Nexsite).
vendor: {VENDOR}
homepage: https://nexsite.it
license: Proprietary
contents:
  - src: {stage}
    dst: /
    type: tree
scripts:
  postinstall: {postinstall}
depends:
{chr(10).join('  - ' + d for d in depends)}
""",
        encoding="utf-8",
    )
    return cfg


def package_with_nfpm(package_format: str, stage: Path, dest: Path) -> Path:
    dest.parent.mkdir(parents=True, exist_ok=True)
    cfg = write_nfpm_config(stage, package_format, dest)
    # nfpm writes to -t target path
    target = DIST / f"out-{package_format}"
    target.mkdir(parents=True, exist_ok=True)
    run([str(NFPM), "package", "-f", str(cfg), "-p", package_format, "-t", str(target)])
    built = next(target.glob(f"*.{package_format}"))
    shutil.copy2(built, dest)
    print(f"{package_format.upper()} -> {dest} ({dest.stat().st_size} bytes)", flush=True)
    return dest


def main() -> None:
    if not NFPM.is_file():
        raise SystemExit(f"nfpm non trovato: {NFPM}")
    if not INSTALLER_SRC.is_file():
        raise SystemExit(f"Installer mancante: {INSTALLER_SRC}")

    print("== Fatturazione PMI Linux packaging ==")
    ensure_app_image()
    embed_macos_installer()
    stage = stage_payload()

    WEB_DEB.mkdir(parents=True, exist_ok=True)
    WEB_RPM.mkdir(parents=True, exist_ok=True)

    deb = package_with_nfpm("deb", stage, WEB_DEB / "fatturazione-pmi.deb")
    rpm = package_with_nfpm("rpm", stage, WEB_RPM / "fatturazione-pmi.rpm")

    print("Done:")
    print(" ", deb)
    print(" ", rpm)


if __name__ == "__main__":
    main()
