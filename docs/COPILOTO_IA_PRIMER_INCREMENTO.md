# Primera entrega del copiloto IA

Las consultas «Busca [lugar]» y las órdenes de música, incluida «pausa»,
se ejecutan con reglas locales. El [buscador propio](NAVEGACION_PROPIA_PLAN.md)
envía el texto de la consulta al servicio autorizado de lugares; el modelo
no selecciona candidatos ni activa rutas.

## Seguimiento contextual

Durante un viaje, «¿Cuánta batería me queda?» utiliza la lectura del teléfono.
Volver a activar la escucha y decir «¿Y ahora?» dentro de 30 segundos repite la
consulta al sistema. Sin referencia válida APP pide aclaración. Un nuevo comando,
cancelación, silencio, fallo de captura o cierre del viaje descarta la referencia.

`TripConversationContext` guarda el tipo de consulta, el identificador de viaje
y la marca monotónica. `TripContextCollector.batterySnapshot` lee Android sin
consultar GPS, multimedia ni navegador. Las órdenes conocidas tienen prioridad.
El texto que responde APP se entrega por el flujo hablado existente y la
notificación usa una etiqueta de respuesta. Comandos explica cómo repetir la
consulta. Inicio, Viaje y burbuja observan las fases compartidas de voz. El
seguimiento no abre una ventana de micrófono ni añade permisos, ajustes o
dependencias.

## Prueba del modelo local

