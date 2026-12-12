// Runs the production retry/purchase methods with an isolated auction/inventory fixture.
// Minecraft and network operations are replaced with observable counters; no server is contacted.
const fs = require('node:fs');
const path = require('node:path');
const cp = require('node:child_process');
const source = fs.readFileSync(path.resolve(__dirname, '../src/main/java/ru/recoin/implement/features/modules/misc/Collector.java'), 'utf8');
function method(name) {
  const start = source.search(new RegExp('    private (?:static )?[\\w<>]+ ' + name + '\\('));
  if (start < 0) throw new Error('Production method missing: ' + name);
  let open = source.indexOf('{', start), depth = 1, end = open + 1;
  for (; end < source.length && depth; end++) {
    if (source[end] === '{') depth++;
    if (source[end] === '}') depth--;
  }
  return source.slice(start, end);
}
const dir = fs.mkdtempSync(path.join(process.env.TEMP, 'recoin-collector-regression-'));
const java = `
import java.util.List;

public class CollectorRetryRegression {
    private static final long PURCHASE_TIMEOUT = 8000L;
    int retryFailures, lastPageScanned, expectedPage, clicks, closes;
    long nextAction, deadline;
    boolean wokeForSearch, refreshRequested, purchaseRetryRequested;
    String status;
    java.util.List<CollectorItem> queue = java.util.List.of();
    java.util.function.LongConsumer priceCallback;
    CollectorItem current = new CollectorItem();
    GenericContainerScreen ownedScreen;
    Offer cheapest, selectedOffer;
    Purchase purchase;
    MockClient mc = new MockClient();
    long confirmationCost = 100;
    private static class CollectorItem { int target() { return 2; } String name() { return "Предмет"; } }
    private record Offer(long price, Object stack) {}
    private record Purchase(Offer offer, int inventoryBefore, long deadline, boolean confirmed) {}
    private static class MockClient { Object currentScreen; }
    private static class GenericContainerScreen {
        String title = "подтверждение";
        FakeText getTitle() { return new FakeText(title); }
        Menu getScreenHandler() { return new Menu(); }
    }
    private record FakeText(String value) { String getString() { return value; } }
    private static class Menu { Cursor getCursorStack() { return new Cursor(); } }
    private static class Cursor { boolean isEmpty() { return true; } }
    private static class Slot { int id; }
    private static class AntiAFK { static void wakeForInteraction() {} }
    private String normalize(String s) { return s.toLowerCase(java.util.Locale.ROOT); }
    private boolean isConfirmation(String s) { return s.contains("подтверждение"); }
    private boolean isResults(String s) { return s.contains("аукцион"); }
    private Slot confirmationButton(Menu menu) { return new Slot(); }
    private long confirmationPrice(Menu menu, Slot button, Object expected) { return confirmationCost; }
    private void click(Menu menu, int slot) { clicks++; }
    private void closeAuction() { closes++; }
    private void report(String s) { status = s; }
    private void delay(long base, long jitter) { nextAction = System.currentTimeMillis() + base; }
    ${['onGameMessage', 'retrySearch', 'resetScan', 'retryWait', 'tickPurchase', 'finish'].map(method).join('\n')}
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private static CollectorRetryRegression pending(boolean confirmed) {
        var fixture = new CollectorRetryRegression();
        fixture.mc.currentScreen = new GenericContainerScreen();
        fixture.purchase = new Purchase(new Offer(100, new Object()), 0, System.currentTimeMillis() + 8000, confirmed);
        return fixture;
    }
    public static void main(String[] args) {
        // Server rejection must undo the confirmation latch and respect the cooldown.
        var rejected = pending(true);
        rejected.onGameMessage("[ошибка] не так быстро..");
        check(!rejected.purchase.confirmed && rejected.purchaseRetryRequested, "confirmation remains latched after rejection");
        rejected.tickPurchase(System.currentTimeMillis(), 0);
        check(rejected.clicks == 0 && rejected.closes == 0, "click/close occurred during server cooldown");
        rejected.tickPurchase(rejected.nextAction + 1, 0);
        check(rejected.clicks == 1 && rejected.purchase.confirmed, "confirmation was not retried after cooldown");
        rejected.tickPurchase(rejected.nextAction + 2, 0);
        check(rejected.clicks == 1, "unacknowledged confirmation was spammed");
        // A late inventory update wins even while the retry timer is pending.
        var late = pending(true);
        late.onGameMessage("не так быстро");
        late.tickPurchase(System.currentTimeMillis(), 2);
        check(late.purchase == null && late.clicks == 0 && late.closes == 0 && !late.refreshRequested,
                "late successful delivery caused another purchase/closed the auction");
        // Partial delivery must keep the same auction and replenish the remaining amount.
        var partial = pending(true);
        partial.tickPurchase(System.currentTimeMillis(), 1);
        check(partial.purchase == null && partial.current != null && partial.closes == 0 && partial.refreshRequested,
                "partial delivery abandoned the auction or the current item");
        // No listing / missing acknowledgement must never skip the current item or close its auction.
        var missing = pending(true);
        var item = missing.current;
        var screen = missing.mc.currentScreen;
        missing.purchase = new Purchase(missing.purchase.offer, 0, 0, true);
        missing.tickPurchase(System.currentTimeMillis(), 0);
        check(missing.current == item && missing.mc.currentScreen == screen && missing.closes == 0
                && missing.refreshRequested, "timeout stopped collection or closed the auction");
        for (int i = 0; i < 50; i++) missing.retrySearch("лот отсутствует");
        check(missing.current == item && missing.closes == 0 && missing.retryFailures == 3,
                "repeated search was capped/stopped or backoff overflowed");
        // Return from a rejected listing to the results without clicking an obsolete offer.
        var listing = pending(false);
        ((GenericContainerScreen) listing.mc.currentScreen).title = "аукцион";
        listing.onGameMessage("слишком быстро");
        listing.tickPurchase(listing.nextAction + 1, 0);
        check(listing.purchase == null && listing.refreshRequested && listing.clicks == 0 && listing.closes == 0,
                "listing retry clicked immediately or closed results");
        // Existing price and funds guards must continue to stop the purchase.
        var expensive = pending(false);
        expensive.confirmationCost = 101;
        expensive.tickPurchase(System.currentTimeMillis(), 0);
        check(expensive.current == null && expensive.clicks == 0, "raised price was accepted");
        var funds = pending(false);
        funds.onGameMessage("недостаточно монет");
        check(funds.current == null && funds.clicks == 0, "insufficient balance did not stop collection");
        System.out.println("PASS: cooldown, reconfirmation, no spam, late/partial delivery, timeout, unlimited retries, listing recovery, price and funds guards");
    }
}
`;
fs.writeFileSync(path.join(dir, 'CollectorRetryRegression.java'), java);
for (const [command, args] of [['javac', ['-encoding', 'UTF-8', path.join(dir, 'CollectorRetryRegression.java')]], ['java', ['-cp', dir, 'CollectorRetryRegression']]]) {
  const result = cp.spawnSync(command, args, { encoding: 'utf8' });
  if (result.stdout) process.stdout.write(result.stdout);
  if (result.stderr) process.stderr.write(result.stderr);
  if (result.status !== 0) process.exit(result.status || 1);
}
