package me.gaurang.sellmod.core.listing;

import me.gaurang.sellmod.core.config.ModConfig;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tracks KingMC auction-house listings using the server's own confirmation
 * and purchase messages. The counter is persisted in sellmod.json.
 *
 * The initial count must be synchronized by the player because a client mod
 * cannot infer listings that existed before it was installed.
 */
public final class ListingTracker {
    public static final int MAX_ACTIVE_LISTINGS = 15;
    private static final long PENDING_TIMEOUT_MS = 120_000L;

    private static final Pattern LISTING_CREATED = Pattern.compile(
            "(?is)\\bBạn\\s+đã\\s+bán\\s+x?(\\d+)\\s+\\[([^\\]]+)]"
                    + ".*?giá\\s*:?\\s*\\$\\s*([\\d.,]+\\s*[KMB]?)");
    private static final Pattern LISTING_PURCHASED = Pattern.compile(
            "(?is)([\\p{L}\\p{N}_]+)\\s+đã\\s+mua\\s+\\[([^\\]]+)]\\s+của\\s+bạn");
    private static final Pattern RECEIVED_MONEY = Pattern.compile(
            "(?is)Bạn\\s+nhận\\s+được\\s*:?\\s*\\$\\s*([\\d.,]+\\s*[KMB]?)");

    private static final Deque<Long> pendingExpirations = new ArrayDeque<>();
    private static String lastMessage;
    private static long lastMessageAt;
    private static String waitingPaymentItem;
    private static String waitingPaymentBuyer;
    private static long waitingPaymentUntil;

    private ListingTracker() {
    }

    public enum ReservationResult {
        RESERVED,
        BASELINE_REQUIRED,
        LIMIT_REACHED
    }

    /** Reserve one slot before sending /ah sell, so multiple pending confirms cannot exceed 15. */
    public static synchronized ReservationResult reserveListing() {
        expirePending();
        ModConfig config = ModConfig.INSTANCE;
        if (config == null || !config.listingCountInitialized) {
            return ReservationResult.BASELINE_REQUIRED;
        }
        if (config.activeListings + pendingExpirations.size() >= MAX_ACTIVE_LISTINGS) {
            return ReservationResult.LIMIT_REACHED;
        }
        pendingExpirations.addLast(System.currentTimeMillis() + PENDING_TIMEOUT_MS);
        return ReservationResult.RESERVED;
    }

    public static synchronized void setCurrentListings(int count) {
        ModConfig config = ModConfig.INSTANCE;
        if (config == null) return;
        config.activeListings = Math.max(0, Math.min(MAX_ACTIVE_LISTINGS, count));
        config.listingCountInitialized = true;
        pendingExpirations.clear();
        config.save();
    }

    public static synchronized int activeListings() {
        return ModConfig.INSTANCE == null ? 0 : ModConfig.INSTANCE.activeListings;
    }

    public static synchronized boolean baselineInitialized() {
        return ModConfig.INSTANCE != null && ModConfig.INSTANCE.listingCountInitialized;
    }

    public static synchronized int pendingListings() {
        expirePending();
        return pendingExpirations.size();
    }

    public static synchronized void tick() {
        expirePending();
    }

    /** Processes only the two sale lifecycle messages visible in KingMC chat. */
    public static synchronized SaleNotice processServerMessage(String message) {
        if (message == null || message.isBlank() || ModConfig.INSTANCE == null) return null;

        long now = System.currentTimeMillis();
        if (message.equals(lastMessage) && now - lastMessageAt < 1_000L) return null;
        lastMessage = message;
        lastMessageAt = now;

        Matcher created = LISTING_CREATED.matcher(message);
        if (created.find()) {
            expirePending();
            if (ModConfig.INSTANCE.listingCountInitialized) {
                if (!pendingExpirations.isEmpty()) pendingExpirations.removeFirst();
                ModConfig.INSTANCE.activeListings = Math.min(MAX_ACTIVE_LISTINGS,
                        ModConfig.INSTANCE.activeListings + 1);
                ModConfig.INSTANCE.save();
            }
            String quantity = created.group(1);
            String item = created.group(2).trim();
            String price = created.group(3).replaceAll("\\s+", "");
            return new SaleNotice(SaleNotice.Type.LISTED,
                    "Đã đăng lên chợ",
                    quantity + " × " + item + " • Giá: $" + price);
        }

        Matcher purchased = LISTING_PURCHASED.matcher(message);
        if (purchased.find()) {
            if (ModConfig.INSTANCE.listingCountInitialized) {
                ModConfig.INSTANCE.activeListings = Math.max(0,
                        ModConfig.INSTANCE.activeListings - 1);
                ModConfig.INSTANCE.save();
            }
            String buyer = purchased.group(1);
            String item = purchased.group(2).trim();
            Matcher money = RECEIVED_MONEY.matcher(message);
            if (money.find()) {
                waitingPaymentItem = null;
                waitingPaymentBuyer = null;
                return new SaleNotice(SaleNotice.Type.PURCHASED,
                        "Có người mua hàng",
                        buyer + " mua " + item + " • Nhận: $" + money.group(1).replaceAll("\\s+", ""));
            }
            // KingMC may send the buyer line and the payment line as separate chat messages.
            waitingPaymentBuyer = buyer;
            waitingPaymentItem = item;
            waitingPaymentUntil = now + 10_000L;
            return new SaleNotice(SaleNotice.Type.PURCHASED,
                    "Có người mua hàng",
                    buyer + " mua " + item);
        }

        Matcher moneyOnly = RECEIVED_MONEY.matcher(message);
        if (waitingPaymentItem != null && now <= waitingPaymentUntil && moneyOnly.find()) {
            String item = waitingPaymentItem;
            String buyer = waitingPaymentBuyer;
            waitingPaymentItem = null;
            waitingPaymentBuyer = null;
            return new SaleNotice(SaleNotice.Type.PAYMENT,
                    "Đã nhận tiền",
                    item + " • " + buyer + " • Nhận: $" + moneyOnly.group(1).replaceAll("\\s+", ""));
        }
        if (waitingPaymentItem != null && now > waitingPaymentUntil) {
            waitingPaymentItem = null;
            waitingPaymentBuyer = null;
        }
        return null;
    }

    private static void expirePending() {
        long now = System.currentTimeMillis();
        while (!pendingExpirations.isEmpty() && pendingExpirations.peekFirst() <= now) {
            pendingExpirations.removeFirst();
        }
    }

    public record SaleNotice(Type type, String title, String detail) {
        public enum Type { LISTED, PURCHASED, PAYMENT }
    }
}
