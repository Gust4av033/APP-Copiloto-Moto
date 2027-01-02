# Copiloto IA — checkpoint operativo

Última actualización: 02-01-2027. Actualizar en cada incremento significativo.

## Objetivo activo

Implementar la fase de copiloto IA descrita en el
[prompt maestro](PROMPT_MAESTRO_COPILOTO_IA.md). El primer incremento conecta
un seguimiento de batería con el servicio de voz. La primera prueba de modelo
usa Gemma 4 E2B con LiteRT-LM.

El propietario confirmó en el S22 la navegación local y el cierre por
llegada. El incremento actual conecta el resumen vial al piloto de Gemma
local de Campo. La inferencia integrada con el casco requiere validación
física nueva.
[Plan de navegación propia](NAVEGACION_PROPIA_PLAN.md)

Aclaración del usuario: este prompt cubre solo esta fase y su continuidad.
Las reglas generales se revisarán en otra ocasión; se consultan en AGENTS.md
sin modificarlas ni duplicarlas en el prompt. Personalidad básica y memoria
temporal entran aquí; aprendizaje y memoria adaptativa persistente quedan
para fases posteriores. Al completar esta fase no se avanza automáticamente
a otros módulos o fases.

## Base observada

- Checkout: `C:/Users/admin/.codex/worktrees/3ae8/APP-Copiloto-Moto`.
- Base de trabajo: fix/busqueda-voz-y-pausa en a165d64.
- `feature/copiloto-ia` estaba en el worktree `7cf8`, en el mismo commit.
- Revalidar Git al retomar: estas observaciones no sustituyen el estado vivo.
- El checkout reúne la documentación previa y este primer cambio funcional.

## Avance

| Bloque | Estado | Evidencia / siguiente necesidad |
| --- | --- | --- |
| Recuperación del encargo | Hecho | Fuentes y contraste con código en COPILOTO_IA_CONTINUIDAD.md |
| Prompt maestro y relevo | Redactados | Archivos locales; no equivalen a implementación IA |
| A. Contexto conversacional | Primer caso conectado | Referencias de batería y ruta propia por sesión, con caducidad, aclaración y cancelación |
| B. Herramientas | Primer caso de lectura | Batería de Android con fuente y vigencia. Faltan herramientas para el modelo |
| Navegación propia | Cálculo integrado en Android | Valhalla local con ETA en vivo, recálculo y recepción de destinos compartidos. Pendiente validación física |
| Servidor opcional | API probada en loopback | Ambas rutas coinciden con el grafo local. Pendiente un endpoint HTTPS para el teléfono |
| C. Modelo local | Piloto en Campo | Gemma elige la consulta vial. APP relee y expresa el dato. Prueba física pendiente |
| D. Diálogo/audio integrado | Pendiente | Reutilizar ConversationAudioCycle y TripVoiceService |
| E. Personalidad básica | Pendiente | Memoria temporal; adaptación persistente fuera de esta fase |
| F. Validación integral | Pendiente | Requiere implementación y evidencia nueva |

## Decisiones y límites

- Se mantiene la especificación V4; no se renumeran fases.
- El primer seguimiento requiere una nueva activación y recuerda el tema durante
  30 segundos de inactividad. No guarda transcripciones ni valores de batería.
- Probar Gemma 4 E2B como candidato principal y Qwen3.5-2B como comparación
  con el mismo guion. Esta selección es para evaluación, sin datos del S22+ aún.
- Inicio, Viaje, burbuja y notificación conservan la coordinación de voz existente.
  Comandos muestra el ejemplo. Ajustes y permisos se mantienen.

## Próximo paso ejecutable

