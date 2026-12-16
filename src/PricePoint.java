import java.time.Instant;

/**
 * 
 * PricePoint Class represents a stock's closing price at a specific timestamp.
 * 
 * @author Emanuel, Javi, Andy
 * @version 1.00
 */
public class PricePoint {

    private final Instant timestamp;
    private final double close;

    public PricePoint(Instant timestamp, double close) {
        this.timestamp = timestamp;
        this.close = close;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public double getClose() {
        return close;
    }

    public String toString() {
        return timestamp + " |  $" + close;
    }
    
}
