import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * semiGUI is a simple window for the semiconductor influence project.
 */
public class semiGUI {

    private static final String ORIGINAL_DATA_FILE = "data/semiconductor_prices_2022-2026.csv";
    private static final int TOP_K = 5;

    private static final ZoneId MARKET_ZONE = ZoneId.of("America/New_York");

    private JFrame frame;
    private JTextField startField;
    private JTextField endField;
    private ArrayList<JCheckBox> checkBoxes;
    private JButton stockButton;
    private JTextArea output;

    // Analysis settings
    private JComboBox<String> timeframeBox;
    private JTextField lagField;
    private JTextField thresholdField;
    private JTextField minObservationsField;
    private JLabel dataThroughLabel;
    private String loadedFile;
    private AnalysisConfig config;
    private ArrayList<Instant> dates;

    // Stock price history
    private HashMap<String, ArrayList<PricePoint>> allData;

    /**
     * Loads the data and builds the window.
     *
     * @throws IOException if the CSV cannot be read
     */
    public semiGUI() throws IOException {
        // Load data
        loadedFile = filePathFor("30Min");
        allData = DataLoader.loadData(loadedFile);
        String[] tickers = AlpacaMenu.DEFAULT_TICKERS.split(",");

        // Top row
        //starts left to right
        JPanel inputRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        //set as default dates
        startField = new JTextField("2022-01-01", 9);
        endField = new JTextField("2026-12-12", 9);
        stockButton = new JButton();
        //dropdown for stocks
        JPopupMenu stockDropdown = buildStockPopup(tickers);
        stockButton.addActionListener(e -> stockDropdown.show(stockButton, 0, stockButton.getHeight()));
        updateStockButton();

        //adds the first row
        dataThroughLabel = new JLabel();
        updateDataThrough();
        inputRow.add(dataThroughLabel);
        inputRow.add(new JLabel("Start:"));
        inputRow.add(startField);
        inputRow.add(new JLabel("End (not included):"));
        inputRow.add(endField);
        inputRow.add(new JLabel("Stocks:"));
        inputRow.add(stockButton);

        //Second row, for the analysis settings
        JPanel settingsRow = new JPanel(new FlowLayout(FlowLayout.LEFT));

        timeframeBox = new JComboBox<>(new String[]{"30Min", "1Hour", "4Hour", "1Day"});
        lagField = new JTextField("1", 4);
        thresholdField = new JTextField(String.valueOf(GraphBuilder.DEFAULT), 5);
        minObservationsField = new JTextField("30", 5);

        settingsRow.add(new JLabel("Timeframe:"));
        settingsRow.add(timeframeBox);
        settingsRow.add(new JLabel("Lag (periods):"));
        settingsRow.add(lagField);
        settingsRow.add(new JLabel("Threshold:"));
        settingsRow.add(thresholdField);
        settingsRow.add(new JLabel("Min. observations:"));
        settingsRow.add(minObservationsField);

        //Third row, for each calculation
        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        //creates the buttons
        JButton overviewButton = new JButton("Overview");
        JButton rankingsButton = new JButton("Rankings");
        JButton profileButton = new JButton("Stock profile");
        // actions for buttons will display some text
        overviewButton.addActionListener(e -> showOverview());
        rankingsButton.addActionListener(e -> showRankings());
        profileButton.addActionListener(e -> showProfile());
        buttonRow.add(overviewButton);
        buttonRow.add(rankingsButton);
        buttonRow.add(profileButton);

        //stacks rows
        JPanel top = new JPanel(new GridLayout(3, 1));
        top.add(inputRow);
        top.add(settingsRow);
        top.add(buttonRow);

        //Center - text area
        //initial text
        output = new JTextArea("Pick a date range, stocks and analysis settings, then click a button.");
        output.setEditable(false);
        output.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        //sets the frame
        frame = new JFrame("Semiconductor Influence Analyzer");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout());
        frame.add(top, BorderLayout.NORTH);
        frame.add(new JScrollPane(output), BorderLayout.CENTER);
        frame.setSize(1000, 700);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    /**
     * Builds the Stocks dropdown: a grid of checkboxes, one per stock, with Select all
     * and Clear buttons. The checkboxes sit inside a panel in the pop-up, so clicking
     * one does not close it and several stocks can be picked. Every stock starts checked.
     *
     * @param tickers the stock symbols
     * @return the pop-up that opens under the Stocks button
     */
    private JPopupMenu buildStockPopup(String[] tickers) {
        //layout for grid, 3 columns
        JPanel grid = new JPanel(new GridLayout(0, 3));
        //stores each checkbox and its value
        checkBoxes = new ArrayList<>();
        //creates checkboxes for each stock
        for (int i = 0; i < tickers.length; i++) {
            JCheckBox box = new JCheckBox(tickers[i], true);
            box.addActionListener(e -> updateStockButton());
            checkBoxes.add(box);
            grid.add(box);
        }
        //select all and clear buttons
        JButton selectAll = new JButton("Select all");
        JButton clear = new JButton("Clear");
        selectAll.addActionListener(e -> setAllBoxes(true));
        clear.addActionListener(e -> setAllBoxes(false));

        //adds buttons to panel
        JPanel boxButtons = new JPanel(new FlowLayout());
        boxButtons.add(selectAll);
        boxButtons.add(clear);

        JPanel dropDown = new JPanel(new BorderLayout());
        dropDown.add(grid, BorderLayout.CENTER);
        dropDown.add(boxButtons, BorderLayout.SOUTH);

        JPopupMenu popup = new JPopupMenu();
        popup.add(dropDown);
        return popup;
    }

