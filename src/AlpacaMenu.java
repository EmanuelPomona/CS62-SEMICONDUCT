import java.io.BufferedWriter;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Scanner;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AlpacaMenu is a simple text menu that lets you change the Alpaca query
 * (tickers, dates, timeframe, feed) and then saves the result as a CSV
 * that DataLoader.java can read right away.
 *
 * Setup: make a .env file in the folder you run from with two lines:
 * ALPACA_API_KEY=your_key_here
 * ALPACA_SECRET_KEY=your_secret_here
 *
 * Run it from the project root (so the data/ folder lands in the right place):
 * javac AlpacaMenu.java
 * java AlpacaMenu
 */
public class AlpacaMenu {

    private static final String API_URL = "https://data.alpaca.markets/v2/stocks/bars";
    private static final String OUTPUT_FILE = "data/semiconductor_prices.csv";

    private static final String[] DEFAULT_TICKERS = {
            "NVDA", "AMD", "AVGO", "QCOM", "MRVL", "ARM",
            "TSM", "INTC", "GFS", "UMC",
            "MU", "WDC", "STX", "SNDK",
            "ASML", "AMAT", "LRCX", "KLAC", "TER",
            "ENTG", "MKSI", "ACLS", "KLIC",
            "TXN", "ADI", "NXPI", "ON", "MCHP", "MPWR", "SWKS"
    };

    private static final String[] TIMEFRAMES = { "1Min", "5Min", "15Min", "30Min", "1Hour", "1Day" };

    // The query settings. The menu changes these.
    private static ArrayList<String> tickers = new ArrayList<>(Arrays.asList(DEFAULT_TICKERS));
    private static String startDate = "2026-09-27";
    private static String endDate = "2026-11-25";
    private static String timeframe = "30Min";
    private static String feed = "iex";

    private static HashMap<String, String> envVars = new HashMap<>();
    private static Scanner keyboard = new Scanner(System.in);

    // MAIN MENU

    public static void main(String[] args) {

        loadEnvFile();

        boolean running = true;

        while (running) {
            printMenu();
            System.out.print("Pick an option: ");
            String choice = keyboard.nextLine().trim();

            if (choice.equals("1")) {
                changeTickers();
            } else if (choice.equals("2")) {
                startDate = askForDate("start", startDate);
            } else if (choice.equals("3")) {
                endDate = askForDate("end", endDate);
            } else if (choice.equals("4")) {
                changeTimeframe();
            } else if (choice.equals("5")) {
                changeFeed();
            } else if (choice.equals("8")) {
                downloadAndSave();
            } else if (choice.equals("9")) {
                resetToDefaults();
            } else if (choice.equals("0")) {
                running = false;
            } else {
                System.out.println("\nThat's not an option, try again.");
            }
        }

        System.out.println("\nBye!");
    }

    private static void printMenu() {

        System.out.println();
        System.out.println("==================================================");
        System.out.println("         SEMICONDUCTOR DATA DOWNLOADER");
        System.out.println("==================================================");
        System.out.println(" Current query:");
        System.out.println();
        System.out.println("   1) Tickers    : " + describeTickers());
        System.out.println("   2) Start date : " + startDate);
        System.out.println("   3) End date   : " + endDate);
        System.out.println("   4) Timeframe  : " + timeframe);
        System.out.println("   5) Feed       : " + feed);
        System.out.println();
        System.out.println(" Actions:");
        System.out.println();
        System.out.println("   8) Download data and save CSV");
        System.out.println("   9) Reset everything to defaults");
        System.out.println("   0) Quit");
        System.out.println("--------------------------------------------------");
    }

    /** Shows the first few tickers so the menu doesn't get huge. */
    private static String describeTickers() {

        if (tickers.size() <= 5) {
            return String.join(", ", tickers);
        }

        String firstFive = String.join(", ", tickers.subList(0, 5));
        return tickers.size() + " stocks (" + firstFive + " ...)";
    }

    // CHANGING THE QUERY

