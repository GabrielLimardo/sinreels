# SinReels: contexto completo para continuar (actualizado 2026-12-10)

Esta nota es para otro Claude que empieza sin memoria de lo hecho antes. Leela entera antes de tocar nada.
Contiene qué es la app, cómo funciona por dentro, las decisiones del usuario, el estado actual, cómo compilar, probar, instalar y publicar, y las reglas de trabajo.
El usuario escribe en español rioplatense; respondele en español.

---

## 0. Reglas del usuario (obligatorias, leer primero)
1. **NO hacer pruebas manuales** hasta que el usuario lo pida expresamente.
   - Prueba manual = taps/swipes por adb en el móvil o el emulador, capturas, recorrer pantallas, abrir la app "para ver si funciona", usar el navegador para probarla.
   - **Sí se puede sin pedir permiso:** compilar, pasar los tests automáticos y dejar la APK lista.
2. **Instalar en el móvil** solo si lo pide en ese momento.
3. **Al terminar un cambio:** decir qué está compilado y probado con tests, qué falta probar a mano, y esperar.
4. En Instagram: **nunca dar doble toque** (es un "me gusta"). No escribir ni enviar nada en sus apps. No introducir PINs ni contraseñas.
5. **Commits, releases y tags:**
   - Autor y committer `NimboLabs <nimbolabs.apps@gmail.com>`. Antes del primer commit en un repo: `git config user.name NimboLabs` y `git config user.email nimbolabs.apps@gmail.com`.
   - **Nunca** Claude como autor ni coautor: nada de `Co-Authored-By: Claude`, "Generated with Claude Code" ni enlaces de sesión.
   - Antes de cada push: `git log --format='%an <%ae>%n%b'`.
6. **Emails:**
   - **Nunca** usar el email del trabajo en este ordenador.
   - El email personal del usuario es privado: no ponerlo en ningún sitio.
   - El contacto público es **nimbolabs.apps@gmail.com** (con "s").
7. **Firmas:** no cambiar las claves ni mostrar sus contraseñas, y no subir keystores a ningún sitio.
8. **Chats largos:** avisar en una línea cuando convenga un chat nuevo y ofrecer una nota de traspaso. Si lo ignora, no repetirlo.
9. **Para pasarle archivos al usuario:** dejarlos en una carpeta y abrirla en el Explorador, o usar SendUserFile. A veces sigue la sesión desde el móvil.

