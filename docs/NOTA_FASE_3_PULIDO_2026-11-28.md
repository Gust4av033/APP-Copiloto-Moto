# Fase 3 · pulido

Validación ejecutada: 2026-12-01. Base comprobada: `origin/feature/fase-3-ui-pro` (`2a13b488`).
La rama activa del worktree es `gust4av033-pulido-fase-3-moto`, no `feature/fase-3-pulido`. Sin push.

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
- No existe implementación `FieldLog` en `app/src/main` ni `docs`; sin cambios en `AndroidSpeechToTextProvider`, `TripButtonCoordinator`, `MusicPlayerSelection`, `MapVegetation` ni `TripVoiceService`.
- Sin cambios en `AGENTS.md`, `privacy-policy.html` ni `PLAY_STORE_DECLARACIONES.md`. La revisión integral del orden de permisos queda pendiente.

## Validación
- Focalizadas: `TripMapCatalogTest`, `MapWeatherUiTest`, `TripMapUiTest`, `SettingsNavigationUiTest`, `SettingsContrastTest`: correctas.
- `assembleFullFieldTest` y `assemblePlaystoreDebug`: correctos.
- Suites completas finales: Full 408 pruebas, 2 fallos y 2 omitidas; Play 408, 2 fallos y 3 omitidas. Los dos fallos en ambas variantes son `MotorcyclePhotoStoreTest` líneas 41 y 54; archivos ajenos a este cambio.
- No falló JitPack/openWakeWord; no se necesitó adaptación temporal. Y12 Pro y revisión física en tema claro/fuente 200% pendientes.
