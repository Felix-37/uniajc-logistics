package logistics.comando;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import logistics.Main;
import logistics.estado.Entregado;
import logistics.estado.TransicionInvalidaException;
import logistics.modelo.Cliente;
import logistics.modelo.Direccion;
import logistics.modelo.LineaPedido;
import logistics.modelo.Pedido;
import logistics.modelo.Producto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ComandosPedidoTest {

    private static final Direccion CALI = new Direccion("Calle 5 # 10-20", "Cali", "Colombia");
    private static final Direccion PALMIRA = new Direccion("Carrera 28 # 30-15", "Palmira", "Colombia");

    private Pedido pedido;
    private HistorialComandos historial;

    @BeforeEach
    void preparar() {
        Cliente cliente = new Cliente("C1", "Ana", "ana@correo.com", true);
        Producto teclado = new Producto("P1", "Teclado", 120_000, 0.8);
        pedido = new Pedido("PED-1", cliente, List.of(new LineaPedido(teclado, 1)), CALI);
        pedido.aceptar();
        historial = new HistorialComandos();
    }

    private void llevarHastaEnviado() {
        pedido.pagar();
        pedido.iniciarPreparacion();
        pedido.enviar();
    }

    @Test
    void elDescuentoSeAplicaYSeDeshace() {
        double totalSinDescuento = pedido.total();

        historial.ejecutar(new AplicarDescuentoCommand(pedido, 10_000));
        assertEquals(totalSinDescuento - 10_000, pedido.total(), 0.001);

        historial.deshacerUltimo();
        assertEquals(totalSinDescuento, pedido.total(), 0.001);
        assertEquals(0, historial.pendientesPorDeshacer());
    }

    @Test
    void elCambioDeDireccionSeAplicaYSeDeshace() {
        historial.ejecutar(new CambiarDireccionCommand(pedido, PALMIRA));
        assertEquals(PALMIRA, pedido.getDireccion());

        historial.deshacerUltimo();
        assertEquals(CALI, pedido.getDireccion());
    }

    @Test
    void seDeshaceEnOrdenInverso() {
        historial.ejecutar(new AplicarDescuentoCommand(pedido, 5_000));
        historial.ejecutar(new AplicarDescuentoCommand(pedido, 15_000));
        historial.ejecutar(new CambiarDireccionCommand(pedido, PALMIRA));

        historial.deshacerUltimo();
        assertEquals(CALI, pedido.getDireccion());
        assertEquals(15_000, pedido.getDescuento(), 0.001);

        historial.deshacerUltimo();
        assertEquals(5_000, pedido.getDescuento(), 0.001);

        historial.deshacerUltimo();
        assertEquals(0, pedido.getDescuento(), 0.001);
        assertThrows(NoSuchElementException.class, historial::deshacerUltimo);
    }

    @Test
    void despuesDeEnviarNoSeAceptanCambios() {
        llevarHastaEnviado();

        assertThrows(TransicionInvalidaException.class,
                () -> historial.ejecutar(new AplicarDescuentoCommand(pedido, 10_000)));
        assertThrows(TransicionInvalidaException.class,
                () -> historial.ejecutar(new CambiarDireccionCommand(pedido, PALMIRA)));
        assertEquals(0, pedido.getDescuento(), 0.001);
        assertEquals(CALI, pedido.getDireccion());
        assertEquals(0, historial.pendientesPorDeshacer());
    }

    @Test
    void despuesDeEnviarNoSePuedeDeshacerYElComandoSeQueda() {
        historial.ejecutar(new AplicarDescuentoCommand(pedido, 10_000));
        llevarHastaEnviado();

        assertThrows(TransicionInvalidaException.class, historial::deshacerUltimo);
        assertEquals(10_000, pedido.getDescuento(), 0.001);
        assertEquals(1, historial.pendientesPorDeshacer());
    }

    @Test
    void despuesDeEnviarNoSePuedeDeshacerElCambioDeDireccion() {
        historial.ejecutar(new CambiarDireccionCommand(pedido, PALMIRA));
        llevarHastaEnviado();

        assertThrows(TransicionInvalidaException.class, historial::deshacerUltimo);
        assertEquals(PALMIRA, pedido.getDireccion());
        assertEquals(1, historial.pendientesPorDeshacer());
    }

    @Test
    void elCambioDeDireccionNoPuedeCambiarDePais() {
        Direccion lima = new Direccion("Av. Arequipa 100", "Lima", "Perú");

        assertThrows(IllegalArgumentException.class,
                () -> historial.ejecutar(new CambiarDireccionCommand(pedido, lima)));
        assertEquals(CALI, pedido.getDireccion());
        assertEquals(0, historial.pendientesPorDeshacer());
    }

    @Test
    void unDescuentoMayorQueElSubtotalSeRechaza() {
        assertThrows(IllegalArgumentException.class,
                () -> historial.ejecutar(new AplicarDescuentoCommand(pedido, 500_000)));
        assertEquals(0, pedido.getDescuento(), 0.001);
        assertEquals(0, historial.pendientesPorDeshacer());
    }

    @Test
    void elFlujoCompletoDelMainTerminaEntregado() {
        List<String> lineas = new ArrayList<>();

        Pedido resultado = Main.ejecutar(lineas::add);

        assertInstanceOf(Entregado.class, resultado.getEstado());
        assertTrue(lineas.stream().anyMatch(l -> l.contains("No se puede cancelar")));
        assertTrue(lineas.stream().anyMatch(l -> l.contains("Bodega: ALI-PED-100")));
        assertTrue(lineas.stream().anyMatch(l -> l.contains("PED-101 rechazado por ValidadorCobertura")));
        assertTrue(lineas.stream().anyMatch(l -> l.contains("No se puede pagar un pedido en estado Creado")));
    }
}