## 1. Qué es SinReels
App Android que **te saca de los vídeos cortos**: Reels de Instagram, Shorts de YouTube, TikTok, vídeos cortos en el navegador, Reels de Facebook y Spotlight de Snapchat (estos dos últimos, experimentales).
- Es un **AccessibilityService** que mira qué hay en pantalla. Cuando detecta un vídeo corto, vuelve atrás o te lleva al inicio.
- **Privacidad:** no tiene permiso de internet, no guarda ni envía lo que ve. Todo se queda en el móvil.
- La usa el propio usuario en su Samsung S25 Ultra y la quiere publicar en Google Play.
- Kotlin, sin librerías de UI (las pantallas se construyen por código), sin dependencias raras.
- applicationId `com.sinreels.app`, minSdk 26, compileSdk y targetSdk 36.
- Permisos: `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `PACKAGE_USAGE_STATS` y el servicio de accesibilidad.

## 2. Estado actual
- **Versión 2.4, versionCode 7.** 117 tests por flavor, todos en verde.
- **Instalada en el S25** (flavor "full" 2.4) el 2026-12-08. Servicio de accesibilidad conectado.
- **Publicada en GitHub:** release v2.4 (latest) en `GabrielLimardo/sinreels`, con `SinReels.apk`.
  - Descarga fija: https://github.com/GabrielLimardo/sinreels/releases/latest/download/SinReels.apk
- **6 idiomas** desde la v2.4: español (por defecto), inglés, alemán, italiano, francés y portugués.
- **Google Play: sin publicar.** La cuenta está en verificación (apartado 12).
- **Código:** `C:\Users\CaronteCOin\Documents\SinReels`. **No es un repo git**: no hay historial, así que antes de cambios grandes conviene copiar `app/src` a `%TEMP%`.
  - Copia de antes de la traducción: `%TEMP%\sinreels-src-backup-1254`.
- **Historial de versiones:**
  - 2.1: excepciones de Instagram.
  - 2.2: límite diario, Explorar, tiempo de uso, resumen semanal, widget, copia de seguridad, flavors.
  - 2.3: dificultad de la frase, detección de "desconectado".
  - 2.4: traducción.

## 3. Funciones (lo que ve el usuario) y valores por defecto
### Bloqueo
- **Interruptor por categoría:** Instagram, YouTube, TikTok, navegador, Facebook, Snapchat. Por defecto, todas activadas.
- **Instagram:**
  - Bloquea el reproductor de Reels (la pestaña Reels y los Reels abiertos desde el feed o un perfil).
  - Las Historias NO: en Instagram, "reel_viewer" son las Historias.
- **"Bloquear también Explorar"** (por defecto, desactivado):
  - En la pestaña lupa no te echa: pulsa el campo de búsqueda, para que puedas buscar cuentas pero no ver la rejilla de vídeos.
  - Si vienes del buscador y vuelve la rejilla (al dar atrás), vuelve atrás, al inicio. Así no te quedas atrapado.
- **Excepciones de Instagram** (por defecto, desactivadas):
  - `igAllowDirect`: ver **solo** el Reel que te mandaron por DM. Si deslizas a otro Reel (cambia el autor), se bloquea y vuelves al chat.
  - `igAllowFollowedHome`: ver Reels del inicio de cuentas que sigues. Los sugeridos, con botón Follow/Seguir junto al autor, se bloquean.
- **YouTube:** bloquea el reproductor de Shorts, no la estantería de Shorts del inicio. También funciona con ReVanced y RVX.
- **TikTok:** la app entera, en todas sus variantes.
- **Navegador:** mira la barra de direcciones y bloquea tiktok.com, instagram.com/reel(s), youtube.com/shorts, youtu.be/shorts, facebook.com/reel(s) y snapchat.com/spotlight (también si la URL está codificada).
- **Facebook y Snapchat:** por la pestaña seleccionada ("reels" / "spotlight"). Son experimentales y no se verificaron en un móvil real.
- **Modo de bloqueo** (Ajustes → "Cuando se bloquea algo"):
  - `BACK_NOTICE`, **por defecto:** atrás + aviso pequeño (Toast).
  - `BACK_CARD`: atrás + tarjeta pequeña con un botón para seguir.
  - `FULL_SCREEN`: pantalla de bloqueo completa; su botón lleva al inicio.
  - TikTok y la protección de ajustes van **siempre al inicio**.
- **Horario:** por defecto "Siempre"; si no, solo en franjas (días + hora de inicio y fin; pueden cruzar la medianoche, por ejemplo de 22:00 a 07:00).
  - Anti-trampas: si la hora o la zona del móvil se mueven más de 5 min respecto al reloj interno, bloquea como "siempre" (`Rules.clockTampered`, `BlockSettings`).
- **Límite diario:** opciones 0/5/10/15/20/30/45/60 min al día, sumando todas las apps.
  - Por defecto 0 = sin límite = bloqueo total (solo con pausas).
  - Mientras queda tiempo, deja ver y descuenta cada 5 s (a lo sumo 6 s por comprobación).
  - Avisa "te quedan X min". Al acabarse, se bloquea hasta mañana.
  - Si se detecta un cambio de hora, no queda tiempo.

### Pausas
- **Botones de pausa:** dependen de la "pausa más larga" (por defecto 15 → botones 5/10/15).
  - Opciones: 5 → 2/3/5, 10 → 3/5/10, 15 → 5/10/15, 20 → 5/10/20, 30 → 10/20/30.
- **La primera pausa es inmediata y sin frase.** No hay cuenta atrás.
- **Espera entre pausas** (cooldown): empieza al terminar o cortar la pausa. Por defecto 120 min; opciones 30/60/120/180/240/360/480/720/1440.
- **Pedir otra pausa durante la espera** exige **escribir un texto**, y la pausa empieza al instante.
  - Dificultad (`phraseWords`): 0 = frase fija ("elijo distraerme" en español; cada idioma tiene la suya), o 5/10/20/40 palabras al azar.
  - Las palabras son comunes, solo a-z, sin dos iguales seguidas. Copiar y pegar está desactivado.
  - La comparación tolera mayúsculas, espacios y puntuación.
- **Avisos:** "te queda 1 minuto" y "pausa terminada" (alarmas con una ventana de 15 s, sin permiso de alarmas exactas).
- **Anti-trampas** (`PauseManager`):
  - Se mide con `SystemClock.elapsedRealtime()` y se guarda el tiempo restante junto al número de arranque.
  - Con el móvil apagado no cuenta el tiempo de espera. Cambiar la hora no salta nada.
  - Reiniciar durante una pausa la termina y empieza la espera completa.
  - La copia de seguridad no incluye el estado de pausa.

### Regla de oro de Ajustes
**Hacer el bloqueo más estricto se aplica al momento; aflojarlo solo se puede durante una pausa.** Si no, cambiar un ajuste sería una pausa infinita.
- `Rules.isRelaxing(old, new)` cuenta como aflojar:
  - quitar categorías, bajar la espera o subir la pausa máxima;
  - activar excepciones de Instagram o desactivar Explorar;
  - poner o subir el límite diario (pasar de 0 a un límite afloja);
  - bajar la dificultad de la frase;
  - un horario que deje algún minuto de la semana sin bloquear.
- Si afloja y no estás en pausa, se explica y no se cambia nada. Con el modo de bloqueo no hay restricción.

### Protección (solo en el flavor "full", `BuildConfig.ANTI_TAMPER`)
En las pantallas de Ajustes, el instalador de paquetes, Samsung Accessibility, etc., si la pantalla menciona "sinreels" junto a una palabra peligrosa (desinstalar, forzar detención, desactivar…, en 6 idiomas), te saca al inicio. Salvo durante una pausa.
- El flavor "play" no la tiene: la política de Google Play prohíbe usar la accesibilidad para impedir desinstalar o desactivar una app.

### Estadísticas y extras
- **Pantalla de estadísticas:**
  - Tiempo esta semana en Instagram, YouTube y TikTok frente a la anterior. Necesita "Acceso a uso"; si no está concedido, hay un botón para darlo.
  - Barras de minutos en Instagram de los últimos 7 días.
  - Distracciones evitadas en 7 días, con desglose por app.
  - Racha de días sin pedir pausa.
- **Resumen semanal** en una notificación: domingo desde las 19:00, o el lunes si el móvil estaba apagado.
  - Título "Tu semana en Instagram: X". El cuerpo compara con la semana anterior (umbral ±3 %) y añade YouTube y TikTok si se usaron.
  - **No** menciona "distracciones evitadas": el usuario no las quiere ahí.
  - No compara con semanas incompletas (`UsageTime.weekComplete`), porque Android guarda solo unos 7 días de detalle. Por eso cada 15 min se anota el total del día.
- **Widget:** estado (protegido / en pausa hasta HH:MM / fuera de horario / desactivado), racha, y tiempo en Instagram hoy (o el límite diario si lo usas).
- **Botón en Ajustes rápidos** (QuickTile): estado y abrir la app.
- **Vigilante** (`WatchdogJob`, cada 15 min):
  - Comprueba que el servicio funciona y avisa con insistencia si está desactivado o desconectado.
  - Actualiza el widget, anota el tiempo de uso y lanza el resumen semanal.
- **Aviso de "salud"** en la pantalla principal: si hace 2 semanas que no se bloquea nada en una app que usas a menudo, puede que una actualización de esa app haya roto la detección.
- **"Activado pero desconectado":** pasa en Samsung tras `adb install -r` o algunas actualizaciones. La app lo detecta (`BlockerService.running`) y muestra "Reconectar bloqueador" con instrucciones.
- **Copia de seguridad:** Ajustes → Exportar o Importar (JSON vía SAF, por ejemplo a Drive).
  - Si la copia afloja el bloqueo y no estás en pausa, solo importa las estadísticas.
  - También usa la copia automática de Android (`data_extraction_rules.xml`, `backup_rules.xml`).
- **Aviso destacado de accesibilidad** antes de pedir el permiso: qué lee, qué hace, qué no hace y consentimiento explícito. Lo exige Google Play.
- **Idioma:** sigue el del móvil (si no está soportado, español). En Android 13+ también se elige por app (`locales_config.xml`).

## 4. Cómo funciona por dentro
### Flujo del servicio (`BlockerService.kt`, unas 390 líneas)
1. `accessibility_config.xml` limita los eventos a una lista de `packageNames` (ahorra batería) y usa `notificationTimeout=400`.
   - **Si se añade una app nueva al Detector, hay que añadir su paquete ahí**, en `src/main/res/xml` y en `src/play/res/xml`.
2. `onAccessibilityEvent` descarta los paquetes no vigilados. El trabajo va en un `HandlerThread` ("sinreels-scan") para no congelar nada.
3. **Casos rápidos:**
   - Un launcher en pantalla = saliste de Instagram (`IgReelGate.onLeft`).
   - TikTok se bloquea sin leer la pantalla.
4. **Al cambiar de pantalla** se re-escanea poco después con los IDs de respaldo ("deep"). Los eventos de contenido seguidos se agrupan.
5. `scan()` revisa todas las ventanas (cubre pantalla dividida y ventanas flotantes) y llama a `Detector.check(pkg, root, deep, igExplore)`.
6. **Antes de bloquear** se miran:
   - la categoría activada y el horario;
   - el estado de pausa;
   - las excepciones de Instagram (`igAllowed`);
   - el límite diario (`budgetAllows`: si queda tiempo, deja ver y cuenta);
   - Explorar (`goToSearch`).
7. **`block()`:**
   - Según el modo, `performGlobalAction(BACK)` hasta 3 veces (`backUntilClear`, sin repetir mientras vuelve), tarjeta, pantalla completa o `goHome()`.
   - Anota la estadística.
8. **`onUnbind`:** solo avisa de la desconexión si a los 5 s no hay ningún servicio vivo. Android a veces reconecta antes de avisar de la desconexión vieja.

### Detección (`Detector.kt`, lógica pura y testeable con `ScreenNode`)
- **Instagram** (`com.instagram.android`):
  - IDs del reproductor de Reels: `clips_viewer_view_pager`, `clips_viewer_container`, `clips_video_container`, `clips_ufi_component`, `clips_media_component`.
  - Respaldo "deep": `clips_viewer`, `clips_video`, `clips_ufi`, `clips_media`.
- **Instagram, pestañas:**
  - `feed_tab` (inicio), `direct_tab` (mensajes), `search_tab` (lupa), `clips_tab` (Reels). La pestaña seleccionada se reconoce por su descripción y palabras en 6 idiomas.
  - **Ojo:** `clips_tab` queda "seleccionada" aunque esté oculta.
- **Instagram, chat DM:** `row_thread_composer_edittext`, `thread_composer_edittext`, `direct_thread`, `thread_title`.
- **Instagram, feed:**
  - `row_feed_profile_header`, `row_feed_photo_profile_name`.
  - En el feed "Siguiendo" se oculta la barra de abajo y se reconoce por estos IDs.
- **Instagram, autor del Reel:** `clips_author_username`. Hay un botón Follow (`inline_follow_button` o texto "Follow/Seguir/Folgen/Segui/Suivre…") cuando no sigues la cuenta.
- **Instagram, buscador:** `row_search_user_username`, `row_search_keyword_title`, `row_search_hashtag`, o el campo de texto con foco. "En Explorar" = `search_tab` seleccionada y no estás escribiendo.
- **YouTube** (`com.google.android.youtube`, `app.revanced.android.youtube`, `app.rvx.android.youtube`):
  - IDs: `reel_recycler`, `reel_player_page_container`, `reel_watch_player`, `reel_player_overlay`, `shorts_player`.
  - Respaldo: `reel_player`, `reel_watch`, `shorts_player`, `shorts_video`.
  - `reel_shelf` (la estantería del inicio) NO se bloquea.
- **TikTok:** `com.zhiliaoapp.musically`, `com.ss.android.ugc.trill`, `com.zhiliaoapp.musically.go`, `com.ss.android.ugc.aweme`, `com.ss.android.ugc.tiktok.lite`.
- **Navegadores:** Chrome (y beta/dev), Samsung Internet, Firefox, Edge, Brave, Opera, Opera Mini, DuckDuckGo, Vivaldi, Mi Browser, Kiwi y Chromium.
  - La URL se lee de `url_bar`, `url_field`, `location_bar`, `mozac_browser_toolbar_url_view`, `search_box` u `omnibox`.
- **Facebook:** `com.facebook.katana`, `com.facebook.lite`. **Snapchat:** `com.snapchat.android`.
- **Protección:** paquetes de Ajustes, instaladores, `com.samsung.accessibility`, `com.samsung.android.lool`, MIUI, ColorOS y Oplus.
- **Excepciones** (`IgReelGate.kt`): un único objeto por proceso, porque Android a veces reinicia el servicio.
  - Recuerda de dónde abriste el Reel (HOME / DIRECT / OTHER) y el autor.
  - Tiene 1,5 s de gracia y lo olvida al salir de Instagram.

### Datos guardados
Todo está en SharedPreferences del **almacenamiento de arranque directo** (`createDeviceProtectedStorageContext`), así funciona antes de desbloquear el móvil.
- **`sinreels_settings`** (ajustes):
  - `mode`, `categories`, `schedule` (formato `"1;"` = siempre, o `"0;dias,inicio,fin|…"` con días en bits lunes=0, minutos desde las 00:00), `max_pause`, `cooldown_min`.
  - `ig_allow_direct`, `ig_allow_followed_home`, `ig_block_explore`, `daily_limit_min`, `phrase_words`.
  - Anti-trampas de hora: `clock_offset`, `clock_zone`, `clock_boot`, `clock_base_elapsed`.
- **`sinreels_state`:** estado de pausa y espera (`PauseManager`).
- **`sinreels_budget`:** `u:<fecha>` = ms de vídeos cortos usados ese día.
- **`sinreels_stats`** (se guardan 60 días):
  - `b:<fecha>:<CATEGORÍA>` = bloqueos; `s:<fecha>:<CATEGORÍA>` = app usada ese día; `p:<fecha>` = hubo pausa.
  - `t:<fecha>:<CATEGORÍA>` = ms de uso; `w:<lunes>` = resumen semanal enviado.
- **Diagnóstico:** `Settings.Global` `sinreels_diag` = 1 activa el log detallado de lo que ve en Instagram.

### Mapa de archivos
Todos en `app/src/main/java/com/sinreels/app/`.

| Archivo | Qué hace |
|---|---|
| `BlockerService.kt` | Servicio de accesibilidad: el núcleo (ver el flujo). |
| `Detector.kt` | Detección pura por IDs, textos y URLs; `Hit` con el mensaje (`messageRes`) y la categoría. |
| `IgReelGate.kt` | Excepciones de Instagram (DM / cuentas seguidas). |
| `PauseManager.kt` | Estados BLOCKING / PAUSED / COOLDOWN y anti-trampas; `format()` del tiempo. |
| `PauseAlarms.kt` | Alarmas de "queda 1 min" y "fin de pausa". |
| `Rules.kt` | Lógica pura: `Category`, `TimeRange`, `Schedule`, `Config` (valores por defecto, opciones, `fromMap`, `cooldownLabel`), `Budget`, `Rules` (`isRelaxing`, `limitRelaxes`, `scheduleRelaxes`, `clockTampered`). |
| `BlockSettings.kt` | Leer y guardar la config, `Mode`, `activeNow`, anti-trampas de hora. |
| `DailyBudget.kt` | Minutos usados hoy. |
| `Phrase.kt` | Frase y palabras por idioma (`LANGS`, `fixed`, `wordsFor`, `target`, `matches`). |
| `Stats.kt` | Estadísticas, racha y "salud". |
| `UsageTime.kt` | Tiempo de uso (UsageStatsManager); `UsageMath`: foregroundMs, changePercent, trend, label, comparison. |
| `WeeklySummary.kt` | Cuándo toca y el texto del resumen (`otherLines` es pura). |
| `Notifier.kt` | Canales y notificaciones (protección, pausa, resumen semanal). |
| `WatchdogJob.kt` | Vigilante cada 15 min (JobScheduler). |
| `SystemReceiver.kt` | Apagado y encendido: guarda y reprograma. |
| `MainActivity.kt` | Pantalla principal (`res/layout/activity_main.xml`): estado, permisos, botones de pausa, diálogo de la frase, avisos de accesibilidad y reconexión, aviso de salud. |
| `SettingsActivity.kt` | Ajustes, construidos por código. |
| `StatsActivity.kt` | Estadísticas, con barras dibujadas a mano. |
| `BlockActivity.kt` | Pantalla de bloqueo completa y `BlockCardActivity` (tarjeta). |
| `StatusWidget.kt` | Widget (`widget_status.xml`, `widget_status_info.xml`). |
| `QuickTile.kt` | Botón de Ajustes rápidos. |
| `Backup.kt` | Copia de seguridad en JSON. |
| `SystemBars.kt` | Márgenes de borde a borde en API 35+. |
| `UsageAccess.kt` | Abre la pantalla del permiso "Acceso a uso". |

- **Recursos:**
  - Textos en `res/values/strings.xml` (español, 174 strings y 2 plurals: `streak_no_pause`, `stats_streak`) y `res/values-en|de|it|fr|pt/strings.xml`.
  - **No hay textos fijos en el código:** todo va con `getString` o `getQuantityString`. Si añadís un texto, ponelo en los 6 archivos (escapar `'` como `\'` y `%` como `%%` en los strings con formato).