    private static void changeTickers() {

        System.out.println();
        System.out.println("TICKERS");
        System.out.println("  Now: " + String.join(", ", tickers));
        System.out.println();
        System.out.println("  Type a list separated by commas to REPLACE them   (NVDA,AMD,TSM)");
        System.out.println("  Start with + to ADD stocks                        (+PLTR,SMCI)");
        System.out.println("  Start with - to REMOVE stocks                     (-ARM)");
        System.out.println("  Press enter to go back.");
        System.out.print("> ");

        String text = keyboard.nextLine().trim().toUpperCase();

        if (text.isEmpty()) {
            return;
        }

        boolean adding = text.startsWith("+");
        boolean removing = text.startsWith("-");

        if (adding || removing) {
            text = text.substring(1);
        }

        // Turn "NVDA, AMD" into a clean list ["NVDA", "AMD"]
        ArrayList<String> typed = new ArrayList<>();
        for (String piece : text.split(",")) {
            if (!piece.trim().isEmpty()) {
                typed.add(piece.trim());
            }
        }

        if (adding) {
            for (String ticker : typed) {
                if (!tickers.contains(ticker)) {
                    tickers.add(ticker);
                }
            }
        } else if (removing) {
            tickers.removeAll(typed);
        } else {
            tickers = typed;
        }

        System.out.println("\nOK! Now using " + tickers.size() + " tickers.");
    }

    private static String askForDate(String label, String current) {

        System.out.println();
        System.out.println("Current " + label + " date: " + current);
        System.out.print("New " + label + " date (YYYY-MM-DD) or enter to keep: ");

        String text = keyboard.nextLine().trim();

        if (text.isEmpty()) {
            return current;
        }

        try {
            LocalDate.parse(text); // throws if the format is wrong
            System.out.println("OK! " + label + " date is now " + text);
            return text;
        } catch (Exception e) {
            System.out.println("That doesn't look like YYYY-MM-DD, keeping " + current);
            return current;
        }
    }

    private static void changeTimeframe() {

        System.out.println();
        System.out.println("TIMEFRAME");
        System.out.println("  Options: " + String.join(", ", TIMEFRAMES));
        System.out.println("  NOTE: the Java analysis code only works with 30Min.");
        System.out.print("Type one (or enter to keep " + timeframe + "): ");

        String text = keyboard.nextLine().trim();

        for (String option : TIMEFRAMES) {
            if (option.equalsIgnoreCase(text)) {
                timeframe = option;
                System.out.println("OK! Timeframe is now " + timeframe);
                return;
            }
        }

        if (!text.isEmpty()) {
            System.out.println("Not a valid timeframe, keeping " + timeframe);
        }
    }

    private static void changeFeed() {

        System.out.println();
        System.out.println("FEED");
        System.out.println("  iex = free accounts");
        System.out.println("  sip = paid accounts (full market data)");
        System.out.print("Type iex or sip (or enter to keep " + feed + "): ");

        String text = keyboard.nextLine().trim().toLowerCase();

        if (text.equals("iex") || text.equals("sip")) {
            feed = text;
            System.out.println("OK! Feed is now " + feed);
        } else if (!text.isEmpty()) {
            System.out.println("Not valid, keeping " + feed);
        }
    }

    private static void resetToDefaults() {

        tickers = new ArrayList<>(Arrays.asList(DEFAULT_TICKERS));
        startDate = "2026-09-27";
        endDate = "2026-11-25";
        timeframe = "30Min";
        feed = "iex";

        System.out.println("\nEverything is back to the defaults.");
    }

    // ======================================================================
    // DOWNLOADING + SAVING
    // ======================================================================

