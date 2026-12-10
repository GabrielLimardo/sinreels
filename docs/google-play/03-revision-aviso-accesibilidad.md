# 3. Revisión del aviso destacado de accesibilidad (en app)

Código: `MainActivity.showAccessibilityDisclosure()` y `acc_disclosure_*` en los 6 `strings.xml`. Sin cambios en código hasta que Gabriel apruebe.

## Comprobación frente a la política de Google
| Requisito (política de Google) | Estado |
|---|---|
| Dentro de la app, no solo en ficha/web | Cumple |
| Visible en el uso normal, no escondido en un menú | Cumple: sale al tocar **Activar bloqueador** en la pantalla principal |
| Describe qué datos se leen | Cumple (identificadores de pantalla, pestaña, URL, cuenta del Reel) |
| Explica para qué se usan | Cumple (detectar vídeos cortos y sacarte de ahí) |
| Acción afirmativa del usuario | Cumple (botones "Acepto…" / "No, gracias") |
| Separado de otros avisos | Cumple (diálogo propio) |
| No empieza nada antes del consentimiento | Cumple: solo abre Ajustes de Accesibilidad al aceptar |
| El flavor play no menciona la protección anti-desinstalación | Cumple (`acc_disclosure_3_full` solo con `ANTI_TAMPER`) |

## Mejoras recomendadas (riesgo bajo)
1. **No cancelable:** `AlertDialog` se puede cerrar tocando fuera o con Atrás. Aunque eso equivale a rechazar, es más limpio `setCancelable(false)` para que solo exista Aceptar/Rechazar. Cambio de 1 línea en `MainActivity.kt`.
2. **Launchers:** el servicio recibe eventos de lanzadores (solo nombre de app). El texto no lo dice. Ampliar `acc_disclosure_2`.
3. **Cómo apagarlo:** añadir en `acc_disclosure_4` que se puede desactivar en Ajustes > Accesibilidad. Refuerza la voluntariedad.
4. **Título:** valdría "Aviso sobre el permiso de accesibilidad" para que sea evidente que es un aviso; opcional.
5. **Vídeo de demostración:** Google pide mostrar el rechazo y la reapertura del aviso. Ya funciona (No, gracias → tocar de nuevo Activar bloqueador).
6. Ya está bien: el aviso no promete nada que el código no haga. `acc_disclosure_5` (cómo encontrar SinReels en Ajustes) es útil y se mantiene.

## Textos propuestos (solo `acc_disclosure_2` y `acc_disclosure_4`)

**es**
- _2: `Qué lee, solo en esas apps, en los navegadores y en la pantalla de inicio (de ahí solo el nombre de la app, para saber que saliste): los identificadores de las pantallas, qué pestaña está abierta y la dirección web. Si activas las excepciones de Instagram, también el nombre de la cuenta del Reel y si la sigues.`
- _4: `Qué NO hace: no guarda ni envía nada de lo que ve, no lee tus mensajes y no usa internet. Todo ocurre en tu teléfono. Puedes desactivarlo cuando quieras en Ajustes > Accesibilidad.`

**en**
- _2: `What it reads, only in those apps, in browsers and on the home screen (there, only the app name, to know you left): screen identifiers, which tab is open and the web address. If you turn on the Instagram exceptions, also the Reel\'s account name and whether you follow it.`
- _4: `What it does NOT do: it doesn\'t store or send anything it sees, doesn\'t read your messages and doesn\'t use the internet. Everything happens on your phone. You can turn it off any time in Settings > Accessibility.`

**de**
- _2: `Was es liest, nur in diesen Apps, in Browsern und auf dem Startbildschirm (dort nur den App-Namen, um zu erkennen, dass du gegangen bist): die Kennungen der Bildschirme, welcher Tab offen ist und die Webadresse. Wenn du die Instagram-Ausnahmen aktivierst, auch den Kontonamen des Reels und ob du ihm folgst.`
- _4: `Was es NICHT tut: Es speichert und sendet nichts von dem, was es sieht, liest deine Nachrichten nicht und nutzt kein Internet. Alles passiert auf deinem Handy. Du kannst es jederzeit unter Einstellungen > Bedienungshilfen ausschalten.`

**it**
- _2: `Cosa legge, solo in quelle app, nei browser e nella schermata Home (qui solo il nome dell\'app, per sapere che sei uscito): gli identificatori delle schermate, quale scheda è aperta e l\'indirizzo web. Se attivi le eccezioni di Instagram, anche il nome dell\'account del Reel e se lo segui.`
- _4: `Cosa NON fa: non salva né invia nulla di ciò che vede, non legge i tuoi messaggi e non usa internet. Tutto avviene sul tuo telefono. Puoi disattivarlo quando vuoi in Impostazioni > Accessibilità.`

**fr**
- _2: `Ce qu\'il lit, uniquement dans ces apps, dans les navigateurs et sur l\'écran d\'accueil (là, seulement le nom de l\'app, pour savoir que tu es parti) : les identifiants des écrans, l\'onglet ouvert et l\'adresse web. Si tu actives les exceptions Instagram, aussi le nom du compte du Reel et si tu le suis.`
- _4: `Ce qu\'il ne fait PAS : il n\'enregistre ni n\'envoie rien de ce qu\'il voit, ne lit pas tes messages et n\'utilise pas internet. Tout se passe sur ton téléphone. Tu peux le désactiver à tout moment dans Paramètres > Accessibilité.`

**pt**
- _2: `O que ele lê, só nesses apps, nos navegadores e na tela inicial (nela, só o nome do app, para saber que você saiu): os identificadores das telas, qual aba está aberta e o endereço da web. Se você ativar as exceções do Instagram, também o nome da conta do Reel e se você a segue.`
- _4: `O que ele NÃO faz: não guarda nem envia nada do que vê, não lê suas mensagens e não usa internet. Tudo acontece no seu celular. Você pode desativá-lo quando quiser em Configurações > Acessibilidade.`

Los textos de de/it/fr/pt están escritos siguiendo el tono ya usado en esos `strings.xml` (tú/du/tu/você); conviene que un nativo los repase antes de publicar.

## Cambio de código propuesto (no aplicado)
```kotlin
AlertDialog.Builder(this)
    .setTitle(R.string.acc_disclosure_title)
    .setMessage(msg)
    .setCancelable(false)   // <- nuevo
    ...
```
