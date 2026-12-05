import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Turns one CSV row into a Delivery, or explains clearly why it cannot.
 * Edge cases handled here (never a crash): wrong column count, missing or invalid
 * delivery ID, missing or invalid timestamps, payout that is not a number or is negative.
 * Row layout: delivery_id, contract_id, vendor, scheduled_time, actual_time, payout_amount
 */
public final class DeliveryParser {
    public static final int COLUMNS = 6;

    private DeliveryParser() { }

    public static Delivery parse(List<String> f) throws ValidationException {
        String rawId = f.isEmpty() ? "" : f.get(0).trim();
        if (f.size() != COLUMNS)
            throw new ValidationException("Expected " + COLUMNS + " columns but found " + f.size(), rawId);
        if (rawId.isEmpty())
            throw new ValidationException("Missing delivery_id", "");
        if (!rawId.matches("[A-Za-z0-9_-]{1,30}"))
            throw new ValidationException("Invalid delivery_id '" + rawId + "' (letters, digits, - and _ only)", rawId);
        String id = rawId.toUpperCase();

        String contract = text(f.get(1), "contract_id", 40, id);
        String vendor = text(f.get(2), "vendor", 60, id);
        LocalDateTime scheduled = time(f.get(3), "scheduled_time", id);
        LocalDateTime actual = time(f.get(4), "actual_time", id);
        BigDecimal payout = amount(f.get(5), id);
        return new Delivery(id, contract.toUpperCase(), vendor, scheduled, actual, payout);
    }

    private static String text(String value, String name, int max, String id) throws ValidationException {
        String t = value == null ? "" : value.trim().replaceAll("\\s+", " ");
        if (t.isEmpty()) throw new ValidationException("Missing " + name, id);
        if (t.length() > max) throw new ValidationException(name + " is too long (maximum " + max + " characters)", id);
        return t;
    }

    private static LocalDateTime time(String value, String name, String id) throws ValidationException {
        String t = value == null ? "" : value.trim();
        if (t.isEmpty()) throw new ValidationException("Missing " + name, id);
        try {
            return LocalDateTime.parse(t.replace(' ', 'T'));
        } catch (RuntimeException e) {
            throw new ValidationException("Invalid " + name + " '" + t + "' (use yyyy-MM-dd HH:mm)", id);
        }
    }

    private static BigDecimal amount(String value, String id) throws ValidationException {
        String t = value == null ? "" : value.trim();
        if (t.isEmpty()) throw new ValidationException("Missing payout_amount", id);
        String cleaned = t.replace(",", "").replace("\u20B9", "").replaceAll("(?i)rs\\.?", "").trim();
        BigDecimal amount;
        try {
            amount = new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            throw new ValidationException("payout_amount '" + t + "' is not a number", id);
        }
        if (amount.signum() < 0)
            throw new ValidationException("Negative payout (" + t + ") is not allowed", id);
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
