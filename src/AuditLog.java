import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The audit trail (audit_log.csv). It is APPEND-ONLY: lines are added and never
 * changed or deleted, so we can always show how every number was calculated.
 */
public class AuditLog {
    private static final String HEADER = "time,action,delivery_id,vendor,details,source";
    private final Path file;

    public AuditLog(Path folder) throws IOException {
        Files.createDirectories(folder);
        this.file = folder.resolve("audit_log.csv");
    }

    public void append(List<AuditEntry> entries) throws IOException {
        if (entries.isEmpty()) return;
        List<String> lines = new ArrayList<>();
        if (!Files.exists(file)) lines.add(HEADER);
        for (AuditEntry e : entries) {
            lines.add(CsvUtil.join(Arrays.asList(e.time().toString(), e.action(), e.deliveryId(),
                    e.vendor(), e.details(), e.source())));
        }
        Files.write(file, lines, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    public List<AuditEntry> readAll() throws IOException {
        List<AuditEntry> list = new ArrayList<>();
        if (!Files.exists(file)) return list;
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) continue;
            try {
                List<String> p = CsvUtil.parseLine(lines.get(i));
                list.add(new AuditEntry(LocalDateTime.parse(p.get(0)), p.get(1), p.get(2), p.get(3), p.get(4), p.get(5)));
            } catch (RuntimeException e) {
                throw new IOException("audit_log.csv has a bad line " + (i + 1));
            }
        }
        return list;
    }
}
