#!/usr/bin/env bash
# Pruebas end-to-end de SinReels en un EMULADOR (no en tu móvil: instala apps falsas
# con los nombres de paquete de Instagram/TikTok para simularlas).
# Uso:  bash scripts/e2e.sh              (todo, ~5 min, incluye un reinicio del emulador)
#       SKIP_PAUSE=1 bash scripts/e2e.sh (solo bloqueo y protecciones, ~2 min)
set -u
export MSYS_NO_PATHCONV=1  # Git Bash: no traducir /sdcard
cd "$(dirname "$0")/.."
ADB="${ADB:-$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe}"
SER="${SER:-emulator-5554}"
adb() { "$ADB" -s "$SER" "$@"; }
sh() { adb shell "$@" | tr -d '\r'; }

PASS=0; FAIL=0; FAILS=()
ok()   { PASS=$((PASS+1)); echo "  ✅ $1"; }
bad()  { FAIL=$((FAIL+1)); FAILS+=("$1"); echo "  ❌ $1  (foco: $(focus))"; }
# Ventana con foco; si está en transición (null), la actividad en primer plano.
focus() {
    local f; f=$(sh dumpsys window | grep -m1 "mCurrentFocus=Window" | sed 's/.*{//; s/}.*//')
    [ -n "$f" ] || f=$(sh dumpsys activity activities | grep -m1 -E "topResumedActivity|ResumedActivity:" | sed 's/.*{//; s/}.*//')
    echo "$f"
}
home() { sh input keyevent KEYCODE_HOME; sleep 1; }

# Espera (máx. 5 min) a que el emulador esté tranquilo: recién arrancado va a cámara lenta.
wait_idle() {
    echo "  … esperando a que el emulador esté tranquilo"
    for _ in $(seq 60); do
        l=$(sh cat /proc/loadavg | cut -d' ' -f1 | cut -d. -f1)
        [ -n "$l" ] && [ "$l" -lt 6 ] && return
        sleep 5
    done
}
# Bloqueado = en 8 s el foco sale de [pkg], aparece una pantalla de bloqueo o
# desaparece de la pantalla el reproductor [marca] (regex de resource-id; SinReels vuelve atrás).
expect_blocked() { # desc pkg [marca]
    for _ in $(seq 12); do
        sleep 0.7
        f=$(focus)
        [ -n "$f" ] || continue  # sin foco (transición o sistema arrancando): no cuenta
        if ! grep -q "$2" <<<"$f" || grep -q "Block" <<<"$f"; then ok "$1"; home; return; fi
        if [ -n "${3:-}" ]; then
            ui=$(dump)
            grep -q "<hierarchy" <<<"$ui" && ! grep -qE "resource-id=\"[^\"]*($3)\"" <<<"$ui"                 && { ok "$1"; home; return; }
        fi
    done
    bad "$1"; home
}
IGR="id/clips_viewer_view_pager"; YTR="id/reel_recycler|id/reel_watch_player|id/reel_player_page_container"
# Permitido = tras 3 s el foco sigue en [pkg] (y, si se da, el reproductor [marca] sigue en pantalla:
# SinReels ya no saca de la app, solo vuelve atrás).
expect_allowed() { # desc pkg [marca]
    sleep 3
    local okf=0; grep -q "$2" <<<"$(focus)" && okf=1
    if [ $okf = 1 ] && [ -n "${3:-}" ]; then grep -qE "resource-id=\"[^\"]*($3)\"" <<<"$(dump)" || okf=0; fi
    if [ $okf = 1 ]; then ok "$1"; else bad "$1"; fi
    home
}
fake() { sh am start -S -W -n "$1/com.sinreels.fake.FakeActivity" --es screen "$2" >/dev/null; }

