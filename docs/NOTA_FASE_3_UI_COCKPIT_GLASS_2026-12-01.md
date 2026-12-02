# Fase 1 · Kit Cockpit Glass

Fecha: 2026-12-01
Baseline: `c0b10ad` (`fix(fase-3): stabilize trip startup and camera modes`)
Rama: `feature/ui-cockpit-glass`

## Objetivo

Crear el kit visual compartido y sanear el shell sin migrar todavía las pantallas
de contenido. Las fases 2 a 5 consumen estos componentes.

## Entregado

### Tokens y tipografía

- `presentation/theme/Glass.kt`: margen de pantalla 16 dp, separación de sección
  16 dp, separación de tarjeta 12 dp, padding interno 16 dp, radio pill 999 dp,
  altura mínima de tile 112 dp, chip/segmento 48 dp, botón de stepper 48 dp,
  campo 56 dp y asa de hoja 36 × 4 dp.
- `presentation/theme/CopilotTheme.kt`: `CockpitType` con roles eyebrow,
  valor métrico, unidad, título y subtítulo de tile. Sin colores nuevos.

### Componentes nuevos

- `presentation/components/CockpitControls.kt`
  - `CockpitScreenHeader` con acción adaptable a texto grande o ancho reducido.
  - `CockpitPillAction` de 48 dp mínimo.
  - `CockpitSectionHeader`.
  - `CockpitChipSelector` simple y múltiple, con check y `stateDescription`.
  - `CockpitSegmentedSelector` con caída a chips en texto grande.
  - `CockpitStepperField` con límites y presets.
  - `CockpitNumericInput` con colores de vidrio y solo dígitos.
  - `CockpitNumberPad` y `CockpitBottomSheet` para la fase de Mi Moto.
  - `CockpitNotice` y `CockpitStatusPill`.
- `presentation/components/CockpitTiles.kt`
  - `CockpitMetricTile`.
  - `CockpitActionTile` sobre `GlassPanel`.
  - `CockpitActionGrid` de 2 columnas que pasa a 1 columna con texto grande o
    ancho menor de 320 dp, sin `LazyVerticalGrid` anidado.
  - `CockpitKeyValueRow`.

### Evolución compatible

- `ActionButton` acepta `modifier` y `fillWidth`, conservando sus llamadas.
- `SectionCard` usa padding y separación del kit.
- `ToggleSettingRow` acepta descripción opcional.
- `ExpandableSectionCard` tiene cabecera táctil de 56 dp mínimo.
- `IconTile` acepta tamaño y tinte opcionales.

### Shell

- Inicio queda solo con el dock del mapa; se elimina la barra de navegación
  duplicada. Viaje y Ajustes conservan la barra principal.
- Cabecera de pantalla con `CockpitScreenHeader` y los mismos textos.
- Banner de sesión activa sobre `GlassPanel`, sin `Surface` plano.
- Padding de contenido al contrato de 16 dp.

### Recursos

- Strings `cockpit_*` en `ui_strings.xml`.
- Vectores `ic_check`, `ic_add`, `ic_remove`, `ic_close`,
  `ic_keypad_backspace` e `ic_search`.

## Pruebas ejecutadas

```powershell
./gradlew compileFullDebugKotlin
./gradlew testFullDebugUnitTest --tests "*CockpitControlsUiTest" --tests "*SettingsContrastTest"
./gradlew testFullDebugUnitTest --tests "*MotorcycleUiTest" --tests "*HomeDashboardUiTest" `
  --tests "*SettingsNavigationUiTest" --tests "*VisualGlassCaptureTest"
```

Resultado: compilación correcta y suites indicadas en verde. Las capturas de
`MotorcycleUiTest` se generan en `build/reports/mi-moto/`.

Nota: `MotorcycleUiTest.capture` dependía de `motorcycle_home_hint`, un texto que
Inicio ya no renderiza desde el rediseño del mapa. La captura ahora navega con el
dock real `home_map_dock_motorcycle`; no cambia comportamiento de producto.

## Pruebas físicas pendientes

- Recorrer Inicio, Viaje, Ajustes y Mi Moto en teléfono real con texto al 200 %.
- Confirmar que abrir hojas y tocar chips no activa micrófono, GPS ni audio.
- Revisar contraste y vidrio en oscuro, claro y con brillo bajo.
- Comprobar que el dock de Inicio conserva objetivos táctiles de 48 dp.

## Fuera de alcance

No se migran Inicio, Mi Moto, Viaje, Comandos ni Ajustes. No se elimina
`HomeDashboardPager` ni `upcomingModules`; se decidirá en las fases 2 y 3.
