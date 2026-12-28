# Mi Moto — bitácora, gastos y estadísticas

28 de diciembre de 2026. Entrega del punto 5 sobre la rama `feature/edicionmimoto`.
Base de UI: vidrio tormenta medianoche (`docs/UI_TORMENTA_REFINADA_V3.md`).

## Alcance

- Bitácora local de la moto seleccionada en Garaje: reúne recargas,
  mantenimientos, viajes GPS asociados y anotaciones manuales. Lee los
  registros de sus módulos existentes y no reasigna viajes sin moto.
- Anotaciones manuales con título, fecha, kilometraje opcional, categoría
  (repuestos y accesorios, seguro, trámites y documentación, estacionamiento
   y peajes, avería o reparación, modificación, observación y otros), costo
   opcional y notas. Se pueden editar y eliminar con
  confirmación; las de combustible y mantenimiento se editan en su módulo.
- Filtros por origen, categoría y rango de fechas inclusivo. El acceso al
  Garaje permite cambiar la moto consultada. La cronología muestra origen,
  importes registrados, kilometraje y notas según corresponda.
- Estadísticas: total histórico, mes actual y año actual; costo por km;
  gastos por categoría; gráfico de barras Compose nativo de los últimos 6
  meses. Los importes sin costo quedan fuera de los totales y se informa su
  cantidad. También muestra distancia, duración y cantidad de viajes GPS,
  evolución del odómetro con fuente de cada lectura y consumo medio calculado
  de lleno a lleno. La comparación de seis meses agrupa viajes por fecha
  de inicio y usa solo intervalos de combustible completos dentro de cada mes.
- El costo por km solo se calcula con al menos dos kilometrajes distintos
  registrados (rango mínimo–máximo entre tablero, lecturas, recargas,
  mantenimientos y bitácora) y algún costo registrado. Si faltan datos se
  muestra «No disponible» de forma explícita; no se estima ni se completa.
- La pantalla distingue datos registrados manualmente, cálculos derivados y
  datos no disponibles. Consulta el historial GPS local existente, sin activar
  sensores, permisos, voz, burbuja ni notificación.
- Todo el bloque de edición permanece bloqueado durante viaje/voz y las
  mutaciones se ejecutan en el worker de SQLite existente.

## Persistencia

SQLite sube de v10 a v11 de forma no destructiva: se agrega la tabla
`log_entries` con clave foránea a la moto y restricciones de categoría, costo
y odómetro. Los registros existentes de garaje, combustible, mantenimiento,
planes y viajes no se modifican. La actualización a v13 amplía las categorías
de bitácora: copia todas las filas conservando sus IDs y orden en una
transacción, recrea el índice y deja intactas las tablas OBD.

## UI y accesibilidad

Se reutilizan `MotoPanel`, `MotoField`, `ActionButton`, `SupportingText`,
`FilterChip` y `AlertDialog` con el tema de vidrio existente. Los estados y
filtros se identifican con texto además del color. El gráfico mensual usa
barras horizontales y etiquetas con importe para tolerar fuente grande; no
hay animaciones continuas ni dependencias nuevas. Los módulos Bitácora y
Estadísticas reemplazan el placeholder «Próximamente».

## Pruebas

Ejecutadas:

- `.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.MotorcycleLedgerTest"` — OK: unificación sin doble conteo, totales mes/año/histórico, serie de 6 meses, filtros, costo por km y datos insuficientes, validación de borradores.
- `.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.MotorcycleLedgerRepositoryTest"` — OK: persistencia, edición, borrado, aislamiento por moto y migración v10→v11.
- `.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.MotorcycleUiTest"` — OK (19 pruebas): flujo de bitácora con bloqueo en viaje y estadísticas sin doble conteo, además de las regresiones de garaje, combustible y mantenimiento.

Nota: un intento previo falló al extraer librerías nativas de Robolectric por falta de espacio temporal en disco, no por aserciones; se liberó espacio y se repitieron las pruebas.

Regresión de cierre: pasaron Full Debug (611 aprobadas), Playstore Debug
(610) y Playstore Release (534), incluidos Compose, contraste y migraciones
v10/v11/v12. Pasaron lint Full Debug y Playstore Release, los manifiestos
fusionados de Release y `bundlePlaystoreRelease`. Se revisaron capturas
Robolectric de bitácora y estadísticas en claro/oscuro a 100/200 % en
`app/build/reports/mi-moto/`.

Pendiente en dispositivo físico:

- Capturas reales en S22+ en oscuro/claro y fuente al 200 %.
