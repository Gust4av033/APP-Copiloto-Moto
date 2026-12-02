# Mi Moto: catálogo local y ficha ampliada

Nota de trabajo del 1 de diciembre de 2026. No sustituye ni renumera la
especificación V4, requisitos, arquitectura, registro de modificaciones ni
fases oficiales. Complementa [NOTA_FASE_3_AMPLIADA_MI_MOTO_2026-11-24.md](NOTA_FASE_3_AMPLIADA_MI_MOTO_2026-11-24.md).

## Base y alcance

- Rama base: `gust4av033-feature-mi-moto-catalog` (`90ebe16`), un commit sobre
  `main` (`b6bd76e`). Esta entrega corrige y normaliza esa propuesta antes de
  integrarla; no cambia dependencias, permisos ni manifiestos.
- Catálogo local de referencia para El Salvador: 11 marcas y 30 modelos, sin
  red. Los valores siguen siendo provisionales y así se declara en pantalla.
- Búsqueda por marca, modelo, cilindrada comercial y categoría; la Ignitor se
  destaca con un flag `featured`, no con un ID fijo en la UI.
- Registro manual cuando la moto no aparece: marca y modelo escritos, año,
  variante, color real y placa.
- Migración SQLite 3 → 4: añade año, variante, color real y placa sin perder
  nombre, modelo, kilometraje, foto anterior ni mantenimientos.

## Correcciones de esta entrega

| Punto | Antes | Ahora |
| --- | --- | --- |
| Tanque de la Katana SMX 200 | `2.9` interpretado como litros | `11` L; las fichas salvadoreñas publican 2.9 galones y el código lo aclara |
| ID de catálogo heredado | `hero_ignitor_125` persistido y sin radio marcado | `canonicalId()` normaliza al cargar, al guardar y en la UI; el radio marca la moto correcta |
| Selector de catálogo | Bloque en línea sin forma de cerrar sin elegir | Panel en línea con botón «Elegir moto del catálogo» / «Cerrar catálogo»; cerrar limpia la búsqueda y conserva la moto actual |
| Estado de marcas | `selectedBrandId` escrito y nunca leído | Eliminado; la marca se resuelve desde la entrada y se muestra en la lista |
| Accesibilidad del selector | Filas activas con los campos ya bloqueados | Filas y radios dependen de `profileEditable`; al salir de edición el selector se cierra |
| Texto del catálogo | «11 marcas y 30 modelos» fijo en un recurso | Texto estable; los conteos viven en el test |
| Privacidad | Placa nueva sin mención documental | `PLAY_STORE_DECLARACIONES.md` enumera la ficha local; nada sale del teléfono |

## Privacidad y límites

- La ficha completa (nombre, modelo, año, variante, color, placa, kilometraje)
  y el mantenimiento viven en `motorcycles.db`, base privada de la app, sin
  cifrado adicional. No se exportan ni se incluyen en diagnóstico o voz.
- La placa es dato personal: se guarda solo si el usuario la escribe y no se
  usa para inferir propietario, ubicación ni identidad.
- No se añaden permisos, cuentas, red ni lectura de GPS. Abrir Mi Moto no
  activa micrófono, audio ni servicios.
- Las especificaciones del catálogo son referencias, no fichas verificadas:
  el usuario puede corregirlas y la pantalla indica que «—» es no verificado.

## Efecto en otras superficies

Solo cambia Mi Moto. Inicio sigue abriendo la pantalla; Viaje, burbuja,
notificación, ajustes de voz, permisos, comandos y ciclo de audio no necesitan
acciones nuevas. El detector de movimiento y las políticas de saludo,
música y llamadas quedan intactos.

## Verificación

- Compilación y suite enfocada `testFullDebugUnitTest` filtrada a
  `Motorcycle*` y `SettingsContrastTest`.
- `MotorcyclePhotoStoreTest` falla en este entorno Windows + Robolectric
  (`GraphicsMode.NATIVE`) en las líneas 41 y 54; se reprodujo idéntico en
  `main` antes de esta entrega, por lo que no es una regresión del catálogo.
- Pendiente de prueba física: selección con guantes, búsqueda con teclado,
  rotación con el selector abierto y lectura con fuente al 200 % en el S22+.
- Capturas renderizadas: las de `MotorcycleUiTest` se generan en
  `app/build/reports/mi-moto/` al ejecutar las pruebas de captura.

## Deuda anotada

- El selector de catálogo permanece en línea y no como diálogo: con el campo de
  búsqueda dentro de un `AlertDialog`, Compose no alcanzaba reposo en las
  pruebas de UI (`AppNotIdleException`). Si se retoma el diálogo, hay que
  acotar la composición del campo y volver a medir el idling.
- Los 30 modelos comparten la ilustración de la Ignitor y el avatar 3D del
  mapa; no hay arte por modelo.
- No hay filtro por marca ni agrupación visual: la lista se ordena por marca y
  se busca con texto.
- La cilindrada comercial y la categoría se usan para búsqueda y contexto; no
  se muestran como columnas propias.
- No se cifra la base local; si se añade exportación o respaldo habrá que
  revisar esa decisión y las declaraciones de Play.
