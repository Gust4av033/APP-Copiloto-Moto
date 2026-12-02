# Fase 3 · Mi Moto

Fecha: 2026-12-02
Rama: `feature/ui-cockpit-glass`
Base: Fase 2 (`e681a36`)

## Objetivo

Llevar Mi Moto al lenguaje Cockpit Glass sin mover validación, persistencia ni
reglas de bloqueo fuera de `MotorcycleRepository` y `MotorcycleUiState`.

## Entregado

- `MotorcycleScreen` usa `CockpitNotice` para estado local, bloqueo por viaje,
  lectura, errores y avisos de foto/mantenimiento.
- La ficha usa `CockpitTextField`, nuevo envoltorio del kit sobre
  `OutlinedTextField`, porque `CockpitNumericInput` solo acepta dígitos y el
  kilometraje manual admite coma, punto y hasta tres decimales.
- Las acciones conservan `ActionButton` primario/destructivo y sus motivos de
  deshabilitado; los objetivos táctiles siguen por encima de 48 dp.
- GPS de Mi Moto usa `CockpitMetricTile` y `CockpitKeyValueRow`; la distancia
  sigue siendo independiente del odómetro y el reintento mantiene su permiso.
- Los registros de mantenimiento muestran fecha, kilometraje y vencimientos con
  filas clave-valor del kit. El diálogo de borrado y los campos editables
  conservan sus textos, claves y comportamiento.
- No se agregaron permisos, efectos de audio ni activación de GPS al dibujar.

## Corrección de almacenamiento de foto

La suite completa anterior fallaba en `MotorcyclePhotoStoreTest` al borrar o
limpiar archivos en Windows. La lectura con `BitmapFactory.decodeFile` y la
limpieza del archivo temporal podían dejar asas abiertas. `MotorcyclePhotoStore`
ahora:

- copia la imagen a memoria con el mismo límite de 20 MB;
- valida dimensiones y MIME de imagen antes de decodificar;
- lee EXIF desde memoria y decodifica la foto desde bytes;
- lee la foto guardada con `inputStream().use`, sin retener el archivo.

El resultado conserva el recorte a 1280 px, la orientación EXIF, la eliminación
de metadatos y la foto privada. La prueba mantiene la comprobación de que no se
conserva la ubicación de origen.

## Pruebas

```powershell
./gradlew compileFullDebugKotlin
./gradlew testFullDebugUnitTest --tests "*MotorcycleUiTest" `
  --tests "*MotorcycleRepositoryTest" --tests "*MotorcyclePhotoStoreTest"
```

Resultado: compilación correcta y las tres suites en verde. Las capturas se
regeneraron en `app/build/reports/mi-moto/` para noche/día y texto al 100/200 %.

## Pruebas físicas pendientes

- Editar ficha y mantenimiento con teclado real y texto al 200 %.
- Elegir y quitar foto desde la galería real, comprobando que no se solicita
  acceso total y que la copia privada sobrevive al reinicio.
- Confirmar que la edición sigue bloqueada durante viaje, voz y recuperación de
  audio, y que el reintento no activa GPS ni micrófono.
- Revisar contraste y legibilidad de avisos y filas en oscuro, claro y brillo
  bajo.

## Fuera de alcance

- No se toca el mapa de Viaje, Comandos ni las subpantallas de Ajustes.
