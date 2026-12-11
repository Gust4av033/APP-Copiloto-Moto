# Mi Moto: catálogo local y ficha ampliada

Nota de trabajo del 1 de diciembre de 2026. No sustituye ni renumera la
especificación V4, requisitos, arquitectura, registro de modificaciones ni
fases oficiales. Complementa [NOTA_FASE_3_AMPLIADA_MI_MOTO_2026-11-24.md](NOTA_FASE_3_AMPLIADA_MI_MOTO_2026-11-24.md).

## Base y alcance

- Rama base del commit `548de3f`: `gust4av033-feature-mi-moto-catalog`
  (`90ebe16`), un commit sobre `main`. El tip `f72fa84` de esta entrega vive en
  `codex/mi-moto-cockpit-pro` sobre `feature/fase-3-mapa-principal-copilot`
  (`afb9fb3`); no cambia dependencias, permisos ni manifiestos.
- Catálogo local de referencia para El Salvador: 11 marcas y 31 modelos, sin
  red. Los valores siguen siendo provisionales y así se declara en pantalla.
  La Yamaha YZF-R3 se añadió el 2026-12-10 con referencia visual oficial de
  Estados Unidos 2027; no se afirma disponibilidad local.
- Búsqueda por marca, modelo, cilindrada comercial y categoría; la Ignitor se
  destaca con un flag `featured`, no con un ID fijo en la UI.
- Registro manual cuando la moto no aparece: marca y modelo escritos, año,
  variante, color real y placa.
- Migración SQLite v4 → v5 (cadena `oldVersion < N` desde v1, no destructiva):
  v4 añadía año, variante, color real y placa; v5 añade `visual_style`,
  `body_color`, `accent_color` y `use_photo`, sin perder nombre, modelo,
  kilometraje, foto anterior ni mantenimientos. Base local `motorcycles.db`
  en `version = 5`.

## Correcciones de esta entrega

| Punto | Antes | Ahora |
| --- | --- | --- |
| Tanque de la Katana SMX 200 | `2.9` interpretado como litros | `11` L; las fichas salvadoreñas publican 2.9 galones y el código lo aclara |
| ID de catálogo heredado | `hero_ignitor_125` persistido y sin radio marcado | `canonicalId()` normaliza a `hero_ignitor125` al cargar, al guardar y en la UI; el radio marca la moto correcta |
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

El cambio propio de esta entrega solo toca Mi Moto. Inicio sigue abriendo la
pantalla; Viaje, burbuja, notificación, ajustes de voz, permisos, comandos y
ciclo de audio no necesitan acciones nuevas. El detector de movimiento y las
políticas de saludo, música y llamadas quedan intactos.
Nota: la rama base `codex/mi-moto-cockpit-pro` incluye además commits no
relacionados con Mi Moto (mapa/clima, capas, vegetación, `FieldLog`, seguimiento
de ruta, STT); separarlos es una recomendación de integración, no un cambio de
esta nota.

## Verificación

- **Correcciones de esta revisión (`cockpit-profix`):**
  1. El tip original no compilaba porque `import androidx.compose.material3.*`
     sombreaba `com.gust4av033.appcopilotomoto.R` (`R.string` no resolvía);
     se añade `import com.gust4av033.appcopilotomoto.R`. El commit original
     `f72fa84` afirmaba que compilación/XML/diff pasaban; no era cierto.
     `quadraticBezierTo` → `quadraticTo` (deprecación). Con esto
     `:app:compileFullDebugKotlin` termina BUILD SUCCESSFUL.
  2. `Glass.kt` usaba `android.graphics.Color.parseColor` para los colores
     `motorcycle*`, lo que rompía la inicialización de `Glass` y
     `CopilotThemeKt` en pruebas JUnit planas (`Color.parseColor not mocked`)
     y tumbaba `SettingsContrastTest`. Sustituido por parsing Compose-only;
     `SettingsContrastTest` 5/5 OK y `SettingsNavigationUiTest` OK.
- Tras estos arreglos, `testFullDebugUnitTest` (Full, este entorno Windows)
  da 429 tests, **13 fallos**, 2 omitidos: `MotorcyclePhotoStoreTest` 2/2
  (conocido en Windows + Robolectric `GraphicsMode.NATIVE`, reproducido en
  `main`) y `MotorcycleUiTest` 11/11 (Robolectric `NATIVE` + capturas;
  `reveal` no encuentra/muestra nodos en este entorno). No se puede afirmar
  que la suite pase; re-ejecutar en entorno Android/Robolectric completo.
- Originalmente: compilación y suite enfocada `testFullDebugUnitTest`
  filtrada a `Motorcycle*` y `SettingsContrastTest`.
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
- En la revisión inicial, los 30 modelos compartían la ilustración de la
  Ignitor y el avatar 3D del mapa. Los lotes y el editor posteriores añadieron
  arte por ID; esta deuda se conserva como histórico.
- No hay filtro por marca ni agrupación visual: la lista se ordena por marca y
  se busca con texto.
- La cilindrada comercial y la categoría se usan para búsqueda y contexto; no
  se muestran como columnas propias.
- No se cifra la base local; si se añade exportación o respaldo habrá que
  revisar esa decisión y las declaraciones de Play.


## Arte por ID — cockpit-profix, revisión 2026-12-03

Objetivo actualizado por el usuario: **la versión más reciente verificable de cada
modelo**, preservando los 30 IDs y los datos guardados. No se interpreta el año de
publicación de una ficha, un copyright ni una oferta como año del modelo.
La lista completa se enumeró en el chat antes de modificar código.

### Alcance real y limitaciones de las referencias

**8 aproximaciones específicas con rasgos parcialmente corroborados; 22 fallbacks.
Ningún dibujo se declara reproducción exacta ni certificación de la última versión.**
Las fuentes de búsqueda/open/image-query proporcionaron texto, descripciones de
imágenes indexadas y enlaces. Las aperturas de imágenes/PDF devolvieron marcadores
`ImageDisplayed`, sin píxeles inspeccionables en esta sesión: no se afirma haber
contrastado visualmente cada contorno. Los perfiles laterales localizados se
contrastaron con fichas y páginas oficiales cuando fue posible. Las proporciones,
curvas, radios decorativos y trazos son interpretación original, no medidas OEM.
Falta una revisión visual directa para elevar estos ocho bocetos a fidelidad confirmada.
Las otras 22 motos mantienen el rótulo explícito de dibujo genérico pendiente.

La columna año describe la fuente más reciente localizada, **no modifica** el año
personal guardado ni el catálogo técnico. CBF150S requiere comparar la imagen indexada
anterior con la unidad 2027: se marca parcial, sin prometer actualización confirmada.
La NS200 vigente de fabricante y UMA coincide en horquilla invertida; no se usa
la silueta anterior de horquilla convencional. No hay sustituciones entre mercados.

