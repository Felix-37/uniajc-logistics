# Documento de diseño

Aquí explicamos qué problema resuelve cada patrón en UNIAJC Logistics, qué clase cumple cada papel, por qué escogimos ese patrón y no otro, y cómo evitamos los condicionales por estado o por tipo de envío.

Los diagramas están en `docs/uml/`: el proyecto de StarUML (`UNIAJC Logistics.mdj`), las imágenes del diagrama de clases y del de secuencia, y su fuente Mermaid. El de secuencia sigue el mismo orden que el `Main`: primero un pedido a Perú que la cadena rechaza y después uno a Colombia que se acepta y se paga.

![Diagrama de clases](uml/diagrama%20de%20clases.png)

![Diagrama de secuencia](uml/diagrama%20de%20secuencia.png)

## Flujo completo

1. El operador crea el `Pedido`, que nace en el estado `Creado`, y se lo entrega a `ProcesadorPedidos.recibir()`.
2. El procesador pasa el pedido por la `CadenaValidacion` (stock, fraude, cobertura). Si un eslabón lo rechaza, lanza `PedidoRechazadoException` con el validador y el motivo, y el pedido se queda en `Creado`, donde no se puede pagar.
3. Si la cadena lo aprueba, el procesador lo acepta (`Creado` pasa a `Pendiente`). Después se suscriben los observadores y el cliente puede escoger o cambiar el envío antes de pagar.
4. El operador puede aplicar descuentos o cambiar la dirección con comandos que se pueden deshacer mientras el pedido no haya salido.
5. El pedido avanza por sus estados. Cada transición exitosa publica un evento para los observadores.

`Main.ejecutar()` recorre ese flujo y además muestra un pedido rechazado por cobertura que luego no se puede pagar, un intento de cancelar después de enviar y un deshacer que falla porque el pedido ya salió.

## Chain of Responsibility: validación del pedido

**Problema.** Antes de aceptar un pedido hay que revisar varias reglas en orden, y cada regla puede detener el proceso. Si todo esto va en un solo método, queda una cadena de `if` que hay que tocar cada vez que llega una regla nueva.

**Roles.**

| Papel | Clase |
|---|---|
| Manejador abstracto | `Validador` |
| Manejadores concretos | `ValidadorStock`, `ValidadorFraude`, `ValidadorCobertura` |
| Final de la cadena | `AprobacionAutomatica` |
| Quien arma la cadena | `CadenaValidacion` |
| Cliente | `ProcesadorPedidos` |

**Cómo funciona.** Cada validador revisa una sola cosa en `revisar()`. Si aprueba, `validar()` le pasa el pedido al siguiente; si rechaza, la cadena se detiene ahí y devuelve el `ResultadoValidacion` con el motivo exacto. El siguiente de cada eslabón arranca apuntando a `AprobacionAutomatica`, así nunca hay que preguntar si existe un siguiente. `CadenaValidacion` recibe la lista de validadores y los enlaza en ese orden, de modo que agregar, quitar o reordenar filtros solo cambia la lista.

**Por qué este y no otro.** Con Decorator también se envuelven objetos uno dentro de otro, pero todos los decoradores se ejecutan siempre; aquí necesitamos que el primero que rechaza corte el flujo. Con Bridge se separa una abstracción de su implementación para que varíen por aparte, y eso no tiene que ver con un pipeline de filtros. Strategy escoge un algoritmo entre varios, pero aquí corren varios en secuencia.

**Por qué clase abstracta.** `Validador` tiene comportamiento común: guardar el siguiente y decidir si se continúa. Por eso es abstracta y no interfaz; cada subclase solo implementa su regla.

**Pedido y su validador.** `ProcesadorPedidos` conecta la cadena con el pedido. Solo él llama a `pedido.aceptar()`, y solo cuando la cadena aprueba. Un pedido que no pasó la cadena sigue en `Creado`, y ese estado no deja pagarlo: lo impide el patrón State, sin un `if` sobre una bandera de "validado".

**El final de la cadena.** `CadenaValidacion` enlaza siempre el último validador con `AprobacionAutomatica`, aunque ese validador viniera de otra cadena. Y `ValidadorStock` suma las unidades por SKU, por si el mismo producto viene en varias líneas.

## State: ciclo de vida del pedido

**Problema.** Lo que se puede hacer con un pedido depende del estado en que está. Con condicionales, cada método de `Pedido` tendría un `switch` sobre el estado, y un estado nuevo obligaría a tocarlos todos.

**Roles.**

