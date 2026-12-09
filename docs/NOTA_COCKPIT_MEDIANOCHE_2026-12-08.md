# Nota de evolución — Cockpit Medianoche (2026-12-08)

Rama: `feature/midnight-cockpit-evolution`
Base: `a2ba5a4` (`qa: P0 map routing search fixes and Mi Moto test updates`)
Estado: evolución local para revisión, sin fusión a `main`.

Este documento registra la evolución visual y funcional sin reescribir ni renumerar los documentos maestros de fases. La dirección visual sigue vigente en `docs/UI_TORMENTA_REFINADA_V3.md`; aquí solo se documenta lo cambiado.

## Objetivo

Convertir Inicio en un tablero real de conducción y unificar la navegación principal en cinco destinos: Inicio, Mapa, Mi Moto, Viaje y Ajustes. La evolución conserva Kotlin/Compose, la arquitectura existente, el servicio de voz/Bluetooth, las variantes Full/FieldTest/Playstore y todos los flujos previos.

No se agregó GPS propio, permisos nuevos, dependencias nuevas, `applicationId` nuevo, servicios pagos, telemetría ni datos ficticios de producción. Abrir o componer una pantalla no activa micrófono, GPS ni ruta.

## Navegación y estado

- `CopilotScreen` ahora promueve `MOTORCYCLE` a la barra principal y agrega `WEATHER` como pantalla secundaria accesible desde Inicio y Mapa.
- Sin sesión activa, un arranque en frío muestra Inicio. Si hay una sesión activa, se abre Mapa; una recreación de la actividad conserva la pantalla guardada. Mapa mantiene su vista a pantalla completa y su dock de conducción; desde su panel de estado se accede a Inicio y Clima.
- Atrás vuelve a Inicio desde las pestañas principales; las pantallas secundarias conservan su origen real (Inicio o Mapa). Si la app se restaura directamente en una secundaria, el origen por defecto es Inicio.
- El estado del viaje, la sesión, el audio, el mapa, el clima y la moto siguen siendo estado compartido del servicio; la UI no duplica reglas.
- El historial real se lee de `TripRepository` y viaja a la UI como `TripHistoryUi`; la pantalla no lee archivos directamente.

## Sistema visual

- Se mantienen `CopilotPalette`, `Glass.kt` y el vidrio tormenta medianoche.
- Se agregaron tokens de geometría compartidos en `Glass.kt`: paddings, gaps, alturas de héroe/mapa/métrica, filas, chips, segmentos, avisos y estados vacíos.
- `ActionButton` conserva su API anterior y suma `tone`, `loading`, modificador y semántica de carga/deshabilitado. Los botones admiten dos líneas para no perder texto con fuente al 200%.
- `GlassIconButton` suma `selected`, `loading`, escala de pulsación y semántica de selección.
- Nuevo `MidnightControls.kt` con controles reutilizables: `GlassChip`, `SegmentedGlassControl`, `GlassSearchField`, `CockpitListRow`, `EmptyStateCard`, `InlineNotice`, `MetricTile`, `StatusPill`, `LoadingBlock`, `ConfirmActionDialog` y `CockpitSectionHeader`.
- La barra inferior limita la escala de sus etiquetas a 1.3 y usa `maxLines = 1`; el contenido principal sigue escalando al 200%. Así los cinco destinos no se cortan y la etiqueta visible acompaña al icono.
- No se usan animaciones continuas en Viaje. El movimiento es respuesta corta a una acción.

## Pantalla por pantalla

### Inicio

