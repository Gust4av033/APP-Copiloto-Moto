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
| Búsqueda: faltaban Casa/Trabajo/recientes/categorías y etiqueta de resultados propios | P0 | validado (UI) | `MapSearchSheet` muestra Casa/Trabajo guardados, recientes locales (solo dispositivo), categorías, y “Resultados propios de APP”. Nominatim público conserva submit explícito; sugerencias con debounce solo se habilitan para un endpoint alternativo compatible. Se preservan consentimiento separado, cancelación y descarte de respuestas tardías. `MapSearchUiTest` + `PlaceSearchProviderTest` PASS. |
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
