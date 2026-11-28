package logistics.comando;

/**
 * Operación administrativa sobre un pedido (patrón Command). Guarda lo
 * necesario para deshacerse. Si el pedido ya se envió, tanto ejecutar como
 * deshacer lanzan TransicionInvalidaException, porque esa regla la decide
 * el estado del pedido.
 */
public interface ComandoPedido {

    void ejecutar();

    void deshacer();

    String descripcion();
}