- «¿A dónde vas?» es la acción principal. Abre el buscador compartido sin iniciar viaje ni ruta. El botón se deshabilita en marcha con la misma política que el mapa.
- La sesión tiene un panel compacto. Iniciar es una acción explícita; detener requiere pulsación sostenida. El acceso a Viaje abre sus controles completos.
- El destino preparado o activo aparece solamente cuando existe. Muestra distancia **en línea recta** si hay GPS reciente y permite ver el mapa o quitar el destino. La acción de iniciar se concentra en el panel de sesión.
- Clima y Comandos quedan a un toque. «Resumen del tablero» permanece plegado hasta que se abre: reúne vista previa de mapa, clima, Mi Moto y último viaje en filas. Sin GPS la vista previa explica qué falta. Los accesos de permisos, ajustes y diagnóstico están en Detalles de estado.
- Hoja de estado con accesos a permisos, Ajustes y Comandos; abrirla no activa micrófono.
- Se conservaron los tags `home_map_status`, `home_map_empty_gps_off`, `home_map_sheet_open` y `home_map_sheet_title`.

### Mapa y búsqueda

- En la vista completa de Mapa, estado y acceso «¿A dónde vamos?» comparten una fila superior; capas, perspectiva y navegador se agrupan abajo a la derecha, encima del dock. La atribución queda abajo a la izquierda. La vista previa compacta de Inicio conserva sus controles superiores.
- La búsqueda admite sugerencias en vivo para un endpoint alternativo compatible: tras una pausa de escritura se envía el texto recortado una vez; el endpoint público de Nominatim conserva la búsqueda manual por su política contra autocompletado.
- La prioridad local usa el código de país de red o configuración regional, sin leer GPS ni restringir resultados extranjeros.
- Carga, errores y resultados se muestran debajo de la consulta, antes de guardados y categorías. La hoja abre sin teclado hasta entrar al campo de texto. La autorización y la configuración del proveedor se despliegan a pedido.
- Se conservan consentimiento separado, endpoint configurable, revocación, cancelación, reintento, estados de carga/error/vacío y atribución exacta.
- Resultados con nombre, dirección, fuente y acción “Usar como destino”; no inician viaje.
- Casa, Trabajo y recientes se muestran como filas táctiles; las coincidencias locales aparecen como sugerencias y se evita duplicarlas en la lista guardada.
- Distancia **en línea recta** solo si hay un fix fresco; si falta, se dice explícitamente. Las categorías completan el texto; Nominatim público espera la acción Buscar y los endpoints alternativos compatibles consultan tras la pausa de escritura.
- El pin y la ruta propia siguen siendo la planificación experimental existente; no se declara navegación vial real.

### Viaje e historial

- El héroe y los controles de sesión se mantienen.
- Nuevo historial local real: cantidad, carga, error, vacío, fecha, distancia, duración, muestras y disponibilidad de traza.
- Cada viaje ofrece menú de acciones: exportar GPX, exportar JSON o eliminar con confirmación.
- La exportación comparte el contenido GPX o JSON mediante el selector de Android y reutiliza el recorte de privacidad de 300 m en cada extremo.
- Las trazas crudas caducan a los 30 días; el resumen se conserva y la UI lo indica con “Sin traza”.
- “Olvidar historial” sigue existiendo y limpia también el estado de la sesión.

### Clima

- Nueva pantalla Clima con la misma fuente compartida Open-Meteo y la misma tarjeta de detalle del mapa.
- Estado explícito: desactivado, falta GPS/destino, consultando, no disponible, consulta anterior.
- Se muestran estimaciones del proveedor. Solo Mapa y Clima pueden consultar la red, con el ajuste activo y en primer plano. Inicio muestra el estado o el dato compartido vigente.

### Mi Moto y Ajustes

- Mi Moto conserva su cockpit, catálogo, foto, mantenimiento y kilometraje; ahora es destino principal.
- Ajustes conserva sus subpantallas, permisos por función y el vidrio existente. No se agregaron permisos ni declaraciones Play.
- En los manifiestos fusionados de prueba, Full y FieldTest conservan `WazeScreenService`; Playstore lo excluye. Burbuja, notificación, motor de voz y permisos operativos mantienen los mismos controles.

### Comandos

- Filtros por Música, Viaje, Chat y Navegación con chips táctiles.
- Estado del copiloto visible sin activar micrófono.
- Catálogo de apps con búsqueda local, carga, estados vacíos y paginación. La guía de apps sigue disponible para todos los usuarios.
- Se conserva la tarjeta de prueba de frases en modo desarrollador.

