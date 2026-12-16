import java.io.FileReader;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;

/**
 * Console menu for downloading historical stock bars from the Alpaca Market Data API.
 * <p>
 * The user can pick tickers, a start and end date, and a timeframe (30 minutes, 1 hour,
 * 4 hours, or 1 day). Alpaca keys (ID and KEY) are read from a {@code .env} file. The
 * downloaded bars are saved to {@code data/new_prices.csv} in the format
 * {@code timestamp,ticker,open,high,low,close,volume} so DataLoader can read them.
 * 
 * @author Andy, Emanuel, Javi
 * @version 1.0.0
 */
public class AlpacaMenu {

    static final String DEFAULT_TICKERS = "NVDA,AMD,AVGO,QCOM,MRVL,ARM,TSM,INTC,GFS,UMC,MU,WDC,STX,SNDK,"
            + "ASML,AMAT,LRCX,KLAC,TER,ENTG,MKSI,ACLS,KLIC,TXN,ADI,NXPI,ON,MCHP,MPWR,SWKS";
    static final String DEFAULT_START = "2026-01-01";
    static final String DEFAULT_END = "2026-12-13";

    static String tickers = DEFAULT_TICKERS;
    static String start = DEFAULT_START;
    static String end = DEFAULT_END;
    static final String DEFAULT_TIMEFRAME = "30Min";
    static String timeframe = DEFAULT_TIMEFRAME;

    public static void main(String[] args) throws Exception {
        Scanner in = new Scanner(System.in);

        while (true) {
            System.out.println("\n--- Alpaca Data Downloader ---");
            System.out.println("1) Tickers:    " + tickers.split(",").length + " stocks (" + tickers + ")");
            System.out.println("2) Start date: " + start);
            System.out.println("3) End date:   " + end + " (exclusive)");
            System.out.println("4) Timeframe:  " + timeframe);
            System.out.println("5) Download");
            System.out.println("6) Reset to defaults");
            System.out.println("7) Quit");
            System.out.print("> ");

            if (!in.hasNextLine()) {
                return;
            }

            String choice = in.nextLine();

            if (choice.equals("1")) {
                System.out.print("Tickers (like NVDA,AMD,TSM): ");
                tickers = in.nextLine().toUpperCase().replaceAll("[^A-Z0-9,.\\-]", "");

            } else if (choice.equals("2")) {
                System.out.print("Start (YYYY-MM-DD): ");
                start = in.nextLine();

            } else if (choice.equals("3")) {
                System.out.print("End (exclusive, YYYY-MM-DD): ");
                end = in.nextLine();

            } else if (choice.equals("4")) {

                //Asks the to select the timeframe.
                System.out.println("\nSELECT TIMEFRAME");
                System.out.println("1) 30 minutes");
                System.out.println("2) 1 hour");
                System.out.println("3) 4 hours");
                System.out.println("4) 1 day");
                System.out.print("> ");

                String selection = in.nextLine();

                if (selection.equals("1")) {
                    timeframe = "30Min";
                } else if (selection.equals("2")) {
                    timeframe = "1Hour";
                } else if (selection.equals("3")) {
                    timeframe = "4Hour";
                } else if (selection.equals("4")) {
                    timeframe = "1Day";
                } else {
                    System.out.println("Invalid timeframe.");
                }

            } else if (choice.equals("5")) {

                try {
                    download();
                } catch (Exception e) {
                    System.out.println("Download failed: " + e.getMessage());
                }

            } else if (choice.equals("6")) {
                tickers = DEFAULT_TICKERS;
                start = DEFAULT_START;
                end = DEFAULT_END;
                timeframe = DEFAULT_TIMEFRAME;
                System.out.println("Back to the defaults.");

            } else if (choice.equals("7")) {
                break;

            } else {
                System.out.println("Invalid option.");
            }
        }
    }

    static void download() throws Exception {

        //Validate the dates and tickers.
        LocalDate startDate = LocalDate.parse(start);
        LocalDate endDate = LocalDate.parse(end);

        if (!startDate.isBefore(endDate)) {
            throw new IllegalArgumentException("Start date must be before end date.");
        }

        if (tickers.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one ticker.");
        }

        // Alpaca's timestamps are in UTC so use midnight UTC
        String startTime = start + "T00:00:00Z";
        String endTime = end + "T00:00:00Z";

        // Read the Alpaca keys from the .env file
        Properties env = new Properties();
        try (FileReader reader = new FileReader(".env")) {
            env.load(reader);
        }

        String key = env.getProperty("ID", "");
        String secret = env.getProperty("KEY", "");

        if (key.isEmpty() || secret.isEmpty()) {
            throw new IllegalArgumentException("Missing ID or KEY in .env file.");
        }

        HttpClient client = HttpClient.newHttpClient();
        HashMap<String, String> rows = new HashMap<>();

        //API request
        String url = "https://data.alpaca.markets/v2/stocks/bars?symbols=" + tickers
                + "&timeframe=" + timeframe
                + "&start=" + startTime + "&end=" + endTime
                + "&feed=iex&adjustment=all&limit=10000";

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("APCA-API-KEY-ID", key)
                .header("APCA-API-SECRET-KEY", secret)
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            System.out.println("Error " + response.statusCode() + " " + response.body());
            return;
        }
        //splits answers into rows
        addBars(response.body(), rows);

        if (rows.isEmpty()) {
            System.out.println("No data came back, check the dates and tickers.");
            return;
        }
        // writes it into a file
        List<String> lines = new ArrayList<>();
        lines.add("timestamp,ticker,open,high,low,close,volume");
        lines.addAll(rows.values());

        Files.write(Paths.get("data/new_prices.csv"), lines);

        System.out.println("Saved " + rows.size() + " rows to data/new_prices.csv");
    }

    /**
     * goes through the JSON response and separates the API details into
     * time, price, time, open, high, low, close, and volume
     * @param json
     * @param rows
     */
    static void addBars(String json, HashMap<String, String> rows) {
        Matcher m = Pattern.compile("\"([A-Z][A-Z0-9.\\-]*)\"\\s*:\\s*\\[|\\{[^{}]*\\}").matcher(json);
        String ticker = "";

        while (m.find()) {
            //its a ticker the add to grouping
            if (m.group(1) != null) {
                ticker = m.group(1);
                continue;
            }
            //its a price then pull out the fields
            //t = time
            //o = open
            //h = high
            //l = low
            //c = close
            //v = volume
            String bar = m.group();
            String t = field(bar, "t");
            String o = field(bar, "o");
            String h = field(bar, "h");
            String l = field(bar, "l");
            String c = field(bar, "c");
            String v = field(bar, "v");

            if (ticker.isEmpty() || t == null || o == null || h == null || l == null || c == null || v == null) {
                continue;
            }
            //creates the row
            rows.put(ticker + "," + t, t + "," + ticker + "," + o + "," + h + "," + l + "," + c + "," + v);
        }
    }

    // returns the value of one key from a bar, like "o" -> 123.4 in a single bar's JSON
    // returns null if missing
    static String field(String bar, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"?([^,}\"]+)").matcher(bar);

        if (m.find()) {
            return m.group(1);
        }
        return null;
    }
}