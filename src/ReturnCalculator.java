import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.TreeSet;

/**
 * 
 * ReturnCalculator Class that calculates the returns from historical stock prices.
 * We cannot compare stock movements soley on their dollar price changes/movements asset X could have prev and curr of
 * $100 and $105 and the return is 5%, and asset Y could be $200 and $210 and so the return is also 5% however their dollar
 * movement is NOT the same so thats why we need to calculate their percentages. This is calculated using current minus previous divided by previous.
 * 
 * The class supports 30-minute, 1-hour, 4-hour and daily returns.
 */
public class ReturnCalculator {

    // NEW: Time zone used to determine US stock trading dates.
    private static final ZoneId MARKET_ZONE = ZoneId.of("America/New_York");

    /**
     * Calculates the percentage return between two closing prices.
     *
     * @param previous the previous closing price
     * @param current the current closing price
     * @return the percentage return as a decimal
     */
    public static double calculateReturn(double previous, double current) {
        return (current - previous) / previous;
    }

    /**
     * Converts a timestamp into a standardized trading date.
     *
     * @param timestamp the original timestamp
     * @return the trading date represented as an Instant
     */
    public static Instant tradingDate(Instant timestamp) {

        return timestamp.atZone(MARKET_ZONE).toLocalDate()
                .atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    /**
     * Determines whether two timestamps belong to the same trading date.
     *
     * @param first the first timestamp
     * @param second the second timestamp
     * @return true if both timestamps belong to the same date
     */
    public static boolean sameTradingDate(Instant first, Instant second) {

        return first.atZone(MARKET_ZONE).toLocalDate().equals(
                second.atZone(MARKET_ZONE).toLocalDate());
    }

    /**
     * Creates a chronological list of trading dates from all stocks.
     * A TreeSet is used to sort the dates and prevent duplicates.
     *
     * @param stockData chronological price histories organized by ticker
     * @return a sorted ArrayList of trading dates
     */
    public static ArrayList<Instant> tradingDates(HashMap<String, ArrayList<PricePoint>> stockData) {

        TreeSet<Instant> dates = new TreeSet<>();

        for (String ticker : stockData.keySet()) {

            ArrayList<PricePoint> prices = stockData.get(ticker);

            for (PricePoint point : prices) {

                dates.add(tradingDate(point.getTimestamp()));
            }
        }

        return new ArrayList<>(dates);
    }

    /**
     * Calculates historical 30-minute returns for every stock.
     * This method is retained so that existing classes can still use it.
     *
     * @param stockData chronological price histories organized by ticker
     * @return stock returns organized by ticker and timestamp
     */
    public static HashMap<String, HashMap<Instant, Double>> calculateReturns(HashMap<String, ArrayList<PricePoint>> stockData) {

        AnalysisConfig config = new AnalysisConfig("30Min", 1, 0.03, 30, "data/semiconductor_prices.csv");

        return calculateReturns(stockData, config, new ArrayList<Instant>());
    }

    /**
     * Calculates historical returns for every stock based on the selected timeframe.
     *
     * @param stockData chronological price histories organized by ticker
     * @param config the selected analysis configuration
     * @param dates the chronological list of trading dates for daily data
     * @return stock returns organized by ticker and timestamp
     */
    public static HashMap<String, HashMap<Instant, Double>> calculateReturns(HashMap<String, ArrayList<PricePoint>> stockData, AnalysisConfig config, ArrayList<Instant> dates) {

        HashMap<String, HashMap<Instant, Double>> allReturns = new HashMap<>();

        // NEW: Maps each trading date to its chronological position.
        HashMap<Instant, Integer> dateIndex = new HashMap<>();

        for (int i = 0; i < dates.size(); i++) {

            dateIndex.put(dates.get(i), i);
        }

        for (String ticker : stockData.keySet()) {

            ArrayList<PricePoint> prices = stockData.get(ticker);
            HashMap<Instant, Double> stockReturns = new HashMap<>();

            // NEW: Daily datasets should only contain one price point per trading date.
            if (config.isDaily()) {

                TreeSet<Instant> seenDates = new TreeSet<>();

                for (PricePoint point : prices) {

                    Instant date = tradingDate(point.getTimestamp());

                    if (seenDates.contains(date)) {

                        throw new IllegalArgumentException(
                                "Multiple price points for " + ticker + " on the same trading date.");
                    }

                    seenDates.add(date);
                }
            }

            for (int i = 1; i < prices.size(); i++) {

                PricePoint previous = prices.get(i - 1);
                PricePoint current = prices.get(i);

                Instant previousTime = previous.getTimestamp();
                Instant currentTime = current.getTimestamp();

                // NEW: Daily returns use consecutive trading dates.
                if (config.isDaily()) {

                    previousTime = tradingDate(previousTime);
                    currentTime = tradingDate(currentTime);

                    Integer previousIndex = dateIndex.get(previousTime);
                    Integer currentIndex = dateIndex.get(currentTime);

                    // Skip missing trading days.
                    if (previousIndex == null || currentIndex == null
                            || currentIndex - previousIndex != 1) {

                        continue;
                    }

                } else {

                    // Calculate elapsed time for intraday returns.
                    Duration elapsed = Duration.between(previousTime, currentTime);

                    // Skip overnight gaps and missing trading intervals.
                    if (!elapsed.equals(Duration.ofMinutes(config.getIntervalMinutes()))
                            || !sameTradingDate(previousTime, currentTime)) {

                        continue;
                    }
                }

                double stockReturn = calculateReturn(previous.getClose(), current.getClose());

                if (Double.isFinite(stockReturn)) {

                    stockReturns.put(currentTime, stockReturn);
                }
            }

            allReturns.put(ticker, stockReturns);
        }

        return allReturns;
    }

    public static void main(String[] args) throws IOException {

        // NEW: Allows the user to specify a timeframe and CSV file.
        String timeframe = "30Min";

        if (args.length > 0) {

            timeframe = args[0];
        }

        String filePath = AnalysisConfig.defaultFilePath(timeframe);

        if (args.length > 1) {

            filePath = args[1];
        }

        AnalysisConfig config = new AnalysisConfig(timeframe, 1, 0.03, 30, filePath);

        HashMap<String, ArrayList<PricePoint>> stockData = DataLoader.loadData(filePath);

        ArrayList<Instant> dates = new ArrayList<>();

        if (config.isDaily()) {

            dates = tradingDates(stockData);
        }

        HashMap<String, HashMap<Instant, Double>> returns = calculateReturns(stockData, config, dates);

        int totalReturns = 0;

        ArrayList<String> tickers = new ArrayList<>(returns.keySet());
        Collections.sort(tickers);

        System.out.println("RETURN CALCULATION COMPLETE");
        System.out.println("==============================");
        System.out.println("Timeframe: " + timeframe);

        for (String ticker : tickers) {

            int count = returns.get(ticker).size();
            System.out.println(ticker + ": " + count + " returns");
            totalReturns += count;
        }

        System.out.println("==============================");
        System.out.println("Total assets: " + returns.size());
        System.out.println("Total returns: " + totalReturns);

        // Display the first five NVIDIA returns.
        if (returns.containsKey("NVDA")) {

            HashMap<Instant, Double> nvdaReturns = returns.get("NVDA");
            ArrayList<Instant> timestamps = new ArrayList<>(nvdaReturns.keySet());

            Collections.sort(timestamps);

            System.out.println("\nSample NVDA returns:");

            for (int i = 0; i < Math.min(5, timestamps.size()); i++) {

                Instant timestamp = timestamps.get(i);
                double value = nvdaReturns.get(timestamp);

                System.out.printf("%s | %+.4f%%%n", timestamp, value * 100);
            }
        }
    }

}