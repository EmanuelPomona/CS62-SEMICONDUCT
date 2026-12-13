
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;

/**
 * 
 * GraphBuilder class creates the directed weighted graph using historical stock returns. 
 * It traverses every possible ordered pair of stocks and uses the CorrelationCalculator class to
 * calculate their lead-lag correlations based on the selected timeframe and lag. If a correlation meets the selected threshold,
 * then it creates an edge and adds it to the influence graph. All stocks are included as vertices,
 * regardless of their relationships.
 * 
 * The class supports 30-minute, 1-hour, 4-hour and daily timeframes.
 */
public class GraphBuilder {

    public static final double DEFAULT = 0.03;

    /**
     * Builds an influence graph using the default 30-minute timeframe and lag.
     * This method is retained so that existing classes can still use it.
     *
     * @param returns historical stock returns organized by ticker
     * @param threshold minimum correlation required to create an edge
     * @return the directed weighted influence graph
     */
    public static InfluenceGraph buildGraph (HashMap<String, HashMap<Instant, Double>> returns, double threshold) {

        AnalysisConfig config = new AnalysisConfig("30Min", 1, threshold, 30, "data/semiconductor_prices.csv");

        return buildGraph(returns, new ArrayList<Instant>(), config);
    }

    /**
     * Builds an influence graph using the selected analysis configuration.
     *
     * @param returns historical stock returns organized by ticker
     * @param dates the chronological list of trading dates for daily data
     * @param config the selected analysis configuration
     * @return the directed weighted influence graph
     */
    public static InfluenceGraph buildGraph (HashMap<String, HashMap<Instant, Double>> returns, ArrayList<Instant> dates, AnalysisConfig config) {

        // NEW: Retrieve the threshold from the selected configuration.
        double threshold = config.getThreshold();

        if (!Double.isFinite(threshold) || threshold <= 0 || threshold > 1) {
            throw new IllegalArgumentException("Threshold must be in (0, 1].");
        }

        InfluenceGraph graph = new InfluenceGraph();

        for (String ticker : returns.keySet()) {
            graph.addVertex(ticker);
        }

        ArrayList <String> tickers = graph.getVertices();

        for (String source : tickers) {
            for (String target : tickers) {
                if (source.equals(target)) {
                    continue;
                }

                // NEW: Pass the trading dates and configuration to CorrelationCalculator.
                CorrelationCalculator.CorrelationResult result = CorrelationCalculator.calculateCorrelation(returns.get(source), returns.get(target), dates, config);

                if (result.isValid() && result.getCorrelation() >= threshold) {
                    Edge edge = new Edge(source, target, result.getCorrelation(), result.getObservations());
                    graph.addEdge(edge);
                }
            }
        }

        return graph;

    }

    public static void main(String[] args) throws IOException {

        double threshold = DEFAULT;

        // NEW: Default timeframe and lag.
        String timeframe = "30Min";
        int lagPeriods = 1;

        if (args.length > 0) {
            threshold = Double.parseDouble(args[0]);
        }

        // NEW: Allows the user to select a different timeframe.
        if (args.length > 1) {
            timeframe = args[1];
        }

        // NEW: Allows the user to select a different lag.
        if (args.length > 2) {
            lagPeriods = Integer.parseInt(args[2]);
        }

        String filePath = AnalysisConfig.defaultFilePath(timeframe);

        if (args.length > 3) {
            filePath = args[3];
        }

        // NEW: Create the analysis configuration.
        AnalysisConfig config = new AnalysisConfig(timeframe, lagPeriods, threshold, 30, filePath);

        HashMap<String, ArrayList<PricePoint>> stockData = DataLoader.loadData(filePath);

        ArrayList<Instant> dates = new ArrayList<>();

        // NEW: Create the shared trading calendar for daily data.
        if (config.isDaily()) {
            dates = ReturnCalculator.tradingDates(stockData);
        }

        HashMap<String, HashMap<Instant, Double>> returns = ReturnCalculator.calculateReturns(stockData, config, dates);

        InfluenceGraph graph = buildGraph(returns, dates, config);

        System.out.println("INFLUENCE GRAPH CONSTRUCTION COMPLETE");
        System.out.println("Timeframe: " + timeframe);
        System.out.println("Lag: " + config.lagDescription());
        System.out.println("Minimum observations: " + config.getMinObservations());
        System.out.printf("Correlation threshold: %.4f%n", threshold);
        System.out.println("Vertices: " + graph.vertexCount());
        System.out.println("Directional pairs evaluated: " + (long) graph.vertexCount() * (graph.vertexCount() - 1));
        System.out.println("Edges: " + graph.edgeCount());

        ArrayList<Edge> edges = graph.getAllEdges();

        edges.sort(Comparator.comparingDouble(Edge::getWeight).reversed());

        System.out.println("\nTop 10 strongest edges:");

        for (int i = 0; i < Math.min(10, edges.size()); i++) {
            System.out.println(edges.get(i));
        }
    }
}