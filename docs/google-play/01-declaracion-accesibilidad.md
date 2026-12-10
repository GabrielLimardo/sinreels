# 1. Declaración de AccessibilityService y guion del vídeo (flavor `play`)

Borrador. Play Console → Contenido de la app → **API AccessibilityService**.
Pegar los textos en **inglés** (los revisa gente de Google; el español queda como referencia).

## Qué pide Google (política actual, comprobada el 2026-12-10)
Fuente: https://support.google.com/googleplay/android-developer/answer/10964491

- Apps que **no** son herramientas para personas con discapacidad (es nuestro caso) deben: explicar por qué usan la API, decir si **recogen o comparten** datos personales/sensibles a través de ella, indicar los tipos de datos y subir **vídeo**.
- Aviso destacado **dentro de la app**, en el uso normal, que describa qué datos se leen y para qué, con **acción afirmativa** del usuario, y separado de otros avisos.
- Prohíbe acciones **autónomas** (que la app decida y ejecute por su cuenta). Se permite la automatización **determinista** con reglas fijas definidas por la persona. SinReels cae en la segunda: solo actúa cuando una regla fija (id de pantalla / URL) coincide **y** el usuario eligió bloquear esa app.

## Respuestas para el formulario

| Campo | Respuesta |
|---|---|
| ¿Es una herramienta de accesibilidad (ayuda a personas con discapacidad)? | **No** |
| Función principal que usa la API | Digital wellbeing / bloqueo de contenido elegido por el usuario |
| ¿Recoge o comparte datos personales o sensibles mediante la API? | **No.** Todo se procesa en memoria en el dispositivo; no se guarda ni se transmite; la app no tiene permiso de internet |
| Tipos de datos accedidos (si el formulario los pide) | Identificadores de vistas de pantalla, pestaña seleccionada, URL de la barra del navegador, y (solo con la opción activada) nombre de cuenta del Reel de Instagram y presencia del botón "Seguir". Ninguno se almacena ni sale del móvil |

### Descripción corta (≈ 480 caracteres, por si el campo es pequeño)
```
SinReels is a digital-wellbeing app. With the user's explicit consent it uses AccessibilityService to detect when a short-video screen (Instagram Reels, YouTube Shorts, TikTok, or a short-video URL in a browser) appears in an app the user chose to block, and then performs GLOBAL_ACTION_BACK or GLOBAL_ACTION_HOME to leave it. Rule-based and user-configured only. Nothing it reads is stored or sent: the app has no INTERNET permission.
```

### Descripción completa
```
SinReels helps people stop doomscrolling short videos. Its single core feature is blocking short-video screens (Instagram Reels, YouTube Shorts, TikTok, and short-video pages in web browsers; Facebook Reels and Snapchat Spotlight as an experimental option) in the apps the user chooses.

Why AccessibilityService is necessary: Android offers no other API to know that a specific screen inside another app (for example the Reels tab inside Instagram) is showing. UsageStats only tells which app is in the foreground, not which screen, so blocking only the short-video part while keeping the rest of the app usable (feed, stories, messages, normal videos) is impossible without it.

What the service does: it receives window-state and window-content events only from the packages listed in android:packageNames (the apps and browsers the feature supports, plus home-screen launchers, from which only the package name is used to know that the user left the app). It checks, in memory, view IDs, which tab is selected, and the browser address-bar URL (to recognise e.g. youtube.com/shorts). If the user turns on the optional Instagram exceptions, it also checks the account name of the Reel and whether a "Follow" button is shown, so that Reels sent by message or from followed accounts can be allowed. When a rule matches, it performs GLOBAL_ACTION_BACK or GLOBAL_ACTION_HOME. It never types, clicks on content, performs gestures (canPerformGestures=false), changes settings, or reads messages.

Data handling: everything is evaluated in memory on the device and discarded. Nothing read through the API is stored, logged, or transmitted. The app does not declare the INTERNET permission, has no accounts, ads, analytics, or third-party SDKs. Only the user's own settings and counters (blocks per day) are kept locally.

User control: the service is off until the user enables it in Android Settings after accepting an in-app prominent disclosure; it can be disabled at any time. The play build does not prevent uninstalling or disabling the service.
```

## Puntos a corregir respecto a `PUBLICAR.md`
- La declaración anterior decía que el servicio "solo recibe eventos de esas apps". En el flavor `play` el `packageNames` también incluye **launchers** (Samsung One UI Home, Pixel, etc.). Se usan solo para saber que saliste de la app. Está reflejado arriba; mantenerlo coherente con el aviso y la política.
- `flagIncludeNotImportantViews` y `flagRetrieveInteractiveWindows` están activos: si el revisor pregunta, es para encontrar los IDs del reproductor aunque no sean "importantes" para accesibilidad.

## Guion del vídeo (30–60 s, flavor `play`, subtítulos en inglés)
Google exige ver: apertura de la app, camino hasta el aviso, el aviso completo, consentimiento y concesión del permiso, **flujo de no consentimiento y cómo reabrir el aviso**, y la función principal usando la API. Subir a YouTube como "no listado".

1. (0:00) Pantalla de inicio → abrir SinReels. Subtítulo: "SinReels: blocks short videos".
2. (0:04) Tocar **Activar bloqueador**. Aparece el aviso "Permiso de accesibilidad".
3. (0:06) Desplazar el aviso despacio hasta el final para que se lea entero (qué lee, qué hace, qué no hace). Subtítulo: "Prominent disclosure, in-app".
4. **Rechazo:** tocar **No, gracias** → vuelve a la pantalla principal; el servicio sigue apagado. Subtítulo: "Declining: nothing is enabled".
5. **Reabrir:** tocar de nuevo **Activar bloqueador** → el aviso vuelve a salir. Subtítulo: "Disclosure can be reopened any time".
6. Tocar **Acepto, ir a Accesibilidad** → Ajustes de Android → Accesibilidad → SinReels → activar → aceptar el diálogo del sistema.
7. Volver a SinReels: muestra el estado "activo".
8. Abrir Instagram → pestaña Reels → SinReels devuelve al inicio con el aviso. Subtítulo: "Core feature: Reels screen detected, GLOBAL_ACTION_BACK".
9. (Opcional) YouTube → Short → vuelve atrás.

Antes de grabar: instalar el flavor `play` (si hay `full`, hay que desinstalarla y se pierden datos: decisión tuya), idioma del móvil en inglés para que el aviso salga en inglés, y no mostrar datos personales en pantalla.