dump() { sh uiautomator dump /sdcard/ui.xml >/dev/null; sh cat /sdcard/ui.xml; }
tap_bounds() { # lee "bounds" de stdin y pulsa en el centro
    local b; b=$(grep -o 'bounds="[^"]*"' | head -1 | grep -oE '[0-9]+' | tr '\n' ' ')
    set -- $b; [ $# -eq 4 ] || return 1
    sh input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 ))
}
tap_id()   { dump | grep -o "resource-id=\"$1\"[^>]*" | tap_bounds; }
tap_text() { dump | grep -o "text=\"$1\"[^>]*" | tap_bounds; }
has_id()   { dump | grep -q "resource-id=\"$1\""; }
# Abre el diálogo de [botón], escribe [frase] (con %s por espacios) y pulsa Continuar.
# Toca el campo antes de escribir y comprueba el texto: si no, se perdía la primera letra.
type_phrase() {
    tap_id "$APP:id/$1" || return 1; sleep 1.5
    local want="${2//%s/ }"
    for _ in 1 2 3; do
        dump | grep -o 'class="android.widget.EditText"[^>]*' | tap_bounds; sleep 1
        sh input keyevent KEYCODE_MOVE_END $(printf 'KEYCODE_DEL %.0s' $(seq 25))  # vacía el campo
        sh input text "$2"; sleep 1
        dump | grep -q "text=\"$want\"" && break
    done
    tap_id android:id/button1; sleep 2
}
unlock() { sh input keyevent KEYCODE_WAKEUP; sh wm dismiss-keyguard; sh input keyevent 82; sleep 1; }
# Siempre a la pantalla principal (si no, Android reabre la última, p. ej. Ajustes).
open_app() { sh am start -W -f 0x14000000 -n $APP/.MainActivity >/dev/null; sleep 2; }

IG=com.instagram.android; TT=com.zhiliaoapp.musically; YTF=app.revanced.android.youtube
APP=com.sinreels.app

sh locksettings set-disabled true >/dev/null 2>&1; sh svc power stayon true; unlock
# Solo emulador: Play Store actualizando apps en segundo plano satura el sistema (ANR de System UI).
sh pm disable-user --user 0 com.android.vending >/dev/null 2>&1
echo "== Instalación =="
# Por defecto prueba la APK "full" release (la que va al móvil); APK=... para otra.
APKF="${APK:-app/build/outputs/apk/full/release/app-full-release.apk}"
# Si la firma no coincide con la instalada (debug ↔ release), se reinstala de cero.
{ adb install -r -g "$APKF" >/dev/null 2>&1 || { sh pm uninstall $APP >/dev/null; adb install -g "$APKF" >/dev/null; }; }     && ok "instala SinReels ($(basename "$APKF"))" || bad "instala SinReels"
for f in instagram tiktok youtube; do
    adb install -r testapps/build/outputs/apk/$f/debug/testapps-$f-debug.apk >/dev/null || bad "instala falsa $f"
done
sh pm clear $APP >/dev/null
sh pm grant $APP android.permission.POST_NOTIFICATIONS
# LIMITACIÓN: varias comprobaciones buscan textos en español (Ajustes se construye por código, sin
# resource-id). El emulador debe estar en español (Ajustes > Sistema > Idiomas); en inglés fallan ~23.
# 'cmd locale set-app-locales' no sirve: la app release sigue mostrándose en inglés.
# Activa el servicio y espera a que Android lo conecte de verdad. En un emulador lento,
# Android puede procesar la reinstalación después y quitarlo de la lista: se reintenta.
enable_service() {
    for _ in 1 2 3 4 5 6; do
        sh settings put secure enabled_accessibility_services $APP/.BlockerService
        sh settings put secure accessibility_enabled 1
        for _ in $(seq 10); do
            sleep 2; sh dumpsys accessibility | grep -q "label=SinReels" && return 0
        done
    done
    return 1
}
sleep 10  # deja que Android termine de procesar la instalación
echo "  … esperando a que el servicio arranque"; enable_service; wait_idle
fake $IG feed; sleep 4; home
grep -q "$APP/.BlockerService" <<<"$(sh settings get secure enabled_accessibility_services)" \
    && ok "servicio de accesibilidad activo" || bad "servicio de accesibilidad activo"

