# CS62-SEMICONDUCT
A project that investigates and quantifies the influence between different semiconductor assets.

**Question:** when stock A moves, does stock B tend to move the same way 30 minutes later?
 
This application investigates how 30 semiconductor stocks influence one another. It loads 30-minute price bars from a CSV, converts them to returns, and measures whether each stock's return is correlated with another stock's return 30 minutes later. Positive correlations of at least 0.03 become edges in a directed weighted graph, which is used to rank stocks by influence (weighted out-degree and reversed PageRank), find each stock's top leaders and followers, and compare pairs. To run it, install Java 11 or later, open a terminal in the folder containing the `.java` files (with the data at `data/semiconductor_prices.csv`), and run `javac *.java` followed by `java Main`. The results describe historical co-movement, not causation, and are not trading advice.

**Documentation:** [JavaDoc](src/docs/index.html)

## 1. Returns
 
For closing price $P_t$:
 
$$r_t = \frac{P_t - P_{t-30}}{P_{t-30}}$$
 
**Why not use dollar changes?** A $5 move on a $100 stock is 5%. A $10 move on a $200 stock is also 5%. Percentages put stocks with different prices on the same scale.
 
**Gap rule:** a return is computed only when two consecutive bars are exactly 30 minutes apart. This stops overnight jumps and missing bars from being treated as 30-minute moves. Each return is stored under the later bar's timestamp.
 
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
 
**Why the lag gives direction:** ordinary correlation is symmetric. Shifting one series makes it asymmetric, so $\rho_{A \to B}$ and $\rho_{B \to A}$ are computed separately and usually differ.
 
**Safeguards:** the result is undefined if there are fewer than 30 matched pairs or either series has zero variance. Values are clamped to $[-1, 1]$ to absorb floating-point rounding.
 
## 3. Influence graph
 
- **Vertex:** a stock. All 30 are included, even with no edges.
- **Edge** $A \to B$: added when $\rho_{A \to B} \ge \tau$, where $\tau = 0.03$ by default.
- **Weight:** $w(A, B) = \rho_{A \to B}$, stored with its observation count.
 
Negative correlations are left out because the graph models one kind of influence: B tending to move in the same direction as A. Positive weights are also required by both ranking methods.
 
There are $30 \times 29 = 870$ ordered pairs. At the default threshold, 171 become edges.
 
The graph keeps two adjacency lists, outgoing (whom does this stock lead?) and incoming (who leads it?), so either question can be answered without scanning every edge.
 
## 4. Rankings
 
### Weighted out-degree (direct influence)
 
$$S(A) = \sum_{B \,:\, A \to B} w(A, B)$$
 
A stock scores high by leading many stocks, leading them strongly, or both.