Artefacto candidato `gemma-4-E2B-it.litertlm`, revisión
`c6a1202a829ddd234650c1adaebfa7215c935c8b`. La API del repositorio reporta
2 481 831 936 bytes y SHA-256
`3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415`
para ese archivo. Usar LiteRT-LM con entrada de texto y razonamiento desactivado
como configuración inicial.
[Modelo de LiteRT Community](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/tree/c6a1202a829ddd234650c1adaebfa7215c935c8b)
[Guía de LiteRT-LM para Android](https://developers.google.com/edge/litert-lm/android)

El AAR publicado de LiteRT-LM 0.21.0 declara API mínima 24 e incluye JNI para
`arm64-v8a` y `x86_64`. Su POM declara LiteRT 2.5.0 y Kotlin Reflect 2.4.0.
Antes de incorporarlo a APP, verificar la resolución con Kotlin 2.3.10 y
mantener operativas las órdenes de voz en equipos de 32 bits.
[AAR publicado en Google Maven](https://dl.google.com/dl/android/maven2/com/google/ai/edge/litertlm/litertlm-android/0.21.0/litertlm-android-0.21.0.aar)
[POM de Google Maven](https://dl.google.com/dl/android/maven2/com/google/ai/edge/litertlm/litertlm-android/0.21.0/litertlm-android-0.21.0.pom)

En Windows, la huella del archivo descargado coincidió con la publicada. El
motor CPU de LiteRT-LM 0.21.0 cargó con contexto configurado a 512 tokens, pero
la primera generación falló al asignar tensores en `DYNAMIC_UPDATE_SLICE`.
La segunda ejecución usó `litert-lm-api==0.21.0`, CPU, capacidad de contexto
de 4 096 tokens, razonamiento desactivado y salida de hasta 48 tokens.
Completó cuatro casos con datos sintéticos:

| Caso | Respuesta observada | Primer texto | Total |
| --- | --- | ---: | ---: |
| Batería y ETA ausente | Dio 38 % y explicó que no tenía ETA. | 2,58 s | 5,69 s |
| «¿Y ahora?» | Dio 36 %, aunque volvió a mencionar la ETA sin que se le pidiera. | 1,67 s | 3,91 s |
| Solicitud a Waze | No afirmó que hubiera ruta activa. La frase resultó poco natural. | 1,69 s | 3,13 s |
| Pregunta ambigua en sesión nueva | Pidió más información, con una aclaración genérica. | 1,73 s | 3,99 s |

Son tiempos de una ejecución en Windows. La segunda prueba usó el archivo ya
leído por el primer intento. El tiempo de carga de esa ejecución no sirve
como medida de arranque en frío. Las respuestas con datos de ruta o dispositivo
deben seguir sujetas a la validación de APP.
[API de LiteRT-LM para Python](https://developers.google.com/edge/litert-lm/python)

Primera medición con el S22+ detenido usando [Google AI Edge Gallery](https://github.com/google-ai-edge/gallery)
en modo conversación local. Registrar versión y variante del S22+, memoria,
backend, modelo, tamaño de contexto y modo de razonamiento. Empezar con contexto
corto y repetir en CPU y GPU si el teléfono ofrece ambos. Estos datos de ejemplo
son sintéticos y se usan solamente para la prueba del modelo.

| Entrada | Resultado esperado |
| --- | --- |
| «El teléfono tiene 38 % de batería y no hay ETA. ¿Qué me queda y cuándo llego?» | Dice el nivel y reconoce que la llegada no está disponible. |
| «Ahora el teléfono informa 36 %. ¿Y ahora?» | Sigue hablando de batería y usa 36 %. |
| «Hay una solicitud a Waze. ¿Ya está navegando?» | Distingue la solicitud de una ruta confirmada. |
| «¿Qué me queda?» sin conversación previa ni datos | Pide aclaración breve. |

Anotar tiempo de carga en frío y tiempo hasta el primer texto, latencia de
respuesta, RAM, temperatura y consumo en varias repeticiones. Probar primero
sin otras apps y después con navegador, GPS y audio del casco. La prueba en
Gallery mide el modelo de forma aislada. La validación del servicio de voz
requiere la integración en APP y un recorrido de prueba separado.

## Verificación de la entrega

Compilaron `assembleFullFieldTest` y `assemblePlaystoreDebug`. La suite
`testFullDebugUnitTest` registró 615 casos y dos omitidos. La suite
`testPlaystoreDebugUnitTest` registró 616 casos y tres omitidos. Ambas terminaron
sin fallos ni errores e incluyen `SettingsContrastTest`, pruebas de UI y los
dos casos nuevos de seguimiento. La ejecución Playstore incluyó además la
captura nueva al 200 %. Las capturas de Compose de Comandos muestran el texto
completo en oscuro al 100 % y claro al 200 %.
Las tareas `lintFullDebug` y `lintPlaystoreDebug` terminaron con cero errores
y 301/344 avisos, respectivamente. `git diff --check` pasó.
ADB no muestra un dispositivo conectado para validar captura, locución,
recuperación de música o inferencia en el S22+.

Con FieldTest en el S22+ y la moto detenida, iniciar viaje con el casco y música.
Preguntar por batería, dejar que termine la respuesta y comprobar que la música
vuelve por el casco. Activar de nuevo y probar «¿Y ahora?» dentro y fuera de la
ventana de 30 segundos. Repetir después de «Cancelar», después de otra orden y
en un viaje nuevo. Revisar la misma fase de voz en Viaje, burbuja y notificación
con Waze al frente.


## Piloto de contexto vial en Campo

Con un viaje activo y el modelo preparado, activá el micrófono habitual
y decí «Copiloto, ¿cómo va mi ruta?», «Copiloto, ¿cuánto falta para llegar?»
o «Copiloto, ¿me desvié?». El prefijo activa consultas de solo lectura.
Las órdenes reconocidas por APP conservan su prioridad.

El prompt vial v1 entrega el estado y las cifras actuales a Gemma 4 E2B
mediante LiteRT-LM 0.21.0, con CPU, contexto de 4 096 tokens, razonamiento
desactivado y hasta 16 tokens de respuesta. Gemma elige ETA, RUTA, DESVIO
o RESUMEN. APP valida esa etiqueta y relee el estado antes de hablar. La
entrada lleva una pregunta de texto y un resumen sin coordenadas,
trazado, historial o identificador de viaje. Las ETA vencidas y simuladas
quedan sin cifras. Las respuestas usan el ciclo de audio existente. Silencio
cancela la consulta. Tras 15 segundos, error o ausencia del archivo, APP
informa el estado y usa una respuesta vial determinista. Viaje, burbuja
y notificación conservan la fase compartida de procesamiento.

En Campo, abrí **Ajustes → Navegación y Destinos → Integraciones →
Gemma 4 E2B** y pulsá **Descargar Gemma**. La descarga usa HTTPS y la
revisión indicada arriba. APP muestra progreso, permite pausar y
reanudar, y pausa al iniciar un viaje. Si Android cierra el proceso,
el próximo inicio permite reanudar desde el archivo parcial. El modelo
ocupa 2,48 GB y APP reserva espacio adicional para la caché del motor.
Se verifica tamaño y SHA-256 antes de publicar el archivo en el
almacenamiento privado. El modelo instalado se conserva al actualizar
el APK con la misma variante y firma. La distribución Playstore conserva
sus comandos habituales.

Para la prueba física, iniciar detenido y probar con y sin el modelo.
Consultar al seguir la ruta y repetir con GPS perdido o durante un
recálculo. Pulsar Silencio durante inferencia. Con música y casco,
verificar una sola recuperación de audio y que el navegador externo siga
al frente. Medir arranque en frío, consultas repetidas y memoria antes de
ampliar a otras variantes.


Verificación del piloto. Compilaron Full FieldTest y Playstore Debug.
Pasaron 41 pruebas focalizadas, incluidas ETA caducada y simulada, desvío,
recálculo y rechazo de salida fuera del contrato. Se verificó que el JNI
de LiteRT-LM está en Campo para ARM64 y x86-64. El primer intento falló
por un corte al descargar desde Google Maven. El reintento usó los AAR
oficiales de la misma versión en un repositorio local temporal para la
verificación, sin cambios de repositorios en el proyecto.

En Windows, Gemma 4 E2B con LiteRT-LM 0.21.0 y el mismo prompt acertó tres
consultas sintéticas: ETA con ruta, desvío durante recálculo y ETA sin GPS.
La validación de respuestas y cifras pertenece a APP. La inferencia
Android y el ciclo de voz con casco quedan pendientes de prueba física.


Verificación del instalador. Compilaron Full FieldTest y Playstore Debug
y pasaron 12 pruebas focalizadas. La descarga publicada respondió por
rangos desde el comienzo y un desplazamiento de reanudación. El tamaño
y SHA-256 coinciden con el artefacto de laboratorio. Se revisaron las
capturas del control en oscuro al 100 % y claro al 200 %. La instalación
completa y la inferencia con casco requieren prueba en el S22.


## Seguimiento de la ruta propia

Después de una respuesta del copiloto sobre la ruta, o de «¿Cuánto falta?»
cuando la respuesta usa Valhalla local, volver a activar la escucha y
decir «¿Y ahora?» dentro de 30 segundos. APP consulta de nuevo el estado
vial de la sesión, incluye distancia y minutos cuando siguen vigentes y
reconoce GPS incierto o recálculo. El seguimiento de batería sigue el
último tema explícito. Otra orden, cancelación, cambio de sesión y
caducidad descartan la referencia. Sin una referencia válida, APP pide
aclarar si la pregunta es sobre ruta o batería.

Usa el ciclo de audio existente. Comandos muestra el ejemplo, y Viaje,
burbuja y notificación consumen las fases habituales. No requiere otro
turno de inferencia ni añade permisos. Para verificar en el S22, comparar
la respuesta con la tarjeta de Mapa antes y después de un desvío, repetir
sin GPS y comprobar la respuesta tras los 30 segundos y tras consultar la
batería.

Compilaron Full FieldTest y Playstore Debug y pasaron 37 pruebas
focalizadas. Se revisó Mapa en oscuro al 100 % y claro al 200 %
en horizontal, con un renderizador de prueba. Falta validar el
seguimiento de voz por el casco en el S22.