echo "== Instagram (falso) =="
fake $IG feed;  expect_allowed "feed de Instagram permitido" $IG
fake $IG story; expect_allowed "historias de Instagram permitidas" $IG
fake $IG short; expect_blocked "Reels de Instagram bloqueados" $IG "$IGR"
fake $IG feed; sleep 2; tap_id "$IG:id/btn_short"; sleep 4
# Modo por defecto: vuelve a la pestaña anterior SIN salir de Instagram.
if grep -q "$IG" <<<"$(focus)" && has_id "$IG:id/feed_recycler"; then ok "Reel desde el feed: vuelve al feed sin salir de Instagram"
else bad "Reel desde el feed: vuelve al feed sin salir de Instagram"; fi
home

echo "== TikTok (falso) =="
fake $TT feed; expect_blocked "TikTok bloqueado al abrirlo" $TT

echo "== YouTube (cliente modificado falso) =="
fake $YTF feed;  expect_allowed "inicio de YouTube (con estantería Shorts) permitido" $YTF
fake $YTF short; expect_blocked "Shorts de YouTube bloqueados" $YTF "$YTR"

echo "== YouTube real =="
if sh pm path com.google.android.youtube | grep -q package; then
    sh am start -f 0x10008000 -a android.intent.action.VIEW -d "https://www.youtube.com/shorts/aqz-KE-bpKQ" com.google.android.youtube >/dev/null
    sleep 4
    if grep -q "NewVersionAvailable" <<<"$(focus)"; then
        echo "  (YouTube del emulador pide actualizarse; se omite)"; home
    else expect_blocked "Short real en la app de YouTube bloqueado" com.google.android.youtube "$YTR"; fi
else echo "  (YouTube no instalado, se omite)"; fi

echo "== Chrome =="
chrome() {
    sh am start -a android.intent.action.VIEW -d "$1" com.android.chrome >/dev/null; sleep 4
    # Cierra diálogos de primer uso de Chrome si aparecen.
    dump | grep -q 'com.android.chrome:id/negative_button' && { tap_id com.android.chrome:id/negative_button; sleep 2
        sh am start -a android.intent.action.VIEW -d "$1" com.android.chrome >/dev/null; sleep 4; }
}
chrome "https://www.youtube.com/shorts/aqz-KE-bpKQ"; expect_blocked "youtube.com/shorts en Chrome bloqueado" com.android.chrome
chrome "https://www.tiktok.com/explore";          expect_blocked "tiktok.com en Chrome bloqueado" com.android.chrome
chrome "https://www.instagram.com/reels/";        expect_blocked "instagram.com/reels en Chrome bloqueado" com.android.chrome
chrome "https://es.wikipedia.org/wiki/Android";   expect_allowed "web normal en Chrome permitida" com.android.chrome

echo "== Modos de bloqueo (configurables) =="
# Elige un modo en la pantalla principal (la sección está abajo: se desplaza primero).
open_settings() { open_app; tap_id "$APP:id/btnSettings"; sleep 2; }
set_mode() {
    open_settings; sh input swipe 540 1800 540 300 300; sleep 1
    tap_text "$1" || { sh input swipe 540 1800 540 300 300; sleep 1; tap_text "$1"; }; sleep 1; home
}
set_mode "Volver atrás + tarjeta"
fake $IG feed; sleep 2; tap_id "$IG:id/btn_short"; sleep 5
if grep -q "BlockCardActivity" <<<"$(focus)"; then ok "modo tarjeta: aparece la tarjeta"
    tap_id "$APP:id/btnHome"; sleep 2
    if grep -q "$IG" <<<"$(focus)" && has_id "$IG:id/feed_recycler"; then ok "modo tarjeta: el botón vuelve al feed de Instagram"
    else bad "modo tarjeta: el botón vuelve al feed de Instagram"; fi
