<div align="center">

# UNIAJC Logistics Core

Motor de pedidos de una tienda en línea, hecho en Java con cinco patrones de comportamiento.

Proyecto final de Ingeniería de Software II · UNIAJC · grupo 6303A

![Java 21](https://img.shields.io/badge/Java-21-E76F00?style=flat-square)
![JUnit 5](https://img.shields.io/badge/JUnit-5-25A162?style=flat-square)
![Pruebas](https://img.shields.io/badge/pruebas-48%20pasando-2EA44F?style=flat-square)
![Patrones](https://img.shields.io/badge/patrones-5-1F6FEB?style=flat-square)

</div>

## Integrantes

- Juan Felipe Chilito Hoyos
- Jhonny Stiven Cárdenas
- Valentina Ceballos

## Qué hace

Un pedido nace en estado Creado. Antes de aceptarlo, una cadena revisa el stock, el riesgo de fraude y si hay ruta al país de destino. Si algún eslabón lo rechaza, el pedido se queda en Creado y no se puede pagar.

Cuando se acepta pasa a Pendiente, y desde ahí se paga, se prepara, se envía y se entrega. Antes de pagar se puede cambiar la modalidad de envío, y hasta antes de enviarlo se puede aplicar un descuento o cambiar la dirección (las dos cosas se pueden deshacer). Cada cambio de estado le llega al cliente y a la auditoría, y la bodega recibe solo el paso a Pagado para generar la orden de alistamiento.

## Los cinco patrones

| Patrón | Para qué lo usamos | Clases principales | Paquete |
|---|---|---|---|
| Chain of Responsibility | Validar el pedido antes de aceptarlo | `Validador`, `ValidadorStock`, `ValidadorFraude`, `ValidadorCobertura`, `AprobacionAutomatica`, `ProcesadorPedidos` | `validacion` |
| State | El ciclo de vida del pedido | `EstadoPedido` y sus siete estados | `estado` |
| Strategy | Calcular el envío | `EstrategiaEnvio`, `EnvioEstandar`, `EnvioExpress`, `EnvioInternacional` | `envio` |
| Observer | Avisar de cada cambio de estado | `PublicadorEventos`, `ClienteNotificador`, `BodegaListener`, `AuditoriaLogger` | `eventos` |
| Command | Descuentos y cambios de dirección con deshacer | `ComandoPedido`, `AplicarDescuentoCommand`, `CambiarDireccionCommand`, `HistorialComandos` | `comando` |

Ninguna clase decide con `if` o `switch` según el estado del pedido o el tipo de envío. Cada estado sabe qué acciones permite (las demás lanzan `TransicionInvalidaException`) y cada estrategia sabe calcular su costo. Los pocos `if` que quedan validan datos, y están listados en el [documento de diseño](docs/Documento%20de%20diseño.md#regla-de-oro-cero-condicionales-por-estado-o-tipo-de-envío).

## Ciclo de vida del pedido

```mermaid
stateDiagram-v2
    direction LR
    [*] --> Creado
    Creado --> Pendiente: aceptar()
    Pendiente --> Pagado: pagar()
    Pagado --> EnPreparacion: iniciarPreparacion()
    EnPreparacion --> Enviado: enviar()
    Enviado --> Entregado: entregar()
    Pendiente --> Cancelado: cancelar()
    Pagado --> Cancelado: cancelar()
    EnPreparacion --> Cancelado: cancelar()
    Entregado --> [*]
    Cancelado --> [*]
```

En el código de la aplicación, solo `ProcesadorPedidos` llama a `aceptar()`, y solo si la cadena de validación aprobó el pedido. Las pruebas lo llaman directo para preparar pedidos que se dan por validados.

## Cómo correrlo

Hace falta Java 21. Los dos scripts usan `JAVA_HOME` si está definido y, si no, el `java` del PATH. JUnit viene en `lib/`, así que no hay que instalar nada más.

Para compilar y correr las 48 pruebas:

```
probar.bat
```

Para ver el flujo completo en consola:

```
correr.bat
```

El `Main` (`src/logistics/Main.java`) arma dos pedidos: uno a Perú, que la cadena rechaza por cobertura, y otro a Colombia, que se acepta, cambia a Express, recibe un descuento (que luego se deshace) y un cambio de dirección, se paga y llega a Entregado.

<details>
<summary>Salida de <code>correr.bat</code></summary>

```
1. Validación (Chain of Responsibility)
   Pedido PED-101 rechazado por ValidadorCobertura: No hay ruta logística hacia Perú
   Rechazado: No se puede pagar un pedido en estado Creado
   Pedido PED-100 aceptado: pasó stock, fraude y cobertura. Estado: Pendiente
2. Suscriptores (Observer)
   Cliente, auditoría y bodega suscritos
3. Envío (Strategy)
   Estándar: 10400.0
   Express: 16800.0, despacho prioritario: true
4. Operaciones con deshacer (Command)
   Total con descuento: 196800.0
   Total tras deshacer: 216800.0
   Nueva dirección: Carrera 100 # 16-20
5. Ciclo de vida (State)
   Estado: Enviado
   Rechazado: No se puede cancelar un pedido en estado Enviado
   Rechazado: No se puede modificar un pedido en estado Enviado
   Estado final: Entregado
6. Lo que registraron los observadores
   Para ana@correo.com: tu pedido PED-100 pasó a Pagado
   Para ana@correo.com: tu pedido PED-100 pasó a EnPreparacion
   Para ana@correo.com: tu pedido PED-100 pasó a Enviado
   Para ana@correo.com: tu pedido PED-100 pasó a Entregado
   Bodega: ALI-PED-100
   Auditoría: 4 transiciones
   Ejecutado: Descuento de 20000.0 al pedido PED-100
   Deshecho: Descuento de 20000.0 al pedido PED-100
   Ejecutado: Cambio de dirección del pedido PED-100 a Carrera 100 # 16-20, Cali, Colombia
```

</details>

## Diagramas

Los hicimos en StarUML; el proyecto es [`docs/uml/UNIAJC Logistics.mdj`](docs/uml/UNIAJC%20Logistics.mdj) y al lado está la fuente Mermaid de cada uno.

### Diagrama de clases

![Diagrama de clases](docs/uml/diagrama%20de%20clases.png)

### Diagrama de secuencia

Sigue el mismo orden que el `Main`: primero el pedido a Perú que la cadena rechaza y después el pedido a Colombia que se acepta y se paga.

![Diagrama de secuencia](docs/uml/diagrama%20de%20secuencia.png)

## Documentación

- [Documento de diseño](docs/Documento%20de%20diseño.md): qué problema resuelve cada patrón, qué clase cumple cada papel, por qué lo escogimos y no otro, y dónde quedaron los condicionales que sí existen.
- [Bitácora de prompts](docs/Bitácora%20de%20prompts.md): cómo usamos la IA durante el proyecto.

## Carpetas

```
src/logistics/
  Main.java      flujo completo de extremo a extremo
  modelo/        Pedido, Cliente, Producto, LineaPedido, Direccion
  validacion/    Chain of Responsibility y ProcesadorPedidos
  estado/        State
  envio/         Strategy
  eventos/       Observer
  comando/       Command
test/            las 48 pruebas (RetiroEnPunto prueba que se puede agregar una modalidad de envío sin tocar Pedido)
docs/            documento de diseño, bitácora de prompts y diagramas
lib/             JUnit 5
```
