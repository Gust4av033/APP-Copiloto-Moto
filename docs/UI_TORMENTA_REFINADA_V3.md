# Tormenta refinada · vidrio y formas, versión 3

Base: `feature/fase-2-integrada`, `f65378dbccaade8762061616a6c44674f80f59a7`.
Trabajo: `feature/ui-storm-refined`. Continúa el checkpoint `d198476`.
Versión Android: `1.1.0-f2-glass3`, código 12.

## Cambios

Se mantiene la dirección azul tormenta. El fondo conserva luces difusas propias,
con azul más profundo y caída de luz vertical. El vidrio conserva la muestra del
fondo alineada con su posición y el modo LITE; ahora utiliza un reflejo corto y
suave en el borde superior, sin óvalo blanco sobre las etiquetas ni doble borde.
No se añaden formas decorativas, animaciones continuas ni lecturas de otras apps.

Los iconos de las filas comparten un soporte circular suave de 44 dp. Se retiran
los recuadros y bordes interiores de los iconos y el contenedor rectangular del
modo de activación. La acción principal conserva un azul legible y el botón de
Detener sigue siendo destructivo. La navegación inferior tiene separación lateral
respecto al borde del teléfono. El título protagonista usa el ancho de la tarjeta.
Las flechas, pestañas y gesto del carrusel conservan sus acciones y accesibilidad.

La fuente variable Manrope incluida tenía un peso predeterminado de 200
(ExtraLight), cargado como fuente normal. Se incluyen instancias estáticas de
400, 500, 600 y 700, generadas a partir del archivo existente, y el tema asocia cada
peso a su recurso real. Se conserva la licencia OFL existente. El texto ya no
depende del tipo de letra del teléfono ni del peso ExtraLight por defecto.

El icono vectorial conserva la moto azul y simplifica ruedas, tanque y frente
para que se distingan en tamaño pequeño. La marca aparece en el encabezado. El
icono adaptable usa fondo oscuro sólido y recurso monocromático para Android
compatible. La ventana flotante mantiene sus controles y esfera; el panel
comparte la reducción de reflejo y el borde único del material LITE.

## Validación y capturas

Resultado final: **30 pruebas aprobadas, 0 fallos, 0 errores y 0 omitidas**.

Compilan debug, release y fieldTest. Los tres APK se comprobaron como ZIP válidos
con versión `1.1.0-f2-glass3` (sufijo Campo en fieldTest). La compilación incluyó
`lintVitalRelease`, sin errores fatales. No se modificaron dependencias ni ajustes
de compilación del proyecto para adaptar el entorno local.

La regresión de UI incluye 15 pruebas de navegación y protección de Ajustes,
7 del carrusel y acceso a la acción principal, 4 de contraste y 4 de captura.
El caso añadido usa gestos verticales moderados en 320 dp y fuente al 200 %:
comprueba que se alcanza Iniciar, que deslizar no inicia el viaje y que pulsarlo
emite una sola acción y navega a Viaje. No confunde el desplazamiento horizontal
del carrusel con el desplazamiento vertical de la pantalla.

Los contrastes usan los nuevos tintes, la combinación máxima de luces y los
reflejos reales. Las instancias de fuente tienen pesos de metadatos 400, 500,
600 y 700 y no contienen eje variable. El host Compose generó doce vistas de
Inicio, Viaje y Ajustes, en ambos temas y al 100/200 % de fuente. Se revisaron
el material, bordes, iconos, etiquetas y adaptación. Son renders de la UI real
en Android JVM, no fotografías del S22+ ni mockups.

| Vista | Oscuro | Claro |
| --- | --- | --- |
| Inicio | [100 %](images/glass-v3/screens/home-night-100.png) | [100 %](images/glass-v3/screens/home-day-100.png) |
| Viaje | [100 %](images/glass-v3/screens/trip-night-100.png) | [100 %](images/glass-v3/screens/trip-day-100.png) |
| Ajustes | [100 %](images/glass-v3/screens/settings-night-100.png) | [100 %](images/glass-v3/screens/settings-day-100.png) |
| Inicio, letra grande | [200 %](images/glass-v3/screens/home-night-200.png) | [200 %](images/glass-v3/screens/home-day-200.png) |
| Acción alcanzable con letra grande | [320 dp, después de deslizar](images/glass-v3/screens/home-night-200-scrolled.png) | — |

La imagen [de la marca](images/glass-v3/brand-mark.png) representa el recurso
vectorial, no una captura Android. Las capturas `glass-v2` se conservan como
referencia de la versión anterior.

