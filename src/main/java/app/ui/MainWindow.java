package app.ui;

import app.core.IdeUnillanos;
import app.dto.HighlightMatchDTO;
import app.dto.PluginRequest;
import app.dto.PluginResult;
import app.entities.Documento;
import app.persistence.TextFileRepository;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

public class MainWindow extends JFrame {
    private final JTextPane editor = new JTextPane();
    private final ResultsPanel resultsPanel = new ResultsPanel();
    private final MessagesPanel messagesPanel = new MessagesPanel();
    private final IdeUnillanos kernel = new IdeUnillanos();
    private final TextFileRepository repository = new TextFileRepository();
    private final JComboBox<String> pluginSelector = new JComboBox<>();
    private File currentFile;

    public MainWindow() {
        setTitle("IDE Unillanos 1.0");
        setSize(1100, 750);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        createMenu();
        createTopBar();
        createMainLayout();
        loadPlugins();
    }

    private void createMenu() {
        JMenuBar menuBar = new JMenuBar();
        JMenu fileMenu = new JMenu("Archivo");
        JMenuItem openItem = new JMenuItem("Abrir .txt");
        JMenuItem saveItem = new JMenuItem("Guardar");

        openItem.addActionListener(e -> openFile());
        saveItem.addActionListener(e -> saveFile());

        fileMenu.add(openItem);
        fileMenu.add(saveItem);
        menuBar.add(fileMenu);
        setJMenuBar(menuBar);
    }

    private void createTopBar() {
        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton runSelected = new JButton("Ejecutar plugin");
        JButton runAll = new JButton("Ejecutar todos");

        runSelected.addActionListener(e -> executeSelectedPlugin());
        runAll.addActionListener(e -> executeAllPlugins());

        topBar.add(new JLabel("Plugin:"));
        topBar.add(pluginSelector);
        topBar.add(runSelected);
        topBar.add(runAll);
        add(topBar, BorderLayout.NORTH);
    }

    private void createMainLayout() {
        JScrollPane editorPane = new JScrollPane(editor);
        JSplitPane bottomSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, resultsPanel, messagesPanel);
        bottomSplit.setResizeWeight(0.65);
        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, editorPane, bottomSplit);
        mainSplit.setResizeWeight(0.6);
        add(mainSplit, BorderLayout.CENTER);
    }

    private void loadPlugins() {
        for (String name : kernel.getPluginNames()) {
            pluginSelector.addItem(name);
        }
    }

    private void openFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Archivos de texto", "txt"));
        int result = chooser.showOpenDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }
        currentFile = chooser.getSelectedFile();
        try {
            Documento doc = repository.load(currentFile.toPath());
            editor.setText(doc.getContent());
            clearHighlighting();
            messagesPanel.clear();
            resultsPanel.setText("Archivo cargado: " + doc.getName());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo abrir el archivo: " + ex.getMessage());
        }
    }

    private void saveFile() {
        if (currentFile == null) {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileFilter(new FileNameExtensionFilter("Archivos de texto", "txt"));
            int result = chooser.showSaveDialog(this);
            if (result != JFileChooser.APPROVE_OPTION) {
                return;
            }
            currentFile = chooser.getSelectedFile();
        }
        try {
            repository.save(Path.of(currentFile.getAbsolutePath()), editor.getText());
            JOptionPane.showMessageDialog(this, "Archivo guardado correctamente.");
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "No se pudo guardar el archivo: " + ex.getMessage());
        }
    }

    private void executeSelectedPlugin() {
        String pluginName = (String) pluginSelector.getSelectedItem();
        if (pluginName == null) {
            return;
        }
        runPlugin(pluginName);
    }

    private void executeAllPlugins() {
        messagesPanel.clear();
        clearHighlighting();
        StringBuilder allResults = new StringBuilder();
        for (int i = 0; i < pluginSelector.getItemCount(); i++) {
            String pluginName = pluginSelector.getItemAt(i);
            PluginResult result = buildAndExecute(pluginName);
            allResults.append("=== ").append(pluginName).append(" ===\n");
            allResults.append(formatResultData(result.getData())).append("\n\n");
            messagesPanel.addMessages(result.getMessages());
            if ("ResaltarTexto".equals(pluginName)) {
                applyHighlights(result);
            }
        }
        resultsPanel.setText(allResults.toString());
    }

    private void runPlugin(String pluginName) {
        messagesPanel.clear();
        if ("ResaltarTexto".equals(pluginName)) {
            clearHighlighting();
        }
        PluginResult result = buildAndExecute(pluginName);
        resultsPanel.setText(formatResultData(result.getData()));
        messagesPanel.addMessages(result.getMessages());
        if ("ResaltarTexto".equals(pluginName)) {
            applyHighlights(result);
        }
    }

    private PluginResult buildAndExecute(String pluginName) {
        String term = null;
        if ("BuscarTexto".equals(pluginName)) {
            term = JOptionPane.showInputDialog(this, "Ingrese palabra a buscar:");
        }
        PluginRequest request = new PluginRequest(editor.getText(), term);
        return kernel.executePlugin(pluginName, request);
    }

    private String formatResultData(Object data) {
        if (data == null) {
            return "Sin resultados.";
        }
        if (data instanceof Collection<?> collection) {
            if (collection.isEmpty()) {
                return "Sin resultados.";
            }
            StringBuilder sb = new StringBuilder();
            for (Object item : collection) {
                sb.append("- ").append(item).append("\n");
            }
            return sb.toString();
        }
        return String.valueOf(data);
    }

    @SuppressWarnings("unchecked")
    private void applyHighlights(PluginResult result) {
        if (!(result.getData() instanceof List<?> list)) {
            return;
        }
        Highlighter highlighter = editor.getHighlighter();
        for (Object item : list) {
            if (item instanceof HighlightMatchDTO match) {
                try {
                    highlighter.addHighlight(match.getStart(), match.getEnd(),
                            new DefaultHighlighter.DefaultHighlightPainter(colorByLanguage(match.getLanguage())));
                } catch (Exception ignored) {
                    // Se ignoran rangos invalidos para no detener la UI.
                }
            }
        }
    }

    private Color colorByLanguage(String language) {
        return switch (language) {
            case "Java" -> new Color(255, 250, 180);
            case "C++" -> new Color(200, 235, 255);
            case "SQL" -> new Color(220, 255, 220);
            default -> Color.LIGHT_GRAY;
        };
    }

    private void clearHighlighting() {
        editor.getHighlighter().removeAllHighlights();
    }
}