    private static void downloadAndSave() {

        String key = getEnv("ALPACA_API_KEY");
        String secret = getEnv("ALPACA_SECRET_KEY");

        if (key == null || secret == null) {
            System.out.println("\nCan't find your API keys.");
            System.out.println("Make a .env file with ALPACA_API_KEY and ALPACA_SECRET_KEY.");
            return;
        }

        if (tickers.isEmpty()) {
            System.out.println("\nYou have no tickers! Use option 1 to add some.");
            return;
        }

        if (!timeframe.equals("30Min")) {
            System.out.println("\nWarning: timeframe is " + timeframe + " but the Java code needs 30Min.");
            System.out.print("Download anyway? (y/n): ");
            if (!keyboard.nextLine().trim().equalsIgnoreCase("y")) {
                return;
            }
        }

        System.out.println("\nDownloading... (this can take a little bit)");

        // TreeMap keeps the lines sorted (by ticker, then time) and gets rid of
        // duplicates.
        TreeMap<String, String> csvLines = new TreeMap<>();

        try {
            downloadAllPages(key, secret, csvLines);
        } catch (IOException | InterruptedException e) {
            System.out.println("\nSomething went wrong: " + e.getMessage());
            return;
        }

        if (csvLines.isEmpty()) {
            System.out.println("\nNo data came back. Check your dates, tickers, and feed.");
            return;
        }

        try {
            writeCsv(csvLines);
        } catch (IOException e) {
            System.out.println("\nCouldn't save the file: " + e.getMessage());
            return;
        }

        printSummary(csvLines);
    }