else bad "modo tarjeta: aparece la tarjeta"; fi
home
set_mode "Pantalla de bloqueo y salir"
fake $IG feed; sleep 2; tap_id "$IG:id/btn_short"; sleep 4
grep -q "BlockActivity" <<<"$(focus)" && ok "modo estricto: pantalla de bloqueo completa" || bad "modo estricto: pantalla de bloqueo completa"
home
set_mode "Volver atrás + aviso pequeño"

echo "== Ajustes, estadísticas y panel rápido =="
open_settings
grep -q "SettingsActivity" <<<"$(focus)" && ok "se abre Ajustes" || bad "se abre Ajustes"
# Aflojar (apagar Instagram) fuera de una pausa no se permite.
tap_text "Reels de Instagram"; sleep 2
dump | grep -q "Primero pide una pausa" && ok "apagar Instagram sin pausa: no se permite" || bad "apagar Instagram sin pausa: no se permite"
tap_text "Entendido"; sleep 1; home
fake $IG short; expect_blocked "Instagram sigue bloqueado tras intentar apagarlo" $IG "$IGR"
open_app; tap_id "$APP:id/btnStatsScreen"; sleep 2
ui=$(dump); grep -q "StatsActivity" <<<"$(focus)" && grep -q "Distracciones evitadas" <<<"$ui" && grep -qE "(día seguido|días seguidos) sin pedir pausa" <<<"$ui" && ok "estadísticas: gráfico y racha" || bad "estadísticas: gráfico y racha"
home
if sh cmd statusbar add-tile $APP/.QuickTile >/dev/null 2>&1; then
    # Se pulsa el botón de verdad en el panel ("click-tile" de adb no es fiable).
    sleep 2; sh cmd statusbar expand-settings; sleep 3
    qs=$(dump)
    grep -qE 'text="SinReels, (Protegido|Pausa)' <<<"$qs" && ok "panel rápido muestra el estado" || bad "panel rápido muestra el estado"
    grep -oE '<node[^>]*text="SinReels, [^>]*>' <<<"$qs" | tap_bounds; sleep 3
    grep -q "$APP" <<<"$(focus)" && ok "botón del panel rápido abre SinReels" || bad "botón del panel rápido abre SinReels"
    sh cmd statusbar collapse >/dev/null 2>&1; home
else echo "  (este Android no permite añadir el botón por adb; se omite)"; fi

echo "== Anti-desactivación =="
sh am start -f 0x10008000 -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:$APP >/dev/null
expect_blocked "info de SinReels (desinstalar/forzar detención) protegida" com.android.settings
sh am start -f 0x10008000 -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:com.android.chrome >/dev/null
expect_allowed "info de otra app accesible" com.android.settings
sh am start -f 0x10008000 -a android.settings.ACCESSIBILITY_SETTINGS >/dev/null
expect_allowed "lista general de accesibilidad accesible" com.android.settings
sh am start -f 0x10008000 -a android.settings.ACCESSIBILITY_SETTINGS >/dev/null; sleep 3
if tap_text "SinReels"; then expect_blocked "pantalla 'Usar SinReels' (accesibilidad) protegida" com.android.settings
else bad "encontrar SinReels en Accesibilidad"; home; fi

