# SinReels

**Versión 2.4** (versionCode 7) · 6 idiomas: español (por defecto), inglés, alemán, italiano, francés y portugués (sigue el idioma del móvil; en Android 13+ también se elige por app).

App Android que bloquea **Reels de Instagram**, **TikTok** y **Shorts de YouTube** (y, en modo experimental, Reels de Facebook y Spotlight de Snapchat) para evitar distracciones.

## Qué bloquea
| Dónde | Cómo |
|---|---|
| Instagram | Solo el reproductor de Reels (feed, historias y mensajes siguen funcionando). |
| YouTube | Solo el reproductor de Shorts (vídeos normales OK). |
| TikTok (y TikTok Lite) | La app entera → te manda al inicio. |
| Navegadores (Chrome, Samsung, Firefox, Edge, Brave, Opera…) | URLs `tiktok.com`, `instagram.com/reel(s)`, `youtube.com/shorts`, `facebook.com/reel`, `snapchat.com/spotlight` (también tras la página de cookies de YouTube). |
| Facebook / Snapchat *(experimental)* | La pestaña Reels / Spotlight. Sin probar en un móvil real: ver checklist. |

## Ajustes (todo personalizable)
**Regla de oro:** hacer el bloqueo **más estricto es inmediato**; **aflojarlo solo se puede durante una pausa**. Si no, cambiar un ajuste sería una pausa sin límite.

| Ajuste | Opciones |
|---|---|
| **Qué bloquear** | Un interruptor por app (Instagram, YouTube, TikTok, navegador, Facebook, Snapchat). |
| **Límite diario** | *Ninguno* (bloqueo total, por defecto) o 5–60 min al día de vídeos cortos sumando todas las apps. Mientras queda tiempo se dejan ver (aviso "te quedan X min"); al acabarse se bloquean hasta mañana. Cambiar la hora no da más minutos. |
| **Explorar de Instagram** (opcional) | Bloquea la lupa (rejilla de vídeos). Si tocas el buscador para buscar una cuenta, funciona. |
| **Excepciones de Instagram** (apagadas por defecto) | *Reels que me mandan por mensaje*: se ve **solo ese Reel** (si deslizas a otro, vuelves al chat). *Reels del inicio de cuentas que sigo*: desde la casita se ven los de cuentas que sigues; los sugeridos (con botón "Seguir") se bloquean. La pestaña Reels se bloquea siempre. |
| **Horario** | *Siempre* o *Solo en estas franjas* (p. ej. L–V 9:00–18:00, todos los días 23:00–07:00; pueden cruzar la medianoche). |
| **Pausas** | Pausa más larga: 5 / 10 / 15 / 20 / 30 min (los tres botones se ajustan solos, p. ej. 5/10/15). |
| **Espera entre pausas** | De 30 min a 24 h (por defecto 2 h). |
| **Cuando se bloquea algo** | *Volver atrás + aviso pequeño* (por defecto: vuelves a tu pestaña sin salir de la app), *Volver atrás + tarjeta* (con botón "Volver a Instagram") o *Pantalla de bloqueo y salir*. TikTok y los ajustes protegidos siempre van al inicio. |

## Pausas
- La **primera pausa es inmediata**: tocas 5/10/15 min y ya puedes ver Reels.
- Si pides otra durante la **espera** tras una pausa (2 h por defecto), hay que escribir la frase **"elijo distraerme"** o, según la dificultad elegida en Ajustes, un texto al azar de 5, 10, 20 o 40 palabras (Phrase.kt); al escribirlo empieza al instante.
- **Aviso 1 minuto antes** de que acabe, y otro al terminar. Cortarla antes también inicia la espera.

## Extras
- **Tiempo en las apps y resumen semanal**: con el permiso *Acceso a uso* (el de Bienestar digital), SinReels mide cuánto tiempo pasas en Instagram, YouTube y TikTok. El domingo a partir de las 19:00 te llega un resumen: tiempo en Instagram y si **mejoraste o empeoraste** frente a la semana anterior (%). En *Estadísticas*: esta semana vs. la pasada y minutos por día.
- **Estadísticas**: gráfico de los últimos 7 días, desglose por app y **racha** de días sin pedir pausa. Todo se queda en el móvil.
- **Widget** para la pantalla de inicio: estado (protegido / en pausa hasta… / fuera de horario), racha y tiempo de hoy en Instagram (o el límite diario).
- **Copia de seguridad**: *Ajustes → Exportar/Importar copia* (archivo JSON donde quieras) y copia automática de Android. Importar nunca borra pausas ni minutos usados, y los ajustes que aflojan solo se aplican durante una pausa.
- **Botón en el panel rápido** (desliza dos veces desde arriba → lápiz → arrastra "SinReels"): muestra *Protegido* / *Pausa · 4:12* / *espera* y abre la app.
- **Aviso de salud**: si usas Instagram o YouTube a menudo pero lleva 2 semanas sin bloquearse nada ahí, la app te avisa (puede que una actualización haya cambiado su pantalla).

