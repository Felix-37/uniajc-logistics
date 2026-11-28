package logistics.comando;

import logistics.modelo.Pedido;

/** Aplica un descuento en pesos y recuerda el que había para poder deshacerlo. */
public class AplicarDescuentoCommand implements ComandoPedido {

    private final Pedido pedido;
    private final double descuento;
    private double descuentoAnterior;

    public AplicarDescuentoCommand(Pedido pedido, double descuento) {
        this.pedido = pedido;
        this.descuento = descuento;
    }

    @Override
    public void ejecutar() {
        double anterior = pedido.getDescuento();
        pedido.setDescuento(descuento);
        descuentoAnterior = anterior;
    }

    @Override
    public void deshacer() {
        pedido.setDescuento(descuentoAnterior);
    }

    @Override
    public String descripcion() {
        return "Descuento de " + descuento + " al pedido " + pedido.getId();
    }
}
