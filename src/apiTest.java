import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Properties;
import java.io.FileReader;

//Test Alpaca API
public class apiTest {

    private static String[] TICKERS = {
        "NVDA", "AMD", "AVGO", "QCOM", "MRVL", "ARM", "TSM", "INTC", "GFS", "UMC", "MU", "WDC", "STX", "SNDK",
        "ASML", "AMAT", "LRCX", "KLAC", "TER","ENTG", "MKSI", "ACLS", "KLIC", "TXN", "ADI", "NXPI", "ON", "MCHP", "MPWR", "SWKS"};

    public static void main(String[] args) throws Exception {

        Properties env = new Properties();
        try (FileReader reader = new FileReader(".env")) {
            env.load(reader);
        }

        String keyId = env.getProperty("ID").trim();
        String secretKey = env.getProperty("KEY").trim();

        String url = "https://data.alpaca.markets/v2/stocks/bars"
                //+ "?symbols=" + String.join(",", TICKERS)
                + "?symbols=" + "NVDA"
                //adjust time fram if we want
                + "&timeframe=30Min"
                //could lowkey change the start and end dates with GUI
                + "&start=2026-11-20"
                + "&end=2026-11-21"
                + "&adjustment=all"
                + "&feed=sip"
                + "&limit=10000";

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("APCA-API-KEY-ID", keyId)
                .header("APCA-API-SECRET-KEY", secretKey)
                .GET()
                .build();

        HttpClient client = HttpClient.newHttpClient();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        //t = bar start time, c = close price, o = open price, h = high price, l = low price, v = volume, n = number of trades
        String body = response.body();
        System.out.println("Status: " + response.statusCode());
        System.out.println(body);
    }
}