Pruebas físicas pendientes: S22+ en claro y oscuro, fuente al 200 %, TalkBack,
fluidez al desplazar Inicio/Ajustes, burbuja sobre Waze, comando con Y12 Pro y Dime
Evo y recuperación de música. Los servicios, permisos, voz y lógica de navegación
no se modifican en esta revisión visual.

## Revisión en Android Studio

```powershell
git fetch origin
git switch --track origin/feature/ui-storm-refined
```

Si la rama ya existe, usa `git switch feature/ui-storm-refined` seguido de
`git pull --ff-only`. Sincroniza Gradle y ejecuta debug o fieldTest. No mezcles
esta revisión con las ramas históricas retiradas de UI.

## Archivos de la entrega

- `AGENTS.md`
- `app/build.gradle.kts`
- `app/src/main/java/com/gust4av033/appcopilotomoto/OverlayGlassStyle.kt`
- `app/src/main/java/com/gust4av033/appcopilotomoto/presentation/CopilotApp.kt`
- `app/src/main/java/com/gust4av033/appcopilotomoto/presentation/components/GlassControls.kt`
- `app/src/main/java/com/gust4av033/appcopilotomoto/presentation/components/JourneyHero.kt`
- `app/src/main/java/com/gust4av033/appcopilotomoto/presentation/theme/CopilotPalette.kt`
- `app/src/main/java/com/gust4av033/appcopilotomoto/presentation/theme/CopilotTheme.kt`
- `app/src/main/java/com/gust4av033/appcopilotomoto/presentation/theme/Glass.kt`
- `app/src/main/res/drawable/ic_ignitor_vector.xml`
- `app/src/main/res/drawable/ic_launcher_monochrome.xml`
- `app/src/main/res/font/manrope_bold.ttf`
- `app/src/main/res/font/manrope_medium.ttf`
- `app/src/main/res/font/manrope_regular.ttf`
- `app/src/main/res/font/manrope_semibold.ttf`
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- `app/src/main/res/values/brand_colors.xml`
- `app/src/test/java/com/gust4av033/appcopilotomoto/HomeDashboardUiTest.kt`
- `app/src/test/java/com/gust4av033/appcopilotomoto/SettingsContrastTest.kt`
- `docs/UI_BASE.md`
- `docs/UI_TORMENTA_REFINADA_V3.md`
- `docs/images/glass-v3/`: marca vectorial y trece capturas Compose.

## Mi ruta con observaciones (actualización de Fase 2)

La misma tarjeta de vidrio de Inicio y Viaje muestra proveedor y campos de
navegación observados con etiquetas explícitas. Cada campo ausente se omite;
un tiempo anterior aparece con su antigüedad. La última solicitud de APP se
muestra por separado y la tarjeta aclara que la lectura no confirma destino
ni ruta activa. Se comprobaron tarjetas sintéticas de Maps y Waze a fuente
150 % en Android JVM; la comparación visual y funcional en el S22+ sigue
pendiente.

La tarjeta aclara cuándo falta el acceso interno a las notificaciones, en
lugar de atribuir la ausencia de datos al navegador. Como respaldo no vial,
presenta tiempo de sesión y distancia lineal al favorito solo con GPS preciso
y coordenadas conocidas; ambos datos se distinguen de la información observada
de Maps o Waze.

## Actualización de mapa principal · Fase 3

La pantalla Mapa usa una superficie a pantalla completa. En reposo conserva
cinco elementos sobre el mapa: estado GPS/audio, cámara, perspectiva 2D/3D,
atribución y un dock único para Mi Moto, Iniciar viaje y Ajustes. La sesión
activa conserva velocidad y Detener en el dock; con fuente al 200 % se apilan
para evitar recortes. La atribución permanece visible encima del dock.

El estado y las opciones de GPS, mapa por Internet y navegador están en el
detalle, sin efectos al abrirlo. Rumbo/Norte alternan en un botón; el modo Libre
sigue entrando por gesto y solo entonces aparecen Centrar y Ver trazo. La
temperatura solo aparece cuando el dato es usable. No se inicia GPS, micrófono,
servicio ni voz al dibujar.

Viaje ya no embebe otro mapa: conserva controles de sesión, rotula el resumen
«Último viaje» cuando existe una sesión terminada y ofrece «Ver en el mapa».
El estilo Liberty difiere POI y etiquetas secundarias de lugares hasta zoom
cercano; capas de nombres de calles y escudos no cambian.

La cobertura de UI está en `TripMapUiTest` y `MapWeatherUiTest`, con capturas
Compose diurnas/nocturnas, fuente 100/200 %, orientación vertical/horizontal y
estados de reposo/sesión. El mapa de esas capturas es un fixture identificado,
no una prueba de cartografía real; la densidad final de rótulos requiere
captura nativa con teselas y se mantiene pendiente.

