# Reglas de detección como datos

Instagram y YouTube cambian a veces los identificadores internos de sus pantallas. Antes eso
obligaba a publicar una versión nueva de SinReels. Desde la 2.5, la detección se puede ampliar
con un archivo JSON que se importa en **Ajustes > Detección > Importar reglas**, sin internet.

## Qué puede hacer un archivo de reglas

- **Solo añadir.** Las reglas importadas se suman a las integradas en `Detector.kt`; nunca quitan
  nada. Por eso importar no cuenta como aflojar y no pide pausa.
- Borrar las reglas importadas sí afloja, así que solo se permite durante una pausa.
- Importar varios archivos los suma sin duplicados.

## Formato

```json
{
  "sinreels_rules": 1,
  "version": 1,
  "instagram_reel_ids": ["clips_viewer_view_pager_v2"],
  "instagram_fallback": [],
  "youtube_shorts_ids": [],
  "youtube_fallback": [],
  "url_patterns": []
}
```

| Campo | Qué es |
|---|---|
| `instagram_reel_ids` | IDs de vista que significan "estás en Reels". Deben contener `clips` o `reel`. |
| `instagram_fallback` | Respaldo: trozos de ID que se buscan en profundidad si los anteriores fallan. |
| `youtube_shorts_ids` / `youtube_fallback` | Lo mismo para Shorts. Deben contener `reel` o `short`. |
| `url_patterns` | Expresiones regulares para direcciones del navegador (por ejemplo `example\\.com/shorts`). |

Validación (si algo falla, se rechaza el archivo entero y no cambia nada):
- IDs: solo `a-z`, `0-9` y `_`, de 5 a 60 caracteres, y con las palabras de arriba.
- Como mucho 40 elementos por lista.
- Una dirección no puede coincidir con webs normales (Google, Wikipedia, GitHub, un vídeo normal
  de YouTube, la portada de Instagram). Así un archivo mal hecho no bloquea todo.

Ejemplo: [`reglas/ejemplo.json`](reglas/ejemplo.json).

## Fixtures: probar la detección sin móvil

`app/src/test/resources/fixtures/*.json` guarda árboles de pantalla anonimizados con el resultado
esperado (`expect`). `FixturesTest` los pasa todos por el detector. Para un fallo nuevo:

1. En el móvil, **Ajustes > Detección > Informar de un fallo** deja una notificación fija.
2. Abre la pantalla que falla y pulsa **Guardar resumen** en la notificación. Se comparte un JSON
   anonimizado: solo IDs de vista, palabras públicas de pestañas y el dominio y la primera parte
   de la dirección. Nunca textos, nombres de usuario ni mensajes.
3. Cambia `"expect": "?"` por el resultado correcto (`INSTAGRAM_REELS`, `NONE`, etc.), guarda el
   archivo en `fixtures/` y corrige el detector o publica un archivo de reglas.
