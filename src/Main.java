import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;

/**
 * Interactive command-line interface for the
 * stock influence analyzer.
 * Supports customizable timeframes, lead-lag periods,
 * correlation thresholds and minimum observations.
 */
public class Main {

    private HashMap<String, HashMap<Instant, Double>> returns;
    private ArrayList<Instant> dates;
    private AnalysisConfig config;
    private InfluenceGraph graph;
    private StockAnalyzer analyzer;

    /**
     * Loads the CSV and constructs the initial influence graph
     * using the default 30-minute timeframe.
     */
    public Main(String filePath) throws IOException {
        this(new AnalysisConfig("30Min", 1, GraphBuilder.DEFAULT, 30, filePath));
    }

    /**
     * Loads the CSV and constructs the initial influence graph
     * using the selected analysis configuration.
     */
    public Main(AnalysisConfig config) throws IOException {
        rebuildGraph(config);
    }

    /**
     * Rebuilds the graph using a new analysis configuration.
     * Historical returns are only recalculated if the timeframe
     * or CSV file changes.
     */
    private void rebuildGraph(AnalysisConfig newConfig) throws IOException {

        HashMap<String, HashMap<Instant, Double>> newReturns = returns;
        ArrayList<Instant> newDates = dates;

        // NEW: Reload historical data if the timeframe or CSV path changes.
        if (config == null
                || !config.getTimeframe().equals(newConfig.getTimeframe())
                || !config.getFilePath().equals(newConfig.getFilePath())) {

            HashMap<String, ArrayList<PricePoint>> stockData =
                    DataLoader.loadData(newConfig.getFilePath());

            newDates = new ArrayList<>();

            // Create the shared trading calendar for daily data.
            if (newConfig.isDaily()) {
                newDates = ReturnCalculator.tradingDates(stockData);
            }

            newReturns = ReturnCalculator.calculateReturns(stockData, newConfig, newDates);
        }

        // Make sure the selected dataset contains usable returns.
        int totalReturns = 0;

        for (String ticker : newReturns.keySet()) {
            totalReturns += newReturns.get(ticker).size();
        }

        if (totalReturns == 0) {
            throw new IllegalArgumentException(
                    "No returns calculated. Check the selected CSV and timeframe.");
        }

        InfluenceGraph newGraph = GraphBuilder.buildGraph(newReturns, newDates, newConfig);

        // Only update the current analysis after successfully constructing the graph.
        returns = newReturns;
        dates = newDates;
        graph = newGraph;
        analyzer = new StockAnalyzer(graph);
        config = newConfig;

        if (graph.edgeCount() == 0) {
            System.out.println("Warning: No qualifying relationships found.");
            System.out.println("Try a shorter lag or review the threshold and minimum observations.");
        }
    }

    /**
     * Displays the menu and processes user input
     * until the user exits.
     */
    public void run() {

        Scanner input = new Scanner(System.in);

        while (true) {
            printMenu();

            if (!input.hasNextLine()) {
                return;
            }

            String choice = input.nextLine().trim();

            try {
                if (choice.equals("1")) {
                    printStatistics();
                } else if (choice.equals("2")) {
                    printRanking("WEIGHTED OUT-DEGREE", InfluenceRanking.weightedOutDegree(graph));
                } else if (choice.equals("3")) {
                    printRanking("REVERSED WEIGHTED PAGERANK", InfluenceRanking.reversedPageRank(graph));
                } else if (choice.equals("4")) {
                    queryEdges(input, true);
                } else if (choice.equals("5")) {
                    queryEdges(input, false);
                } else if (choice.equals("6")) {
                    String ticker = readTicker(input, "Enter ticker: ");
                    printProfile(ticker);
                } else if (choice.equals("7")) {
                    compareStocks(input);
                } else if (choice.equals("8")) {

                    // NEW: Allows the user to change the analysis settings.
                    changeSettings(input);

                } else if (choice.equals("9")) {

                    // NEW: Compare correlations across different lag periods.
                    System.out.print("Maximum lag in periods (1-30): ");
                    int maxLag = Integer.parseInt(input.nextLine().trim());

                    LagAnalyzer.compareLags(returns, dates, config, maxLag);

                } else if (choice.equals("10")) {
                    System.out.println("Goodbye!");
                    return;
                } else {
                    System.out.println("Invalid menu option.");
                }
            } catch (IOException | IllegalArgumentException e) {
                System.out.println("Error: " + e.getMessage());
            } catch (java.util.NoSuchElementException e) {
                return;
            }
        }
    }