## Búsqueda de lugares en el mapa principal

### Alcance
Entrada pública adicional sobre `RideMapScreen`, **sin rediseño del mapa**, sin
tocar motor de mapa/`NativeTripMap`/`MotorcycleMapModel`/cámara/estado, sin
permisos, GPS, voz/audio, notificaciones, burbuja, manifiestos, privacidad,
preferencias persistidas ni contrato de navegación, sin 3D ni dependencias.
No inicia GPS/micrófono/voz/viaje/navegación al dibujar ni al abrir; no reinicia
cámara/estado. **No** es trabajo de modelo 3D ni piezas.

### Componentes
- `R.drawable.ic_search`: lupa vectorial 24dp, mismo lenguaje `Glass`.
- `GlassIconButton` (`map_search`, 48 dp `Glass.iconButtonSize`, TalkBack,
  `Role.Button`, descripción `map_search_open`, estado visible deshabilitado; no
  solo color). Alineado con controles de mapa, **no tapa atribución/dock/controles**.
- `MapSearchSheet` (`presentation.components`): `ModalBottomSheet` adaptable
  (`imePadding`, scroll, `LITE`, `GlassPanel`), campo `map_search_field`,
  acción `map_search_submit`, borrar `map_search_clear`, cerrar `map_search_close`;
  foco/teclado gestionados; `maxLength=PlaceSearchParser.MAX_LENGTH`;
  `ImeAction.Search`. Vertical/horizontal/fuente grande claro/oscuro.

### Reutilización existente (no duplica proveedor/motor/controlador)
- Validación `PlaceSearchParser.valid` (2..160, letra/dígito, sin control).
- `CopilotActions.onPlaceSearch: (String) -> Unit` (default no-op; resto intacto).
- `state.navigationProvider` (`NavigationApp`) + `state.navigationAvailable`.
- **Despacho real** en `MainActivity`: `NavigationProvider.search(query)`
  (`WazeNavigationProvider`/`GoogleMapsNavigationProvider`, proveedor elegido;
  `waze://`/`geo:` existentes) → `startActivity(AppTarget.launchIntent)` →
  `NavigationRequestStore.recordDispatched`. **No crea proveedor ni motor.**
- **Enviado/abierto ≠ lugar encontrado ≠ ruta iniciada** (`map_search_sent` +
  `map_search_external_note`). **No inventa resultados/sugerencias/historial/
  cercanos/datos**; **no muestra lista in-app**.
- **No hay API real de resultados dentro de APP**: hoja lista para el flujo;
  nota breve localizada; no se finja búsqueda integrada.
- **Errores reales**: consulta inválida `map_search_invalid`;
  proveedor no disponible `map_search_provider_unavailable`; fallo de despacho →
  aviso, **sin fallback silencioso**; nada inferido.

### Viaje en movimiento
`moving = tripActive && !stopped` (mismo `RideUiPhase`, `speed != null`, `< 3`).
**No infiere “detenido” si velocidad ausente/vencida.** Botón deshabilitado +
hoja cerrada + `map_search_moving` + envío bloqueado (`canSubmit`); **no teclado
que distraiga**; patrón previo (`stopped`, cierre automático).
**GPS no se activa.**

### Strings / estado / rendimiento
Cadenas localizables `map_search_*`; espaciado 4dp; `GlassMode.LITE`; sin
`shadowElevation`, sin valores sueltos, sin colores/radios/alphas/tamaños nuevos
salvo reusar `Glass`; **nada por frame**; sin animación continua; sin desenfocar
controles; `searchOpen` `rememberSaveable`; sin per-frame; sin permisos.

### Efecto en otras superficies
**Inicio, Viaje, burbuja y notificación no cambian**; voz/audio/GPS/micrófono/
navegación no se disparan por esto; **Mi Moto intacta**; no hay fallback nuevo.
No cambia `LAST`/`POST_NOTIFICATIONS`/firma/Gradle. Deuda visual: verificación
nativa con teselas/TalkBack/200 %/horizontal pendiente en dispositivo.

### Pruebas
`MapSearchUiTest` (8, renderizador de prueba identificado, **no captura nativa**):
botón abre/cierra preservando mapa; válido→despacha `trim` + "enviado…no
confirma"; inválido bloquea + error; proveedor no disponible; borrar; protección
en movimiento; fuente 200 % vertical + horizontal. Dirigidas `TripMapUiTest`,
`MapWeatherUiTest`, `MapSearchUiTest`, `SettingsContrastTest`; compilación.
No suite completa.
