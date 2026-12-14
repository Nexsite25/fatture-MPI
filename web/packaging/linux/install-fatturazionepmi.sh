#!/usr/bin/env bash
# Installer interattivo Fatturazione PMI (Linux)
# - scelta percorso di installazione
# - icona nel menu applicazioni e sul Desktop
set -euo pipefail

APP_NAME="FatturazionePMI"
APP_LABEL="Fatturazione PMI"
VERSION="1.0.0"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PAYLOAD_DIR="${SCRIPT_DIR}/payload"
DEFAULT_DIR="${HOME}/Applications/${APP_NAME}"

die() { echo "Errore: $*" >&2; exit 1; }

need_payload() {
  [[ -d "${PAYLOAD_DIR}/${APP_NAME}" ]] || die "Payload non trovato in ${PAYLOAD_DIR}/${APP_NAME}"
  [[ -x "${PAYLOAD_DIR}/${APP_NAME}/bin/${APP_NAME}" ]] \
    || die "Eseguibile non trovato: ${PAYLOAD_DIR}/${APP_NAME}/bin/${APP_NAME}"
}

ask_install_dir() {
  local chosen=""
  if command -v zenity >/dev/null 2>&1; then
    chosen="$(zenity --file-selection --directory --title="Scegli la cartella di installazione" \
      --filename="${DEFAULT_DIR}/" 2>/dev/null || true)"
  elif command -v kdialog >/dev/null 2>&1; then
    chosen="$(kdialog --getexistingdirectory "${HOME}" 2>/dev/null || true)"
  fi
  if [[ -z "${chosen}" ]]; then
    echo
    echo "=== Installazione ${APP_LABEL} ${VERSION} ==="
    echo "Premi Invio per usare il percorso predefinito oppure digita un altro percorso."
    read -r -p "Cartella di installazione [${DEFAULT_DIR}]: " chosen
  fi
  chosen="${chosen:-$DEFAULT_DIR}"
  # Se l'utente sceglie una cartella genitore, appendiamo il nome app
  if [[ "$(basename "${chosen}")" != "${APP_NAME}" ]]; then
    chosen="${chosen%/}/${APP_NAME}"
  fi
  printf '%s' "${chosen}"
}

create_desktop_entry() {
  local install_dir="$1"
  local desktop_file="$2"
  local icon_src
  icon_src="$(find "${install_dir}" -type f \( -name '*.png' -o -name 'FatturazionePMI.png' \) 2>/dev/null | head -1 || true)"
  if [[ -z "${icon_src}" ]]; then
    icon_src="${install_dir}/lib/${APP_NAME}.png"
  fi

  cat > "${desktop_file}" <<EOF
[Desktop Entry]
Version=1.0
Type=Application
Name=${APP_LABEL}
Comment=Gestionale fatturazione per PMI — Nexsite
Exec="${install_dir}/bin/${APP_NAME}"
Icon=${icon_src}
Terminal=false
Categories=Office;Finance;
StartupNotify=true
EOF
  chmod 644 "${desktop_file}"
}

main() {
  need_payload
  local install_dir
  install_dir="$(ask_install_dir)"
  mkdir -p "$(dirname "${install_dir}")"
  rm -rf "${install_dir}"
  mkdir -p "${install_dir}"
  echo "Installazione in: ${install_dir}"
  cp -a "${PAYLOAD_DIR}/${APP_NAME}/." "${install_dir}/"
  chmod +x "${install_dir}/bin/${APP_NAME}" || true

  local apps_dir="${HOME}/.local/share/applications"
  local desktop_dir="${HOME}/Desktop"
  [[ -d "${HOME}/Scrivania" ]] && desktop_dir="${HOME}/Scrivania"
  mkdir -p "${apps_dir}"
  mkdir -p "${desktop_dir}"

  create_desktop_entry "${install_dir}" "${apps_dir}/fatturazione-pmi.desktop"
  create_desktop_entry "${install_dir}" "${desktop_dir}/Fatturazione PMI.desktop"
  chmod +x "${desktop_dir}/Fatturazione PMI.desktop" || true

  if command -v update-desktop-database >/dev/null 2>&1; then
    update-desktop-database "${apps_dir}" >/dev/null 2>&1 || true
  fi
  if command -v gtk-update-icon-cache >/dev/null 2>&1; then
    gtk-update-icon-cache -f -t "${HOME}/.local/share/icons" >/dev/null 2>&1 || true
  fi

  if command -v zenity >/dev/null 2>&1; then
    zenity --info --title="${APP_LABEL}" --width=420 \
      --text="Installazione completata.\n\nPercorso: ${install_dir}\n\nÈ stata creata un'icona sul Desktop e nel menu applicazioni." \
      >/dev/null 2>&1 || true
  fi

  echo
  echo "Installazione completata."
  echo "  App:     ${install_dir}/bin/${APP_NAME}"
  echo "  Desktop: ${desktop_dir}/Fatturazione PMI.desktop"
  echo "  Menu:    ${apps_dir}/fatturazione-pmi.desktop"
}

main "$@"
