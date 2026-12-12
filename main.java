import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.*;
import java.util.List;

public class main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            MetroGraph graph = MetroGraph.createFullSpbMetro();
            MetroRouteFrame frame = new MetroRouteFrame(graph);
            frame.setVisible(true);
        });
    }
}

class MetroRouteFrame extends JFrame {
    private final MetroGraph graph;
    private final List<String> allStationLabels;
    private final Map<String, Integer> labelToIndex;
    private final JComboBox<String> startComboBox;
    private final JComboBox<String> endComboBox;
    private final JLabel summaryLabel;
    private final JTextArea routeArea;

    private MetroGraph.RouteResult currentResult;

    public MetroRouteFrame(MetroGraph graph) {
        super("Метрополитен СПб — расчёт минимального пути");
        this.graph = graph;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(700, 540);
        setLocationRelativeTo(null);

        allStationLabels = new ArrayList<>(graph.size());
        labelToIndex = new HashMap<>();
        for (int i = 0; i < graph.size(); i++) {
            MetroGraph.StationNode node = graph.getNode(i);
            String label = node.name() + " (" + node.line() + ")";
            allStationLabels.add(label);
            labelToIndex.put(label, i);
        }

        JPanel rootPanel = new JPanel(new BorderLayout(12, 12));
        rootPanel.setBorder(new EmptyBorder(14, 14, 14, 14));

        JPanel topPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        startComboBox = createSearchableComboBox(allStationLabels);
        endComboBox = createSearchableComboBox(allStationLabels);

        String defaultStartLabel = safeLabel(graph, "Академическая", "М1", allStationLabels.get(0));
        String defaultEndLabel = safeLabel(graph, "Шушары", "М5", allStationLabels.get(Math.min(1, allStationLabels.size() - 1)));
        startComboBox.setSelectedItem(defaultStartLabel);
        endComboBox.setSelectedItem(defaultEndLabel);

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        topPanel.add(new JLabel("Откуда:"), gbc);

        gbc.gridx = 1;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        topPanel.add(startComboBox, gbc);

        JButton swapButton = new JButton("⇄");
        swapButton.setToolTipText("Поменять станции местами");
        swapButton.addActionListener(e -> {
            Object a = startComboBox.getSelectedItem();
            Object b = endComboBox.getSelectedItem();
            startComboBox.setSelectedItem(b);
            endComboBox.setSelectedItem(a);
            calculateRoute();
        });
        gbc.gridx = 2;
        gbc.gridy = 0;
        gbc.weightx = 0;
        topPanel.add(swapButton, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        topPanel.add(new JLabel("Куда:"), gbc);

        gbc.gridx = 1;
        gbc.gridy = 1;
        gbc.weightx = 1.0;
        topPanel.add(endComboBox, gbc);

        JButton calcButton = new JButton("Найти маршрут");
        calcButton.addActionListener(e -> calculateRoute());
        gbc.gridx = 2;
        gbc.gridy = 1;
        gbc.weightx = 0;
        topPanel.add(calcButton, gbc);

        summaryLabel = new JLabel("Введите название или выберите станцию из списка");
        summaryLabel.setFont(summaryLabel.getFont().deriveFont(Font.BOLD, 14f));
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        topPanel.add(summaryLabel, gbc);

        JPanel buttonsRightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton mapButton = new JButton("Показать на схеме");
        mapButton.addActionListener(e -> showMapWindow());
        JButton matrixButton = new JButton("Матрица");
        matrixButton.addActionListener(e -> showMatrixDialog());
        buttonsRightPanel.add(mapButton);
        buttonsRightPanel.add(matrixButton);

        gbc.gridx = 2;
        gbc.gridy = 2;
        gbc.gridwidth = 1;
        gbc.weightx = 0;
        topPanel.add(buttonsRightPanel, gbc);

        rootPanel.add(topPanel, BorderLayout.NORTH);

        routeArea = new JTextArea();
        routeArea.setEditable(false);
        routeArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        routeArea.setMargin(new Insets(10, 10, 10, 10));

        JScrollPane scrollPane = new JScrollPane(routeArea);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Детали маршрута"));
        rootPanel.add(scrollPane, BorderLayout.CENTER);

        setContentPane(rootPanel);
        calculateRoute();
    }

    private JComboBox<String> createSearchableComboBox(List<String> items) {
        DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>(items.toArray(new String[0]));
        JComboBox<String> comboBox = new JComboBox<>(model);
        comboBox.setEditable(true);

        JTextField editorField = (JTextField) comboBox.getEditor().getEditorComponent();
        final boolean[] isUpdating = {false};

        editorField.addActionListener(e -> calculateRoute());

        editorField.getDocument().addDocumentListener(new DocumentListener() {
            private void filter() {
                if (isUpdating[0]) {
                    return;
                }
                SwingUtilities.invokeLater(() -> {
                    isUpdating[0] = true;
                    try {
                        String query = editorField.getText().trim().toLowerCase(Locale.ROOT);
                        String currentText = editorField.getText();
                        int caretPos = Math.min(editorField.getCaretPosition(), currentText.length());

                        List<String> filtered = new ArrayList<>();
                        for (String item : items) {
                            if (query.isEmpty() || item.toLowerCase(Locale.ROOT).contains(query)) {
                                filtered.add(item);
                            }
                        }

                        DefaultComboBoxModel<String> newModel = new DefaultComboBoxModel<>(
                                filtered.toArray(new String[0]));
                        comboBox.setModel(newModel);
                        editorField.setText(currentText);
                        editorField.setCaretPosition(Math.min(caretPos, currentText.length()));

                        if (comboBox.isDisplayable() && !filtered.isEmpty() && editorField.hasFocus()) {
                            comboBox.setPopupVisible(true);
                        } else if (filtered.isEmpty()) {
                            comboBox.setPopupVisible(false);
                        }
                    } finally {
                        isUpdating[0] = false;
                    }
                });
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filter();
            }
        });

        comboBox.addActionListener(e -> {
            if (isUpdating[0]) {
                return;
            }
            Object selected = comboBox.getSelectedItem();
            if (selected != null) {
                isUpdating[0] = true;
                try {
                    editorField.setText(selected.toString());
                } finally {
                    isUpdating[0] = false;
                }
            }
        });

        return comboBox;
    }

    private Integer resolveStationIndex(JComboBox<String> comboBox, String fieldName) {
        Object selected = comboBox.getSelectedItem();
        String rawText = (selected != null)
                ? selected.toString().trim()
                : comboBox.getEditor().getItem().toString().trim();

        if (rawText.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Укажите станцию в поле «" + fieldName + "»",
                    "Ошибка ввода", JOptionPane.WARNING_MESSAGE);
            return null;
        }

        Integer exactIdx = labelToIndex.get(rawText);
        if (exactIdx != null) {
            return exactIdx;
        }

        String lower = rawText.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String label : allStationLabels) {
            if (label.toLowerCase(Locale.ROOT).contains(lower)) {
                matches.add(label);
            }
        }

