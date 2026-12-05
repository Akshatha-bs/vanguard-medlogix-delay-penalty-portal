import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** What happened to a file or a manual entry: counts, and a reason for every rejected row. */
public class IngestReport {
    /** One row that was not stored. */
    public record Rejected(int line, String deliveryId, String reason, boolean duplicate) { }

    public final String source;
    public int rowsRead;
    public int accepted;
    public int late;
    public int onTime;
    public BigDecimal penaltyAdded = BigDecimal.ZERO;
    public final List<Rejected> rejected = new ArrayList<>();
    public String warning;                       // for example: audit log could not be written

    public IngestReport(String source) { this.source = source; }

    public int duplicates() {
        int n = 0;
        for (Rejected r : rejected) if (r.duplicate()) n++;
        return n;
    }

    public int otherRejects() { return rejected.size() - duplicates(); }
}