- **Flavors** (`app/build.gradle.kts`):
  - `full`: `ANTI_TAMPER=true`, firma "phone".
  - `play`: `ANTI_TAMPER=false`, firma "upload", con su propio `src/play/res/xml/accessibility_config.xml` que no vigila Ajustes.
- **Tests** (`app/src/test/java/com/sinreels/app/`): DetectorTest, IgExceptionsTest, NewFeaturesTest, PauseManagerTest, PhraseTest y RulesTest. Prueban solo la lógica pura en la JVM.
- **e2e en el emulador:** `scripts/run-e2e.ps1` (y `e2e.sh`), con apps de prueba en `testapps/` que imitan las pantallas. Escribe `e2e.log`. El último resultado conocido fue 57 de 58; el único fallo es un ANR de SystemUI conocido.
- **Google Play:** `docs/google-play/PUBLICAR.md` (guía paso a paso), `icon-512.png`, `feature-graphic.png`, `screenshots/` (5 capturas reales). `docs/privacy-policy.html`.
- **Otras notas en la carpeta:** `traspaso-sinreels.md` (v2.2, marcado como histórico) y `traspaso-traduccion.md` (v2.4). Esta nota las resume y sustituye.
- **2026-12-10:** README y los dos traspasos se alinearon con la v2.4 (117 tests por flavor, 6 idiomas). Copia de seguridad sin keystores en `_respaldo-2026-12-09/`. Strings: 174 en español y 173 en cada idioma (falta solo `app_name`, a propósito).