        if (matches.size() == 1) {
            String onlyMatch = matches.get(0);
            comboBox.setSelectedItem(onlyMatch);
            return labelToIndex.get(onlyMatch);
        }

        if (matches.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Станция «" + rawText + "» не найдена. Проверьте ввод или выберите из списка.",
                    "Станция не найдена", JOptionPane.WARNING_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this,
                    "Найдено несколько станций по запросу «" + rawText + "». Выберите нужную из выпадающего списка.",
                    "Уточните станцию", JOptionPane.INFORMATION_MESSAGE);
            comboBox.setPopupVisible(true);
        }
        return null;
    }

    private String safeLabel(MetroGraph graph, String name, String line, String fallback) {
        try {
            int idx = graph.findNodeIndex(name, line);
            MetroGraph.StationNode node = graph.getNode(idx);
            return node.name() + " (" + node.line() + ")";
        } catch (NoSuchElementException ex) {
            return fallback;
        }
    }

    private int countTransfers(List<MetroGraph.StationNode> path) {
        int transfers = 0;
        for (int i = 1; i < path.size(); i++) {
            if (!path.get(i - 1).line().equals(path.get(i).line())) {
                transfers++;
            }
        }
        return transfers;
    }

    private void calculateRoute() {
        Integer startIdx = resolveStationIndex(startComboBox, "Откуда");
        if (startIdx == null) {
            return;
        }

        Integer endIdx = resolveStationIndex(endComboBox, "Куда");
        if (endIdx == null) {
            return;
        }

        if (startIdx.equals(endIdx)) {
            MetroGraph.StationNode same = graph.getNode(startIdx);
            currentResult = new MetroGraph.RouteResult(0, List.of(same));
            summaryLabel.setText("Время в пути: 0 мин | Пересадок: 0");
            routeArea.setText("Вы уже находитесь на станции: " + same.name() + " (" + same.line() + ")");
            return;
        }

        MetroGraph.RouteResult result = graph.findShortestPath(startIdx, endIdx);
        currentResult = result;

        if (result.path().isEmpty()) {
            summaryLabel.setText("Маршрут не найден");
            routeArea.setText("Между выбранными станциями нет доступного пути в матрице смежности.");
            return;
        }

        List<MetroGraph.StationNode> path = result.path();
        int transfers = countTransfers(path);

        summaryLabel.setText("Минимальное время: " + result.totalTime() + " мин | Пересадок: " + transfers);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            MetroGraph.StationNode curr = path.get(i);
            if (i == 0) {
                sb.append(String.format("%2d. Старт: %s (%s)%n", i + 1, curr.name(), curr.line()));
            } else {
                MetroGraph.StationNode prev = path.get(i - 1);
                int segTime = graph.getWeight(prev.id(), curr.id());
                boolean isTransfer = !prev.line().equals(curr.line());
                if (isTransfer) {
                    sb.append(String.format("%2d. [ПЕРЕСАДКА: %s -> %s, +%d мин] %s (%s)%n",
                            i + 1, prev.line(), curr.line(), segTime, curr.name(), curr.line()));
                } else {
                    sb.append(String.format("%2d. (+%d мин) %s (%s)%n",
                            i + 1, segTime, curr.name(), curr.line()));
                }
            }
        }
        routeArea.setText(sb.toString());
        routeArea.setCaretPosition(0);
    }

    private void showMapWindow() {
        calculateRoute();
        if (currentResult == null || currentResult.path().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Нет активного маршрута для отображения на схеме",
                    "Схема маршрута", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        int transfers = countTransfers(currentResult.path());
        MetroMapFrame mapFrame = new MetroMapFrame(graph, currentResult, transfers);
        mapFrame.setVisible(true);
    }

    private void showMatrixDialog() {
        int n = graph.size();
        String[] columns = new String[n + 1];
        columns[0] = "От \\ Куда";
        for (int j = 0; j < n; j++) {
            columns[j + 1] = "[" + j + "]";
        }

        Object[][] rows = new Object[n][n + 1];
        for (int i = 0; i < n; i++) {
            MetroGraph.StationNode from = graph.getNode(i);
            rows[i][0] = "[" + i + "] " + from.name() + " (" + from.line() + ")";
            for (int j = 0; j < n; j++) {
                int w = graph.getWeight(i, j);
                rows[i][j + 1] = (w >= MetroGraph.INF) ? "INF" : w;
            }
        }

        JTable table = new JTable(rows, columns);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setPreferredSize(new Dimension(820, 480));

        JOptionPane.showMessageDialog(this, tableScroll,
                "Матрица смежности (" + n + "x" + n + ", время в минутах)",
                JOptionPane.INFORMATION_MESSAGE);
    }
}

