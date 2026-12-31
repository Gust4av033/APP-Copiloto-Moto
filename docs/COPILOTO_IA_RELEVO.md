# Copiloto IA — checkpoint operativo

Última actualización: 31-12-2026. Actualizar en cada incremento significativo.

## Objetivo activo

Implementar la fase de copiloto IA descrita en el
[prompt maestro](PROMPT_MAESTRO_COPILOTO_IA.md). El primer incremento conecta
un seguimiento de batería con el servicio de voz. La primera prueba de modelo
usa Gemma 4 E2B con LiteRT-LM.

Prioridad actual del propietario: implementar navegación propia antes de
conectar Gemma al viaje. Mantener el seguimiento de batería y la evaluación
de Gemma ya realizados. El trabajo inmediato es el motor vial con OSM y su
contexto de progreso, maniobras, estimaciones y desvío.
[Plan de navegación propia](NAVEGACION_PROPIA_PLAN.md#prioridad-vigente-para-el-copiloto-ia)

Aclaración del usuario: este prompt cubre solo esta fase y su continuidad.
Las reglas generales se revisarán en otra ocasión; se consultan en AGENTS.md
sin modificarlas ni duplicarlas en el prompt. Personalidad básica y memoria
temporal entran aquí; aprendizaje y memoria adaptativa persistente quedan
para fases posteriores. Al completar esta fase no se avanza automáticamente
a otros módulos o fases.

## Base observada

- Checkout: `C:/Users/admin/.codex/worktrees/1d1d/APP-Copiloto-Moto`.
- Rama de trabajo: `feature/copiloto-ia-contexto`, creada en `7e0e729`.
- `feature/copiloto-ia` estaba en el worktree `7cf8`, en el mismo commit.
- Revalidar Git al retomar: estas observaciones no sustituyen el estado vivo.
- El checkout reúne la documentación previa y este primer cambio funcional.

## Avance

| Bloque | Estado | Evidencia / siguiente necesidad |
| --- | --- | --- |
| Recuperación del encargo | Hecho | Fuentes y contraste con código en COPILOTO_IA_CONTINUIDAD.md |
| Prompt maestro y relevo | Redactados | Archivos locales; no equivalen a implementación IA |
| A. Contexto conversacional | Primer caso conectado | Referencia de batería por sesión, con caducidad, aclaración y cancelación |
| B. Herramientas | Primer caso de lectura | Batería de Android con fuente y vigencia. Faltan herramientas para el modelo |
| Navegación propia | Cálculo integrado en Android | Valhalla local con ETA en vivo, recálculo y recepción de destinos compartidos. Pendiente validación física |
| Servidor opcional | API probada en loopback | Ambas rutas coinciden con el grafo local. Pendiente un endpoint HTTPS para el teléfono |
| C. Modelo local | Primera prueba en Windows | Gemma 4 E2B real respondió en cuatro casos. Pendiente integración Android y medición con casco |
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

1. Ejecutar `probeLocalRoad` en el S22+ y probar el flujo de cálculo y dibujo
   con sesión real, sin red. Ver el [procedimiento](NAVEGACION_PROPIA_PLAN.md#motor-local-integrado-en-android).
2. Verificar ETA, recálculo y destinos compartidos en el S22+. El progreso y
   desvío ya llegan al Context Engine. La ruta local se conserva durante
   la sesión y el viaje se cierra tras confirmar la llegada detenida.
   Atributos de la calle y próxima
   maniobra quedan pendientes.
3. Retomar la integración del proveedor Gemma con ese contexto validado.
   La [primera entrega](COPILOTO_IA_PRIMER_INCREMENTO.md) conserva los datos
   medidos en Windows y el guion pendiente para el S22+.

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
