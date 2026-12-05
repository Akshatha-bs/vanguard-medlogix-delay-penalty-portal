import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds the reports the Operations Head reads. It only reads data, it never changes it. */
public class ReportService {

    /** One vendor's payout statement. */
    public record VendorStatement(String vendor, int deliveries, int late,
                                  BigDecimal gross, BigDecimal penalty, BigDecimal net) { }

    /** Delay summary for one hospital contract. */
    public record ContractSummary(String contract, int deliveries, int late,
                                  BigDecimal gross, BigDecimal penalty) { }

    private final DeliveryService service;

    public ReportService(DeliveryService service) { this.service = service; }

    public List<VendorStatement> vendorStatements() {
        Map<String, List<ProcessedDelivery>> byVendor = new LinkedHashMap<>();
        for (ProcessedDelivery pd : service.all())
            byVendor.computeIfAbsent(pd.delivery().vendorKey(), k -> new ArrayList<>()).add(pd);

        List<VendorStatement> list = new ArrayList<>();
        for (List<ProcessedDelivery> group : byVendor.values()) {
            int late = 0;
            BigDecimal gross = BigDecimal.ZERO, penalty = BigDecimal.ZERO, net = BigDecimal.ZERO;
            for (ProcessedDelivery pd : group) {
                if (pd.result().late()) late++;
                gross = gross.add(pd.delivery().payout());
                penalty = penalty.add(pd.result().penalty());
                net = net.add(pd.result().netPayable());
            }
            list.add(new VendorStatement(group.get(0).delivery().vendor(), group.size(), late, gross, penalty, net));
        }
        list.sort(Comparator.comparing(v -> v.vendor().toUpperCase()));
        return list;
    }

    public VendorStatement total(List<VendorStatement> statements) {
        int deliveries = 0, late = 0;
        BigDecimal gross = BigDecimal.ZERO, penalty = BigDecimal.ZERO, net = BigDecimal.ZERO;
        for (VendorStatement s : statements) {
            deliveries += s.deliveries();
            late += s.late();
            gross = gross.add(s.gross());
            penalty = penalty.add(s.penalty());
            net = net.add(s.net());
        }
        return new VendorStatement("TOTAL", deliveries, late, gross, penalty, net);
    }

    /** All deliveries of one vendor (name matched ignoring case and extra spaces). */
    public List<ProcessedDelivery> vendorDeliveries(String vendorName) {
        String key = vendorName == null ? "" : vendorName.trim().replaceAll("\\s+", " ").toUpperCase();
        List<ProcessedDelivery> list = new ArrayList<>();
        for (ProcessedDelivery pd : service.all())
            if (pd.delivery().vendorKey().equals(key)) list.add(pd);
        return list;
    }

    /** Late deliveries, the longest delay first. */
    public List<ProcessedDelivery> lateDeliveries() {
        List<ProcessedDelivery> list = new ArrayList<>();
        for (ProcessedDelivery pd : service.all()) if (pd.result().late()) list.add(pd);
        list.sort(Comparator.comparingLong((ProcessedDelivery p) -> p.result().delayMinutes()).reversed()
                .thenComparing(p -> p.delivery().id()));
        return list;
    }

    public List<ContractSummary> contractSummaries() {
        Map<String, List<ProcessedDelivery>> byContract = new LinkedHashMap<>();
        for (ProcessedDelivery pd : service.all())
            byContract.computeIfAbsent(pd.delivery().contractId(), k -> new ArrayList<>()).add(pd);
        List<ContractSummary> list = new ArrayList<>();
        for (Map.Entry<String, List<ProcessedDelivery>> e : byContract.entrySet()) {
            int late = 0;
            BigDecimal gross = BigDecimal.ZERO, penalty = BigDecimal.ZERO;
            for (ProcessedDelivery pd : e.getValue()) {
                if (pd.result().late()) late++;
                gross = gross.add(pd.delivery().payout());
                penalty = penalty.add(pd.result().penalty());
            }
            list.add(new ContractSummary(e.getKey(), e.getValue().size(), late, gross, penalty));
        }
        list.sort(Comparator.comparing(ContractSummary::contract));
        return list;
    }
}
