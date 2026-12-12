package veterinaria.util;

import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TableModelEvent;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;

/**
 * Paginación y búsqueda reutilizables para JTable. Mantiene el modelo completo
 * y limita únicamente las filas visibles; no modifica los registros persistidos.
 */
public final class PaginacionTablas {
    private final JTable tabla;
    private final JTextField busqueda;
    private final int[] columnas;
    private final int[] columnasResaltado;
    private final int tamano;
    private boolean adaptable;
    private boolean busquedaPorPrefijo;
    private boolean preservarRenderizadores;
    private boolean recalculoPendiente;
    private boolean ordenarAntesDePaginar;
    private String ultimaGeometria;
    private final javax.swing.Timer demoraGeometria = new javax.swing.Timer(90, e -> {
        String actual = geometriaVisible();
        if (!actual.equals(ultimaGeometria)) actualizar();
    });

    /** Optativo: ordenar todos los resultados antes de dividirlos en páginas. */
    public void activarOrdenGlobal() {
        if (ordenarAntesDePaginar) return;
        ordenarAntesDePaginar = true;
        demoraGeometria.setRepeats(false);
        tabla.getRowSorter().addRowSorterListener(e -> {
            if (e.getType() == javax.swing.event.RowSorterEvent.Type.SORT_ORDER_CHANGED) {
                pagina = 0;
                SwingUtilities.invokeLater(() -> {
                    limpiarSeleccion();
                    actualizar();
                });
            }
        });
        actualizar();
    }

