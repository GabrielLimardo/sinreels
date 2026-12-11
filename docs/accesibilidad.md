# Auditoría de accesibilidad (v2.5)

Revisión de las pantallas propias de SinReels (principal, ajustes, estadísticas, bloqueo y widgets)
pensando en TalkBack, texto grande y baja visión.

## Lo que ya estaba bien

- **Tamaño de texto:** todo en `sp`, así que respeta el tamaño de fuente del sistema.
- **Áreas táctiles:** los botones son `Button` estándar (mínimo 48 dp).
- **Contraste (WCAG AA, 4.5:1):** texto gris `#9AA4B2` sobre tarjeta `#1B2128` ≈ 6.4:1; rojo
  `#FF5A5F` sobre fondo `#101418` ≈ 6.1:1; verde `#3DDC97` sobre fondo ≈ 10.5:1.
- **Imagen de la pantalla de bloqueo:** decorativa (`contentDescription="@null"`), correcto.
- **Sin gestos especiales:** todo se hace con toques simples.

## Corregido en la 2.5

- **Encabezados:** el título "SinReels", el de Ajustes, los títulos de cada tarjeta y los de
  Estadísticas se marcan como encabezado (`accessibilityHeading`), para saltar entre secciones.
- **Botones "Quitar" con contexto:** antes TalkBack leía solo "Quitar" en franjas, webs y perfiles.
  Ahora lee "Quitar 09:00–17:00", "Quitar reddit.com", "Quitar Trabajo".
- **Gráfico de la semana:** era un dibujo sin texto. Ahora se lee como "lunes: 3, martes: 0, …".
- **Colores del tema (Plus):** todos con contraste de al menos 4.5:1 sobre el fondo (lo comprueba
  `ThemeRulesTest`). Los avisos no cambian de color: siguen en rojo y además llevan texto.

## Pendiente o fuera de alcance

- Probar con TalkBack en el móvil (prueba manual).
- Las pantallas de Instagram, YouTube y demás no son nuestras.
