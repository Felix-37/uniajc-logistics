package logistics;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import logistics.comando.AplicarDescuentoCommand;
import logistics.comando.CambiarDireccionCommand;
import logistics.comando.HistorialComandos;
import logistics.envio.EnvioExpress;
import logistics.estado.Pagado;
import logistics.estado.TransicionInvalidaException;
import logistics.eventos.AuditoriaLogger;
import logistics.eventos.BodegaListener;
import logistics.eventos.ClienteNotificador;
import logistics.modelo.Cliente;
import logistics.modelo.Direccion;
import logistics.modelo.LineaPedido;
import logistics.modelo.Pedido;
import logistics.modelo.Producto;
import logistics.validacion.CadenaValidacion;
import logistics.validacion.Inventario;
import logistics.validacion.PedidoRechazadoException;
import logistics.validacion.ProcesadorPedidos;
import logistics.validacion.ValidadorCobertura;
import logistics.validacion.ValidadorFraude;
import logistics.validacion.ValidadorStock;

/**
 * Recorre un pedido de principio a fin usando los cinco patrones:
 * validación (Chain of Responsibility), envío (Strategy), suscriptores
 * (Observer), descuento y cambio de dirección con deshacer (Command) y el
 * ciclo de vida completo (State).
 */
public class Main {

    public static void main(String[] args) {
        ejecutar(System.out::println);
    }

    /** Corre el flujo y manda cada línea a la salida que le pasen. */
    public static Pedido ejecutar(Consumer<String> salida) {
        Cliente cliente = new Cliente("C1", "Ana Gómez", "ana@correo.com", true);
        Producto teclado = new Producto("P1", "Teclado", 120_000, 0.8);
        Producto mouse = new Producto("P2", "Mouse", 40_000, 0.2);
        Pedido pedido = new Pedido("PED-100", cliente,
                List.of(new LineaPedido(teclado, 1), new LineaPedido(mouse, 2)),
                new Direccion("Calle 5 # 10-20", "Cali", "Colombia"));

        salida.accept("1. Validación (Chain of Responsibility)");
        Inventario inventario = new Inventario().agregar("P1", 10).agregar("P2", 10);
        ProcesadorPedidos procesador = new ProcesadorPedidos(new CadenaValidacion(List.of(
                new ValidadorStock(inventario),
                new ValidadorFraude(2_000_000),
                new ValidadorCobertura(Set.of("Colombia", "Ecuador")))));
        Pedido haciaLima = new Pedido("PED-101", cliente, List.of(new LineaPedido(mouse, 1)),
                new Direccion("Av. Arequipa 100", "Lima", "Perú"));
        try {
            procesador.recibir(haciaLima);
        } catch (PedidoRechazadoException e) {
            salida.accept("   " + e.getMessage());
        }
        try {
            haciaLima.pagar();
        } catch (TransicionInvalidaException e) {
            salida.accept("   Rechazado: " + e.getMessage());
        }
        procesador.recibir(pedido);
        salida.accept("   Pedido " + pedido.getId() + " aceptado: pasó stock, fraude y cobertura. Estado: "
                + pedido.getEstado().nombre());

        salida.accept("2. Suscriptores (Observer)");
        ClienteNotificador notificador = new ClienteNotificador();
        AuditoriaLogger auditoria = new AuditoriaLogger();
        BodegaListener bodega = new BodegaListener();
        pedido.suscribir(notificador);
        pedido.suscribir(auditoria);
        pedido.suscribirA(Pagado.class, bodega);
        salida.accept("   Cliente, auditoría y bodega suscritos");

        salida.accept("3. Envío (Strategy)");
        salida.accept("   " + pedido.getEnvio().nombre() + ": " + pedido.costoEnvio());
        pedido.cambiarEnvio(new EnvioExpress());
        salida.accept("   " + pedido.getEnvio().nombre() + ": " + pedido.costoEnvio()
                + ", despacho prioritario: " + pedido.getEnvio().despachoPrioritario());

        salida.accept("4. Operaciones con deshacer (Command)");
        HistorialComandos historial = new HistorialComandos();
        historial.ejecutar(new AplicarDescuentoCommand(pedido, 20_000));
        salida.accept("   Total con descuento: " + pedido.total());
        historial.deshacerUltimo();
        salida.accept("   Total tras deshacer: " + pedido.total());
        historial.ejecutar(new CambiarDireccionCommand(pedido,
                new Direccion("Carrera 100 # 16-20", "Cali", "Colombia")));
        salida.accept("   Nueva dirección: " + pedido.getDireccion().detalle());

        salida.accept("5. Ciclo de vida (State)");
        pedido.pagar();
        pedido.iniciarPreparacion();
        pedido.enviar();
        salida.accept("   Estado: " + pedido.getEstado().nombre());
        try {
            pedido.cancelar();
        } catch (TransicionInvalidaException e) {
            salida.accept("   Rechazado: " + e.getMessage());
        }
        try {
            historial.deshacerUltimo();
        } catch (TransicionInvalidaException e) {
            salida.accept("   Rechazado: " + e.getMessage());
        }
        pedido.entregar();
        salida.accept("   Estado final: " + pedido.getEstado().nombre());

        salida.accept("6. Lo que registraron los observadores");
        notificador.getEnviados().forEach(m -> salida.accept("   " + m));
        bodega.getOrdenesAlistamiento().forEach(o -> salida.accept("   Bodega: " + o));
        salida.accept("   Auditoría: " + auditoria.getHistorial().size() + " transiciones");
        historial.getAuditoria().forEach(a -> salida.accept("   " + a));
        return pedido;
    }
}
