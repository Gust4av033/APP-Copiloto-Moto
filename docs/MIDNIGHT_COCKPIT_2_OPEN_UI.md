# Midnight Cockpit 2 — rediseño de presentación

Fecha: 2026-12-28. Rama: `feature/midnight-cockpit-2-open-ui`.
Base exacta: `d7434bdcf92a564b13a64e6fc53e504fdc995829` (`codex/moto-paint-parts`).
La base contiene los cambios de Geoapify y Mi Moto por piezas: está un commit por delante
de `gust4av033-geoapify-search-pilot-normal` y tres por delante de `main`, sin commits por detrás.

## Referencias, no dependencias

Consultados AI.md, guides/index.json y las cinco guías DESIGN.md de 21ar/open-ui.
Se inspeccionaron las imágenes iniciales archivadas; no se reprodujeron los vídeos completos.
No se incorporó código, grabaciones, ilustraciones ni otros recursos externos.

| Guía | Observación de la guía | Adaptación original |
|---|---|---|
| [1552325629](https://github.com/21ar/open-ui/blob/main/guides/references/1552325629/DESIGN.md) | Panel anclado, contexto persistente | Resumen de ruta jerárquico y cabecera fija en búsqueda; no se añaden maniobras ni datos no disponibles. |
| [1334528278](https://github.com/21ar/open-ui/blob/main/guides/references/1334528278/DESIGN.md) | Representación visible de asistente | Indicador geométrico APP con estados discretos, no volumen simulado, sin movimiento continuo. |
| [1641945550](https://github.com/21ar/open-ui/blob/main/guides/references/1641945550/DESIGN.md) | Ancla visual y selección persistente | Moto y modelo en una superficie protagonista; se conservan selección y edición por piezas existentes. |
| [1812461573](https://github.com/21ar/open-ui/blob/main/guides/references/1812461573/DESIGN.md) | Panel con opciones y acción explícita | Búsqueda con cabecera fija y resultados claros, sin agregar reportes o acciones de conducción. |
| [1961521810](https://github.com/21ar/open-ui/blob/main/guides/references/1961521810/DESIGN.md) | Diferenciación de carga y métrica | Cifras tabulares y datos existentes en clima y resumen de viaje; ausencia y vigencia siguen visibles. |

## Alcance y decisiones

- Inicio: un solo panel con estado, acción de sesión y búsqueda, prioridad diferente en sesión activa.
- Viaje: mismo indicador de estado, acciones y modo; resumen métrico adaptable. No se cambia política de Detener.
- Mapa: resumen de ruta más legible; no se cambia cámara, geometría de mapa, comportamiento del navegador,
  restricciones por movimiento, consentimiento o cálculo. El panel de búsqueda mantiene cierre y título
  independientes del desplazamiento, y el resultado mantiene acción de selección explícita.
- Mi Moto: modelo e ilustración propios protagonistas, sin panel duplicado; módulos a una columna con fuente grande,
  hojas con cabecera y editor existente. No se modifican catálogo, repositorio, geometría SVG, ni draft de colores.
- Ajustes: lista agrupada, filas táctiles, jerarquía de encabezados y contenido para submenús. Los destinos existentes se conservan.
- Clima: temperatura protagonista y previsión por filas. Comandos, diagnósticos, preparación, diálogos de configuración
  y formularios heredan cabecera, tipografía, paneles y botones compartidos; no todos fueron rediseñados individualmente.
- Reposo: fondo de vidrio propio, resplandor dentro del recorte del panel y expansión breve de sección (Compose respeta la escala de animación).
- Viaje: LocalCockpitTravel se obtiene de tripActive; no crea bitmap de fondo ni utiliza backdrop FULL, no aplica escala
  por pulsación ni animación de expansión. Indicador estático. Burbuja nativa sigue con su LITE y paleta existente.
- No se incluyen dependencias, permisos, recursos de terceros, cambios de servicios, adaptadores, motor de ruta, ni bases de datos.

## Verificación

Se comprobó la estructura de los archivos Kotlin modificados y el script bash; eso no sustituye compilar.
El entorno remoto usado para editar no tiene SDK Android, emulador ni checkout local completo.
Las pruebas y capturas Android se deben ejecutar en GitHub Actions o Android Studio. No hay capturas nuevas
verificadas ni resultados físicos al preparar esta nota.

Se añadió `MidnightCockpitCaptureTest`: usa la misma fixture offline en ambos commits, con mapa de prueba
etiquetado (no cartografía real), día/noche, fuente 100/200 %, reposo/viaje, vertical/horizontal.
El test comprueba que el dibujo no inicia GPS, micrófono, sesión o búsqueda. Las PNG se guardan en
`app/build/reports/midnight-cockpit`. El script `tools/ui-comparison/compare.sh` usa un worktree temporal
del commit base y copia exclusivamente el test de captura; guarda antes/después en
`app/build/reports/midnight-comparison`. Necesita Git Bash/WSL o Linux, SDK 36 y las dependencias Gradle.

Pruebas de regresión: HomeDashboardUiTest (incluye nueva aserción sobre parada y búsqueda bloqueada),
SettingsContrastTest, SettingsNavigationUiTest, TripMapUiTest, MapSearchUiTest, MapWeatherUiTest,
MotorcycleUiTest, MotorcyclePaintEditorUiTest, y restantes pruebas Full/Playstore existentes.
Validación pendiente: capturas inspeccionadas, contraste real, accesibilidad, gestos, teclado y fuente 200 %,
S22+ al sol con guantes y casco Y12; no declarar release hasta completar.
