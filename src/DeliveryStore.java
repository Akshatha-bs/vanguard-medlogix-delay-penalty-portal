import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Saves and loads every processed delivery in deliveries.csv.
 * Only this class knows that file's format.
 * Save writes a temporary file first and then renames it, so a crash while saving
 * cannot damage the existing file.
 */
public class DeliveryStore {
    private static final String HEADER =
            "delivery_id,contract_id,vendor,scheduled_time,actual_time,payout,late,delay_minutes,penalty,net_payable,processed_at,source";

    private final Path file;

    public DeliveryStore(Path folder) throws IOException {
        Files.createDirectories(folder);
        this.file = folder.resolve("deliveries.csv");
    }

    public List<ProcessedDelivery> load() throws IOException {
        List<ProcessedDelivery> list = new ArrayList<>();
        if (!Files.exists(file)) return list;
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        for (int i = 1; i < lines.size(); i++) {                       // line 0 is the header
            if (lines.get(i).isBlank()) continue;
            try {
                List<String> p = CsvUtil.parseLine(lines.get(i));
                Delivery d = new Delivery(p.get(0), p.get(1), p.get(2), LocalDateTime.parse(p.get(3)),
                        LocalDateTime.parse(p.get(4)), new BigDecimal(p.get(5)));
                PenaltyResult r = new PenaltyResult(Boolean.parseBoolean(p.get(6)), Long.parseLong(p.get(7)),
                        new BigDecimal(p.get(8)), new BigDecimal(p.get(9)));
                list.add(new ProcessedDelivery(d, r, LocalDateTime.parse(p.get(10)), p.get(11)));
            } catch (RuntimeException e) {
                throw new IOException("deliveries.csv has a bad line " + (i + 1) + ": " + lines.get(i));
            }
        }
        return list;
    }

    public void save(Collection<ProcessedDelivery> all) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        for (ProcessedDelivery pd : all) {
            Delivery d = pd.delivery();
            PenaltyResult r = pd.result();
            lines.add(CsvUtil.join(Arrays.asList(d.id(), d.contractId(), d.vendor(),
                    d.scheduled().toString(), d.actual().toString(), d.payout().toPlainString(),
                    String.valueOf(r.late()), String.valueOf(r.delayMinutes()),
                    r.penalty().toPlainString(), r.netPayable().toPlainString(),
                    pd.processedAt().toString(), pd.source())));
        }
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(temp, lines, StandardCharsets.UTF_8);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
