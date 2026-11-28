package logistics.validacion;

import java.util.List;
import logistics.modelo.Pedido;

/**
 * Puerta de entrada de los pedidos. Todo pedido pasa por la cadena de
 * validación antes de ser aceptado: si la cadena lo aprueba, lo pasa de
 * Creado a Pendiente y lo devuelve para seguir con el flujo; si lo rechaza,
 * lanza PedidoRechazadoException con el validador y el motivo, y el pedido se
 * queda en Creado, donde no se puede pagar.
 * La cadena es la del patrón Chain of Responsibility y se recibe armada, así
 * que para cambiar los filtros no se toca esta clase.
 */
public class ProcesadorPedidos {

    private final CadenaValidacion cadena;

    public ProcesadorPedidos(CadenaValidacion cadena) {
        this.cadena = cadena;
    }

    /** Valida el pedido y lo devuelve solo si la cadena lo aprueba. */
    public Pedido recibir(Pedido pedido) {
        ResultadoValidacion resultado = cadena.validar(pedido);
        // Este if mira el resultado de la validación, no el estado del pedido
        // ni el tipo de envío.
        if (!resultado.aprobado()) {
            throw new PedidoRechazadoException(pedido.getId(), resultado);
        }
        pedido.aceptar();
        return pedido;
    }

    /** Los rechazos registrados por la cadena, con su motivo exacto. */
    public List<ResultadoValidacion> getRechazos() {
        return cadena.getRechazos();
    }
}