    /**
     * Get the tickers of the checked stocks
     * @return the tickers of the checked stocks
     */
    private ArrayList<String> checkedTickers() {
        ArrayList<String> checked = new ArrayList<>();
        //goes through each checkbox and adds to list if checked
        for (int i = 0; i < checkBoxes.size(); i++) {
            if (checkBoxes.get(i).isSelected()) {
                checked.add(checkBoxes.get(i).getText());
            }
        }
        return checked;
    }

    /**
     * Shows how many stocks are checked on the Stocks button
     */
    private void updateStockButton() {
        stockButton.setText(checkedTickers().size() + " of " + checkBoxes.size() + " selected (click to change)");
    }

    /**
     * Checks or unchecks every stock box.
     *
     * @param checked true to check every box, false to clear them
     */
    private void setAllBoxes(boolean checked) {
        for (int i = 0; i < checkBoxes.size(); i++) {
            checkBoxes.get(i).setSelected(checked);
        }
        //update number of stocks selected
        updateStockButton();
    }

    /**
     * Finds the CSV for the selected timeframe, including the original GUI file.
     */
    private String filePathFor(String timeframe) {

        String filePath = AnalysisConfig.defaultFilePath(timeframe);

        if (timeframe.equals("30Min") && !Files.exists(Paths.get(filePath))
                && Files.exists(Paths.get(ORIGINAL_DATA_FILE))) {

            return ORIGINAL_DATA_FILE;
        }

        return filePath;
    }

    /**
     * Displays the newest date in the currently loaded CSV.
     */
    private void updateDataThrough() {

        Instant latest = null;

        for (ArrayList<PricePoint> prices : allData.values()) {

            if (!prices.isEmpty()) {

                Instant time = prices.get(prices.size() - 1).getTimestamp();

                if (latest == null || time.isAfter(latest)) {
                    latest = time;
                }
            }
        }

        if (latest == null) {
            dataThroughLabel.setText("Loaded data through: N/A");
        } else {
            dataThroughLabel.setText("Loaded data through: " + latest.atZone(MARKET_ZONE).toLocalDate());
        }
    }

