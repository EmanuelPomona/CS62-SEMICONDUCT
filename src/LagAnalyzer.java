import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;

/**
 * 
 * Laganalyzer class compares lead-lag correlations of different lag inputs.
 * This class helps to automate and make more efficient the expeirmentation of finding out how correlation
 * changes in response to different lag input. It keesp track of the valid correlations, the qualifying edges, and
 * and the avg correlation, and strongest correlation. This info can be used to determine which relationships are meaningful without
 * onyl relying on highest correlation.
 * 
 * @author Emanuel, Javi, Andy
 * @version 1.00
 */
public class LagAnalyzer {

    /**
     * Compares correlations from one lag period up to the selected maximum lag.
     *
     * @param returns historical stock returns organized by ticker
     * @param dates list of trading dates in order
     * @param config the analysis configuration
     * @param maxLag the maximum number of lag periods to evaluate
     */
    public static void compareLags(HashMap<String, HashMap<Instant, Double>> returns, ArrayList<Instant> dates, AnalysisConfig config, int maxLag) {

        if (maxLag < 1 || maxLag > 30) {
            throw new IllegalArgumentException("Maximum lag must be between 1 and 30 periods.");
        }

        ArrayList<String> tickers = new ArrayList<>(returns.keySet());
        Collections.sort(tickers);
        long totalPairs = (long) tickers.size() * (tickers.size() - 1);
        System.out.println("Timeframe: " + config.getTimeframe());
        System.out.println("Stocks: " + tickers.size());
        System.out.println("Directional pairs per lag: " + totalPairs);
        System.out.println("Threshold: " + config.getThreshold());
        System.out.println("Minimum observations: " + config.getMinObservations());
        System.out.println();

        System.out.printf("%-20s %8s %8s %12s %12s %12s %10s %-18s%n", "Lag", "Valid", "Edges", "Mean corr", "Max corr", "Avg n", "Max n*", "Max pair");

        // Traverse every lag period from 1 to maxLag.
        for (int lag = 1; lag <= maxLag; lag++) {
            AnalysisConfig trial = config.withLag(lag);
            int validCorrelations = 0;
            int qualifyingEdges = 0;
            long totalObservations = 0;
            double sumCorrelation = 0;
            double maxCorrelation = -Double.MAX_VALUE;
            int maxObservations = 0;
            String maxPair = "-";

            // Traverse every possible pair
            for (String source : tickers) {
                for (String target : tickers) {
                    if (source.equals(target)) {
                        continue;
                    }
                    CorrelationCalculator.CorrelationResult result = CorrelationCalculator.calculateCorrelation(returns.get(source), returns.get(target), dates, trial);
                    totalObservations += result.getObservations();
                    if (!result.isValid()) {
                        continue;
                    }
                    double correlation = result.getCorrelation();
                    validCorrelations++;
                    sumCorrelation += correlation;
                    // Count ones that meet the graph threshold.
                    if (correlation >= trial.getThreshold()) {
                        qualifyingEdges++;
                    }

                    // Keep strongest correlation and its observations.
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
            System.out.printf("%-20s %8d %8d %12s %12s %12.1f %10d %-18s%n", trial.lagDescription(), validCorrelations,qualifyingEdges,
                    mean, maximum, averageObservations, maxObservations, maxPair);
        }
    }
}