## Cambios técnicos relevantes

- `TripRepository`: lectura, borrado y exportación selectiva del índice existente. El índice se escribe de forma atómica y los errores de lectura se muestran en la UI. Si falla el guardado al terminar una sesión, la restauración de audio continúa.
- `CopilotUiState`: `TripHistoryUi`, `TripHistoryItemUi`, `tripHistory`, `onRefreshTripHistory`, `onDeleteTrip`, `onExportTrip`.
- `MainActivity`: carga de historial en segundo plano, refresco al abrir Inicio/Viaje, borrado/exportación con avisos y hoja de compartir común.
- `CopilotApp`: cinco destinos, Clima, Atrás a Inicio, etiquetas de barra acotadas y títulos/subtítulos por pantalla.
- Pruebas nuevas: `TripHistoryRepositoryTest` (índice, borrado selectivo, exportación) y `TripHistoryUiTest` (muestras, menú, traza ausente, confirmación de borrado).
- `HomeDashboardUiTest` cubre búsqueda sin envío, cinco destinos, clima/historial y GPS apagado sin callbacks.
- `MotorcycleUiTest` verifica que se puede volver a Inicio desde Mi Moto y conserva sus aserciones de edición y consulta durante una sesión.

## Verificación

Comandos ejecutados en Windows con el wrapper del proyecto:

```powershell
.\gradlew.bat :app:testFullDebugUnitTest --console=plain
.\gradlew.bat :app:testPlaystoreDebugUnitTest --console=plain
.\gradlew.bat :app:assembleFullDebug :app:assembleFullFieldTest :app:assemblePlaystoreDebug --console=plain
.\gradlew.bat :app:lintFullDebug :app:lintPlaystoreDebug --console=plain
```

| Comprobación | Resultado |
|---|---|
| `testFullDebugUnitTest` | 493 casos: 491 aprobados, 2 omitidos, 0 fallos |
| `testPlaystoreDebugUnitTest` | 493 casos: 490 aprobados, 3 omitidos, 0 fallos |
| `lintFullDebug` | 0 errores, 289 advertencias, 13 sugerencias |
| `lintPlaystoreDebug` | 0 errores, 331 advertencias, 13 sugerencias |
| `assembleFullDebug`, `assembleFullFieldTest`, `assemblePlaystoreDebug` | Correctos |

Las omisiones están condicionadas por variante en `DeveloperRuntimeGateTest` y `SettingsNavigationUiTest`. Las suites incluyen `SettingsContrastTest`, `HomeDashboardUiTest`, `MapSearchUiTest`, `PlaceSearchProviderTest`, `MapWeatherUiTest`, `WeatherProviderTest`, `MotorcycleUiTest`, `TripHistoryRepositoryTest` y `TripHistoryUiTest`.

En el ajuste de Mapa se ejecutaron `TripMapUiTest`, `MapSearchUiTest` y `SettingsContrastTest` (34 pruebas, sin fallos). Se instaló Full FieldTest en el Samsung S22+; la vista completa quedó revisada en modo oscuro con fuente al 100 % y 200 %. GPS permaneció apagado y no se inició sesión. La cartografía local mostrada era el estado esperado sin ubicación.

Los informes HTML están en `app/build/reports/lint-results-fullDebug.html` y `app/build/reports/lint-results-playstoreDebug.html`.

| Variante | APK |
|---|---|
| Full Debug | `app/build/outputs/apk/full/debug/app-full-debug.apk` |
| Full FieldTest | `app/build/outputs/apk/full/fieldTest/app-full-fieldTest.apk` |
| Playstore Debug | `app/build/outputs/apk/playstore/debug/app-playstore-debug.apk` |

Se verificaron las tres firmas con `apksigner verify`. Full Debug y Playstore Debug comparten el `applicationId` de la instalación principal; FieldTest usa el sufijo `.pruebas`. Todos conservan `versionCode` 26 y `targetSdk` 36.

