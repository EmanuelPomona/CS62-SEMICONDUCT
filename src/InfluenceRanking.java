import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;


public class InfluenceRanking {

    private static final double DAMPING = 0.85;
    private static final double TOLERANCE = 1e-10;
    private static final int MAX_ITERATIONS = 200;

    public static HashMap<String, Double> weightedOutDegree (InfluenceGraph graph) {
        HashMap <String, Double> scores = new HashMap<>();

        for (String ticker : graph.getVertices()) {
            double total = 0;

            for (Edge edge : graph.getOutgoingEdges(ticker)) {
                total += checkWeight(edge);
            }

            scores.put(ticker, total);
        }
        return scores;
    }

    public static HashMap<String, Double> reversedPageRank(InfluenceGraph graph) {
        ArrayList<String> tickers = graph.getVertices();

        int n = tickers.size();

        HashMap<String, Double> scores = new HashMap<>();

        if (n == 0) {
            return scores;
        }

        HashMap<String, Double> incomingWeights = new HashMap<>();

        for (String ticker : tickers) {
            scores.put(tickers, 1.0 / n);
            double total = 0;

            for (Edge edge : graph.getIncomingEdges(ticker)) {
                total += checkedWeight(edge);
            }
            incomingWeights.put(ticker, total);
        }

        for (int i = 0; i < MAX_ITERATIONS; i++) {
            double danglingMass = 0;

            for (String ticker : tickers) {
                if (incomingWeights.get(ticker) == 0) {
                    danglingMass += scores.get(tickers);
                }
            }

            
        }
    }
    
}