| ID | Modelo | Mercado / versión localizada | Arte | Fuente y rasgos / pendientes |
|---|---|---|---|---|
| `akt_gt125` | Akt GT 125 | SV; año no confirmado | Fallback pendiente | [Fuente](https://aktmotos.com/el-salvador/gt-125). Ficha vigente localizada; perfil lateral de la versión vigente no corroborado. |
| `bajaj_boxer150` | Bajaj Boxer BM 150 | SV; vigente sin año | Específico parcial | [Fuente](https://www.bajajauto.com/es-sv/bikes/boxer-bm150). Faro redondo, asiento largo, doble amortiguador y ruedas de aleación de 17; ambos tambores. |
| `bajaj_discover125` | Bajaj Discover 125 Disc | SV; vigente sin año | Fallback pendiente | [Fuente](https://www.bajajauto.com/es-sv/bikes/discover-125-disc). Disco delantero y asiento corroborados; imagen lateral encontrada de Ecuador no se traslada a SV. |
| `bajaj_ns200` | Bajaj Pulsar NS200 FI | SV; vigente sin año | Específico parcial | [Fuente](https://www.bajajauto.com/es-sv/bikes/pulsar-ns200). Tanque angular, chasis perimetral y horquilla invertida; corroborada con UMA FI ABS. No representa necesariamente las NS antiguas. |
| `genesis_gka150` | Genesis GKA 150 | SV; año no confirmado | Fallback pendiente | [Fuente](https://genesis-sv.com/motocicletas/). GKA 150 localizada; no se equipara GKA 150G sin verificar versión. |
| `freedom_fire125` | Freedom Fire 125 | SV; vigente sin año | Fallback pendiente | [Fuente](https://motosfreedom.com.sv/product/fire-125/). Página oficial vigente localizada; falta corroborar perfil lateral actual. No intercambiar Fire 125/150 ni Life 110/150 por similitud del nombre. |
| `freedom_fire150` | Freedom Fire 150 | SV; vigente sin año | Fallback pendiente | [Fuente](https://motosfreedom.com.sv/product/fire-150/). Página oficial vigente localizada; falta corroborar perfil lateral actual. No intercambiar Fire 125/150 ni Life 110/150 por similitud del nombre. |
| `freedom_fxr200` | Freedom FXR 200 | SV; vigente sin año | Fallback pendiente | [Fuente](https://motosfreedom.com.sv/product/fxr-200/). Página oficial vigente localizada; falta corroborar perfil lateral actual. No intercambiar Fire 125/150 ni Life 110/150 por similitud del nombre. |
| `freedom_cr5250` | Freedom CR5 250 | SV; vigente sin año | Fallback pendiente | [Fuente](https://motosfreedom.com.sv/product/cr5-250-cc/). Página oficial vigente localizada; falta corroborar perfil lateral actual. No intercambiar Fire 125/150 ni Life 110/150 por similitud del nombre. |
| `freedom_life110` | Freedom Life 110 | SV; vigente sin año | Fallback pendiente | [Fuente](https://motosfreedom.com.sv/product/life-110/). Página oficial vigente localizada; falta corroborar perfil lateral actual. No intercambiar Fire 125/150 ni Life 110/150 por similitud del nombre. |
| `hero_ecodeluxe` | Hero Eco Deluxe | SV; vigente sin año | Específico parcial | [Fuente](https://heromotos.com.sv/trabajo/eco-deluxe/). Asiento largo, máscara de faro, cinco radios, doble amortiguador y tambor; PDF de apoyo publicado en ruta 2024/10. |
| `hero_ignitor125` | Hero Hero Ignitor 125 | SV; año vigente no confirmado | Específico parcial | [Fuente](https://heromotos.com.sv/urbanas/ignitor-125/). Máscara angular, tanque urbano, disco delantero y doble amortiguador. Imagen indexada vigente; apertura HTML falló. PDF 2023 corrobora mecánica, no prueba año 2025 ni última generación. |
| `hero_hunk150xtec` | Hero Hunk 150 XTEC | SV; vigente sin año confirmado | Específico parcial | [Fuente](https://heromotos.com.sv/urbanas/hunk-150-xtec/). Tanque voluminoso, cola elevada, escape compacto y monoamortiguador. Se descarta manual enlazado cuyo encabezado dice Hunk 160 XTEC. |
| `honda_cb100` | Honda CB100 | SV; año no confirmado | Fallback pendiente | [Fuente](https://www.honda.sv/honda-motos-trabajo). No se obtuvo referencia lateral inequívoca de la última versión CB100. |
| `honda_cb125f` | Honda CB125F Twister | SV; 2027 declarado | Fallback pendiente | [Fuente](https://www.honda.sv/motos-honda-catalogo/honda-cb125f-twister). Ficha 2027 confirmada; referencia visual localizada de Perú 2025 no se reutiliza. |
| `honda_cbf150s` | Honda CBF150S | SV; 2027 declarado | Específico parcial | [Fuente](https://www.honda.sv/motos-honda-catalogo/cbf-150s). Perfil utilitario, parrilla y llantas de aleación en imagen oficial indexada. La imagen indexada estaba asociada a oferta 2026: geometría aproximada, continuidad 2027 no probada. |
| `honda_xblade160` | Honda X-Blade | SV; 2027 declarado | Fallback pendiente | [Fuente](https://www.honda.sv/motos-honda-catalogo/honda-x-blade). Ficha vigente confirmada; falta corroborar perfil y máscara de la unidad 2027. |
| `honda_xr150l` | Honda XR150L | Chile; año no confirmado | Fallback pendiente | [Fuente](https://motos.honda.cl/modelos/). Referencia extranjera localizada; promoción Guatemala 2023 insuficiente para versión SV más reciente. |
| `honda_dio110` | Honda Dio 110 | Guatemala; año no confirmado | Fallback pendiente | [Fuente](https://motos.honda.com.gt/scooter). Perfil de scooter localizado; no demuestra versión/cilindrada y mercado SV vigentes. |
| `katana_smx150` | Katana SMX 150 | SV; vigente sin año | Fallback pendiente | [Fuente](https://www.motocity.com.sv/producto/katana-smx-150/). Monoshock y disco delantero corroborados; silueta lateral reciente pendiente. |
| `katana_smx200` | Katana SMX 200 | SV; año no confirmado | Fallback pendiente | [Fuente](https://sv.siman.com/motocicleta-katana-smx-200-823469683/p). Monoshock corroborado; promociones Motocity de 2020/2021 no verifican versión más reciente. |
| `serpento_aspid125` | Serpento Aspid 125 | Guatemala; año no confirmado | Fallback pendiente | [Fuente](https://www.motoserpento.com/guatemala/modelos/). Modelo localizado en Guatemala. Prado SV muestra otras cilindradas recientes; no cambiar el ID ni asumir misma plataforma. |
| `serpento_krait150` | Serpento Krait 150 | Guatemala; año no confirmado | Fallback pendiente | [Fuente](https://www.motoserpento.com/guatemala/modelos/). Modelo localizado en Guatemala. Prado SV muestra otras cilindradas recientes; no cambiar el ID ni asumir misma plataforma. |
| `serpento_hurricane200` | Serpento Hurricane 200 | Guatemala; año no confirmado | Fallback pendiente | [Fuente](https://www.motoserpento.com/guatemala/modelos/). Modelo localizado en Guatemala. Prado SV muestra otras cilindradas recientes; no cambiar el ID ni asumir misma plataforma. |
| `suzuki_ax4` | Suzuki AX4 | SV; vigente sin año | Específico parcial | [Fuente](https://suzukisv.com/motocicletas/ax4/). Rines de rayos, dos tambores y doble amortiguador. No confundir con AX4 ABS colombiana; dibujo parcial sin afirmar contorno exacto. |
| `suzuki_gn125f` | Suzuki GN125-F | SV; vigente sin año | Específico parcial | [Fuente](https://suzukisv.com/motocicletas/gn125-f/). Tanque clásico, faro redondo, escape cromado, asiento escalonado, rueda trasera menor. Aleación corroborada en Suzuki Guatemala; no adoptar radios de anuncio Elektra. |
| `tvs_apache1604v` | Tvs Apache RTR 160 4V | SV; vigente sin año | Fallback pendiente | [Fuente](https://www.tvsmotor.com/es/sv/our-products/tvs-apache-rtr-160-4v). Modelo confirmado; imágenes localizadas de Panamá/Honduras no certifican versión y frenos SV. |
| `yamaha_cruxrev` | Yamaha Crux Rev | SV; vigente sin año | Fallback pendiente | [Fuente](https://yamaha-motor.com.sv/motocicletas/). Modelo vigente listado; ficha Siman corrobora dos tambores. Perfil indexado de Uruguay no sustituye variante SV. |
| `yamaha_fzfi20` | Yamaha FZ FI 2.0 | SV; vigente sin año | Fallback pendiente | [Fuente](https://yamaha-motor.com.sv/motocicletas/). FZ 2.0 listada; falta perfil inequívoco vigente, no usar FZ V4. |
| `yamaha_xtz125` | Yamaha XTZ125 | SV; vigente sin año | Fallback pendiente | [Fuente](https://mimoto.com.sv/producto/yamaha-xtz-125/). Modelo y distribuidor localizados; no trasladar la referencia visual encontrada de Filipinas. |

Fuentes complementarias y contradicciones:
- [Ignitor PDF SV publicado 2023](https://heromotos.com.sv/wp-content/uploads/2023/08/EL-SALVADOR_Ignitor125_agosto10_2023.pdf): disco delantero y doble amortiguador. No confirma modelo 2025.
- [Eco Deluxe PDF](https://heromotos.com.sv/wp-content/uploads/2024/10/FichaTecnicaEcoDeluxe.pdf): dos tambores y doble amortiguador; advierte variaciones por país.
- [NS200 FI ABS, UMA SV](https://grupouma.com/elsalvador/motos/pulsar/pulsar-ns200-fi-abs/): corrobora horquilla invertida de la oferta actual.
- [GN125F Suzuki Guatemala](https://tienda.suzuki.com.gt/tienda/producto/todos/se-puede-vender/motocicletas/suzuki-gn125f/4): corrobora aleación y escape cromado; no se importan especificaciones de otro mercado.
- [Prado SV / Serpento](https://www.prado.com.sv/catalogoserpento): Aspid 150 y Krait 200 en oferta reciente, no sustituyen Aspid 125 ni Krait 150.
- [Katana SMX150, Siman](https://sv.siman.com/motocicleta-katana-smx-150-823469675/p): entrega vía Moto City, monoshock; no prueba plataforma compartida con SMX200.
- [Crux Rev, Siman SV](https://sv.siman.com/motocicleta-yamaha-crux-rev-823475874/p): corrobora tambores y doble amortiguador, sin año de modelo verificable.

### Implementación y superficies

`MotorcycleArtworks` resuelve exclusivamente IDs canónicos (incluye alias legado).
Cada uno de los ocho modelos tiene trazos propios de tanque, lateral, máscara,
asiento, motor y escape. No se deduce plataforma compartida por cilindrada o marca.
Se reutilizan operaciones Canvas para círculos/líneas, no un vector de carrocería
entre modelos. Los Path se construyen con remember por ID, sin red, imágenes,
dependencias, 3D ni animación. Colores siguen utilizando Glass y la personalización
existente. Ficha y editor pasan el ID al mismo composable. Los estilos libres solo
se habilitan en registro manual: una elección antigua de scooter no convierte una
Ignitor en scooter. Se conserva la foto opcional y no se cambia repositorio/SQLite.
No hay efecto en permisos, GPS, voz, notificaciones ni otras pantallas.
La deuda histórica de arte común indicada arriba queda parcialmente resuelta **solo
en Mi Moto**; el avatar del mapa queda fuera de alcance.

### Pruebas de esta revisión

- Añadidas `MotorcycleArtworkTest` (asignación independiente, alias, 22 pendientes,
  ID desconocido/manual, rasgos mecánicos) y `MotorcycleArtworkUiTest` (ficha/editor
  y fallback explícito con estilo guardado incompatible).
- Intentado únicamente `:app:testFullDebugUnitTest --tests '*MotorcycleArtwork*'`.
  Bloqueado antes de compilar: Gradle no está instalado/cacheado y su wrapper
  devuelve `UnknownHostException: services.gradle.org`. El entorno reiniciado
  tampoco dispone de javac ni SDK Android verificados. No se afirma tests OK.
- Sin suite completa, APK, descargas de fotos ni colecciones de capturas. No se
  pudo inspeccionar captura local: el entorno no estaba preparado para renderizar.
- Pendiente: compilar y ejecutar ambos tests en el entorno Android preparado,
  revisar un render pequeño, confirmar perfiles actuales y ampliar los 22 pendientes.

## Reorganización de código (sin cambios visuales) — cockpit-profix

Separación de responsabilidades puramente estructural: **ningún cambio de
comportamiento, geometría, color, tamaño, anclaje, orden de capas, condición de
dibujo, ID, alias, texto, estado, guardado, validación, mantenimiento, bloqueo,
semántica accesible, `testTag`, tamaño táctil ni scroll.** No se añaden
dependencias, assets ni modelos; no se migra a JSON/SVG; SQLite intacto. La
entrada pública estable `MotorcycleIllustration` no cambia de firma ni de
resolución, y ficha (hero) y editor siguen usando el mismo resolver. La lógica
de catálogo/repositorio (`MotorcycleCatalog`, `MotorcycleRepository`,
`MotorcycleArtworks`) no depende de componentes Compose.

### Arte (`app/src/main/java/com/gust4av033/appcopilotomoto`)

- **Tipos y contrato** — `MotorcycleArtwork.kt`: `MotorcycleArtwork` (geometría
  literal SVG, ruedas, suspensión, frenos, rasgos mecánicos), `MotorcycleEngineStyle`,
  `MotorcycleHandlebarStyle`. Sin dependencias Compose.
- **Registro ID normalizado → arte** — `MotorcycleArtworks.kt`
  (`object MotorcycleArtworks`): `referenced`, `find(catalogId)`; canonicaliza
  con `MotorcycleCatalog.canonicalId` (incl. alias `hero_ignitor_125`);
  desconocido/`null` → `null`. Sin dependencias Compose.
- **Datos geométricos por modelo, archivos individuales** —
  `artwork/<Modelo>Artwork.kt`, `internal val <Modelo>Artwork`, paquete
  `com.gust4av033.appcopilotomoto.artwork`. Ocho modelos cubiertos sin tocar:
  `hero_ignitor125`, `hero_ecodeluxe`, `bajaj_boxer150`, `bajaj_ns200`,
  `hero_hunk150xtec`, `suzuki_gn125f`, `suzuki_ax4`, `honda_cbf150s`. Las 22
  motos restantes conservan el fallback genérico. Traslado literal verificado.
- **Renderizador de modelos identificados** —
  `presentation/components/ReferencedMotorcycleIllustration.kt`
  (`internal`): Canvas, `remember(art.id)` de `ParsedMotorcyclePaths`,
  `testTag("motorcycle_art_<id>")`, orden de capas idéntico, `drawWheel`.
- **Renderizador genérico de fallback** —
  `presentation/components/GenericMotorcycleIllustration.kt` (`internal`):
  silueta original; `motorcycle_art_fallback`; misma `MotorcycleAppearance`
  (`COMMUTER` forzado si hay ID sin arte); texto `motorcycle_art_pending`.
- **Pintura y utilidades compartidas** —
  `presentation/components/MotorcyclePainting.kt`: `MotorcyclePaint.color()`
  (reutilizado por editor/`PaintPicker`), `toComposePath`, `toOptionalComposePath`.
- **Punto de entrada** — `presentation/components/MotorcycleIllustration.kt`:
  `MotorcycleIllustration(appearance, modifier, catalogId)`; `Column`, rama
  arte/fallback, texto `motorcycle_art_pending`/`motorcycle_art_partial`.

### Cómo añadir un modelo posteriormente sin tocar el renderizador

1. Crear `artwork/<Modelo>Artwork.kt` con `internal val <Modelo>Artwork =
   MotorcycleArtwork(...)`, con `id` = ID canónico del catálogo (mismo paquete
   `...appcopilotomoto.artwork`); no unificar con otro modelo.
2. Registrar la val en `MotorcycleArtworks.referenced`. No se toca
   `MotorcycleIllustration`, `ReferencedMotorcycleIllustration` ni
   `GenericMotorcycleIllustration`.
3. Si hay alias heredado, añadirlo en `MotorcycleCatalog.legacyIds` (no en el arte).
4. Geometría literal: cadenas SVG en el espacio 360x210; usar `null`/omitir
   `shroud`, `visor`, `headlight`, `bellyPan`, `frame`, `frontFender`,
   `rearFender`, `rearRack`, `exhaustShield` si no aplican; elegir
   `MotorcycleEngineStyle`/`MotorcycleHandlebarStyle`. No nuevos accesorios,
   escapes intercambiables ni anclajes.
5. Ampliar `MotorcycleArtworkTest`; el modelo debe dejar de contar entre los
   pendientes. El catálogo (`MotorcycleCatalogEntry`) y la persistencia no
   cambian salvo el ID ya existente.

### Dónde se integrarán los SVG aprobados en la siguiente tarea

Aún **no** se incorporan SVG/JSON/assets. El contrato `MotorcycleArtwork`
(cadenas de ruta) y la separación `artwork/<Modelo>Artwork.kt` + renderizador
hacen que la fase futura sustituya solo los datos: reemplazar los campos `tank`,
`side`, `cowl`, `seat`, `engine`, `exhaust` y los `shroud/visor/headlight/
bellyPan/frame/frontFender/rearFender/rearRack/exhaustShield` por los `d` de los
SVG aprobados, o añadir un campo de recurso con `toComposePath`/una variante del
renderizador. La resolución `MotorcycleArtworks.find`, la entrada pública
`MotorcycleIllustration`, el `testTag`, el fallback y los colores personalizados
no cambian. Sin cambios en catálogo, repositorio, permisos ni UI en esta fase.

### Pantalla Mi Moto (`presentation/screens`)

`MotorcycleScreen.kt` sigue exportando `fun LazyListScope.MotorcycleScreen`;
el resto se extrae en archivos pequeños, `internal`, mismo paquete; el estado
(`rememberSaveable`, `key`, `LaunchedEffect`, `revision`) se conserva en el
mismo nivel lógico y no se reinicia al recomponer, abrir sheet, cambiar catálogo
ni volver atrás. Sin capas/interfaces/clases nuevas sin necesidad concreta.

- **Pantalla y coordinación de navegación** — `MotorcycleScreen.kt`
  (`MotorcycleCockpit`, `editor`/`destination`/`addMaintenance`, bloqueos por
  `editable`, KPIs, rejilla de módulos, `MotorcycleProfileEditor`/`MotorcycleModuleSheet`).
- **Hero y resumen de la moto** — `MotorcycleHero.kt` (`MotorcycleHero`,
  badge origen, foto opcional `usePhoto`, misma `MotorcycleIllustration`,
  `MotoKpi`, nombre/apodo, `motorcycle_customize_visual`).
- **Editor del perfil y apariencia** — `MotorcycleProfileEditor.kt`
  (`MotorcycleProfileEditor`, `MotorcycleDraft`, estilo libre solo sin catálogo,
  `PaintPicker`, `SpecificationControl`, foto, detalles, `pendingRevision`,
  `MotorcycleStyle.label`, `MotorcyclePaint.label`, `formatSpec`).
- **Selector de catálogo** — `MotorcycleCatalogSheet.kt`
  (`MotorcycleCatalogSheet`, búsqueda/marca, `MotorcycleCatalog.search`, manual,
  `onSelect`, IDs canónicos, conserva borrador).
- **Módulos y ficha técnica** — `MotorcycleModules.kt` (`MotoModule`,
  `MotorcycleModuleSheet`, `SpecGrid`, `MotoModuleIcon`, mantenimiento wiring,
  módulos `upcoming`).
- **Formularios y tarjetas de mantenimiento** — `MotorcycleMaintenance.kt`
  (`MaintenanceCard`, `MaintenanceForm`, `MaintenanceDraft.isValid`,
  confirmación de borrado, `pendingRevision`, `revision`).
- **Controles reutilizables exclusivos de Mi Moto** — `MotorcycleControls.kt`
  (`MotoPanel`, `MotoSheet`, `MotoField`, `SourceLink`, `specValue`;
  `MotoKpi` vive en `MotorcycleHero.kt`, `MotoModuleIcon` en `MotorcycleModules.kt`).
- Pintura/apariencia de la moto reutiliza `MotorcyclePainting.color()`; el
  catálogo/repositorio no importa Compose.

### Pruebas de esta reorganización

- Comando único ejecutado (ninguna prueba borrada ni desactivada):
  `./gradlew :app:testFullDebugUnitTest --tests "*MotorcycleArtwork*"`.
- Resultado en este entorno (Windows + JDK 21 + Android SDK local, sin red):
  `:app:compileFullDebugKotlin` BUILD SUCCESSFUL; **4 de 5 pruebas pasan**.
  `MotorcycleArtworkTest` 3/3. `MotorcycleArtworkUiTest.
  unverifiedModelRemainsExplicitlyGenericInHeroAndEditor` OK.
  `MotorcycleArtworkUiTest.heroAndEditorRenderSameModelDespiteSavedScooterStyle`
  FALLA en la línea 37 (`captureToImage().width > 0`,
  `ComposeTimeoutException`) **idéntico al baseline antes de editar** en este
  entorno (Robolectric `GraphicsMode.NATIVE`); `assertExists` del `testTag`
  correcto sí pasa. No es regresión de la reorganización; el mismo fallo existe
  en `main`/`cockpit-profix` limpio y está registrado arriba. Pendiente de
  ejecutar en entorno Android/Robolectric completo; **no se afirma que pase**.
- Traslado literal verificado con comprobación normalizada (espacios/comentarios)
  contra `git show HEAD:...MotorcycleArtworks.kt`: los 8 `MotorcycleArtwork(...)`
  idénticos (rutas SVG, `rearX/frontX/headX/headY`, radios, `spokes`, flags,
  `tailLight*`, `*Style`); cuerpo del renderizador idéntico; y cuerpo del
  fallback genérico idéntico. `git diff --check` limpio. No se producen
  capturas ni APK; no se ejecuta la suite completa.
- Limitaciones: no se hace verificación visual renderizada aquí; la prueba
  instrumentada `captureToImage` falla por el entorno; se mantienen los 22
  fallbacks y la nota de arte aproximado; revisión física pendiente como antes.

## Integración SVG aprobado: `hero_ignitor125` (Gemini) — cockpit-profix

Primera ilustración vectorial entregada por el usuario, generada con Gemini,
integrada **sin sustituirla por otro dibujo**. No se incorpora la imagen PNG de
comparación; no se rasteriza; no se añade la moto como textura; no se usa red en
ejecución; no se añaden dependencias ni assets de tipo nuevo más allá del SVG;
no se cambia el esquema SQLite; no se tocan permisos, GPS, audio, mapa, otras
pantallas, firma ni Gradle; no se desinstala ni se borran datos.

### Ubicación de la fuente SVG y asignación

- **Fuente editable original**: `app/src/main/res/raw/hero_ignitor125.svg`
  (27 329 bytes; SVG vectorial real, `viewBox="0 0 360 210"`, fondo transparente;
  no se incorpora al APK como imagen, se lee como **fuente** para regenerar).
- **Modelo asignado**: ID normalizado `hero_ignitor125`; alias legado
  `hero_ignitor_125` sigue resolviendo vía `MotorcycleCatalog.canonicalId`.
  **No se infiere compatibilidad por nombre de archivo, cilindrada ni parecido.**
  `hero_ignitor125.svg` → `hero_ignitor125`. Modelos sin SVG aprobado mantienen
  su fallback explícito; sus dibujos no cambian.
- **Metadatos separados del dibujo**:
  `artwork/HeroIgnitor125SvgArtwork.kt` (`MotorcycleSvgArtwork`). El modelo
  Kotlin `artwork/HeroIgnitor125Artwork.kt` sigue intacto.
- **Registro** `MotorcycleSvgArtworks` (`MotorcycleSvgArtwork.kt`, sin Compose):
  `find(catalogId)`; **no toca** `MotorcycleArtworks`. `MotorcycleIllustration`
  consulta primero `MotorcycleSvgArtworks.find`; si hay SVG → `SvgMotorcycleIllustration`;
  si no → `MotorcycleArtworks.find` (modelo Kotlin) → `ReferencedMotorcycleIllustration`;
  si nada → `GenericMotorcycleIllustration`. Misma entrada pública `MotorcycleIllustration`;
  misma resolución por ID y mismo recurso en **ficha y editor**; `testTag`
  `motorcycle_art_hero_ignitor125`; estilo genérico guardado no deforma la moto
  identificada; `motorcycle_art_pending`/`motorcycle_art_partial` se conservan.

### Fidelidad al SVG

`SvgVector` (`SvgVector.kt`, sin Compose) + `SvgArtworkRenderer.kt` +
`SvgMotorcycleIllustration.kt`, renderizado local con **Compose Canvas/Path**
(`PathParser`, `drawPath`, `drawCircle`, `drawOval`, `Stroke`). Se conserva:
geometría y proporciones; **orden de grupos y elementos** (orden de capas);
**huecos transparentes** (p. ej. anillo de neumático `fill="none"`, centro
transparente); `fill="none"`; colores; opacidades (`opacity`, sin alterar alfa);
ancho de trazo; extremos (`stroke-linecap`, p. ej. `round`) y uniones
(`stroke-linejoin`); curvas Bézier y arcos; `fill-rule`. **Escala uniforme** según
`viewBox`, centrado, sin recortes; **rutas construidas una sola vez por recurso**
(`remember(art.id)`, `parsePaths()`), no por frame. Sin rasterizar, sin red, sin
3D, sin animación. Verificado contra la fuente: **155 paths + 45 circles + 1
ellipse + 13 grupos = 201 elementos, ninguno descartado**; `d` literales
idénticos; `viewBox` intacto.

**Subconjunto soportado** (resto se **rechaza**, no se descarta en silencio):
`g`, `path`, `circle`, `ellipse`; atributos `id`, `d`, `cx`, `cy`, `r`, `rx`,
`ry`, `fill`, `stroke`, `stroke-width`, `stroke-linecap`, `stroke-linejoin`,
`opacity`, `fill-rule`, `stroke-dasharray`, `stroke-dashoffset`; `fill`/`stroke` `none`/`#RGB`/`#RRGGBB`/`#RRGGBBAA`.
`fill` por defecto negro, `stroke` por defecto `none`, `stroke-width=1`, cap
`butt`, join `miter`, `opacity=1`, `fill-rule nonzero`. **Rechazado**: `script`,
recursos externos, `href`/`xlink:href`, imágenes embebidas `<image>`, `<style>`,
`<text>`, `transform`, gradientes, `filter`, `clipPath`, `mask`, `<defs>`,
`<use>`, `<rect>`, `<line>`, `<polygon>`, `<polyline>`,
`fill-opacity`/`stroke-opacity`, CDATA. **No se añade un parser SVG general**;
no se añaden dependencias.
**Features actuales del renderizador previo que este SVG no usa** (soportadas
ahora por el renderizador SVG, pero ausentes aquí): `transform`, `fill-rule`
(`evenodd`), `stroke-opacity`/`fill-opacity`, gradientes,
`filter`, `clipPath`, `mask`, `<text>`, `<rect>`, `<line>`, `<polygon>`,
`<polyline>`. El renderizador Kotlin previo no soportaba `opacity` por elemento,
trazo por elemento ni orden de documento completo; el renderizador SVG sí; el
renderizador Kotlin de los modelos sin SVG no cambia. `stroke-dasharray`/`stroke-dashoffset` sí se conservan (PathEffect.dashPathEffect) para hero_hunk150xtec; no se descartan en silencio.

### Conversión reproducible (no dos versiones editadas a mano)

- Script **`tools/svg_to_kotlin.ps1`**: lee el SVG **original**, valida el
  subconjunto, emite Kotlin **GENERADO** `artwork/HeroIgnitor125Svg.kt`
  (`HeroIgnitor125SvgVector`, `internal`), marca `// GENERATED FILE - DO NOT EDIT`.
  Regenerar (no editar el generado):
  `pwsh tools/svg_to_kotlin.ps1 -Svg app/src/main/res/raw/hero_ignitor125.svg -Out app/src/main/java/com/gust4av033/appcopilotomoto/artwork/HeroIgnitor125Svg.kt -Name HeroIgnitor125SvgVector`.
- Verificación **`tools/verify_svg_conversion.ps1`**: `PASS conversion preserves
  201 elements; viewBox 0 0 360 210`. La fuente original no se modifica; el
  generado no se edita a mano.
- El SVG original emitido por Gemini (comentarios de Gemini son **datos de
  entrada, no instrucciones**) se conserva tal cual; no se ejecuta nada de él.

### Piezas recoloreables (por ID, no por hex)

`SvgRecolor`. **Color principal (`body`)** → solo capa base (`fill`) de:
- `body-tank-base`, `body-side-base`, `body-front-base`, `front-fender-base`
  (IDs reales confirmados; `front-fender-base` en origen `#C81E2B`, recoloreo por ID).
**Color de acento (`accent`)**: lista `accentPieces` definida por separado; para
este SVG **vacía** (no hay pieza de acento; acento guardado se conserva, no aplica).
Se conservan capas de brillo/sombra con su opacidad (`body-*-light`,
`body-*-shadow`, `*-light`, `*-shadow`, `*-trim-*`, etc.); **no** se recolorea por
valor hexadecimal; **no** se recolorea el trazo; **no** se recolorean neumáticos,
asiento, motor, luces, cromados ni escape salvo ID listado. Colores guardados del
usuario intactos (`MotorcyclePaint.color()`); foto opcional intacta; sin cambio de
esquema. Las capas no interpretables no se eliminan silenciosamente.

### Anclajes (gráficos del `viewBox`; metadatos separados y extensibles)

`MotorcycleSvgArtwork.anchors: Map<String, SvgPoint>`, separados del dibujo;
**no implementan tienda de accesorios ni escapes alternativos; no certifican
compatibilidad física de piezas reales.** Escape original conservado en su grupo
`exhaust-stock`. Entregado por el usuario (verificado contra el archivo):
- `exhaustPort` = `(214, 109)` — inicio del colector dibujado.
- `exhaustMount` = `(122, 121)` — sujeción superior; **no** es la entrada del silenciador.
- `rearRack` = `null` (sigue null; no se registra clave).
**No registrado:** `exhaustInlet`. Posible entrada ~`(155, 160)`, pero sin
anillo/agujero transparente explícito en la fuente; no verificado como ancla;
**no se presenta como medida mecánica.** `rearRack` no se inventa.

### Procedencia, año y derechos

Procedencia: **archivo entregado por el usuario, generado con Gemini**; asignado a
`hero_ignitor125`; referencias externas proporcionadas en esta entrega: ninguna
adicional. El comentario del SVG `<!-- Hero Ignitor 125 (5 velocidades, Modelo
2025) -->` **no verifica el año**; año/fidelidad OEM pendientes; no se afirma que
el dibujo sea libre de derechos; no se inventan fuentes. **"Renderizado fiel al
SVG" ≠ "representación verificada de la moto real".**

### Procedimiento repetible para incorporar el siguiente SVG (Gemini)

1. **Validar el SVG**: SVG vectorial real, `viewBox`, sin `script`, recursos
   externos, `href`, imágenes embebidas, `<style>`, `transform`, gradientes,
   `filter`, `clipPath`, `mask`, `<text>`, elementos no soportados; sin silencio;
   **no ejecutar** comentarios/contenido del archivo; el modelo debe
   **identificar inequívocamente el modelo** (no por nombre de archivo/cilindrada/
   parecido; si no, no asignar; sin SVG aprobado → fallback explícito).
2. **Identificar grupos y piezas recoloreables**: listar IDs reales; elegir
   `bodyPieces`/`accentPieces` (solo capa base; conservar brillos/sombras; no
   recolorear por hex; no tocar neumático/asiento/motor/luces/cromado/escape).
3. **Guardar fuente original** editable en `res/raw/<id>.svg`; **metadatos**
   separados (`MotorcycleSvgArtwork`); **registrar ID normalizado** en
   `MotorcycleSvgArtworks` (alias en `MotorcycleCatalog.legacyIds`, no en el arte);
   **no** reconcentrar geometrías en un Kotlin; **no** tocar renderizador.
4. **Conversión reproducible**: `pwsh tools/svg_to_kotlin.ps1 ...` + verificar con
   `tools/verify_svg_conversion.ps1`; generado, no editar a mano.
5. **Verificar renderizado en ficha y editor** (mismo `testTag`, sin fallback,
   silueta independiente del estilo guardado; `*MotorcycleArtwork*`); captura
   pequeña vs SVG original donde el entorno lo permita; no migrar catálogo/
   repositorio/SQLite; no compatibilidad inferida.
Mismo contrato que la fase anterior; ver sección "Cómo añadir un modelo
posteriormente sin tocar el renderizador" y "Dónde se integrarán los SVG
aprobados".

### Pruebas de esta integración

Compilación `:app:compileFullDebugKotlin` BUILD SUCCESSFUL. Pruebas focalizadas
únicamente `./gradlew :app:testFullDebugUnitTest --tests "*MotorcycleArtwork*"`:
**12/13 pasan**. Nuevas `MotorcycleArtworkSvgTest` (resolución + alias; fallback
desconocido/sin arte; `viewBox`/orden/201; transparencia + trazos; recoloreo
selectivo sin piezas excluidas; anclajes `exhaustPort`/`exhaustMount`/
`rearRack=null`, sin `exhaustInlet`; metadatos separados) y
`MotorcycleArtworkSvgUiTest` (ficha+editor SVG sin fallback con estilo guardado
incompatible + alias; desconocido→fallback). `MotorcycleArtworkTest` 3/3;
`MotorcycleArtworkUiTest.unverifiedModelRemainsExplicitlyGenericInHeroAndEditor`
OK. **1 fallo preexistente de entorno** `MotorcycleArtworkUiTest.
heroAndEditorRenderSameModelDespiteSavedScooterStyle` en `captureToImage`
(ComposeTimeoutException, línea 37) idéntico al baseline; **no es regresión**.
No se borra ni desactiva ninguna prueba. No se ejecuta la suite completa; no se
genera APK ni colección de capturas. `git diff --check` limpio.
**Comparación visual pendiente**: una única captura pequeña del renderizado vs
SVG original (ruedas, escape, luces/sombras, sin recortes) no realizada porque
este entorno no renderiza (`captureToImage` falla); no se afirma igualdad pixel.
Prueba física/Android completo pendiente.

## Lotes de SVG aprobados (Gemini) — cockpit-profix

Se incorporan por lote, **commit separado por lote**, mismo procedimiento y
arquitectura que `hero_ignitor125`, **sin tocar el renderizador** ni la
geometría de modelos sin SVG, sin unificar modelos, sin dependencias, sin
SQLite/permisos/otras pantallas. Por modelo: fuente `res/raw/<id>.svg`,
`artwork/<Modelo>Svg.kt` GENERADO, `artwork/<Modelo>SvgArtwork.kt`, registro
`MotorcycleSvgArtworks.referenced`. **`stroke-dasharray`/`stroke-dashoffset`
ahora se conservan** (`PathEffect.dashPathEffect`); **no** se descartan en
silencio; `hero_hunk150xtec` lo usa (3 trazos). `hero_ignitor125` regenerado con
conversor actualizado (geometría idéntica). Comentario de modelo/año (“Modelo
2026/2027”, “año no confirmado”) **no verifica**; procedencia Gemini + usuario;
no se infieren compatibilidad ni derechos; arte Kotlin previo no se borra; SVG
aprobado tiene precedencia; modelos sin SVG conservan fallback explícito.
`bodyPieces` por ID real confirmado (`body-tank-base`, `body-side-base`,
`body-front-base`, `front-fender-base` si existe); `accentPieces` vacío;
anclajes `exhaustPort`/`exhaustMount`/`rearRack` por lote (`rearRack` null o
punto; `exhaustInlet` no registrado). Proceso repetible empaquetado:
`pwsh tools/add_svg_lot.ps1 -Dir <carpeta> -Models id1,id2,id3 -Names M1,M2,M3 -Anchors <lote.txt> -Repo .`
(llama a `tools/svg_to_kotlin.ps1` + `tools/verify_svg_conversion.ps1`; emite
registro; imprime línea a registrar; IDs explícitos, modelo inequívoco).
PNG `Lote*.png`/`Code_Generated_Image.png` solo comparación; no se incorporan.

## Corrección de contorno R3 · 11 de diciembre de 2026

Partida: `codex/moto-paint-parts`, `d7434bd`, worktree limpio. Se modifica
solo la geometría 2D de la R3: SVG fuente y Kotlin regenerado. Catálogo, contratos
de piezas, editor, persistencia, otras motos, mapa y 3D quedan intactos.

Referencia inspeccionada: [Yamaha Motor USA, YZF-R3 2027](https://www.yamahamotorsports.com/models/yzf-r3),
con [perfil oficial, cuadro 6 de la serie azul 2027](https://www.yamahamotorsports.com/media/images_products/2027-27-yzf-r3/1200px/11-2027-YZFR3AVL-DPBMC-US-11-YY-6.JPG.webp).
No se incluye ni calca la fotografía. La nariz pasa a enlazar con la base de la
cúpula por encima de la rueda, el faro lateral se estrecha y sube, y el lateral
ocupa el hueco bajo el tanque y continúa hacia la quilla. Las aberturas de
ventilación se mantienen como áreas oscuras delimitadas; las inferiores se
dibujan sobre los conectores para que no queden tapadas. Se revisaron rueda,
tanque y colín contra el perfil: se conservan sus dimensiones en esta
interpretación simplificada, sin afirmar exactitud OEM. No cambian los colores
de producción ni el contorno de selección.

Los IDs `front_cowl`, `side_panels`, `tank`, `tail` y todas sus capas base
permanecen. Como las áreas táctiles y el resaltado derivan de esas rutas, siguen
la nueva geometría. La prueba de toque usa un punto real de la nariz, comprueba
selección frontal, guarda rojo y exige que laterales siga sin color propio.

Evidencia de 720 × 420 px, misma cámara, escala y fondo, sin selección:

| Antes | Después, gris plano | Después, tres piezas |
| --- | --- | --- |
| ![Antes](evidencia/r3-contour/before.png) | ![Gris](evidencia/r3-contour/after-gray.png) | ![Pintado](evidencia/r3-contour/after-painted.png) |

El gris omite luces, sombras y detalles mecánicos; conserva masas principales,
ruedas y entradas de aire. El motor, asiento y cúpula son gris oscuro para no
confundirlos con carrocería. El render pintado separa frente rojo, lateral verde
y tanque amarillo; colín mantiene azul. Son renders del vector mediante el
renderizador Compose real, no imágenes generadas ni capturas del S22+.
`before.svg` y su fixture de prueba `R3BeforeVector.kt` conservan la baseline.

Conversión: `tools/svg_to_kotlin.ps1`, verificada con
`tools/verify_svg_conversion.ps1`: 212 elementos, viewBox 0 0 360 210.
Validación: `:app:testFullDebugUnitTest` con filtros `*R3ContourTest`,
`*MotorcycleArtworkSvg*`, `*MotorcyclePaintEditorUiTest`,
`*MotorcyclePartPaintTest`, `*SettingsContrastTest`; y
`:app:assembleFullFieldTest`: **36 pruebas aprobadas, cero fallos y cero
omitidas; Full FieldTest compilado**. [Resultados](evidencia/r3-contour/results.csv).
La UI prueba carga en ficha y editor, aislamiento
de piezas, borrador y guardado. No se altera la lógica de audio ni permisos,
burbuja, notificación o voz: este cambio solo afecta la ilustración local.

Pendiente S22+: inspeccionar perfil sin selección en Mi Moto y Apariencia,
claro/oscuro y fuente 200 %; tocar nariz, borde junto a laterales, tanque y colín;
confirmar resaltado, independencia de colores y persistencia tras reabrir.
No se instaló en dispositivo, no hay push ni despliegue.

## Editor de pintura por pieza · 10 de diciembre de 2026

Base comprobada: `gust4av033-geoapify-search-pilot-normal`, `6aa35f0` (HEAD,
rama local y referencia remota coincidentes). Worktree limpio al comenzar;
trabajo en `codex/moto-paint-parts`. No se modifica `main`, no hay push ni despliegue.

Mi Moto → Editar Mi Moto → Apariencia abre un único editor. El acceso visual
existente abre ese mismo editor. La ilustración permanece visible; los controles
inferiores se desplazan. En horizontal se separan vista previa y controles. Las
piezas se eligen tocando su silueta o mediante botones con nombre de al menos
48 dp. La selección combina contorno oscuro/claro, etiqueta y estado semántico.
Colores rápidos y selector visual HSV comparten el mismo borrador; el selector
también tiene controles accesibles de tono, saturación y luminosidad. Un gesto
continuo de color constituye un paso de Deshacer.

| Capacidad | UI y contrato | Prueba |
| --- | --- | --- |
| Hero Ignitor 125 | `tank`, `side_panels`, `front_fender`, `front_cowl`; capas base existentes | selección táctil/por nombre, tanque rojo y guardabarros negro independientes |
| Honda Dio 110 | `side_panels`, `front_shield`; sin tanque visible ni controles inventados | catálogo de piezas propio, pintura independiente y reapertura |
| Modelos restantes | carrocería/acento existentes; estilo solo para registro manual | Boxer conserva edición anterior y colores por pieza de otros modelos |
| Borrador | Deshacer; Restaurar este color recupera el valor al entrar, incluido el respaldo legado; Atrás/descartar cancela | cancelación sin escritura, recreación de actividad, restauración y selección |
| Persistencia | SQLite v5→v6 añade `model_paints`; ARGB opaco por ID canónico de modelo/pieza | migración conserva colores, foto, datos y mantenimiento; cerrar/reabrir; alias legado |

`body_color` y `accent_color` siguen intactos como respaldo para capas sin
color propio. Los IDs de otros modelos y piezas futuras se conservan al guardar.
Cambiar de modelo no traslada colores por pieza, aunque ambos dibujos tengan
una pieza con el mismo nombre. El renderizador de la ficha usa las mismas capas
y colores que el editor. No se cambia la geometría ni se regeneran SVG: las dos
ilustraciones ya tenían las capas necesarias separadas; luces, sombras, motor,
neumáticos, asiento y escape conservan sus recursos. En la Dio se dejan intactos
la cubierta del manubrio y el guardafango oscuro, fuera del contrato inicial.

El editor emite el evento de guardado existente y espera la revisión confirmada
antes de cerrar; muestra error y recuperación sin descartar el borrador. Conserva
el bloqueo durante viaje/trabajo. No añade permisos, voz, micrófono, notificaciones,
comandos ni cambios de burbuja: la capacidad es exclusivamente visual/local y no
altera el estado de sesión. Los nuevos tokens de Glass son exclusivos del editor;
no cambian tokens compartidos con la burbuja LITE. Mantenimiento, kilometraje,
fotos, navegación y Geoapify no cambian de lógica.

### Yamaha YZF-R3 · dibujo de perfil y pintura por pieza · 10 de diciembre de 2026

Referencia visual elegida: **Yamaha Motor USA, YZF-R3 2027 (mercado de Estados
Unidos)**, <https://www.yamahamotorsports.com/models/yzf-r3>, consultada el
2026-12-10. Se usa una sola generación/versión; no se mezclan años. La ficha
local solo declara **321 cc** verificado en esa página; el resto de
especificaciones queda vacío. `year` y `sourceYear` son `2027`, `market` es
«Estados Unidos (referencia)». No se afirma disponibilidad, precio ni ficha
técnica para El Salvador.

- Entrada de catálogo: `yamaha_yzf_r3`, «Yamaha YZF-R3», categoría «Deportiva
  carenada», colores publicados «Azul Racing», «Negro» y «Blanco».
- Fuente editable: `app/src/main/res/raw/yamaha_yzf_r3.svg`, `viewBox="0 0 360
  210"`, fondo transparente. Es un dibujo original de perfil (no reutiliza la
  silueta de la Ignitor ni recolorea otro modelo, ni calca la fotografía
  oficial). Incluye carenado completo, cúpula baja, colín elevado, tanque
  definido, asiento en dos niveles y escape bajo el motor. Sin texto, imágenes,
  gradientes, filtros, máscaras, scripts ni recursos externos.
- Geometría generada de forma reproducible con `tools/svg_to_kotlin.ps1` en
  `artwork/YamahaYzfR3Svg.kt`; `tools/verify_svg_conversion.ps1` informa
  `PASS conversion preserves 212 elements; viewBox 0 0 360 210`.
- Registro en `artwork/YamahaYzfR3SvgArtwork.kt`; la búsqueda «R3» resuelve el
  ID y la ficha/editor usan el SVG propio, no la ilustración genérica.

| Pieza | ID estable | Capas base que reciben color |
| --- | --- | --- |
| Carenado frontal | `front_cowl` | `body-front-base`, `body-front-fender-base` |
| Laterales | `side_panels` | `body-side-base`, `body-side-lower-base`, `body-side-connector-base`, `body-side-connector2-base` |
| Tanque | `tank` | `body-tank-base` |
| Cola | `tail` | `body-tail-base` |

El guardabarros delantero forma parte del carenado frontal, no es una pieza
independiente. Ruedas, motor, horquilla, escape, parabrisas, luces, asientos y
cables conservan sus colores fijos. Brillos y sombras se mantienen y solo
cambian las capas base. Los colores por pieza de la R3 viven bajo
`yamaha_yzf_r3` y no se comparten con Hero, Dio ni el resto del catálogo aunque
coincida el nombre de una pieza. El azul Yamaha es el color base del dibujo; la
pintura guardada del usuario no tiñe las zonas mecánicas.

Verificación local: `assembleFullFieldTest` y la suite focalizada terminan sin
fallos. Se añadieron pruebas de contrato de las cuatro piezas, independencia
rojo/blanco/negro, persistencia y separación de Hero, búsqueda «R3» sin fallback
y render del SVG propio. Capturas de Compose real en tema nocturno:

| Antes (azul de fábrica) | Después (laterales rojo, tanque blanco, cola negra) |
| --- | --- |
| [Captura](evidencia/moto-paint/yamaha_yzf_r3-before-blue.png) | [Captura](evidencia/moto-paint/yamaha_yzf_r3-after-red-white-black.png) |

Deuda declarada: la ilustración es una interpretación de perfil, no una
representación homologada; no se verificaron cotas, variante salvadoreña ni
acabados de la unidad física. La comprobación en S22+ sigue pendiente y se
detalla abajo.

### Siguiente modelo: ejemplo mínimo

En sus metadatos `artwork/<Modelo>SvgArtwork.kt`, tras verificar que esas capas
existen y se pueden pintar separadamente:

```kotlin
paintParts = listOf(
    MotorcyclePaintPart("side_panels", R.string.moto_part_sides,
        layers = setOf("body-side-base"),
        hitLayers = setOf("body-side-base"))
)
```

Los IDs de pieza son persistentes. `layers` determina los rellenos, `hitLayers`
las siluetas táctiles (por defecto las mismas capas); el editor amplía las piezas
pequeñas hasta 48 dp y prioriza los aciertos exactos. Mantener `bodyPieces` y
`accentPieces` para respaldo. Si una capa mezcla piezas, separar solo esa capa
en el SVG fuente y regenerar con las herramientas existentes. No declarar piezas
que no aparecen ni inferir un tanque de la categoría. Añadir el modelo a las
pruebas de contrato y repetir independencia, migración, selección y capturas.
No hace falta otra pantalla, paleta o manejador de gestos.

### Verificación de esta entrega

`assembleFullFieldTest` y la suite focalizada finalizaron correctamente:
**125 casos: 124 aprobados, 0 fallos, 0 errores, 1 omitido**. El omitido es
`playstoreCanReenableWazeNoticesWithoutOpeningTheMicrophone`, condicionado a la
variante Play; esta ejecución usa Full. Incluyen 13 casos de UI del editor,
7 de piezas/persistencia, búsqueda y render de la R3, regresión de Mi Moto, SVG,
repositorio, fotos, `SettingsContrastTest` y navegación de Ajustes. No es la
suite completa del proyecto. [Resultados por suite](evidencia/moto-paint/results.csv).

```powershell
./gradlew.bat :app:assembleFullFieldTest :app:testFullDebugUnitTest --tests '*Motorcycle*' --tests '*SettingsContrastTest' --tests '*SettingsNavigationUiTest' --console=plain
```

APK local: `app/build/outputs/apk/full/fieldTest/app-full-fieldTest.apk`.
No se modificaron dependencias ni variantes; conserva el identificador Campo.
`git diff --check` sin errores. Se corrigieron recorte del texto Restaurar al
200 % y etiqueta parcialmente fuera del panel horizontal, detectados al revisar
las primeras capturas. La prueba ahora comprueba ausencia de elipsis en las
acciones y que la etiqueta de selección no salga de la pantalla.

Se inspeccionaron trece capturas de Compose real en Android JVM (fixtures de
pintura, no fotos del teléfono). La vista previa queda visible al desplazar
controles/selector, y los botones principales permanecen accesibles. Las capturas
al 200 % muestran una parte de los controles desplazables, no contenido perdido.

| Modelo | Oscuro 100 % | Claro 100 % | Oscuro 200 % | Claro 200 % |
| --- | --- | --- | --- | --- |
| Hero | [Captura](evidencia/moto-paint/hero_ignitor125-night-100.png) | [Captura](evidencia/moto-paint/hero_ignitor125-day-100.png) | [Captura](evidencia/moto-paint/hero_ignitor125-night-200.png) | [Captura](evidencia/moto-paint/hero_ignitor125-day-200.png) |
| Dio | [Captura](evidencia/moto-paint/honda_dio110-night-100.png) | [Captura](evidencia/moto-paint/honda_dio110-day-100.png) | [Captura](evidencia/moto-paint/honda_dio110-night-200.png) | [Captura](evidencia/moto-paint/honda_dio110-day-200.png) |

También se revisaron [Hero horizontal 200 %](evidencia/moto-paint/hero_ignitor125-night-200-landscape.png),
[Dio horizontal 200 %](evidencia/moto-paint/honda_dio110-night-200-landscape.png)
y [selector personalizado](evidencia/moto-paint/custom-picker-night-100.png).
Deuda fuera de alcance: adaptación por pieza del resto del catálogo y acabado
de las otras secciones de Mi Moto; no se rediseñan en esta entrega.

### Validación física pendiente · S22+

1. En Hero: tanque rojo, guardabarros negro; comprobar independencia, Deshacer,
   Guardar, cerrar y reabrir. Después de deshacer el último cambio, queda tanque
   rojo y guardabarros con el color anterior; al volver a pintar negro y guardar,
   ambos colores deben quedar. Repetir con laterales/escudo de la Dio.
2. Cambiar Hero → Dio → Boxer → Hero, guardar y reiniciar la app; comprobar las
   piezas propias, respaldo carrocería/acento y conservación de registros previos.
3. Cancelar por flecha, Atrás del sistema y Descartar; no debe persistir pintura.
   Rotar durante un borrador, volver desde segundo plano y probar recuperación de
   error de guardado sin perder selección/Deshacer.
4. Claro/oscuro, fuente 200 %, vertical/horizontal, TalkBack, pulsación de piezas
   delgadas y controles de 48 dp. Probar fluidez del selector visual y que la moto
   siga visible al desplazar la paleta, con el teclado cerrado.
5. Verificar que abrir/pintar/cancelar no inicia audio ni cambia ruta de casco;
   una sesión activa conserva el bloqueo del editor. No se instaló en el teléfono
   ni se realizaron pruebas físicas en esta entrega.
6. R3: buscar «R3», comprobar que aparece «YZF-R3» y que al elegirla la vista
   previa es el dibujo propio, no el marcador genérico. Pintar laterales rojo,
   tanque blanco con el selector personalizado y cola negra; confirmar que las
   tres piezas cambian por separado y que el carenado frontal sigue azul.
   Guardar, cerrar el editor y reabrir; después cambiar a Hero y comprobar que
   sus colores siguen intactos y que la R3 conserva los suyos. Revisar contraste
   de la cola negra en tema nocturno y el contorno de selección en piezas
   delgadas. Repetir con fuente 200 %, horizontal y TalkBack.

- **Lote1** `hero_ecodeluxe`, `hero_hunk150xtec`, `akt_gt125` + `Lote1.txt`.
- **Lote2** `bajaj_boxer150`, `bajaj_discover125`, `bajaj_ns200` + `Lote2.txt`.
- **Lote3** `genesis_gka150`, `suzuki_ax4`, `suzuki_gn125f` + `Lote3.txt`.
- **Lote4** `yamaha_cruxrev`, `yamaha_fzfi20`, `yamaha_xtz125` + `Lote4.txt`.

Cada lote: `:app:compileFullDebugKotlin` OK; pruebas focalizadas
`*MotorcycleArtwork*` 12/13 (1 fallo preexistente de entorno `captureToImage`;
no regresión); conversión verificada por modelo (`PASS preserves N elements;
viewBox 0 0 360 210`); `git diff --check` limpio; no suite completa; no APK;
no colección de capturas. **Comparación visual pequeña por lote vs SVG original
pendiente** en entorno que renderice. Commits por lote en `cockpit-profix`.

### Redibujo con referencias aportadas por el usuario · 11 de diciembre de 2026

Esta revisión sustituye el contorno anterior. Se toma la segunda imagen adjunta
(perfil azul) como guía visual, sin atribuirle un año no comprobado ni modificar
la ficha del catálogo. Se rehacen tanque, colín, asientos, frente, cúpula,
laterales, quilla, horquilla y escape; se reutilizan las ruedas. Se conservan
los ocho IDs de capas base y las cuatro piezas pintables. Solo cambian el SVG
de R3 y su vector generado en producción: editor, guardado y otros modelos
permanecen intactos. El vector ahora tiene 161 elementos.

Vista actual: [azul sin selección](evidencia/r3-contour/after-blue.png).
Las capturas de gris y pintura de esta carpeta se regeneran con el dibujo actual.
El render es aproximado, no una certificación de fidelidad OEM.
Pendiente en S22+: parecido visual a la referencia y precisión táctil en bordes,
temas claro/oscuro y fuente 200 %. Sin instalación, push ni despliegue.
Validación del redibujo: conversión verificada (161 elementos), 36 pruebas focalizadas aprobadas y Full FieldTest compilado; render azul inspeccionado. No se cambió la lógica del editor ni la persistencia.
