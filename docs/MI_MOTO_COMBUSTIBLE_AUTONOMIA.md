# Mi Moto — punto 3: combustible y autonomía

Base probada por el usuario: feature/mi-moto-mileage-history, f650d57.
Migración SQLite 8→9 (aditiva; también compatible con las migraciones anteriores).
Configuración de tanque y recargas por ID estable de motocicleta. Capacidad
manual confirmada en litros, no se utiliza automáticamente la ficha provisional.

- Registrar/editar/eliminar recargas completas o parciales, fecha, kilometraje,
  litros o galones estadounidenses (1 gal US = 3.785411784 L), costo total USD
  opcional. Se guarda volumen en mililitros y dinero en centavos.
- Una recarga puede registrar explícitamente una lectura actual del tablero
  de hoy, sin sumar GPS. Es opcional, atómica y no disponible al editar
  registros pasados; borrar la recarga no revierte la lectura confirmada.
- Consumo ponderado de intervalos entre llenados completos: distancia total
  dividida entre litros efectivamente repuestos (parciales intermedias y llenado
  final). Excluye la compra inicial. El costo/km se oculta si falta algún precio
  de los intervalos válidos. Gasto total muestra solo costos informados.
- Autonomía = capacidad conocida + parciales desde el último tanque lleno
  menos consumo estimado según el kilometraje registrado. Sin dos llenados
  completos separados por distancia, capacidad, kilometraje válido o con
  estimación incoherente por encima de la capacidad, no se muestra autonomía.
  Alerta visual orientativa bajo 20%; no es medición ni garantía de alcance.
  Sin alertas de voz, sin lectura OBD, sin GPS en vivo, sin sensores nuevos.
- Solo en reposo y con audio inactivo se pueden hacer cambios. Sin permisos,
  dependencias, modificación de navegación, captura GPS o ciclo de voz.

## Prueba S22+
1. Actualizar sin borrar almacenamiento. Revisar garaje, R3, mantenimiento,
   kilómetros e historial GPS existente.
2. Configurar capacidad real. Crear un llenado completo con km de tablero.
   No debe aparecer consumo antes de dos llenados separados por distancia.
3. En un escenario de prueba, registrar parcial y segundo lleno con kilometraje
   posterior. Confirmar unidades y costo/km. Actualizar el tablero en Kilometraje
   o marcar la casilla explícita al guardar una recarga de hoy.
4. Cambiar de moto. No debe heredar tanque ni recargas. Restaurar la anterior.
5. Editar y eliminar registros; confirmar recalculo y que una lectura manual
   confirmada permanece. Verificar campos inválidos, duplicados y fechas futuras.
6. Abrir Combustible durante viaje: no se pueden registrar, borrar o cambiar
   capacidades. No se producen acciones de audio o GPS.

## Validación del punto 3

- Revisados dominio, repositorio, migración 8→9 y UI. Se corrigió una
  incoherencia al marcar una recarga de hoy como lectura actual del tablero:
  ahora se rechaza atómicamente si queda por debajo de otra recarga ya
  registrada (incluida la misma fecha). La UI refleja la misma regla.
- Pruebas ejecutadas en este entorno con SDK Android:
  `MotorcycleFuelTest`, `MotorcycleFuelRepositoryTest` y
  `MotorcycleMileageRepositoryTest` en `testFullDebugUnitTest`: aprobadas.
  El build genera además tareas de recursos y Kotlin sin errores.
- Prueba física en S22+ pendiente: actualizar sobre base v9 y repetir los seis
  pasos de la sección anterior. No se modifican permisos, GPS, audio ni voz.