1. Descargar el modelo desde Ajustes de Campo según el
   [procedimiento del piloto](COPILOTO_IA_PRIMER_INCREMENTO.md#piloto-de-contexto-vial-en-campo).
2. En el S22 con casco, medir primera respuesta y consultas repetidas,
   confirmar los casos sin GPS y durante recálculo, y probar Silencio.
   Consultar la ruta y volver a activar el micrófono para decir «¿Y ahora?»
   dentro de 30 segundos. Repetir después de una consulta de batería.
3. Probar la próxima indicación de Valhalla bajo demanda. La calle bajo las ruedas sigue pendiente.

## Evidencia y pendientes

Gradle generó los APK Full FieldTest y Playstore Debug. Pasaron las suites de
ambas variantes, incluido contraste, UI y los casos nuevos de seguimiento.
Lint terminó sin errores en ambas variantes.
El modelo oficial pasó la verificación de huella. La prueba CPU en Windows
generó respuestas con 4 096 tokens de capacidad de contexto y un límite de
48 tokens de salida. Una prueba previa a 512 tokens falló en inferencia.
Ver comandos, recuentos y capturas revisadas en
[la nota de la entrega](COPILOTO_IA_PRIMER_INCREMENTO.md).

En la entrega de navegación, Full y Playstore aceptaron el resultado
de las dos rutas de motocicleta del laboratorio Valhalla 3.6.3. Pasaron
17 pruebas focalizadas por variante, incluido contraste, antes de integrar
el motor. El seguimiento de batería quedó en el commit `69a7c64`.
El cálculo local se integró en el árbol de trabajo. Falta validar GPS físico,
carga nativa del grafo en Android, progreso y recálculo.
Ver [evidencia del laboratorio](NAVEGACION_PROPIA_PLAN.md#laboratorio-valhalla-en-windows).

La integración Android produjo los APK Campo, Playstore Debug e
instrumentación. Pasaron 52 pruebas por variante. La comprobación de
interfaz revisó modo oscuro y claro con escala al 200 %. La huella del
grafo dentro de ambos APK coincide con la fuente empaquetada.
La rama `feature/copiloto-ia-contexto` se publicó con el commit `4e27e14`.
La [prueba de servidor](NAVEGACION_PROPIA_PLAN.md#servidor-opcional--prueba-local-y-conexión-de-app)
usa HTTP en loopback. El endpoint HTTPS para el S22+ requiere un host accesible.

Pendiente físico: regresión S22+/casco de la versión actual; cuando exista LLM,
mediciones de rendimiento y convivencia con navegación/audio. No se declararon
bloqueos técnicos nuevos durante la preparación documental.


El piloto vial de Campo compiló junto con Playstore Debug. Pasaron 41
pruebas focalizadas. En Windows se verificó el prompt de ruta con Gemma
real en tres consultas sintéticas. ADB no mostró un dispositivo conectado
para validar el piloto de voz. Ver el procedimiento del piloto para el
modelo y los casos físicos pendientes.

Campo instala Gemma desde Ajustes. GemmaModelDownload guarda el avance
privado, reanuda por rango y verifica la huella del archivo antes de
habilitar inferencia. Iniciar viaje pausa la instalación. El S22 deberá
probar descarga completa, pausa y reanudación, persistencia tras
actualizar el APK, e inferencia con casco.

La tarjeta de Mapa destaca la llegada estimada con minutos y distancia
vial debajo. Cuando el GPS vence o el motor recalcula muestra el estado
de la ruta. El seguimiento breve usa una referencia a la ruta propia en
memoria y vuelve a leer su estado. La ruta recalculada se ve en Mapa y
en la respuesta siguiente sin otra generación de Gemma.

El propietario confirmó escucha y respuestas con la moto detenida en la
rama de voz y pausa. Las consultas viales habituales leen directamente
Valhalla para evitar la carga de Gemma. La ETA usa la fuente vial
disponible y no se sustituye por distancia en línea recta. La próxima
indicación se obtiene del progreso confirmado sobre la geometría y
aparece en Mapa, Viaje y al pedir el próximo giro. No inicia narración
automática. Batería incluye el nivel del teléfono y el estado de carga.

Verificación de este incremento: compilaron Campo y Playstore Debug y
pasaron 72 pruebas focalizadas, incluido contraste. Se revisó Mapa en
oscuro al 100 % y claro al 200 % en horizontal con datos de prueba. El
S22 no estaba conectado por ADB. Queda la verificación física de la
latencia, la próxima indicación y el recálculo con GPS en movimiento.