    /**
     * Calculates returns for the checked stocks between the two dates
     * using the selected analysis settings.
     *
     * @return each checked stock's returns, or null if the input is invalid
     */
    private HashMap<String, HashMap<Instant, Double>> calculateReturns() {
        Instant startDate;
        Instant endDate;

        try {
            startDate = LocalDate.parse(startField.getText().trim()).atStartOfDay(MARKET_ZONE).toInstant();
            endDate = LocalDate.parse(endField.getText().trim()).atStartOfDay(MARKET_ZONE).toInstant();

        } catch (DateTimeParseException e) {
            showError("Dates must look like 2026-10-01 (year-month-day).");
            return null;
        }

        if (!startDate.isBefore(endDate)) {
            showError("The start date must be before the end date.");
            return null;
        }

        // Read and validate the selected analysis settings.
        AnalysisConfig newConfig;

        try {
            String timeframe = (String) timeframeBox.getSelectedItem();
            int lag = Integer.parseInt(lagField.getText().trim());
            double threshold = Double.parseDouble(thresholdField.getText().trim());
            int minObservations = Integer.parseInt(minObservationsField.getText().trim());
            String filePath = filePathFor(timeframe);

            newConfig = new AnalysisConfig(timeframe, lag, threshold, minObservations, filePath);

            // Only load another CSV if the selected dataset has changed.
            if (!filePath.equals(loadedFile)) {
                allData = DataLoader.loadData(filePath);
                loadedFile = filePath;
                updateDataThrough();
            }

        } catch (IOException e) {
            showError("Could not load the selected CSV. Download it using AlpacaMenu first.\n" + e.getMessage());
            return null;

        } catch (IllegalArgumentException e) {
            showError("Invalid analysis settings: " + e.getMessage());
            return null;
        }

        // Keep only the checked stocks that fall between the two dates
        HashMap<String, ArrayList<PricePoint>> stocksChoosen = new HashMap<>();
        ArrayList<String> checked = checkedTickers();

        //go through each checked stock
        for (int i = 0; i < checked.size(); i++) {
            String ticker = checked.get(i);
            ArrayList<PricePoint> prices = allData.get(ticker);

            // A stock may not exist in every timeframe's CSV.
            if (prices == null) {
                continue;
            }

            ArrayList<PricePoint> kept = new ArrayList<>();

            //keeps the dates that fall within the period
            for (int j = 0; j < prices.size(); j++) {
                Instant time = prices.get(j).getTimestamp();

                if (!time.isBefore(startDate) && time.isBefore(endDate)) {
                    kept.add(prices.get(j));
                }
            }

            //if prices are kept add it to stocksChoosen. This guardrail ensures that theres something from the bars,
            // could be problamatic for stocks who don't have data in the range like Sandisk which IPO'd in 2025
            if (!kept.isEmpty()) {
                stocksChoosen.put(ticker, kept);
            }
        }

        if (stocksChoosen.size() < 2) {
            showError("At least two checked stocks need data between these dates.");
            return null;
        }

        // Use the shared calendar from all stocks, not just the checked ones.
        ArrayList<Instant> newDates = new ArrayList<>();

        if (newConfig.isDaily()) {
            newDates = ReturnCalculator.tradingDates(allData);
        }

        //sends filtered data to the return calculator
        try {

            HashMap<String, HashMap<Instant, Double>> returns =
                    ReturnCalculator.calculateReturns(stocksChoosen, newConfig, newDates);

            int stocksWithReturns = 0;

            for (HashMap<Instant, Double> stockReturns : returns.values()) {
                if (!stockReturns.isEmpty()) {
                    stocksWithReturns++;
                }
            }

            if (stocksWithReturns < 2) {
                showError("At least two checked stocks need usable returns. Check the timeframe and date range.");
                return null;
            }

            config = newConfig;
            dates = newDates;

            return returns;

        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return null;
        }
    }

    /**
     * Builds the influence graph for the checked stocks and date range.
     *
     * @return the graph, or null if the input is invalid
     */
    private InfluenceGraph buildGraph() {
        HashMap<String, HashMap<Instant, Double>> returns = calculateReturns();

        if (returns == null) {
            return null;
        }

        return GraphBuilder.buildGraph(returns, dates, config);
    }

    /**
     * Overview button
     * shows graph statistics and the 10 strongest links.
     */
    private void showOverview() {
        //builds graph of checked stocks
        InfluenceGraph graph = buildGraph();

        if (graph == null) {
            return;
        }

        int stocks = graph.vertexCount();
        //Time range
        String text = "OVERVIEW: " + startField.getText() + " to " + endField.getText() + "\n\n";
        //Graph statistics
        text += "Stocks (vertices): " + stocks + "\n";
        text += "Possible directional pairs: " + stocks * (stocks - 1) + "\n";
        text += "Influence links (edges): " + graph.edgeCount() + "\n";
        text += analysisSettings() + "\n";

        //sorts edges by weight
        ArrayList<Edge> edges = graph.getAllEdges();
        edges.sort((a, b) -> Double.compare(b.getWeight(), a.getWeight()));

        text += "Strongest Links: (leader -> follower at " + config.lagDescription() + " lag)\n";

        //prints the strongest links
        //min makes it either 10 or if its smaller
        for (int i = 0; i < Math.min(10, edges.size()); i++) {
            text += (i + 1) + "- " + edges.get(i) + "\n";
        }

        if (edges.isEmpty()) {
            text += "None. Try a longer date range, shorter lag, or review the threshold and minimum observations.\n";
        }

        output.setText(text);
    }

