
import java.io.IOException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;

/**
 * Interactive command-line interface for the
 * stock influence analyzer.
 */
public class Main {

    private final HashMap<String, HashMap<Instant, Double>> returns;
    private double threshold = GraphBuilder.DEFAULT;
    private InfluenceGraph graph;
    private StockAnalyzer analyzer;

    /**
     * Loads the CSV and constructs the initial influence graph.
     */
    public Main(String filePath) throws IOException {
        returns = ReturnCalculator.calculateReturns(DataLoader.loadData(filePath));
        rebuildGraph(threshold);
    }

    /**
     * Rebuilds the graph using a new correlation threshold.
     */
    private void rebuildGraph(double newThreshold) {

        InfluenceGraph newGraph = GraphBuilder.buildGraph(returns, newThreshold);
        graph = newGraph;
        analyzer = new StockAnalyzer(graph);
        threshold = newThreshold;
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
                    System.out.print("New threshold (0 < threshold <= 1): ");
                    double newThreshold = Double.parseDouble(input.nextLine().trim());
                    rebuildGraph(newThreshold);
                    System.out.println("Graph rebuilt. Edges: " + graph.edgeCount());
                } else if (choice.equals("9")) {
                    System.out.println("Goodbye!");
                    return;
                } else {
                    System.out.println("Invalid menu option.");
                }
            } catch (IllegalArgumentException e) {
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
        System.out.println("8. Change correlation threshold");
        System.out.println("9. Exit");
        System.out.print("Select an option: ");
    }

    /**
     * Displays general information about the graph.
     */
    private void printStatistics() {
        int vertices = graph.vertexCount();
        long pairs = (long) vertices * (vertices - 1);
        System.out.println("\nGRAPH STATISTICS");
        System.out.println("Stocks: " + vertices);
        System.out.println("Possible directional pairs: " + pairs);
        System.out.println("Edges: " + graph.edgeCount());
        System.out.println("Threshold: " + threshold);
        System.out.println("Lag: 30 minutes");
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
            printEdges("TOP FOLLOWERS OF " + ticker,analyzer.topFollowers(ticker, k));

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
        System.out.printf("Reversed PageRank: %.6f (rank %d)%n", network.get(ticker),networkRank);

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

        System.out.println("\n30-MINUTE LEAD-LAG COMPARISON");
        printCorrelation(first, second);
        printCorrelation(second, first);
    }

    /**
     * Displays the correlation between two stocks,
     * including relationships excluded from the graph.
     */
    private void printCorrelation(String source, String target) {

        CorrelationCalculator.CorrelationResult result = CorrelationCalculator.calculateCorrelation(returns.get(source), returns.get(target));

        if (result.isValid()) {
            System.out.printf("%s -> %s: %.4f (n=%d, %s)%n", source, target, result.getCorrelation(), result.getObservations(),
            graph.hasEdge(source, target) ? "in graph" : "not in graph");

        } else {
            System.out.printf("%s -> %s: undefined (n=%d)%n", source, target, result.getObservations());
        }
    }

    /**
     * Starts the application using the default dataset
     * or an optional CSV file path.
     */
    public static void main(String[] args) {

        String filePath = args.length > 0 ? args[0] : "data/semiconductor_prices.csv";
        try {
            Main application = new Main(filePath);
            application.run();

        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Could not start analyzer: " + e.getMessage());
        }
    }
}