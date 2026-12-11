# Activar SinReels Plus y las donaciones (Play Console)

Todo se controla desde la Play Console, sin publicar una versión nueva ni tener servidor.
Requisito: tener subida a Play una versión que incluya `Store.kt` (a partir del commit 407df09) y un
perfil de pagos configurado en la Console.

## Productos (Monetizar → Productos → Productos integrados en la aplicación)
| ID | Tipo | Uso |
|---|---|---|
| `plus` | Compra única | SinReels Plus |
| `donate_1`, `donate_3`, `donate_5`, `donate_10` | Compra única (la app las consume) | Donaciones |

## Cómo se comporta la app
- **`plus` no existe o está inactivo:** Plus gratis para todos. La app marca a cada usuario como "lo usó gratis".
- **Activas `plus`:** al abrir la app, cada usuario lo detecta.
  - Quien ya lo usaba gratis: 30 días de gracia y después debe comprarlo.
  - Usuarios nuevos: deben comprarlo.
- **Desactivas `plus`:** vuelve a ser gratis para todos.
- **Play no responde** (sin conexión o sin Play Store): nunca se bloquea; se mantiene el último estado.
- **Donaciones:** los botones aparecen solo para los productos `donate_*` activos.
- **Versión full (GitHub):** Plus siempre incluido; no usa Play Billing.

## Antes de activar `plus`
1. Que exista al menos una función Plus real. Hoy Plus no incluye ninguna todavía.
2. Probar la compra en una pista de prueba interna, con un tester con licencia.
3. Actualizar la ficha ("compras en la aplicación") y la sección de seguridad de los datos (Google procesa los pagos).
