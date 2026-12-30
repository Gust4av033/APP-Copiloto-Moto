# QA Progress — APP Copiloto Moto 1.2.1-rc5-campo

Fecha: 2026-12-07 (worktree local)
HEAD base: `e4b58ed` (`docs(navigation): trace in-app destination search and pending physical validation`)
Baseline QA reportada: 458 tests, 14 fallos, 2 omitidos; lint 0 errores / 269 warnings / 12 sugerencias.

## Resumen ejecutivo

- Se corrigió la deuda de tests de Mi Moto (14 fallos reportados por refactor UI + diferencias Robolectric/Windows) sin debilitar aserciones de producto.
- Se implementaron mejoras P0 de mapa/ruta/búsqueda sobre el código actual (`beacf45`/`08c84ec`/`b2c258a` ya presentes): selección de punto en mapa, pin de destino confirmado, encuadre de ruta propia, TTL visible/expiración, recálculo/borrado/cancelación diferenciados, y búsqueda con Casa/Trabajo/recientes/categorías preservando Nominatim.
- No se declaró navegación real completa: sigue siendo “planificación experimental de ruta propia”. No se inventaron proveedores, resultados, frescura ni tráfico.
- P1/P2 quedan pendientes/bloqueados por alcance y dependencias reales (Valhalla/OSM propio, GPS en movimiento, voz/casco/audio focus, validación física S22).

## Hallazgos y estado

