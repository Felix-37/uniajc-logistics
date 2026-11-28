package logistics.validacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;
import logistics.estado.Creado;
import logistics.estado.Pendiente;
import logistics.estado.TransicionInvalidaException;
import logistics.modelo.Cliente;
import logistics.modelo.Direccion;
import logistics.modelo.LineaPedido;
import logistics.modelo.Pedido;
import logistics.modelo.Producto;
import org.junit.jupiter.api.Test;

class ProcesadorPedidosTest {

    private final Producto mouse = new Producto("P2", "Mouse", 40_000, 0.2);
    private final Cliente cliente = new Cliente("C1", "Ana", "ana@correo.com", true);
    private final Direccion cali = new Direccion("Calle 5 # 10-20", "Cali", "Colombia");

    private final ProcesadorPedidos procesador = new ProcesadorPedidos(new CadenaValidacion(List.of(
            new ValidadorStock(new Inventario().agregar("P2", 10)),
            new ValidadorFraude(1_000_000),
            new ValidadorCobertura(Set.of("Colombia")))));

    @Test
    void aceptaYDevuelveElPedidoQueLaCadenaAprueba() {
        Pedido pedido = new Pedido("PED-1", cliente, List.of(new LineaPedido(mouse, 2)), cali);

        assertSame(pedido, procesador.recibir(pedido));
        assertInstanceOf(Pendiente.class, pedido.getEstado());
        assertEquals(List.of(), procesador.getRechazos());
    }

    @Test
    void unPedidoRechazadoSeQuedaEnCreadoYNoSePuedePagar() {
        Pedido pedido = new Pedido("PED-3", cliente, List.of(new LineaPedido(mouse, 11)), cali);

        assertThrows(PedidoRechazadoException.class, () -> procesador.recibir(pedido));

        assertInstanceOf(Creado.class, pedido.getEstado());
        assertThrows(TransicionInvalidaException.class, pedido::pagar);
    }

    @Test
    void rechazaElPedidoConElValidadorYElMotivoExacto() {
        Pedido pedido = new Pedido("PED-2", cliente, List.of(new LineaPedido(mouse, 11)), cali);

        PedidoRechazadoException e = assertThrows(PedidoRechazadoException.class,
                () -> procesador.recibir(pedido));

        assertEquals("ValidadorStock", e.getResultado().validador());
        assertEquals("Pedido PED-2 rechazado por ValidadorStock: Sin stock suficiente de P2: pide 11, hay 10",
                e.getMessage());
        assertEquals(List.of(e.getResultado()), procesador.getRechazos());
    }
}