class MetroMapFrame extends JFrame {
    public MetroMapFrame(MetroGraph graph, MetroGraph.RouteResult result, int transfers) {
        super("Схема маршрута — Метрополитен СПб");
        setSize(980, 740);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        MetroGraph.StationNode start = result.path().get(0);
        MetroGraph.StationNode end = result.path().get(result.path().size() - 1);

        JLabel header = new JLabel(String.format(
                "  %s (%s)  →  %s (%s)   |   Время: %d мин   |   Пересадок: %d",
                start.name(), start.line(), end.name(), end.line(), result.totalTime(), transfers));
        header.setFont(header.getFont().deriveFont(Font.BOLD, 14f));
        header.setBorder(new EmptyBorder(10, 10, 6, 10));

        MetroMapCanvas canvas = new MetroMapCanvas(graph, result.path());
        add(header, BorderLayout.NORTH);
        add(canvas, BorderLayout.CENTER);
    }
}

class MetroMapCanvas extends JPanel {
    private static final int LOGICAL_W = 1000;
    private static final int LOGICAL_H = 760;

    private final MetroGraph graph;
    private final List<MetroGraph.StationNode> activePath;
    private final Map<Integer, Point> coords;

    public MetroMapCanvas(MetroGraph graph, List<MetroGraph.StationNode> activePath) {
        this.graph = graph;
        this.activePath = activePath;
        this.coords = buildCoordinates(graph);
        setBackground(Color.WHITE);
    }

