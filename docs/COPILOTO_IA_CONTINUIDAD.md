# Copiloto IA — contexto recuperado y continuación

Revisión del 29-12-2026 sobre `7e0e729`, versión `1.2.1-rc5` (26).
Este documento reconstruye el encargo a partir del repositorio. No recupera el
chat eliminado ni pretende reproducir literalmente su prompt. El plan de
entregas y el prompt siguientes son propuestas de continuación, no capacidades
ya implementadas ni sustitutos de los documentos maestros.

## Fuentes y precedencia

- [AGENTS.md](../AGENTS.md): reglas operativas actuales, audio, privacidad y UI.
- [Especificación V4](referencias/Especificacion_v4.docx): visión, fases,
  conversación local, personalidad y adaptación individual.
- [Requisitos](referencias/Requisitos_v1.docx): RF-014, RF-024/025/026,
  RF-075 a RF-083, RF-115, RF-124/125 y RNF-029, entre otros.
- [Arquitectura](referencias/Arquitectura_v1.docx): router determinista,
  coordinación conversacional, proveedores y ejecución controlada.
- [Indicaciones iniciales](referencias/Indicaciones_iniciales.txt): encargo
  original conservado. Las alternativas técnicas y expectativas de latencia
  de ese texto no son decisiones actuales ni mediciones acreditadas.
- [Estado vigente](ESTADO_PROYECTO.md), [puente de contexto](FASE_2_NAVEGACION_CONTEXTO.md)
  y [prioridades adelantadas](NOTA_FASE_3_AMPLIADA_MI_MOTO_2026-11-24.md).
- [UI vigente](UI_TORMENTA_REFINADA_V3.md) y evolución
  [Midnight Cockpit 2](MIDNIGHT_COCKPIT_2_OPEN_UI.md).

La V4 mantiene Fase 3 = Context Engine y referencias conversacionales;
Fase 4 = LLM local y personalidad; Fase 10 = perfil adaptativo. Las notas
de «Fase 3 ampliada» adelantaron módulos de Mi Moto, mapa y clima: no renumeran
las fases ni acreditan que ya exista conversación abierta.

## Visión recuperada

APP acompaña al motociclista mediante conversación natural y manos libres,
usando contexto real del viaje y su moto. Debe comprender seguimientos, pedir
aclaraciones, responder brevemente en marcha y ejecutar herramientas mediante
políticas verificables. Mapa, garaje y bitácora aportan datos a esa experiencia.

El núcleo es local y útil sin Internet. Los comandos inequívocos conservan
su ruta determinista. La memoria temporal se separa de preferencias persistentes;
estas últimas requieren control del usuario y funciones de revisar, corregir
y olvidar. El español inicial es claro y relativamente neutro; la adaptación
lingüística es individual, sin paquetes rígidos por país ni imitación exagerada.

El hardware objetivo documentado es S22+ con casco Bluetooth; la laptop sirve
como banco de desarrollo. Modelo, cuantización y runtime local quedan por
evaluar con mediciones reales. No se eligen por las menciones históricas a
Gemma/Qwen ni se promete la latencia estimada de las indicaciones iniciales.

## Lo comprobado en este checkout

El árbol estaba limpio. `HEAD` está separado de rama, en `7e0e729`, el mismo
commit observado en `main` y `feature/copiloto-ia`. La rama IA está ocupada por
otro worktree (`7cf8`); esta sesión utiliza `1d1d`. No se cambiaron ramas,
movieron worktrees ni descartaron cambios. Comprobar de nuevo este estado antes
de la siguiente entrega funcional; es una observación, no una configuración fija.

| Área | Evidencia en código | Lo que todavía falta para la experiencia IA |
| --- | --- | --- |
| Órdenes | `MinimalIntentRouter`, `ActionExecutor`, despacho en `TripVoiceService` | Integrar resolución contextual sin quitar prioridad a órdenes conocidas ni ejecutar texto libre del modelo |
| Contexto | `TripContextSnapshot`, `ContextValue`, `TripContextCollector` | Preparar contexto mínimo para diálogo, con identidad de sesión y referencias inequívocas |
| Respuestas actuales | `DeviceMediaContextAnswers`, `BriefTripContextTtsFormatter` | Seguimientos entre turnos; las respuestas existentes son deterministas |
| Audio | `ConversationAudioCycle`, captura y confirmaciones en `TripVoiceService` | Conectar generación y ventana conversacional al mismo ciclo, con cancelación y recuperación |
| Datos de moto | `MotorcycleRepository` y módulos de combustible, mantenimiento y bitácora | Herramientas de lectura para conversación, con moto identificada y ausencia de datos explícita |
| Modelo | No se encontraron `LanguageModelProvider`, prompt de sistema ni runtime LLM integrado en las fuentes revisadas | Contrato, proveedor local real, prompt versionado, evaluación y límites |
| Estado visual | `CopilotUiState`, Inicio/Viaje, burbuja y notificación | Representar generación, seguimiento, cancelación y errores desde un estado compartido |

`ConversationAudioCycle` conserva un ciclo de orden/dictado/confirmación y un
límite de inactividad de 90 segundos. Su nombre no implica memoria semántica
ni conversación abierta implementada. La coordinación actual reside en gran
parte en `TripVoiceService`; `ConversationCoordinator` es un objetivo de la
arquitectura, no una clase encontrada en esta revisión.

