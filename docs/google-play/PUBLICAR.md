# Publicar SinReels en Google Play

Todo lo técnico ya está hecho en el proyecto. Lo que queda son pasos en la web de Google Play
Console que **tienes que hacer tú** (cuenta, pagos, identidad, aceptar condiciones).

## 0. Archivos listos

| Qué | Dónde |
|---|---|
| App para subir (AAB firmado con la clave de subida) | `app/build/outputs/bundle/playRelease/app-play-release.aab` |
| Política de privacidad (ya publicada) | https://gabriellimardo.github.io/sinreels/privacy-policy.html |
| Icono 512×512 | `docs/google-play/icon-512.png` |
| Gráfico destacado 1024×500 | `docs/google-play/feature-graphic.png` |
| Capturas de pantalla (5, reales del S25, 720×1440 = 2:1, válidas para Play) | `docs/google-play/screenshots/` |

Para regenerar el AAB: `powershell -ExecutionPolicy Bypass -File .\build.ps1 :app:bundlePlayRelease`
(sube antes `versionCode` en `app/build.gradle.kts`: Play no acepta dos subidas con el mismo número).

> **Versión "play" vs. "full".** La de Google Play **no** incluye la protección que te saca de
> "Desinstalar / Forzar detención / desactivar accesibilidad": la política de Google prohíbe usar
> accesibilidad para impedir que alguien desinstale o desactive una app (solo se permite en apps
> de control parental). Todo lo demás es igual. Tu móvil puede seguir con la "full".
> Si un día instalas la de Play en tu móvil, primero desinstala la "full" (otra firma).

> ⚠️ **Guarda `keystore/` y `keystore.properties`** (por ejemplo en un pendrive y en Drive).
> `keystore/sinreels-release.jks` + `keystore/upload.properties` es tu **clave de subida**: sin ella
> no podrás subir actualizaciones (se puede pedir a Google que la cambie, pero tarda días).

## 1. Cuenta de desarrollador
1. Entra en https://play.google.com/console y crea una cuenta **personal** (pago único de 25 USD).
2. Verifica tu identidad (DNI/pasaporte) y tu teléfono. Puede tardar unos días.
3. **Importante (cuentas personales nuevas):** antes de publicar en producción, Google exige una
   **prueba cerrada con al menos 12 testers durante 14 días seguidos**. Ve juntando 12 personas
   con Android (amigos, familia) y sus emails de Gmail.

## 2. Política de privacidad (HECHO)
Ya está publicada en https://gabriellimardo.github.io/sinreels/privacy-policy.html (repo público GitHub `GabrielLimardo/sinreels`, con web en https://gabriellimardo.github.io/sinreels/). Si la cambias, sube el nuevo `privacy-policy.html` a ese repo.

<!-- Cómo se hizo: -->
Necesita una URL pública. Lo más fácil:
- **Google Sites** (gratis): crea un sitio, pega el texto de `docs/privacy-policy.html`, publícalo.
- o **GitHub Pages**: sube `privacy-policy.html` a un repositorio público y activa Pages.

El email de contacto ya está puesto: nimbolabs.apps@gmail.com (úsalo también como email de contacto de la ficha).

## 3. Crear la app en Play Console
- Nombre: **SinReels: frena el scroll**
- Idioma predeterminado: Español (España)
- App o juego: **App** · Gratis
- Acepta las declaraciones.
- Si te dice que el nombre de paquete `com.sinreels.app` ya está ocupado, avísame y lo cambio.

## 4. Ficha de Play Store
**Título (≤30):** `SinReels: frena el scroll`

**Descripción breve (≤80):**
`Bloquea Reels, Shorts y TikTok con pausas, límite diario y resumen semanal.`

**Descripción completa:**
```
¿Entras a Instagram a contestar un mensaje y acabas media hora viendo Reels? SinReels te saca de los vídeos cortos sin quitarte el resto de la app.

QUÉ BLOQUEA (tú eliges)
• Reels de Instagram: el feed, las historias y los mensajes siguen funcionando.
• Shorts de YouTube: los vídeos normales, sí.
• TikTok.
• Vídeos cortos en el navegador (Chrome, Samsung Internet, Firefox, Edge, Brave…).
• Reels de Facebook y Spotlight de Snapchat (experimental).

TÚ DECIDES CÓMO
• Bloqueo total o límite diario: por ejemplo, 10 minutos de vídeos cortos al día.
• Pausas de 5, 10 o 15 minutos. La primera es inmediata; si pides otra enseguida, tendrás que escribir una frase o, si lo prefieres, un texto al azar de hasta 40 palabras.
• Horario: solo en clase, en el trabajo o por la noche.
• Excepciones de Instagram: ver el Reel que te mandan por mensaje (para poder responder) o los Reels de cuentas que sigues.
• Bloquear también Explorar de Instagram (buscar cuentas sigue funcionando).
• Al bloquear: volver atrás con un aviso pequeño, una tarjeta, o pantalla completa.

TU TIEMPO, CLARO
• Resumen semanal: cuánto tiempo pasaste en Instagram y si mejoraste frente a la semana anterior.
• Estadísticas y racha de días sin pausas.
• Widget para la pantalla de inicio y botón en los ajustes rápidos.

SIN TRAMPAS
• Hacer el bloqueo más estricto es inmediato; aflojarlo solo se puede durante una pausa.
• Cambiar la hora del móvil no salta la espera ni da más minutos.

PRIVACIDAD
SinReels no tiene acceso a internet: no recopila, no envía ni comparte ningún dato. Todo se procesa en tu teléfono.

PERMISO DE ACCESIBILIDAD
SinReels usa el servicio de accesibilidad de Android para detectar cuándo aparece un vídeo corto en las apps que eliges bloquear y sacarte de ahí. Solo mira esas apps y los navegadores, y no guarda ni envía nada de lo que ve.

SinReels no está afiliada a Instagram, Meta, YouTube, Google ni TikTok.
```

