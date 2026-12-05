import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/** Menus, typing and printing only. All rules live in the service and rule classes. */
public class ConsoleUI {
    private final DeliveryService service;
    private final ReportService reports;
    private final Scanner in = new Scanner(System.in);

    public ConsoleUI(DeliveryService service, ReportService reports) {
        this.service = service;
        this.reports = reports;
    }

    private static class InputEnded extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    public void run() {
        System.out.println("==================================================");
        System.out.println(" Vanguard MedLogix - Contract & Delay Penalty Portal");
        System.out.println(" Version 1.0");
        System.out.println("==================================================");
        try {
            while (true) {
                printMenu();
                String choice = read("Choose an option: ").trim();
                try {
                    switch (choice) {
                        case "1": loadFile(); break;
                        case "2": addManual(); break;
                        case "3": viewLog(); break;
                        case "4": vendorStatement(); break;
                        case "5": vendorDetail(); break;
                        case "6": lateReport(); break;
                        case "7": contractSummary(); break;
                        case "8": auditTrail(false); break;
                        case "9": auditTrail(true); break;
                        case "0": System.out.println("Goodbye!"); return;
                        default: System.out.println("Invalid option. Please type a number from the menu.");
                    }
                } catch (IOException e) {
                    System.out.println("FILE ERROR: " + e.getMessage());
                }
            }
        } catch (InputEnded e) {
            System.out.println("\nInput ended. Goodbye!");
        }
    }

    private void printMenu() {
        System.out.println();
        System.out.println("------------------ MAIN MENU ------------------");
        System.out.println(" 1. Load deliveries from a CSV file");
        System.out.println(" 2. Add one delivery manually");
        System.out.println(" 3. View delivery log");
        System.out.println(" 4. Vendor payout statement (all vendors)");
        System.out.println(" 5. Vendor detail statement (one vendor)");
        System.out.println(" 6. Late deliveries report");
        System.out.println(" 7. Contract delay summary");
        System.out.println(" 8. Audit trail (every decision)");
        System.out.println(" 9. Rejected and duplicate records");
        System.out.println(" 0. Exit");
        System.out.println("-----------------------------------------------");
    }

    private String read(String prompt) {
        System.out.print(prompt);
        if (!in.hasNextLine()) throw new InputEnded();
        return in.nextLine();
    }

    // ---------------------------------------------------------------- 1, 2: ingestion

    private void loadFile() throws IOException {
        String path = read("CSV file path (example sample-data/deliveries_day1.csv): ").trim();
        if (path.isEmpty()) { System.out.println("ERROR: Please type a file path."); return; }
        if (path.startsWith("\"") && path.endsWith("\"") && path.length() > 1) path = path.substring(1, path.length() - 1);
        printIngest(service.ingestFile(Path.of(path)));
    }

    private void addManual() throws IOException {
        System.out.println("\n--- Add one delivery ---");
        List<String> f = new ArrayList<>();
        f.add(read("Delivery ID (example D-2001): "));
        f.add(read("Contract ID (example CNT-101): "));
        f.add(read("Vendor name: "));
        f.add(read("Scheduled (promised) time, yyyy-MM-dd HH:mm: "));
        f.add(read("Actual delivery time, yyyy-MM-dd HH:mm: "));
        f.add(read("Vendor payout amount (Rs): "));
        printIngest(service.addManual(f));
    }

    private void printIngest(IngestReport r) {
        System.out.println();
        System.out.println("============ INGEST REPORT: " + r.source + " ============");
        System.out.println("Rows read           : " + r.rowsRead);
        System.out.println("Accepted and saved  : " + r.accepted + "  (on time " + r.onTime + ", late " + r.late + ")");
        System.out.println("Penalty added       : " + money(r.penaltyAdded));
        System.out.println("Duplicates ignored  : " + r.duplicates());
        System.out.println("Rejected (bad data) : " + r.otherRejects());
        if (!r.rejected.isEmpty()) {
            System.out.println("-------------------------------------------------");
            for (IngestReport.Rejected x : r.rejected)
                System.out.println((x.duplicate() ? "DUPLICATE" : "REJECTED ") + " line " + x.line()
                        + (x.deliveryId().isEmpty() ? "" : " [" + x.deliveryId() + "]") + ": " + x.reason());
        }
        if (r.warning != null) System.out.println("WARNING: " + r.warning);
        System.out.println("=================================================");
    }

    // ---------------------------------------------------------------- 3: delivery log

    private void viewLog() {
        List<ProcessedDelivery> all = new ArrayList<>(service.all());
        System.out.println("\n--- Delivery Log (" + all.size() + " deliveries) ---");
        if (all.isEmpty()) { System.out.println("No deliveries yet. Use option 1 to load a file."); return; }
        printDeliveryTable(all);
    }

    private void printDeliveryTable(List<ProcessedDelivery> list) {
        System.out.printf("%-8s | %-8s | %-18s | %-16s | %-16s | %10s | %-9s | %9s | %10s%n",
                "ID", "Contract", "Vendor", "Promised", "Actual", "Payout", "Status", "Penalty", "Net");
        System.out.println("-".repeat(120));
        for (ProcessedDelivery pd : list) {
            Delivery d = pd.delivery();
            PenaltyResult r = pd.result();
            System.out.printf("%-8s | %-8s | %-18s | %-16s | %-16s | %10s | %-9s | %9s | %10s%n",
                    d.id(), d.contractId(), cut(d.vendor(), 18), d.scheduled().toString().replace('T', ' '),
                    d.actual().toString().replace('T', ' '), plain(d.payout()),
                    r.late() ? "LATE " + r.delayMinutes() + "m" : "on time", plain(r.penalty()), plain(r.netPayable()));
        }
    }

