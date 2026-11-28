package logistics.modelo;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import logistics.envio.EnvioEstandar;
import logistics.envio.EstrategiaEnvio;
import logistics.envio.Paquete;
import logistics.estado.EstadoPedido;
import logistics.estado.Creado;
import logistics.eventos.EventoPedido;
import logistics.eventos.ObservadorPedido;
import logistics.eventos.PublicadorEventos;

/**
 * Pedido de la plataforma. Es el contexto del patrón State: delega cada
 * transición en su estado actual y se queda con el estado que este devuelve.
 * También es el contexto del patrón Strategy: guarda la modalidad de envío
 * elegida y le delega el cálculo de la tarifa.
 * Y es el sujeto observado (Observer): después de cada transición exitosa
 * publica un EventoPedido para los suscriptores.
 */
public class Pedido {

    private final String id;
    private final Cliente cliente;
    private final List<LineaPedido> lineas;
    private Direccion direccion;
    private double descuento;
    private EstadoPedido estado = new Creado();
    private EstrategiaEnvio envio = new EnvioEstandar();
    private final PublicadorEventos eventos = new PublicadorEventos();

    public Pedido(String id, Cliente cliente, List<LineaPedido> lineas, Direccion direccion) {
        if (lineas == null || lineas.isEmpty()) {
            throw new IllegalArgumentException("El pedido debe tener al menos un producto");
        }
        this.id = id;
        this.cliente = cliente;
        this.lineas = new ArrayList<>(lineas);
        this.direccion = direccion;
    }

    /**
     * Pasa el pedido de Creado a Pendiente. Lo llama ProcesadorPedidos solo
     * cuando la cadena de validación lo aprueba.
     */
    public void aceptar() {
        transicionar(estado.aceptar());
    }

    public void pagar() {
        transicionar(estado.pagar());
    }

    public void iniciarPreparacion() {
        transicionar(estado.iniciarPreparacion());
    }

    public void enviar() {
        transicionar(estado.enviar());
    }

    public void entregar() {
        transicionar(estado.entregar());
    }

    public void cancelar() {
        transicionar(estado.cancelar());
    }

    /**
     * Solo llega aquí si el estado aceptó la acción; si no, ya lanzó
     * TransicionInvalidaException y no se publica ningún evento.
     */
    private void transicionar(EstadoPedido nuevo) {
        EstadoPedido anterior = estado;
        estado = nuevo;
        eventos.publicar(new EventoPedido(id, cliente.correo(), anterior, nuevo, Instant.now()));
    }

    /** Suscribe un observador a todas las transiciones. */
    public void suscribir(ObservadorPedido observador) {
        eventos.suscribir(observador);
    }

    /** Suscribe un observador solo a las transiciones que llegan a ese estado. */
    public void suscribirA(Class<? extends EstadoPedido> estadoDestino, ObservadorPedido observador) {
        eventos.suscribirA(estadoDestino, observador);
    }

    public EstadoPedido getEstado() {
        return estado;
    }

    public double subtotal() {
        return lineas.stream().mapToDouble(LineaPedido::subtotal).sum();
    }

    public double pesoTotalKg() {
        return lineas.stream().mapToDouble(LineaPedido::pesoKg).sum();
    }

    /**
     * Cambia la modalidad de envío. El estado actual decide si se permite
     * (solo antes del pago); si no, lanza TransicionInvalidaException y el
     * pedido conserva la modalidad que tenía.
     */
    public void cambiarEnvio(EstrategiaEnvio nuevo) {
        Objects.requireNonNull(nuevo, "La modalidad de envío es obligatoria");
        estado.verificarCambioDeEnvio();
        envio = nuevo;
    }

    public EstrategiaEnvio getEnvio() {
        return envio;
    }

    public double costoEnvio() {
        return envio.calcularCosto(new Paquete(pesoTotalKg(), subtotal(), direccion.pais()));
    }

    /** Subtotal menos el descuento más el envío; se recalcula con cada cambio. */
    public double total() {
        return subtotal() - descuento + costoEnvio();
    }

    public String getId() {
        return id;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public List<LineaPedido> getLineas() {
        return Collections.unmodifiableList(lineas);
    }

    public Direccion getDireccion() {
        return direccion;
    }

    /**
     * Cambia la dirección de entrega. El estado decide si se permite
     * (hasta antes de enviar); si no, lanza TransicionInvalidaException.
     * El país no puede cambiar, porque la cobertura y la tarifa internacional
     * se calcularon para ese país cuando se validó el pedido.
     */
    public void setDireccion(Direccion direccion) {
        Objects.requireNonNull(direccion, "La dirección es obligatoria");
        if (!direccion.pais().trim().equalsIgnoreCase(this.direccion.pais().trim())) {
            throw new IllegalArgumentException("La nueva dirección debe quedar en " + this.direccion.pais());
        }
        estado.verificarModificable();
        this.direccion = direccion;
    }

    public double getDescuento() {
        return descuento;
    }

    /**
     * Cambia el descuento en pesos. El estado decide si se permite (hasta
     * antes de enviar) y el descuento no puede superar el subtotal.
     */
    public void setDescuento(double descuento) {
        if (descuento < 0 || descuento > subtotal()) {
            throw new IllegalArgumentException("El descuento debe estar entre 0 y el subtotal");
        }
        estado.verificarModificable();
        this.descuento = descuento;
    }
}