## 5. El móvil del usuario
- **Samsung S25 Ultra**, serial `R5CY13LSNTE`. Instagram en **inglés**.
- Tiene **Dual App** (usuario 95): instalar SIEMPRE con `--user 0`.
- Tiene "Acceso a uso" concedido a SinReels.
- **Su configuración:**
  - Bloquea **Instagram, Facebook y Snapchat**. YouTube, TikTok y el navegador los apagó él.
  - "Bloquear también Explorar" **activado**.
- Quiere el **mínimo consumo de batería**.
- El servicio de accesibilidad "Vincular con Windows" de Microsoft también está activo. Klarna pide cerrar las apps de accesibilidad: no se puede evitar desde SinReels.
- Se desconecta de adb a menudo: pedirle que lo reconecte o desbloquee.

## 6. Decisiones y descartes (no repetir)
- **Pausa:** la primera es inmediata y sin frase. La cuenta atrás de 60 s se quitó el 2026-11-16.
- **Rechazado:** bloquear X/Twitter y Pinterest (las fotos y el texto no le molestan).
- **Explorar:**
  - Bloquearlo nada más entrar hacía imposible buscar; por eso se pulsa el buscador.
  - Para volver del buscador: un temporizador de 4 s y las banderas tipo `searchJumped` fallaron (bucles). Funciona `cameFromSearch`.