    private Color lineColor(String line, boolean dim) {
        Color base = switch (line) {
            case "М1" -> new Color(214, 40, 57);
            case "М2" -> new Color(0, 120, 215);
            case "М3" -> new Color(0, 158, 96);
            case "М4" -> new Color(235, 110, 0);
            case "М5" -> new Color(130, 55, 155);
            case "М6" -> new Color(135, 85, 50);
            default -> Color.GRAY;
        };
        if (!dim) {
            return base;
        }
        return new Color(base.getRed(), base.getGreen(), base.getBlue(), 42);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        double scaleX = (double) getWidth() / LOGICAL_W;
        double scaleY = (double) getHeight() / LOGICAL_H;
        double scale = Math.min(scaleX, scaleY);

        double offsetX = (getWidth() - LOGICAL_W * scale) / 2.0;
        double offsetY = (getHeight() - LOGICAL_H * scale) / 2.0;

        g2.translate(offsetX, offsetY);
        g2.scale(scale, scale);

        int n = graph.size();
        g2.setStroke(new BasicStroke(3.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                int w = graph.getWeight(i, j);
                if (w > 0 && w < MetroGraph.INF) {
                    Point p1 = coords.get(i);
                    Point p2 = coords.get(j);
                    if (p1 != null && p2 != null) {
                        MetroGraph.StationNode ni = graph.getNode(i);
                        MetroGraph.StationNode nj = graph.getNode(j);
                        boolean isTransfer = !ni.line().equals(nj.line());
                        g2.setColor(isTransfer ? new Color(120, 120, 120, 75) : lineColor(ni.line(), true));
                        g2.drawLine(p1.x, p1.y, p2.x, p2.y);
                    }
                }
            }
        }

        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
        for (int i = 0; i < n; i++) {
            Point p = coords.get(i);
            if (p == null) continue;
            MetroGraph.StationNode node = graph.getNode(i);
            g2.setColor(lineColor(node.line(), true));
            g2.fillOval(p.x - 3, p.y - 3, 6, 6);

            g2.setColor(new Color(140, 140, 140, 130));
            g2.drawString(node.name(), p.x + 6, p.y + 3);
        }

        Set<Integer> routeIds = new LinkedHashSet<>();
        for (MetroGraph.StationNode node : activePath) {
            routeIds.add(node.id());
        }

        g2.setStroke(new BasicStroke(6.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 1; i < activePath.size(); i++) {
            MetroGraph.StationNode prev = activePath.get(i - 1);
            MetroGraph.StationNode curr = activePath.get(i);
            Point p1 = coords.get(prev.id());
            Point p2 = coords.get(curr.id());
            if (p1 != null && p2 != null) {
                boolean isTransfer = !prev.line().equals(curr.line());
                g2.setColor(isTransfer ? Color.DARK_GRAY : lineColor(curr.line(), false));
                g2.drawLine(p1.x, p1.y, p2.x, p2.y);
            }
        }

        int idxInPath = 0;
        for (MetroGraph.StationNode node : activePath) {
            Point p = coords.get(node.id());
            if (p == null) continue;

            boolean isStart = (idxInPath == 0);
            boolean isEnd = (idxInPath == activePath.size() - 1);
            int radius = (isStart || isEnd) ? 8 : 6;

            g2.setColor(Color.WHITE);
            g2.fillOval(p.x - radius, p.y - radius, radius * 2, radius * 2);

            g2.setStroke(new BasicStroke(3.0f));
            g2.setColor(isStart ? new Color(20, 150, 60) : (isEnd ? new Color(200, 30, 30) : lineColor(node.line(), false)));
            g2.drawOval(p.x - radius, p.y - radius, radius * 2, radius * 2);

            idxInPath++;
        }

        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        FontMetrics fm = g2.getFontMetrics();
        for (int id : routeIds) {
            Point p = coords.get(id);
            if (p == null) continue;
            MetroGraph.StationNode node = graph.getNode(id);
            String label = node.name() + " (" + node.line() + ")";
            int tx = p.x + 10;
            int ty = p.y + 4;

            g2.setColor(new Color(255, 255, 255, 225));
            g2.fillRect(tx - 2, ty - fm.getAscent(), fm.stringWidth(label) + 4, fm.getHeight());

            g2.setColor(Color.BLACK);
            g2.drawString(label, tx, ty);
        }

        g2.dispose();
    }

    private Map<Integer, Point> buildCoordinates(MetroGraph graph) {
        Map<String, Point> byKey = new HashMap<>();

        String[] m1 = {
                "Девяткино", "Гражданский проспект", "Академическая", "Политехническая",
                "Площадь Мужества", "Лесная", "Выборгская", "Площадь Ленина",
                "Чернышевская", "Площадь Восстания", "Владимирская", "Пушкинская",
                "Технологический институт 1", "Балтийская", "Нарвская", "Кировский завод",
                "Автово", "Ленинский проспект", "Проспект Ветеранов"
        };
        for (int i = 0; i < m1.length; i++) {
            int x = (i <= 12) ? 520 : 520 - (i - 12) * 28;
            int y = 45 + i * 36;
            byKey.put(m1[i] + "|М1", new Point(x, y));
        }

        String[] m2 = {
                "Парнас", "Проспект Просвещения", "Озерки", "Удельная",
                "Пионерская", "Чёрная речка", "Петроградская", "Горьковская",
                "Невский проспект", "Сенная площадь", "Технологический институт 2",
                "Фрунзенская", "Московские ворота", "Электросила", "Парк Победы",
                "Московская", "Звёздная", "Купчино"
        };
        for (int i = 0; i < m2.length; i++) {
            int y = 60 + i * 38;
            byKey.put(m2[i] + "|М2", new Point(390, y));
        }

        String[] m3 = {
                "Беговая", "Зенит", "Приморская", "Василеостровская",
                "Гостиный двор", "Маяковская", "Площадь Александра Невского 1",
                "Елизаровская", "Ломоносовская", "Пролетарская", "Обухово", "Рыбацкое"
        };
        int[][] m3xy = {
                {110, 150}, {110, 195}, {110, 240}, {160, 290},
                {404, 342}, {534, 342}, {640, 342},
                {640, 415}, {640, 465}, {640, 515}, {640, 565}, {640, 615}
        };
        for (int i = 0; i < m3.length; i++) {
            byKey.put(m3[i] + "|М3", new Point(m3xy[i][0], m3xy[i][1]));
        }

        String[] m4 = {
                "Горный институт", "Спасская", "Достоевская", "Лиговский проспект",
                "Площадь Александра Невского 2", "Новочеркасская", "Ладожская",
                "Проспект Большевиков", "Улица Дыбенко"
        };
        int[][] m4xy = {
                {180, 395}, {404, 395}, {534, 395}, {595, 395},
                {640, 395}, {750, 435}, {750, 485},
                {750, 535}, {750, 585}
        };
        for (int i = 0; i < m4.length; i++) {
            byKey.put(m4[i] + "|М4", new Point(m4xy[i][0], m4xy[i][1]));
        }

        String[] m5 = {
                "Комендантский проспект", "Старая Деревня", "Крестовский остров",
                "Чкаловская", "Спортивная", "Адмиралтейская", "Садовая",
                "Звенигородская", "Обводный канал", "Волковская", "Бухарестская",
                "Международная", "Проспект Славы", "Дунайская", "Шушары"
        };
        int[][] m5xy = {
                {270, 95}, {270, 145}, {270, 195},
                {270, 245}, {310, 285}, {345, 330}, {390, 410},
                {465, 455}, {505, 495}, {505, 545}, {505, 585},
                {505, 625}, {505, 665}, {505, 700}, {505, 735}
        };
        for (int i = 0; i < m5.length; i++) {
            byKey.put(m5[i] + "|М5", new Point(m5xy[i][0], m5xy[i][1]));
        }

        byKey.put("Юго-Западная|М6", new Point(120, 620));
        byKey.put("Путиловская|М6", new Point(310, 565));

        Map<Integer, Point> result = new HashMap<>();
        for (int i = 0; i < graph.size(); i++) {
            MetroGraph.StationNode node = graph.getNode(i);
            Point p = byKey.get(node.name() + "|" + node.line());
            if (p != null) {
                result.put(node.id(), p);
            }
        }
        return result;
    }
}

class MetroGraph {
    public static final int INF = 1_000_000_000;

