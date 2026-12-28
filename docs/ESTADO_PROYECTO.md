# Estado y dirección de APP — 28 de diciembre de 2026

## Visión y alcance
APP es un asistente conversacional manos libres para motociclistas. Los módulos aportan contexto verificable a la conversación; no deben convertir el producto en una simple aplicación de gestión de motos. La especificación V4 y los requisitos originales siguen siendo la referencia normativa; esta nota no aprueba cambios de alcance ni renumera fases.

## Estado por capacidad
| Capacidad | Estado de la rama de evolución |
|---|---|
| Activación, Bluetooth, multimedia y órdenes | Implementado; existen pruebas de campo previas con S22+/Y12 Pro. Regresión de la versión actual pendiente de acreditar. |
| Waze/Maps, contexto y navegación propia | Implementación progresiva; distinguir solicitud externa, observación, ruta calculada y distancia lineal. |
| Mapa y búsqueda | MapLibre, búsqueda Geoapify mediante Worker, preparación explícita de destino; validar red, límites, errores y rutas. |
| Clima e historial GPS | Superficies y datos disponibles según permisos y fuente; no simular información ausente. |
| Garaje y pintura | Varias motos locales, activa única, archivo reversible, catálogo provisional, SVG por piezas y foto. |
| Kilometraje | Viajes asociados al ID de moto desde inicio; anteriores sin atribución retroactiva. Suma GPS explícita y sin duplicados. |
| Combustible | Recargas, consumo lleno a lleno, costo y autonomía estimada condicionada a datos suficientes. |
| Mantenimiento | Planes configurables, vencimientos visuales, historial y costos; sin intervalos inventados ni avisos de voz espontáneos. |
| Bitácora | Gastos, anotaciones, filtros y estadísticas por moto. |
| OBD-II | Experimental, opcional, solo lectura, Bluetooth Classic/SPP con adaptador emparejado, sin conexión durante viaje. Compatibilidad física no acreditada aquí. |
| Conversación abierta | Pendiente como experiencia completa: diálogo contextual, memoria temporal, herramientas y aclaraciones. |
| Personalización | Pendientes voz natural avanzada, aprendizaje individual de expresiones y wake word arbitrario validado. |

## Arquitectura y datos
Android nativo, un módulo app, UI Compose y estado compartido. TripVoiceService y coordinadores gestionan el ciclo de voz/audio; TripRepository conserva recorridos; MotorcycleRepository y módulos especializados gestionan el garaje y datos asociados. SQLite de Mi Moto llega a v13 según las notas de entrega; conservar migraciones no destructivas, IDs, fotos e historial. No instalar una versión anterior sobre una base nueva sin estrategia de compatibilidad.

La búsqueda usa un Worker configurable en FieldTest y endpoint por defecto en otras variantes. No publicar secretos. Los datos locales, las consultas de red y los permisos deben inventariarse por separado. OBD no escribe ECU ni borra códigos; simulación no es lectura física.

## Prioridades propuestas
1. Cerrar regresión de la rama de Mi Moto: migraciones, aislamiento por vehículo, GPS, costos y bloqueos en viaje; OBD con hardware compatible.
2. Integrar una baseline reproducible, con pruebas Full y Playstore, lint y APK identificado; revisar divergencias antes de fusionar.
3. Retomar el núcleo conversacional: diálogo encadenado, contexto de viaje, consultas de solo lectura a módulos, confirmaciones para acciones sensibles y cancelación.
4. Evaluar TTS natural, pronunciación bilingüe y modismos; investigar wake word personalizable sin bloquear el núcleo.
5. Preparar candidato Play con auditoría de permisos, privacidad, licencias, firma y prueba física. No declarar publicación ni aprobación sin evidencia de Console.

## Evidencia y límites
Las notas de cada entrega registran pruebas históricas y protocolos. Esta actualización documental no ejecutó Gradle ni pruebas físicas. Una capacidad implementada no equivale a estable. Mantener evidencia por versión, variante, dispositivo, casco y resultado observado. No atribuir al modelo de lenguaje cifras que deben proceder de repositorios o proveedores reales.

## Git
Al corte previo a estos commits documentales, feature/edicionmimoto estaba 38 commits por delante de main y ninguno por detrás. main no contiene todavía toda esta evolución. La rama feat/geoapify-search-pilot también tenía un commit exclusivo; comprobar ascendencia y diferencias antes de integrar. No borrar ramas ni fusionar automáticamente por esta nota.