| Hallazgo | Fase | Estado | Evidencia / nota |
|---|---|---:|---|
| `MotorcycleUiTest` (12) desalineado con UI actual de Mi Moto | P0 | validado | Se actualizó a flujo real (cockpit, hojas por módulo, editor, catálogo, mantenimiento). `:app:testFullDebugUnitTest --tests ...MotorcycleUiTest` PASS (12). |
| `MotorcyclePhotoStoreTest` (2) fallaba en Windows por `BitmapFactory.decodeFile`/mapeo de archivo en Robolectric | P0 | validado | `MotorcyclePhotoStore` decodifica por `FileInputStream` (válido en Android, evita mapeo). PASS (2). |
| `MotorcycleArtworkUiTest.heroAndEditorRenderSameModelDespiteSavedScooterStyle` timeout por `captureToImage()` en Robolectric | P0 | validado | Se reemplazó por raster real de la ventana (`decorView.draw`) inspeccionando región del nodo; no se debilitó la intención (mismo recurso/ID renderizado). PASS junto a Mi Moto. |
| Destino manual en mapa: no se podía elegir punto tocando/manteniendo | P0 | implementado | `NativeTripMap` recibe tap/long-press MapLibre y expone callback; `RideMapScreen` abre hoja “Punto en el mapa” con coordenadas, “Usar este punto” y “Cancelar”. No inicia viaje ni cálculo. Falta prueba instrumentada/Robolectric de tap real sobre MapView. |
| “Usar mi ubicación” sin flujo claro desde mapa | P0 | implementado | Hoja de punto ofrece “Usar mi ubicación” cuando GPS está habilitado y hay fix reciente; si GPS está apagado ofrece “Activar GPS…” (dispara flujo existente de permiso/preferencia). No se leen coordenadas sin permiso/ajuste activo. |
| Pin de destino confirmado no visible en mapa | P0 | implementado | `NativeTripMap` dibuja pin de destino confirmado (`LocalTripMapDestination`) y pin pendiente distinto; colores desde tema. |
| Ruta propia no se encuadraba completa al calcular | P0 | implementado | Al aparecer una ruta propia nueva y válida, el mapa hace `fitOwnRoute()` una vez con padding (`Glass.mapFitPadding`) y pasa a modo FREE; no vuelve a seguir GPS automáticamente para no deshacer el encuadre. |
| TTL/expiración de ruta poco visible y acciones ambiguas | P0 | validado (unit/UI) | `RoadRoutingState` expone `remainingMs/expired` (TTL 300000 ms intacto en `ValhallaRoadRouteEngine`). Card/resumen muestran cuenta regresiva, “Recalcular”, “Cancelar cálculo”, “Borrar ruta calculada”, “Cerrar aviso”. `RoadRoutingTtlTest` + `RoadRoutingUiTest` PASS. |
| Búsqueda y despliegue Geoapify | P0 | validado local; prueba física pendiente | Full/Playstore fijan Worker Geoapify por BuildConfig y ocultan endpoint/selector; solo FieldTest conserva edición y modo manual/en vivo. Consentimiento v2 se vincula al endpoint/proveedor: legacy Nominatim no autoriza Geoapify. Atribución Geoapify/OSM y selección de destino se conservan; ante cuota/error queda disponible mantener presionado un punto del mapa. |
| Presupuesto del Worker Geoapify | P0 | implementado y simulado localmente; sin despliegue | El limitador de 30 solicitudes/min por IP es solo por isolate/en memoria, no global. Un Durable Object SQLite singleton aplica 2,700 intentos diarios UTC después de caché y antes de llamar a Geoapify; cache hits no consumen. En agotamiento retorna 429 y `Retry-After` hasta medianoche UTC; binding/DO ausente falla cerrado. `npm --prefix tools/place-search-worker test` simula cuota compartida entre IPs, cache hit, agotamiento y contador SQLite. |
| Mapa principal: controles superiores densos y búsqueda aislada | P0 | validado (UI/S22+) | Estado y búsqueda comparten una fila superior; capas, perspectiva y navegador quedan a la derecha sobre el dock, con atribución abajo a la izquierda. Home conserva el layout de mini mapa. `TripMapUiTest`, `MapSearchUiTest` y `SettingsContrastTest` PASS; vista Full FieldTest revisada en S22+ a fuente 100/200 %, sin iniciar viaje ni habilitar GPS. |
| Guardar recientes de búsqueda propia | P0 | implementado | Nuevo `PlaceSearchRecents` local (máx. 5, sin consultas/GPS/red). Se registra al usar destino desde resultado/guardado/punto. Sin test dedicado de persistencia; lógica pequeña y aislada. |
| Navegación interna primaria / sin auto-abrir navegador externo / panel pasos-maniobras | P1 | pendiente | Requiere cambios de UX/flujo más amplios y validar que no rompa viajes actuales. No realizado para evitar refactor amplio. |
| Recalcular al desvío >120 m con cooldown 20 s | P1 | pendiente | Hay geometría/route engine, pero falta lógica de desviación/cooldown y evidencia con GPS en movimiento. No realizado. |
| Indicador progreso de ruta (distancia restante/ETA simple) | P1 | pendiente | Puede calcularse desde geometría/posición, pero sin validación de ruta real/GPS en movimiento queda riesgoso. No realizado. |
| Fallback visual si MapLibre falla | P1 | parcial | Ya existe recuperación visual (`MapRecovery`) para error de carga/render/tile; no se amplió. |
| Provider POI/clima real (Overpass/Foursquare/OSM/weather) | P1/P2 | bloqueado | Contratos existen (`PlacesProvider`/`WeatherProvider`), pero no hay integración real segura validada aquí. No se inventaron proveedores/datos. |
| Búsqueda por voz / selector final resultados reales en mapa | P2 | pendiente | UI de voz ya existe en otros flujos; falta integración específica al buscador de mapa y validación física. |
| Settings > Accesibilidad y flujo permisos por función | P2 | pendiente | Ajustes ya agrupan permisos; no se abrió pantalla sistema específica nueva para no tocar permisos/play disclosures sin evidencia. |
| Normalizar símbolos/íconos/labels | P2 | parcial | Se revisaron controles del mapa en S22+; la auditoría visual completa del resto de pantallas sigue pendiente. |

## Verificación ejecutada

Comandos ejecutados (WSL/Windows Gradle wrapper, JDK Android Studio JBR):