    /**
     * Rankings button: shows both influence rankings side by side.
     */
    private void showRankings() {
        InfluenceGraph graph = buildGraph();

        if (graph == null) {
            return;
        }

        // Calculate influence rankings
        Map<String, Double> direct = InfluenceRanking.weightedOutDegree(graph);
        Map<String, Double> network = InfluenceRanking.reversedPageRank(graph);
        ArrayList<String> directOrder = InfluenceRanking.rankStocks(direct);
        ArrayList<String> networkOrder = InfluenceRanking.rankStocks(network);

        String text = "RANKINGS: " + startField.getText() + " to " + endField.getText() + "\n";
        text += analysisSettings() + "\n";
        text += "Direct = weighted out-degree. Network = reversed PageRank.\n\n";
        text += "Rank\tDirect\t\t\tNetwork\n";

        for (int i = 0; i < directOrder.size(); i++) {
            int rank = i + 1;

            // direct influence
            String directStock = directOrder.get(i);
            String directScore = String.format("%.4f", direct.get(directStock));

            //network influence
            String networkStock = networkOrder.get(i);
            String networkScore = String.format("%.4f", network.get(networkStock));

            text += rank + "\t" + directStock + "\t" + directScore + "\t\t" + networkStock + "\t" + networkScore + "\n";
        }

        output.setText(text);
    }

    /**
     * Stock profile button asks for a stock, then shows its links and both ranks
     * and its top 5 followers and leaders.
     */
    private void showProfile() {
        //chooses the stock to profile
        String ticker = pickStock();

        if (ticker == null) {
            return;
        }

        InfluenceGraph graph = buildGraph();

        if (graph == null) {
            return;
        }

        if (!graph.hasVertex(ticker)) {
            showError(ticker + " has no data between these dates.");
            return;
        }

        // influence rankings
        Map<String, Double> direct = InfluenceRanking.weightedOutDegree(graph);
        Map<String, Double> network = InfluenceRanking.reversedPageRank(graph);
        ArrayList<String> directOrder = InfluenceRanking.rankStocks(direct);
        ArrayList<String> networkOrder = InfluenceRanking.rankStocks(network);

        StockAnalyzer analyzer = new StockAnalyzer(graph);
        ArrayList<Edge> followers = analyzer.topFollowers(ticker, TOP_K);
        ArrayList<Edge> leaders = analyzer.topLeaders(ticker, TOP_K);

        // followers and leaders
        String text = "STOCK PROFILE: " + ticker + "\n\n";
        text += analysisSettings() + "\n";
        text += "Leads (outgoing links): " + graph.outDegree(ticker) + "\n";
        text += "Led by (incoming links): " + graph.inDegree(ticker) + "\n";

        //rounds 4 decimal places
        text += String.format("Direct influence:  %.4f (rank %d)%n", direct.get(ticker), directOrder.indexOf(ticker) + 1);
        text += String.format("Network influence: %.4f (rank %d)%n", network.get(ticker), networkOrder.indexOf(ticker) + 1);

        text += "\nTOP " + TOP_K + " FOLLOWERS (stocks " + ticker + " leads)\n";

        //show followers and leaders
        for (int i = 0; i < followers.size(); i++) {
            text += (i + 1) + "- " + followers.get(i) + "\n";
        }

        //if there are no followers
        if (followers.isEmpty()) {
            text += "None at or above the threshold.\n";
        }

        text += "\nTOP " + TOP_K + " LEADERS (stocks that lead " + ticker + ")\n";

        for (int i = 0; i < leaders.size(); i++) {
            text += (i + 1) + "- " + leaders.get(i) + "\n";
        }

        //if there are no leaders
        if (leaders.isEmpty()) {
            text += "None at or above the threshold.\n";
        }

        output.setText(text);
    }

    /**
     * Describes the analysis settings used for the displayed results.
     */
    private String analysisSettings() {

        return "Timeframe: " + config.getTimeframe() + "\n"
                + "Lag: " + config.lagDescription() + "\n"
                + "Correlation threshold: " + config.getThreshold() + "\n"
                + "Minimum observations: " + config.getMinObservations() + "\n";
    }

    /**
     * Asks the user to pick one of the checked stocks from a dropdown in a small pop-up.
     * Helper function for stock profile
     * @return the chosen ticker, or null if the user cancelled or no stocks are checked
     */
    private String pickStock() {
        //pulls current checked stock tickers
        ArrayList<String> pickedStocks = checkedTickers();

        if (pickedStocks.isEmpty()) {
            showError("Check at least one stock in the Stocks dropdown.");
            return null;
        }

        //creates a popup with a dropdown of checked stocks
        JComboBox<String> dropdown = new JComboBox<>(pickedStocks.toArray(new String[0]));
        Object[] contents = {"Pick a stock:", dropdown};
        int answer = JOptionPane.showConfirmDialog(frame, contents, "Stock profile",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (answer != JOptionPane.OK_OPTION) {
            return null;
        }

        return (String) dropdown.getSelectedItem();
    }

    /**
     * Shows an error message in a pop-up.
     * @param message the error to show
     */
    private void showError(String message) {
        JOptionPane.showMessageDialog(frame, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Run GUI
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                new semiGUI();
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null, "Could not load the initial CSV: " + e.getMessage());
            }
        });
    }
}