- **Resumen semanal:** tiempo en Instagram y comparación, no "distracciones evitadas".
- **Traducción:**
  - Si el idioma no está soportado, la app y la frase salen en español.
  - "min" y "h" no se traducen. Los nombres de app (Instagram, YouTube…) tampoco.
  - Tono de "tú" (du/tu); portugués de Brasil ("você").

## 7. Hallazgos técnicos importantes
- **Samsung + `adb install -r`:** el servicio queda "activado pero desconectado" y no bloquea nada.
  - Después de instalar, comprobar: `adb shell dumpsys accessibility | grep label=SinReels`.
  - Si no sale: apagar y encender el servicio con `settings put secure enabled_accessibility_services`, conservando el de Microsoft. También se arregla reiniciando el móvil.
- Cada `uiautomator dump` reinicia los servicios de accesibilidad.
- Ver lo que detecta SinReels en Instagram:
  - Activar: `adb shell settings put global sinreels_diag 1` y `adb logcat -s SinReels:I`.
  - Al terminar: `adb shell settings delete global sinreels_diag`.
- Si Instagram, YouTube u otra app se actualiza y cambian los IDs, se arregla en `Detector.kt` con el diagnóstico o un dump. Hay IDs de respaldo para cambios menores.
- Las palabras de Instagram y Ajustes en alemán, italiano, francés y portugués se pusieron **sin probar** en un móvil con esos idiomas.

