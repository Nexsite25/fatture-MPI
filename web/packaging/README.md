# Packaging Fatturazione PMI

Icone usate da jpackage / installer: `src/main/resources/app-icon-256.png` (Linux),
`app-icon.ico` (Windows), `app-icon.icns` (macOS). Stesso emblema 3D della landing
(`web/assets/app-icon.png`).

## Linux

Dalla root del monorepo (con `target/fatturazione.jar` già costruito):

```bash
bash web/packaging/linux/build-linux-packages.sh
```

Produce in `web/pacchetto linux/`:

| File | Contenuto |
|------|-----------|
| `FatturazionePMI-1.0.0-linux-x86_64.run` | Installer interattivo: scelta percorso, icona Desktop + menu |
| `deb/fatturazione-pmi_1.0.0_amd64.deb` | Pacchetto Debian/Ubuntu con shortcut |
| `rpm/…` | Solo se `rpmbuild` è installato (oppure jpackage in container con rpm-build) |

## Windows

Su una macchina Windows:

```powershell
powershell -ExecutionPolicy Bypass -File web\packaging\windows\build-windows-exe.ps1
```

Lo script crea l’app-image, copia le DLL Visual C++ (`vcruntime140.dll`,
`msvcp140.dll`, …) accanto al launcher (necessarie su PC senza redistributable)
e produce `web/pacchetto windows/FatturazionePMI-Setup-1.0.0.exe`.

In alternativa: Inno Setup su `FatturazionePMI.iss`, oppure GitHub Actions
**Package desktop installers** → artifact `fatturazione-pmi-windows-exe`.
