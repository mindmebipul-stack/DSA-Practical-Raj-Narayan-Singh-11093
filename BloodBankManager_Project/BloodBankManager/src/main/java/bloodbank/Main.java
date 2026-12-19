package bloodbank;

import bloodbank.model.BloodGroup;
import bloodbank.model.BloodUnit;
import bloodbank.model.Donor;
import bloodbank.service.BloodBankException;
import bloodbank.service.BloodBankService;
import bloodbank.service.IssueResult;
import bloodbank.storage.CsvStore;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * Blood Bank Manager - DSA project #62
 * Run:  java -cp out bloodbank.Main          (interactive menu)
 *       java -cp out bloodbank.Main --demo   (scripted walkthrough with sample data)
 */
public class Main {
    private static final Path DATA_DIR = Path.of("data");
    private static final int LOW_STOCK = 5;
    private static final java.util.Set<String> MUTATING = java.util.Set.of("1", "2", "3", "7");

    private final BloodBankService service = new BloodBankService();
    private final Scanner in = new Scanner(System.in);

    public static void main(String[] args) throws IOException {
        Main app = new Main();
        CsvStore.load(app.service, DATA_DIR);
        if (args.length > 0 && args[0].equals("--demo")) { new Demo().run(); return; }
        app.menu();
    }

    private void menu() {
        System.out.println("==============================================");
        System.out.println("   BLOOD BANK MANAGER  (DSA Project #62)");
        System.out.println("==============================================");
        boolean running = true;
        while (running) {
            System.out.println("""

                    1. Register donor          6. Units expiring soon
                    2. Record donation         7. Purge expired units
                    3. Issue blood             8. Top donors
                    4. Stock & low-stock alert 9. Activity log
                    5. Search donors by city  10. System statistics
                    0. Save & exit""");
            String choice = ask("Choose");
            try {
                switch (choice) {
                    case "1" -> register();
                    case "2" -> donate();
                    case "3" -> issue();
                    case "4" -> stock();
                    case "5" -> search();
                    case "6" -> expiring();
                    case "7" -> System.out.println("Discarded " + service.purgeExpired() + " expired unit(s).");
                    case "8" -> service.topDonors(5).forEach(System.out::println);
                    case "9" -> service.recentLog(15).forEach(System.out::println);
                    case "10" -> System.out.println(service.hashTableStats());
                    case "0" -> running = false;
                    default -> System.out.println("Please choose a number from the menu.");
                }
                if (MUTATING.contains(choice)) CsvStore.save(service, DATA_DIR);
            } catch (BloodBankException | IllegalArgumentException e) {
                System.out.println("! " + e.getMessage());
            } catch (IOException e) {
                System.out.println("! Could not save data: " + e.getMessage());
            }
        }
        try { CsvStore.save(service, DATA_DIR); System.out.println("Data saved. Goodbye!"); }
        catch (IOException e) { System.out.println("! Could not save data: " + e.getMessage()); }
    }

    private void register() {
        String name = ask("Name");
        LocalDate dob = askDate("Date of birth (yyyy-mm-dd)");
        int weight = askInt("Weight (kg)");
        BloodGroup group = BloodGroup.parse(ask("Blood group (e.g. O+)"));
        String city = ask("City");
        String phone = ask("Phone (10 digits)");
        Donor d = service.registerDonor(name, dob, weight, group, city, phone);
        System.out.println("Registered: " + d);
    }

    private void donate() {
        BloodUnit u = service.recordDonation(ask("Donor id (e.g. D0001)"));
        System.out.println("Thank you! Unit stored: " + u);
    }

    private void issue() {
        String patient = ask("Patient / hospital");
        BloodGroup group = BloodGroup.parse(ask("Blood group needed"));
        int units = askInt("Units needed");
        boolean compat = ask("Allow compatible groups if exact match runs out? (y/n)").equalsIgnoreCase("y");
        IssueResult r = service.issueBlood(patient, group, units, compat);
        r.issued().forEach(u -> System.out.println("  issued " + u));
        if (r.fullyServed()) System.out.println("Request fully served.");
        else {
            System.out.println("Short by " + r.shortfall() + " unit(s). Donors nearby who can help today:");
            String city = ask("City to search (blank to skip)");
            if (!city.isBlank()) service.findCompatibleDonors(city, group).forEach(d -> System.out.println("  " + d));
        }
    }

    private void stock() {
        Map<BloodGroup, Integer> s = service.stockSummary();
        System.out.println("Group  Units");
        s.forEach((g, n) -> System.out.printf("%-6s %3d %s%n", g, n, n < LOW_STOCK ? "  <-- LOW" : ""));
    }

    private void search() {
        String city = ask("City");
        String g = ask("Blood group (blank for any)");
        boolean eligible = ask("Only donors eligible today? (y/n)").equalsIgnoreCase("y");
        List<Donor> list = service.searchDonors(city, g.isBlank() ? null : BloodGroup.parse(g), eligible);
        if (list.isEmpty()) System.out.println("No donors found.");
        list.forEach(System.out::println);
    }

    private void expiring() {
        List<BloodUnit> list = service.expiringWithin(askInt("Within how many days"));
        if (list.isEmpty()) System.out.println("Nothing expiring in that window.");
        list.forEach(System.out::println);
    }

    // ------------------------------------------------------------ input helpers

    private String ask(String prompt) { System.out.print(prompt + ": "); return in.hasNextLine() ? in.nextLine().trim() : "0"; }

    private int askInt(String prompt) {
        while (true) {
            try { return Integer.parseInt(ask(prompt)); }
            catch (NumberFormatException e) { System.out.println("Enter a whole number."); }
        }
    }

    private LocalDate askDate(String prompt) {
        while (true) {
            try { return LocalDate.parse(ask(prompt)); }
            catch (DateTimeParseException e) { System.out.println("Use the format yyyy-mm-dd."); }
        }
    }
}
