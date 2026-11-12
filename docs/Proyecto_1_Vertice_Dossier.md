# PROYECTO 1 — PEDIDOS NOTIFICACIONES VÉRTICE

**Dossier descargable** · Actualizado el 11 de noviembre de 2026

Este dossier reúne las decisiones conocidas, las reglas comerciales, la arquitectura, los requisitos y el estado del proyecto. El archivo HTML incluido contiene los **14 diagramas completos**; también se entregan individualmente en SVG.

**Estado:** existe documentación y planificación, con trabajo inicial en el entorno Android/Codex; no se considera la aplicación terminada ni se certifican pruebas o APK final. No confundir con el Proyecto 2 (Inventario y Control de Costos en Excel).

---

# Pedidos Notificaciones Vértice — Base maestra

Versión 1.0 · 10 de noviembre de 2026 · Responsable: Jorge Hernán Wachtendorff Berríos.
Estado: especificación y preparación para Codex. La app Android todavía no está implementada.

## 1. Alcance y documentos rectores

Aplicación Android local para recordar pedidos, pagos mensuales y cambios de gas. Un usuario inicial. Confirmar pedidos con un toque, sin registrar productos ni cantidades. Proyecto 2, Inventario y Control de Costos, permanece separado y en Excel. No incluye stock, OCR, contabilidad, pagos bancarios, envío de pedidos, cuentas, servidor ni sincronización.

Se aplica el Protocolo Maestro de Desarrollo de Software con IA (28-10-2026) y la Guía de desarrollo (07-11-2026): arquitectura explícita, responsabilidades separadas, diagramas editables, componentes reutilizables, trazabilidad y pruebas con evidencia. Las reglas de otros proyectos no se incorporan automáticamente.

Esta revisión sustituye la v0.1 y el modelado anterior: incorpora gas y Campfrut, fija el diseño aprobado y elimina el cierre de decisiones menores como requisito previo para avanzar. Las elecciones técnicas siguientes son propuestas de implementación reversibles, no nuevas reglas comerciales impuestas al usuario.

## 2. Herramientas y arquitectura

| Área | Selección |
|---|---|
| Lenguaje y entorno | Kotlin y Android Studio |
| Interfaz | Jetpack Compose; MVVM en presentación y flujo unidireccional |
| Datos | Room sobre SQLite, privados y locales |
| Recordatorios | AlarmManager y notificaciones Android |
| Organización | Un módulo Gradle inicial; paquetes UI, dominio, datos y plataforma |
| Desarrollo | Git/GitHub y Codex por tareas verificables |

No se necesita Django, Python ni una API propia. Las versiones compatibles de JDK, Gradle, AGP, Kotlin, Compose, Room y SDK se fijarán durante la creación del proyecto; no están instaladas ni verificadas por este documento. MVVM se selecciona para esta app Android, no como arquitectura obligatoria universal.

## 3. Catálogo inicial confirmado

| Categoría | Proveedor mostrado | Reparto | Pedido |
|---|---|---|---|
| Cervezas | Edelstoff | Martes y jueves | Lunes y miércoles |
| Destilados | Destilados, nombre comercial por completar | Lunes a sábado | Domingo a viernes |
| Hielos | Monkey / IceMonkey | Lunes a sábado | Domingo a viernes |
| Pulpas | Campfrut | Lunes a sábado | Domingo a viernes |

Campfrut es la grafía definitiva. No usar Ilse ni Camp Fruit para este proveedor. Los cuatro registros son independientes. No buscar ni inventar un logo de Campfrut.

## 4. Reglas de pedidos

La fecha de pedido es la fecha local de reparto menos un día. Avisos predeterminados a las 22:00 y repeticiones 23:00, 00:00, 01:00 y 02:00. Las repeticiones después de medianoche pertenecen al mismo pedido, identificado por proveedor y fecha de reparto. “Pedido realizado” y “No necesito pedir” cancelan los avisos restantes de esa ocurrencia, guardan historial y no alteran pedidos futuros.