    /**
     * Prints the application's main menu.
     */
    private void printMenu() {
        System.out.println("\n--- SEMICONDUCTOR INFLUENCE ANALYZER ---");
        System.out.println("1. Graph statistics");
        System.out.println("2. Weighted out-degree rankings");
        System.out.println("3. Reversed PageRank rankings");
        System.out.println("4. Top K followers");
        System.out.println("5. Top K leaders");
        System.out.println("6. Individual stock profile");
        System.out.println("7. Compare two stocks");
        System.out.println("8. Change analysis settings");
        System.out.println("9. Compare different lags");
        System.out.println("10. Exit");

        // NEW: Display the currently selected analysis settings.
        System.out.println("\nCURRENT ANALYSIS SETTINGS");
        System.out.println("Timeframe: " + config.getTimeframe());
        System.out.println("Lag: " + config.lagDescription());
        System.out.println("Threshold: " + config.getThreshold());
        System.out.println("Minimum observations: " + config.getMinObservations());

        System.out.print("\nSelect an option: ");
    }

    /**
     * Allows the user to change the timeframe, lag,
     * correlation threshold and minimum observations.
     */
    private void changeSettings(Scanner input) throws IOException {

        System.out.println("\nCHANGE ANALYSIS SETTINGS");
        System.out.println("Press Enter to keep the displayed value.");

        System.out.println("\nAvailable timeframes:");
        System.out.println("30Min - 30 minutes");
        System.out.println("1Hour - 1 hour");
        System.out.println("4Hour - 4 hours");
        System.out.println("1Day  - 1 trading day");

        String timeframe = readSetting(input, "Timeframe", config.getTimeframe());

        // Validate the selected timeframe.
        AnalysisConfig.intervalMinutes(timeframe);

        String defaultPath;

        if (timeframe.equals(config.getTimeframe())) {
            defaultPath = config.getFilePath();
        } else {
            defaultPath = AnalysisConfig.defaultFilePath(timeframe);
        }

        String filePath = readSetting(input, "CSV file", defaultPath);

        int lagPeriods = Integer.parseInt(
                readSetting(input, "Lag periods", String.valueOf(config.getLagPeriods())));

        double threshold = Double.parseDouble(
                readSetting(input, "Threshold (0 < threshold <= 1)", String.valueOf(config.getThreshold())));

        int minObservations = Integer.parseInt(
                readSetting(input, "Minimum observations", String.valueOf(config.getMinObservations())));

        AnalysisConfig newConfig = new AnalysisConfig(
                timeframe, lagPeriods, threshold, minObservations, filePath);

        System.out.println("\nRebuilding influence graph...");

        rebuildGraph(newConfig);

        System.out.println("Graph rebuilt. Edges: " + graph.edgeCount());
    }

    /**
     * Reads a new setting from the user.
     * If the user presses Enter, the default value is retained.
     */
    private String readSetting(Scanner input, String prompt, String defaultValue) {

        System.out.print(prompt + " [" + defaultValue + "]: ");

        String value = input.nextLine().trim();

        if (value.isEmpty()) {
            return defaultValue;
        }

        return value;
    }

    /**
     * Displays general information about the graph.
     */
    private void printStatistics() {
        int vertices = graph.vertexCount();
        long pairs = (long) vertices * (vertices - 1);

        int totalReturns = 0;

        for (String ticker : returns.keySet()) {
            totalReturns += returns.get(ticker).size();
        }

        System.out.println("\nGRAPH STATISTICS");
        System.out.println("Stocks: " + vertices);
        System.out.println("Possible directional pairs: " + pairs);
        System.out.println("Edges: " + graph.edgeCount());
        System.out.println("Total returns: " + totalReturns);
        System.out.println("Dataset: " + config.getFilePath());
        System.out.println("Timeframe: " + config.getTimeframe());
        System.out.println("Threshold: " + config.getThreshold());
        System.out.println("Lag: " + config.lagDescription());
        System.out.println("Minimum observations: " + config.getMinObservations());
        System.out.println("Tickers: " + graph.getVertices());
    }

    /**
     * Displays influence rankings in descending order.
     */
    private void printRanking(String title, Map<String, Double> scores) {

        System.out.println("\n" + title);
        System.out.printf("%-6s %-8s %12s%n", "Rank", "Ticker", "Score");
        List<String> ranked = InfluenceRanking.rankStocks(scores);

        for (int i = 0; i < ranked.size(); i++) {
            String ticker = ranked.get(i);
            System.out.printf("%-6d %-8s %12.6f%n", i + 1, ticker, scores.get(ticker));
        }
    }

