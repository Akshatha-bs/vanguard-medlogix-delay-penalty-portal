import java.time.LocalDateTime;

/**
 * One line of the audit trail: what the system decided about one row, and why.
 * action is ACCEPTED, REJECTED or DUPLICATE.
 */
public record AuditEntry(LocalDateTime time, String action, String deliveryId,
                         String vendor, String details, String source) { }
