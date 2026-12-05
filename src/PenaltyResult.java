import java.math.BigDecimal;

/** The outcome of the delay rule for one delivery. */
public record PenaltyResult(boolean late, long delayMinutes, BigDecimal penalty, BigDecimal netPayable) { }
