# 5. Checklists de Play Console (flavor `play`)

Marca lo que ya está decidido; "Gabriel" = lo hace él en la web de Play Console.

## Clasificación de contenido (cuestionario IARC)
- [ ] Email de contacto: nimbolabs.apps@gmail.com
- [ ] Categoría: **Utilidad, productividad, comunicación u otra** (no juego, no red social)
- [ ] Violencia, sangre, miedo: **No**
- [ ] Contenido sexual o desnudez: **No**
- [ ] Lenguaje soez: **No**
- [ ] Drogas, alcohol, tabaco: **No**
- [ ] Apuestas o juegos de azar simulados: **No**
- [ ] Compras dentro de la app / contenido generado por usuarios / interacción entre usuarios / compartir ubicación: **No**
- [ ] ¿Muestra o permite acceso a contenido de internet sin filtrar? **No** (la app no tiene internet; solo vigila otras apps)
- Resultado esperado: PEGI 3 / ESRB Everyone / USK 0.

## Seguridad de los datos (Data safety)
- [ ] ¿Recoge o comparte datos de usuario? → **No recoge ni comparte**. Base: nada sale del dispositivo (sin permiso INTERNET); lo que la accesibilidad lee se procesa en memoria y no se guarda ni se envía. Google no cuenta como "recogido" el dato que solo se procesa en el dispositivo.
- [ ] La copia automática de Android la gestiona el usuario con su cuenta Google: no es recogida por el desarrollador.
- [ ] Exportar/importar JSON lo inicia el usuario y no pasa por el desarrollador.
- [ ] Mecanismo de borrado: la pregunta no aplica si no recoge datos; la política ya explica "desinstalar borra todo".
- [ ] URL de política de privacidad: https://gabriellimardo.github.io/sinreels/privacy-policy.html (actualizar con los cambios del doc 2 **antes** de enviar).
- Coherencia obligatoria con doc 1 (declaración de accesibilidad): ambas dicen "no se recogen ni comparten datos".

## Otras declaraciones de "Contenido de la app"
- [ ] Anuncios: **No contiene**
- [ ] Acceso a la app: sin restricciones (no hay cuentas)
- [ ] Público objetivo: **18 o más** (igual que la política tras el cambio)
- [ ] ID de publicidad: **No** la usa (obligatorio responder con target API 36)
- [ ] Apps financieras, de salud, gobierno, noticias, COVID: **No**. En la ficha no hables de adicción, salud mental ni terapia: evita que entre en "Salud"
- [ ] **API AccessibilityService:** formulario y vídeo del doc 1
- [ ] Permiso `PACKAGE_USAGE_STATS`: si lo pregunta, uso opcional para el resumen semanal de bienestar digital; lo concede el usuario
- [ ] Alarmas exactas, servicios en primer plano, SMS, ubicación, QUERY_ALL_PACKAGES: **no usados** (la app usa `<queries>` concretas)
- [ ] Países de distribución y precio: gratis

## Ficha y recursos
- [ ] Categoría: Productividad (o Herramientas); etiquetas: bienestar digital, productividad, concentración
- [ ] Textos de los 6 idiomas del doc 4 pegados y revisados por nativos
- [ ] Icono 512, gráfico destacado 1024×500 (revisar que su texto no promete nada falso), 5 capturas
- [ ] Capturas sin datos personales (contenido de Instagram, nombres)
- [ ] Email de contacto de la ficha y sitio web (https://gabriellimardo.github.io/sinreels/)

## Antes de subir el AAB
- [ ] Política actualizada y publicada en GitHub Pages
- [ ] Decidir si se aplica `setCancelable(false)` y los textos del doc 3 (requiere compilar y repasar tests; no se ha hecho)
- [ ] Subir `versionCode` (hoy 7, versionName 2.4) si cambia algo del código
- [ ] Vídeo grabado y subido a YouTube como no listado
- [ ] Prueba cerrada: 12 testers durante 14 días (revisar en la consola el requisito vigente para cuentas personales nuevas)

## Riesgos de rechazo a vigilar
1. Que el revisor interprete leer la URL del navegador y el nombre de cuenta de Instagram como "datos sensibles accedidos". Mitigación: aviso claro, declaración honesta y coherente en los 4 sitios, sin internet.
2. Uso de marcas de terceros en la descripción. Mitigación: uso descriptivo, descargo de afiliación (ya incluido), nunca en el título.
3. "Acción autónoma": explicar que es automatización determinista con reglas definidas por el usuario (doc 1).
4. Facebook y Snapchat (experimentales, sin probar): ya no se mencionan en la ficha ni en la declaración de Play.
