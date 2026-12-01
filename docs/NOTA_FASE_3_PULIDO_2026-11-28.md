# Fase 3 · pulido

Validación final: 2026-12-01. Base: `origin/feature/fase-3-ui-pro` (`2a13b488`).
Entrega en `feature/fase-3-pulido`; commit inicial `6da6496` publicado sin force.

## Mapa online
- En el S22+ (SM-S906U, Android 16), activar el mapa y volver a Inicio reprodujo el cierre.
- `logcat`: `PatternSyntaxException` de Android ICU al inicializar `MapCatalogPolicy` (`TripMapCatalog.kt:26`); faltaba escapar `}` en `{z}/{x}/{y}`.
- Se escaparon ambos delimitadores de cada placeholder. No era una solicitud de permiso Android; no se añadieron permisos ni se tocaron voz, audio, GPS o esquemas.
- Tras reconstruir e instalar el sabor Campo, se alternó el mapa, se aceptó el disclosure y OpenFreeMap renderizó sin cierre. GPS permaneció apagado y audio sin acceso; sin diálogo de permisos.
- Se inspeccionó la captura real oscura del S22. La variante temporal `.pruebas` y capturas locales/remotas se retiraron. Y12 Pro pendiente.

## Capacidad, UI y prueba
- Versión visible/informe usa `PackageManager` con fallback a `BuildConfig.VERSION_NAME`.
- La guía inicial recorre cuatro pasos y refleja modo, audio, mapa y GPS existentes; no activa servicios ni solicita permisos. Se verificó en el S22.
- Consentimiento de mapa dice «Aceptar y activar mapa». Ayudas y copias modificadas comprobadas: todas <=240 caracteres; disclosure mapa 239.
- `FieldLog` es un anillo en memoria de 200 eventos, sin texto libre, datos personales, permisos ni persistencia. El diagnóstico muestra los 8 más recientes y copia hasta 200.
- Se instrumentan fallbacks ignorados de `AndroidSpeechToTextProvider`, liberación ignorada de `TripButtonCoordinator` y geometría inválida ignorada por `MapVegetation`. No se incluyen causas ni payloads.
- `MusicPlayerSelection` propaga fallos como `Result`; no tiene errores ignorados y no se cambió. Efecto visible solo en Diagnósticos; burbuja, notificación, permisos, voz/audio, activación, casco, GPS y esquemas intactos. `TripVoiceService` sin cambios.
- Sin cambios en `AGENTS.md`, `privacy-policy.html` ni `PLAY_STORE_DECLARACIONES.md`. La revisión integral del orden de permisos queda pendiente.

## Validación
- Focalizadas de pulido y FieldLog: `FieldLogTest`, `MapVegetationTest`, `TripMapCatalogTest`, `MapWeatherUiTest`, `TripMapUiTest`, `SettingsNavigationUiTest`, `SettingsContrastTest`: correctas.
- `assembleFullFieldTest` y `assemblePlaystoreDebug`: correctos.
- Suites completas finales: Full 412 pruebas, 3 fallos y 2 omitidas; Play 412, 2 fallos y 3 omitidas. Ambas fallan en `MotorcyclePhotoStoreTest` líneas 41 y 54; sus archivos son ajenos al diff.
- Full además tuvo `DeveloperRuntimeGateTest` con `NoSuchFileException` de Robolectric al limpiar temporales; aislada, la clase pasó. Los ensamblados `assembleFullFieldTest` y `assemblePlaystoreDebug` pasaron.
- No falló JitPack/openWakeWord; no se necesitó adaptación temporal. Y12 Pro y revisión física en tema claro/fuente 200% pendientes.
- Campo S22+ (SM-S906U, Android 16), 2026-12-01: instalada `1.2.1-rc5-campo`, SHA-256 `1036265DFE5EADC68A588D12D6C83492B6E44984D3553965EC007B48E5B30E6E`; HEAD `dba817a` publicado en `feature/fase-3-pulido`.
- Prueba real: OpenFreeMap cargó; antes del fix el panel dijo «Necesita GPS reciente del viaje». Tras activar GPS e iniciar viaje, aparecieron el marcador y Open-Meteo en ~70 s: 31 °C, viento 13 km/h; siguiente hora 32 °C, despejado, 16 % de lluvia. Coordenadas no persistidas; captura local. Viaje detenido; voz, música y llamadas no probadas.
