package logistics.estado;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.function.Consumer;
import logistics.envio.EnvioExpress;
import logistics.modelo.Cliente;
import logistics.modelo.Direccion;
import logistics.modelo.LineaPedido;
import logistics.modelo.Pedido;
import logistics.modelo.Producto;
import org.junit.jupiter.api.Test;

class CicloDeVidaPedidoTest {

    private static final Direccion PALMIRA = new Direccion("Carrera 28 # 30-15", "Palmira", "Colombia");

    private Pedido pedidoCreado() {
        Cliente cliente = new Cliente("C1", "Ana", "ana@correo.com", true);
        Direccion direccion = new Direccion("Calle 5 # 10-20", "Cali", "Colombia");
        Producto mouse = new Producto("P2", "Mouse", 40_000, 0.2);
        return new Pedido("PED-1", cliente, List.of(new LineaPedido(mouse, 1)), direccion);
    }

    /** Un pedido que ya pasó la validación (lo que hace ProcesadorPedidos). */
    private Pedido nuevoPedido() {
        Pedido pedido = pedidoCreado();
        pedido.aceptar();
        return pedido;
    }

    @Test
    void unPedidoNaceEnCreadoYNoSePuedePagarSinAceptarlo() {
        Pedido pedido = pedidoCreado();
        assertInstanceOf(Creado.class, pedido.getEstado());

        TransicionInvalidaException error =
                assertThrows(TransicionInvalidaException.class, pedido::pagar);

        assertEquals("No se puede pagar un pedido en estado Creado", error.getMessage());
        assertThrows(TransicionInvalidaException.class, pedido::cancelar);
        assertInstanceOf(Creado.class, pedido.getEstado());
    }

    @Test
    void unPedidoSoloSeAceptaUnaVez() {
        Pedido pedido = nuevoPedido();

        assertThrows(TransicionInvalidaException.class, pedido::aceptar);
        assertInstanceOf(Pendiente.class, pedido.getEstado());
    }

    @Test
    void recorreElCicloCompletoHastaEntregado() {
        Pedido pedido = nuevoPedido();
        assertInstanceOf(Pendiente.class, pedido.getEstado());

        pedido.pagar();
        assertInstanceOf(Pagado.class, pedido.getEstado());
        pedido.iniciarPreparacion();
        assertInstanceOf(EnPreparacion.class, pedido.getEstado());
        pedido.enviar();
        assertInstanceOf(Enviado.class, pedido.getEstado());
        pedido.entregar();
        assertInstanceOf(Entregado.class, pedido.getEstado());
    }

    @Test
    void noPasaAEnPreparacionSiNoEstaPagado() {
        Pedido pedido = nuevoPedido();

        TransicionInvalidaException error =
                assertThrows(TransicionInvalidaException.class, pedido::iniciarPreparacion);

        assertEquals("No se puede preparar un pedido en estado Pendiente", error.getMessage());
        assertInstanceOf(Pendiente.class, pedido.getEstado());
    }

    @Test
    void seCancelaDesdePendientePagadoYEnPreparacion() {
        List<Consumer<Pedido>> llevarAlEstado = List.of(
                p -> { },
                Pedido::pagar,
                p -> { p.pagar(); p.iniciarPreparacion(); });

        for (Consumer<Pedido> pasos : llevarAlEstado) {
            Pedido pedido = nuevoPedido();
            pasos.accept(pedido);
            pedido.cancelar();
            assertInstanceOf(Cancelado.class, pedido.getEstado());
        }
    }

    @Test
    void cancelarUnPedidoEnviadoLanzaExcepcionDeDominio() {
        Pedido pedido = nuevoPedido();
        pedido.pagar();
        pedido.iniciarPreparacion();
        pedido.enviar();

        TransicionInvalidaException error =
                assertThrows(TransicionInvalidaException.class, pedido::cancelar);

        assertEquals("No se puede cancelar un pedido en estado Enviado", error.getMessage());
        assertInstanceOf(Enviado.class, pedido.getEstado());
    }

    @Test
    void entregadoEsTerminalYNoAdmiteNingunaAccion() {
        Pedido pedido = nuevoPedido();
        pedido.pagar();
        pedido.iniciarPreparacion();
        pedido.enviar();
        pedido.entregar();

        assertThrows(TransicionInvalidaException.class, pedido::pagar);
        assertThrows(TransicionInvalidaException.class, pedido::iniciarPreparacion);
        assertThrows(TransicionInvalidaException.class, pedido::enviar);
        assertThrows(TransicionInvalidaException.class, pedido::entregar);
        assertThrows(TransicionInvalidaException.class, pedido::cancelar);
        assertThrows(TransicionInvalidaException.class, () -> pedido.setDescuento(1_000));
        assertThrows(TransicionInvalidaException.class, () -> pedido.setDireccion(PALMIRA));
        assertThrows(TransicionInvalidaException.class, () -> pedido.cambiarEnvio(new EnvioExpress()));
        assertInstanceOf(Entregado.class, pedido.getEstado());
    }

    @Test
    void canceladoEsTerminalYNoAdmiteNingunaAccion() {
        Pedido pedido = nuevoPedido();
        pedido.cancelar();

        assertThrows(TransicionInvalidaException.class, pedido::pagar);
        assertThrows(TransicionInvalidaException.class, pedido::iniciarPreparacion);
        assertThrows(TransicionInvalidaException.class, pedido::enviar);
        assertThrows(TransicionInvalidaException.class, pedido::entregar);
        assertThrows(TransicionInvalidaException.class, pedido::cancelar);
        assertThrows(TransicionInvalidaException.class, () -> pedido.setDescuento(1_000));
        assertThrows(TransicionInvalidaException.class, () -> pedido.setDireccion(PALMIRA));
        assertThrows(TransicionInvalidaException.class, () -> pedido.cambiarEnvio(new EnvioExpress()));
        assertInstanceOf(Cancelado.class, pedido.getEstado());
    }

    @Test
    void noSePuedePagarDosVeces() {
        Pedido pedido = nuevoPedido();
        pedido.pagar();

        TransicionInvalidaException error =
                assertThrows(TransicionInvalidaException.class, pedido::pagar);

        assertEquals("No se puede pagar un pedido en estado Pagado", error.getMessage());
        assertInstanceOf(Pagado.class, pedido.getEstado());
    }

    @Test
    void noSeSaltanPasosDelCiclo() {
        Pedido pedido = nuevoPedido();
        assertThrows(TransicionInvalidaException.class, pedido::enviar);
        assertThrows(TransicionInvalidaException.class, pedido::entregar);

        pedido.pagar();
        assertThrows(TransicionInvalidaException.class, pedido::enviar);
        assertThrows(TransicionInvalidaException.class, pedido::entregar);
        assertInstanceOf(Pagado.class, pedido.getEstado());
    }

    @Test
    void unPedidoEnviadoNoVuelveAPreparacion() {
        Pedido pedido = nuevoPedido();
        pedido.pagar();
        pedido.iniciarPreparacion();
        pedido.enviar();

        TransicionInvalidaException error =
                assertThrows(TransicionInvalidaException.class, pedido::iniciarPreparacion);

        assertEquals("No se puede preparar un pedido en estado Enviado", error.getMessage());
        assertInstanceOf(Enviado.class, pedido.getEstado());
    }

    @Test
    void soloSeCambiaElEnvioAntesDelPago() {
        Pedido pedido = nuevoPedido();
        pedido.getEstado().verificarCambioDeEnvio();

        pedido.pagar();

        assertThrows(TransicionInvalidaException.class,
                () -> pedido.getEstado().verificarCambioDeEnvio());
    }
}
