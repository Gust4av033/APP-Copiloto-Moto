# Mi Moto — evolución del garaje, entrega 1

28 de diciembre de 2026. Rama `feature/mi-moto-garage-evolution`.
Base de UI: `feature/midnight-cockpit-2-open-ui` (`b159848`); se integró el
commit `4f936b1` de `codex/moto-paint-parts` como segundo padre del merge
`61d3c44`. El SVG, la geometría Kotlin, las pruebas del contorno y la
evidencia original de la Yamaha YZF-R3 se mantienen juntos. No se reemplazó
el dibujo por otra referencia ni se cambió la identidad visual.

## Alcance funcional de esta entrega (RF-053 y RF-054 parcial)

- Garaje local sin cuenta: alta de varias motos (incluidas unidades del mismo
  modelo), una activa a la vez, selección explícita, archivo reversible y
  restauración. Guardar una moto nueva la activa; archivar la activa selecciona
  otra disponible por ID, o ninguna cuando todas están archivadas.
- SQLite de v6 a v7: el upgrade transaccional conserva IDs, usuario local,
  especificaciones, odómetro, nombre de la foto, apariencia, pintura por pieza
  y registros de mantenimiento; para cada nueva moto se genera un ID distinto.
  Índice único parcial garantiza como máximo una activa. No se usa
  REPLACE ni se eliminan fichas del usuario. Se conserva la cadena desde v1.
- El registro previo se convierte en la primera moto activa. Se conserva la
  ubicación de las fotos. Importar una foto de otra moto no elimina la foto
  de la anterior; cada mantenimiento se consulta y modifica por su moto.
- El borrador de edición y el alta son acciones diferentes; las mutaciones
  verifican el ID activo. La selección y el archivo quedan bloqueados durante
  viaje/voz y trabajo de SQLite. Aplicar, restaurar o archivar no activa GPS,
  micrófono, navegación ni Bluetooth.
- El perfil activo se refleja en las pantallas que ya leían
  `MotorcycleUiState.data.profile` (p. ej. Mi Moto y avatar). Los viajes
  finalizados existentes siguen siendo globales: no se atribuyen a la moto
  activa ni se suman al odómetro. RF-054, vincular el ID a una sesión de viaje
  desde su inicio hasta el cierre y mantenerlo inmutable, es la siguiente fase.
- Se recomienda probar con Full FieldTest y guardar una copia antes de migrar:
  una versión antigua de APP no sabe leer la base v7; no se implementa downgrade
  destructivo. Datos archivados quedan en el teléfono.

## Diseño

El garaje utiliza los componentes Midnight Cockpit existentes, una acción
primaria de registro y selección explícita, ilustración propia y estado textual.
Referencias de interacción consultadas: Open UI 1641945550 (selección),
3087329480 (vehículo protagonista) y 1926076783 (alta de registro). No se
incorporan sus activos ni se replica una interfaz externa. El editor y las
tarjetas no introducen animaciones continuas o dependencias. El control de
garaje se mantiene disponible para consulta aunque la edición esté bloqueada.

## Próximas entregas (no implementadas todavía)

1. Vincular los viajes nuevos a la moto activa sin reasignar los históricos;
   historial de lecturas de odómetro y confirmación para sumar distancias.
2. Combustible: repostajes, consumo calculado de llenado a llenado, gastos y
   autonomía estimada solo con datos suficientes; no simular sensor de nivel.
3. Mantenimiento recurrente, vencimientos próximos y notificaciones
   configurables sin avisos espontáneos durante la conducción.
4. Inspecciones manuales, bitácora y estadísticas por moto, fuentes de datos
   visibles, ficha técnica ampliada, y mejora del catálogo/editor.
5. Integración de datos útiles a preparación del viaje y al copiloto después
   de estabilizar los datos locales.
6. Diagnóstico OBD-II opcional: implementado como lectura experimental en
   reposo; ver [`MI_MOTO_OBD_II.md`](MI_MOTO_OBD_II.md) y sus pendientes
   físicos.

### Diagnóstico OBD-II / ECU (punto 6 implementado como lectura experimental)

Solicitado por el propietario como expansión para motos compatibles. La
compatibilidad no se deduce por marca, modelo, año o presencia de conector: el
propietario declara conector OBD-II de 16 pines y compatibilidad, y la ECU debe
anunciar protocolo OBD-II genérico y PIDs realmente soportados. La entrega del
punto 6 implementa lectura exclusiva en reposo, emparejada manualmente con la
moto estacionada, sin escritura ECU, borrado de DTC, test de actuadores ni
acceso a bus ajeno. El transporte inicial es Bluetooth Classic/SPP con ELM327
emparejado; no hay escaneo ni BLE. Cada lectura es una sesión única que cierra
el enlace, con caducidad de referencia, fuente/unidad/dato ausente visibles,
historial y configuración locales por moto, opt-in explícito y bloqueo durante
viaje/voz. No altera STT/TTS, palabra de activación, intercomunicador, GPS,
mapas, ciclo de audio, burbuja ni notificación. La validación automática usa
un ELM327 simulado; la compatibilidad física con adaptadores, motos reales y
la coexistencia con Y12 Pro, música y ruta de audio siguen pendientes de prueba
física. Detalle, contrato de seguridad, trazabilidad y pruebas en
[`MI_MOTO_OBD_II.md`](MI_MOTO_OBD_II.md).

## Pruebas

Se amplían MotorcycleRepositoryTest (v6 a v7 con FK, dos unidades del mismo
modelo, aislamiento de registros/pintura/fotos, archivo/restauración y
rechazo de edits obsoletos) y MotorcycleUiTest (selección, creación nueva,
bloqueo durante viaje y capturas de garaje claro/oscuro y 100/200 %).
La CI android-candidate ejecuta regresiones Full/Playstore y publica capturas.
Comprobaciones de hardware, downgrade/backup operativo, contraste al sol y
prueba real S22+ siguen pendientes. La tarea no cierra la fase 9 completa.
