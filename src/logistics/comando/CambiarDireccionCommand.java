package logistics.comando;

import logistics.modelo.Direccion;
import logistics.modelo.Pedido;

/** Cambia la dirección de entrega y recuerda la anterior para poder deshacerlo. */
public class CambiarDireccionCommand implements ComandoPedido {

    private final Pedido pedido;
    private final Direccion nueva;
    private Direccion anterior;

    public CambiarDireccionCommand(Pedido pedido, Direccion nueva) {
        this.pedido = pedido;
        this.nueva = nueva;
    }

    @Override
    public void ejecutar() {
        Direccion actual = pedido.getDireccion();
        pedido.setDireccion(nueva);
        anterior = actual;
    }

    @Override
    public void deshacer() {
        pedido.setDireccion(anterior);
    }

    @Override
    public String descripcion() {
        return "Cambio de dirección del pedido " + pedido.getId() + " a " + nueva;
    }
}
