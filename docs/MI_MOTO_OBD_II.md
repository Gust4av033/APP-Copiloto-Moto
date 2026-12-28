# Mi Moto — diagnóstico OBD-II opcional (punto 6)

28 de diciembre de 2026. Entrega del punto 6 sobre la rama `feature/edicionmimoto`.
Base de UI: vidrio tormenta medianoche (`docs/UI_TORMENTA_REFINADA_V3.md`).

## Alcance y contrato de seguridad

- Módulo **Diagnóstico OBD-II** dentro de Mi Moto, opcional, experimental y
  desactivado por defecto. No se deduce compatibilidad por marca, modelo, año o
  presencia de conector: el propietario debe activar el ajuste, declarar
  conector OBD-II estándar de 16 pines y compatibilidad, y seleccionar un
  adaptador emparejado manualmente en Ajustes de Android.
- Transporte inicial únicamente Bluetooth Classic/SPP con adaptador ELM327
  emparejado. No hay escaneo, emparejamiento ni BLE todavía.
- Lectura exclusiva y de una sola sesión: «Conectar y leer» abre la conexión,
  inicializa el adaptador, consulta PIDs/DTC y cierra siempre el enlace. No hay
  socket persistente, sondeo periódico, conexión en segundo plano ni lectura
  durante viaje o sesión de voz.
- Lista blanca estricta en `ObdReadOnlyPolicy`: solo `ATZ`, `ATE0`, `ATH0`,
  `ATL0`, `ATSP0`, `ATDPN`, `ATRV` y consultas `01XX` del bloque `0x00`–`0x20`
  más `03`, `07` y `0A`. Se rechazan `04` (borrar DTC), escrituras, actuadores,
  comandos AT libres y cualquier otro comando antes de enviarlo al enlace.
- La ECU debe anunciar un protocolo OBD-II genérico (`1`–`9` en `ATDPN`, con
  prefijo automático `A` admitido) y PIDs soportados en `0100`. Los códigos
  `NO DATA`, `UNABLE TO CONNECT` y respuestas negativas `7F` se muestran como
  **«No disponible»**, nunca como «sin códigos». `Sin códigos` solo se afirma
  cuando la ECU confirma el servicio con una respuesta válida (por ejemplo
  `43 00` en CAN).
- PIDs objetivo de esta entrega: carga calculada (`04`), temperatura de
  refrigerante (`05`), presión del colector (`0B`), régimen (`0C`), velocidad
  (`0D`), temperatura de admisión (`0F`), MAF (`10`), mariposa (`11`) y tiempo
  de motor en marcha (`1F`). Solo se consultan los que la ECU anunció como
  soportados; los anunciados sin dato se listan como ausentes.
- DTC guardados (`03`), pendientes (`07`) y permanentes (`0A`) se decodifican
  según el protocolo descubierto: los protocolos CAN incluyen byte de cantidad
  y los anteriores a CAN usan pares rellenados con ceros. La UI recuerda que
  APP no borra códigos ni modifica la ECU y que la letra P/C/B/U no es un
  diagnóstico mecánico.
- Cada instantánea conserva fuente (`BLUETOOTH_CLASSIC_SPP` o `SIMULATOR`),
  captura con reloj de pared y monotónico, protocolo, PIDs anunciados,
  lecturas con hex crudo, tensión del adaptador (`ATRV`, atribuida al
  adaptador y no a la ECU), DTC y vigencia de referencia de 300 s. Los datos
  quedan solo en este teléfono.
- Las pruebas automáticas usan un ELM327 simulado. La UI declara que la
  validación es con simulador y que la compatibilidad con adaptadores y motos
  reales está pendiente de prueba física. No se declara compatibilidad física
  ni se inventan intervalos o datos de fabricante.

## Persistencia

SQLite sube de v11 a v12 de forma no destructiva y aditiva:

- `obd_settings`: una fila por moto (clave primaria y clave foránea con
  borrado en cascada), con opt-in, adaptador, conector, declaración de
  compatibilidad y fecha de actualización.
- `obd_sessions`: instantáneas con clave foránea a la moto e índice por moto y
  fecha descendente. Se guardan JSON de lecturas/PIDs/DTC, fuente, tiempos,
  protocolo, tensión y vigencia.
- No se borra historial al cambiar la configuración ni se usa `REPLACE`. Las
  escrituras verifican la moto activa y rechazan borradores inválidos o
  instantáneas de otra moto. Los datos existentes de garaje, combustible,
  mantenimiento y bitácora se conservan en la migración.

## UI, permisos y efectos

- Pantalla `MotorcycleObdScreen` dentro del módulo `OBD` del hub Mi Moto.
  Reutiliza `MotoPanel`, `ActionButton`, `SupportingText`, `FilterChip`,
  `HorizontalDivider`, `FlowRow` y el tema de vidrio existente; sin
  dependencias nuevas ni animaciones continuas. Un solo panel protagonista
  según haya o no lectura reciente.
- La pantalla muestra avisos de experimental/solo lectura/local, estado de
  pausa en viaje/voz, configuración con estados textuales (activado,
  conector seleccionado, compatibilidad declarada, adaptador seleccionado),
  lista de adaptadores Bluetooth emparejados, lectura única con cancelar y
  reintentar, última lectura, historial paginado con detalle desplegable,
  etiqueta explícita de simulador cuando corresponde y errores recuperables.
