#!/usr/bin/env bash
# Ricostruisce pacchetti Linux per la cartella web/
# - DEB (jpackage + shortcut menu)
# - RPM se rpmbuild è disponibile
# - Installer interattivo .run con scelta percorso + icona Desktop
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
WEB="${ROOT}/web"
OUT_DEB="${WEB}/pacchetto linux/deb"
OUT_RPM="${WEB}/pacchetto linux/rpm"
OUT_RUN="${WEB}/pacchetto linux"
PKG_DIR="${WEB}/packaging/linux"
BUILD="${PKG_DIR}/build"
ICON="${ROOT}/src/main/resources/app-icon-256.png"
JAR="${ROOT}/target/fatturazione.jar"
VERSION="1.0.0"
JAVA_HOME="${JAVA_HOME:-/home/nexsite/.jdks/temurin-25}"
export PATH="${JAVA_HOME}/bin:${PATH}"

die() { echo "Errore: $*" >&2; exit 1; }
need() { command -v "$1" >/dev/null 2>&1 || die "Comando richiesto non trovato: $1"; }

need java
need jpackage
[[ -f "${JAR}" ]] || die "JAR mancante: ${JAR}. Esegui prima 'mvn -f ${ROOT}/pom.xml package'."
[[ -f "${ICON}" ]] || die "Icona mancante: ${ICON}"

rm -rf "${BUILD}"
mkdir -p "${BUILD}/input" "${BUILD}/deb" "${BUILD}/rpm" "${BUILD}/app-image" \
  "${OUT_DEB}" "${OUT_RPM}" "${PKG_DIR}/payload"

cp "${JAR}" "${BUILD}/input/"

echo "==> App image (runtime incluso)"
jpackage \
  --name FatturazionePMI \
  --app-version "${VERSION}" \
  --input "${BUILD}/input" \
  --main-jar fatturazione.jar \
  --main-class com.pmi.fatture.Main \
  --type app-image \
  --icon "${ICON}" \
  --dest "${BUILD}/app-image"

echo "==> DEB con shortcut menu"
jpackage \
  --name FatturazionePMI \
  --app-version "${VERSION}" \
  --input "${BUILD}/input" \
  --main-jar fatturazione.jar \
  --main-class com.pmi.fatture.Main \
  --type deb \
  --icon "${ICON}" \
  --linux-package-name fatturazione-pmi \
  --linux-menu-group Office \
  --linux-shortcut \
  --dest "${BUILD}/deb"

DEB_FILE="$(find "${BUILD}/deb" -name '*.deb' | head -1)"
[[ -n "${DEB_FILE}" ]] || die "DEB non generato"
rm -f "${OUT_DEB}"/*.deb
cp "${DEB_FILE}" "${OUT_DEB}/fatturazione-pmi_${VERSION}_amd64.deb"
echo "    -> ${OUT_DEB}/fatturazione-pmi_${VERSION}_amd64.deb"

if command -v rpmbuild >/dev/null 2>&1; then
  echo "==> RPM con shortcut menu"
  jpackage \
    --name FatturazionePMI \
    --app-version "${VERSION}" \
    --input "${BUILD}/input" \
    --main-jar fatturazione.jar \
    --main-class com.pmi.fatture.Main \
    --type rpm \
    --icon "${ICON}" \
    --linux-package-name fatturazione-pmi \
    --linux-menu-group Office \
    --linux-shortcut \
    --dest "${BUILD}/rpm"
  RPM_FILE="$(find "${BUILD}/rpm" -name '*.rpm' | head -1)"
  [[ -n "${RPM_FILE}" ]] || die "RPM non generato"
  rm -f "${OUT_RPM}"/*.rpm
  cp "${RPM_FILE}" "${OUT_RPM}/fatturazione-pmi-${VERSION}-1.x86_64.rpm"
  echo "    -> ${OUT_RPM}/fatturazione-pmi-${VERSION}-1.x86_64.rpm"
else
  echo "==> RPM saltato (rpmbuild non disponibile)"
fi

echo "==> Payload installer interattivo"
rm -rf "${PKG_DIR}/payload/FatturazionePMI"
cp -a "${BUILD}/app-image/FatturazionePMI" "${PKG_DIR}/payload/"
chmod +x "${PKG_DIR}/install-fatturazionepmi.sh"

echo "==> Self-extracting .run"
RUN_OUT="${OUT_RUN}/FatturazionePMI-${VERSION}-linux-x86_64.run"
TMP_ARCHIVE="${BUILD}/payload.tar.gz"
(
  cd "${PKG_DIR}"
  tar -czf "${TMP_ARCHIVE}" install-fatturazionepmi.sh payload
)

{
  cat <<'HEADER'
#!/usr/bin/env bash
set -euo pipefail
ARCHIVE_MARKER="__ARCHIVE_BELOW__"
SCRIPT_PATH="$(readlink -f "$0" 2>/dev/null || realpath "$0" 2>/dev/null || echo "$0")"
TMPDIR="$(mktemp -d -t fatturazione-pmi-XXXXXX)"
cleanup() { rm -rf "${TMPDIR}"; }
trap cleanup EXIT
echo "Estrazione installer Fatturazione PMI…"
# Salta fino al marker e decomprimi
ARCHIVE_LINE="$(awk "/^${ARCHIVE_MARKER}\$/ {print NR + 1; exit 0;}" "${SCRIPT_PATH}")"
tail -n "+${ARCHIVE_LINE}" "${SCRIPT_PATH}" | tar -xz -C "${TMPDIR}"
chmod +x "${TMPDIR}/install-fatturazionepmi.sh"
exec "${TMPDIR}/install-fatturazionepmi.sh" "$@"
HEADER
  echo "__ARCHIVE_BELOW__"
  cat "${TMP_ARCHIVE}"
} > "${RUN_OUT}"
chmod +x "${RUN_OUT}"
echo "    -> ${RUN_OUT}"

echo
echo "Pacchetti Linux pronti."
ls -lh "${OUT_DEB}"/*.deb 2>/dev/null || true
ls -lh "${OUT_RPM}"/*.rpm 2>/dev/null || true
ls -lh "${RUN_OUT}" 2>/dev/null || true