## Sistemas anti-trampas
1. **Reloj a prueba de cambios**: la espera usa el reloj interno del sistema; cambiar fecha/hora no sirve.
2. **Horario a prueba de cambios de hora**: si mueves la hora o la zona horaria para salir del horario, bloquea como "siempre" (hasta 24 h o reiniciar con la hora automática).
3. **Reiniciar no ayuda**: el bloqueador arranca con el móvil, el tiempo apagado no cuenta, y reiniciar durante una pausa la termina y arranca la espera completa.
4. **Ajustes vigilados**: si abres la info de SinReels ("Desinstalar", "Forzar detención"), su pantalla de accesibilidad o el aviso de desinstalar, te saca. Solo se puede **durante una pausa**.
5. **Aflojar ajustes solo en pausa** (ver arriba).
6. **Navegador cubierto**, **pantalla dividida / ventanas flotantes** (se revisan todas las ventanas).
7. **Vigilante**: si el servicio se desactiva te sale una notificación fija, y cada 15 min se vuelve a comprobar.
8. **Detección de respaldo**: además de los IDs exactos, al cambiar de pantalla busca variantes (p. ej. si Instagram renombra `clips_viewer_view_pager`).

> Límites honestos (de Android, no se pueden evitar desde una app):
> - **Forzar detención** desactiva el servicio de accesibilidad. Por eso SinReels te expulsa de la pantalla de información de la app, que es donde está ese botón.
> - El **modo seguro** o un ordenador con `adb` pueden saltarse cualquier app de este tipo.
> El objetivo es poner suficiente fricción para frenar el impulso.

## Batería
- Android solo avisa a SinReels cuando estás en las apps vigiladas; con el resto (WhatsApp, juegos, pantalla apagada…) no hace nada.
- En Instagram/YouTube pregunta directamente a Android si está el reproductor de Reels/Shorts, en vez de recorrer toda la pantalla; el trabajo va en un hilo aparte y agrupa los cambios.
- No usa internet ni GPS; solo una comprobación ligera cada 15 min y, durante una pausa, dos alarmas de aviso.
- La versión **release** está optimizada con R8 (~70 KB).

## Dos versiones: "full" y "play"
| | full (tu móvil) | play (Google Play) |
|---|---|---|
| Protección de ajustes (te saca de Desinstalar / Forzar detención / Accesibilidad) | ✅ | ❌ (la política de Google Play no permite usar accesibilidad para impedir desinstalar o desactivar apps) |
| Todo lo demás | ✅ | ✅ |
| Firma | `keystore/sinreels-phone.jks` (la de tu móvil) | clave de subida `keystore/sinreels-release.jks` (Google firma la app) |

## Compilar e instalar
```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1 testFullDebugUnitTest testPlayDebugUnitTest :app:assembleFullRelease :app:bundlePlayRelease
```
- APK para tu móvil: `app\build\outputs\apk\full\release\app-full-release.apk` (copiada también como `SinReels.apk`). Con `adb`, instala con `--user 0` si el móvil tiene *Dual App*.
- Para Google Play: `app\build\outputs\bundle\playRelease\app-play-release.aab` → ver **[docs/google-play/PUBLICAR.md](docs/google-play/PUBLICAR.md)**.
- Target: Android 16 (API 36), mínimo Android 8 (API 26). Sube `versionCode` en cada entrega.

⚠️ **Firmas**: la "full" se firma con `keystore/sinreels-phone.jks` (la misma clave de la primera versión instalada en tu móvil; datos en `keystore.properties`), así cada actualización se instala **encima**. La "play" usa la clave de subida (`keystore/upload.properties`). **Guarda una copia de la carpeta `keystore/` y de `keystore.properties`**: sin ellos no podrás actualizar.