- Android 12+ usa `BLUETOOTH_CONNECT` mediante un lanzador de permiso propio
  con explicación visible en la pantalla; Android 11 y anteriores declaran
  `BLUETOOTH` con `maxSdkVersion="30"`. Se añade
  `android.hardware.bluetooth` como `required="false"`. No se usa escaneo ni
  `cancelDiscovery`.
- Orquestación en `MainActivity`: ejecutor dedicado distinto del worker de
  SQLite, tiempo máximo total de 30 s, cierre del enlace al cancelar, al
  iniciar viaje/voz o recuperación de audio, al cambiar de moto o al destruir
  la actividad. Un resultado tardío o cancelado no se guarda ni pisa la UI.
- Sin cambios en STT/TTS, palabra de activación, control de intercomunicador,
  GPS, mapas/navegación, ciclo de audio, burbuja ni notificación: OBD no se
  inicia desde viaje, voz, burbuja ni segundo plano, por lo que no añade
  efectos en esos canales. La burbuja y la notificación no muestran OBD.

## Trazabilidad de capacidad, UI y prueba

| Capacidad | Efecto visible | Evidencia automática | Pendiente físico |
|---|---|---|---|
| Política de solo lectura y protocolo cerrado | Solo lectura experimental; sin borrar DTC | `MotorcycleObdTest`: lista blanca, negativas, protocolo, PIDs y DTC | Comandos reales contra ELM327/ECU |
| Sesión única en reposo y cierre | Panel de pausa en viaje, leer/cancelar/reintentar | `MotorcycleUiTest.obd*`; `MotorcycleObdTest` de cancelación/timeout; wiring `MainActivity` | Prueba con adaptador real y coexistencia con intercomunicador/música/ruta |
| Configuración y adaptadores emparejados | Chips, declaración, lista y estado guardado | `MotorcycleUiTest.obdConfiguration*`; `MotorcycleObdTest` de borradores | Lista/permiso reales en S22+ |
| Persistencia v12 por moto | Última lectura e historial detallado | `MotorcycleObdRepositoryTest`: migración v11→v12, aislamiento, FK en cascada y rechazos | Copia/actualización real desde versión anterior |
| Simulador vs hardware | Etiqueta de simulador y aviso de validación pendiente | `MotorcycleUiTest.obdReading*`; capturas Robolectric del panel OBD | Capturas S22+ oscuro/claro/200 % y lectura OBD-II real en moto compatible |

## Pruebas ejecutadas

- `.\gradlew.bat :app:testFullDebugUnitTest --tests "com.gust4av033.appcopilotomoto.MotorcycleObdTest" --tests "com.gust4av033.appcopilotomoto.MotorcycleObdRepositoryTest" --tests "com.gust4av033.appcopilotomoto.DistributionTest" --tests "com.gust4av033.appcopilotomoto.MotorcycleUiTest"` — OK: 11 pruebas OBD de dominio (lista blanca, lectura simulada, configuración, protocolos, PIDs, DTC CAN/no CAN, fallos y cancelación), 3 de repositorio (v12, aislamiento, cascada y migración v11→v12), matriz de permisos fusionada y 21 pruebas de UI de Mi Moto (incluye flujos OBD, bloqueo en viaje, errores, historial y capturas del panel OBD en oscuro/claro 100/200 %). `SettingsContrastTest` se ejecuta en la regresión integral.

### Regresión y punto de continuación

Las suites completas `testFullDebugUnitTest`, `testPlaystoreDebugUnitTest` y
`testPlaystoreReleaseUnitTest` terminaron correctamente en ejecuciones separadas.
Full Debug registró 611 casos (609 aprobados y 2 omitidos), incluidos los cinco
de `SettingsContrastTest`. Pasaron `lintFullDebug` y `lintPlaystoreRelease`.
`bundlePlaystoreRelease` quedó bloqueado en R8 por falta de espacio en C:.
Las capturas OBD de Robolectric al 100 y al 200 % son idénticas dentro de cada
tema: sirven para inspeccionar el panel, pero no acreditan el escalado.

Al retomar el punto 5, integrar los viajes asociados en la cronología, el
filtro por fecha, las categorías de avería/modificación y las estadísticas de
duración, distancia, evolución del odómetro, consumo histórico y comparación
entre períodos. Las estadísticas actuales se centran en gastos.

## Pendientes de prueba física

- Adaptador ELM327 Bluetooth Classic/SPP real, emparejado manualmente y conectado
  al puerto OBD-II de una moto compatible; verificar inicialización, PIDs
  anunciados, DTC reales y cierre/desconexión.
- Coexistencia con Y12 Pro/intercomunicador, música y ruta de audio del viaje
  en S22+ (sin interferir con micrófono, foco ni reconexión de casco).
- Capturas reales en S22+ en oscuro/claro y fuente al 200 %, contraste a la luz
  del sol y revisión manual de textos largos.
- Validación de compatibilidad por moto/protocolo: APP no afirma que una moto
  concreta sea compatible sin esta prueba.