if [ -z "${SKIP_PAUSE:-}" ]; then
    echo "== Pausas =="
    open_app
    tap_id $APP:id/btn5; sleep 2
    has_id $APP:id/btnEndPause && ok "primera pausa: al instante y sin frase" || bad "primera pausa: al instante y sin frase"
    [ "$(sh dumpsys alarm | grep -c "PauseAlarmReceiver\|$APP")" -gt 0 ]         && ok "aviso de fin de pausa programado" || bad "aviso de fin de pausa programado"
    home
    fake $IG short; expect_allowed "durante la pausa los Reels se permiten" $IG "$IGR"
    fake $TT feed;  expect_allowed "durante la pausa TikTok se permite" $TT

    open_app
    tap_id $APP:id/btnEndPause; sleep 2
    dump | grep -q "la siguiente pide escribir la frase" && ok "tras la pausa: espera mostrada" || bad "tras la pausa: espera mostrada"
    home
    fake $IG short; expect_blocked "tras la pausa vuelve el bloqueo" $IG "$IGR"

    open_app
    type_phrase btn5 "quiero%sverlo"
    has_id $APP:id/btnEndPause && bad "en la espera: frase incorrecta rechazada" || ok "en la espera: frase incorrecta rechazada"
    type_phrase btn10 "elijo%sdistraerme"
    has_id $APP:id/btnEndPause && ok "en la espera: con la frase la pausa empieza al instante"         || bad "en la espera: con la frase la pausa empieza al instante"
    home
    fake $IG short; expect_allowed "segunda pausa: Reels permitidos enseguida" $IG "$IGR"
    open_app; tap_id $APP:id/btnEndPause; sleep 2; home

    echo "  … reiniciando el emulador (la espera no debe saltarse)"
    adb reboot; sleep 10; adb wait-for-device
    until [ "$(sh getprop sys.boot_completed)" = "1" ]; do sleep 3; done
    until sh dumpsys window | grep -q "mCurrentFocus=Window"; do sleep 3; unlock; done; wait_idle
    open_app
    dump | grep -q "la siguiente pide escribir la frase" && ok "reiniciar no salta la espera" || bad "reiniciar no salta la espera"
    home
    sh cmd statusbar expand-notifications; sleep 3
    dump | grep -q "SinReels está desactivado" && bad "tras reiniciar no hay falso aviso de 'desactivado'"         || ok "tras reiniciar no hay falso aviso de 'desactivado'"
    sh cmd statusbar collapse >/dev/null 2>&1
    fake $IG short; expect_blocked "tras reiniciar sigue bloqueando" $IG "$IGR"
fi

echo "== Excepciones de Instagram (configurables) =="
tap_has() { dump | grep -o "text=\"[^\"]*$1[^\"]*\"[^>]*" | tap_bounds; }
in_reel() { grep -q "$IG" <<<"$(focus)" && has_id "$IG:id/clips_viewer_view_pager"; }
fake $IG dm; sleep 2; tap_id "$IG:id/btn_dm_reel"; sleep 4
in_reel && bad "apagadas: Reel de un mensaje bloqueado" || ok "apagadas: Reel de un mensaje bloqueado"
home
open_settings; tap_has "que me mandan por mensaje"; sleep 2
dump | grep -q "Primero pide una pausa" && ok "activarlas sin pausa: no se permite" || bad "activarlas sin pausa: no se permite"
tap_text "Entendido"; sleep 1; home
open_app
if has_id "$APP:id/btnEndPause"; then :; elif dump | grep -q "pide escribir la frase"; then type_phrase btn5 "elijo%sdistraerme"
else tap_id "$APP:id/btn5"; sleep 2; fi
open_settings; tap_has "que me mandan por mensaje"; sleep 1.5; tap_has "del inicio de cuentas que sigo"; sleep 1.5
ui=$(dump)
grep -q 'text="Dejar ver Reels que me mandan[^"]*"[^>]*checked="true"' <<<"$ui" &&
    grep -q 'text="Dejar ver Reels del inicio[^"]*"[^>]*checked="true"' <<<"$ui" && ok "durante una pausa se activan" || bad "durante una pausa se activan"
home; open_app; tap_id "$APP:id/btnEndPause"; sleep 2; home

