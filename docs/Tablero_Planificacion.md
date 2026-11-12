# Tablero de planificación


## Tablero de desarrollo

Tablero documental, no sincronizado con una plataforma externa. Columnas: Preparado, Pendiente, En curso, En revisión, Hecho. B-00 está preparado y B-01 está completada técnicamente; las funcionalidades de la aplicación siguen pendientes. Mover a Hecho exige evidencia y aceptación.

| ID | Tarea | Estado | Depende de | Requisitos | Aceptación |
| --- | --- | --- | --- | --- | --- |
| B-00 | Documentación y modelado | Preparado | — | RF-01…12 / RNF-01…06 | Este paquete y diagramas coherentes |
| B-01 | Verificar entorno existente | Hecho (completada técnicamente) | B-00 | RNF-05 | Wrapper, versiones, build debug, prueba unitaria y Lint verificados. Comandos, resultados, advertencias y límites en [B-01_Verificacion_Entorno.md](B-01_Verificacion_Entorno.md). Cierre documental: 12-11-2026; sin commit automático |
| B-02 | Prueba técnica de notificaciones | Pendiente | B-01 | RF-08 | Permitir/denegar/revocar; alarma en dispositivo y diagnóstico con evidencia |
| B-03 | Dominio y calendario | Pendiente | B-01 | RF-02…06,RF-11 | Medianoche, DST, idempotencia y estadística probadas con reloj fijo |
| B-04 | Room y repositorios | Pendiente | B-03 | RF-01,RF-07,RNF-02 | Unicidad, transacciones, reapertura y esquema exportado |
| B-05 | Tema y navegación accesible | Pendiente | B-01 | RF-09,RNF-04 | Paleta común, títulos centrados y ruta completa sin gestos obligatorios |
| B-06 | Pedidos completos | Pendiente | B-02,B-04,B-05 | RF-01…04 | CRUD, calendario y ambas respuestas con cancelación persistente |
| B-07 | Pagos completos | Pendiente | B-02,B-04,B-05 | RF-05,RF-06 | Toteat/Internet por mes; falta de horario visible; cancelar al pagar |
| B-08 | Gas completo | Pendiente | B-02,B-04,B-05 | RF-10…12 | Primer registro, cambio, promedio, historial y aviso configurado |
| B-09 | Órbita y marcas | Pendiente | B-05,B-06,B-07,B-08 | RF-09,RNF-04 | Gesto, botones, foco, movimiento reducido y recursos verificados |
| B-10 | Historial, ajustes e inspector | Pendiente | B-06,B-07,B-08 | RF-07,RF-08,RNF-06 | Historial unificado; letra clara; inspector solo debug |
| B-11 | Regresión, seguridad y entrega | Pendiente | B-09,B-10 | Todos | CI, pruebas reales, migración, release sin inspector y guía de instalación |

Cada tarjeta al comenzar añade responsable, archivo/clase/función reales, pruebas, commit y evidencia. Arquitectura: B-01/B-03/B-04; Atomic Design: B-05/B-09; Unit: B-03; Integration: B-04; UI: B-05/B-09/B-10; E2E: B-06/B-07/B-08/B-11. Estas tarjetas concretan el Protocolo Maestro.
