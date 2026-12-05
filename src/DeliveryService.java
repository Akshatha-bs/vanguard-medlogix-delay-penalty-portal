import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Reads delivery rows, checks them, calculates delay and penalty, and saves the result.
 * Edge cases: duplicate IDs (in the same file or already stored), missing timestamps and
 * negative payouts are rejected with a reason. A bad row never stops the good rows and
 * never crashes the program. Running the same file twice cannot double count anything.
 */
public class DeliveryService {
    private final DeliveryStore store;
    private final AuditLog audit;
    private final Supplier<LocalDateTime> clock;     // lets tests use a fixed time
    private final Map<String, ProcessedDelivery> deliveries = new LinkedHashMap<>();

    public DeliveryService(DeliveryStore store, AuditLog audit, Supplier<LocalDateTime> clock) throws IOException {
        this.store = store;
        this.audit = audit;
        this.clock = clock;
        for (ProcessedDelivery pd : store.load()) deliveries.put(pd.delivery().id(), pd);   // restore after restart
    }

    public Collection<ProcessedDelivery> all() { return new ArrayList<>(deliveries.values()); }

    public AuditLog getAudit() { return audit; }

    // ------------------------------------------------------------ ingestion

    /** Reads a CSV file. A missing file is reported as an IOException; bad rows are not. */
    public IngestReport ingestFile(Path file) throws IOException {
        if (!Files.exists(file)) throw new IOException("File not found: " + file);
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        return ingestLines(lines, file.getFileName().toString());
    }

    /** One delivery typed by the user: goes through exactly the same checks. */
    public IngestReport addManual(List<String> fields) throws IOException {
        return ingestLines(List.of(CsvUtil.join(fields)), "manual entry");
    }

    IngestReport ingestLines(List<String> lines, String source) throws IOException {
        IngestReport report = new IngestReport(source);
        List<ProcessedDelivery> batch = new ArrayList<>();
        List<AuditEntry> entries = new ArrayList<>();
        LocalDateTime now = clock.get();
        boolean headerChecked = false;

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (i == 0) line = line.replace("\uFEFF", "");              // remove a possible BOM
            if (line.isBlank()) continue;
            int lineNo = i + 1;
            List<String> fields = CsvUtil.parseLine(line);
            if (!headerChecked) {
                headerChecked = true;
                if (fields.get(0).equalsIgnoreCase("delivery_id")) continue;   // skip the header row
            }
            report.rowsRead++;
            try {
                Delivery d = DeliveryParser.parse(fields);
                ProcessedDelivery existing = deliveries.get(d.id());
                if (existing != null) {
                    String why = describeDuplicate(existing.delivery(), d);
                    report.rejected.add(new IngestReport.Rejected(lineNo, d.id(), why, true));
                    entries.add(new AuditEntry(now, "DUPLICATE", d.id(), d.vendor(), why, source));
                    continue;
                }
                PenaltyResult r = DelayPenaltyRule.evaluate(d);
                ProcessedDelivery pd = new ProcessedDelivery(d, r, now, source);
                deliveries.put(d.id(), pd);
                batch.add(pd);
                report.accepted++;
                if (r.late()) { report.late++; report.penaltyAdded = report.penaltyAdded.add(r.penalty()); }
                else report.onTime++;
                entries.add(new AuditEntry(now, "ACCEPTED", d.id(), d.vendor(), describe(d, r), source));
            } catch (ValidationException e) {
                report.rejected.add(new IngestReport.Rejected(lineNo, e.getDeliveryIdGuess(), e.getMessage(), false));
                String vendor = fields.size() > 2 ? fields.get(2) : "";
                entries.add(new AuditEntry(now, "REJECTED", e.getDeliveryIdGuess(), vendor,
                        "Line " + lineNo + ": " + e.getMessage(), source));
            }
        }

        try {
            if (!batch.isEmpty()) store.save(deliveries.values());
        } catch (IOException e) {                                       // undo the batch if saving fails
            for (ProcessedDelivery pd : batch) deliveries.remove(pd.delivery().id());
            throw new IOException("Could not save deliveries, nothing was changed: " + e.getMessage());
        }
        try {
            audit.append(entries);
        } catch (IOException e) {
            report.warning = "Deliveries were saved but the audit log could not be written: " + e.getMessage();
        }
        return report;
    }

    private String describeDuplicate(Delivery stored, Delivery incoming) {
        boolean same = stored.contractId().equals(incoming.contractId())
                && stored.vendorKey().equals(incoming.vendorKey())
                && stored.scheduled().equals(incoming.scheduled())
                && stored.actual().equals(incoming.actual())
                && stored.payout().compareTo(incoming.payout()) == 0;
        if (same) return "Duplicate delivery ID " + incoming.id() + " (same data as the stored record, ignored)";
        return "Duplicate delivery ID " + incoming.id() + " with DIFFERENT data (stored payout "
                + stored.payout().toPlainString() + ", new payout " + incoming.payout().toPlainString()
                + "). Original kept, please check";
    }

    private String describe(Delivery d, PenaltyResult r) {
        return "payout=" + d.payout().toPlainString() + "; scheduled=" + d.scheduled() + "; actual=" + d.actual()
                + "; " + (r.late() ? "LATE by " + r.delayMinutes() + " min" : "on time")
                + "; penalty=" + r.penalty().toPlainString() + "; net=" + r.netPayable().toPlainString();
    }
}