fake $IG dm; sleep 2; tap_id "$IG:id/btn_dm_reel"; sleep 4
in_reel && ok "Reel de un mensaje: se puede ver" || bad "Reel de un mensaje: se puede ver"
tap_id "$IG:id/btn_next"; sleep 4
in_reel && bad "pasar a otro Reel desde el mensaje: bloqueado" || ok "pasar a otro Reel desde el mensaje: bloqueado"
has_id "$IG:id/row_thread_composer_edittext" && ok "…y vuelves al chat para responder" || bad "…y vuelves al chat para responder"
home
fake $IG feed; sleep 2; tap_id "$IG:id/btn_short"; sleep 4
in_reel && ok "inicio: Reel de cuenta que sigues se puede ver" || bad "inicio: Reel de cuenta que sigues se puede ver"
tap_id "$IG:id/btn_next"; sleep 4
in_reel && bad "inicio: deslizar a uno sugerido se bloquea" || ok "inicio: deslizar a uno sugerido se bloquea"
home
fake $IG feed; sleep 2; tap_id "$IG:id/btn_suggested"; sleep 4
in_reel && bad "inicio: Reel sugerido bloqueado" || ok "inicio: Reel sugerido bloqueado"
home; sleep 3   # en la pantalla de inicio se olvida de dónde venías
fake $IG short; expect_blocked "Reel abierto directamente sigue bloqueado" $IG "$IGR"

echo "== Explorar y límite diario (configurables) =="
fake $IG explore; sleep 3
in_explore() { grep -q "$IG" <<<"$(focus)" && has_id "$IG:id/explore_grid"; }
in_explore && ok "Explorar permitido por defecto" || bad "Explorar permitido por defecto"
home
# Ajustes que aflojan (límite diario) solo en pausa: se pide con la frase.
open_app
if has_id "$APP:id/btnEndPause"; then :; elif dump | grep -q "pide escribir la frase"; then type_phrase btn5 "elijo%sdistraerme"
else tap_id "$APP:id/btn5"; sleep 2; fi
open_settings
tap_has "Bloquear también Explorar"; sleep 1.5
find_text() { for _ in 1 2 3 4 5; do dump | grep -q "$1" && return 0; sh input swipe 540 1700 540 700 300; sleep 1; done; return 1; }
# Los botones salen en MAYÚSCULAS en el volcado de pantalla.
find_text "DIARIO: NINGUNO" && tap_has "DIARIO: NINGUNO"; sleep 1.5
tap_text "5 min al día"; sleep 1.5
dump | grep -q "DIARIO: 5 MIN" && ok "límite diario de 5 min configurado" || bad "límite diario de 5 min configurado"
home; open_app; tap_id "$APP:id/btnEndPause"; sleep 2
dump | grep -q "Límite diario: .* de 5 min usados hoy" && ok "pantalla principal muestra el límite" || bad "pantalla principal muestra el límite"
home
fake $IG explore; sleep 5
dump | grep -o "resource-id=\"$IG:id/action_bar_search_edit_text\"[^>]*" | grep -q 'focused="true"'     && ok "Explorar con la opción: te lleva al buscador" || bad "Explorar con la opción: te lleva al buscador"
sh input text "ana"; sleep 3
in_explore && ok "buscar cuentas sigue funcionando" || bad "buscar cuentas sigue funcionando"
home
fake $IG short; sleep 5
in_reel && ok "con límite diario: Reels permitidos mientras queda tiempo" || bad "con límite diario: Reels permitidos mientras queda tiempo"
echo "  … viendo Reels 5 min y medio para gastar el límite"
for _ in $(seq 11); do sleep 30; sh input keyevent KEYCODE_WAKEUP; done
in_reel && bad "al acabarse el límite se bloquea" || ok "al acabarse el límite se bloquea"
home
fake $IG short; expect_blocked "con el límite gastado sigue bloqueado" $IG "$IGR"
open_app; dump | grep -q "se acabó por hoy" && ok "la app indica que se acabó por hoy" || bad "la app indica que se acabó por hoy"
home

echo
echo "== Resultado: $PASS OK, $FAIL fallos =="
for f in "${FAILS[@]:-}"; do [ -n "$f" ] && echo "   - $f"; done
[ $FAIL -eq 0 ]
