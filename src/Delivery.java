import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One delivery as the client sends it: what was promised and what really happened.
 * "record" is a short way (Java 16+) to write a class that only holds values.
 *   scheduled = the promised delivery time (the SLA deadline)
 *   payout    = the amount payable to the vendor for this delivery
 */
public record Delivery(String id, String contractId, String vendor,
                       LocalDateTime scheduled, LocalDateTime actual, BigDecimal payout) {

    /** Vendors are grouped ignoring upper/lower case. */
    public String vendorKey() { return vendor.toUpperCase(); }
}
