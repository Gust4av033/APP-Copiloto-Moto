# APP Copiloto Moto

Copiloto Android para motociclistas. Su finalidad es acompañar al conductor mediante una interacción conversacional natural y manos libres, con contexto del viaje y de su motocicleta. El mapa, el garaje y el historial son herramientas del copiloto, no sustitutos de esa finalidad.

**Estado al 28-12-2026:** desarrollo activo, versión Gradle `1.2.1-rc5` (26). `main` reúne la evolución de diciembre de Mi Moto; `feature/copiloto-ia` es la rama de continuación. Esta consolidación no equivale a una publicación ni a una versión estable certificada. Consultar [estado y próximos pasos](docs/ESTADO_PROYECTO.md).

## Capacidades

| Área | Alcance |
|---|---|
| Voz y casco | Activación por frase disponible o botón multimedia, órdenes de música y volumen, apertura de apps y respuestas habladas. Compatibilidad dependiente del casco y Android. |
| Integraciones | Waze y Google Maps; llamadas según variante; borradores de WhatsApp con envío manual. |
| Mapa y viaje | Mapa propio, búsqueda, preparación de destino, contexto, clima e historial GPS. Los datos externos, estimaciones y observaciones tienen límites de disponibilidad. |
| Mi Moto | Catálogo local, ficha, foto, pintura por piezas, garaje múltiple, kilometraje, combustible, mantenimiento, bitácora y diagnóstico OBD-II experimental en la rama de evolución. |
| Interfaz | Midnight Cockpit, cinco destinos principales: Inicio, Mapa, Mi Moto, Viaje y Ajustes; burbuja opcional y diagnóstico separado. |

La conversación abierta con memoria contextual, voces más naturales, adaptación individual de modismos y activación acústica arbitraria siguen siendo objetivos de evolución; no se anuncian como funciones completas.

## Desarrollo

- Kotlin, Jetpack Compose, Material 3, MapLibre, OkHttp y OpenWakeWord.
- JDK 17, AGP 8.13.2, Kotlin 2.3.10, SDK 36.
- Un módulo Gradle `app`; identificador base `com.gust4av033.appcopilotomoto`.
- `full`: Android 8+ (API 26); funciones experimentales adicionales.
- `playstore`: Android 12+ (API 31), sin lectura de pantalla por accesibilidad ni llamadas directas.

Clonar el repositorio y abrir su raíz en Android Studio. Instalar SDK 36, sincronizar Gradle y elegir la variante deseada. Antes de cambiar de rama, respaldar cambios locales.

```powershell
git fetch origin
git switch main
git pull --ff-only
.\gradlew.bat :app:assembleFullFieldTest
.\gradlew.bat :app:testFullDebugUnitTest :app:testPlaystoreDebugUnitTest
.\gradlew.bat :app:lintFullDebug :app:lintPlaystoreDebug
```

Para probar el sabor Play: `assemblePlaystoreDebug`. FieldTest instala una copia con sufijo `.pruebas`; candidate usa `.candidato`. Para distribución se requiere un AAB firmado de `playstoreRelease` y una auditoría de publicación. No subir claves, tokens, keystores, datos personales ni `local.properties`.

## Documentación

- [Estado del proyecto y dirección](docs/ESTADO_PROYECTO.md)
- [Índice de documentación](docs/INDICE.md)
- [Declaraciones y permisos Play](docs/PLAY_STORE_DECLARACIONES.md)
- [README histórico](docs/README_HISTORICO_2026-10.md)

Los documentos maestros de `docs/referencias/` conservan la visión y requisitos originales; las notas fechadas registran entregas y evidencia histórica. No interpretar una prueba JVM como validación física ni una solicitud de navegación externa como ruta confirmada.
