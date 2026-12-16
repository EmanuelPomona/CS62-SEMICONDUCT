import java.io.IOException;
import java.time.Instant;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * 
 * CorrelationCalculator Class calculates lead-lag correlations between stock returns.
 * Essentially it retrieves Stock X's return and compares it with Stock Y's return at a selected lag.
 * We map the return of X to the return of Y's at a later time to see if there is a correlation between the two but ONLY 
 * in one direction. We are able to calculate the correlation using a popular mathematical formula (Pearson's correlation formula).
 * We calculate the correlation for both directions and independently because the relationship going one way could be different from just the inverse of that.
 * Additionally here is how we are interpreting the correlation: 
 *   1.0 = Perfect positive
 *   0.5 = positive
 *   0.0 = no linear correlation
 * - 0.5 = negative
 * - 1.0 = Perfect negative
 * 
 * @author Emanuel, Javi, Andy
 * @version 1.00
 */
public class CorrelationCalculator {

    /**
     * Stores a correlation coefficient and the number of matched
     * observations used to calculate it.
     */
    public static class CorrelationResult {

        private final double correlation;
        private final int observations;

        public CorrelationResult(double correlation, int observations) {
            this.correlation = correlation;
            this.observations = observations;
        }
        public double getCorrelation() {
            return correlation;
        }
        public int getObservations() {
            return observations;
        }
        public boolean isValid() {
            return Double.isFinite(correlation);
        }
    }

    /**
     * Calculates the Pearson correlation using the default 30-minute timeframe and lag.
     *
     * @param source returns of the potential lead stock
     * @param target returns of the potential follow stock
     * @return the correlation coefficient and matched observation count
     */
    public static CorrelationResult calculateCorrelation(HashMap<Instant, Double> source, HashMap<Instant, Double> target) {
        AnalysisConfig config = new AnalysisConfig("30Min", 1, 0.03, 30, "data/semiconductor_prices.csv");
        return calculateCorrelation(source, target, new ArrayList<Instant>(), config);
    }

    /**
     * Calculates the Pearson correlation between one stock's returns
     * and another stock's returns at the selected lead-lag period.
     *
     * @param source potential lead stock
     * @param target potential follow stock
     * @param dates list of trading dates in order
     * @param config the selected analysis configuration
     * @return the correlation coefficient and matched observation count
     */
    public static CorrelationResult calculateCorrelation(HashMap<Instant, Double> source, HashMap<Instant, Double> target, ArrayList<Instant> dates, AnalysisConfig config) {
        double sumX = 0;
        double sumY = 0;
        int count = 0;
        Duration lag = Duration.ofMinutes((long) config.getLagPeriods() * config.getIntervalMinutes());
        HashMap<Instant, Instant> dailyTargets = new HashMap<>();

        if (config.isDaily()) {
            int lagPeriods = config.getLagPeriods();
            for (int i = 0; i < dates.size() - lagPeriods; i++) {
                dailyTargets.put(dates.get(i), dates.get(i + lagPeriods));
            }
        }

        // Match source and targets
        for (Map.Entry<Instant, Double> entry : source.entrySet()) {
            Instant targetTime;
            if (config.isDaily()) {
                targetTime = dailyTargets.get(entry.getKey());
            } else {
                targetTime = entry.getKey().plus(lag);
            }
            if (targetTime == null) {
                continue;
            }

            Double targetReturn = target.get(targetTime);
            if (targetReturn == null) {
                continue;
            }
            if (!config.isDaily() && !ReturnCalculator.sameTradingDate(entry.getKey(), targetTime)) {
                continue;
            }
            double sourceReturn = entry.getValue();
            if (!Double.isFinite(sourceReturn) || !Double.isFinite(targetReturn)) {
                continue;
            }
            sumX += sourceReturn;
            sumY += targetReturn;
            count++;
        }

        if (count < config.getMinObservations()) {
            return new CorrelationResult(Double.NaN, count);
        }
        double meanX = sumX / count;
        double meanY = sumY / count;
        double numerator = 0;
        double sumSquaredX = 0;
        double sumSquaredY = 0;

        // Calculate covariance and squared deviations.
        for (Map.Entry<Instant, Double> entry : source.entrySet()) {
            Instant targetTime;
            if (config.isDaily()) {
                targetTime = dailyTargets.get(entry.getKey());
            } else {
                targetTime = entry.getKey().plus(lag);
            }
            if (targetTime == null) {
                continue;
            }
            Double targetReturn = target.get(targetTime);
            if (targetReturn == null) {
                continue;
            }
            if (!config.isDaily() && !ReturnCalculator.sameTradingDate(entry.getKey(), targetTime)) {
                continue;
            }
            double sourceReturn = entry.getValue();
            if (!Double.isFinite(sourceReturn) || !Double.isFinite(targetReturn)) {
                continue;
            }
            double deviationX = sourceReturn - meanX;
            double deviationY = targetReturn - meanY;
            numerator += deviationX * deviationY;
            sumSquaredX += deviationX * deviationX;
            sumSquaredY += deviationY * deviationY;
        }

        double denominator = Math.sqrt(sumSquaredX * sumSquaredY);
        // handle edge case
        if (denominator == 0) {
            return new CorrelationResult(Double.NaN, count);
        }
        double correlation = numerator / denominator;
        if (!Double.isFinite(correlation)) {
            return new CorrelationResult(Double.NaN, count);
        }
        // handle rounding errors
        correlation = Math.max(-1.0, Math.min(1.0, correlation));
        return new CorrelationResult(correlation, count);
    }

    public static void main(String[] args) throws IOException {
        String timeframe = "30Min";
        int lagPeriods = 1;
        if (args.length > 0) {
            timeframe = args[0];
        }
        if (args.length > 1) {
            lagPeriods = Integer.parseInt(args[1]);
        }

        String filePath = AnalysisConfig.defaultFilePath(timeframe);
        if (args.length > 2) {
            filePath = args[2];
        }

        AnalysisConfig config = new AnalysisConfig(timeframe, lagPeriods, 0.03, 30, filePath);
        HashMap<String, ArrayList<PricePoint>> stockData = DataLoader.loadData(filePath);
        ArrayList<Instant> dates = new ArrayList<>();
        if (config.isDaily()) {
            dates = ReturnCalculator.tradingDates(stockData);
        }

        HashMap<String, HashMap<Instant, Double>> returns = ReturnCalculator.calculateReturns(stockData, config, dates);
        String[] tickers = {"NVDA", "AMD"};

        System.out.printf("%-8s %-8s %12s %14s%n", "Source", "Target", "Correlation", "Observations");
        for (String source : tickers) {
            for (String target : tickers) {
                if (source.equals(target)) {
                    continue;
                }
                if (!returns.containsKey(source) || !returns.containsKey(target)) {
                    continue;
                }
                CorrelationResult result = calculateCorrelation(returns.get(source), returns.get(target), dates, config);
                System.out.printf("%-8s %-8s %12.4f %14d%n", source, target, result.getCorrelation(), result.getObservations());
            }
        }
    }
}