No crear un estado automático “Olvidado”. Al finalizar la ventana cesan las repeticiones y una ocurrencia sin respuesta conserva Pendiente. Proveedores permiten alta, edición y eliminación con nombre, días de reparto y hora. Propuesta técnica: eliminación lógica cuando hay historial; las etiquetas históricas se conservan mediante instantáneas. Cambios de calendario regeneran avisos futuros y anulan planes anteriores mediante revisión, sin reescribir respuestas históricas.

Propuesta para horario personalizado: primera hora elegida en el día de pedido, repetir cada hora hasta las 02:00 del día siguiente; mostrar la lista resultante antes de guardar. Nunca trasladar una hora diurna automáticamente al día de reparto. Esta generalización debe ser visible en el formulario y sus pruebas; el comportamiento confirmado sigue siendo 22:00–02:00.

## 5. Pagos recurrentes

| Servicio | Ventana mensual | Comportamiento |
|---|---|---|
| Toteat | Días 5 a 10 | Urgencia creciente; riesgo de corte el 14 según información del usuario |
| Internet | Días 10 a 15 | Recordatorio mensual; el 15 no es vencimiento estricto confirmado |

“Pagado” resuelve solo el mes seleccionado y detiene sus avisos. No implica pago bancario ni comprobación externa. No presentar el día 14 de Toteat como vencimiento contractual verificado. La hora y frecuencia de avisos de pagos aún no fueron fijadas: configurarlas desde la app y mostrar “Horario por configurar” mientras falten. No heredar silenciosamente 22:00. La urgencia puede mostrarse por cercanía al final de la ventana, sin inventar una frecuencia creciente ni alertas fuera de ella.

## 6. Gas de 45 kg

Un cilindro en uso a la vez. Registrar instalación o cambio con fecha/hora; el primer registro inicia el seguimiento y no genera una duración inventada. Cada cambio posterior cierra el ciclo anterior y abre el nuevo en una transacción. Conservar historial y duración de cada ciclo cerrado.

Propuesta de cálculo: duración en horas transcurridas entre instantes, promedio aritmético de ciclos completos válidos; presentación en días con un decimal. Estimación siguiente = instalación actual + promedio. Mostrar cantidad de ciclos usados. Con cero ciclos cerrados: “Sin datos suficientes”. No incluir el ciclo abierto en el promedio ni afirmar nivel real de gas. Es una estimación de consumo, no un sensor ni una garantía de disponibilidad.

Rechazar fechas futuras o anteriores al inicio vigente; una corrección histórica recalcula estimación y avisos. No prohibir dos cambios distintos el mismo día; diferenciar por instante e ID. Un aviso preventivo requiere anticipación y hora configuradas por el usuario; mientras falten, mostrar estimación sin prometer una alarma activa. Al registrar un nuevo cambio, invalidar el aviso del ciclo anterior.

## 7. Requisitos y aceptación

| ID | Requisito | Aceptación |
|---|---|---|
| RF-01 | Gestionar proveedores | Nombre, días y hora válidos persisten al reabrir; historial preservado |
| RF-02 | Calcular pedidos | Lunes de reparto produce domingo de pedido |
| RF-03 | Repetir avisos | Cinco avisos por defecto; misma ocurrencia a medianoche |
| RF-04 | Resolver pedidos | Ambas respuestas cancelan el resto; doble toque es idempotente |
| RF-05 | Gestionar pagos mensuales | Una ocurrencia por servicio y mes |
| RF-06 | Marcar pagado | No altera meses futuros ni otros servicios |
| RF-07 | Consultar historial | Pedidos, pagos y gas conservan fecha y resultado |
| RF-08 | Diagnosticar permisos | Bloqueo visible; no mostrar falso éxito al programar |
| RF-09 | Navegar por Inicio orbital | Pedidos, Pagos y Gas accesibles con gesto y botones |
| RF-10 | Registrar cambio de gas | Cerrar ciclo anterior y abrir actual de forma atómica |
| RF-11 | Estimar duración de gas | Media solo de ciclos cerrados; sin datos no hay estimación |
| RF-12 | Avisar cambio estimado | Solo con datos y configuración; invalidar al cambiar cilindro |
| RNF-01 | Operación local | Funciones principales operan sin internet |
| RNF-02 | Integridad | Claves únicas, transacciones y reconciliación evitan duplicados |
| RNF-03 | Seguridad | Datos privados, permisos mínimos y acciones validadas por ID |
| RNF-04 | Accesibilidad | Texto legible, títulos centrados, alternativas a los gestos |
| RNF-05 | Mantenimiento | UI sin SQL ni cálculos de recurrencia; reglas reutilizables |
| RNF-06 | Inspector de desarrollo | Selecciona componentes sin ejecutar; ausente de release |

