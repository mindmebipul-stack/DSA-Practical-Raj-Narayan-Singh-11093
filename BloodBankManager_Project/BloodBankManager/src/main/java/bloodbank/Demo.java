package bloodbank;

import bloodbank.model.BloodGroup;
import bloodbank.model.Donor;
import bloodbank.service.BloodBankException;
import bloodbank.service.BloodBankService;
import bloodbank.service.IssueResult;

import java.time.LocalDate;

/** Scripted walkthrough used for the viva / presentation. Works on an in-memory copy; nothing is saved. */
class Demo {
    private final BloodBankService svc;

    Demo() {
        this.svc = new BloodBankService();   // fresh in-memory service: repeatable, never touches saved data
    }

    void run() {
        LocalDate today = svc.today();
        System.out.println("--- 1. Registering donors (hash table insert, O(1)) ---");
        String[][] people = {
                {"Raj Narayan", "O-", "Raipur", "9000000001"}, {"Asha Verma", "O+", "Raipur", "9000000002"},
                {"Imran Khan", "A+", "Bhilai", "9000000003"}, {"Neha Singh", "B+", "Raipur", "9000000004"},
                {"Rohit Das", "AB+", "Durg", "9000000005"}, {"Priya Nair", "A-", "Raipur", "9000000006"},
                {"Karan Mehta", "O+", "Bhilai", "9000000007"}, {"Sana Ali", "B-", "Raipur", "9000000008"}};
        for (String[] p : people) {
            Donor d = svc.registerDonor(p[0], today.minusYears(28), 68, BloodGroup.parse(p[1]), p[2], p[3]);
            System.out.println("  " + d);
        }
        System.out.println("  " + svc.hashTableStats());

        System.out.println("\n--- 2. Donations go into per-group linked lists sorted by expiry ---");
        int count = 0;                               // first five donate today; the rest stay eligible for the search demo
        for (Donor d : svc.allDonors()) if (count++ < 5) System.out.println("  " + svc.recordDonation(d.getId()));

        System.out.println("\n--- 3. Eligibility rule: same donor tries again the same day ---");
        try { svc.recordDonation("D0001"); } catch (BloodBankException e) { System.out.println("  Rejected: " + e.getMessage()); }

        System.out.println("\n--- 4. A+ patient needs 2 units (only 1 A+ in stock -> compatible group used, universal O- is spared) ---");
        IssueResult r = svc.issueBlood("City Hospital", BloodGroup.A_POS, 2, true);
        r.issued().forEach(u -> System.out.println("  issued " + u));
        System.out.println("  shortfall = " + r.shortfall());

        System.out.println("\n--- 5. Stock after issue (low-stock threshold 5) ---");
        svc.stockSummary().forEach((g, n) -> System.out.printf("  %-4s %d%s%n", g, n, n < 5 ? "  LOW" : ""));

        System.out.println("\n--- 6. Binary search: eligible Raipur donors compatible with an AB- patient ---");
        svc.findCompatibleDonors("Raipur", BloodGroup.AB_NEG).forEach(d -> System.out.println("  " + d));

        System.out.println("\n--- 7. Units expiring within 40 days (merge sort + 2 binary searches) ---");
        System.out.println("  " + svc.expiringWithin(40).size() + " unit(s)");

        System.out.println("\n--- 8. Activity log ---");
        svc.recentLog(6).forEach(l -> System.out.println("  " + l));
    }
}
