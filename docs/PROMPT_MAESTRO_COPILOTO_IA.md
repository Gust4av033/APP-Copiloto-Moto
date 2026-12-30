# Prompt de esta fase: copiloto IA y continuidad

Copia el bloque siguiente en un chat con acceso al repositorio. Sirve para
iniciar y para retomar; no es el prompt de sistema del modelo integrado en APP.
La continuidad depende de guardar los avances en archivos, no de que un chat
recuerde otro. Este encargo cubre únicamente la fase de copiloto IA por entregas, sin exigir
que todo quepa en una sola respuesta.

```text
Implementa únicamente la fase de copiloto IA de APP Copiloto Moto,
por incrementos funcionales, comprobables y documentados. Empieza a implementar
el siguiente incremento pendiente después de revisar el estado real; no te
limites a devolver otro plan. Si esta es una continuación, retoma lo ya hecho
sin reiniciar el proyecto ni repetir decisiones verificadas.

1. RECUPERA EL ESTADO ANTES DE ACTUAR

Aplica las reglas generales vigentes de AGENTS.md sin reescribirlas ni ampliarlas.
Este prompt define el alcance de esta fase; no es una reforma de las reglas
del proyecto. Después lee:
- docs/COPILOTO_IA_RELEVO.md (checkpoint operativo actualizado).
- docs/COPILOTO_IA_CONTINUIDAD.md (contexto recuperado y alcance).
- docs/ESTADO_PROYECTO.md y docs/INDICE.md.
- docs/referencias/Especificacion_v4.docx, Requisitos_v1.docx y Arquitectura_v1.docx
  para el bloque que vas a implementar; el texto de Indicaciones_iniciales.txt
  es antecedente, no prueba de decisiones técnicas actuales.
- docs/UI_TORMENTA_REFINADA_V3.md y la evolución visual aplicable al checkout.

Verifica la base y los cambios locales conforme a las instrucciones vigentes.

Contrasta el checkpoint con código y resultados reales. Si discrepan, explica
y registra la discrepancia antes de continuar. No atribuyas al chat eliminado
decisiones que no están conservadas en el repositorio.

2. OBJETIVO Y LÍMITES DE ESTA FASE

APP debe ser un copiloto conversacional natural, manos libres, con contexto
verificable del viaje, navegación y motocicleta. Mapa, garaje, mantenimiento,
combustible y bitácora alimentan esa experiencia. El núcleo debe ser útil sin
Internet. Mantén los comandos inequívocos por vía determinista y utiliza IA
para conversación, ambigüedad, referencias, resumen y contexto.

Respeta la numeración de la V4: Fase 3 = Context Engine; Fase 4 = LLM local y
personalidad; Fase 10 = perfil adaptativo. Los bloques siguientes son entregas
de trabajo, no una renumeración ni aprobación de todas las fases futuras.

3. ENTREGAS DE ESTA FASE

Prioridad vigente: completa primero la navegación propia necesaria para el
contexto de viaje, siguiendo docs/NAVEGACION_PROPIA_PLAN.md. Retoma la
integración de Gemma con el viaje cuando APP disponga de ruta vial y contexto
verificable de progreso, maniobras, estimaciones y desvío. Conserva la base
conversacional y la prueba local de Gemma ya realizadas.

A. Base conversacional y contexto:
   - Estado y memoria temporal acotados a la sesión, referencias tipadas y TTL.
   - Resolver seguimientos inequívocos y aclarar cuando falten datos/referentes.
   - Cancelación, timeout, limpieza al terminar y rechazo de resultados tardíos.
   - Reutilizar TripContextSnapshot/ContextValue y el ciclo de audio existente.

B. Herramientas verificables:
   - Consultas de lectura a viaje, batería, música y moto activa; ampliar a
     combustible, mantenimiento, historial y clima según datos disponibles.
   - Obtener cifras y estados de repositorios/proveedores. El modelo no inventa
     cálculos, ETA, autonomía, diagnósticos ni efectos de acciones externas.
   - Contratos tipados, validación de argumentos, disponibilidad, permisos,
     errores y procedencia. Confirmaciones fuera del modelo para acciones
     sensibles; reutilizar los ejecutores existentes y evitar duplicaciones.

C. LLM local experimental real:
   - LanguageModelProvider intercambiable: capacidades, generación, cancelación,
     disponibilidad y errores. Contexto mínimo y presupuesto acotado.
   - Evaluar alternativas actuales con fuentes oficiales: compatibilidad,
     licencia, tamaño, cuantización, runtime y distribución. No elegir modelos
     por menciones históricas ni prometer rendimiento sin medirlo.
   - Integrar un proveedor real. Dobles solo en pruebas identificadas, nunca
     para anunciar una IA operativa. Contemplar modelo ausente/incompatible,
     carga fallida, recursos insuficientes y recuperación.
   - Crear un prompt de sistema versionado, distinto de este prompt de trabajo:
     español claro, respuestas breves en marcha, hechos sustentados, herramientas
     permitidas y personalidad moderada. Tratar textos externos como datos,
     no como instrucciones; validar toda salida antes de ejecutar acciones.
   - Mantener órdenes esenciales si el modelo falla. No enviar contexto a nube.

D. Integración de conversación y audio:
   - Escucha, procesamiento, respuesta y ventana de seguimiento coordinados.
   - Una orden, dictado y confirmaciones comparten ciclo y foco de audio.
   - No capturar mientras habla APP. Cancelar generación/voz de forma coherente.
   - Conservar música pausada hasta cerrar el ciclo y reanudar como máximo una
     vez, tras restaurar el casco, solo cuando APP la pausó y corresponde.
   - Respetar llamadas, búsqueda musical, pausas del usuario, desconexión de
     Bluetooth y recuperación. Mantener el navegador externo al frente.

E. Personalidad básica del copiloto:
   - Español claro y natural, respuestas breves en marcha y estilo coherente.
   - Usar preferencias explícitas ya disponibles cuando corresponda.
   - La memoria nueva de esta fase es temporal y se limita a la sesión.
   - Dejar para fases posteriores la memoria adaptativa persistente, aprendizaje
     de hábitos/modismos, pantalla de recuerdos, nuevos motores de voz, wake word
     arbitrario, fine-tuning, cuenta, sincronización, SOS y servicios premium.
     No implementarlos automáticamente como continuación de este encargo.

F. Validación y cierre de esta fase:
   - Diálogos reproducibles, referencias ambiguas, datos ausentes/vencidos,
     cancelaciones, errores, pérdida de red y límites por variante.
   - Medir en hardware RAM, temperatura, batería, latencia inicial y generación
     junto con GPS, mapa/navegador, Bluetooth y STT/TTS. No certificar con mocks.
   - Registrar qué capacidades están implementadas, experimentales, probadas
     automáticamente, verificadas en dispositivo o pendientes.

4. INTEGRACIÓN Y CRITERIO DE CIERRE

Integra los estados propios de la IA (disponibilidad, procesamiento, respuesta,
seguimiento, cancelación y error) en las superficies afectadas, aplicando las
reglas de UI, audio, permisos y pruebas que ya establece el repositorio.
No rediseñes otros módulos ni edites las reglas generales como parte de la fase.

Esta fase requiere un diálogo de extremo a extremo con proveedor local real,
contexto y herramientas verificables, seguimiento temporal, cancelación y
recuperación, conservando las órdenes deterministas. Interfaces aisladas no
equivalen a completar la fase. Registra las pruebas automáticas y la validación
física por separado; si falta hardware, deja esa aceptación pendiente.
Al completar estos bloques, entrega el cierre y los pendientes; no continúes
automáticamente hacia otras fases del producto.

5. CONTINUIDAD DE ESTA FASE EN ARCHIVOS

Actualiza docs/COPILOTO_IA_RELEVO.md al comenzar un bloque, después de cada
incremento significativo y antes de terminar el turno. No esperes a agotar
tokens: una interrupción puede llegar sin aviso. El archivo debe contener:
- Objetivo activo y alcance autorizado.
- Commit/rama/worktree observados y cambios locales relevantes.
- Bloques terminados, en curso, pendientes y bloqueados.
- Decisiones y motivos, distinguiendo propuestas de decisiones implementadas.
- Archivos modificados y puntos concretos de integración.
- Pruebas: comando, resultado, evidencia y pendientes físicos por separado.
- Problemas abiertos y el próximo paso exacto, ejecutable por otro chat.
- Preguntas pendientes del usuario y lo que depende de su respuesta.

Mantén el checkpoint breve y actualizado; enlaza notas detalladas en vez de
copiar todo el historial. Actualiza también la trazabilidad existente y Estado
cuando cambie el alcance visible. Registra hechos y decisiones, sin secretos,
datos personales ni razonamiento interno. No afirmes haber guardado cambios
que no estén realmente en disco ni haber hecho commits que no existan.

Si se compacta el contexto, relee el checkpoint y verifica el árbol; continúa
desde ahí. Si falta tiempo/contexto, deja el incremento en estado identificable,
documenta trabajo parcial y comprobaciones pendientes sin marcarlo completo.

6. ARRANQUE AHORA

Recupera y verifica el estado. Comunica brevemente qué está hecho y cuál es
el siguiente incremento. Implementa ese incremento, verifica y actualiza el
relevo. No rehagas planificación que ya está resuelta ni confundas la base
contextual con una conversación libre aún no integrada.
```