## 8. Diseño aprobado

Todas las pantallas comparten negro y dorado discreto. Fondo #111211, tarjeta #1C1C19, superficie de acento #211F19, dorado #B49A62, texto #F0EDE6, secundario #B7B3AA y borde #38372F. Los bordes decorativos no deben ser la única señal de estado o foco.

VÉRTICE y “PEDIDOS Y NOTIFICACIONES” centrados arriba. Icono de engranaje para Ajustes. Todos los títulos de pantallas y paneles centrados. Inicio con rotonda 3D manipulable: Pedidos, Pagos y Gas; arrastre horizontal, flechas y selector con etiquetas. Mantener alternativa sin movimiento y respetar accesibilidad.

Barra inferior: Inicio, Proveedores, Pagos, Historial y Gas. Ajustes desde el encabezado. Pedidos muestra Edelstoff, Monkey y Campfrut; Pagos usa Toteat y símbolo de internet; Gas usa cilindro. No sustituir ni redibujar logos sin recurso autorizado. El logo definitivo de Vértice debe verificarse antes de incorporarlo; la palabra centrada puede funcionar como recurso provisional explícito.

“Recordatorios activados” y demás textos de Ajustes deben tener color claro explícito, incluso junto a interruptores. Revisar fuente grande, TalkBack, áreas táctiles y contraste en dispositivo real. El prototipo aprobado es referencia visual y simulación: sus fechas de ejemplo y datos en memoria no son implementación Android.

## 9. Entrega y trazabilidad

El paquete incluye arquitectura/ADR, modelo de datos, diseño, 14 diagramas editables y SVG, tablero CSV/Markdown, plan de pruebas, AGENTS.md y prompts por etapa. La planificación está preparada; todas las tareas de código, CI, pruebas Android y APK siguen pendientes.

Trazar requisito → diagrama → tarea → caso de uso/pantalla → archivo real al implementar → prueba → evidencia/commit. Las rutas del paquete son previstas, no archivos Kotlin existentes. No bloquear el desarrollo por horarios aún no configurados; representar esos estados de forma explícita. La entrega final exige pruebas en teléfono, migraciones, permisos, cancelación de avisos, instalación y recuperación documentadas.


## 10. Próximos pasos de desarrollo

1. Verificar y estabilizar el entorno de Android Studio, Gradle, JDK, SDK y emulador/dispositivo, especialmente la memoria disponible del equipo.
2. Confirmar estado real del repositorio antes de dar por completado cualquier ítem del tablero.
3. Implementar de forma incremental las capas y pruebas unitarias, empezando por entidades y recurrencias de pedidos.
4. Integrar Room, programación y cancelación de avisos, comprobación de permisos y recuperación tras reinicio.
5. Completar las pantallas y navegación con recursos visuales autorizados.
6. Ejecutar pruebas de integración, UI, E2E, accesibilidad, rendimiento y seguridad, con evidencia y rutas de archivo.
7. Generar y validar una APK instalable en un dispositivo real.

## 11. Archivos incluidos en el paquete

- `Vertice_Proyecto1_Base_Maestra.md`: especificación fuente completa.
- `Vertice_Requisitos_y_Diagramas.html`: documento navegable con 14 diagramas.
- `Diagramas_SVG/`: gráficos individuales editables y escalables.
- `Arquitectura_y_Decisiones.md`: decisiones extraídas del documento original.
- `Tablero_Planificacion.md`: tareas y estado del tablero documental.
- `Proyecto_1_Vertice_Dossier.docx` y `.pdf`: lectura e impresión.
- `README.txt`: instrucciones de uso del paquete.

**Importante:** el paquete documenta el proyecto. No contiene el código completo de la aplicación, ni una APK funcional.