## 8. Entorno de trabajo
- **Sistema:** Windows 11. Shells: PowerShell y Git Bash (con el Bash de Claude). Python 3.12 instalado. `gh` autenticado con la cuenta GabrielLimardo.
- **Compilar SIEMPRE en la Terminal del usuario** con la herramienta `run_in_terminal` (pestaña nueva, cwd `C:\Users\CaronteCOin\Documents\SinReels`). Desde el Bash de Claude el sandbox rompe el loopback de Gradle.
  - Comando: `powershell -ExecutionPolicy Bypass -File .\build.ps1 testFullDebugUnitTest testPlayDebugUnitTest :app:assembleFullRelease :app:bundlePlayRelease`
  - `build.ps1` ejecuta gradlew, escribe `build.log` y añade `BUILD_EXIT=<código>` al final. No redirigir su salida. Esperar a que aparezca `BUILD_EXIT=` en `build.log` (unos 2–3 min).
  - Resultados de los tests: `app/build/test-results/test{Full,Play}DebugUnitTest/*.xml`.
- **Salidas:**
  - `app/build/outputs/apk/full/release/app-full-release.apk`: **copiarla a `SinReels.apk`** en la raíz.
  - `app/build/outputs/bundle/playRelease/app-play-release.aab`.
- **Versión:** en cada entrega, subir `versionCode` y `versionName` en `app/build.gradle.kts`.
- **adb:**
  - Está en `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`; **no está en el PATH**. En Git Bash: `"$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"` con `MSYS_NO_PATHCONV=1`.
  - Instalar: `adb -s R5CY13LSNTE install -r --user 0 SinReels.apk`, y después comprobar el servicio (apartado 7).
  - Comprobar la versión instalada: `adb shell dumpsys package com.sinreels.app | grep version`.
  - aapt: `%LOCALAPPDATA%\Android\Sdk\build-tools\<versión>\aapt.exe dump badging SinReels.apk` muestra la versión y los idiomas.
