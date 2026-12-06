# Camino hacia navegación propia de APP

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