**Categoría:** Productividad · **Etiquetas:** bienestar digital, productividad, concentración.
**Email de contacto:** el tuyo (obligatorio, se muestra en la ficha).
**Gráficos:** icono 512, gráfico destacado y al menos 2 capturas (en `docs/google-play/`).

## 5. Contenido de la app (Play Console → Política → Contenido de la app)
| Sección | Respuesta |
|---|---|
| Política de privacidad | https://gabriellimardo.github.io/sinreels/privacy-policy.html |
| Anuncios | No contiene anuncios |
| Acceso a la app | Toda la funcionalidad está disponible sin acceso especial (no hay cuentas) |
| Clasificación de contenido | Cuestionario: categoría "Utilidades / Productividad"; responde **No** a todo (violencia, sexo, apuestas, compras, interacción entre usuarios, ubicación…) → PEGI 3 / Para todos |
| Público objetivo | **18 años o más** (evita los requisitos extra de apps para niños) |
| Apps de noticias / gobierno / salud / préstamos | No |
| Seguridad de los datos | Ver abajo |
| Permiso de accesibilidad (API AccessibilityService) | Ver abajo — **la parte clave** |

### Seguridad de los datos
- ¿Recopila o comparte algún tipo de dato de usuario? → **No.**
  (La app no tiene permiso de internet; los datos procesados en el dispositivo y que nunca salen de él no cuentan como "recopilados" según la definición de Google).
- Resultado: "No se recopilan datos" y "No se comparten datos con terceros".

### Declaración de la API de accesibilidad
Play Console → Contenido de la app → **Accessibility API**:
- ¿La app es una herramienta de accesibilidad? → **No** (no es para personas con discapacidad).
- Función que usa la API: **bienestar digital / bloqueo de contenido**.
- Descripción (puedes pegarla):
```
SinReels es una app de bienestar digital. Usa la API AccessibilityService para su función principal: detectar cuándo aparece un vídeo corto (Reels de Instagram, Shorts de YouTube, TikTok, Reels de Facebook, Spotlight de Snapchat o URLs de vídeos cortos en el navegador) en las apps que el usuario elige bloquear, y sacarle de ahí con GLOBAL_ACTION_BACK o GLOBAL_ACTION_HOME. El servicio solo recibe eventos de esas apps (filtro packageNames) y lee identificadores de vista, la pestaña seleccionada, la URL del navegador y, si el usuario activa las excepciones de Instagram, el nombre de la cuenta del Reel y si se muestra el botón Seguir. Toda la información se procesa en el dispositivo; la app no tiene permiso de internet y no almacena ni transmite nada de lo leído. Antes de activar el servicio se muestra un aviso destacado con consentimiento explícito.
```
- **Vídeo** (obligatorio, sube a YouTube como "no listado" y pega el enlace). Graba la pantalla del móvil (Ajustes rápidos → Grabar pantalla) mostrando, en este orden:
  1. Abrir SinReels → tocar **Activar bloqueador** → se ve el aviso "Permiso de accesibilidad" completo → tocar **Acepto, ir a Accesibilidad**.
  2. Activar SinReels en Ajustes de Android → Accesibilidad.
  3. Abrir Instagram → pestaña Reels → SinReels te devuelve al inicio con el aviso.
  4. (Opcional) YouTube → un Short → vuelve atrás.
  Unos 30–60 s es suficiente.

### Permiso "Acceso a uso" (PACKAGE_USAGE_STATS)
Si Play Console lo pregunta: se usa para mostrar al usuario cuánto tiempo pasa en Instagram,
YouTube y TikTok (resumen semanal de bienestar digital). Lo concede el usuario y es opcional.

## 6. Prueba cerrada (obligatoria para cuentas personales nuevas)
1. Play Console → Probar y publicar → **Pruebas cerradas** → Crear pista → sube el **AAB**.
2. Acepta **Firma de apps de Google Play** (por defecto): Google firma la app; tú solo guardas la clave de subida.
3. Añade los emails de tus **12+ testers**, comparte con ellos el enlace de participación y pídeles que la instalen y la mantengan **14 días**.
4. Revisión de Google: con accesibilidad suele tardar **varios días** y a veces piden aclaraciones. Si la rechazan, pásame el mensaje.

## 7. Producción
Pasados los 14 días, Play Console → Panel → **Solicitar acceso a producción** (contestas unas
preguntas sobre la prueba). Cuando lo aprueben: Producción → Crear versión → mismo AAB (o uno
nuevo con `versionCode` mayor) → Enviar a revisión.

## Actualizaciones
1. Sube `versionCode` (y `versionName`) en `app/build.gradle.kts`.
2. `build.ps1 :app:bundlePlayRelease`
3. Play Console → nueva versión → sube el AAB.
