import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Document;
import javax.swing.text.Highlighter;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetAdapter;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class InterfazLexico extends JPanel {

    private static final String TODOS = "(todos los tipos)";
    private static final Pattern PATRON_ERROR =
            Pattern.compile("Error lexico en linea (\\d+), columna (\\d+): (.*)");

    // ---- componentes principales
    private JTextArea editor;
    private JTextArea numeros;
    private JScrollPane scrollEditor;
    private JTextArea salida;
    private JTabbedPane pestanas;

    private DefaultTableModel mTokens, mResumen, mSimbolos, mErrores;
    private JTable tTokens, tResumen, tSimbolos, tErrores;
    private TableRowSorter<DefaultTableModel> sorterTokens;

    private JComboBox<String> cbTipo;
    private JTextField txtFiltro;
    private JLabel lblMostrando, lblArchivo, lblEstado, lblContadores, lblMensajeErrores;
    private JCheckBox chkColorear;

    // ---- estado
    private File archivoActual;
    private File carpetaInicial = new File(System.getProperty("user.dir"));
    private ArrayList<Token> ultimosTokens = new ArrayList<>();
    private ArrayList<Token> ultimosSimbolos = new ArrayList<>();
    private boolean resultadosVigentes = false;
    private int tamFuente = 14;
    private int ultimaCantidadLineas = -1;

    private final List<Object> tagsColor = new ArrayList<>();
    private Object tagSeleccion = null;
    private final Map<String, Highlighter.HighlightPainter> painters = new HashMap<>();
    private final Highlighter.HighlightPainter painterSeleccion =
            new DefaultHighlighter.DefaultHighlightPainter(new Color(255, 205, 0, 170));

    private JMenuBar barraMenu;

    public InterfazLexico() {
        super(new BorderLayout());
        barraMenu = construirMenu();
        construirInterfaz();
        configurarAtajos();
        aplicarFuente();
        actualizarNumeros();
        limpiarResultados();
    }

    /** Menu de la ventana (lo coloca main en el JFrame). */
    public JMenuBar getBarraMenu() {
        return barraMenu;
    }

    // =====================================================================
    //  CONSTRUCCION DE LA INTERFAZ
    // =====================================================================

    private JMenuBar construirMenu() {
        int mask = System.getProperty("os.name").toLowerCase().contains("mac")
                ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
        JMenuBar barra = new JMenuBar();

        JMenu mArchivo = new JMenu("Archivo");
        JMenuItem iAbrir = new JMenuItem("Abrir archivo…");
        iAbrir.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, mask));
        iAbrir.addActionListener(e -> abrirDialogo());
        JMenuItem iGuardar = new JMenuItem("Guardar salida como .txt…");
        iGuardar.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, mask));
        iGuardar.addActionListener(e -> guardarSalida());
        JMenuItem iSalir = new JMenuItem("Salir");
        iSalir.addActionListener(e -> {
            Window w = SwingUtilities.getWindowAncestor(this);
            if (w != null) {
                w.dispose();
            }
        });
        mArchivo.add(iAbrir);
        mArchivo.add(iGuardar);
        mArchivo.addSeparator();
        mArchivo.add(iSalir);

        JMenu mAnalisis = new JMenu("Análisis");
        JMenuItem iAnalizar = new JMenuItem("Analizar");
        iAnalizar.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0));
        iAnalizar.addActionListener(e -> analizar());
        JMenuItem iLimpiar = new JMenuItem("Limpiar todo");
        iLimpiar.addActionListener(e -> limpiarTodo());
        mAnalisis.add(iAnalizar);
        mAnalisis.add(iLimpiar);

        JMenu mEjemplos = new JMenu("Ejemplos");
        agregarEjemplos(mEjemplos);

        JMenu mAyuda = new JMenu("Ayuda");
        JMenuItem iAcerca = new JMenuItem("Cómo se usa");
        iAcerca.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "1. Escribí o pegá código Java a la izquierda, o abrí / arrastrá un archivo.\n"
                        + "2. Presioná «Analizar» (F5).\n"
                        + "3. Hacé clic en un token, un identificador o un error para ver\n"
                        + "    dónde está en el código (se resalta en amarillo).\n"
                        + "4. La pestaña «Salida de consola» tiene el mismo formato que tu Main.",
                "Cómo se usa", JOptionPane.INFORMATION_MESSAGE));
        mAyuda.add(iAcerca);

        barra.add(mArchivo);
        barra.add(mAnalisis);
        barra.add(mEjemplos);
        barra.add(mAyuda);
        return barra;
    }

    private void agregarEjemplos(JMenu menu) {
        String[] rutas = {"Ahorcadito.java", "pruebas/prueba_completa.txt", "pruebas/prueba_errores.txt"};
        for (String r : rutas) {
            JMenuItem it = new JMenuItem(r);
            it.addActionListener(e -> {
                File f = new File(r);
                if (!f.exists()) {
                    f = new File(carpetaInicial, r);
                }
                if (f.exists()) {
                    cargarArchivo(f);
                } else {
                    JOptionPane.showMessageDialog(this,
                            "No se encontró «" + r + "» en la carpeta actual:\n" + carpetaInicial.getAbsolutePath(),
                            "Archivo no encontrado", JOptionPane.WARNING_MESSAGE);
                }
            });
            menu.add(it);
        }
    }

    private void construirInterfaz() {
        add(construirBarraHerramientas(), BorderLayout.NORTH);

        JSplitPane division = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, construirPanelEditor(), construirPanelResultados());
        division.setResizeWeight(0.42);
        division.setDividerLocation(560);
        division.setBorder(new EmptyBorder(0, 8, 0, 8));
        add(division, BorderLayout.CENTER);
        add(construirBarraEstado(), BorderLayout.SOUTH);
    }

    private JToolBar construirBarraHerramientas() {
        JToolBar tb = new JToolBar();
        tb.setFloatable(false);
        tb.setBorder(new EmptyBorder(6, 8, 6, 8));

        JButton bAbrir = new JButton("Abrir archivo…");
        bAbrir.addActionListener(e -> abrirDialogo());

        JButton bAnalizar = new JButton("▶  Analizar  (F5)");
        bAnalizar.setFont(bAnalizar.getFont().deriveFont(Font.BOLD));
        bAnalizar.addActionListener(e -> analizar());

        JButton bLimpiar = new JButton("Limpiar");
        bLimpiar.addActionListener(e -> limpiarTodo());

        JButton bGuardar = new JButton("Guardar salida…");
        bGuardar.addActionListener(e -> guardarSalida());

        final JPopupMenu popup = new JPopupMenu();
        agregarEjemplosPopup(popup);
        final JButton bEjemplos = new JButton("Ejemplos ▾");
        bEjemplos.addActionListener(e -> popup.show(bEjemplos, 0, bEjemplos.getHeight()));

        chkColorear = new JCheckBox("Colorear código por tipo", true);
        chkColorear.addActionListener(e -> {
            if (chkColorear.isSelected()) {
                if (resultadosVigentes) {
                    aplicarColores();
                }
            } else {
                quitarColores();
            }
        });

        JButton bMenos = new JButton("A−");
        bMenos.setToolTipText("Achicar letra");
        bMenos.addActionListener(e -> cambiarFuente(-1));
        JButton bMas = new JButton("A+");
        bMas.setToolTipText("Agrandar letra");
        bMas.addActionListener(e -> cambiarFuente(+1));

        tb.add(bAbrir);
        tb.add(Box.createHorizontalStrut(6));
        tb.add(bEjemplos);
        tb.add(Box.createHorizontalStrut(14));
        tb.add(bAnalizar);
        tb.add(Box.createHorizontalStrut(6));
        tb.add(bLimpiar);
        tb.add(Box.createHorizontalStrut(6));
        tb.add(bGuardar);
        tb.add(Box.createHorizontalStrut(18));
        tb.add(chkColorear);
        tb.add(Box.createHorizontalGlue());
        tb.add(bMenos);
        tb.add(Box.createHorizontalStrut(4));
        tb.add(bMas);
        return tb;
    }

    private void agregarEjemplosPopup(JPopupMenu popup) {
        String[] rutas = {"Ahorcadito.java", "pruebas/prueba_completa.txt", "pruebas/prueba_errores.txt"};
        for (String r : rutas) {
            JMenuItem it = new JMenuItem(r);
            it.addActionListener(e -> {
                File f = new File(r);
                if (!f.exists()) {
                    f = new File(carpetaInicial, r);
                }
                if (f.exists()) {
                    cargarArchivo(f);
                } else {
                    JOptionPane.showMessageDialog(this,
                            "No se encontró «" + r + "» en la carpeta actual:\n" + carpetaInicial.getAbsolutePath(),
                            "Archivo no encontrado", JOptionPane.WARNING_MESSAGE);
                }
            });
            popup.add(it);
        }
    }

    private JPanel construirPanelEditor() {
        editor = new JTextArea() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getDocument().getLength() == 0) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setColor(new Color(150, 150, 150));
                    g2.setFont(getFont().deriveFont(Font.ITALIC));
                    Insets in = getInsets();
                    g2.drawString("Pegá código Java acá, arrastrá un archivo o usá «Abrir archivo…»",
                            in.left, in.top + g2.getFontMetrics().getAscent());
                    g2.dispose();
                }
            }
        };
        editor.setTabSize(4);
        editor.setMargin(new Insets(4, 6, 4, 6));
        editor.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { textoCambio(); }
            public void removeUpdate(DocumentEvent e) { textoCambio(); }
            public void changedUpdate(DocumentEvent e) { textoCambio(); }
        });
        habilitarArrastrarArchivos();

        numeros = new JTextArea();
        numeros.setEditable(false);
        numeros.setFocusable(false);
        numeros.setMargin(new Insets(4, 8, 4, 8));
        numeros.setBackground(new Color(240, 241, 244));
        numeros.setForeground(new Color(130, 135, 145));

        scrollEditor = new JScrollPane(editor);
        scrollEditor.setRowHeaderView(numeros);
        scrollEditor.getVerticalScrollBar().setUnitIncrement(16);

        lblArchivo = new JLabel("Sin archivo (texto escrito)");
        lblArchivo.setForeground(new Color(110, 115, 125));
        JLabel titulo = new JLabel("Código fuente");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 14f));

        JPanel cab = new JPanel(new BorderLayout());
        cab.setBorder(new EmptyBorder(8, 2, 6, 2));
        cab.add(titulo, BorderLayout.WEST);
        cab.add(lblArchivo, BorderLayout.EAST);

        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(new EmptyBorder(0, 0, 8, 6));
        p.add(cab, BorderLayout.NORTH);
        p.add(scrollEditor, BorderLayout.CENTER);
        return p;
    }

    private JPanel construirPanelResultados() {
        pestanas = new JTabbedPane();

        // ---- Tokens
        mTokens = modelo("#", "Tipo", "Lexema", "Línea", "Columna");
        tTokens = crearTabla(mTokens, 1, 0, 3, 4);
        sorterTokens = new TableRowSorter<>(mTokens);
        tTokens.setRowSorter(sorterTokens);
        fijarAncho(tTokens, 0, 55);
        fijarAncho(tTokens, 1, 170);
        fijarAncho(tTokens, 3, 65);
        fijarAncho(tTokens, 4, 75);
        tTokens.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int fila = tTokens.getSelectedRow();
                if (fila >= 0) {
                    int idx = (Integer) mTokens.getValueAt(tTokens.convertRowIndexToModel(fila), 0) - 1;
                    if (idx >= 0 && idx < ultimosTokens.size()) {
                        resaltarToken(ultimosTokens.get(idx));
                    }
                }
            }
        });

        cbTipo = new JComboBox<>(new String[]{TODOS});
        cbTipo.addActionListener(e -> aplicarFiltro());
        txtFiltro = new JTextField(14);
        txtFiltro.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { aplicarFiltro(); }
            public void removeUpdate(DocumentEvent e) { aplicarFiltro(); }
            public void changedUpdate(DocumentEvent e) { aplicarFiltro(); }
        });
        lblMostrando = new JLabel(" ");
        lblMostrando.setForeground(new Color(110, 115, 125));

        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        filtros.add(new JLabel("Tipo:"));
        filtros.add(cbTipo);
        filtros.add(new JLabel("Buscar lexema:"));
        filtros.add(txtFiltro);
        filtros.add(lblMostrando);

        JPanel pTokens = new JPanel(new BorderLayout());
        pTokens.add(filtros, BorderLayout.NORTH);
        pTokens.add(new JScrollPane(tTokens), BorderLayout.CENTER);

        // ---- Resumen por tipo
        mResumen = modelo("Tipo", "Cantidad", "Porcentaje");
        tResumen = crearTabla(mResumen, 0, 1);
        tResumen.setAutoCreateRowSorter(true);
        tResumen.getColumnModel().getColumn(2).setCellRenderer(new BarraRenderer());
        fijarAncho(tResumen, 0, 200);
        fijarAncho(tResumen, 1, 90);
        JPanel pResumen = new JPanel(new BorderLayout());
        pResumen.add(new JScrollPane(tResumen), BorderLayout.CENTER);

        // ---- Tabla de simbolos
        mSimbolos = modelo("#", "Identificador", "Primera aparición (línea)", "Columna");
        tSimbolos = crearTabla(mSimbolos, -1, 0, 2, 3);
        tSimbolos.setAutoCreateRowSorter(true);
        fijarAncho(tSimbolos, 0, 55);
        fijarAncho(tSimbolos, 2, 170);
        fijarAncho(tSimbolos, 3, 75);
        tSimbolos.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int fila = tSimbolos.getSelectedRow();
                if (fila >= 0) {
                    int idx = (Integer) mSimbolos.getValueAt(tSimbolos.convertRowIndexToModel(fila), 0) - 1;
                    if (idx >= 0 && idx < ultimosSimbolos.size()) {
                        resaltarToken(ultimosSimbolos.get(idx));
                    }
                }
            }
        });
        JPanel pSimbolos = new JPanel(new BorderLayout());
        pSimbolos.add(new JScrollPane(tSimbolos), BorderLayout.CENTER);

        // ---- Errores
        mErrores = modelo("#", "Línea", "Columna", "Mensaje");
        tErrores = crearTabla(mErrores, -1, 0, 1, 2);
        fijarAncho(tErrores, 0, 55);
        fijarAncho(tErrores, 1, 65);
        fijarAncho(tErrores, 2, 75);
        tErrores.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int fila = tErrores.getSelectedRow();
                if (fila >= 0) {
                    resaltarError((Integer) mErrores.getValueAt(fila, 1), (Integer) mErrores.getValueAt(fila, 2),
                            String.valueOf(mErrores.getValueAt(fila, 3)));
                }
            }
        });
        lblMensajeErrores = new JLabel(" ");
        lblMensajeErrores.setBorder(new EmptyBorder(8, 10, 8, 10));
        lblMensajeErrores.setFont(lblMensajeErrores.getFont().deriveFont(Font.BOLD));
        JPanel pErrores = new JPanel(new BorderLayout());
        pErrores.add(lblMensajeErrores, BorderLayout.NORTH);
        pErrores.add(new JScrollPane(tErrores), BorderLayout.CENTER);

        // ---- Salida de consola (mismo formato que Main)
        salida = new JTextArea();
        salida.setEditable(false);
        salida.setMargin(new Insets(8, 10, 8, 10));
        JButton bCopiar = new JButton("Copiar salida");
        bCopiar.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(salida.getText()), null);
            lblEstado.setText("Salida copiada al portapapeles.");
        });
        JPanel abajo = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        abajo.add(bCopiar);
        JPanel pSalida = new JPanel(new BorderLayout());
        pSalida.add(new JScrollPane(salida), BorderLayout.CENTER);
        pSalida.add(abajo, BorderLayout.SOUTH);

        pestanas.addTab("Tokens", pTokens);
        pestanas.addTab("Resumen por tipo", pResumen);
        pestanas.addTab("Tabla de símbolos", pSimbolos);
        pestanas.addTab("Errores", pErrores);
        pestanas.addTab("Salida de consola", pSalida);

        JLabel titulo = new JLabel("Resultados");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 14f));
        titulo.setBorder(new EmptyBorder(8, 2, 6, 2));

        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(new EmptyBorder(0, 6, 8, 0));
        p.add(titulo, BorderLayout.NORTH);
        p.add(pestanas, BorderLayout.CENTER);
        return p;
    }

    private JPanel construirBarraEstado() {
        lblEstado = new JLabel("Listo.");
        lblContadores = new JLabel(" ");
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(new EmptyBorder(6, 12, 6, 12));
        p.add(lblEstado, BorderLayout.WEST);
        p.add(lblContadores, BorderLayout.EAST);
        return p;
    }

    private void configurarAtajos() {
        // Ctrl/Cmd + Enter tambien analiza
        int mask = System.getProperty("os.name").toLowerCase().contains("mac")
                ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
        registerKeyboardAction(e -> analizar(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, mask), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    // =====================================================================
    //  TABLAS: utilidades
    // =====================================================================

    private static DefaultTableModel modelo(String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override
            public boolean isCellEditable(int fila, int col) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int col) {
                if (getRowCount() > 0 && getValueAt(0, col) != null) {
                    return getValueAt(0, col).getClass();
                }
                return Object.class;
            }
        };
    }

    private JTable crearTabla(DefaultTableModel m, int colTipo, int... centradas) {
        JTable t = new JTable(m);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFillsViewportHeight(true);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setDefaultRenderer(Object.class, new CeldaRenderer(colTipo, centradas));
        t.setDefaultRenderer(Integer.class, new CeldaRenderer(colTipo, centradas));
        t.setDefaultRenderer(Double.class, new CeldaRenderer(colTipo, centradas));
        JTableHeader h = t.getTableHeader();
        h.setFont(h.getFont().deriveFont(Font.BOLD));
        h.setReorderingAllowed(false);
        return t;
    }

    private static void fijarAncho(JTable t, int col, int ancho) {
        t.getColumnModel().getColumn(col).setPreferredWidth(ancho);
        t.getColumnModel().getColumn(col).setMaxWidth(ancho * 3);
    }

    private static class CeldaRenderer extends DefaultTableCellRenderer {
        private final int colTipo;
        private final boolean[] centrada = new boolean[16];

        CeldaRenderer(int colTipo, int... centradas) {
            this.colTipo = colTipo;
            for (int c : centradas) {
                centrada[c] = true;
            }
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int fila, int col) {
            super.getTableCellRendererComponent(t, v, sel, false, fila, col);
            setBorder(new EmptyBorder(0, 8, 0, 8));
            setHorizontalAlignment(centrada[col] ? CENTER : LEFT);
            if (!sel) {
                setBackground(fila % 2 == 0 ? Color.WHITE : new Color(246, 248, 251));
                setForeground(Color.BLACK);
            }
            if (col == colTipo && v != null) {
                setFont(t.getFont().deriveFont(Font.BOLD));
                if (!sel) {
                    setForeground(colorTipo(v.toString()));
                }
            } else {
                setFont(t.getFont());
            }
            return this;
        }
    }

    private static class BarraRenderer implements TableCellRenderer {
        private final JProgressBar barra = new JProgressBar(0, 100);

        BarraRenderer() {
            barra.setStringPainted(true);
            barra.setBorder(new EmptyBorder(5, 8, 5, 8));
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int fila, int col) {
            double p = v instanceof Number ? ((Number) v).doubleValue() : 0;
            barra.setValue((int) Math.round(p));
            barra.setString(String.format("%.1f %%", p));
            barra.setForeground(colorTipo(String.valueOf(t.getValueAt(fila, 0))));
            return barra;
        }
    }

    static Color colorTipo(String tipo) {
        switch (tipo) {
            case "PALABRA_RESERVADA": return new Color(0x1565C0);
            case "IDENTIFICADOR":     return new Color(0x37474F);
            case "NUMERO_ENTERO":
            case "NUMERO_DECIMAL":    return new Color(0xE65100);
            case "CADENA":            return new Color(0x2E7D32);
            case "CARACTER":          return new Color(0x00796B);
            case "DELIMITADOR":       return new Color(0x757575);
            case "OP_ARITMETICO":     return new Color(0x6A1B9A);
            case "OP_RELACIONAL":     return new Color(0x8E24AA);
            case "OP_LOGICO":         return new Color(0xAD1457);
            case "OP_ASIGNACION":     return new Color(0x5E35B1);
            case "OP_TERNARIO":       return new Color(0x00838F);
            case "ERROR":             return new Color(0xC62828);
            default:                  return Color.DARK_GRAY;
        }
    }

    // =====================================================================
    //  ACCIONES
    // =====================================================================

    private void abrirDialogo() {
        JFileChooser fc = new JFileChooser(carpetaInicial);
        fc.setDialogTitle("Abrir archivo de código");
        fc.setFileFilter(new FileNameExtensionFilter("Código fuente (*.java, *.txt)", "java", "txt"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            cargarArchivo(fc.getSelectedFile());
        }
    }

    /** Carga un archivo en el editor y lo analiza. Tambien se usa desde main con args[0]. */
    public void cargarArchivo(File f) {
        try {
            String texto = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            texto = texto.replace("\r\n", "\n").replace('\r', '\n');
            editor.setText(texto);
            editor.setCaretPosition(0);
            archivoActual = f;
            if (f.getParentFile() != null) {
                carpetaInicial = f.getParentFile();
            }
            lblArchivo.setText(f.getName());
            analizar();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo leer el archivo:\n" + ex.getMessage(),
                    "Error al abrir", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void analizar() {
        String texto = editor.getText();
        if (texto.indexOf('\r') >= 0) {
            texto = texto.replace("\r\n", "\n").replace('\r', '\n');
            editor.setText(texto);
        }
        if (texto.trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Escribí, pegá o abrí un código para analizar.",
                    "No hay texto", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        limpiarResultados();

        long t0 = System.nanoTime();
        AnalizadorLexico analizador = new AnalizadorLexico(texto);
        ArrayList<Token> tokens;
        try {
            tokens = analizador.analizar();
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "El analizador falló con una excepción:\n" + ex,
                    "Error en el análisis", JOptionPane.ERROR_MESSAGE);
            return;
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;

        ArrayList<Token> simbolos = analizador.getTablaSimbolos();
        ArrayList<String> errores = analizador.getErrores();
        ultimosTokens = tokens;
        ultimosSimbolos = simbolos;

        // tokens
        int i = 1;
        for (Token t : tokens) {
            mTokens.addRow(new Object[]{i++, t.getTipo(), t.getLexema(), t.getLinea(), t.getColumna()});
        }

        // resumen por tipo (en orden de primera aparicion, como en el Main)
        LinkedHashMap<String, Integer> cuenta = new LinkedHashMap<>();
        for (Token t : tokens) {
            cuenta.merge(t.getTipo(), 1, Integer::sum);
        }
        cbTipo.removeAllItems();
        cbTipo.addItem(TODOS);
        for (Map.Entry<String, Integer> e : cuenta.entrySet()) {
            double pct = tokens.isEmpty() ? 0 : 100.0 * e.getValue() / tokens.size();
            mResumen.addRow(new Object[]{e.getKey(), e.getValue(), pct});
            cbTipo.addItem(e.getKey());
        }

        // simbolos
        int n = 1;
        for (Token s : simbolos) {
            mSimbolos.addRow(new Object[]{n++, s.getLexema(), s.getLinea(), s.getColumna()});
        }

        // errores
        int k = 1;
        for (String e : errores) {
            Matcher m = PATRON_ERROR.matcher(e);
            if (m.matches()) {
                mErrores.addRow(new Object[]{k++, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), m.group(3)});
            } else {
                mErrores.addRow(new Object[]{k++, 0, 0, e});
            }
        }
        if (errores.isEmpty()) {
            lblMensajeErrores.setText("✔  No se encontraron errores léxicos.");
            lblMensajeErrores.setForeground(new Color(0x2E7D32));
        } else {
            lblMensajeErrores.setText("✖  Se encontraron " + errores.size() + " errores léxicos. Hacé clic en uno para ubicarlo.");
            lblMensajeErrores.setForeground(new Color(0xC62828));
        }

        // salida de consola (mismo formato que tu Main)
        salida.setText(construirSalida(tokens, cuenta, simbolos, errores));
        salida.setCaretPosition(0);

        pestanas.setTitleAt(0, "Tokens (" + tokens.size() + ")");
        pestanas.setTitleAt(1, "Resumen por tipo");
        pestanas.setTitleAt(2, "Tabla de símbolos (" + simbolos.size() + ")");
        pestanas.setTitleAt(3, "Errores (" + errores.size() + ")");
        aplicarFiltro();

        resultadosVigentes = true;
        if (chkColorear.isSelected()) {
            aplicarColores();
        }

        lblEstado.setText("Análisis terminado en " + ms + " ms.");
        lblContadores.setText("Tokens: " + tokens.size() + "   |   Identificadores: " + simbolos.size()
                + "   |   Errores: " + errores.size());
        lblContadores.setForeground(errores.isEmpty() ? new Color(0x2E7D32) : new Color(0xC62828));
    }

    private String construirSalida(ArrayList<Token> tokens, LinkedHashMap<String, Integer> cuenta,
                                   ArrayList<Token> simbolos, ArrayList<String> errores) {
        StringBuilder sb = new StringBuilder();
        sb.append("Analizando: ").append(archivoActual != null ? archivoActual.getPath() : "(texto del editor)").append("\n\n");
        sb.append("===== TOKENS =====\n");
        for (Token t : tokens) {
            sb.append(t).append("\n");
        }
        sb.append("\ntokens: ").append(tokens.size()).append("\n");
        sb.append("\n===== CANTIDAD POR TIPO =====\n");
        for (Map.Entry<String, Integer> e : cuenta.entrySet()) {
            sb.append(e.getKey()).append(": ").append(e.getValue()).append("\n");
        }
        sb.append("\n===== TABLA DE SIMBOLOS (identificadores) =====\n");
        int numero = 1;
        for (Token s : simbolos) {
            sb.append(numero).append(". ").append(s.getLexema())
                    .append("   (aparece por primera vez en la linea ").append(s.getLinea()).append(")\n");
            numero++;
        }
        sb.append("\n===== ERRORES LEXICOS =====\n");
        if (errores.isEmpty()) {
            sb.append("No se encontraron errores lexicos.\n");
        } else {
            for (String e : errores) {
                sb.append(e).append("\n");
            }
            sb.append("Se encontraron ").append(errores.size()).append(" errores lexicos.\n");
        }
        return sb.toString();
    }

    private void guardarSalida() {
        if (salida.getText().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Todavía no hay resultados para guardar. Presioná Analizar primero.",
                    "Sin resultados", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser fc = new JFileChooser(carpetaInicial);
        fc.setDialogTitle("Guardar salida");
        fc.setSelectedFile(new File(carpetaInicial, "resultado_lexico.txt"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File f = fc.getSelectedFile();
            if (f.exists() && JOptionPane.showConfirmDialog(this, "«" + f.getName() + "» ya existe. ¿Reemplazarlo?",
                    "Confirmar", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                return;
            }
            try {
                Files.write(f.toPath(), salida.getText().getBytes(StandardCharsets.UTF_8));
                lblEstado.setText("Salida guardada en " + f.getName());
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "No se pudo guardar:\n" + ex.getMessage(),
                        "Error al guardar", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void limpiarTodo() {
        editor.setText("");
        archivoActual = null;
        lblArchivo.setText("Sin archivo (texto escrito)");
        limpiarResultados();
        lblEstado.setText("Listo.");
    }

    private void limpiarResultados() {
        quitarResaltados();
        mTokens.setRowCount(0);
        mResumen.setRowCount(0);
        mSimbolos.setRowCount(0);
        mErrores.setRowCount(0);
        salida.setText("");
        ultimosTokens = new ArrayList<>();
        ultimosSimbolos = new ArrayList<>();
        resultadosVigentes = false;
        lblMensajeErrores.setText(" ");
        lblMostrando.setText(" ");
        lblContadores.setText(" ");
        cbTipo.removeAllItems();
        cbTipo.addItem(TODOS);
        pestanas.setTitleAt(0, "Tokens");
        pestanas.setTitleAt(1, "Resumen por tipo");
        pestanas.setTitleAt(2, "Tabla de símbolos");
        pestanas.setTitleAt(3, "Errores");
    }

    private void aplicarFiltro() {
        if (sorterTokens == null) {
            return;
        }
        final String tipo = (String) cbTipo.getSelectedItem();
        final String txt = txtFiltro.getText().trim().toLowerCase();
        List<RowFilter<DefaultTableModel, Integer>> filtros = new ArrayList<>();
        if (tipo != null && !tipo.equals(TODOS)) {
            filtros.add(RowFilter.regexFilter("^" + Pattern.quote(tipo) + "$", 1));
        }
        if (!txt.isEmpty()) {
            filtros.add(new RowFilter<DefaultTableModel, Integer>() {
                @Override
                public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> e) {
                    return String.valueOf(e.getValue(2)).toLowerCase().contains(txt);
                }
            });
        }
        sorterTokens.setRowFilter(filtros.isEmpty() ? null : RowFilter.andFilter(filtros));
        if (mTokens.getRowCount() > 0) {
            lblMostrando.setText("Mostrando " + tTokens.getRowCount() + " de " + mTokens.getRowCount());
        } else {
            lblMostrando.setText(" ");
        }
    }

    // =====================================================================
    //  EDITOR: numeros de linea, fuente, resaltado
    // =====================================================================

    private void textoCambio() {
        actualizarNumeros();
        if (resultadosVigentes) {
            resultadosVigentes = false;
            quitarResaltados();
            lblEstado.setText("El texto cambió: presioná Analizar (F5) para actualizar los resultados.");
        }
    }

    private void actualizarNumeros() {
        int lineas = Math.max(1, editor.getLineCount());
        if (lineas == ultimaCantidadLineas) {
            return;
        }
        ultimaCantidadLineas = lineas;
        int ancho = String.valueOf(lineas).length();
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= lineas; i++) {
            sb.append(String.format("%" + ancho + "d", i));
            if (i < lineas) {
                sb.append('\n');
            }
        }
        numeros.setText(sb.toString());
    }

    private void cambiarFuente(int delta) {
        tamFuente = Math.max(10, Math.min(30, tamFuente + delta));
        aplicarFuente();
    }

    private void aplicarFuente() {
        Font mono = new Font(Font.MONOSPACED, Font.PLAIN, tamFuente);
        editor.setFont(mono);
        numeros.setFont(mono);
        salida.setFont(mono);
        float f = tamFuente - 1;
        for (JTable t : new JTable[]{tTokens, tResumen, tSimbolos, tErrores}) {
            t.setFont(t.getFont().deriveFont(f));
            t.setRowHeight(tamFuente + 12);
        }
    }

    private void habilitarArrastrarArchivos() {
        try {
            editor.setDropTarget(new DropTarget(editor, new DropTargetAdapter() {
                @SuppressWarnings("unchecked")
                @Override
                public void drop(DropTargetDropEvent ev) {
                    try {
                        ev.acceptDrop(DnDConstants.ACTION_COPY);
                        Transferable tr = ev.getTransferable();
                        if (tr.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                            List<File> files = (List<File>) tr.getTransferData(DataFlavor.javaFileListFlavor);
                            if (!files.isEmpty()) {
                                cargarArchivo(files.get(0));
                            }
                        } else if (tr.isDataFlavorSupported(DataFlavor.stringFlavor)) {
                            editor.insert((String) tr.getTransferData(DataFlavor.stringFlavor), editor.getCaretPosition());
                        }
                        ev.dropComplete(true);
                    } catch (Exception ex) {
                        ev.dropComplete(false);
                    }
                }
            }));
        } catch (HeadlessException ex) {
            // sin pantalla no hay arrastrar y soltar
        }
    }

    // ---- posiciones y resaltado

    private int offset(int linea, int columna) {
        try {
            int l = Math.max(0, Math.min(linea - 1, editor.getLineCount() - 1));
            int inicio = editor.getLineStartOffset(l);
            return Math.min(inicio + Math.max(0, columna - 1), editor.getDocument().getLength());
        } catch (BadLocationException e) {
            return 0;
        }
    }

    private boolean coincide(int inicio, String lexema) throws BadLocationException {
        Document d = editor.getDocument();
        if (inicio < 0 || inicio + lexema.length() > d.getLength()) {
            return false;
        }
        return d.getText(inicio, lexema.length()).equals(lexema);
    }

    /** Devuelve {inicio, fin} del token dentro del editor. */
    private int[] rango(Token t) {
        String lex = t.getLexema();
        int largo = Math.max(1, lex.length());
        int inicio = offset(t.getLinea(), t.getColumna());
        try {
            if (!coincide(inicio, lex)) {
                // por si la columna quedo desfasada, se busca el lexema cerca, en la misma linea
                int l = Math.max(0, Math.min(t.getLinea() - 1, editor.getLineCount() - 1));
                int ls = editor.getLineStartOffset(l);
                int le = editor.getLineEndOffset(l);
                String linea = editor.getText(ls, le - ls);
                int desde = Math.max(0, t.getColumna() - 1 - 4);
                int idx = linea.indexOf(lex, desde);
                if (idx >= 0 && idx <= t.getColumna() - 1 + 4) {
                    inicio = ls + idx;
                }
            }
        } catch (BadLocationException ex) {
            // se deja la posicion calculada
        }
        int fin = Math.min(editor.getDocument().getLength(), inicio + largo);
        return new int[]{inicio, fin};
    }

    private void resaltarToken(Token t) {
        int[] r = rango(t);
        irA(r[0], r[1]);
    }

    private void resaltarError(int linea, int columna, String mensaje) {
        int largo = 1;
        if (mensaje.contains("comentario sin cerrar")) {
            largo = 2;
        } else {
            for (Token t : ultimosTokens) {
                if (t.getTipo().equals("ERROR") && t.getLinea() == linea && t.getColumna() == columna) {
                    largo = Math.max(1, t.getLexema().length());
                    break;
                }
            }
        }
        int inicio = offset(linea, columna);
        irA(inicio, Math.min(editor.getDocument().getLength(), inicio + largo));
    }

    @SuppressWarnings("deprecation")
    private void irA(int inicio, int fin) {
        Highlighter h = editor.getHighlighter();
        try {
            if (tagSeleccion != null) {
                h.removeHighlight(tagSeleccion);
                tagSeleccion = null;
            }
            tagSeleccion = h.addHighlight(inicio, fin, painterSeleccion);
            Rectangle r = editor.modelToView(inicio);
            if (r != null) {
                r.grow(0, 60);
                editor.scrollRectToVisible(r);
            }
        } catch (BadLocationException ex) {
            // posicion fuera de rango: no se resalta
        }
    }

    private void aplicarColores() {
        quitarColores();
        if (ultimosTokens.size() > 20000) {
            lblEstado.setText("Hay demasiados tokens para colorear el código (más de 20000).");
            return;
        }
        Highlighter h = editor.getHighlighter();
        for (Token t : ultimosTokens) {
            int[] r = rango(t);
            if (r[1] <= r[0]) {
                continue;
            }
            try {
                tagsColor.add(h.addHighlight(r[0], r[1], painterDe(t.getTipo())));
            } catch (BadLocationException ex) {
                // se ignora ese token
            }
        }
        // si habia una seleccion, se vuelve a poner arriba de los colores
        if (tTokens.getSelectedRow() >= 0) {
            int idx = (Integer) mTokens.getValueAt(tTokens.convertRowIndexToModel(tTokens.getSelectedRow()), 0) - 1;
            if (idx >= 0 && idx < ultimosTokens.size()) {
                resaltarToken(ultimosTokens.get(idx));
            }
        }
    }

    private Highlighter.HighlightPainter painterDe(String tipo) {
        Highlighter.HighlightPainter p = painters.get(tipo);
        if (p == null) {
            Color c = colorTipo(tipo);
            p = new DefaultHighlighter.DefaultHighlightPainter(new Color(c.getRed(), c.getGreen(), c.getBlue(), 42));
            painters.put(tipo, p);
        }
        return p;
    }

    private void quitarColores() {
        Highlighter h = editor.getHighlighter();
        for (Object tag : tagsColor) {
            h.removeHighlight(tag);
        }
        tagsColor.clear();
    }

    private void quitarResaltados() {
        quitarColores();
        if (tagSeleccion != null) {
            editor.getHighlighter().removeHighlight(tagSeleccion);
            tagSeleccion = null;
        }
    }

    // =====================================================================
    //  MAIN
    // =====================================================================

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ex) {
                // se usa el aspecto por defecto
            }
            InterfazLexico panel = new InterfazLexico();
            JFrame ventana = new JFrame("Analizador Léxico — Compiladores y Traductores");
            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            ventana.setJMenuBar(panel.getBarraMenu());
            ventana.setContentPane(panel);
            ventana.setSize(1380, 840);
            ventana.setMinimumSize(new Dimension(1000, 600));
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
            if (args.length > 0) {
                panel.cargarArchivo(new File(args[0]));
            }
        });
    }
}
