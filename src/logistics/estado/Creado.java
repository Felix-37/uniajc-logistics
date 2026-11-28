package logistics.estado;

/**
 * Pedido recién creado que todavía no pasa la cadena de validación.
 * Solo sale de aquí cuando ProcesadorPedidos lo acepta. Mientras tanto no se
 * puede pagar, y un pedido rechazado se queda en este estado.
 */
public class Creado extends EstadoPedido {

    @Override
    public EstadoPedido aceptar() {
        return new Pendiente();
    }

    @Override
    public void verificarCambioDeEnvio() {
        // Antes de aceptarlo se puede escoger la modalidad de envío.
    }

    @Override
    public void verificarModificable() {
        // Se puede modificar.
    }
}