| Papel | Clase |
|---|---|
| Contexto | `Pedido` |
| Estado abstracto | `EstadoPedido` |
| Estados concretos | `Creado`, `Pendiente`, `Pagado`, `EnPreparacion`, `Enviado`, `Entregado`, `Cancelado` |
| Excepción de dominio | `TransicionInvalidaException` |

**Cómo funciona.** `Pedido` delega cada acción en su estado actual (`estado.pagar()`, `estado.enviar()`, ...) y se queda con el estado que este devuelve. En `EstadoPedido`, cada acción lanza `TransicionInvalidaException` por defecto. Cada estado concreto sobrescribe solo las transiciones que permite:

| Estado | Acciones permitidas |
|---|---|
| `Creado` | aceptar (solo desde `ProcesadorPedidos`), cambiar el envío, modificar |
| `Pendiente` | pagar, cancelar, cambiar el envío, modificar |
| `Pagado` | iniciar preparación, cancelar, modificar |
| `EnPreparacion` | enviar, cancelar, modificar |
| `Enviado` | entregar |
| `Entregado` y `Cancelado` | ninguna (son terminales) |

Así se cumplen las reglas del enunciado sin preguntar en qué estado está el pedido: no se prepara sin pagar, solo se cancela desde `Pendiente`, `Pagado` o `EnPreparacion`, cancelar después de enviar lanza la excepción de dominio y `Entregado` no admite cambios.

**Por qué agregamos `Creado`.** La sección 3.2 pide los seis estados de `Pendiente` a `Cancelado`, y la sección 2 del enunciado nombra también un estado `Creado` antes del pago. Lo usamos para que el ciclo de vida no deje pagar un pedido que la cadena no aprobó. `Creado` no se puede cancelar, porque el enunciado solo permite cancelar desde `Pendiente`, `Pagado` o `EnPreparacion`.

**Por qué este y no otro.** Strategy tiene la misma estructura, pero las estrategias no cambian solas; aquí es el propio estado el que decide cuál sigue. Una tabla de transiciones en un mapa también serviría, pero las reglas de cada estado (cambiar el envío, modificar) quedarían repartidas por fuera de los estados.

**Por qué clase abstracta.** El comportamiento por defecto (rechazar todo) vive en `EstadoPedido`. Con una interfaz, cada estado tendría que repetir las acciones que no permite.

## Strategy: cálculo del envío

**Problema.** El costo del envío cambia según la modalidad, y el cliente puede cambiarla antes de pagar. Con condicionales, `Pedido` tendría un `if (tipo == ...)` por modalidad, y una modalidad nueva obligaría a tocarlo.

**Roles.**

| Papel | Clase |
|---|---|
| Contexto | `Pedido` |
| Estrategia | `EstrategiaEnvio` (interfaz) |
| Estrategias concretas | `EnvioEstandar`, `EnvioExpress`, `EnvioInternacional` |
| Datos que recibe | `Paquete` |

**Cómo funciona.** `Pedido` guarda la estrategia y le pasa un `Paquete` con el peso, el valor declarado y el país. `total()` se recalcula con la estrategia que esté puesta, así que al cambiarla el total cambia solo. `cambiarEnvio()` le pregunta al estado si se permite; después del pago no se permite.

- **Estándar:** tarifa base más un costo por kilo.
- **Express:** la tarifa base por 1,8, más el costo por kilo, con despacho prioritario.
- **Internacional:** una tarifa por país (zona) más un recargo arancelario sobre el valor declarado.

**Abierto/Cerrado.** En las pruebas agregamos `RetiroEnPunto`, una modalidad nueva que funciona sin modificar ninguna clase existente.

**Por qué interfaz.** Las modalidades no comparten código, solo el contrato. `despachoPrioritario()` es un método `default` que devuelve `false`, y solo Express lo sobrescribe.

**Escoger la modalidad sin if.** Quien arma el pedido crea directamente la estrategia (`new EnvioExpress()`). No hay ningún `if` ni `switch` que traduzca un número o un texto a una modalidad.

## Observer: notificaciones y auditoría

**Problema.** Cuando un pedido cambia de estado hay que avisarle al cliente, a la bodega y a la auditoría. Si `Pedido` llamara a cada módulo directamente, quedaría acoplado a todos y habría que tocarlo por cada módulo nuevo.

**Roles.**

| Papel | Clase |
|---|---|
| Sujeto | `Pedido`, que delega en `PublicadorEventos` |
| Observador | `ObservadorPedido` (interfaz) |
| Observadores concretos | `ClienteNotificador`, `BodegaListener`, `AuditoriaLogger` |
| Evento | `EventoPedido` |

**Cómo funciona.** Después de cada transición exitosa, `Pedido` publica un `EventoPedido` con el pedido, el correo del cliente, el estado anterior, el nuevo y la hora. Si la transición falla, no se publica nada. `PublicadorEventos` guarda los suscriptores de dos formas:

- `suscribir()`: el observador recibe todas las transiciones (cliente y auditoría).
- `suscribirA(Pagado.class, bodega)`: el observador solo recibe las transiciones que llegan a ese estado. Se guardan en un mapa por clase de estado, así la bodega solo genera la orden de alistamiento al pagar, sin un `if` dentro de `BodegaListener`.

**Por qué este y no otro.** Con Mediator los módulos hablarían entre sí a través de un centro, pero aquí la comunicación va en un solo sentido: el pedido avisa y los demás escuchan. Con Facade se esconderían los tres módulos detrás de una clase, y esa clase tendría que cambiar cada vez que llega un suscriptor nuevo.

**Por qué interfaz.** Los observadores no comparten código, solo el método `alCambiarEstado()`.

## Command: operaciones con deshacer

**Problema.** El operador aplica descuentos y cambia la dirección, y tiene que poder deshacerlo mientras el pedido no haya salido. También se necesita un historial de lo que se hizo.

**Roles.**

| Papel | Clase |
|---|---|
| Comando | `ComandoPedido` (interfaz) |
| Comandos concretos | `AplicarDescuentoCommand`, `CambiarDireccionCommand` |
| Invocador | `HistorialComandos` |
| Receptor | `Pedido` |

**Cómo funciona.** Cada comando guarda el valor anterior antes de cambiarlo, para poder restaurarlo en `deshacer()`. `HistorialComandos` guarda los comandos en una pila, así se deshacen del último al primero, y anota cada ejecución y cada deshacer en la auditoría. El comando no decide si se puede modificar: `Pedido` le pregunta al estado con `verificarModificable()`, y después de `Enviado` lanza la excepción. Si el deshacer falla, el comando se queda en la pila y el valor no cambia.

**Por qué este y no otro.** Memento guarda una foto completa del objeto para restaurarla. Aquí cada operación solo necesita recordar un valor, y además queremos el historial de operaciones, que es lo que da Command.

**Por qué interfaz.** Los comandos no comparten código; cada uno sabe qué cambiar y cómo revertirlo.

## Regla de oro: cero condicionales por estado o tipo de envío

No hay ningún `switch` ni `instanceof` en `src/`. Los `if` que quedan son validaciones de datos:

| Archivo | Qué revisa |
|---|---|
| `LineaPedido` | La cantidad es mayor que cero. |
| `Producto` | El precio y el peso no son negativos. |
| `Pedido` (constructor) | El pedido tiene al menos un producto. |
| `Pedido.setDescuento` | El descuento está entre 0 y el subtotal. |
| `Pedido.setDireccion` | La nueva dirección queda en el mismo país, porque la cobertura y la tarifa se calcularon para ese país. |
| `CadenaValidacion` | La lista de validadores no está vacía, y registrar el rechazo. |
| `ProcesadorPedidos` | Si la cadena aprobó el pedido. |

Ninguno decide el comportamiento según el estado del pedido o la modalidad de envío. Eso lo deciden el polimorfismo de `EstadoPedido` y de `EstrategiaEnvio`.

## Herencia o interfaz

No todo es herencia. Usamos clase abstracta solo donde hay un comportamiento común que heredar:

- `Validador`: el enlace al siguiente y la decisión de continuar.
- `EstadoPedido`: rechazar por defecto todo lo que el estado no permite.

Usamos interfaz donde las implementaciones solo comparten el contrato: `EstrategiaEnvio`, `ObservadorPedido` y `ComandoPedido`.

## Pruebas

Corremos `probar.bat`: son 48 pruebas con JUnit 5. Cubren:

- las transiciones inválidas (pagar un pedido que no se ha aceptado, aceptar dos veces, preparar sin pagar, pagar dos veces, cancelar después de enviar, saltarse pasos, que `Enviado` no vuelva a preparación, y que `Entregado` y `Cancelado` sean terminales);
- cada rechazo de la cadena con su motivo, que la cadena se detiene en el primer rechazo, el stock sumado por SKU y un validador reutilizado en otra cadena;
- que el procesador solo acepta pedidos aprobados y que uno rechazado no se puede pagar;
- el cambio de estrategia en ejecución con el total recalculado;
- los observadores, incluido que la bodega solo reacciona al pago;
- los comandos con su deshacer, también cuando el deshacer falla después de enviar, y que el cambio de dirección no cambie de país;
- el principio Abierto/Cerrado: una modalidad de envío, un filtro y un suscriptor nuevos sin tocar las clases existentes;
- el flujo completo del Main.
