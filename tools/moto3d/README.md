# Mi Moto · piloto de arte 3D (31-12-2026)

Base funcional: fix/busqueda-voz-y-pausa, a165d64. La rama de trabajo
feature/mi-moto-evolution parte de esa misma base. Este incremento es de
producción de arte, no de integración de un nuevo renderer de Android.

## Hero Ignitor 125

- ID canónico: hero_ignitor125; preserva alias y datos del catálogo.
- Referencia: perfil lateral azul aportado por el propietario en images.jpeg,
  y los contratos existentes HeroIgnitor125SvgArtwork y MotorcyclePaintPart.
  Geometría original modelada en Blender; no se distribuye la fotografía.
- El GLB tiene volumen real y materiales separados. Incluye ruedas de cinco
  radios, disco delantero, amortiguadores traseros con muelles rojos, tanque,
  motor con aletas, asiento, horquilla, escape, luces y espejos. El perfil
  y proporciones son aproximados: faltan vistas frontal, trasera y opuesta
  verificadas de la misma unidad. No es CAD ni certificación OEM.
- Se preservan cuatro IDs de pintura: tank, side_panels, front_fender,
  front_cowl. Cada uno corresponde a un nodo/material separado y extras
  paint_part_id. Los demás materiales son fijos en este piloto.
- GLB autocontenido sin texturas, descargas, animaciones, cámaras o escenario.
  17 nodos/mallas/materiales y 34 804 triángulos; 893 660 bytes.
- Renders de revisión: [tres cuartos](previews/three_quarter.jpg) y
  [perfil](previews/side.jpg). Son renders reales del modelo, no fotos ni
  capturas de APP.

## Reproducir

```sh
blender -b -t 4 -P build_ignitor.py -- build/ignitor
python validate_glb.py build/ignitor/hero_ignitor125.glb
```

Usada versión Blender 4.3.2. El validador stdlib verifica estructura GLB v2,
buffers internos, cuatro IDs independientes, materiales, ausencia de imágenes,
animaciones y cámaras, y presupuesto preliminar de mallas/triángulos/tamaño.
La malla exportada supera estos controles. El archivo fuente genera la geometría
y los renders; no requiere un archivo .blend externo.

## Siguiente entrega
1. Refinar silueta por referencias de cuatro vistas, particularmente careta,
   tanque, carenado, proporciones de rueda y detalles del motor.
2. Evaluar renderizador glTF para Android y presupuesto de GPU/RAM en S22+;
   no añadir una dependencia gráfica hasta probar el piloto en reposo.
3. Resolver el GLB por ID canónico, conservar los SVG actuales como fallback
   y reutilizar los colores guardados, borrador, guardar/cancelar y bloqueos.
4. Añadir selección de piezas, órbita/zoom manual y accesibilidad, con prueba
   física claro/oscuro y fuente 200 %. No renderizar continuamente en viaje.
5. Ampliar catálogo por modelo con referencias verificables; no clonar
   únicamente esta malla cambiando color o nombre.

El GLB vive en herramientas y no se empaqueta todavía en APP. No se modifica
ningún Kotlin, SQLite, permiso, dependencia, audio, GPS, UI, burbuja ni
notificación. Sin compilación Android ni prueba en S22+ en esta entrega:
solo generación, validación estructural e inspección de renders reales.

## Incremento 2 — vista 3D Campo y refinamiento

La geometría anterior se refinó a partir del mismo perfil: asiento rebajado,
carenado frontal inclinado, faro separado y alas de tanque más angulares.
Sigue siendo aproximación, no réplica certificada. 35 060 triángulos,
GLB de 898 276 bytes. Se exporta también una malla móvil M3D1 de 427 103 bytes,
con 17 lotes por material y vértices/indexados cuantizados. El visor OpenGL ES
2.0 de Campo usa este binario local, no requiere motor o librería nueva.
La pantalla principal de Mi Moto conserva sus SVG y muestra una acción
explícita para abrir el visor solo en la Ignitor, en reposo. Los cuatro
materiales leen el color persistido; la edición y sus confirmaciones siguen
en el editor SVG. Giro y zoom mediante deslizadores, sin animación continua.
Al cerrar o ir a segundo plano, se pausa la superficie. La lectura del asset
se hace fuera del hilo principal. No se guardan cambios desde el visor.
Sin GPS, micrófono, Bluetooth, red, permisos nuevos ni cambios de SQLite.

El resultado de Blender y los límites GLB se comprobaron; se añadió una prueba
Robolectric de lectura/contrato y se preparó CI para compilar Campo aislado.
La variante CI usa -PmiMotoPreviewIsolation=true y sufijo .pruebas.mimoto
para no sobrescribir la instalación del propietario ni exigir su clave local.
No hereda su garaje ni su modelo Gemma descargado. El APK no es producción;
la prueba real de OpenGL, captura Android y contraste siguen pendientes.
