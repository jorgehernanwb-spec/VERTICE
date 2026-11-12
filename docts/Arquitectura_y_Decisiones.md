# Arquitectura y decisiones


## Arquitectura y decisiones v1.0


## ADR-01 — Kotlin y aplicación local

Elegido por el usuario. Kotlin/Compose/Room; sin API ni login. Un módulo app inicialmente evita complejidad innecesaria. Añadir módulos Gradle solo ante necesidad medida. El Proyecto 2 no aporta tablas a este proyecto.


## ADR-02 — Capas y MVVM

UI Compose emite acciones a ViewModel; ViewModel publica StateFlow inmutable y consume casos de uso. Dominio contiene reglas temporales, gas y contratos de repositorio. Datos implementa esos contratos con Room. Plataforma implementa alarmas y notificaciones. Composition root enlaza dependencias; empezar con inyección por constructor, sin imponer un framework de DI.

Dominio no importa Compose, Context, AlarmManager ni Room. UI y receptores llaman los mismos casos de uso. Repositorios son frontera de persistencia; DAO nunca se usa desde una pantalla. Esta es una adaptación explícita, no una copia literal de la guía Android.

| Ruta prevista bajo app/src/main/java/<namespace>/ | Responsabilidad | Dependencias permitidas |
| --- | --- | --- |
| ui/theme, ui/components | Tokens, controles compartidos | Compose y modelos de UI |
| ui/home, suppliers, payments, gas, history, settings | Pantallas, UiState y ViewModels | Dominio; componentes compartidos |
| domain/model, usecase, repository | Modelos, reglas y contratos | Kotlin, java.time y coroutines si corresponde |
| data/local, data/repository | Room, DAO, mappers y transacciones | Contratos de dominio y Room |
| platform/reminders | Scheduler, receptores y notificador | Contratos y APIs Android |
| app/ | Activity y composición de dependencias | Ensambla las capas |
| app/src/debug/ | Inspector y mapa de componentes | Solo variante debug |


## ADR-03 — Tiempo e identidad

Propuesta operativa: zona America/Santiago explícita y visible; no usar offset UTC fijo. Fechas comerciales LocalDate; pagos YearMonth; ejecución con Instant y ZoneId. Inyectar Clock para pruebas. Resolver horarios inexistentes por salto DST al primer instante válido; ambiguos con primer offset, documentado y probado. No cambiar fechas comerciales al viajar sin decisión explícita del usuario.

Clave de pedido: proveedorId + fechaReparto. Clave de pago: servicioId + periodo. Identidad de alarma: tipo + ocurrenciaId + instanteProgramado + revisión. PendingIntent explícito e inmutable con URI única, sin depender de hashCode para distinguir identidades. Validar ID, estado y revisión antes de actuar.


## ADR-04 — Programación resiliente

Room es fuente de verdad. Guardar intención de programación/cancelación y respuesta en transacción; conciliador aplica efectos Android después. Si hay caída entre commit y cancelación, receptor consulta estado y descarta evento resuelto. Reconciliar al abrir, reiniciar teléfono, cambiar hora/zona y recuperar permiso. No reproducir en ráfaga avisos vencidos; pendientes siguen visibles.

Programar avisos individuales futuros, no alarma periódica que derive a través de DST. Comprobar permisos antes de usar alarmas exactas; no asumir USE_EXACT_ALARM permitido. Prueba técnica temprana evalúa SCHEDULE_EXACT_ALARM y degradación visible a avisos aproximados si se elige ofrecerla. Notificaciones requieren permiso propio en versiones aplicables. No se garantiza puntualidad bajo detención forzada, teléfono apagado o restricciones del fabricante.


## ADR-05 — Historial y gas

Eliminar proveedor con historial significa desactivar y ocultar del catálogo activo; cancelar futuros avisos, preservar instantáneas. Sin borrado destructivo automático. Gas: transacción cierra ciclo abierto y abre nuevo; exclusión mutua en escritura garantiza uno abierto. Estadística calculada, no columna duplicada persistida. Configuración incompleta no impide registrar cambios o consultar historial.


## Mapa de llamadas previsto

Botón de pedido / acción de notificación → ResolveOrderUseCase → OrderRepository.resolveAndQueueCancellation → Room transaction → ReminderReconciler.

Registrar cambio → RegisterGasChangeUseCase → GasRepository.replaceActiveCycle → Room transaction → EstimateGasUseCase → ReminderReconciler.

Pantalla Inicio → HomeViewModel → repositorios observables y casos de uso → UiState → HomeScreen. Completar nombres/rutas reales y regresiones por módulo con cada tarea; no añadir números de línea ficticios.
