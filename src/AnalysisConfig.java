import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Stores the settings for one stock influence experiment.
 * 
 * @author Emanuel, Javi, Andy
 * @version 1.00
 */
public class AnalysisConfig {

    private final String timeframe;
    private final int lagPeriods;
    private final double threshold;
    private final int minObservations;
    private final String filePath;

    public static final double DEFAULT_THRESHOLD = 0.03;
    public static final int DEFAULT_MIN_OBSERVATIONS = 30;

    /**
     * Creates an analysis configuration. Lag = 1 implies that one block period.
     */
    public AnalysisConfig(String timeframe, int lagPeriods, double threshold, int minObservations, String filePath) {
        intervalMinutes(timeframe);
        if (lagPeriods < 1) {
            throw new IllegalArgumentException("Lag must be at least one period.");
        }
        if (!Double.isFinite(threshold)|| threshold <= 0 || threshold > 1) {
            throw new IllegalArgumentException("Threshold must be in (0, 1].");
        }
        if (minObservations < 3) {
            throw new IllegalArgumentException("Minimum observations must be at least 3.");
        }
        if (filePath == null || filePath.trim().isEmpty()) {
            throw new IllegalArgumentException("CSV path cannot be empty.");
        }
        this.timeframe = timeframe;
        this.lagPeriods = lagPeriods;
        this.threshold = threshold;
        this.minObservations = minObservations;
        this.filePath = filePath;
    }

    /**
     * Returns the intraday interval in minutes.
     * Daily data uses trading dates instead.
     */
    public static int intervalMinutes(String timeframe) {
        if ("30Min".equals(timeframe)) {
            return 30;
        } else if ("1Hour".equals(timeframe)) {
            return 60;
        } else if ("4Hour".equals(timeframe)) {
            return 240;
        } else if ("1Day".equals(timeframe)) {
            return 0;
        }
        throw new IllegalArgumentException("Choose 30Min, 1Hour, 4Hour or 1Day.");
    }

    /**
     * Returns the standard output path for a timeframe.
     */
    public static String downloadPath(String timeframe) {
        intervalMinutes(timeframe);
        return "data/semiconductor_prices_" + timeframe + ".csv";
    }

    /**
     * Uses the original 30-minute CSV if a new
     * 30-minute CSV has not been downloaded.
     */
    public static String defaultFilePath(String timeframe) {
        String path = downloadPath(timeframe);
        if (timeframe.equals("30Min") && !Files.exists(Paths.get(path))) {
            return "data/semiconductor_prices.csv";
        }
        return path;
    }

    public String getTimeframe() {
        return timeframe;
    }

    public int getLagPeriods() {
        return lagPeriods;
    }

    public double getThreshold() {
        return threshold;
    }

    public int getMinObservations() {
        return minObservations;
    }

    public String getFilePath() {
        return filePath;
    }

    public boolean isDaily() {
        return timeframe.equals("1Day");
    }

    public int getIntervalMinutes() {
        return intervalMinutes(timeframe);
    }

    /**
     * Returns a description of the selected lag.
     */
    public String lagDescription() {
        if (isDaily()) {
            return lagPeriods + " trading day(s)";
        }
        return ((long) lagPeriods * getIntervalMinutes()) + " minutes";
    }

    /**
     * Creates a new configuration with only the lag changed.
     */
    public AnalysisConfig withLag(int lag) {
        return new AnalysisConfig(timeframe, lag, threshold, minObservations, filePath);
    }
}