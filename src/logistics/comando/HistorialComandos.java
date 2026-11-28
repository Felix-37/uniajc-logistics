package logistics.comando;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * Invocador del patrón Command. Ejecuta los comandos del operador, guarda
 * una pila para deshacerlos en orden inverso y un registro de auditoría con
 * todo lo que se hizo.
 */
public class HistorialComandos {

    private final Deque<ComandoPedido> pila = new ArrayDeque<>();
    private final List<String> auditoria = new ArrayList<>();

    public void ejecutar(ComandoPedido comando) {
        comando.ejecutar();
        pila.push(comando);
        auditoria.add("Ejecutado: " + comando.descripcion());
    }

    /**
     * Deshace el último comando. Si el pedido ya se envió, el comando lanza
     * TransicionInvalidaException y se queda en la pila.
     */
    public void deshacerUltimo() {
        ComandoPedido ultimo = Optional.ofNullable(pila.peek())
                .orElseThrow(() -> new NoSuchElementException("No hay comandos para deshacer"));
        ultimo.deshacer();
        pila.pop();
        auditoria.add("Deshecho: " + ultimo.descripcion());
    }

    public int pendientesPorDeshacer() {
        return pila.size();
    }

    public List<String> getAuditoria() {
        return Collections.unmodifiableList(auditoria);
    }
}