- **Emulador:** `emulator.exe -avd sinreels -no-snapshot-load -gpu host` (API 35, 4 núcleos, sin swiftshader). e2e con `scripts\run-e2e.ps1` (usa `ANDROID_SERIAL=emulator-5554`).
- **Firmas:**
  - "full": `keystore/sinreels-phone.jks` + `keystore.properties`. Es la misma firma con la que está instalada en su móvil; sin ella no se instala encima.
  - "play": clave de subida `keystore/sinreels-release.jks` + `keystore/upload.properties`.
- **Editar archivos:**
  - Usar Edit/Write.
  - Para cambios masivos, scripts de Python escritos con Write y ejecutados con `python`. En Bash, los heredocs convierten `\n` en saltos de línea reales y rompen el código.
  - Python lee la entrada estándar en cp1252: leer y escribir los archivos con `encoding='utf-8'` y no hacer `print` de emojis.
  - **Nunca reemplazar una cadena vacía:** una vez multiplicó `UsageTime.kt` hasta 7 MB. Si un archivo pesa de más, es eso.

## 9. Cómo publicar una versión nueva (lo que se hizo con la v2.4)
1. Subir `versionCode` y `versionName`, compilar, comprobar `BUILD_EXIT=0` y los tests, y copiar la APK a `SinReels.apk`.
2. Crear la release (pedir permiso al usuario antes, porque es público):
   `gh release create vX.Y SinReels.apk --repo GabrielLimardo/sinreels --title "SinReels vX.Y — …" --notes-file notas.md --latest`