## Entregas propuestas

1. **Contexto y sesión conversacional.** Memoria temporal acotada a sesión,
   referencias tipadas, caducidad y una aclaración cuando falte referente.
   Reutilizar contexto y ciclo existentes. Probar cancelación, cambio de sesión,
   respuestas tardías, datos vencidos y ausencia de permisos.
2. **Herramientas de lectura.** Consultas a viaje, música, batería y moto activa.
   Obtener cifras de repositorios; el modelo no calcula autonomía, vencimientos,
   costos ni ETA por su cuenta. Distinguir estimación, observación y confirmación.
3. **Modelo local experimental.** Definir `LanguageModelProvider` con generación,
   cancelación y capacidades; evaluar runtime/modelo con un protocolo reproducible
   antes de adoptarlo. Integrar un proveedor real y su prompt de sistema
   versionado; mantener órdenes esenciales disponibles si falla o no está instalado.
4. **Diálogo integrado de extremo a extremo.** Encadenar escucha, procesamiento,
   respuesta y seguimiento; mostrar estado real, permitir cancelar y conservar
   navegador y audio. Validar primero con la moto detenida y después en campo.
5. **Personalidad y memoria controlada.** Nombre, estilo y preferencias explícitas;
   editar/olvidar desde UI. Adaptación, voz avanzada y wake word arbitrario
   mantienen evaluación propia; no se presentan como resueltos por añadir un LLM.

El primer corte funcional propuesto comprende la entrega 1 y una consulta de
lectura pequeña de la entrega 2. Debe quedar identificado como base contextual,
sin anunciar conversación libre antes de integrar y probar el modelo real.

## Prompt de trabajo reconstruido

Para iniciar o retomar la ejecución completa, utilizar el
[prompt maestro](PROMPT_MAESTRO_COPILOTO_IA.md) y mantener actualizado el
[checkpoint operativo](COPILOTO_IA_RELEVO.md). El bloque breve siguiente se
conserva como síntesis del encargo recuperado.

Este bloque sirve para continuar el desarrollo con un agente. **No es el prompt
de sistema del modelo que correrá en APP** y no reproduce el chat perdido.

> Continúa APP Copiloto Moto desde la baseline real de este checkout. Lee
> AGENTS.md, ESTADO_PROYECTO.md, COPILOTO_IA_CONTINUIDAD.md y los documentos
> maestros V4, requisitos y arquitectura. Conserva cambios locales y comprueba
> rama/worktree antes de modificar. El objetivo es un copiloto conversacional
> natural, manos libres y local, con contexto verificable de viaje y moto.
>
> Prioriza ahora el núcleo conversacional: memoria temporal por sesión,
> referencias, aclaraciones, herramientas de lectura y después un proveedor
> LLM local intercambiable. Mantén los comandos deterministas antes del modelo.
> No selecciones modelo o runtime sin comprobar soporte y medir rendimiento
> en el hardware objetivo. Distingue lo implementado, lo experimental y lo futuro.
>
> Usa únicamente datos reales de repositorios/proveedores y contexto con fuente,
> confianza y vigencia. Explica ausencia, caducidad y estimaciones. Una solicitud
> enviada a otra app no confirma su efecto. Valida las herramientas y aplica
> confirmaciones fuera del modelo; nunca ejecutes texto libre como acción.
>
> Mantén una sola coordinación de voz y audio, sin captura mientras habla APP,
> sin reanudaciones indebidas de música y con cancelación, timeout y rechazo de
> resultados de sesiones anteriores. Conserva Waze/Maps al frente cuando proceda.
> No añadas envío de contexto personal a nube ni aprendizaje persistente implícito.
>
> Evoluciona lógica y UI juntas: Inicio, Viaje, Ajustes, comandos, burbuja,
> notificación y voz deben reflejar el estado compartido. Reutiliza Glass,
> CopilotPalette y componentes vigentes. Abrir pantallas no activa micrófono.
> No añadas botones sin soporte real ni datos ficticios fuera de pruebas.
>
> Entrega incrementos completos y verificables; actualiza trazabilidad.
> Compila Full y Playstore, ejecuta tests pertinentes, SettingsContrastTest y UI,
> revisa capturas en oscuro/claro y fuente 200% cuando se pueda renderizar.
> Separa pruebas automáticas de validación física de casco, consumo y temperatura.

## Validación y efectos de esta recuperación

Esta entrega cambia documentación únicamente: no cambia pantallas, ajustes,
permisos, comandos, burbuja, notificación, micrófono ni feedback de voz.
Se revisaron referencias locales, Git y puntos del código; no se hizo una
auditoría exhaustiva del servicio ni una selección de proveedores externos.

No se ejecutaron Gradle, lint, SettingsContrastTest, pruebas de UI ni capturas
en esta revisión documental. Los 613 casos por variante registrados en
ESTADO_PROYECTO.md son evidencia de la consolidación anterior, no resultados
nuevos. Sigue pendiente la regresión física de esta versión con S22+/casco.
La integración IA deberá añadir mediciones de RAM, tiempo al primer token,
velocidad, batería, temperatura y coexistencia con GPS, navegación y audio.
