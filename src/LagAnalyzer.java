import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;

/**
 * 
 * LagAnalyzer class compares lead-lag correlations across different lag periods.
 * Instead of manually changing the lag every time, we traverse every possible ordered
 * pair of stocks for each lag period and calculate their correlations.
 * We keep track of the number of valid correlations, qualifying edges, average correlation,
 * strongest correlation and the number of matched observations.
 * This allows us to experiment with different lags and determine which relationships
 * are potentially meaningful without relying solely on the highest correlation.
 */
public class LagAnalyzer {

    /**
     * Compares correlations from one lag period up to the selected maximum lag.
     * This method does not modify the current configuration or influence graph.
     *
     * @param returns historical stock returns organized by ticker
     * @param dates the chronological list of trading dates for daily data
     * @param config the selected analysis configuration
     * @param maxLag the maximum number of lag periods to evaluate
     */
    public static void compareLags(HashMap<String, HashMap<Instant, Double>> returns, ArrayList<Instant> dates, AnalysisConfig config, int maxLag) {

        if (maxLag < 1 || maxLag > 30) {
            throw new IllegalArgumentException("Maximum lag must be between 1 and 30 periods.");
        }

        ArrayList<String> tickers = new ArrayList<>(returns.keySet());
        Collections.sort(tickers);

        long totalPairs = (long) tickers.size() * (tickers.size() - 1);

        System.out.println("\nLAG COMPARISON ANALYSIS");
        System.out.println("==============================================");
        System.out.println("Timeframe: " + config.getTimeframe());
        System.out.println("Stocks: " + tickers.size());
        System.out.println("Directional pairs per lag: " + totalPairs);
        System.out.println("Threshold: " + config.getThreshold());
        System.out.println("Minimum observations: " + config.getMinObservations());
        System.out.println();

        System.out.printf("%-20s %8s %8s %12s %12s %12s %10s %-18s%n",
                "Lag", "Valid", "Edges", "Mean corr", "Max corr", "Avg n", "Max n*", "Max pair");

        // Traverse every lag period from 1 to maxLag.
        for (int lag = 1; lag <= maxLag; lag++) {

            // Create a new configuration with only the lag changed.
            AnalysisConfig trial = config.withLag(lag);

            int validCorrelations = 0;
            int qualifyingEdges = 0;
            long totalObservations = 0;

            double sumCorrelation = 0;
            double maxCorrelation = -Double.MAX_VALUE;

            int maxObservations = 0;
            String maxPair = "-";

            // Traverse every possible ordered pair of stocks.
            for (String source : tickers) {

                for (String target : tickers) {

                    if (source.equals(target)) {
                        continue;
                    }

                    CorrelationCalculator.CorrelationResult result = CorrelationCalculator.calculateCorrelation(
                            returns.get(source), returns.get(target), dates, trial);

                    totalObservations += result.getObservations();

                    // Skip undefined correlations.
                    if (!result.isValid()) {
                        continue;
                    }

                    double correlation = result.getCorrelation();

                    validCorrelations++;
                    sumCorrelation += correlation;

                    // Count relationships that meet the graph threshold.
                    if (correlation >= trial.getThreshold()) {
                        qualifyingEdges++;
                    }

                    // Keep track of the strongest correlation and its observations.
                    if (correlation > maxCorrelation) {

                        maxCorrelation = correlation;
                        maxObservations = result.getObservations();
                        maxPair = source + " -> " + target;
                    }
                }
            }

            String mean;
            String maximum;

            if (validCorrelations == 0) {

                mean = "N/A";
                maximum = "N/A";

            } else {

                mean = String.format("%.4f", sumCorrelation / validCorrelations);
                maximum = String.format("%.4f", maxCorrelation);
            }

            double averageObservations = 0;

            if (totalPairs > 0) {

                averageObservations = (double) totalObservations / totalPairs;
            }

            System.out.printf("%-20s %8d %8d %12s %12s %12.1f %10d %-18s%n",
                    trial.lagDescription(),
                    validCorrelations,
                    qualifyingEdges,
                    mean,
                    maximum,
                    averageObservations,
                    maxObservations,
                    maxPair);
        }

        System.out.println("\n==============================================");
        System.out.println("Valid: Number of valid correlations.");
        System.out.println("Edges: Number of correlations meeting the threshold.");
        System.out.println("Avg n: Average matched observations across all directional pairs.");
        System.out.println("Max n*: Matched observations of the strongest correlation.");
        System.out.println("Max pair: The stock pair with the highest correlation.");
        System.out.println("Higher correlations do not necessarily indicate reliable influence.");
    }
}