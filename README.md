# CS62-SEMICONDUCT

By: Andy Xiao, Emanuel Ling, Javi Hidalgo

A project that investigates and quantifies the influence between different semiconductor assets.

**Question:** when stock A moves, does stock B tend to move the same way 30 minutes later?
 
This application investigates how 30 semiconductor stocks influence one another. It loads 30-minute, 1-hour, 4-hour or daily price bars, converts them to returns, and measures whether one stock's return is correlated with another's a chosen number of periods later. Correlations at or above a threshold become edges in a directed weighted graph, which is used to rank stocks by influence, find each stock's leaders and followers, and compare lags. You can use it from a window (`semiGUI`) or the terminal (`Main`). To run it, install Java 11 or later, open a terminal in the folder containing the `.java` files, and run `javac *.java` followed by `java Main`. The results describe historical co-movement, not causation, and are not trading advice.

**Documentation:** [JavaDoc](src/docs/index.html)

## How it fits together
 
`AlpacaMenu` downloads price data to a CSV. The user chooses analysis settings in `semiGUI` or `Main`, and `AnalysisConfig` holds them. `DataLoader` reads the CSV into hashmaps, `ReturnCalculator` computes percentage returns for the selected timeframe, and `CorrelationCalculator` measures how stock B moves after stock A at the selected lag. `GraphBuilder` turns those correlations into a directed, weighted graph, which `InfluenceRanking` uses to rank stocks and `StockAnalyzer` uses to find a stock's leaders and followers. `LagAnalyzer`, available from `Main`, shows how the correlations change across lags.

 
## Quick start
 
```bash
javac *.java
java Main        # terminal
java semiGUI     # window
```

## Visual

![Project Visualization](ss.png)

### Window
 
Pick a date range (the end date is not included), stocks, timeframe, lag, threshold and minimum observations. Then click **Overview** (graph statistics and 10 strongest edges), **Rankings** (both methods side by side) or **Stock profile** (one stock's ranks, top 5 leaders and top 5 followers).
 
### Terminal menu
 
`Main` offers graph statistics, both rankings, top-K followers and leaders, stock profiles, two-stock comparison, changing the analysis settings (option 8) and comparing lags (option 9).
 
## Example calls
 
`Main` takes optional arguments in this order: `csv timeframe lag threshold minObservations`.
 
| Command | What it does |
|---|---|
| `java Main` | Menu with default settings |
| `java Main data/semiconductor_prices_1Hour.csv 1Hour 2` | 1-hour bars, lag of 2 periods |
| `java Main data/semiconductor_prices_1Day.csv 1Day 1 0.1 60` | Daily bars, threshold 0.1, at least 60 observations |
| `java GraphBuilder 0.1` | Graph with a 0.1 threshold |
| `java GraphBuilder 0.05 1Day 2` | Daily graph at a 2-day lag (arguments: `threshold timeframe lag csv`) |
| `java CorrelationCalculator 4Hour 1` | Sample correlations (arguments: `timeframe lag csv`) |
| `java ReturnCalculator 1Hour` | Return counts (arguments: `timeframe csv`) |
| `java StockAnalyzer AMD 3` | Top 3 leaders and followers of AMD |
| `java InfluenceRanking` | Both rankings |
| `java DataLoader` | Record counts per stock |
 
`StockAnalyzer`, `InfluenceRanking` and `DataLoader` always read `data/semiconductor_prices.csv`. Commands that use other timeframes need that timeframe's CSV to be downloaded first.

### Comparing two stocks
 
Run `java Main`, choose option `7`, then enter `NVDA` and `TSM`:
 
```
LEAD-LAG COMPARISON
Timeframe: 30Min
Lag: 30 minutes
NVDA -> TSM: 0.4338 (n=541, in graph)
TSM -> NVDA: 0.0159 (n=553, not in graph)
```
 
### Downloading new data
 
Create a `.env` file containing your Alpaca key ID as `ID` and secret as `KEY`, keep it out of version control, then run:
 
```bash
java AlpacaMenu
```
 
Set tickers (`1`), start date (`2`), end date (`3`, not included) and timeframe (`4`), then download (`5`). The defaults are all 30 stocks, 30-minute bars, January 1, 2022 to December 13, 2026. Each timeframe is saved to its own file, `data/semiconductor_prices_<timeframe>.csv`.

| File | Role |
|---|---|
| `AlpacaMenu.java` | Terminal menu that downloads bars from Alpaca to CSV |
| `datacollection.py` | Alternative downloader using `yfinance` (regular hours only) |
| `semiGUI.java` | Window for choosing settings and viewing results |
| `AnalysisConfig.java` | Timeframe, lag, threshold, minimum observations and CSV path |
| `LagAnalyzer.java` | Compares correlations across lags |
| `PricePoint.java` | One timestamp and closing price |
| `DataLoader.java` | Reads and validates the CSV |
| `ReturnCalculator.java` | Turns prices into returns |
| `CorrelationCalculator.java` | Lagged Pearson correlation |
| `Edge.java`, `InfluenceGraph.java` | Directed weighted graph |
| `GraphBuilder.java` | Tests all pairs and applies the threshold |
| `InfluenceRanking.java` | Weighted out-degree and reversed PageRank |
| `StockAnalyzer.java` | Top-K leaders and followers |
| `Main.java` | Interactive command-line interface |
 

## 1. Returns
 
For closing price $P_t$:
 
$$r_t = \frac{P_t - P_{t-30}}{P_{t-30}}$$
 
**Why not use dollar changes?** A $5 move on a $100 stock is 5%. A $10 move on a $200 stock is also 5%. Percentages put stocks with different prices on the same scale.
 
## 2. Lead-lag correlation
 
To test whether $A$ leads $B$, we pair $A$'s return at time $t$ with $B$'s return 30 minutes later:
 
$$x_t = r^A_t, \qquad y_t = r^B_{t+30}$$
 
Only timestamps where both values exist are used. With $n$ matched pairs, we compute the Pearson correlation:
 
$$\rho_{A \to B} = \frac{\sum_{t}(x_t - \bar{x})(y_t - \bar{y})}{\sqrt{\sum_{t}(x_t - \bar{x})^2 \sum_{t}(y_t - \bar{y})^2}}$$
 
where
 
$$\bar{x} = \frac{1}{n}\sum_t x_t, \qquad \bar{y} = \frac{1}{n}\sum_t y_t$$
 
**Reading it:**
 
- The numerator is positive when both returns tend to be above (or below) their averages together.
- The denominator rescales by each series' spread, so $-1 \le \rho \le 1$ and volatile stocks do not win just by moving more.
- $+1$ is a perfect positive linear relationship, $0$ is no linear relationship, $-1$ is a perfect negative one.
 
## 3. Influence graph
 
- **Vertex:** a stock.
- **Edge** $A \to B$: added when $\rho_{A \to B} \ge \tau$, where $\tau = 0.03$ by default.
- **Weight:** $w(A, B) = \rho_{A \to B}$, stored with its observation count.
 
Negative correlations are left out because the graph models one kind of influence: B tending to move in the same direction as A. Positive weights are also required by both ranking methods.
 
There are $30 \times 29 = 870$ ordered pairs. At the default threshold, 171 become edges.
 
The graph keeps two adjacency lists, outgoing (whom does this stock lead?) and incoming (who leads it?), so either question can be answered without scanning every edge.
 
## 4. Rankings
 
### Weighted out-degree (direct influence)
 
$$S(A) = \sum_{B \,:\, A \to B} w(A, B)$$
 
A stock scores high by leading many stocks.
