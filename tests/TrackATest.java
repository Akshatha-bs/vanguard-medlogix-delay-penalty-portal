import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/** Self-check for Track A (no JUnit needed). Prints PASS or FAIL for each rule. */
public class TrackATest {
    static int passed = 0, failed = 0;
    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 9, 0);

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) passed++; else failed++;
    }

    static BigDecimal bd(String s) { return new BigDecimal(s); }

    static DeliveryService fresh(Path dir) throws Exception {
        return new DeliveryService(new DeliveryStore(dir), new AuditLog(dir), () -> NOW);
    }

    static ProcessedDelivery find(DeliveryService s, String id) {
        for (ProcessedDelivery pd : s.all()) if (pd.delivery().id().equals(id)) return pd;
        return null;
    }

    static boolean has(IngestReport r, String text) {
        for (IngestReport.Rejected x : r.rejected) if (x.reason().contains(text)) return true;
        return false;
    }

    static final String H = "delivery_id,contract_id,vendor,scheduled_time,actual_time,payout_amount";

    public static void main(String[] args) throws Exception {
        // ---------------- the delay and penalty rule ----------------
        System.out.println("--- Delay and penalty rule ---");
        Path d1 = Files.createTempDirectory("ta1");
        DeliveryService s = fresh(d1);
        s.ingestLines(Arrays.asList(H,
                "E1,C1,Acme,2026-12-01 10:00,2026-12-01 09:00,1000",        // 1 hour early
                "E2,C1,Acme,2026-12-01 10:00,2026-12-01 10:00,1000",        // exactly on time
                "E3,C1,Acme,2026-12-01 10:00,2026-12-01 10:01,12000",       // 1 minute late
                "E4,C1,Acme,2026-12-01 23:50,2026-12-02 00:10,30000",       // late across midnight
                "E5,C1,Acme,2026-12-01 10:00,2026-12-01 12:30,999.99",      // rounding
                "E6,C1,Acme,2026-12-01 10:00,2026-12-01 10:05,0"), "t.csv");  // zero payout, late
        check("early delivery: no penalty, net = payout", !find(s, "E1").result().late() && find(s, "E1").result().penalty().signum() == 0
                && find(s, "E1").result().netPayable().compareTo(bd("1000")) == 0);
        check("exactly on the promised time is NOT late", !find(s, "E2").result().late());
        check("1 minute late is late: 5% of 12000 = 600, net 11400", find(s, "E3").result().late() && find(s, "E3").result().delayMinutes() == 1
                && find(s, "E3").result().penalty().compareTo(bd("600")) == 0 && find(s, "E3").result().netPayable().compareTo(bd("11400")) == 0);
        check("late across midnight = 20 minutes, penalty 1500", find(s, "E4").result().delayMinutes() == 20 && find(s, "E4").result().penalty().compareTo(bd("1500")) == 0);
        check("rounding: 5% of 999.99 = 50.00 and net 949.99", find(s, "E5").result().penalty().compareTo(bd("50.00")) == 0
                && find(s, "E5").result().netPayable().compareTo(bd("949.99")) == 0);
        check("zero payout is accepted (late, penalty 0)", find(s, "E6").result().late() && find(s, "E6").result().penalty().signum() == 0);

        // ---------------- edge cases: bad rows never crash ----------------
        System.out.println("--- Edge cases ---");
        Path d2 = Files.createTempDirectory("ta2");
        DeliveryService e = fresh(d2);
        IngestReport r = e.ingestLines(Arrays.asList(H,
                "G1,C1,Acme,2026-12-01 10:00,2026-12-01 10:30,1000",        // good
                "G1,C1,Acme,2026-12-01 10:00,2026-12-01 10:30,1000",        // duplicate (same data)
                "g1,C1,Acme,2026-12-01 10:00,2026-12-01 10:30,1000",        // duplicate (lower case id)
                "G1,C1,Acme,2026-12-01 10:00,2026-12-01 10:30,9999",        // duplicate (different data)
                "B1,C1,Acme,2026-12-01 10:00,,1000",                        // missing actual
                "B2,C1,Acme,,2026-12-01 10:00,1000",                        // missing scheduled
                "B3,C1,Acme,2026-12-01 10:00,2026-12-01 10:30,-500",        // negative payout
                "B4,C1,Acme,2026-12-01 10:00,2026-12-01 10:30,abc",         // not a number
                "B5,C1,Acme,01-12-2026 10:00,2026-12-01 10:30,100",         // bad date format
                "B6,C1,Acme",                                               // too few columns
                ",C1,Acme,2026-12-01 10:00,2026-12-01 10:30,100",           // missing id
                "B7,,Acme,2026-12-01 10:00,2026-12-01 10:30,100",           // missing contract
                "B8,C1,,2026-12-01 10:00,2026-12-01 10:30,100",             // missing vendor
                "B9 X,C1,Acme,2026-12-01 10:00,2026-12-01 10:30,100"), "bad.csv");   // bad id characters
        check("only the one good row is stored", e.all().size() == 1 && r.accepted == 1);
        check("3 duplicates found (same, lower-case id, different data)", r.duplicates() == 3);
        check("10 rejected rows reported with reasons", r.otherRejects() == 10);
        check("duplicate with different data is flagged and original kept", has(r, "DIFFERENT")
                && find(e, "G1").delivery().payout().compareTo(bd("1000")) == 0);
        check("missing actual_time rejected", has(r, "Missing actual_time"));
        check("missing scheduled_time rejected", has(r, "Missing scheduled_time"));
        check("negative payout rejected", has(r, "Negative payout"));
        check("non-numeric payout rejected", has(r, "is not a number"));
        check("bad date format rejected", has(r, "Invalid scheduled_time"));
        check("wrong column count rejected", has(r, "Expected 6 columns"));
        check("missing delivery_id rejected", has(r, "Missing delivery_id"));
        check("bad delivery_id characters rejected", has(r, "Invalid delivery_id"));
        IngestReport again = e.ingestLines(Arrays.asList("B1,C1,Acme,2026-12-01 10:00,2026-12-01 11:00,2000"), "fixed.csv");
        check("a rejected row can be corrected and loaded later", again.accepted == 1 && find(e, "B1") != null);

        IngestReport junk = e.ingestLines(Arrays.asList("hello", "!!!,,,,", "\"unclosed,quote", "   ", "1,2,3,4,5,6,7,8"), "junk.csv");
        check("a file of pure junk does not crash and stores nothing", junk.accepted == 0 && junk.rejected.size() == 4);
        boolean threw = false;
        try { e.ingestFile(Path.of("no-such-file.csv")); } catch (java.io.IOException ex) { threw = ex.getMessage().contains("File not found"); }
        check("missing file gives a clear error, not a crash", threw);

        // ---------------- duplicate upload protection ----------------
        System.out.println("--- Running the same file twice ---");
        Path d3 = Files.createTempDirectory("ta3");
        DeliveryService p = fresh(d3);
        List<String> file = Arrays.asList(H,
                "P1,C1,Alpha,2026-12-01 10:00,2026-12-01 11:00,10000",
                "P2,C2,Alpha,2026-12-01 10:00,2026-12-01 09:00,20000",
                "P3,C2,Beta,2026-12-01 10:00,2026-12-01 10:10,5000");
        p.ingestLines(file, "day.csv");
        ReportService rep = new ReportService(p);
        BigDecimal netBefore = rep.total(rep.vendorStatements()).net();
        IngestReport second = p.ingestLines(file, "day.csv");
        check("second upload: 0 accepted, 3 duplicates", second.accepted == 0 && second.duplicates() == 3);
        check("totals do not change after the second upload", rep.total(rep.vendorStatements()).net().compareTo(netBefore) == 0 && p.all().size() == 3);
        check("net payable = 9500 + 20000 + 4750 = 34250", netBefore.compareTo(bd("34250.00")) == 0);

        // ---------------- reports ----------------
        System.out.println("--- Reports ---");
        DeliveryService v = fresh(Files.createTempDirectory("ta4"));
        v.ingestLines(Arrays.asList(H,
                "V1,C1,MedSupply Co,2026-12-01 10:00,2026-12-01 11:00,1000",
                "V2,C1,MEDSUPPLY CO,2026-12-01 10:00,2026-12-01 09:00,3000",
                "V3,C2,\"Gupta, Rao & Sons\",2026-12-01 10:00,2026-12-01 09:00,\"75,000\""), "v.csv");
        ReportService vr = new ReportService(v);
        check("vendor names are grouped ignoring upper/lower case", vr.vendorStatements().size() == 2);
        check("quoted vendor name with a comma is read correctly", vr.vendorDeliveries("gupta, rao & sons").size() == 1);
        check("payout \"75,000\" is read as 75000.00", find(v, "V3").delivery().payout().compareTo(bd("75000.00")) == 0);
        check("manual entry uses the same checks", v.addManual(Arrays.asList("V4", "C3", "Acme", "2026-12-01 10:00", "", "100")).accepted == 0);

        // ---------------- the audit trail and restart ----------------
        System.out.println("--- Audit trail and restart ---");
        List<AuditEntry> a1 = s.getAudit().readAll();
        check("audit log has one ACCEPTED line per accepted delivery", a1.stream().filter(x -> x.action().equals("ACCEPTED")).count() == 6);
        List<AuditEntry> aBefore = e.getAudit().readAll();
        e.ingestLines(Arrays.asList("G1,C1,Acme,2026-12-01 10:00,2026-12-01 10:30,1000"), "again.csv");
        List<AuditEntry> aAfter = e.getAudit().readAll();
        check("audit log is append-only: old lines unchanged, new line added", aAfter.size() == aBefore.size() + 1
                && aAfter.subList(0, aBefore.size()).equals(aBefore));
        check("audit lines record REJECTED and DUPLICATE decisions", aAfter.stream().anyMatch(x -> x.action().equals("REJECTED"))
                && aAfter.stream().anyMatch(x -> x.action().equals("DUPLICATE")));
        DeliveryService restarted = fresh(d3);
        check("after restart all deliveries are back", restarted.all().size() == 3);
        check("after restart the payout totals are identical", new ReportService(restarted).total(new ReportService(restarted).vendorStatements()).net().compareTo(netBefore) == 0);
        IngestReport third = restarted.ingestLines(file, "day.csv");
        check("after restart the same file is still ignored (no double count)", third.accepted == 0 && restarted.all().size() == 3);

        // ---------------- the sample data used in the demo ----------------
        System.out.println("--- Demo data (run from the project folder) ---");
        Path d5 = Files.createTempDirectory("ta5");
        DeliveryService sd = fresh(d5);
        IngestReport day1 = sd.ingestFile(Path.of("sample-data/deliveries_day1.csv"));
        check("day 1: 12 accepted (6 late), 3 duplicates, 7 rejected", day1.accepted == 12 && day1.late == 6 && day1.duplicates() == 3 && day1.otherRejects() == 7);
        check("day 1 penalties = Rs.7100.00", day1.penaltyAdded.compareTo(bd("7100.00")) == 0);
        IngestReport day2 = sd.ingestFile(Path.of("sample-data/deliveries_day2.csv"));
        check("day 2: 4 accepted, 2 duplicates ignored", day2.accepted == 4 && day2.duplicates() == 2);
        ReportService sr = new ReportService(sd);
        ReportService.VendorStatement t = sr.total(sr.vendorStatements());
        check("totals: gross 403001.24, penalty 9450.00, net 393551.24",
                t.gross().compareTo(bd("403001.24")) == 0 && t.penalty().compareTo(bd("9450.00")) == 0 && t.net().compareTo(bd("393551.24")) == 0);
        StringBuilder order = new StringBuilder();
        for (ProcessedDelivery pd : sr.lateDeliveries()) order.append(pd.delivery().id()).append(' ');
        check("late report is longest delay first: " + order.toString().trim(),
                order.toString().trim().equals("D-1008 D-2004 D-1010 D-1004 D-2001 D-1006 D-1026 D-1003"));

        System.out.println("\nPassed: " + passed + "  Failed: " + failed);
        if (failed > 0) System.exit(1);
    }
}
