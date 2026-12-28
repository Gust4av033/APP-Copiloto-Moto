# Mi Moto — punto 2: kilometraje e historial
Base: feature/mi-moto-garage-evolution (307659ed). No modifica la rama base ni main.

- SQLite 8: historial de lecturas por ID estable de moto. Migración 1–7 conserva valores del tablero; la fecha de los valores antiguos se marca desconocida.
- Al iniciar una sesión real con GPS, se toma una instantánea de solo lectura de la moto activa comprometida en SQLite. Si no está disponible, la sesión queda sin asignar. El GPS, su filtrado, las trazas y la exportación no cambian. Las sesiones anteriores siguen en el historial general, sin atribución retroactiva.
- El módulo Kilometraje muestra viajes de la moto activa, distancia GPS estimada, tiempo, fecha e historial de cada lectura. Los viajes sin moto no cuentan en sus métricas. Las motos archivadas conservan sus referencias; restaurá y activá la moto para consultar.
- El odómetro no se actualiza al finalizar el viaje. Se necesita una lectura manual con fecha conocida, anterior o simultánea al inicio del viaje. Las lecturas manuales nuevas sustituyen la base anterior; los viajes anteriores no son elegibles (evita sumar km ya incluidos). Los viajes elegibles se presentan con un diálogo que compara lectura actual, distancia y resultado. La confirmación verifica moto activa, existencia del viaje, lectura esperada, distancia válida y unicidad del viaje; el registro y cambio son atómicos.
- Al sumar GPS, el kilometraje queda etiquetado como estimación hasta una nueva lectura manual. Mantenimiento utiliza el kilometraje registrado, no distancias GPS sin confirmar. Los cambios están bloqueados si hay viaje o audio activo.
- Borrar el recorrido no resta km ya confirmados ni elimina la lectura: queda su registro contable sin ubicaciones ni coordenadas. El borrado del almacenamiento Android elimina todos los datos, como antes.
- Sin combustible/OBD-II, nuevos permisos, dependencias o cambios de reconocimiento de voz, audio, navegación o algoritmos GPS.

## Prueba propuesta (S22+)
1. Crear dos motos con lecturas distintas. Activar A e iniciar una sesión real GPS en un recorrido breve; al terminar comprobar que se lista solo en A. B no debe sumar ni mostrar ese viaje.
2. Confirmar el viaje en reposo y comprobar incremento y registro con origen GPS. No debería volver a ofrecer la suma. Corregir manualmente la lectura y confirmar que los viajes anteriores ya no son elegibles.
3. Verificar que los controles de escritura están desactivados durante Viaje; probar retorno a Reposo.
4. Instalar como actualización sobre una base existente (no borrar almacenamiento). Los perfiles, fotos, pintura, registros de mantenimiento, y viajes antiguos deben mantenerse. Confirmar lectura real antes de viajar si fecha antigua desconocida.
5. Borrar un viaje confirmado en el historial general: no debe variar el kilometraje registrado; conserva lectura sin coordenadas.

## Validación
Pruebas unitarias/Compose añadidas (migración 7→8, lectura estable al inicio, separación, confirmación, duplicados, corrección de base y bloqueo). Sin SDK Android en este entorno de edición parcial: ejecución completa y ensayo físico pendientes. No se espera ni modifica la validación de la rama de garaje.

Comprobación local independiente: SQL de creación y semilla 7→8 ejecutado en SQLite; unicidad de viaje y foreign_key_check correctos. XML parseado y recursos de la nueva pantalla comprobados. Esto no equivale a compilar Android ni a ejecutar Robolectric.