    public record StationNode(int id, String name, String line) {}

    public record RouteResult(int totalTime, List<StationNode> path) {}

    private final StationNode[] nodes;
    private final int[][] adjacencyMatrix;

    public MetroGraph(StationNode[] nodes, int[][] adjacencyMatrix) {
        if (nodes.length != adjacencyMatrix.length) {
            throw new IllegalArgumentException("Размер матрицы должен совпадать с числом станций");
        }
        for (int[] row : adjacencyMatrix) {
            if (row.length != nodes.length) {
                throw new IllegalArgumentException("Матрица смежности должна быть квадратной");
            }
        }
        this.nodes = nodes;
        this.adjacencyMatrix = adjacencyMatrix;
    }

    public int size() {
        return nodes.length;
    }

    public StationNode getNode(int index) {
        return nodes[index];
    }

    public int getWeight(int from, int to) {
        return adjacencyMatrix[from][to];
    }

    public int findNodeIndex(String name, String line) {
        for (int i = 0; i < nodes.length; i++) {
            if (nodes[i].name().equalsIgnoreCase(name) && nodes[i].line().equalsIgnoreCase(line)) {
                return i;
            }
        }
        throw new NoSuchElementException("Не найдена станция: " + name + " (" + line + ")");
    }

    public RouteResult findShortestPath(int startId, int endId) {
        int n = nodes.length;
        if (startId < 0 || startId >= n || endId < 0 || endId >= n) {
            throw new IllegalArgumentException("Некорректный индекс станции");
        }

        int[] dist = new int[n];
        int[] prev = new int[n];
        boolean[] visited = new boolean[n];

        Arrays.fill(dist, INF);
        Arrays.fill(prev, -1);
        dist[startId] = 0;

        for (int step = 0; step < n; step++) {
            int current = -1;
            int bestDist = INF;

            for (int i = 0; i < n; i++) {
                if (!visited[i] && dist[i] < bestDist) {
                    bestDist = dist[i];
                    current = i;
                }
            }

            if (current == -1 || current == endId) {
                break;
            }
            visited[current] = true;

            for (int next = 0; next < n; next++) {
                int weight = adjacencyMatrix[current][next];
                if (!visited[next] && weight < INF && dist[current] < INF) {
                    int candidate = dist[current] + weight;
                    if (candidate < dist[next]) {
                        dist[next] = candidate;
                        prev[next] = current;
                    }
                }
            }
        }

        if (dist[endId] >= INF) {
            return new RouteResult(INF, List.of());
        }

        List<StationNode> path = new ArrayList<>();
        for (int at = endId; at != -1; at = prev[at]) {
            path.add(nodes[at]);
        }
        Collections.reverse(path);

        return new RouteResult(dist[endId], path);
    }