    private String geometriaVisible() {
        javax.swing.JViewport v = (javax.swing.JViewport)
                SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class, tabla);
        StringBuilder firma = new StringBuilder();
        if (v != null) firma.append(v.getWidth()).append(':').append(v.getHeight());
        firma.append(':').append(tabla.getRowHeight());
        for (int i = 0; i < tabla.getColumnCount(); i++)
            firma.append(':').append(tabla.getColumnModel().getColumn(i).getWidth());
        return firma.toString();
    }
    private final JPanel controles = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 2));
    private final JLabel estado = new JLabel();
    private final JButton primera = new JButton("«");
    private final JButton anterior = new JButton("‹");
    private final JButton siguiente = new JButton("›");
    private final JButton ultima = new JButton("»");
    private final JButton limpiar = new JButton("×");
    private int pagina;
    private boolean actualizando;
    private boolean limpiandoBusqueda;
    private java.util.function.IntPredicate filtroAdicional = fila -> true;

    public PaginacionTablas(JTable tabla, JTextField busqueda, int tamano, int... columnasModelo) {
        this(tabla, busqueda, tamano, columnasModelo, columnasModelo);
    }

    public PaginacionTablas(JTable tabla, JTextField busqueda, int tamano,
            int[] columnasModelo, int[] columnasResaltado) {
        if (tabla == null || busqueda == null || tamano < 1) {
            throw new IllegalArgumentException("Tabla, búsqueda y tamaño válidos son obligatorios");
        }
        this.tabla = tabla;
        this.busqueda = busqueda;
        this.tamano = tamano;
        this.columnas = Arrays.copyOf(columnasModelo, columnasModelo.length);
        this.columnasResaltado = Arrays.copyOf(columnasResaltado, columnasResaltado.length);
        primera.setToolTipText("Primera página");
        anterior.setToolTipText("Página anterior");
        siguiente.setToolTipText("Página siguiente");
        ultima.setToolTipText("Última página");
        limpiar.setToolTipText("Limpiar búsqueda");
        limpiar.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        for (JButton boton : new JButton[]{primera, anterior, siguiente, ultima, limpiar}) {
            boton.setFocusable(false);
        }
        controles.add(primera);
        controles.add(anterior);
        controles.add(estado);
        controles.add(siguiente);
        controles.add(ultima);
        primera.addActionListener(e -> irA(0));
        anterior.addActionListener(e -> irA(pagina - 1));
        siguiente.addActionListener(e -> irA(pagina + 1));
        ultima.addActionListener(e -> irA(Integer.MAX_VALUE));
        limpiar.addActionListener(e -> limpiarBusqueda());
        limpiar.setVisible(false);
        busqueda.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { buscar(); }
            public void removeUpdate(DocumentEvent e) { buscar(); }
            public void changedUpdate(DocumentEvent e) { buscar(); }
        });
        tabla.getModel().addTableModelListener(e -> {
            if (e.getType() == TableModelEvent.INSERT || e.getType() == TableModelEvent.DELETE) {
                SwingUtilities.invokeLater(() -> actualizar());
            }
        });
        actualizar();
    }

    /**
     * Activa paginación por altura visible. Es optativa para no modificar
     * el comportamiento de las pantallas que siguen usando tamaño fijo.
     */
    private java.util.function.IntUnaryOperator alturaFilaModelo;
    private int paginasMultilinea = 1;

    public void activarFilasMultilinea(java.util.function.IntUnaryOperator alturaFilaModelo) {
        this.alturaFilaModelo = alturaFilaModelo;
        activarTamanoAdaptable();
        tabla.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                programarRecalculo();
            }
        });
        tabla.getColumnModel().addColumnModelListener(new javax.swing.event.TableColumnModelListener() {
            @Override public void columnMarginChanged(javax.swing.event.ChangeEvent e) { programarRecalculo(); }
            @Override public void columnAdded(javax.swing.event.TableColumnModelEvent e) { programarRecalculo(); }
            @Override public void columnRemoved(javax.swing.event.TableColumnModelEvent e) { programarRecalculo(); }
            @Override public void columnMoved(javax.swing.event.TableColumnModelEvent e) { programarRecalculo(); }
            @Override public void columnSelectionChanged(javax.swing.event.ListSelectionEvent e) { }
        });
        programarRecalculo();
    }

    public void activarTamanoAdaptable() {
        if (adaptable) return;
        adaptable = true;
        javax.swing.JViewport viewport = (javax.swing.JViewport)
                SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class, tabla);
        if (viewport == null) {
            throw new IllegalStateException("La tabla debe estar dentro de un JScrollPane");
        }
        viewport.addChangeListener(new javax.swing.event.ChangeListener() {
            private java.awt.Dimension ultimoTamano;

            @Override
            public void stateChanged(javax.swing.event.ChangeEvent e) {
                java.awt.Dimension tamanoActual = viewport.getSize();
                if (!tamanoActual.equals(ultimoTamano)) {
                    ultimoTamano = tamanoActual;
                    programarRecalculo();
                }
            }
        });
        tabla.addPropertyChangeListener("rowHeight", e -> programarRecalculo());
        programarRecalculo();
    }

    private void programarRecalculo() {
        if (ordenarAntesDePaginar) {
            // El menú lateral anima el ancho; no recalcular por cada fotograma.
            demoraGeometria.restart();
            return;
        }
        if (recalculoPendiente) return;
        recalculoPendiente = true;
        SwingUtilities.invokeLater(() -> {
            recalculoPendiente = false;
            actualizar();
        });
    }

    private int filasPorPagina() {
        if (!adaptable) return tamano;
        javax.swing.JViewport viewport = (javax.swing.JViewport)
                SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class, tabla);
        if (viewport == null || viewport.getHeight() <= 0) return tamano;
        // La capacidad se basa en la altura normal de la tabla, no en la
        // fila multilínea más alta de todo el modelo. No descontar páginas
        // artificialmente por un caso excepcional.
        int alturaFila = Math.max(1, tabla.getRowHeight() + tabla.getRowMargin());
        // El tamaño configurado es un máximo, nunca un mínimo obligatorio.
        // Reservar margen para evitar que la última fila quede parcialmente visible.
        int altoDisponible = Math.max(1, viewport.getHeight() - 4);
        return Math.max(1, Math.min(tamano, altoDisponible / alturaFila));
    }

    /** Evita que la búsqueda reemplace renderizadores especiales de una tabla. */
    public void preservarRenderizadoresPersonalizados() {
        preservarRenderizadores = true;
    }

    /** Limita la búsqueda a valores que comienzan con el texto ingresado. */
    public void activarBusquedaPorPrefijo() {
        busquedaPorPrefijo = true;
        // El resaltado debe respetar el mismo criterio que el filtrado.
        tabla.putClientProperty("vetpro.busqueda.soloPrefijo", Boolean.TRUE);
        pagina = 0;
        actualizar();
    }

    /**
     * Unica accion de la X: restablece el filtro, la pagina y ambos estados
     * de seleccion. No depende de un mouse listener ni del foco del buscador.
     */
    public void limpiarBusqueda() {
        if (limpiandoBusqueda) return;
        limpiandoBusqueda = true;
        try {
            // Un cambio programatico del documento NO debe programar otra
            // busqueda que compita con esta operacion.
            if (tabla.isEditing() && tabla.getCellEditor() != null) {
                tabla.getCellEditor().cancelCellEditing();
            }
            busqueda.setText("");
            pagina = 0;
            GestorSeleccionTabla.limpiar(tabla);
            actualizar();
            // setRowFilter puede modificar la seleccion de JTable.
            // La limpieza visual es siempre el ultimo paso.
            tabla.clearSelection();
            tabla.repaint();
            SwingUtilities.invokeLater(() -> {
                int col = GestorTablas.columnaSeleccion(tabla);
                int marcados = 0;
                if (col >= 0) {
                    for (int i = 0; i < tabla.getModel().getRowCount(); i++) {
                        if (Boolean.TRUE.equals(tabla.getModel().getValueAt(i, col))) {
                            marcados++;
                        }
                    }
                }
                System.out.println("[VetPRO DIAGNOSTICO X] texto='"
                        + busqueda.getText() + "' checkboxMarcados=" + marcados
                        + " filaSeleccionadaJTable=" + tabla.getSelectedRow()
                        + " modelo=" + tabla.getModel().getClass().getSimpleName());
            });
        } finally {
            limpiandoBusqueda = false;
        }
    }

    /** Aplica el filtro adicional sobre índices del modelo sin perder la paginación. */
    public void establecerFiltroAdicional(java.util.function.IntPredicate filtro) {
        filtroAdicional = filtro == null ? fila -> true : filtro;
        pagina = 0;
        limpiarSeleccion();
        actualizar();
    }

    public JPanel getControles() { return controles; }
    public JButton getBotonLimpiar() { return limpiar; }
    public void actualizar() {
        if (actualizando) return;
        actualizando = true;
        try {
            TableModel modelo = tabla.getModel();
            TableRowSorter<TableModel> sorter;
            if (tabla.getRowSorter() instanceof TableRowSorter) {
                @SuppressWarnings("unchecked")
                TableRowSorter<TableModel> existente = (TableRowSorter<TableModel>) tabla.getRowSorter();
                sorter = existente;
            } else {
                sorter = new TableRowSorter<>(modelo);
                tabla.setRowSorter(sorter);
            }
            String consulta = busqueda.getText().trim().toLowerCase(Locale.ROOT);
            List<Integer> coincidencias = new ArrayList<>();
            for (int fila = 0; fila < modelo.getRowCount(); fila++) {
                if (filtroAdicional.test(fila) && (consulta.isEmpty() || coincide(modelo, fila, consulta))) coincidencias.add(fila);
            }
            if (ordenarAntesDePaginar && !sorter.getSortKeys().isEmpty()) {
                // Ordenador auxiliar sin filtro: el sorter visible solo contiene la página actual.
                TableRowSorter<TableModel> completo = new TableRowSorter<>(modelo);
                completo.setStringConverter(sorter.getStringConverter());
                completo.setSortKeys(sorter.getSortKeys());
                coincidencias.sort(java.util.Comparator.comparingInt(completo::convertRowIndexToView));
            }
            int total = coincidencias.size();
            int capacidad = filasPorPagina();
            int paginas = Math.max(1, (total + capacidad - 1) / capacidad);
            int paginaSolicitada = pagina;
            pagina = Math.max(0, Math.min(pagina, paginas - 1));
            int inicio = pagina * capacidad;
            int fin = Math.min(inicio + capacidad, total);
            java.util.Map<Integer, Integer> alturas = new java.util.HashMap<>();
            if (alturaFilaModelo != null) {
                javax.swing.JViewport vista = (javax.swing.JViewport)
                        SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class, tabla);
                int disponible = vista == null ? 0 : Math.max(0, vista.getHeight() - 6);
                if (disponible > 0) {
                    List<Integer> cortes = new ArrayList<>();
                    cortes.add(0);
                    int ocupado = 0;
                    int filas = 0;
                    for (int indice = 0; indice < total; indice++) {
                        int fila = coincidencias.get(indice);
                        int alto = Math.max(tabla.getRowHeight(), alturaFilaModelo.applyAsInt(fila));
                        alturas.put(fila, alto);
                        if (filas > 0 && (ocupado + alto > disponible || filas == tamano)) {
                            cortes.add(indice);
                            ocupado = 0;
                            filas = 0;
                        }
                        ocupado += alto;
                        filas++;
                    }
                    paginas = cortes.size();
                    pagina = Math.max(0, Math.min(paginaSolicitada, paginas - 1));
                    inicio = cortes.get(pagina);
                    fin = pagina + 1 < paginas ? cortes.get(pagina + 1) : total;
                }
            }
            java.util.Set<Integer> visibles = new java.util.HashSet<>(coincidencias.subList(inicio, fin));
            // Al ocultar una fila seleccionada, limpiar ambos estados.
            int columnaSeleccion = -1;
            for (int c = 0; c < modelo.getColumnCount(); c++) {
                if ("Seleccionar".equalsIgnoreCase(modelo.getColumnName(c))) {
                    columnaSeleccion = c;
                    break;
                }
            }
            if (columnaSeleccion >= 0) {
                for (int fila = 0; fila < modelo.getRowCount(); fila++) {
                    if (!visibles.contains(fila)
                            && Boolean.TRUE.equals(modelo.getValueAt(fila, columnaSeleccion))) {
                        GestorSeleccionTabla.limpiar(tabla);
                        break;
                    }
                }
            }
            sorter.setRowFilter(new RowFilter<TableModel, Integer>() {
                @Override public boolean include(Entry<? extends TableModel, ? extends Integer> e) {
                    return visibles.contains(e.getIdentifier());
                }
            });
            if (alturaFilaModelo != null) {
                for (int fila = 0; fila < tabla.getRowCount(); fila++) {
                    int alto = alturas.getOrDefault(tabla.convertRowIndexToModel(fila), tabla.getRowHeight());
                    if (tabla.getRowHeight(fila) != alto) tabla.setRowHeight(fila, alto);
                }
            }
            if (ordenarAntesDePaginar) ultimaGeometria = geometriaVisible();
            paginasMultilinea = paginas;
            estado.setText("Página " + (pagina + 1) + " de " + paginas);
            primera.setEnabled(pagina > 0);
            anterior.setEnabled(pagina > 0);
            siguiente.setEnabled(pagina < paginas - 1);
            ultima.setEnabled(pagina < paginas - 1);
            limpiar.setVisible(!consulta.isEmpty());
            // Comportamiento original para el resto de las pantallas.
            // Solo las que optan expresamente preservan sus renderizadores.
            if (!preservarRenderizadores) {
                ManejoTablas.resaltarBusqueda(tabla, busqueda.getText(), indicesResaltado());
            }
        } finally {
            actualizando = false;
        }
    }

    private List<Integer> indicesResaltado() {
        List<Integer> lista = new ArrayList<>();
        for (int col : columnasResaltado) lista.add(col);
        return lista;
    }

    private boolean coincide(TableModel modelo, int fila, String consulta) {
        for (int columna : columnas) {
            if (columna >= 0 && columna < modelo.getColumnCount()) {
                Object valor = modelo.getValueAt(fila, columna);
                if (ManejoTablas.coincideBusqueda(valor, consulta, busquedaPorPrefijo)) return true;
            }
        }
        return false;
    }

    private void buscar() {
        if (limpiandoBusqueda) return;
        pagina = 0;
        // El documento notifica antes de finalizar su propia modificacion.
        SwingUtilities.invokeLater(() -> {
            if (limpiandoBusqueda) return;
            limpiarSeleccion();
            actualizar();
            tabla.clearSelection();
        });
    }

    public void limpiarSeleccion() {
        GestorSeleccionTabla.limpiar(tabla);
    }

    private void irA(int destino) {
        if (alturaFilaModelo != null) {
            int nuevaPagina = Math.max(0, Math.min(destino, paginasMultilinea - 1));
            if (nuevaPagina != pagina) {
                limpiarSeleccion();
                pagina = nuevaPagina;
                actualizar();
            }
            return;
        }
        int capacidad = filasPorPagina();
        int total = 0;
        TableModel modelo = tabla.getModel();
        String consulta = busqueda.getText().trim().toLowerCase(Locale.ROOT);
        for (int fila = 0; fila < modelo.getRowCount(); fila++) {
            if (filtroAdicional.test(fila) && (consulta.isEmpty() || coincide(modelo, fila, consulta))) total++;
        }
        int ultimaPagina = Math.max(0, (total - 1) / capacidad);
        int nuevaPagina = Math.max(0, Math.min(destino, ultimaPagina));
        if (nuevaPagina == pagina) return;

        limpiarSeleccion();
        pagina = nuevaPagina;
        actualizar();
    }
}
