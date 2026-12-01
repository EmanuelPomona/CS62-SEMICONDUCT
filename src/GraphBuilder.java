import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;

/**
 * 
 * GraphBuilder class creates the directed weighted graph using historical stock returns. 
 * It traverses every possible ordered pair of stocks and uses the correlationcalculator class to
 * calculate their 30-minute lead-lag correlations. If a correlation meets the threshold of 0.03, 
 * then it creates and edge and adds it to the influence graph. All stocks are included as verticies,
 * regardless of their relationshps.
 */
public class GraphBuilder {

    public static final double DEFAULT = 0.03;

    public static InfluenceGraph buildGraph (HashMap<String, HashMap<Instant, Double>> returns, double threshold) {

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

                CorrelationCalculator.CorrelationResult result = CorrelationCalculator.calculateCorrelation(returns.get(source), returns.get(target));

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

        if (args.length > 0) {
            threshold = Double.parseDouble(args[0]);
        }

        HashMap<String, ArrayList<PricePoint>> stockData = DataLoader.loadData("data/semiconductor_prices.csv");
        HashMap<String, HashMap<Instant, Double>> returns = ReturnCalculator.calculateReturns(stockData);

        InfluenceGraph graph = buildGraph(returns, threshold);

        System.out.println("INFLUENCE GRAPH CONSTRUCTION COMPLETE");
        System.out.printf("Correlation threshold: %.4f%n", threshold);
        System.out.println("Vertices: " + graph.vertexCount());
        System.out.println("Directional pairs evaluated: " + graph.vertexCount() * (graph.vertexCount() - 1));
        System.out.println("Edges: " + graph.edgeCount());

        ArrayList<Edge> edges = graph.getAllEdges();

        edges.sort(Comparator.comparingDouble(Edge::getWeight).reversed());

        System.out.println("\nTop 10 strongest edges:");

        for (int i = 0; i < Math.min(10, edges.size()); i++) {
            System.out.println(edges.get(i));
        }
    }
}

