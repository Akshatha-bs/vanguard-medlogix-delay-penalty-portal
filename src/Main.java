import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;

/**
 * Start of the program.
 * Run:  java -cp out Main            (data saved in the folder "data")
 *       java -cp out Main mydata     (data saved in the folder "mydata")
 */
public class Main {
    public static void main(String[] args) {
        Path folder = Path.of(args.length > 0 ? args[0] : "data");
        try {
            DeliveryStore store = new DeliveryStore(folder);
            AuditLog audit = new AuditLog(folder);
            DeliveryService service = new DeliveryService(store, audit, LocalDateTime::now);
            new ConsoleUI(service, new ReportService(service)).run();
        } catch (IOException e) {
            System.out.println("Could not start: " + e.getMessage());
        }
    }
}
