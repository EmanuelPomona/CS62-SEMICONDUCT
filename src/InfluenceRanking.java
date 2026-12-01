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
                total += checkedWeight(edge);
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
            scores.put(ticker, 1.0 / n);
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
                    danglingMass += scores.get(ticker);
                }
            }

            double base = (1 - DAMPING) / n + DAMPING * danglingMass / n;
            HashMap<String, Double> nextScores = new HashMap<>();

            for (String ticker : tickers) {
                nextScores.put(ticker, base);
            }

            for (String ticker : tickers) {
                double total = incomingWeights.get(ticker);

                if (total == 0) {
                    continue;
                }

                for (Edge edge : graph.getIncomingEdges(ticker)) {
                    String leader = edge.getSource();
                    double contribution = DAMPING * scores.get(ticker) * edge.getWeight() / total;
                    nextScores.put(leader, nextScores.get(leader) + contribution);
                }
            }

            // Measure score change
            double difference = 0;

            for (String ticker : tickers) {
                difference += Math.abs(nextScores.get(ticker) - scores.get(ticker));
            }

            scores = nextScores;

            // Stop if score is stable
            if (difference < TOLERANCE) {
                break;
            }
        }
        return scores;
    }

    public static ArrayList<String> rankStocks(Map<String, Double> scores) {

        ArrayList<String> tickers = new ArrayList<>(scores.keySet());

        tickers.sort((a, b) -> {

            int comparison = Double.compare(scores.get(b), scores.get(a));

            return comparison != 0 ? comparison : a.compareTo(b);
        });
        return tickers;
    }


    private static double checkedWeight(Edge edge) {

        double weight = edge.getWeight();

        if (!Double.isFinite(weight) || weight <= 0 || weight > 1) {
            throw new IllegalArgumentException("Expected edge weight in (0, 1].");
        }
        return weight;
    }


    public static void main(String[] args) throws IOException {

        HashMap<String, HashMap<Instant, Double>> returns = ReturnCalculator.calculateReturns(DataLoader.loadData("data/semiconductor_prices.csv"));

        InfluenceGraph graph = GraphBuilder.buildGraph(returns, GraphBuilder.DEFAULT);

        printRanking("WEIGHTED OUT-DEGREE", weightedOutDegree(graph));
        printRanking("REVERSED WEIGHTED PAGERANK", reversedPageRank(graph));
    }


    private static void printRanking(String title, Map<String, Double> scores) {

        System.out.println("\n" + title);
        System.out.printf("%-6s %-8s %12s%n", "Rank", "Ticker", "Score");

        ArrayList<String> tickers = rankStocks(scores);

        for (int i = 0; i < tickers.size(); i++) {
            String ticker = tickers.get(i);
            System.out.printf("%-6d %-8s %12.6f%n", i + 1, ticker, scores.get(ticker));
        }
    }
}