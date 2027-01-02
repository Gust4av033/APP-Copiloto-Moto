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

## Apariencia por pieza · 10 de diciembre de 2026

Mi Moto → Editar Mi Moto → Apariencia usa un editor común para Hero Ignitor 125,
Honda Dio 110 y Yamaha YZF-R3; el resto conserva carrocería/acento. En la R3 se
pintan por separado carenado frontal, laterales, tanque y cola, sin teñir
ruedas, motor, cúpula, luces ni escape. Fondo y panel reutilizan
`CopilotBackdrop`/`GlassPanel`, fuente y controles vigentes; nuevos tokens
exclusivos en `Glass`, sin cambios de dependencias ni del material de burbuja.
La moto queda fija, con contorno de doble contraste y etiqueta de pieza; nombres,
paleta y selector HSV se desplazan debajo. Las áreas táctiles son de al menos
48 dp, y el selector dispone también de sliders accesibles. No hay animaciones
continuas, captura de pantalla, desenfoque de controles ni `shadowElevation`.

En fuente grande, Restaurar ocupa el ancho disponible y Deshacer/Guardar se
ubican juntos para evitar elipsis. En horizontal se usan dos columnas. Cancelar
no persiste; guardar espera la confirmación del repositorio. UI sin efectos de
voz, audio, permisos o navegación. Se revisaron capturas reales de Compose, en
claro/oscuro, 100/200 %, horizontal y selector visual, además del antes/después
de la R3 con laterales rojo, tanque blanco y cola negra. Full FieldTest compila y
la suite focalizada pasa, incluido `SettingsContrastTest` (un caso exclusivo de
Play se omite en Full; 124 de 125 pruebas focalizadas pasan). La prueba física
en S22+ queda pendiente, incluida la búsqueda «R3», la independencia de sus
cuatro piezas y la conservación de los colores de Hero al cambiar de modelo.
Contrato, capturas, ejemplo de próximo modelo y trazabilidad en
[Mi Moto catálogo](NOTA_FASE_3_MI_MOTO_CATALOGO_2026-12-01.md#editor-de-pintura-por-pieza--10-de-diciembre-de-2026).


## Evolución Midnight Cockpit 2 (rama de diseño, no release)

Ver [MIDNIGHT_COCKPIT_2_OPEN_UI.md](MIDNIGHT_COCKPIT_2_OPEN_UI.md) para la referencia de base,
patrones seleccionados, cambios de composición y protocolo de capturas antes/después. Los criterios
de contraste, comportamiento en conducción y compatibilidad de la burbuja se conservan.


## Ruta local en vivo y destino compartido

Preparar viaje, Mapa y el resumen de ruta distinguen estimación inicial,
llegada estimada, GPS sin posición fiable y recálculo. Burbuja y notificación
usan el estado breve, con degradación cuando vence el GPS. El diálogo de
destino compartido usa los controles del tema. Una dirección abre la hoja
existente con el campo editable y exige búsqueda manual. Los estados y la
prueba física están en [el plan de navegación](NAVEGACION_PROPIA_PLAN.md#eta-local-en-vivo-y-destinos-recibidos).

El mapa mantiene el dibujo de la ruta local durante la sesión y retira la ETA
si el GPS pierde calidad. Inicio y Preparar viaje presentan estimaciones viales.
La llegada confirmada usa el mismo cierre visible que la cancelación manual.


Campo muestra el modelo experimental en Ajustes, Navegación y Destinos,
Integraciones. La tarjeta usa los controles del tema para descargar,
pausar y retomar. El estado de instalación diferencia descargas
incompletas, verificación, falta de espacio y errores de conexión.
Iniciar viaje pausa la descarga y evita competir con mapa y audio.


La tarjeta compacta de Mapa prioriza la hora estimada de llegada y
presenta minutos y distancia vial en una segunda línea. El mismo panel
presenta cálculo, pérdida de certeza GPS y recálculo con texto. Conserva
la geometría y usa el vidrio LITE sin animaciones continuas ni controles
que distraigan durante la marcha.

## Prueba de Detener en horizontal

La rama `test/ui-viaje-material3` aplica el patrón de diseño adaptable de
Material 3 a los controles de sesión. El ancho disponible determina cuándo
agrupar acciones y estado. Se reutilizan el tema Tormenta, los controles de
sesión y sus áreas táctiles. [Guía de diseño adaptable](https://developer.android.com/develop/adaptive-apps/guides/use-window-size-classes).

| Capacidad | UI | Prueba |
| --- | --- | --- |
| Detener desde Mapa | Durante una sesión, el mapa ocupa toda la ventana horizontal. Velocidad y Detener flotan abajo con un ancho de hasta 336 dp. La atribución y los controles se mantienen por encima del panel. | `TripMapUiTest` comprueba tamaño, posición y acceso al navegador en claro y oscuro con fuente al 100 % y 200 %. |
| Detener desde Viaje | En una tarjeta ancha, el botón destructivo se coloca junto al estado de sesión y se ajusta al texto hasta 208 dp. | `TripMapUiTest.wideTripPlacesStopBesideSessionStatusAtLargeTextSize` verifica el botón y el evento de parada al 200 %. |

Los controles siguen enviando los mismos eventos del estado compartido.
El ajuste de tamaño se limita a Mapa y Viaje, así que burbuja, notificación,
permisos, comandos y feedback de voz conservan su comportamiento.

Full Debug compila y supera 43 pruebas focalizadas, incluido
`SettingsContrastTest`. Se revisaron capturas de Compose en horizontal, en
claro y oscuro al 100 % y 200 %. Las capturas de Mapa usan el renderizador de
prueba identificado en pantalla.

Prueba física pendiente en el S22+: girar el teléfono con la sesión activa,
comprobar que el mapa y el navegador siguen accesibles, y verificar la parada
intencionada y la recuperación del audio.

## Prueba de temas y panel de voz en Inicio

`test/ui-temas-copiloto` parte de `fix/prepare-trip-route-ui` en `7c3b2fb`
e incorpora el ajuste horizontal de Detener. El flujo Preparar viaje,
la ruta local y el ETA siguen usando el estado de esa base.

| Capacidad | UI | Verificación |
| --- | --- | --- |
| Color de la app | Ajustes → Casco → Apariencia ofrece Neutro, Verde, Azul, Naranja, Rojo y Gris. Neutro es la opción inicial. El color se guarda en el teléfono y respeta el claro u oscuro del sistema. | `SettingsContrastTest` cubre las seis paletas y `HomeDashboardUiTest` comprueba la selección y el cambio de aspecto. |
| Atajos | Inicio muestra la pestaña activa en una cápsula y conserva los cinco destinos. | `HomeDashboardUiTest` comprueba los destinos y la barra con fuente al 200 %. |
| Hablar con el copiloto | Inicio abre un panel propio con halo estático y estado de voz. La orden corta usa los permisos por función. Durante el viaje, el panel envía la orden manual al servicio activo cuando está listo. | `HomeDashboardUiTest` cubre apertura sin captura, pulsación explícita, bloqueo con audio ocupado, cierre de la orden corta y vista al 200 %. |

El tema colorea el vidrio LITE y la acción principal de la burbuja nativa.
La burbuja y la notificación mantienen sus textos y estados, y el panel
nuevo se presenta solo en Inicio. La orden corta iniciada desde el panel se
cancela al cerrarlo o al salir de APP. Durante una sesión de viaje el
servicio sigue gestionando la orden, el audio y el navegador.

Full Debug compiló y pasaron las 61 pruebas de Inicio, contraste, Preparar
viaje, Mapa y ruta local. Se revisaron las seis paletas en Inicio, el panel
de voz oscuro y las vistas claras de Inicio y del panel con fuente al 200 %.

Queda pendiente comprobar en el S22+ el permiso por función, la escucha con
casco, la recuperación de música y el contraste de la burbuja sobre Waze.

### Respuesta hablada del panel de Inicio

En `fix/busqueda-voz-y-pausa`, una orden corta de Inicio conserva su respuesta
escrita y la lee después de cerrar la captura. El panel muestra el estado
de voz y permite silenciar la lectura. Cerrar el panel o salir de APP
cancela esa lectura. La pausa que inició APP se conserva hasta cerrar
el turno, respetando la pausa solicitada y las búsquedas musicales enviadas.

Durante un viaje, las consultas usan la ruta de voz del servicio y los
controles de reproducción anuncian el despacho o el fallo de la orden.
Los fallos de síntesis quedan visibles en el resultado. La burbuja y la
notificación siguen observando las fases del servicio. Se reutiliza el motor
de voz de Android con una voz en español instalada para uso sin conexión y
los permisos existentes.

Pasaron 65 pruebas focalizadas en Full Debug, incluido el contraste. La
regresión de UI cubre voz en curso, Silenciar respuesta y conservación del
texto. En el teléfono queda por verificar la salida por el casco,
la voz instalada en español y la recuperación de música después de la locución.


En voz y pausa, Mapa y Viaje muestran la próxima indicación de Valhalla
con una distancia proyectada sobre la ruta y GPS vigente. Cuando falta
una posición fiable retiran la indicación y conservan el trazado. La
burbuja identifica la ruta propia y mantiene la observación de Waze o
Maps diferenciada. Una consulta explícita habla la indicación mediante
el ciclo de audio de órdenes. No modifica permisos ni notificación
de acceso ni activa narración automática.
