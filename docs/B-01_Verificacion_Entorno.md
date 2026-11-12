# B-01 — Verificación del entorno existente

Fecha de cierre documental: 12 de noviembre de 2026, America/Santiago.

Estado: **completada técnicamente**. Alcance: verificar el proyecto Android existente, sin recrearlo ni implementar funcionalidades. B-02 permanece pendiente.

## Evidencia y alcance temporal

Este informe registra la ejecución anterior de B-01, realizada el 11 de noviembre de 2026 en horario de Santiago. El cierre documental del 12 de noviembre comprueba Git, la ubicación de documentos y los informes locales conservados; no repite compilación, pruebas ni Lint.

Fuentes: salida de comandos de la sesión anterior, configuración del proyecto, XML de pruebas e informes Lint. Los artefactos de build son locales y no se versionan.

## Configuración verificada

| Componente | Valor |
| --- | --- |
| Proyecto / módulo | VERTICE / `app` |
| Namespace y applicationId | `com.example.vertice` |
| Kotlin declarado y plugin Compose | `2.2.10` |
| Gradle Wrapper | `9.5.0` |
| Android Gradle Plugin | `9.3.3` |
| Compose BOM | `2026.02.01` |
| Compose | Activado; UI con Material 3 |
| minSdk / targetSdk / compileSdk | `24` / `37` / `37` |
| Compatibilidad Java de fuentes y destino | Java 11 |
| JVM del lanzador | Eclipse Adoptium `25.0.5` |
| JVM del daemon observado | Java 25 de Android Studio, proveedor JetBrains |
| Criterio del daemon | `toolchainVersion=25` |
| SDK instalado observado | Plataforma `android-37.0`; Build Tools `36.0.0` |
| Pruebas unitarias | JUnit `4.13.2` |

El Kotlin `2.3.20` que imprime `gradlew --version` es el Kotlin interno de Gradle. No sustituye el valor declarado del plugin Compose ni identifica por sí solo el compilador de la aplicación.

## Comandos y resultados de la ejecución anterior

Desde la raíz del proyecto, con PowerShell y el JDK/SDK instalados:

```powershell
.\gradlew.bat --version
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --continue --console=plain
```

| Verificación | Resultado |
| --- | --- |
| Primer `--version` dentro del sandbox | Salida 1: no se pudo crear el directorio padre del archivo de bloqueo de la caché en `C:\.gradle`. Fallo de acceso del entorno aislado |
| `--version` con permiso ampliado | Salida 0; Gradle `9.5.0` confirmado |
| Comando conjunto con permiso ampliado | Salida 0; `BUILD SUCCESSFUL in 2m 59s`; 51 tareas ejecutadas; caché de configuración guardada |
| `:app:assembleDebug` | Aprobado; APK debug generado |
| `:app:testDebugUnitTest` | Aprobado; 1 prueba, 0 fallos, 0 errores y 0 omitidas |
| `:app:lintDebug` | Aprobado; 0 errores y 11 advertencias |

Prueba ejecutada: `com.example.vertice.ExampleUnitTest.addition_isCorrect`. Es una prueba de plantilla; no acredita reglas de negocio de VERTICE.

Evidencias locales, regenerables mediante el comando anterior:

- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/test-results/testDebugUnitTest/TEST-com.example.vertice.ExampleUnitTest.xml`
- `app/build/reports/tests/testDebugUnitTest/index.html`
- `app/build/reports/lint-results-debug.html`
- `app/build/reports/lint-results-debug.txt`
- `app/build/reports/lint-results-debug.sarif`

## Advertencias

Lint informó 11 advertencias:

- `RedundantLabel`: etiqueta de Activity repetida respecto de la aplicación, en `AndroidManifest.xml`.
- `UnusedResources`: siete colores de plantilla sin uso en `colors.xml`.
- `AndroidGradlePluginVersion`: el informe señaló AGP `9.5.1` como versión más reciente que `9.3.3`.
- `GradleDependency`: el informe señaló Compose BOM `2026.09.00` como versión más reciente que `2026.02.01`.
- `NewerVersionAvailable`: el informe señaló plugin Kotlin Compose `2.4.21` como versión más reciente que `2.2.10`.

Las versiones más recientes son datos reportados por esa ejecución de Lint, no una recomendación de actualización ni una verificación actual de los repositorios remotos.

El empaquetado también indicó que no pudo eliminar símbolos de `libandroidx.graphics.path.so`; incluyó la biblioteca sin esa transformación y completó el APK. No se observaron errores de compatibilidad en las tareas debug ejecutadas.

## Estructura para la arquitectura aprobada

Existe un módulo `app`, el paquete `com.example.vertice`, Compose, `MainActivity.kt`, `ui/theme/`, pruebas JVM en `app/src/test/` y pruebas instrumentadas en `app/src/androidTest/`.

La estructura permite incorporar UI con MVVM, dominio independiente de Android, datos y plataforma mediante paquetes dentro del módulo actual. Estas capas todavía no están implementadas. Room sigue siendo persistencia futura; no se añadió ninguna dependencia.

## Documentación y revisión de Git del 12 de noviembre

- El árbol de trabajo estaba limpio al iniciar la revisión.
- `git ls-files` confirmó fuentes, recursos, pruebas, configuración y 22 documentos existentes versionados bajo `docts/`.
- `docs/` no existía. Se trasladaron los 22 documentos de `docts/` a `docs/`, verificando SHA-256 antes y después del traslado. Después se actualizó el tablero y se creó este informe.
- `git ls-files --cached --ignored --exclude-standard` no encontró archivos versionados que coincidieran con las exclusiones actuales.
- `git check-ignore` confirmó la exclusión de `local.properties`, `.gradle/`, `.idea/`, `build/` y `app/build/`.
- La búsqueda por nombres de archivos versionados no encontró cachés, builds, APK/AAB, logs, temporales, archivos de entorno, configuración Google Services ni almacenes de claves.
- La búsqueda de patrones habituales de credenciales en texto versionado no encontró coincidencias. Se comprobaron formatos de claves AWS, tokens GitHub, claves Google, claves privadas y asignaciones habituales de contraseñas o secretos.
- La revisión de nombres en el historial local disponible no encontró archivos de entorno, `local.properties`, configuración Google Services ni archivos de claves de los tipos comprobados.
- No se hizo staging, commit ni push. Los documentos trasladados y este informe deben incorporarse al próximo commit revisado por el usuario.

La revisión es local y limitada a nombres y patrones. No certifica ausencia absoluta de secretos, no analiza exhaustivamente el contenido binario ni todos los blobs históricos, y no verifica el estado, visibilidad o contenido actual de GitHub. La publicación privada fue informada por el usuario.

## Limitaciones y acciones pendientes

- No se validaron release, firma de distribución, instalación, dispositivo real, pruebas instrumentadas ni E2E en B-01.
- La prueba actual no cubre pedidos, pagos, gas, persistencia, permisos ni alarmas.
- La compatibilidad de futuras dependencias y el soporte temporal necesario en minSdk 24 deberán justificarse al abordar su implementación.
- Revisar las advertencias en una tarea autorizada; no bloquean el cierre técnico del entorno.
- Revisar el diff y registrar los cambios documentales mediante un commit manual. La copia remota no se actualiza hasta realizar el push correspondiente.
- Las comprobaciones satisfactorias no garantizan el funcionamiento de funcionalidades todavía no implementadas.

No se modificaron Kotlin, dependencias, SDK ni archivos Gradle. No se inició B-02.
