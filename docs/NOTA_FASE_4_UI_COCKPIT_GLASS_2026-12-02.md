# Fase 4 · Viaje y mapa

Fecha: 2026-12-02
Rama: `feature/ui-cockpit-glass`
Base: Fase 3 (`42041f7`)

## Objetivo

Aplicar Cockpit Glass a la sesión de viaje, al mapa y a las tarjetas de contexto
sin cambiar GPS, audio, consentimiento de red ni el significado de los datos
observados.

## Entregado

- `TripMapCard` muestra el estado de la sesión con `CockpitStatusPill` y las
  métricas con tipografía `CockpitType`. La duración, distancia y velocidad
  conservan exactamente sus cálculos y siguen ocultando datos vencidos.
- Las carencias de GPS pasan a `CockpitNotice` con tono semántico: aviso para
  GPS apagado/no disponible, información mientras se espera una posición y
  aviso explícito cuando solo hay una última posición observada.
- La última posición nunca se presenta como ubicación en vivo; el renderizador
  de prueba y la atribución del mapa se mantienen.
- `TripNavigationCard` usa pills para la fuente observada y avisos para datos
  ausentes, lecturas antiguas y búsquedas no confirmadas. Se conserva la
  distinción entre solicitud despachada y ruta confirmada.
- `TripDestinationCard` destaca el destino propio y las coordenadas faltantes
  con avisos, sin cambiar los destinos ni los permisos.
- `TripMapCameraControls` usa `CockpitSegmentedSelector` y conserva los tags
  `trip_map_camera_FOLLOW_HEADING`, `trip_map_camera_NORTH_UP` y
  `trip_map_camera_FREE`, el estado seleccionado y el fallback a chips con texto
  grande.
- `CockpitOption` admite un `testTag` opcional para que otros consumidores del
  kit conserven contratos de UI existentes sin duplicar selectores.
- No se agregó ninguna animación continua ni se activan GPS, micrófono, sesión o
  red al dibujar la pantalla.

## Pruebas

```powershell
./gradlew compileFullDebugKotlin
./gradlew testFullDebugUnitTest --tests "*TripMapUiTest" `
  --tests "*TripMapPolicyTest" --tests "*TripMapSessionTest" `
  --tests "*HomeDashboardUiTest"
```

Resultado: compilación correcta y suites en verde. Las capturas se generan en
`app/build/reports/trip-map/` para noche/día y texto al 100/200 %.

## Cobertura no disponible en esta baseline

`MapWeatherUiTest` y `RideUiPhaseTest` pertenecen a una línea histórica que
incluía clima y fases de conducción, pero esos componentes no existen en la
baseline actual (`1.2.1-rc1`). No se crean pruebas ficticias para pantallas
inexistentes; la cobertura de mapa y viaje se realiza con `TripMapUiTest`,
`TripMapPolicyTest`, `TripMapSessionTest` y `HomeDashboardUiTest`.

## Pruebas físicas pendientes

- Recorrer Viaje con GPS real y confirmar que el selector Rumbo/Norte/Libre
  mantiene el rumbo solo con evidencia reciente y precisa.
- Revisar en dispositivo que la última posición se distingue de una posición en
  vivo y que no se muestra velocidad vencida.
- Confirmar que abrir Viaje, el mapa o sus avisos no activa micrófono ni inicia
  una sesión.
- Revisar contraste, atribución y controles del mapa con texto al 200 %, en
  oscuro, claro y con la moto en movimiento.
- Probar con Waze/Maps reales que una solicitud despachada no se presenta como
  ruta confirmada.
