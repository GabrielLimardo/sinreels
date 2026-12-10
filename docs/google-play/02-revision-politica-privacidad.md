# 2. Revisión de `privacy-policy.html`

Comparada con el código (manifest, `accessibility_config.xml` del flavor play, `backup_rules.xml`, `data_extraction_rules.xml`, `SettingsActivity`). No se ha modificado el archivo: abajo van los cambios propuestos.

## Lo que ya cuadra con la app
- Sin permiso de internet: correcto (el manifest solo declara `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS` y `PACKAGE_USAGE_STATS`).
- Datos locales (ajustes, estadísticas, límite diario), borrado a los 60 días, copia de Google y exportar archivo: coincide con `backup_rules.xml`.
- Detalle bien explicado: qué lee la accesibilidad, que no se guarda ni se envía.

## Desajustes y huecos (de más a menos importante)
1. **Menores:** la política dice "no dirigida a menores de 13", pero `PUBLICAR.md` fija el público objetivo en **18+**. Deben coincidir.
2. **Launchers:** el servicio (flavor play) también recibe eventos de lanzadores de pantalla de inicio, solo para saber que saliste de una app. La política no los menciona; si un revisor compara con el `packageNames`, verá una diferencia.
3. **Importar/exportar JSON:** la política dice "exportar una copia a un archivo que eliges tú", pero no aclara que el archivo contiene ajustes y estadísticas, que se guarda donde el usuario elija (por ejemplo Drive, ya fuera del control de SinReels), y que importar lee un archivo elegido por el usuario.
4. **Copia de Android:** conviene aclarar que el estado de pausa no se copia (`sinreels_state` está excluido) y que el usuario puede desactivar la copia en los ajustes de Android.
5. **Identidad del desarrollador:** Google pide que la política nombre a quien la publica. Hoy solo hay un email. Añadir "NimboLabs".
6. **Fecha:** "27 de noviembre de 2026". Actualizar al publicar.
7. **Consentimiento y revocación:** decir que el servicio solo se activa tras aceptar el aviso dentro de la app y que se puede apagar en Ajustes > Accesibilidad.
8. **Cambios de la política en 6 idiomas:** la web solo tiene ES y EN. No es obligatorio (Play pide una URL), pero la ficha estará en 6 idiomas. Opcional: añadir secciones cortas en de/it/fr/pt.

## Texto propuesto (ES)

Sustituir el párrafo de **Menores**:
```
SinReels no está dirigida a menores de 18 años y no recopila datos de nadie.
```

Añadir al final de la lista de la sección **Servicio de accesibilidad**:
```
Además recibe, de los lanzadores de pantalla de inicio, solo el nombre de la app para saber que has salido de una app vigilada. No lee nada más de ellos.
```
y al final de esa sección:
```
El servicio solo se activa si tú lo habilitas en Ajustes de Android tras aceptar el aviso que SinReels muestra antes. Puedes apagarlo cuando quieras en Ajustes > Accesibilidad.
```

Sustituir el último párrafo de **Datos que se guardan en tu teléfono**:
```
Estos datos se quedan en el almacenamiento privado de la app. Si tienes activada la copia de seguridad de Google en tu teléfono, Android puede incluir los ajustes, las estadísticas y el límite diario en tu copia personal (gestionada por Google, no por SinReels; el estado de las pausas no se copia). Puedes desactivarla en los ajustes de Android. También puedes exportar una copia a un archivo JSON con tus ajustes y estadísticas: lo guardas donde elijas (por ejemplo en tu Drive) y SinReels no tiene acceso a ese lugar. Importar lee solo el archivo que tú selecciones.
```

Añadir bajo **Cambios y contacto**:
```
Responsable: NimboLabs (nimbolabs.apps@gmail.com).
```

## Texto propuesto (EN)
```
Children: SinReels is not directed to anyone under 18 and does not collect data from anyone.

Accessibility: from home-screen launchers it receives only the app name, to know you left a watched app; nothing else. The service only runs if you enable it in Android Settings after accepting the in-app disclosure, and you can turn it off at any time in Settings > Accessibility.

Backups: your settings, statistics and daily limit may be included in your personal Google backup (managed by Google, not SinReels; pause state is not backed up); you can turn that off in Android settings. You can export a JSON file with your settings and statistics to a place you choose (e.g. your Drive); SinReels has no access to it. Import reads only the file you select.

Developer: NimboLabs (nimbolabs.apps@gmail.com).
```

## Mantener coherente
La política, el aviso en app (doc 3), la declaración de accesibilidad (doc 1) y la sección Seguridad de los datos (doc 5) deben decir lo mismo: lectura en memoria, no se guarda, no se envía, sin internet.
