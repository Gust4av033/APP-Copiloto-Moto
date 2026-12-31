# Camino hacia navegación propia de APP

## Prioridad vigente para el copiloto IA

El 29-12-2026 el propietario pidió desarrollar el motor de navegación propia
antes de integrar el modelo al viaje. Se conserva MapLibre para mostrar el
mapa y se evalúa Valhalla con OpenStreetMap para el cálculo vial. La visión de
APP mantiene los datos del viaje en el dispositivo. El objetivo para uso en
viaje es un motor con grafo regional en el teléfono. La prueba de escritorio
sirve para validar el grafo y el contrato antes de integrar Android.

1. Construir y probar el grafo de El Salvador con rutas públicas, perfil de
   motocicleta y maniobras en español. Medir cobertura y validar que el
   adaptador de APP acepte la respuesta real.
2. Verificar un motor Android que abra el grafo local, con instalación y
   actualización explícitas del mapa vial. Validar tamaño, compatibilidad
   ARM64, rendimiento, cancelación y recálculo sin red en el S22+.
3. Calcular progreso sobre la ruta a partir de GPS permitido y vigente,
   siguiente maniobra, distancia y tiempo restantes estimados, y desvío.
   Si la posición encaja en varias calles o pierde precisión, expresar
   incertidumbre y esperar nueva evidencia antes de recalcular.
4. Exponer al copiloto un resumen acotado con estado, procedencia, captura
   monotónica, confianza, vigencia e indicador de simulación. Separar distancia
   lineal, progreso sobre la ruta y observaciones de navegadores externos.
   Conservar el Waze/Maps al frente si el usuario navega ahí.
5. Conectar el modelo local solo después de verificar el contexto en escenarios
   reales, incluidos GPS denegado, ruta vencida y desvío. Tráfico, cierres y
   clima solo entran si hay una fuente habilitada y observación reciente.

