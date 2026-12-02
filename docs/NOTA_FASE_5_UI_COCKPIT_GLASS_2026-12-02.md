# Fase 5 · Comandos y Ajustes

Fecha: 2026-12-02
Rama: `feature/ui-cockpit-glass`
Base: Fase 4 (`9643fc3`)

## Objetivo

Cerrar el rediseño Cockpit Glass en Comandos y en las subpantallas de Ajustes
sin alterar el grafo de secciones, los textos, los permisos por función ni las
acciones que ya exponía la app.

## Entregado

- `CommandsScreen` usa `CockpitTextField` para la búsqueda del catálogo y
  mantiene el límite de 100 caracteres, el filtro por `MinimalIntentRouter` y
  los bloques de 20 resultados.
- Las coincidencias del catálogo y los estados vacío/sin coincidencia pasan a
  `CockpitNotice`, con iconografía vectorial y sin texto de producto nuevo.
- Ajustes conserva `SettingsSection`, `visibleFor()`, `userSections`, el orden
  de las tres categorías y las rutas anidadas con “Volver a …”.
- Los avisos generales de cambios en pausa y el aviso de configuración usan
  `CockpitNotice` con tono semántico.
- Mi equipo: casco seleccionado en `CockpitStatusPill`; pérdida de selección,
  permiso faltante y error de lectura como avisos diferenciados.
- Permisos: cada permiso muestra su estado con pill activa o inactiva, sin
  depender solo del color; se conserva el botón único de permisos de Android.
- Llamadas: el contacto fijo y los mensajes del flujo usan avisos del kit.
- Burbuja: el mensaje observado se muestra como aviso informativo.
- El saludo opcional usa `CockpitTextField` sin cambiar el filtro de nombre, la
  longitud máxima ni la persistencia local.
- Ayuda básica: introducción y estado en pausa usan el mismo lenguaje de avisos.
- No se añadieron permisos, activaciones de micrófono, GPS o audio, ni llamadas
  al servicio al dibujar o navegar.

## Pruebas

```powershell
./gradlew compileFullDebugKotlin
./gradlew testFullDebugUnitTest --tests "*SettingsNavigationUiTest" `
  --tests "*SettingsContrastTest" --tests "*SettingsAccessTest" `
  --tests "*CockpitControlsUiTest"
./gradlew testFullDebugUnitTest assembleFullDebug
```

Resultado: compilación correcta; las suites de Ajustes, contraste, acceso y kit
en verde; suite completa con 371 pruebas, 0 fallos y 2 omitidas por variante de
compilación. Las capturas de Ajustes se regeneraron en
`app/build/reports/settings-ui/` en día/noche y texto al 100/150/200 %.

## Pruebas físicas pendientes

- Recorrer Inicio → Ajustes → cada categoría y volver con “Volver a …” en un
  dispositivo, con texto al 200 % y en tema claro/oscuro.
- Verificar que los interruptores de burbuja, GPS, mapa en línea, Waze y permisos
  mantienen su semántica de switch y no disparan micrófono ni sesión al tocarlos
  o al abrir la pantalla.
- Revisar con un casco Bluetooth real que la selección y la pérdida de selección
  se distinguen sin depender del color.
- Comprobar que el saludo opcional sigue guardándose solo en este dispositivo y
  que el nombre no aparece en diagnósticos.
- Revisar contraste y objetivos táctiles en S22+ / Y12 Pro con sol directo,
  incluida la pantalla de permisos y la ayuda básica.

## Fuera de alcance

- Las pruebas de audio, GPS, Bluetooth y llamadas reales no se ejecutan en JVM.
- `MapWeatherUiTest` y `RideUiPhaseTest` no existen en esta baseline; no se
  crean pantallas ni pruebas ficticias para ellas.