    /**
     * Alpaca sends data in pages. Each response has a "next_page_token"
     * if there is more, so we keep asking until there isn't one.
     */
    private static void downloadAllPages(String key, String secret, TreeMap<String, String> csvLines)
            throws IOException, InterruptedException {

        HttpClient client = HttpClient.newHttpClient();
        String pageToken = null;
        int pageNumber = 1;

        while (true) {

            String url = buildUrl(pageToken);

            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .header("APCA-API-KEY-ID", key)
                    .header("APCA-API-SECRET-KEY", secret)
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 429) {
                System.out.println("  Too many requests, waiting 15 seconds...");
                Thread.sleep(15000);
                continue;
            }

            if (response.statusCode() != 200) {
                throw new IOException("Alpaca said " + response.statusCode() + ": " + response.body());
            }

            String body = response.body();
            readBars(body, csvLines);

            System.out.println("  Page " + pageNumber + " done (" + csvLines.size() + " rows so far)");

            pageToken = findNextPageToken(body);

            if (pageToken == null) {
                return; // no more pages
            }
            pageNumber++;
        }
    }

    /** Builds the request URL from the current settings. */
    private static String buildUrl(String pageToken) {

        String url = API_URL
                + "?symbols=" + encode(String.join(",", tickers))
                + "&timeframe=" + encode(timeframe)
                + "&start=" + encode(startDate + "T00:00:00Z")
                + "&end=" + encode(endDate + "T00:00:00Z")
                + "&feed=" + feed
                + "&adjustment=all"
                + "&limit=10000"
                + "&sort=asc";

        if (pageToken != null) {
            url = url + "&page_token=" + encode(pageToken);
        }

        return url;
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    // Finds either (a) a ticker label like "NVDA":[ -> group 1
    // or (b) one whole bar like {"c":1,"h":2,...} -> group()
    private static final Pattern BAR_PATTERN = Pattern.compile(
            "\"([A-Z][A-Z0-9.\\-]*)\"\\s*:\\s*\\[|\\{[^{}]*\\}");

    /** Pulls every bar out of the response text and turns each into a CSV line. */
    private static void readBars(String json, TreeMap<String, String> csvLines) {

        Matcher matcher = BAR_PATTERN.matcher(json);
        String currentTicker = "";

        while (matcher.find()) {

            if (matcher.group(1) != null) {
                // New ticker label, remember it for the bars that follow.
                currentTicker = matcher.group(1);
                continue;
            }

            String bar = matcher.group(); // e.g. {"c":1.5,"h":2,"l":1,"n":9,"o":1.2,"t":"2026-...Z","v":500,"vw":1.4}

            String time = getField(bar, "t");
            String open = getField(bar, "o");
            String high = getField(bar, "h");
            String low = getField(bar, "l");
            String close = getField(bar, "c");
            String volume = getField(bar, "v");

            // skip anything that isn't a real bar
            if (time == null || open == null || high == null || low == null || close == null || volume == null) {
                continue;
            }

            String line = time + "," + currentTicker + "," + open + "," + high + "," + low + "," + close + "," + volume;
            csvLines.put(currentTicker + "," + time, line);
        }
    }

    /** Finds the value for one field name inside a bar, like "o" -> 1.2 */
    private static String getField(String bar, String name) {

        Matcher matcher = Pattern.compile("\"" + name + "\"\\s*:\\s*\"?([^,}\"]+)\"?").matcher(bar);

        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    private static String findNextPageToken(String json) {

        Matcher matcher = Pattern.compile("\"next_page_token\":\"([^\"]+)\"").matcher(json);

        if (matcher.find()) {
            return matcher.group(1);
        }
        return null; // null (or missing) token means we're on the last page
    }

    private static void writeCsv(TreeMap<String, String> csvLines) throws IOException {

        Path path = Paths.get(OUTPUT_FILE);

        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }

        try (BufferedWriter writer = Files.newBufferedWriter(path)) {

            // This header has to match exactly what DataLoader.java checks for.
            writer.write("timestamp,ticker,open,high,low,close,volume");
            writer.newLine();

            for (String line : csvLines.values()) {
                writer.write(line);
                writer.newLine();
            }
        }
    }

    private static void printSummary(TreeMap<String, String> csvLines) {

        // Count how many rows each ticker got.
        TreeMap<String, Integer> counts = new TreeMap<>();
        for (String key : csvLines.keySet()) {
            String ticker = key.substring(0, key.indexOf(','));
            counts.put(ticker, counts.getOrDefault(ticker, 0) + 1);
        }

        System.out.println();
        System.out.println("==================================================");
        System.out.println("                  ALL DONE!");
        System.out.println("==================================================");
        System.out.println(" Stocks downloaded : " + counts.size() + " of " + tickers.size());
        System.out.println(" Total rows        : " + csvLines.size());
        System.out.println(" Saved to          : " + OUTPUT_FILE);
        System.out.println("--------------------------------------------------");

        for (String ticker : counts.keySet()) {
            System.out.printf("   %-6s %5d rows%n", ticker, counts.get(ticker));
        }

        // Tell the user about any tickers Alpaca had nothing for.
        for (String ticker : tickers) {
            if (!counts.containsKey(ticker)) {
                System.out.println("   " + ticker + "  -> NO DATA");
            }
        }

        if (csvLines.size() < 1000) {
            System.out.println();
            System.out.println(" Warning: under 1,000 rows. DataLoader will reject this file.");
        }

        System.out.println();
        System.out.println(" Next step: run DataLoader / GraphBuilder as usual.");
    }

    // ======================================================================
    // READING THE .env FILE
    // ======================================================================

    private static void loadEnvFile() {

        Path path = Paths.get(".env");

        if (!Files.exists(path)) {
            return;
        }

        try {
            for (String line : Files.readAllLines(path)) {

                line = line.trim();

                // skip blank lines, comments, and anything without an =
                if (line.isEmpty() || line.startsWith("#") || !line.contains("=")) {
                    continue;
                }

                int equalsAt = line.indexOf('=');
                String name = line.substring(0, equalsAt).trim();
                String value = line.substring(equalsAt + 1).trim();

                // remove quotes if the value is wrapped in them
                if (value.length() >= 2 && (value.startsWith("\"") || value.startsWith("'"))) {
                    value = value.substring(1, value.length() - 1);
                }

                envVars.put(name, value);
            }
        } catch (IOException e) {
            System.out.println("Couldn't read .env: " + e.getMessage());
        }
    }

    /** Looks in the .env file first, then in real environment variables. */
    private static String getEnv(String name) {

        if (envVars.containsKey(name)) {
            return envVars.get(name);
        }
        return System.getenv(name);
    }
}