```powershell
.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.MotorcycleArtworkUiTest" --console=plain
.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.MotorcycleUiTest" --console=plain
.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.MotorcyclePhotoStoreTest" --console=plain
.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.MapSearchUiTest" --tests "com.gust4av033.appcopilotomoto.RoadRoutingUiTest" --tests "com.gust4av033.appcopilotomoto.RoadRouteEngineTest" --console=plain
.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.RoadRoutingTtlTest" --tests "com.gust4av033.appcopilotomoto.RoadRoutingUiTest" --tests "com.gust4av033.appcopilotomoto.MapSearchUiTest" --console=plain
.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.TripMapUiTest" --console=plain
.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.PlaceSearchProviderTest" --console=plain
.\gradlew.bat :app:compileFullDebugKotlin --console=plain
.\gradlew.bat :app:compileFullDebugUnitTestKotlin --console=plain
```

Resultado: PASS en los tests ejecutados. No se ejecutó suite completa de 458 tests ni lint completo en esta pasada.

## Bloqueos / validación física pendiente

- Ruta real Valhalla/OSM: requiere endpoint self-hosted HTTPS, grafo OSM, consentimiento y prueba controlada; no disponible aquí.
- GPS real en movimiento, desvío, recálculo, ETA/progreso real.
- Instrucciones habladas por casco/Bluetooth, prioridad de audio/foco/ducking.
- Resultado final real de búsqueda externa Waze/Google Maps y selector final.
- Cobertura/datos/cache OpenFreeMap y fallback visual en dispositivo real.
- Batería/temperatura/sol/brillo/guantes en S22 física.
- Contraste claro y demás pantallas a fuente 200% en dispositivo real; el mapa oscuro se revisó en S22+ a 100/200%. La sheet de Compose en Robolectric no escala igual que ventana de diálogo.

## Siguiente paso concreto

1. Agregar prueba UI/Robolectric para hoja de punto en mapa (inyectando estado/acción) y prueba de `PlaceSearchRecents`.
2. Implementar panel mínimo de maniobras usando `RoadRoutePlan.maneuvers` (solo texto/distancia de ruta calculada, sin voz).
3. Implementar desvío >120 m + cooldown 20 s sobre posición GPS fresca y ruta vigente, con tests de lógica pura.
4. Ejecutar suite completa `:app:testFullDebugUnitTest` y lint/build de variante full antes de cerrar P1.

## Seguimiento: Cockpit Medianoche

La evolución posterior a esta pasada P0 está en la [nota de Cockpit Medianoche](docs/NOTA_COCKPIT_MEDIANOCHE_2026-12-08.md). Allí quedan vinculadas las capacidades, las pantallas, los resultados de Full/Playstore y las capturas de la base y la rama de trabajo. La geometría visual del mapa se revisó físicamente; GPS en movimiento y audio de casco siguen pendientes.

### Checklist físico pendiente: Geoapify en S22+

- En Full FieldTest, autorizar el Worker explícitamente y confirmar atribución Geoapify/OpenStreetMap.
- Escribir **UES**, esperar sugerencias en vivo sin tocar **Buscar**, usar el resultado y verificar el pin/nombre en Preparar viaje; repetir con **Walmart**.
- Buscar **SIST** sin tocar **Buscar**. Si no aparece, mantener presionado un punto del mapa, elegirlo como destino y verificar que queda guardado y fijado en el mapa.
- Confirmar que revocar consentimiento bloquea consultas y que un error/cuota permite volver al mapa sin cambiar de proveedor.

## Seguimiento de búsqueda Geoapify — 2026-12-10

Se verificó rama `gust4av033-geoapify-search-pilot-normal`, basada en el commit `5851646` de `origin/feat/geoapify-search-pilot`; el worktree estaba limpio antes de empezar. No se alteraron, descartaron ni ocultaron cambios previos del piloto.

Comandos focalizados ejecutados:

```powershell
npm --prefix tools/place-search-worker test
$env:ANDROID_HOME='C:\Users\admin\AppData\Local\Android\Sdk'
.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.PlaceSearchProviderTest" --tests "com.gust4av033.appcopilotomoto.PlaceSearchDestinationTest" --tests "com.gust4av033.appcopilotomoto.MapSearchUiTest" :app:testFullFieldTestUnitTest --tests "com.gust4av033.appcopilotomoto.PlaceSearchProviderTest" --tests "com.gust4av033.appcopilotomoto.PlaceSearchDestinationTest" --tests "com.gust4av033.appcopilotomoto.MapSearchUiTest" :app:testPlaystoreDebugUnitTest --tests "com.gust4av033.appcopilotomoto.PlaceSearchProviderTest" --tests "com.gust4av033.appcopilotomoto.PlaceSearchDestinationTest" --tests "com.gust4av033.appcopilotomoto.MapSearchUiTest" :app:assemblePlaystoreDebug :app:assembleFullFieldTest --console=plain
```

Resultados finales: Worker 8/8; Full Debug, Full FieldTest y Playstore Debug 32/32 cada uno, sin fallos. `assembleFullFieldTest` y `assemblePlaystoreDebug` correctos. Se inspeccionaron los `BuildConfig.java` generados: normal/Playstore usan la URL base configurada y `geoapify_worker`, con editor apagado; Full FieldTest tiene el editor activado. Se actualizó `privacy-policy.html` en español y en el resumen para Play con el flujo de búsqueda, consentimiento específico y caché; `docs/PLAY_STORE_DECLARACIONES.md` ahora marca la transferencia para revisión de Data Safety. No se ejecutó la suite completa ni lint.

APK Full FieldTest: `app/build/outputs/apk/full/fieldTest/app-full-fieldTest.apk`. APK normal Playstore Debug: `app/build/outputs/apk/playstore/debug/app-playstore-debug.apk`. No se instaló ni abrió el FieldTest en el S22+: el dispositivo estaba en primer plano en otra app, por lo que la prueba física UES/Walmart/SIST queda pendiente y el checklist anterior es el procedimiento de verificación.

La protección del Worker se implementó solo en el árbol local y se probó con simulaciones; no se desplegó ni se creó ningún recurso Cloudflare. Antes de publicar falta desplegar/configurar el binding SQLite Durable Object y el secreto solo en Cloudflare, verificar cuota/métricas y completar la prueba física.

## Preferencia de sugerencias en la búsqueda

Inicio y Mapa usan la misma hoja. Con autorización y un proveedor compatible
se muestra «Sugerencias mientras escribís». La preferencia se guarda en el
dispositivo y conserva el valor inicial anterior para las instalaciones
existentes. Apagarla cancela la consulta automática activa y conserva el
botón Buscar, el proveedor y su autorización. Revocar la autorización
bloquea ambas formas de consulta. Los favoritos y recientes se filtran
localmente aunque la búsqueda remota esté apagada.

El selector de proveedor de Campo sigue siendo independiente. Nominatim
público conserva la búsqueda manual. Se explica en la divulgación que las
sugerencias pueden enviar una consulta parcial tras una pausa. No se
añaden permisos, efectos de voz, cambios en Viaje, burbuja o notificación.
El permiso de ubicación sigue asociado a las funciones de viaje.

Compilaron `assembleFullFieldTest` y `assemblePlaystoreDebug`. Las pruebas
focalizadas pasaron en Full Debug y Playstore Debug (54 por variante) y
Full FieldTest (45), sin fallos ni omisiones. Incluyen contraste, cancelación
de consultas automáticas y autorización independiente. Se revisó la hoja en
oscuro al 100 % y claro al 200 %. Una consulta pública de prueba («UES»)
al Worker configurado respondió HTTP 200. Sigue pendiente la revisión física
en el S22+.

## Preparar viaje

La tarjeta de ruta aparece antes de la vista previa y ofrece iniciar un viaje
para calcular con GPS. La estimación sigue siendo la duración inicial del
motor. Los gestos iniciados dentro de la vista previa se entregan al mapa.
Arrastrarlo conserva el destino. Comprobar paneo, zoom y cálculo en el S22+.
Full FieldTest compiló y pasaron 33 pruebas de Preparar viaje, Mapa y
contraste, incluida la acción de inicio explícito con fuente al 200 %.