    private record RawNode(String name, String line) {}

    private static void connect(int[][] matrix, Map<String, Integer> idx,
                                String nameA, String lineA,
                                String nameB, String lineB, int minutes) {
        int a = idx.get(nameA + "|" + lineA);
        int b = idx.get(nameB + "|" + lineB);
        matrix[a][b] = minutes;
        matrix[b][a] = minutes;
    }

    private static void connectLineChain(int[][] matrix, Map<String, Integer> idx,
                                         String line, List<String> stations, int[] times) {
        for (int i = 0; i < stations.size() - 1; i++) {
            connect(matrix, idx, stations.get(i), line, stations.get(i + 1), line, times[i]);
        }
    }

    public static MetroGraph createFullSpbMetro() {
        List<String> m1 = List.of(
                "Девяткино", "Гражданский проспект", "Академическая", "Политехническая",
                "Площадь Мужества", "Лесная", "Выборгская", "Площадь Ленина",
                "Чернышевская", "Площадь Восстания", "Владимирская", "Пушкинская",
                "Технологический институт 1", "Балтийская", "Нарвская", "Кировский завод",
                "Автово", "Ленинский проспект", "Проспект Ветеранов"
        );

        List<String> m2 = List.of(
                "Парнас", "Проспект Просвещения", "Озерки", "Удельная",
                "Пионерская", "Чёрная речка", "Петроградская", "Горьковская",
                "Невский проспект", "Сенная площадь", "Технологический институт 2",
                "Фрунзенская", "Московские ворота", "Электросила", "Парк Победы",
                "Московская", "Звёздная", "Купчино"
        );

        List<String> m3 = List.of(
                "Беговая", "Зенит", "Приморская", "Василеостровская",
                "Гостиный двор", "Маяковская", "Площадь Александра Невского 1",
                "Елизаровская", "Ломоносовская", "Пролетарская", "Обухово", "Рыбацкое"
        );

        List<String> m4 = List.of(
                "Горный институт", "Спасская", "Достоевская", "Лиговский проспект",
                "Площадь Александра Невского 2", "Новочеркасская", "Ладожская",
                "Проспект Большевиков", "Улица Дыбенко"
        );

        List<String> m5 = List.of(
                "Комендантский проспект", "Старая Деревня", "Крестовский остров",
                "Чкаловская", "Спортивная", "Адмиралтейская", "Садовая",
                "Звенигородская", "Обводный канал", "Волковская", "Бухарестская",
                "Международная", "Проспект Славы", "Дунайская", "Шушары"
        );

        List<String> m6 = List.of(
                "Юго-Западная", "Путиловская"
        );

        List<RawNode> rawNodes = new ArrayList<>();
        addAllLineNodes(rawNodes, "М1", m1);
        addAllLineNodes(rawNodes, "М2", m2);
        addAllLineNodes(rawNodes, "М3", m3);
        addAllLineNodes(rawNodes, "М4", m4);
        addAllLineNodes(rawNodes, "М5", m5);
        addAllLineNodes(rawNodes, "М6", m6);

        StationNode[] nodes = new StationNode[rawNodes.size()];
        Map<String, Integer> idx = new HashMap<>();
        for (int i = 0; i < rawNodes.size(); i++) {
            RawNode rn = rawNodes.get(i);
            nodes[i] = new StationNode(i, rn.name(), rn.line());
            idx.put(rn.name() + "|" + rn.line(), i);
        }

        int n = nodes.length;
        int[][] matrix = new int[n][n];
        for (int i = 0; i < n; i++) {
            Arrays.fill(matrix[i], INF);
            matrix[i][i] = 0;
        }

        connectLineChain(matrix, idx, "М1", m1,
                new int[]{3, 3, 2, 2, 3, 2, 3, 2, 2, 2, 2, 2, 3, 3, 3, 2, 3, 3});
        connectLineChain(matrix, idx, "М2", m2,
                new int[]{3, 3, 3, 3, 3, 3, 3, 3, 2, 2, 2, 2, 2, 2, 3, 3, 3});
        connectLineChain(matrix, idx, "М3", m3,
                new int[]{3, 3, 3, 4, 2, 3, 4, 3, 3, 3, 4});
        connectLineChain(matrix, idx, "М4", m4,
                new int[]{4, 2, 2, 2, 3, 3, 3, 3});
        connectLineChain(matrix, idx, "М5", m5,
                new int[]{3, 4, 3, 2, 3, 2, 2, 2, 3, 2, 2, 3, 3, 4});
        connectLineChain(matrix, idx, "М6", m6,
                new int[]{3});

        connect(matrix, idx, "Технологический институт 1", "М1", "Технологический институт 2", "М2", 2);
        connect(matrix, idx, "Невский проспект", "М2", "Гостиный двор", "М3", 4);
        connect(matrix, idx, "Сенная площадь", "М2", "Садовая", "М5", 3);
        connect(matrix, idx, "Садовая", "М5", "Спасская", "М4", 4);
        connect(matrix, idx, "Сенная площадь", "М2", "Спасская", "М4", 4);
        connect(matrix, idx, "Площадь Восстания", "М1", "Маяковская", "М3", 3);
        connect(matrix, idx, "Владимирская", "М1", "Достоевская", "М4", 3);
        connect(matrix, idx, "Пушкинская", "М1", "Звенигородская", "М5", 3);
        connect(matrix, idx, "Площадь Александра Невского 1", "М3", "Площадь Александра Невского 2", "М4", 4);
        connect(matrix, idx, "Кировский завод", "М1", "Путиловская", "М6", 4);

        return new MetroGraph(nodes, matrix);
    }

    private static void addAllLineNodes(List<RawNode> target, String line, List<String> stations) {
        for (String s : stations) {
            target.add(new RawNode(s, line));
        }
    }
}