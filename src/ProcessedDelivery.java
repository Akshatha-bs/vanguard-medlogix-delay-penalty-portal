import java.time.LocalDateTime;

/** A delivery together with its calculated result, when it was processed and from which file. */
public record ProcessedDelivery(Delivery delivery, PenaltyResult result,
                                LocalDateTime processedAt, String source) { }