Comparativa de [`antes`](evidencia/cockpit-medianoche/antes/) (`a2ba5a4`) y [`después`](evidencia/cockpit-medianoche/despues/). Los renders del escenario de prueba se generaron con `VisualGlassCaptureTest` en día/noche y al 100/200 %. El mapa del escenario usa un renderer etiquetado de prueba. La corrida completa deja las capturas adicionales en `app/build/reports/glass-v2/`.

Pulido revisado en el S22+: [Inicio anterior](evidencia/cockpit-medianoche/pulido-s22/inicio-antes.png), [Inicio compacto](evidencia/cockpit-medianoche/pulido-s22/inicio-despues.png) y [buscador](evidencia/cockpit-medianoche/pulido-s22/buscador.png).

A fuente 200 %, Buscar queda completo en la primera pantalla de 360 × 800 dp; el inicio de sesión requiere un desplazamiento corto y los accesos secundarios y el resumen quedan más abajo. La barra conserva sus cinco destinos. La píldora de estado de Comandos abrevia visualmente el texto largo.

## Límites y validación física pendiente

- En la primera pasada no había dispositivo conectado. Después se instaló Full FieldTest por ADB en el Samsung S22+ (`SM-S906U`), en su paquete separado. Se revisó en Mapa la nueva distribución a fuente 100 % y 200 %, además del arranque en frío en Inicio, historial vacío, Clima desactivado, acceso a Mi Moto y hoja de búsqueda. No se inició un viaje ni se modificaron permisos durante esta verificación.
- En el pulido de Inicio se repitió la revisión física en Full FieldTest: búsqueda visible como primera acción, resumen plegado, hoja sin teclado al abrir y categoría Farmacia rellenando el campo. La revisión física no confirmó una respuesta de Nominatim; la presentación de resultados, errores, sugerencias locales y el envío explícito se comprueban en las pruebas automatizadas.
- La revisión física del APK fusionado con los commits `cae56e9` y `22c49ae` quedó bloqueada en esta sesión: el S22+ aparece como `unauthorized` en ADB y requiere autorización en el teléfono. No se modificó el dispositivo ni se instaló ese APK; la validación de la fusión es automatizada.
- Ruta vial real Valhalla/OSM, desvío/recálculo, ETA y tráfico siguen fuera de alcance; la ruta propia es experimental.
- GPS en movimiento, casco/Bluetooth, foco de audio, ducking y reanudación de música requieren prueba física.
- La observación de Waze/Maps por notificación/accesibilidad no se modifica aquí; una solicitud despachada no confirma ruta.
- El clima y los POI siguen bajo sus proveedores de fase; no se agregan servicios pagos ni red no declarada.
- Playstore conserva la variante sin Accesibilidad hasta completar declaración, divulgación y evidencia física.

## Punto de continuación

1. Conectar el Samsung S22+ (USB con depuración autorizada) y comprobar `adb devices -l`. Instalar `app/build/outputs/apk/full/fieldTest/app-full-fieldTest.apk` con `adb install -r` para probar con el paquete de campo `com.gust4av033.appcopilotomoto.pruebas`. Full Debug y Playstore Debug comparten el ID de la app principal; usar la variante y la firma que correspondan al dispositivo.
2. Revisar capturas 200% en dispositivo y contraste de vidrio claro/oscuro.
3. Validar búsqueda real, selección sin arranque de ruta, permiso GPS, viaje real con casco/Bluetooth, vuelta desde Waze/Maps, recuperación de audio y exportación. Confirmar que abrir Inicio/Clima/Comandos no active micrófono ni GPS.
4. Si aparece deuda visual, anotarla en esta nota o en `QA_PROGRESS.md` sin renumerar documentos maestros.

Para reproducir localmente: abrir `feature/midnight-cockpit-evolution` con Android Studio, usar el JDK de Gradle del proyecto y configurar el SDK local. Ejecutar los comandos de verificación anteriores y `:app:testFullDebugUnitTest --tests '*VisualGlassCaptureTest'` para regenerar los renders. No es necesario modificar `local.properties` en Git.
