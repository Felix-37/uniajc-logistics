package logistics.validacion;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import logistics.modelo.LineaPedido;
import logistics.modelo.Pedido;

/** Rechaza el pedido si algún producto no tiene unidades suficientes. */
public class ValidadorStock extends Validador {

    private final Inventario inventario;

    public ValidadorStock(Inventario inventario) {
        this.inventario = inventario;
    }

    /** Suma las unidades por SKU, por si el mismo producto viene en varias líneas. */
    @Override
    protected ResultadoValidacion revisar(Pedido pedido) {
        Map<String, Integer> pedidas = pedido.getLineas().stream()
                .collect(Collectors.groupingBy(linea -> linea.producto().sku(),
                        LinkedHashMap::new, Collectors.summingInt(LineaPedido::cantidad)));
        return pedidas.entrySet().stream()
                .filter(e -> inventario.disponible(e.getKey()) < e.getValue())
                .findFirst()
                .map(this::sinStock)
                .orElse(ResultadoValidacion.aprobado(nombre()));
    }

    private ResultadoValidacion sinStock(Map.Entry<String, Integer> pedida) {
        String sku = pedida.getKey();
        return ResultadoValidacion.rechazado(nombre(), "Sin stock suficiente de " + sku
                + ": pide " + pedida.getValue() + ", hay " + inventario.disponible(sku));
    }
}