3. Comprobar que el enlace fijo de descarga baja la APK nueva (`curl -sL … | cmp`).
4. Actualizar la web y el README del repo público (por ejemplo, el texto "v2.4" de los dos botones de `index.html`). Ver el apartado 10.
5. Actualizar esta nota.

## 10. Web y repo público
- Repo **`GabrielLimardo/sinreels`**, público y **sin código**: `index.html` (la web), `README.md`, `privacy-policy.html` (español / English) y capturas.
- **Web:** https://gabriellimardo.github.io/sinreels/
- **Política:** https://gabriellimardo.github.io/sinreels/privacy-policy.html
- La web es una página completa: portada con un teléfono y el botón "Descargar APK v2.4", el problema, cómo funciona, comparativa de lo que se bloquea y lo que sigue funcionando, 9 funciones, la línea de tiempo de las pausas, una demo de la dificultad, galería, instalación, preguntas frecuentes (incluida la de idiomas), privacidad y pie "© 2026 NimboLabs".
- **Para cambiarla:**
  - Clonar de nuevo (`gh repo clone GabrielLimardo/sinreels`) a una carpeta temporal y configurar NimboLabs.
  - Editar, hacer commit y push.
  - Pages se publica solo; comprobarlo con `gh api repos/GabrielLimardo/sinreels/pages/builds/latest`.
- El historial se reescribió el 2026-12-08: autor NimboLabs, sin Claude.

## 11. Configuración de Claude ya hecha en este ordenador (no rehacer)
- **`~/.claude/settings.json`:** `"attribution": {"commit": "", "pr": "", "sessionUrl": false}`.
- **`~/.claude/CLAUDE.md`:** las reglas del apartado 0 (pruebas manuales, chats nuevos, commits con NimboLabs).
- **`~/.gitconfig` global:** NimboLabs / nimbolabs.apps@gmail.com.
- **Email del trabajo:** se borró del historial de 6 repos el 2026-12-08.
  - Quedan copias de antes en `C:\Users\CaronteCOin\git-backups-2026-12-08\*.bundle` que todavía lo contienen. El usuario debería borrarlas; no hacerlo sin su permiso.
- **Memoria persistente de Claude:** `C:\Users\CaronteCOin\.claude\projects\C--Users-CaronteCOin-Documents\memory\` (`sinreels-app.md` y el índice `MEMORY.md`).

## 12. Pendiente
1. **Pruebas manuales de la v2.4** (solo cuando el usuario lo pida):
   - Con el móvil en español, que todo siga igual: pantallas, bloqueo de Reels, Explorar, la pausa con frase y la tarjeta o pantalla de bloqueo.
   - Cambiar el idioma de la app (Ajustes → Apps → SinReels → Idioma) a en/de/it/fr/pt y revisar la pantalla principal, Ajustes, Estadísticas, el widget, el aviso de bloqueo y que los textos largos (alemán, francés) quepan.
   - Detección con Instagram y Ajustes del sistema en otros idiomas.
   - El diálogo de la frase de pausa en otro idioma.
2. **Google Play** (pasos del usuario; guía en `docs/google-play/PUBLICAR.md`):
   - Cuenta personal (25 USD) en verificación.
   - Falta el vídeo que demuestra el uso de accesibilidad (lo pide el formulario de Play).
   - Falta la prueba cerrada con **12 testers durante 14 días**. Después, pedir producción.
   - Subir el AAB "play", con el `versionCode` más alto que el último subido.
   - Las traducciones de la ficha de Play son opcionales: la app ya está en 6 idiomas.
3. **Sin verificar en un móvil real:**
   - El resumen semanal real del domingo.
   - El widget en el S25 (solo probado en el emulador).
   - El flavor "play" instalado.
   - Facebook y Snapchat.
