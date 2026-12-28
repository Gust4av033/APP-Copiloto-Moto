# Mi Moto — mantenimiento preventivo avanzado

28 de diciembre de 2026. Entrega del punto 4 sobre la rama `feature/edicionmimoto`.
Base de UI: vidrio tormenta medianoche (`docs/UI_TORMENTA_REFINADA_V3.md`).

## Alcance

- Planes preventivos por moto con intervalos configurables por kilometraje,
  por fecha (meses) o ambos. APP no incluye intervalos de fabricante ni los
  deduce: el usuario carga los valores del manual de su moto.
- Estado calculado únicamente con fecha, kilometraje del tablero y servicios
  registrados: vencido, próximo, sin datos suficientes o cancelado. Si falta
  kilometraje actual del tablero, el vencimiento por km queda sin evaluar de
  forma explícita; nunca se inventa una fecha ni un odómetro.
- Registro de servicio realizado desde el plan (fecha, odómetro, notas,
  repuestos y mano de obra en USD opcionales). En un solo ciclo transaccional
  se guarda el historial y se adelanta la base del plan para calcular el
  próximo vencimiento. El servicio exige odómetro si el plan usa km y no
  permite retroceder respecto al servicio anterior.
- Edición y cancelación de planes (la cancelación conserva el historial y deja
  de mostrar recordatorios). Los planes están aislados por moto y las
  mutaciones verifican la moto activa.
- Los trabajos manuales siguen disponibles y ahora aceptan repuestos y mano de
  obra opcionales; los registros anteriores conservan sus datos sin costos.
- Recordatorio visual en el inicio de Mi Moto y en la tarjeta de Mantenimiento
  cuando hay planes vencidos. No hay notificaciones ni avisos de voz
  espontáneos: durante el viaje la edición permanece bloqueada.
- Pantalla «Estado de mi moto»: resumen de solo lectura con planes activos,
  estado textual y últimos trabajos con costo registrado.

## Persistencia

SQLite sube de v9 a v10 de forma no destructiva: `ALTER TABLE maintenance`
agrega `parts_cents`, `labor_cents` y `plan_id` (con restricciones), y se crea
`maintenance_plans` con clave foránea a la moto activa/archivada. La migración
se ejecuta en la transacción de upgrade; los registros existentes quedan con
costos y plan nulos. No se usa REPLACE ni se borran filas.

## UI y accesibilidad

Se reutilizan `MotoPanel`, `MotoField`, `ActionButton`, `SectionCard`,
`SupportingText` y el diálogo de confirmación existente. Los estados se
distinguen por texto además del color; el botón destructivo usa la jerarquía
correspondiente. Las listas respetan fuente grande (una columna en el hub) y
no agregan animaciones continuas ni dependencias.

## Pruebas ejecutadas

- `.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.MotorcycleMaintenanceTest" --tests "com.gust4av033.appcopilotomoto.MotorcycleMaintenanceRepositoryTest"` — OK: estado por fecha/km/datos faltantes, validaciones, atomicidad al completar, cancelación, aislamiento por moto, costos opcionales, migración v9→v10.
- `.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.MotorcycleUiTest"` — OK: flujos existentes de Mi Moto.
- `.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.MotorcycleFuelTest" --tests "com.gust4av033.appcopilotomoto.MotorcycleFuelRepositoryTest" --tests "com.gust4av033.appcopilotomoto.MotorcycleMileageRepositoryTest"` — OK en la entrega anterior, sin cambios en combustible.

## Pendiente físico

Captura real en S22+ en oscuro/claro y fuente al 200 %, y revisión visual
manual del formulario de plan en pantalla pequeña. Las pruebas de hardware no
aplican a este punto.