    // ---------------------------------------------------------------- 4, 5: statements

    private void vendorStatement() {
        List<ReportService.VendorStatement> list = reports.vendorStatements();
        System.out.println("\n=========== VENDOR PAYOUT STATEMENT ===========");
        if (list.isEmpty()) { System.out.println("No deliveries yet. Use option 1 to load a file."); return; }
        System.out.printf("%-24s | %6s | %4s | %14s | %12s | %14s%n",
                "Vendor", "Deliv.", "Late", "Gross payout", "Penalty (5%)", "Net payable");
        System.out.println("-".repeat(88));
        for (ReportService.VendorStatement s : list) printStatementRow(s);
        System.out.println("-".repeat(88));
        ReportService.VendorStatement t = reports.total(list);
        printStatementRow(t);
        System.out.println();
        System.out.println("Late deliveries : " + t.late() + " of " + t.deliveries()
                + " (" + percent(t.late(), t.deliveries()) + ")");
        System.out.println("Penalties saved : " + money(t.penalty()) + " (" + percent(t.penalty(), t.gross()) + " of gross payout)");
        System.out.println("Net payable now : " + money(t.net()));
    }

    private void printStatementRow(ReportService.VendorStatement s) {
        System.out.printf("%-24s | %6d | %4d | %14s | %12s | %14s%n", cut(s.vendor(), 24), s.deliveries(), s.late(),
                plain(s.gross()), plain(s.penalty()), plain(s.net()));
    }

    private void vendorDetail() {
        String name = read("Vendor name: ");
        List<ProcessedDelivery> list = reports.vendorDeliveries(name);
        if (list.isEmpty()) { System.out.println("ERROR: No deliveries found for vendor '" + name.trim() + "'."); return; }
        System.out.println("\n--- Statement for " + list.get(0).delivery().vendor() + " ---");
        printDeliveryTable(list);
        BigDecimal gross = BigDecimal.ZERO, penalty = BigDecimal.ZERO, net = BigDecimal.ZERO;
        for (ProcessedDelivery pd : list) {
            gross = gross.add(pd.delivery().payout());
            penalty = penalty.add(pd.result().penalty());
            net = net.add(pd.result().netPayable());
        }
        System.out.println("-".repeat(120));
        System.out.println("Gross " + money(gross) + "  -  Penalty " + money(penalty) + "  =  NET PAYABLE " + money(net));
    }

    // ---------------------------------------------------------------- 6, 7: delay reports

    private void lateReport() {
        List<ProcessedDelivery> late = reports.lateDeliveries();
        System.out.println("\n--- Late Deliveries (" + late.size() + "), longest delay first ---");
        if (late.isEmpty()) { System.out.println("No late deliveries."); return; }
        printDeliveryTable(late);
    }

    private void contractSummary() {
        List<ReportService.ContractSummary> list = reports.contractSummaries();
        System.out.println("\n--- Contract Delay Summary ---");
        if (list.isEmpty()) { System.out.println("No deliveries yet."); return; }
        System.out.printf("%-10s | %6s | %4s | %7s | %14s | %12s%n", "Contract", "Deliv.", "Late", "Late %", "Gross payout", "Penalty");
        System.out.println("-".repeat(70));
        for (ReportService.ContractSummary c : list)
            System.out.printf("%-10s | %6d | %4d | %7s | %14s | %12s%n", c.contract(), c.deliveries(), c.late(),
                    percent(c.late(), c.deliveries()), plain(c.gross()), plain(c.penalty()));
    }

    // ---------------------------------------------------------------- 8, 9: audit trail

    private void auditTrail(boolean onlyProblems) throws IOException {
        List<AuditEntry> list = new ArrayList<>();
        for (AuditEntry e : service.getAudit().readAll())
            if (!onlyProblems || !e.action().equals("ACCEPTED")) list.add(e);
        System.out.println("\n--- " + (onlyProblems ? "Rejected and duplicate records" : "Audit trail")
                + " (" + list.size() + " entries) ---");
        if (list.isEmpty()) { System.out.println("Nothing recorded yet."); return; }
        int from = 0;
        if (!onlyProblems && list.size() > 25) {
            from = list.size() - 25;
            System.out.println("(showing the last 25)");
        }
        for (int i = from; i < list.size(); i++) {
            AuditEntry e = list.get(i);
            System.out.println(e.time().toString().replace('T', ' ').substring(0, 16) + " | " + String.format("%-9s", e.action())
                    + " | " + String.format("%-8s", e.deliveryId()) + " | " + e.details() + "  [" + e.source() + "]");
        }
    }

    // ---------------------------------------------------------------- helpers

    private static String money(BigDecimal v) { return "Rs." + String.format("%,.2f", v); }
    private static String plain(BigDecimal v) { return String.format("%,.2f", v); }
    private static String cut(String s, int max) { return s.length() <= max ? s : s.substring(0, max - 1) + "~"; }
    private static String percent(int part, int whole) {
        if (whole == 0) return "0.0%";
        return String.format("%.1f%%", part * 100.0 / whole);
    }
    private static String percent(BigDecimal part, BigDecimal whole) {
        if (whole.signum() == 0) return "0.0%";
        return part.multiply(BigDecimal.valueOf(100)).divide(whole, 1, RoundingMode.HALF_UP) + "%";
    }
}
