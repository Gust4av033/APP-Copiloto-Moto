# Estado y dirección de APP — 28 de diciembre de 2026

## Visión y alcance
APP es un asistente conversacional manos libres para motociclistas. Los módulos aportan contexto verificable a la conversación; no deben convertir el producto en una simple aplicación de gestión de motos. La especificación V4 y los requisitos originales siguen siendo la referencia normativa; esta nota no aprueba cambios de alcance ni renumera fases.

## Estado por capacidad
| Capacidad | Estado de la rama de evolución |
|---|---|
| Activación, Bluetooth, multimedia y órdenes | Implementado; existen pruebas de campo previas con S22+/Y12 Pro. Regresión de la versión actual pendiente de acreditar. |
| Waze/Maps, contexto y navegación propia | Implementación progresiva; distinguir solicitud externa, observación, ruta calculada y distancia lineal. |
| Mapa y búsqueda | MapLibre, búsqueda Geoapify y preparación de destino. Cálculo vial experimental con Valhalla local y grafo de El Salvador en el árbol de trabajo. Validación en el S22+ pendiente. |
| Clima e historial GPS | Superficies y datos disponibles según permisos y fuente; no simular información ausente. |
| Garaje y pintura | Varias motos locales, activa única, archivo reversible, catálogo provisional, SVG por piezas y foto. |
| Kilometraje | Viajes asociados al ID de moto desde inicio; anteriores sin atribución retroactiva. Suma GPS explícita y sin duplicados. |
| Combustible | Recargas, consumo lleno a lleno, costo y autonomía estimada condicionada a datos suficientes. |
| Mantenimiento | Planes configurables, vencimientos visuales, historial y costos; sin intervalos inventados ni avisos de voz espontáneos. |
| Bitácora | Gastos, anotaciones, filtros y estadísticas por moto. |
| OBD-II | Experimental, opcional, solo lectura, Bluetooth Classic/SPP con adaptador emparejado, sin conexión durante viaje. Compatibilidad física no acreditada aquí. |
| Copiloto IA | Piloto de Campo con consulta vial local y descarga de Gemma desde Ajustes. Diálogo abierto y validación física del piloto pendientes. |
| Seguimiento por voz | Primer caso de lectura de batería con referencia temporal por viaje. Ver [alcance y comprobaciones](COPILOTO_IA_PRIMER_INCREMENTO.md). |
| Personalización | Pendientes voz natural avanzada, aprendizaje individual de expresiones y wake word arbitrario validado. |

## Arquitectura y datos
Android nativo, un módulo app, UI Compose y estado compartido. TripVoiceService y coordinadores gestionan el ciclo de voz/audio; TripRepository conserva recorridos; MotorcycleRepository y módulos especializados gestionan el garaje y datos asociados. SQLite de Mi Moto llega a v13 según las notas de entrega; conservar migraciones no destructivas, IDs, fotos e historial. No instalar una versión anterior sobre una base nueva sin estrategia de compatibilidad.

La búsqueda usa un Worker configurable en FieldTest y endpoint por defecto en otras variantes. No publicar secretos. Los datos locales, las consultas de red y los permisos deben inventariarse por separado. OBD no escribe ECU ni borra códigos; simulación no es lectura física.

## Prioridades propuestas

La revisión del 29-12-2026 recupera las fuentes del encargo, contrasta el núcleo
conversacional con el código y deja un prompt de trabajo reconstruido en
[Copiloto IA: continuidad](COPILOTO_IA_CONTINUIDAD.md). Es planificación y
recuperación documental; no incorpora todavía un LLM ni conversación abierta.

El propietario priorizó la navegación propia como fuente de contexto antes de
integrar el LLM al viaje. La secuencia actual para esa fase es motor vial local,
progreso y maniobras verificables, y luego diálogo. Ver
[navegación propia](NAVEGACION_PROPIA_PLAN.md#prioridad-vigente-para-el-copiloto-ia).

1. Cerrar regresión de la rama de Mi Moto: migraciones, aislamiento por vehículo, GPS, costos y bloqueos en viaje; OBD con hardware compatible.
2. Integrar una baseline reproducible, con pruebas Full y Playstore, lint y APK identificado; revisar divergencias antes de fusionar.
3. Retomar el núcleo conversacional: diálogo encadenado, contexto de viaje, consultas de solo lectura a módulos, confirmaciones para acciones sensibles y cancelación.
4. Evaluar TTS natural, pronunciación bilingüe y modismos; investigar wake word personalizable sin bloquear el núcleo.
5. Preparar candidato Play con auditoría de permisos, privacidad, licencias, firma y prueba física. No declarar publicación ni aprobación sin evidencia de Console.

## Evidencia y límites
Las notas de cada entrega registran pruebas históricas y protocolos. Esta actualización documental no ejecutó Gradle ni pruebas físicas. Una capacidad implementada no equivale a estable. Mantener evidencia por versión, variante, dispositivo, casco y resultado observado. No atribuir al modelo de lenguaje cifras que deben proceder de repositorios o proveedores reales.

## Git
Consolidación del 28-12-2026: la base funcional revisada es `d4db878`, punta de `feature/edicionmimoto`, que contiene los 42 commits posteriores a `origin/main` (`740f05e`). Incluye el piloto Geoapify. La integración en `main` es por avance directo, sin resolver conflictos ni combinar variantes históricas divergentes. `feature/copiloto-ia` parte de la misma base consolidada para continuar.

Se conservan dos worktrees: el repositorio principal para `main` y el worktree de Codex para `feature/copiloto-ia`. Las ramas locales históricas y configuraciones ignoradas se respaldaron fuera del repositorio antes de retirar worktrees redundantes. La limpieza no acredita por sí misma estabilidad física de voz, Bluetooth, GPS u OBD.

Validación de esta consolidación: `assembleFullFieldTest`, `assemblePlaystoreDebug`, `testFullDebugUnitTest` y `testPlaystoreDebugUnitTest` terminaron con `BUILD SUCCESSFUL`. Ambas suites registran 613 casos, cero fallos y cero errores; Full omite 2 y Play omite 3. Incluyen las pruebas de UI y contraste existentes. No se cambió lógica ni UI; no se repitieron capturas ni lint en esta consolidación. La prueba física de la versión actual sigue pendiente.
