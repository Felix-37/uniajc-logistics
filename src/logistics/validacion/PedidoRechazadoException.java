package logistics.validacion;

/** Excepción de dominio: la cadena de validación rechazó el pedido. */
public class PedidoRechazadoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient ResultadoValidacion resultado;

    public PedidoRechazadoException(String idPedido, ResultadoValidacion resultado) {
        super("Pedido " + idPedido + " rechazado por " + resultado.validador() + ": " + resultado.motivo());
        this.resultado = resultado;
    }

    public ResultadoValidacion getResultado() {
        return resultado;
    }
}
