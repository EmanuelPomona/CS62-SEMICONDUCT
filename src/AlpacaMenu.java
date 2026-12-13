import java.io.FileReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.regex.*;

// Small menu to pick tickers + dates + timeframe, pull bars from Alpaca, and save a CSV for DataLoader.
public class AlpacaMenu {

    static final String DEFAULT_TICKERS = "NVDA,AMD,AVGO,QCOM,MRVL,ARM,TSM,INTC,GFS,UMC,MU,WDC,STX,SNDK,"
            + "ASML,AMAT,LRCX,KLAC,TER,ENTG,MKSI,ACLS,KLIC,TXN,ADI,NXPI,ON,MCHP,MPWR,SWKS";
    static final String DEFAULT_START = "2022-01-01";
    static final String DEFAULT_END = "2026-12-13";

    static String tickers = DEFAULT_TICKERS;
    static String start = DEFAULT_START;
    static String end = DEFAULT_END;
    static String key, secret;
    static final String DEFAULT_TIMEFRAME = "30Min";
    static String timeframe = DEFAULT_TIMEFRAME;

    public static void main(String[] args) throws Exception {
        loadKeys();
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

            String choice = in.nextLine().trim();

            if (choice.equals("1")) {
                System.out.print("Tickers (like NVDA,AMD,TSM): ");
                tickers = in.nextLine().toUpperCase().replaceAll("[^A-Z0-9,.\\-]", "");

            } else if (choice.equals("2")) {
                System.out.print("Start (YYYY-MM-DD): ");
                start = in.nextLine().trim();

            } else if (choice.equals("3")) {
                System.out.print("End (exclusive, YYYY-MM-DD): ");
                end = in.nextLine().trim();

            } else if (choice.equals("4")) {

                // NEW: Allows the user to select the timeframe.
                System.out.println("\nSELECT TIMEFRAME");
                System.out.println("1) 30 minutes");
                System.out.println("2) 1 hour");
                System.out.println("3) 4 hours");
                System.out.println("4) 1 day");
                System.out.print("> ");

                String selection = in.nextLine().trim();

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

    // reads the .env file
    static void loadKeys() throws Exception {
        Properties env = new Properties();
        try (FileReader reader = new FileReader(".env")) {
            env.load(reader);
        }

        key = env.getProperty("ID", "").trim();
        secret = env.getProperty("KEY", "").trim();

        if (key.isEmpty() || secret.isEmpty()) {
            throw new IllegalArgumentException("Missing ID or KEY in .env file.");
        }
    }

    static void download() throws Exception {

        // NEW: Validate the dates and selected timeframe.
        LocalDate startDate = LocalDate.parse(start);
        LocalDate endDate = LocalDate.parse(end);

        AnalysisConfig.intervalMinutes(timeframe);

        if (!startDate.isBefore(endDate)) {
            throw new IllegalArgumentException("Start date must be before end date.");
        }

        if (tickers.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one ticker.");
        }

        // NEW: Use New York time for US stock trading dates.
        ZoneId marketZone = ZoneId.of("America/New_York");

        String startTime = startDate.atStartOfDay(marketZone).toInstant().toString();

        String endTime = endDate.atStartOfDay(marketZone).toInstant().minusSeconds(1).toString();

        HttpClient client = HttpClient.newHttpClient();
        TreeMap<String, String> rows = new TreeMap<>();   // sorted by ticker then time, no duplicates
        String token = null;

        do {
            // NEW: The API request uses the selected timeframe instead of 30Min.
            String url = "https://data.alpaca.markets/v2/stocks/bars?symbols=" + tickers
                    + "&timeframe=" + timeframe
                    + "&start=" + startTime + "&end=" + endTime
                    + "&feed=iex&adjustment=all&limit=10000";

            if (token != null) {
                url += "&page_token=" + URLEncoder.encode(token, "UTF-8");
            }

            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .header("APCA-API-KEY-ID", key)
                    .header("APCA-API-SECRET-KEY", secret)
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                System.out.println("Error " + response.statusCode() + ": " + response.body());
                return;
            }

            addBars(response.body(), rows);
            System.out.println("got " + rows.size() + " rows so far...");

            // Allows whitespace between JSON fields and values.
            Matcher m = Pattern.compile("\"next_page_token\"\\s*:\\s*\"([^\"]+)\"").matcher(response.body());
            token = m.find() ? m.group(1) : null;

        } while (token != null);

        if (rows.isEmpty()) {
            System.out.println("No data came back, check the dates and tickers.");
            return;
        }

        List<String> lines = new ArrayList<>();
        lines.add("timestamp,ticker,open,high,low,close,volume");
        lines.addAll(rows.values());

        Files.createDirectories(Paths.get("data"));

        // NEW: Each timeframe is saved into a separate CSV file.
        String filePath = AnalysisConfig.downloadPath(timeframe);

        Files.write(Paths.get(filePath), lines);

        System.out.println("Saved " + rows.size() + " rows to " + filePath);
    }

    // goes through the response, tracking the current ticker and turning each bar into a csv line
    static void addBars(String json, TreeMap<String, String> rows) {
        Matcher m = Pattern.compile("\"([A-Z][A-Z0-9.\\-]*)\"\\s*:\\s*\\[|\\{[^{}]*\\}").matcher(json);
        String ticker = "";

        while (m.find()) {
            if (m.group(1) != null) {
                ticker = m.group(1);
                continue;
            }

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

            rows.put(ticker + "," + t, t + "," + ticker + "," + o + "," + h + "," + l + "," + c + "," + v);
        }
    }

    // grabs the value of one key from a bar, like "o" -> 123.4
    static String field(String bar, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"?([^,}\"]+)").matcher(bar);
        return m.find() ? m.group(1).trim() : null;
    }
}