Primera configuración en la app:
1. **Activar bloqueador** → Accesibilidad → SinReels → activar. (En Android 13+, si sale "Ajuste restringido": Ajustes → Apps → SinReels → ⋮ → *Permitir ajustes restringidos*.)
2. **Permitir avisos** (fin de pausa y si te desactivan).
3. Opcional: **Ajustes** (qué bloquear, horario, pausas) y el **botón del panel rápido**.

## Pruebas
**Automáticas (JVM, 117 tests por versión: full y play)** – pausas/espera, detección, horarios, reglas de "aflojar", estadísticas, límite diario, Explorar, tiempo de uso, resumen semanal, copias de seguridad y versión "play" sin protección de ajustes:
```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1 testFullDebugUnitTest testPlayDebugUnitTest
```
**End-to-end en emulador** – instala la APK release y apps *falsas* con los paquetes de Instagram/TikTok/YouTube (`testapps/`), y comprueba bloqueo, volver a la pestaña anterior, modos, ajustes, estadísticas, panel rápido, navegador, ajustes protegidos, pausas y reinicio:
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run-e2e.ps1
```
(o `bash scripts/e2e.sh`; `APK=app/build/outputs/apk/debug/app-debug.apk` para probar la de desarrollo). El emulador necesita al menos 4 núcleos (`hw.cpu.ncore=4` en el `config.ini` del AVD).

⚠️ Ejecuta `e2e.sh` solo en un emulador: instala apps falsas que se hacen pasar por Instagram/TikTok.

**Checklist manual en tu móvil real** (las apps reales cambian sus IDs con las actualizaciones):
- [ ] Instagram: pestaña Reels → vuelves a Inicio con un aviso. Reel desde el feed o un DM → vuelves a donde estabas. Feed, historias y DMs → funcionan.
- [ ] YouTube: abrir un Short → vuelves atrás. Vídeo normal → funciona.
- [ ] TikTok → te manda al inicio.
- [ ] Chrome: `youtube.com/shorts/...`, `tiktok.com`, `instagram.com/reels` → bloqueado.
- [ ] Idiomas: cambiar el idioma de SinReels (Ajustes → Apps → SinReels → Idioma) a en/de/it/fr/pt y revisar pantallas, widget, aviso de bloqueo y frase de pausa. Las palabras de detección de Instagram/Ajustes en de/it/fr/pt están sin probar en móvil real.
- [ ] Widget y resumen semanal (domingo) en el móvil real; versión "play" instalada.
- [ ] Facebook: pestaña Reels → bloqueada. Snapchat: Spotlight → bloqueado. *(experimental)*
- [ ] Ajustes → Apps → SinReels → te saca. Accesibilidad → SinReels → te saca. Mantener pulsado el icono → Desinstalar → te saca.
- [ ] Pausa de 5 min → al instante Reels permitidos → aviso al quedar 1 min → al terminar, otra pausa pide la frase y, al escribirla, empieza al instante.
- [ ] Excepciones (actívalas durante una pausa): Reel que te mandan por DM → se ve; deslizar al siguiente → vuelves al chat. Inicio: Reel de un amigo → se ve; uno sugerido → bloqueado. *(Verificado el 2026-11-18 en un Galaxy S25 Ultra con Instagram 456 en inglés: se basan en el botón "Follow"/"Seguir", el autor `clips_author_username` y el chat/bandeja de mensajes.)*
- [ ] Ajustes: apagar Instagram sin pausa → "Primero pide una pausa". Horario L–V 9–18 → un sábado no bloquea.

**Diagnóstico en un móvil real** (Instagram no deja leer su pantalla con `uiautomator`): `adb shell settings put global sinreels_diag 1` y `adb logcat -s SinReels:I` muestra líneas `DIAG` (IDs, pestañas, botón Follow, autor), `ALLOW` y `BLOCK`. Al terminar: `adb shell settings delete global sinreels_diag`. Si el móvil tiene *Dual App* (Samsung), instala con `adb install -r --user 0` para no crear un clon.

Si algo deja de bloquearse, con el móvil conectado ejecuta `adb shell uiautomator dump` estando en esa pantalla y busca los `resource-id` (o, en Facebook/Snapchat, el `content-desc` de la pestaña) para añadirlos a `Detector.kt` (`INSTAGRAM_REEL_IDS`, `YOUTUBE_SHORTS_IDS`, `FACEBOOK_TAB_WORDS`…).
