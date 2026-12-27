import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Educational paper-trading simulator. Uses fictional prices; no brokerage connection. */
public class StockTradingApp {
    private static final Scanner IN = new Scanner(System.in);
    private static final Path SAVE = Paths.get("stock_portfolio.csv");
    private static final Market market = new Market();
    private static User user;

    public static void main(String[] args) {
        market.add(new Stock("ACME", "Acme Industries", 125.50));
        market.add(new Stock("NOVA", "Nova Energy", 82.25));
        market.add(new Stock("ORBT", "Orbit Technologies", 210.00));
        market.add(new Stock("RIVR", "River Foods", 46.80));
        user = new User("Demo Trader", 10000.00);
        load();
        System.out.println("=== PAPER STOCK TRADING (fictional market) ===");
        while (true) {
            System.out.println("\nCash: $" + money(user.cash) + " | 1 Quotes  2 Buy  3 Sell  4 Portfolio  5 Transactions  0 Save & Exit");
            String choice = prompt("Select: ");
            try {
                switch (choice) {
                    case "1": showQuotes(); break;
                    case "2": trade(true); break;
                    case "3": trade(false); break;
                    case "4": showPortfolio(); break;
                    case "5": showTransactions(); break;
                    case "0": save(); System.out.println("Saved to " + SAVE.toAbsolutePath()); return;
                    default: System.out.println("Choose a listed option.");
                }
            } catch (IllegalArgumentException ex) { System.out.println("Error: " + ex.getMessage()); }
        }
    }
    private static void showQuotes() {
        System.out.println("\nTicker | Company | Price");
        for (Stock s : market.stocks.values()) System.out.printf("%s | %s | $%.2f%n", s.symbol, s.name, s.price);
        System.out.println("Prices are sample values, not live market data.");
    }
    private static void trade(boolean buy) {
        showQuotes();
        String symbol = prompt("Ticker: ").trim().toUpperCase(Locale.ROOT);
        Stock stock = market.get(symbol);
        int quantity = Integer.parseInt(prompt("Whole shares: "));
        if (quantity <= 0) throw new IllegalArgumentException("Quantity must be positive.");
        double amount = stock.price * quantity;
        if (buy) {
            if (user.cash < amount) throw new IllegalArgumentException("Not enough cash.");
            user.cash -= amount; user.shares.merge(symbol, quantity, Integer::sum);
        } else {
            int held = user.shares.getOrDefault(symbol, 0);
            if (held < quantity) throw new IllegalArgumentException("You do not own enough shares.");
            user.cash += amount;
            if (held == quantity) user.shares.remove(symbol); else user.shares.put(symbol, held - quantity);
        }
        user.transactions.add(new Transaction(buy ? "BUY" : "SELL", symbol, quantity, stock.price));
        System.out.printf("%s complete: %d %s at $%.2f (total $%.2f).%n", buy ? "Buy" : "Sale", quantity, symbol, stock.price, amount);
        save();
    }
    private static void showPortfolio() {
        double value = 0;
        System.out.println("\nPortfolio for " + user.name);
        if (user.shares.isEmpty()) System.out.println("No shares held.");
        for (Map.Entry<String,Integer> e : user.shares.entrySet()) {
            Stock s = market.get(e.getKey()); double holding = s.price * e.getValue(); value += holding;
            System.out.printf("%s: %d shares x $%.2f = $%.2f%n", s.symbol, e.getValue(), s.price, holding);
        }
        double total = value + user.cash;
        System.out.printf("Cash $%.2f | Holdings $%.2f | Total $%.2f | P/L vs $10,000 starting cash: $%.2f%n", user.cash, value, total, total - 10000.0);
    }
    private static void showTransactions() {
        if (user.transactions.isEmpty()) { System.out.println("No transactions yet."); return; }
        for (Transaction t : user.transactions) System.out.printf("%s | %s | %s %d at $%.2f | $%.2f%n", t.time, t.type, t.symbol, t.quantity, t.price, t.price*t.quantity);
    }
    private static String prompt(String text) { System.out.print(text); return IN.nextLine(); }
    private static String money(double d) { return String.format(Locale.US, "%.2f", d); }
    private static void save() {
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(SAVE))) {
            w.println("CASH," + user.cash);
            user.shares.forEach((s,q) -> w.println("SHARE," + s + "," + q));
            for (Transaction t : user.transactions) w.println("TX," + t.type + "," + t.symbol + "," + t.quantity + "," + t.price + "," + t.time);
        } catch (IOException e) { System.out.println("Could not save: " + e.getMessage()); }
    }
    private static void load() {
        if (!Files.exists(SAVE)) return;
        try {
            for (String line : Files.readAllLines(SAVE)) {
                String[] p = line.split(",", 6);
                if (p[0].equals("CASH")) user.cash = Double.parseDouble(p[1]);
                else if (p[0].equals("SHARE")) user.shares.put(p[1], Integer.parseInt(p[2]));
                else if (p[0].equals("TX")) user.transactions.add(new Transaction(p[1], p[2], Integer.parseInt(p[3]), Double.parseDouble(p[4]), p.length > 5 ? p[5] : ""));
            }
            System.out.println("Loaded saved portfolio.");
        } catch (Exception e) { System.out.println("Saved portfolio could not be read; starting fresh."); user = new User("Demo Trader", 10000.0); }
    }
    static class Stock { final String symbol, name; final double price; Stock(String s,String n,double p){symbol=s;name=n;price=p;} }
    static class Market { final Map<String,Stock> stocks = new LinkedHashMap<>(); void add(Stock s){stocks.put(s.symbol,s);} Stock get(String s){Stock x=stocks.get(s);if(x==null)throw new IllegalArgumentException("Unknown ticker.");return x;} }
    static class User { final String name; double cash; final Map<String,Integer> shares=new LinkedHashMap<>(); final List<Transaction> transactions=new ArrayList<>(); User(String n,double c){name=n;cash=c;} }
    static class Transaction {
        final String type,symbol,time; final int quantity; final double price;
        Transaction(String t,String s,int q,double p){this(t,s,q,p,LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));}
        Transaction(String t,String s,int q,double p,String tm){type=t;symbol=s;quantity=q;price=p;time=tm;}
    }
}