    /**
     * Reads and validates a stock ticker.
     */
    private String readTicker(Scanner input, String prompt) {

        System.out.print(prompt);
        String ticker = input.nextLine().trim().toUpperCase(Locale.ROOT);

        if (!graph.hasVertex(ticker)) {
            throw new IllegalArgumentException("Unknown ticker: " + ticker);
        }
        return ticker;
    }

    /**
     * Retrieves either the strongest leaders or followers
     * of a selected stock.
     */
    private void queryEdges(Scanner input, boolean followers) {

        String ticker = readTicker(input, "Enter ticker: ");
        System.out.print("Enter K: ");
        int k = Integer.parseInt(input.nextLine().trim());

        if (followers) {
            printEdges("TOP FOLLOWERS OF " + ticker, analyzer.topFollowers(ticker, k));

        } else {
            printEdges("TOP LEADERS OF " + ticker, analyzer.topLeaders(ticker, k));
        }
    }

    /**
     * Displays a list of stock relationships.
     */
    private void printEdges(String title, List<Edge> edges) {

        System.out.println("\n" + title);
        if (edges.isEmpty()) {
            System.out.println("No qualifying relationships found.");
            return;
        }

        for (int i = 0; i < edges.size(); i++) {
            System.out.println((i + 1) + ". " + edges.get(i));
        }
    }

    /**
     * Displays a comprehensive influence profile
     * for an individual stock.
     */
    private void printProfile(String ticker) {

        Map<String, Double> direct = InfluenceRanking.weightedOutDegree(graph);
        Map<String, Double> network = InfluenceRanking.reversedPageRank(graph);
        int directRank = InfluenceRanking.rankStocks(direct).indexOf(ticker) + 1;
        int networkRank = InfluenceRanking.rankStocks(network).indexOf(ticker) + 1;

        System.out.println("\nSTOCK PROFILE: " + ticker);
        System.out.println("Outgoing edges: " + graph.outDegree(ticker));
        System.out.println("Incoming edges: " + graph.inDegree(ticker));
        System.out.printf("Weighted out-degree: %.6f (rank %d)%n", direct.get(ticker), directRank);
        System.out.printf("Reversed PageRank: %.6f (rank %d)%n", network.get(ticker), networkRank);

        printEdges("TOP 5 FOLLOWERS", analyzer.topFollowers(ticker, 5));
        printEdges("TOP 5 LEADERS", analyzer.topLeaders(ticker, 5));
    }

    /**
     * Compares the directional relationships between
     * two different stocks.
     */
    private void compareStocks(Scanner input) {

        String first = readTicker(input, "Enter first ticker: ");
        String second = readTicker(input, "Enter second ticker: ");

        if (first.equals(second)) {
            throw new IllegalArgumentException("Choose two different stocks.");
        }

        // NEW: Display the selected timeframe and lag instead of a hardcoded value.
        System.out.println("\nLEAD-LAG COMPARISON");
        System.out.println("Timeframe: " + config.getTimeframe());
        System.out.println("Lag: " + config.lagDescription());

        printCorrelation(first, second);
        printCorrelation(second, first);
    }

    /**
     * Displays the correlation between two stocks,
     * including relationships excluded from the graph.
     */
    private void printCorrelation(String source, String target) {

        // NEW: Calculate the correlation using the current analysis settings.
        CorrelationCalculator.CorrelationResult result =
                CorrelationCalculator.calculateCorrelation(returns.get(source), returns.get(target), dates, config);

        if (result.isValid()) {
            System.out.printf("%s -> %s: %.4f (n=%d, %s)%n", source, target, result.getCorrelation(), result.getObservations(),
                    graph.hasEdge(source, target) ? "in graph" : "not in graph");

        } else {
            System.out.printf("%s -> %s: undefined (n=%d)%n", source, target, result.getObservations());
        }
    }

    /**
     * Starts the application using the default dataset
     * or optional command-line analysis settings.
     */
    public static void main(String[] args) {

        try {

            String timeframe = "30Min";
            int lagPeriods = 1;
            double threshold = GraphBuilder.DEFAULT;
            int minObservations = 30;

            if (args.length > 1) {
                timeframe = args[1];
            }

            String filePath = AnalysisConfig.defaultFilePath(timeframe);

            if (args.length > 0) {
                filePath = args[0];
            }

            if (args.length > 2) {
                lagPeriods = Integer.parseInt(args[2]);
            }

            if (args.length > 3) {
                threshold = Double.parseDouble(args[3]);
            }

            if (args.length > 4) {
                minObservations = Integer.parseInt(args[4]);
            }

            AnalysisConfig config = new AnalysisConfig(
                    timeframe, lagPeriods, threshold, minObservations, filePath);

            Main application = new Main(config);
            application.run();

        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Could not start analyzer: " + e.getMessage());
        }
    }
}