El diagnóstico de cobertura usará puntos públicos y no necesita coordenadas
de viaje ni nuevos permisos. Para el uso diario, calcular una ruta no confirma
que el conductor vaya sobre ella. El grafo OSM aporta calles, geometría y
restricciones registradas, pero no constituye una fuente de tráfico en vivo.
[API de rutas de Valhalla](https://valhalla.github.io/valhalla/api/route/api-reference/)
[Map matching en Valhalla](https://github.com/valhalla/valhalla/blob/master/docs/docs/api/map-matching.md)

### Laboratorio Valhalla en Windows

`tools/valhalla/local_route_probe.py` fija `pyvalhalla==3.6.3` y construye un
grafo en un directorio nuevo mediante `valhalla_build_tiles`. Prueba ida y vuelta
con puntos públicos de San Salvador y comprueba que los tramos devueltos
conserven el perfil de motocicleta. La descarga del extracto es independiente
del cálculo. El programa llama al motor dentro de su propio proceso.
[Instalación oficial de Valhalla](https://valhalla.github.io/valhalla/start/installation/)
[Extracto de El Salvador, Geofabrik](https://download.geofabrik.de/central-america/el-salvador.html)

El candidato Android `io.github.rallista:valhalla-mobile:0.6.2` publica un AAR
con `minSdk 24` y bibliotecas para ARM64, ARM de 32 bits, x86 y x86-64.
Expone cálculo y map matching sin red con teselas locales. Su etiqueta
`0.6.2` fija el componente Valhalla en la revisión
`e2f017b16080f49203de245a211b09efab09cf72` (3.6.3). Por eso la receta fija la
misma versión para construir el grafo, aunque falta verificar su carga con el
AAR en el dispositivo. Los segmentos de carga de sus bibliotecas ARM64 y
x86-64 están alineados a 16 KB. Al integrarlo, comprobar también el APK
resultante y la ejecución en Android.
[Publicación Android en Maven Central](https://central.sonatype.com/artifact/io.github.rallista/valhalla-mobile/0.6.2)
[Fuente Android etiquetada](https://github.com/Rallista/valhalla-mobile/tree/0.6.2)
[Revisión de Valhalla](https://github.com/valhalla/valhalla/commit/e2f017b16080f49203de245a211b09efab09cf72)
[Comprobación de alineación en Android](https://developer.android.com/guide/practices/page-sizes)

El extracto del 28-12-2026 usado para la prueba pesa 35 308 226 bytes. Su
SHA-256 es `2ce5a5bc081673e842e333ecd557f37562a69dbf7e7c8184c74531f36cd1fd1e`.
Datos de OpenStreetMap, © OpenStreetMap contributors, ODbL.
[Atribución y licencia OSM](https://www.openstreetmap.org/copyright)

En Windows, Valhalla 3.6.3 produjo 57 teselas viales que ocupan 46 994 368 bytes
sin empaquetar. Las pruebas usaron puntos públicos de San Salvador.

| Sentido | Distancia vial | Tiempo estimado del motor | Maniobras | Aristas en el replay |
| --- | --- | --- | ---: | ---: |
| Este | 3,474 km | 265 s | 4 | 78 |
| Oeste | 6,635 km | 460 s | 8 | 141 |

La respuesta contiene geometría vial y maniobras en español. El replay usa
la geometría que calculó el motor y devuelve aristas con nombres de calles.
Se guarda como `isSimulated: true`; no es evidencia de GPS en circulación.
La estimación usa el grafo y el perfil vial. Falta validar sentidos,
restricciones y precisión del progreso en campo.

Para reproducir con el extracto validado en un directorio nuevo:

```powershell
uv run --script tools/valhalla/local_route_probe.py $pbf $sha256 $probeDir
$env:COPILOTO_VALHALLA_PROBE_DIR = $probeDir
.\gradlew.bat :app:testFullDebugUnitTest --rerun --tests '*ValhallaLocalProbeTest' :app:testPlaystoreDebugUnitTest --rerun --tests '*ValhallaLocalProbeTest'
```

`ValhallaLocalProbeTest` comprueba que el decodificador real de APP acepte las
respuestas y conserve geometría, tiempos y maniobras. Pasaron 17 casos por
variante en Full Debug y Playstore Debug, sin omisiones ni fallos, incluidos
el caso real con Valhalla 3.6.3 y `SettingsContrastTest`. Los archivos de
la prueba quedan en el laboratorio, fuera del repositorio. Esa prueba se
ejecutó exclusivamente en Windows.

### Motor local integrado en Android

La rama `feature/copiloto-ia-contexto` incluye Valhalla Mobile 0.6.2 y el
archivo vial `app/src/main/assets/road-routing/sv-2026-12-28.zip` en Full y
Playstore. Es el grafo vial de El Salvador, separado del mapa de fondo.
El archivo comprimido ocupa 17 960 856 bytes. La huella SHA-256 es
`ebff897a84db0a3054e0c73183c931ee6ab73a46c7cb0e505a77787c04c2f2b7`.
Al primer cálculo, APP lo extrae a almacenamiento privado sin copia de
seguridad y sin permiso de archivos. Valhalla lee teselas locales y calcula
fuera del hilo de interfaz. El grafo no configura fuentes de red ni tráfico.
El servidor que el usuario ya haya autorizado sigue siendo una opción. La
interfaz lo indica y revocar ese permiso vuelve al cálculo local.

Flujo de prueba. Con la moto detenida, iniciar un viaje con ubicación precisa
habilitada. Elegir un destino y pulsar «Calcular ruta propia» en Preparar
viaje o en el detalle de Mapa. La geometría y la estimación inicial aparecen
en el mapa. Si se desactiva Internet, un destino elegido por coordenadas
permanece utilizable. La búsqueda de lugares y las teselas de fondo dependen
de sus propios proveedores. La prueba no requiere configurar un servidor.

La ruta conserva `APP_ROAD_ROUTE`, identificador de motor local, versión,
confianza, captura monotónica y vigencia de cinco minutos. Cambiar de destino,
cerrar el viaje o revocar GPS invalida el cálculo. Cancelar descarta el
resultado aunque un cálculo nativo ya iniciado tarde en regresar. Una
ejecución serial evita solapar llamadas nativas.

Preparar viaje y Mapa presentan cálculo, error, cancelación, geometría y
distancia/tiempo estimados. Inicio, Viaje, burbuja y notificación leen el mismo
estado de ruta ya existente. Se conservan los permisos de GPS por función.
No hay nuevos comandos, micrófono, cambios de audio o locuciones porque esta
entrega inicial calcula en respuesta a un botón. El seguimiento y la ETA
local se desarrollan en el apartado siguiente. La integración con Gemma sigue pendiente.

Para reconstruir el paquete, agregar `--android-pack $archive` al comando
del laboratorio con el extracto versionado y un archivo de salida nuevo.
Los avisos de los datos y bibliotecas se incluyen en `assets/licenses`.
El paquete del APK se abrió en escritorio con Valhalla 3.6.3. Las dos rutas
coincidieron con la geometría, tiempos y distancias del laboratorio.

Se generaron los APK Full FieldTest, Playstore Debug y el APK de
instrumentación de Campo. Pasaron 52 pruebas focalizadas en cada variante,
sin errores ni omisiones. Incluyen instalación privada del grafo, compatibilidad
con la respuesta real, rutas, Preparar viaje, Mapa y `SettingsContrastTest`.
Se inspeccionaron las capturas del control local en modo oscuro al 100 % y
claro al 200 %. Se verificaron el SHA del activo y la biblioteca ARM64
dentro de los dos APK, además de su alineación ZIP a 16 KB.

La prueba Android de la biblioteca nativa usa puntos públicos y no inicia
una sesión real. Para ejecutarla en Campo, compilar `assembleFullFieldTest`
y `assembleFullFieldTestAndroidTest` con `-PtestBuildType=fieldTest`, instalar
ambos APK compatibles en el dispositivo y ejecutar:

```powershell
adb shell am instrument -w -e probeLocalRoad true com.gust4av033.appcopilotomoto.pruebas.test/com.gust4av033.appcopilotomoto.ModelCompatibilityInstrumentation
```

La comprobación Android con JNI y GPS permanece pendiente. ADB no detectó
un dispositivo y no había una imagen de emulador utilizable. En el S22+,
probar además ruta sin red, cancelación, destino cambiado en cálculo,
GPS revocado y punto fuera de cobertura.

### ETA local en vivo y destinos recibidos

Calcular una ruta propia con el viaje activo y la moto detenida inicia el
seguimiento de la geometría de Valhalla. En ruta, APP proyecta cada lectura
GPS nueva y precisa sobre esa geometría y estima distancia vial, minutos y
hora de llegada. Usa el tiempo de las maniobras cuando el plan lo permite.
Si el GPS caduca, es impreciso o encaja en segmentos ambiguos, la ETA se
pausa. La geometría local acompaña a la sesión sin caducidad en el
renderizador, incluso durante una interrupción de señal GPS. Revocar el
permiso o apagar la función GPS de APP invalida el cálculo. El viaje
termina por cancelación manual o al confirmar la llegada al punto elegido
con tres lecturas distintas en al menos cuatro segundos, precisión de
hasta 12 m y velocidad fiable de moto detenida. La distancia medida más
el margen GPS debe quedar dentro de 30 m del punto. El cierre por llegada
reutiliza el guardado del viaje y la restauración de audio.
El recálculo detecta al
menos tres lecturas fuera del corredor y cinco segundos de evidencia
continua. Conserva el dibujo anterior mientras trabaja, retira su ETA y
limita los intentos a uno cada 30 segundos. Todo el cálculo vial usa el
grafo del teléfono. El servidor opcional conserva su comportamiento de
planificación manual.

El Context Engine recibe un resumen con posición respecto de la ruta,
distancia, tiempo y hora de llegada cuando están disponibles. Conserva
fuente APP_ROAD_ROUTE, captura monotónica, confianza, vigencia de hasta
ocho segundos y marca de simulación. Waze y Maps mantienen procedencia
propia. Inicio, Preparar viaje y Viaje muestran las estimaciones de la ruta vial cuando están disponibles. La respuesta por voz a «¿Cuánto falta?» usa la ETA local cuando
falta una ETA reciente del navegador externo. El seguimiento aparece en
Preparar viaje, Mapa y el panel de ruta compartido. Burbuja y notificación
muestran minutos o un estado corto. No se anuncian desvíos, no se toma
foco de audio y no se abren pantallas durante el recálculo.

Desde Google Maps, WhatsApp u otra app, elegir **Compartir → APP Copiloto
Moto** (aparece como **APP · Campo F2** en esa variante) con un enlace,
dirección o coordenadas. Android también puede
ofrecer APP al abrir un enlace geo. El usuario revisa el punto o busca la
dirección con el proveedor ya configurado y confirma el destino. Los
enlaces abreviados de Google requieren autorización en el diálogo y una
conexión para expandirlos. Compartir no inicia una sesión ni autoriza GPS.
Durante el viaje, la confirmación o búsqueda requiere una lectura fiable
de que la moto está detenida. El toque directo de un enlace web de Google
queda sujeto al manejo de enlaces HTTPS de Android.

Verificación de la entrega. Compilaron Full FieldTest y Playstore Debug.
Pasaron 96 pruebas focalizadas en Campo, incluidos progreso, enlaces
recibidos, Preparar viaje, búsqueda, Mapa y SettingsContrastTest. Se
revisaron capturas del resumen de ETA en oscuro al 100 % y claro al 200 %
con datos de prueba. El manifiesto empaquetado de Campo registra tanto
Compartir texto como la apertura de enlaces geo.

Verificación física en el S22+ con Campo. Con GPS preciso y sin datos,
iniciar viaje y calcular, seguir parte de la ruta, desviar por una calle
distinta y comprobar cambio de geometría y recuperación de la ETA. Repetir
con pérdida y revocación de GPS, giro en un cruce y regreso a la ruta.
Mantener un viaje más de cinco minutos, pasar junto al destino en marcha,
detenerse en el punto y verificar el cierre y la retirada de la ruta.
Comprobar burbuja y notificación con navegador externo al frente. En
reposo, compartir coordenadas, dirección y enlace corto desde otra app,
tanto con APP cerrada como abierta.

### Servidor opcional · prueba local y conexión de APP

El motor local usa el grafo incluido en el teléfono. Sirve para calcular
sin conexión y conserva las coordenadas en el dispositivo. Para actualizar
ese grafo se necesita distribuir un paquete nuevo. El servidor calcula en
otra máquina y puede usar una región mayor o un grafo actualizado sin
reinstalar APP. Usa conexión de datos y recibe el origen, el destino y la IP
de la solicitud. No recibe etiquetas, audio, historial ni identificador de
sesión. Usar servidor tampoco agrega tráfico en vivo por sí solo.

Para el desarrollo en Windows se añadió
`tools/valhalla/local_route_server.py`. Usa el mismo Valhalla 3.6.3 y el grafo
del laboratorio. Escucha exclusivamente en `127.0.0.1` y expone el
`POST /route` de APP. Fija el perfil de moto, limita la petición, evita
guardar solicitudes y devuelve errores de cobertura. El ejecutable Valhalla
3.6.3 publicado para este Windows no arrancó en modo HTTP, por eso la prueba
usa los bindings Python y el mismo motor nativo.

```powershell
uv run --script tools/valhalla/local_route_server.py "$probeDir/valhalla.json"
```

En otra consola, para probar con coordenadas públicas del laboratorio:

```powershell
$example = Get-Content "$probeDir/eastbound.json" -Raw | ConvertFrom-Json
Invoke-RestMethod http://127.0.0.1:8002/route -Method Post -ContentType application/json -Body ($example.request | ConvertTo-Json -Depth 8)
```

La prueba HTTP devolvió 3,474 y 6,635 km para las dos direcciones, con
geometría y estimaciones iguales a las del cálculo directo. También verificó
fuera de cobertura, perfil incorrecto, límite de tamaño y endpoint
desconocido. El proceso de prueba se cerró al terminar. Es una herramienta
de laboratorio y no se expone al teléfono ni a Internet.
[Instalación y herramientas de Valhalla](https://valhalla.github.io/valhalla/start/installation/)
[Contrato oficial de cálculo vial](https://valhalla.github.io/valhalla/api/route/api-reference/)

Para usar un servidor desde el teléfono, se necesita un host alcanzable con
HTTPS y certificado confiable. La receta Docker de abajo prepara el proceso
Valhalla en loopback. En un host propio, publicar solo la API detrás de un
proxy HTTPS con acceso restringido. Con la URL base disponible, entrar en
Mapa → detalle de ruta → «Configurar servidor opcional», escribir la URL
HTTPS sin `/route`, ingresar la revisión del grafo, aceptar el perfil beta
y autorizar el envío. Al desactivar el consentimiento APP vuelve al motor
local. Si el servidor falla, APP avisa para que el usuario elija el cambio
de modo. Queda pendiente un host HTTPS autorizado para hacer esta prueba en
el S22+. La entrega del servidor de laboratorio no modifica el APK.

Para el piloto en el S22+, la opción recomendada es **Tailscale Serve**.
Con el servidor en loopback y ambos equipos en la misma red privada de
Tailscale, Serve publica la base HTTPS que termina en `.ts.net` y entrega
un certificado confiable. Con el servidor de laboratorio escuchando en
el puerto 8002, ejecutar `tailscale serve 8002` desde una consola de
administrador en Windows. Usar en APP la URL que imprime Serve, sin
`/route`. El equipo anfitrión y el servicio deben permanecer activos. Para una
distribución pública, alojar el servicio en un host permanente y usar un
subdominio propio como `https://rutas.tu-dominio.com`, con un proxy que
renueve el certificado y una política de acceso y cuotas apropiada.
No se ha aprovisionado un host ni se ha asignado un dominio.
[Tailscale Serve](https://tailscale.com/docs/features/tailscale-serve)
[HTTPS automático de Caddy](https://caddyserver.com/docs/automatic-https)

---

Actualización: 5 de diciembre de 2026. Rama `codex/valhalla-ruta-propia`, creada
desde la baseline limpia `cockpit-profix` / `388ead1`, que conserva MapLibre,
clima y Mi Moto. No se cambió `main`. Esta es la única nota técnica de esta entrega.

## Buscador de destinos dentro de APP (rama `codex/buscador-destinos`)

Mapa → lupa → escribir lugar/dirección → **Buscar** → resultados propios →
«Usar como destino». Abrir Waze/Maps ya no satisface esta búsqueda: solo se
conserva como alternativa visible en los detalles del mapa. La hoja reutiliza la
presentación de `feature/map-place-search` (`c38b150`, sin cherry-pick), pero su
indicador `sent=true` se sustituyó por estado real del proveedor.

**Proveedor elegido, sin contratación ni claves.** `NominatimPlaceSearchProvider`
(adaptador de la nueva interfaz desacoplada `PlaceSearchProvider`; el contrato
`PlacesProvider` por zona/ruta de Fase 7 queda intacto y sin red). Se consultó la
[política oficial de uso de Nominatim](https://operations.osmfoundation.org/policies/nominatim/):
máximo 1 petición/s en total, User-Agent válido que identifica a APP, atribución
visible «© OpenStreetMap contributors» (ODbL), sin autocompletado ni uso masivo, y
la app debe poder cambiar de servicio sin actualizarse. Por eso el endpoint HTTPS
es configurable en el propio teléfono (por defecto `nominatim.openstreetmap.org`,
sustituible por un Nominatim propio/proxy) y las respuestas se cachean solo en
memoria. Es uso moderado y disparado por la persona, no un SLA de producción:
escalar exige servidor/proxy propio, pendiente declarado.

**Privacidad y consentimiento.** Antes de la primera consulta se explica qué se
envía y se pide un opt-in (`place_search_consent_v1`) **separado** de Valhalla,
mapas y clima. Solo viaja el texto escrito (≤160 caracteres) con sesgo —no
restricción— hacia El Salvador (`viewbox`, `bounded=0`); nunca GPS, sesión,
historial ni audio, y ni consultas ni coordenadas se escriben en diagnóstico.
Sin consentimiento o con endpoint no HTTPS no hay red: la UI muestra el requisito
pendiente y nunca inventa resultados. Hay estados reales de carga, vacío, error
(red/límite/respuesta/consent/configuración) con reintento y cancelación; una
respuesta tardía de una consulta ya cancelada/sustituida se descarta por
generación. Teclear no busca: solo el botón lleva `q`.

**Destino arbitrario.** «Usar como destino» entrega un `TargetDestination` con
coordenadas reales del resultado (nombre, dirección y procedencia visibles) sin
iniciar viaje ni cálculo. Antes del viaje queda preparado
(`next_custom_*`, exclusivo con el favorito Casa/Trabajo próximo, cuyos datos
guardados se conservan) y `TripNavigationState.beginSession` lo consume al
iniciar, igual que los favoritos. En sesión lo fija `chooseOwnDestination`, que
invalida la ruta anterior; cambiar/cancelar destino invalida ruta y peticiones
previas. Búsqueda, edición y selección exigen `roadRouteManualAllowed` en UI
(lupa/hoja se cierran en marcha o sin lectura fiable de detenido) y al ejecutar
en `MainActivity`. Al abrir/dibujar no se activa GPS, micrófono, voz ni audio.
El cálculo sigue siendo Valhalla, con su servidor HTTPS y consentimiento
propios: geocodificar y enrutar son servicios distintos.

| Comprobación | Resultado observado |
| --- | --- |
| Focalizadas Full Debug (`PlaceSearchProviderTest` 6, `PlaceSearchDestinationTest` 4, `MapSearchUiTest` 9, `SettingsContrastTest`) | 24/24, 0 fallos: parseo solo con coordenadas finitas, URL sin GPS, 429/consentimiento, caché, cancelación y respuestas obsoletas, destino arbitrario antes/durante sesión e invalidación, consentimiento separado, resultados/error/reintento/cancelación, fuente 200 % retrato y paisaje |
| Focalizadas Play Debug (mismas suites) | 24/24, 0 fallos |
| Regresión Full Debug (`TripMapUiTest` 17, `RoadRoutingUiTest` 2, `NavigationProviderChoiceTest` 6) | 25/25, 0 fallos |
| Compilación y lint | `assembleFullFieldTest` + `assemblePlaystoreDebug` OK; `lintFullDebug`/`lintPlaystoreDebug` sin errores |
| S22+ por ADB inalámbrico | APK Campo instalado con `-r` preservando datos; el teléfono quedó bloqueado con credencial («No se detectó ningún rostro») y ADB no puede desbloquearlo: **pendientes** capturas claro/oscuro/fuente 200 % y búsqueda real contra el servicio |

Las pruebas usan fixtures identificados con forma Nominatim; no son respuestas
de red ni validan cobertura real en El Salvador. La suite completa conserva los
14 fallos previos de Mi Moto ya reproducidos en baseline (no investigados aquí).
Pendiente real de producción: instancia/proxy Nominatim propio si crece el uso,
validación física y de cobertura, y decisión sobre aviso de clave pública si se
contrata un proveedor privado en el futuro.

### Buscar y elegir por voz

- Desde Inicio, «Busca [lugar]» abre la hoja existente con la consulta dictada.
  Se usa el mismo consentimiento del buscador y se elige el resultado en pantalla.
- En viaje, «Busca [lugar]» o «Llévame a [lugar]» consulta el mismo servicio.
  APP necesita una lectura GPS propia y reciente de detenido antes de buscar y
  antes de fijar el destino. Lee un resultado y espera «sí», «siguiente» o «cancelar».
  La notificación ofrece Silencio para cancelar; la burbuja refleja la fase de voz.
  Cambiar de sesión, búsqueda o destino invalida la confirmación pendiente.
- Confirmar actualiza el destino propio del viaje y solicita el cálculo vial con
  el motor y los permisos existentes. Viaje y mapa muestran el estado real de
  ruta, incluidos cálculo y errores. Las menciones a Waze o Google Maps en la
  consulta no abren esos navegadores.
- Trazabilidad: `PlaceSearchCommandTest`, `PlaceSearchProviderTest`,
  `PlaceSearchDestinationTest`, `MapSearchUiTest` y `RoadRoutingUiTest`.
  Full Debug y Playstore Debug compilaron. Las 25 suites seleccionadas,
  incluido `SettingsContrastTest`, registraron 186 y 185 casos aprobados,
  respectivamente, sin fallos (1 y 2 omitidos en `SettingsNavigationUiTest`).
  Se revisaron capturas renderizadas de la hoja en oscuro y en claro al 200 %.
- Pendiente en casco real: búsqueda y confirmación con el vehículo detenido,
  cancelación, pérdida de GPS antes de confirmar y música al cerrar la orden.

## Entrega Valhalla: alcance real y trazabilidad

Se implementó planificación manual experimental, **no navegación guiada**.
`ValhallaRoadRouteEngine` usa POST `/route`, dos destinos `break`, `motorcycle`,
polyline6 y español. Valida límites de respuesta, números finitos, unidades km/mi,
geometría y proximidad de extremos (250 m), distancia geométrica, índices de
maniobras, sumas de distancia/tiempo y `travel_type=motorcycle`. Rechaza fallback
silencioso a automóvil. Errores de cobertura, transporte y contenido son distintos.
No hay servidor predeterminado, caché, redirecciones, reintentos ni registros de
coordenadas; el cliente de rutas no cancela audio, clima ni mapas.

El perfil sigue [beta según Valhalla](https://valhalla.github.io/valhalla/api/route/api-reference/#motorcycle-costing-options-beta).
La compatibilidad declarada y la respuesta tipada no validan su comportamiento en
calles reales: siguen pendientes sentidos, restricciones, vías de moto, accesos,
giros y cobertura de San Salvador. No se ofrecen giros hablados ni recálculo.

| Capacidad | Estado/UI real | Evidencia y límite |
| --- | --- | --- |
| Cálculo propio | Mi ruta y detalles de Mapa: Casa/Trabajo con coordenadas, configurar, calcular, cancelar y recuperar de errores | `ValhallaRoadRouteEngineTest`, `RoadRoutingUiTest`; requiere servidor HTTPS propio |
| Autorización | Consentimiento independiente al servidor indicado; apagado por defecto; cambiar servidor/grafo exige autorizar otra vez | Configuración sin claves; GPS preciso autorizado, real y menor de 10 s; precisión ≤25 m |
| Seguridad de interacción | Selección/configuración antes del viaje o con velocidad real ≤0,5 m/s y precisión de velocidad ≤1 m/s | Velocidad ausente, vieja o simulada bloquea edición; cancelar sigue disponible |
| Estado compartido | `TripNavigationContext.roadRouting`: Inicio, Viaje, Mapa y notificación | ID de sesión/destino, generación y cancelación HTTP; revocar GPS/consentimiento elimina el plan; TTL 5 min |
| Mapa | Fuente/capas `app-planned-road-route` separadas de `trip-recorded-route`; ruta azul con borde claro | Se conserva la moto 3D, clima, atribución OSM y trazo. Estimación **inicial**, sin progreso ni hora de llegada |
| Burbuja y voz | Burbuja conserva prioridad de observaciones externas; presenta estado propio si no hay otro resumen. Notificación usa subtexto | Sin nueva captura, foco, voz, comandos o cambio de aplicación al dibujar/calcular. Waze/Maps siguen disponibles |
| Satélite/híbrido | Opciones identificadas como no disponibles; preparador de estilos conserva fuentes de ruta/GPS/moto y etiquetas viales en híbrido | `TripBasemapPreparationTest`; no proveedor, clave, descarga ni autorización de red nueva |
| MOD-009 | Contratos y políticas locales sin conexiones ni productores de datos | `CommunityRoadContractsTest`; reservado, sin cambiar fases oficiales |

El grafo se identifica por la revisión suministrada por su operador, distinta del
catálogo OpenFreeMap de visualización. El operador debe servir esa revisión de
forma inmutable y cambiar la configuración al actualizarla; no se implementó
descubrimiento automático de versiones de grafo. El plan solo vive en memoria.
El proveedor remoto recibe origen, destino e IP, nunca etiquetas, audio, historial
ni ID de sesión. Su retención depende del operador y se explica antes del opt-in.
El consentimiento de mapas o clima no autoriza este envío.

### Entorno local preparado, aún sin ejecutar

Docker no está disponible en este equipo. `tools/valhalla/compose.yaml`, su
Dockerfile y script preparan una imagen upstream fijada por digest, comprueban el
SHA256 del PBF y recortan San Salvador a `[-89.35,13.58,-89.05,13.85]`, manteniendo
vías completas. El servicio solo se publica en `127.0.0.1:8002`, con límites de
CPU/memoria; no es un despliegue de producción. La instalación de `osmium-tool`
usa el repositorio de la imagen: para una reproducción binaria estricta falta
fijar también el snapshot de paquetes y registrar su versión.

Preparación cuando haya Docker: colocar un PBF autorizado de
[El Salvador](https://download.geofabrik.de/central-america/el-salvador.html) en
`tools/valhalla/input/el-salvador.osm.pbf`, registrar su fecha/licencia y SHA256,
crear `tools/valhalla/graph`, definir `OSM_SHA256` y ejecutar
`docker compose -f tools/valhalla/compose.yaml up --build`. Un grafo distinto
requiere otro directorio vacío; el script no elimina grafos anteriores.
La receta se basa en las [herramientas oficiales](https://github.com/valhalla/valhalla/blob/master/docker/README.md).
Falta ejecutar construcción y `/route` con el extracto real. Android requiere
un endpoint HTTPS con certificado confiable: no se debilitó TLS ni el manifiesto
para conectar el teléfono al puerto HTTP de laboratorio.

### Evaluación preliminar de fotografía

[MapTiler Satellite](https://docs.maptiler.com/schema-raster/satellite/) declara
imágenes de 1 m/píxel en muchas áreas pobladas de Centroamérica y 2 m en otras,
con mezcla de fechas y proveedores. Esto **no certifica** resolución ni fecha
de una calle concreta de El Salvador: no se verificaron teselas de San Salvador.
Su catálogo ofrece Satellite Plain y Hybrid. Falta obtener evidencia local de
cobertura/fecha, cuenta autorizada, clave pública restringida, consentimiento,
allowlist de red y atribuciones antes de habilitarlo en APP.

La [tarifa consultada](https://www.maptiler.com/cloud/pricing/) ofrece Free para
prueba/uso personal o no comercial y Flex desde USD 30/mes, con consumo adicional.
Las [condiciones](https://www.maptiler.com/terms/) exigen atribución enlazada y,
en Free, logo. No se contrató nada. Normal/OpenFreeMap es independiente. No se
extraen imágenes de Google ni se incluyen credenciales privadas. El cambio real
de estilo con cámara/GPS en el S22+ sigue pendiente; por ahora solo se prueban
la composición y preservación de fuentes sin red.

### MOD-009: límites comunitarios

Contratos separados para velocidad de motos, candidatos de congestión, incidentes
(accidente/obra/obstáculo), cierre/reapertura, dirección, semáforo y respuestas
Sí/No. Cada evidencia conserva fuente, época, reloj monotónico, confianza, TTL,
simulación y segmento OSM versionado. Los seudónimos se limitan por tramo y a un
máximo de 24 h; la independencia es un requisito de un futuro emisor verificado,
no una propiedad demostrada por cinco cadenas de texto diferentes.

Cinco observaciones independientes, precisas y recientes, detenidas al menos
90 s, junto con una referencia habitual de moto vigente, producen solo un
**candidato**. Semáforo, estacionamiento, parada voluntaria y GPS impreciso se
excluyen. La calibración desde historial autorizado se marca local y no representa
a la comunidad. No se usan datos de tráfico automovilístico.

Las respuestas se deduplican por seudónimo; discrepancias incluso del mismo
emisor son contradictorias. Tres coincidencias necesitan revisión independiente;
cierres/reaperturas/sentidos requieren además corroboración cartográfica/oficial.
Ni siquiera un estado local validado cambia el enrutamiento en esta entrega.
TTL distintos: congestión 15 min, accidentes/obstáculos 2 h, obras 24 h,
cierres/reaperturas 1 h y atributos persistentes 30 días. Conflictos y vencimiento
solo señalan una futura verificación voluntaria antes/después o estacionado;
no existe un programador ni preguntas espontáneas en marcha.

`VerifiedRoadIncidentProvider` es la interfaz reservada para distinguir datos
oficiales, reportes provisionales, observaciones verificadas y restricciones
confirmadas. Una futura integración deberá resolver segmentos contra la revisión
del grafo, verificar vigencia y autoridad, y probar las capacidades de exclusión
de Valhalla antes de entregar restricciones. No se pasan hoy penalizaciones,
sentidos ni cierres al motor, ni se modifica OSM automáticamente.

El preparador puro de trazas exige opt-in separado, rechaza replay, recorta
≥300 m de ambos extremos y cuantiza a 0,001 grados; también comprueba la distancia
de los puntos redondeados a ambos extremos. Viajes ≤600 m no se comparten. No hay
invocación desde GPS/historial, persistencia, cuenta, backend ni envío comunitario.

### Validación de esta entrega

| Comprobación | Resultado observado |
| --- | --- |
| 9 suites focalizadas Full y Play | 59 pruebas por variante, 0 fallos, 0 omitidas: adaptador, sesión, cancelación, privacidad, mapa/clima/UI, contratos y `SettingsContrastTest` |
| Suite completa Full | 458 pruebas, 14 fallos, 2 omitidas |
| Suite completa Play | 458 pruebas, 14 fallos, 3 omitidas; las 59 afectadas se repitieron después de ajustar la fuente del diálogo y pasaron |
| Comparación con baseline `388ead1` | Los mismos 14 fallos se reprodujeron en las 16 pruebas de las tres clases de Mi Moto, usando una copia limpia dentro de `build/valhalla-baseline` |
| Lint Full / Play | 0 errores en ambas variantes; 269 / 311 advertencias y 12 sugerencias por variante. No equivale a una revisión física de permisos |
| Compilación | APK Campo y Play Debug generados; el comando conjunto termina con error por los 14 tests previos, aunque ensamblado y lint finalizan |
| S22+ por ADB inalámbrico, Android 16/API 36 | Instalación Campo preservando datos; ocho capturas de controles/configuración claro/oscuro y fuente 100/200 %, inspeccionadas; apertura de configuración comprobada |
| MapLibre nativo en S22+ | Moto 3D y trazo conservados al mover cámara a 52°; fuente de ruta planificada sintética independiente visible, comprobada con consulta al renderer y captura |

La suite completa **no está verde**. Los fallos previos son uno en
`MotorcycleArtworkUiTest` (timeout de captura), dos en `MotorcyclePhotoStoreTest`
(limpieza de archivos temporales en Windows) y once en `MotorcycleUiTest`
(controles/visibilidad esperados por las pruebas). No se cambió Mi Moto para
ocultarlos. La primera pasada detectó además dos expectativas de UI afectadas
por esta entrega: se actualizaron el cierre accesible y el desplazamiento a GPS;
ambas pasan en Full y Play.

La prueba de diálogo Robolectric detectó un timeout del diálogo inicial; se
corrigió con altura limitada y desplazamiento independiente. Se prueba con
gráficos nativos. El diálogo conserva la densidad de contenido, también en la
escena de fuente al 200 %, y deja el cierre y Guardar fuera del área desplazable.

Evidencia local, excluida de Git: `build/valhalla-final-resumed.log`,
`build/valhalla-focused-final.log`, `build/valhalla-baseline.log`, XML de la
suite Play completa en `build/valhalla-initial-results/play`, resultados Full y
focalizados Play en `app/build/test-results`. Las pruebas usan datos sintéticos
identificados; no son respuestas obtenidas de un servidor real.

Las nueve capturas finales están en `build/phone-valhalla`: controles y
configuración `night/day-100/200`, más `trip-map-native-screen.png`. Se copia
únicamente la ventana de APP para excluir notificaciones de otras aplicaciones.
La fuente al 200 % se inyecta en la escena, sin cambiar ajustes globales del
teléfono. La actividad de captura es privada y exclusiva de Campo; no forma
parte de Play. No se iniciaron GPS, micrófono, audio, sesión ni solicitudes de ruta.

APK finales disponibles en `app/build/outputs/apk/full/fieldTest/app-full-fieldTest.apk`
y `app/build/outputs/apk/playstore/debug/app-playstore-debug.apk`. Campo quedó
instalado mediante actualización, sin borrar datos. Play se compiló, no se instaló.

Para repetir estas pruebas físicas: compilar `:app:assembleFullFieldTest` y
`:app:assembleFullFieldTestAndroidTest -PtestBuildType=fieldTest`, instalar ambos
APK y ejecutar el runner `ModelCompatibilityInstrumentation` de
`com.gust4av033.appcopilotomoto.pruebas.test`, con `-e captureRoadControls true`
o `-e captureMap true`. El valor predeterminado de `testBuildType` sigue siendo
`candidate`; la propiedad solo permite `candidate` o `fieldTest`.

Commits de implementación: `ec7851e` (adaptador, estado, mapa y UI) y `c161e38`
(estilos preparados, contratos comunitarios y receta Docker). La verificación y
esta nota se registran en el siguiente commit de la misma rama.

Próximo bloque concreto: disponer de Docker, construir y registrar el extracto
OSM de San Salvador, servirlo con HTTPS confiable, configurar esa revisión y
autorizar el envío independiente. Después validar rutas reales contra calles,
sentidos y accesos de moto antes de añadir seguimiento o navegación hablada.
No se compró ni habilitó ningún servicio de pago.

Pendiente físico: ruta real del servidor, cobertura/manejo beta, seguimiento,
audio Y12 Pro, Bluetooth, consumo y recorrido real GPS. Capturas de escenas
identificadas no equivalen a validar esos puntos. La receta Docker no se declara
probada. No se modificaron permisos de Full/Play, dependencias ni política de audio.
Los colores nuevos son exclusivos de la línea cartográfica; el vidrio compartido
y la burbuja LITE mantienen sus tokens. Deuda fuera del alcance: controles antiguos
de cierre en diálogos no tocados; satélite real y estados de ruta con cobertura física.

## Referencia histórica anterior a esta entrega

Las secciones siguientes conservan la decisión de arquitectura de octubre de 2026.
Sus menciones a motor no conectado y ramas antiguas describen ese momento, no la
baseline ni la funcionalidad actual descritas arriba.

## Cimientos implementados sin servicio de pago

`RoadRouteEngine` define una entrada con sesión, GPS propio, destino elegido en
APP y perfil de moto, y una salida con geometría vial, distancia, duración,
maniobras, motor y versión del mapa. La salida lleva hora de cálculo,
confianza, caducidad y bandera de simulación, y se presenta como
`APP_ROAD_ROUTE`, nunca como una observación de Maps o Waze. Un adaptador local
con OSM o uno alojado por el proyecto podrán implementar el mismo contrato;
el perfil de moto debe estar soportado y validado por cada adaptador antes de
ofrecer una ruta. No se conectó todavía ninguno.

`TripNavigationContext` separa `ownDestination` del último destino enviado a
un navegador externo. `roadRouteRequest` solo prepara una solicitud si la
sesión tiene destino propio y una muestra de GPS real, reciente y precisa;
rechaza replay y datos simulados. No deduce el destino desde las notificaciones
ni convierte los números de Maps/Waze en una ruta. Desde `assistant1`, Mi ruta
permite fijar para el próximo viaje Casa o Trabajo si APP tiene sus coordenadas;
la selección se consume al iniciar la sesión y también puede cambiarse al
comienzo del viaje. Una solicitud a un navegador externo nunca crea por sí
sola un destino propio. Todavía no hay cálculo vial, mapa, seguimiento ni recálculo.
Antes de activar planificación real habrá que conectar un motor de rutas y
compartir su estado con Inicio, Viaje, voz, burbuja y notificación.

Navigation Connect encaja como **otro adaptador de observación externa** con
consentimiento, backend y presupuesto propios. No implementa el grafo vial de
APP ni se mezcla con `RoadRouteEngine`. Si más adelante deja de convenir por
costo o disponibilidad, el motor de ruta propia y el lector local de avisos
siguen separados.

## Decisión de producto

APP debe poder planificar y seguir su propia ruta. Waze y Maps seguirán como
navegadores opcionales y fuentes externas claramente identificadas. La Capa 1
existente aporta GPS propio con permiso y calidad comprobada; la Capa 3 solo
calcula hoy distancia en línea recta a un destino con coordenadas. La Capa 2
prevista requiere un grafo vial y un motor de rutas para producir distancia
por carretera, ETA y maniobras propios. Ninguna notificación de Maps o Waze
se convierte por sí sola en una ruta de APP.

La captura de campo de Maps muestra 7 min y 2,4 km observados, mientras APP
indica que no se le envió destino en ese viaje. Esos dos números no contienen
coordenadas del destino ni geometría de ruta. Restar tiempo o kilómetros entre
avisos sería una proyección frágil, no una ruta propia más exacta. Se conserva
el origen, la antigüedad y el alcance de cada observación.

## Contrato que debe sostener la futura implementación

| Pieza | Entrada | Salida y regla |
| --- | --- | --- |
| Planificador | GPS preciso autorizado, destino con coordenadas, perfil de moto y datos viales con versión | Geometría, distancia vial, duración inicial, maniobras y procedencia `APP_RUTA_PROPIA`; si falta una entrada, informa que no hay plan |
| Seguidor | Plan vigente y muestras GPS recientes con precisión | Posición ajustada a la ruta, avance, distancia restante y desvío; una posición dudosa no autoriza un giro |
| Replanificador | Desvío confirmado o destino cambiado | Nuevo plan con identificador y hora propios; invalida maniobras y ETA del plan anterior |
| Estimador | Plan vigente, avance y velocidades locales verificadas | ETA propia aproximada con confianza y caducidad; no se presenta como ETA de Maps/Waze |
| Presentación | Plan y observaciones externas independientes | «Ruta de APP», «Dato observado de Maps/Waze» y «Último dato» siempre distinguibles en UI y voz |

El contrato conserva `source`, captura monotónica, confianza, TTL e
`isSimulated` de `TripContext`. Un cambio de sesión, permiso, destino, versión
de mapa o plan invalida sus derivados. La solicitud de abrir otro navegador
no confirma que éste haya iniciado una ruta. Elegir o editar el destino exige
la moto detenida; un recálculo automático durante el viaje no debe requerir
interacción ni interrumpir el audio, y solo anuncia maniobras verificadas.

## Ruta técnica sin dependencia de pago por viaje

1. Comparar en el S22+ un prototipo **sin activarlo en producción** con un
   extracto vial pequeño de San Salvador: memoria, almacenamiento, tiempo de
   cálculo, batería, cobertura, maniobras en español y actualización de mapas.
2. Evaluar [Valhalla](https://github.com/valhalla/valhalla) como motor libre
   para datos de [OpenStreetMap](https://www.openstreetmap.org/copyright).
   Decidir con mediciones si el grafo se procesa en el teléfono o en un
   servidor propio; servidor, datos y transferencia pueden tener costos aun
   cuando el software y los datos sean abiertos. No depender del servidor
   público de demostración como infraestructura de APP.
3. Incorporar planificación, seguimiento sobre la geometría y recálculo
   antes de anunciar giros o ETA propios. Medir desvíos GPS, túneles, ausencia
   de red, cambios de destino, rutas incorrectas, batería y audio del casco.
4. Después, evaluar calibración personal local con historial propio. MOD-009
   sigue **reservada**: Fase 9 corresponde al historial y Fase 13 al tráfico
   colaborativo. Una ETA propia no debe depender del tráfico comunitario para
   funcionar con un solo conductor.

Los datos OSM requieren atribución y cumplimiento de ODbL. Sus servidores
públicos de mapas y geocodificación no son una promesa de servicio gratuito
para terceros. El diseño debe prever datos propios actualizables y el texto
de atribución antes de publicar una ruta calculada con OSM.

## Navigation Connect como adaptador opcional

Según la [tarifa oficial consultada el 15 de octubre de 2026](https://developers.google.com/maps/documentation/navigation/connect/usage-and-billing),
la API está en Preview y su uso de API cuesta $0 durante esa etapa, pero
**requiere facturación habilitada y OAuth**. Después de GA se publican topes
mensuales gratuitos de 5 000 viajes Pro y 1 000 Enterprise fuera de India;
superarlos se factura. Pedir ruta restante, tráfico, desvíos o actualizaciones
de cinco segundos activa Enterprise. Pub/Sub y el backend tienen costos
separados. Los precios y la disponibilidad deben verificarse de nuevo antes
de activar cualquier integración.

La [configuración oficial](https://developers.google.com/maps/documentation/navigation/connect/setup-overview-requirements)
requiere proyecto Cloud, verificación de la app, cuenta de servicio, OAuth,
backend y consentimiento del conductor en Maps/Waze. El token de viaje lo
crea el backend; no se guarda una cuenta de servicio en el APK. APP necesitaría
un opt-in independiente para enviar datos del viaje, revocación y una política
de costos antes de usarlo. Si el conductor no consiente o la API deja de ser
gratuita para el uso previsto, APP conserva su ruta propia o los datos locales
que realmente tenga, sin afirmar datos externos inexistentes.

Navigation Connect no es la fuente de entrenamiento del motor propio. Las
[condiciones de Google Maps Platform](https://cloud.google.com/maps-platform/terms)
restringen crear contenido derivado y almacenar contenido de Maps; cualquier
uso de esos datos para calibración o entrenamiento requiere revisión de las
condiciones aplicables antes de diseñarlo. El motor propio se basará en datos
viales permitidos y GPS/historial de APP con permiso del conductor.

## Puertas de aceptación

- La Fase 2 actual debe terminar su prueba física sin presentar cálculos
  propios como ruta vial.
- Una prueba de motor propio necesita destino inequívoco, posición precisa,
  mapa con cobertura y maniobras verificadas frente a recorridos reales.
- En falta de mapa, GPS o confianza, APP debe retirar ETA/giro propios y
  comunicar el motivo sin fingir una ruta activa.
- Inicio, Viaje, voz, burbuja y notificación deben mostrar la misma fuente y
  vigencia. Elegir o cambiar manualmente el destino exige la moto detenida;
  el recálculo automático no debe pedir interacción durante la marcha.
- No se habilitan servicios de pago, facturación ni tráfico colaborativo como
  efecto secundario de esta base documental.
