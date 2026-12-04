import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

// Small menu to pick tickers + dates, pull 30 min bars from Alpaca, and save a CSV for DataLoader.
// Needs a .env file with ALPACA_API_KEY and ALPACA_SECRET_KEY.
public class AlpacaMenu {

    static final String DEFAULT_TICKERS = "NVDA,AMD,AVGO,QCOM,MRVL,ARM,TSM,INTC,GFS,UMC,MU,WDC,STX,SNDK,"
            + "ASML,AMAT,LRCX,KLAC,TER,ENTG,MKSI,ACLS,KLIC,TXN,ADI,NXPI,ON,MCHP,MPWR,SWKS";
    static final String DEFAULT_START = "2026-09-27";
    static final String DEFAULT_END = "2026-11-25";

    static String tickers = DEFAULT_TICKERS;
    static String start = DEFAULT_START;
    static String end = DEFAULT_END;
    static String key, secret;

    public static void main(String[] args) throws Exception {
        loadKeys();
        Scanner in = new Scanner(System.in);

        while (true) {
            System.out.println("\n--- Alpaca Data Downloader ---");
            System.out.println("1) Tickers:    " + tickers.split(",").length + " stocks (" + tickers + ")");
            System.out.println("2) Start date: " + start);
            System.out.println("3) End date:   " + end);
            System.out.println("4) Download");
            System.out.println("5) Reset to defaults");
            System.out.println("6) Quit");
            System.out.print("> ");
            String choice = in.nextLine().trim();

            if (choice.equals("1")) {
                System.out.print("Tickers (like NVDA,AMD,TSM): ");
                tickers = in.nextLine().toUpperCase().replaceAll("[^A-Z0-9,.\\-]", "");
            } else if (choice.equals("2")) {
                System.out.print("Start (YYYY-MM-DD): ");
                start = in.nextLine().trim();
            } else if (choice.equals("3")) {
                System.out.print("End (YYYY-MM-DD): ");
                end = in.nextLine().trim();
            } else if (choice.equals("4")) {
                download();
            } else if (choice.equals("5")) {
                tickers = DEFAULT_TICKERS;
                start = DEFAULT_START;
                end = DEFAULT_END;
                System.out.println("Back to the defaults.");
            } else if (choice.equals("6")) {
                break;
            }
        }
    }

    // reads the .env file (checks the current folder and src/)
    static void loadKeys() throws Exception {
        for (String file : new String[] {".env", "src/.env"}) {
            if (!Files.exists(Paths.get(file))) {
                continue;
            }
            for (String line : Files.readAllLines(Paths.get(file))) {
                String[] parts = line.trim().split("=", 2);
                if (parts.length < 2) {
                    continue;
                }
                if (parts[0].trim().equals("ALPACA_API_KEY")) {
                    key = parts[1].trim();
                } else if (parts[0].trim().equals("ALPACA_SECRET_KEY")) {
                    secret = parts[1].trim();
                }
            }
        }
    }

    static void download() throws Exception {
        if (key == null || secret == null) {
            System.out.println("Couldn't find the API keys in .env");
            return;
        }

        HttpClient client = HttpClient.newHttpClient();
        TreeMap<String, String> rows = new TreeMap<>();   // sorted by ticker then time, no duplicates
        String token = null;

        do {
            String url = "https://data.alpaca.markets/v2/stocks/bars?symbols=" + tickers
                    + "&timeframe=30Min&start=" + start + "T00:00:00Z&end=" + end + "T00:00:00Z"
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

            Matcher m = Pattern.compile("\"next_page_token\":\"([^\"]+)\"").matcher(response.body());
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
        Files.write(Paths.get("data/semiconductor_prices.csv"), lines);
        System.out.println("Saved " + rows.size() + " rows to data/semiconductor_prices.csv");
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

            if (t == null || o == null || h == null || l == null || c == null || v == null) {
                continue;
            }
            rows.put(ticker + "," + t, t + "," + ticker + "," + o + "," + h + "," + l + "," + c + "," + v);
        }
    }

    // grabs the value of one key from a bar, like "o" -> 123.4
    static String field(String bar, String name) {
        Matcher m = Pattern.compile("\"" + name + "\":\"?([^,}\"]+)").matcher(bar);
        return m.find() ? m.group(1) : null;
    }
}