# Fase 2 · Inicio y pantallas del copiloto

Fecha: 2026-12-02
Rama: `feature/ui-cockpit-glass`
Base: Fase 1 (`3e07d45`)

## Objetivo

Aplicar el kit Cockpit Glass al Inicio con mapa a pantalla completa y a las
pantallas que comparten el estado del copiloto, sin cambiar reglas del servicio,
permisos, audio ni navegación.

## Entregado

### Inicio

- El mapa sigue siendo la pantalla principal; GPS apagado, no disponible o sin
  fix conserva su estado vacío honesto.
- Estado del copiloto reemplaza texto plano por `CockpitStatusPill` para GPS,
  sesión y audio. No consulta ni activa nada al dibujarse.
- La hoja de estado usa `CockpitBottomSheet`, pills, `CockpitNotice` y
  `CockpitActionGrid`.
- Acciones de la hoja conservan navegación y permiso existentes: Ajustes,
  Comandos, Ayuda y permisos de Android.
- El dock del mapa mantiene los tags `home_map_dock_motorcycle`,
  `home_map_dock_trip` y `home_map_dock_settings`, y conserva el bloqueo del
  viaje cuando falta la selección del casco.

### Viaje y resumen

- `JourneyHero` usa eyebrow, título, pill de modo y avisos del kit. Sigue
  mostrando solo estado observado; no inicia micrófono ni GPS.
- Métricas de la sección de desarrollador pasan a `CockpitMetricTile`.
- Acciones de comparación y detalle pasan de `TextButton` a
  `CockpitPillAction`, con objetivos de 48 dp.
- Avisos de saludo y selección de audio usan `CockpitNotice` con tono semántico.

### Tipografía y accesibilidad

- `CockpitType.ScreenTitle` centraliza el título Manrope Bold.
- Los tiles de acción exponen rol de botón y estado deshabilitado.
- Los textos siguen viniendo de recursos; no se agregaron cadenas literales de
  producto.

## Pruebas

```powershell
./gradlew compileFullDebugKotlin
./gradlew testFullDebugUnitTest --tests "*HomeDashboardUiTest" `
  --tests "*VisualGlassCaptureTest" --tests "*CockpitControlsUiTest"
```

Resultado: compilación correcta y pruebas en verde. Las capturas se generan en
`app/build/reports/glass-v2/`.

## Pruebas físicas pendientes

- Abrir la hoja de estado y recorrer Inicio con texto al 200 %.
- Confirmar que abrir la hoja o tocar pills no activa micrófono, GPS ni viaje.
- Revisar contraste del dock, pills y hoja en oscuro, claro y brillo bajo.

## Fuera de alcance

- No se modifica Mi Moto, mapa de viaje, Comandos ni Ajustes; corresponden a las
  fases 3, 4 y 5.
- `HomeDashboardPager` sigue sin uso visible; su retiro se decide al cerrar las
  pantallas de contenido.
