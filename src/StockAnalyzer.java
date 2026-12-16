import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * StockAnalyzer class analyzes an individual stock within
 * the directed weighted influence graph.
 * 
 * Make finding the strongest leader and followers for a selected stock easier by using PriorityQueue.
 * 
 * @author Emanuel, Javi, Andy
 * @version 1.00
 */
public class StockAnalyzer {

    private final InfluenceGraph graph;

    /**
     * Creates a StockAnalyzer using an existing influence graph.
     *
     * @param graph the directed weighted influence graph
     */
    public StockAnalyzer(InfluenceGraph graph) {
        if (graph == null) {
            throw new IllegalArgumentException("Graph cannot be null.");
        }
        this.graph = graph;
    }

    /**
     * Retrieves the K strongest followers of a stock.
     *
     * @param ticker the ticker of the selected stock
     * @param k maximum number of followers to retrieve
     * @return followers sorted by descending correlation
     */
    public ArrayList<Edge> topFollowers(String ticker, int k) {
        validateInput(ticker, k);
        return topKEdges(graph.getOutgoingEdges(ticker), k);
    }

    /**
     * Retrieves the K strongest leaders of a stock.
     *
     * @param ticker the ticker of the following stock
     * @param k maximum number of leaders to retrieve
     * @return leaders sorted by descending correlation
     */
    public ArrayList<Edge> topLeaders(String ticker, int k) {
        validateInput(ticker, k);
        return topKEdges(graph.getIncomingEdges(ticker), k);
    }

    /**
     * Retrieves the K strongest edges using a min-heap.
     *
     * @param edges the list of edges to examine
     * @param k maximum number of edges to retrieve
     * @return the strongest edges in descending order
     */
    private ArrayList<Edge> topKEdges(List<Edge> edges, int k) {
        // Sort strongest correlations first then break ties in alaphabetical order.
        Comparator<Edge> rankingOrder = Comparator.comparingDouble(Edge::getWeight).reversed().thenComparing(Edge::getSource).thenComparing(Edge::getDestination);
        PriorityQueue<Edge> heap = new PriorityQueue<>(rankingOrder.reversed());
        for (Edge edge : edges) {
            heap.offer(edge);
            if (heap.size() > k) {
                heap.poll();
            }
        }

        ArrayList<Edge> result = new ArrayList<>(heap);
        // Sort the results from strongest to weakest.
        result.sort(rankingOrder);
        return result;
    }

    /**
     * Validates the ticker and requested number of results.
     *
     * @param ticker the stock ticker
     * @param k the requested number of relationships
     */
    private void validateInput(String ticker, int k) {

        if (ticker == null || ticker.isEmpty()) {
            throw new IllegalArgumentException("Ticker cannot be null or empty.");
        }
        if (!graph.hasVertex(ticker)) {
            throw new IllegalArgumentException("Unknown ticker: " + ticker);
        }
        if (k <= 0) {
            throw new IllegalArgumentException("K must be greater than zero.");
        }
    }

    /**
     * Displays a list of stock relationships.
     *
     * @param title the heading of the output
     * @param edges the relationships to display
     */
    private static void printEdges(String title, List<Edge> edges) {
        System.out.println("\n" + title);
        if (edges.isEmpty()) {
            System.out.println("No qualifying relationships found.");
            return;
        }
        System.out.printf("%-6s %-8s %-8s %12s %14s%n","Rank", "Source", "Target","Correlation", "Observations");
        for (int i = 0; i < edges.size(); i++) {
            Edge edge = edges.get(i);
            System.out.printf("%-6d %-8s %-8s %12.4f %14d%n",i + 1,edge.getSource(),edge.getDestination(),edge.getWeight(),edge.getObservations());
        }
    }

    /**
     * Tests the StockAnalyzer using historical semiconductor
     * stock prices.
     *
     * @param args optional ticker and K command-line arguments
     * @throws IOException if the historical data cannot be read
     */
    public static void main(String[] args) throws IOException {
        String ticker = "NVDA";
        int k = 5;
        // user specify a ticker and K.
        if (args.length > 0) {
            ticker = args[0].trim().toUpperCase();
        }
        if (args.length > 1) {
            k = Integer.parseInt(args[1]);
        }
        InfluenceGraph graph = GraphBuilder.buildGraph(ReturnCalculator.calculateReturns(DataLoader.loadData("data/semiconductor_prices_30Min.csv")),GraphBuilder.DEFAULT);
        StockAnalyzer analyzer = new StockAnalyzer(graph);
        System.out.println("Selected stock: " + ticker);
        // strongest followers.
        printEdges("TOP " + k + " FOLLOWERS OF " + ticker, analyzer.topFollowers(ticker, k));
        // strongest leaders.
        printEdges("TOP " + k + " LEADERS OF " + ticker,analyzer.topLeaders(ticker, k));
    }
}