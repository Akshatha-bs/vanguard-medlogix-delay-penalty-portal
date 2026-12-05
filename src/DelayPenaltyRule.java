import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

/**
 * The delay and penalty rule. The ONLY place that decides "late" and "how much penalty".
 * Rule from the client: a delivery that arrives after its promised time loses a flat 5%
 * of that delivery's vendor payout.
 * ASSUMPTION (ask the client): the promised time is scheduled_time, with no grace period.
 * If the client allows a grace period, change GRACE_MINUTES only.
 * Money uses BigDecimal (never double) so there are no rounding surprises.
 */
public final class DelayPenaltyRule {
    public static final int PENALTY_PERCENT = 5;
    public static final int GRACE_MINUTES = 0;

    private DelayPenaltyRule() { }

    public static PenaltyResult evaluate(Delivery d) {
        boolean late = d.actual().isAfter(d.scheduled().plusMinutes(GRACE_MINUTES));
        long delay = 0;
        if (late) {
            long seconds = Duration.between(d.scheduled(), d.actual()).getSeconds();
            delay = (seconds + 59) / 60;                       // round up to whole minutes
        }
        BigDecimal penalty = BigDecimal.ZERO.setScale(2);
        if (late) {
            penalty = d.payout().multiply(BigDecimal.valueOf(PENALTY_PERCENT))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        }
        return new PenaltyResult(late, delay, penalty, d.payout().subtract(penalty));
    }
}
