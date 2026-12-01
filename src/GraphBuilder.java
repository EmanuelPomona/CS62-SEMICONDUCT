import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;

public class GraphBuilder {

    public static final double DEFAULT = 0.10;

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
    }



}

