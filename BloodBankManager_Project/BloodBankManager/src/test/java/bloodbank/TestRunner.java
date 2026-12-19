package bloodbank;

import bloodbank.ds.BinarySearch;
import bloodbank.ds.CustomHashTable;
import bloodbank.ds.SinglyLinkedList;
import bloodbank.ds.Sorting;
import bloodbank.model.BloodGroup;
import bloodbank.model.BloodUnit;
import bloodbank.model.Donor;
import bloodbank.service.BloodBankException;
import bloodbank.service.BloodBankService;
import bloodbank.service.IssueResult;
import bloodbank.storage.CsvStore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** Dependency-free test runner:  javac ... && java -cp out bloodbank.TestRunner */
public class TestRunner {
    private static int passed, failed;

    public static void main(String[] args) throws Exception {
        run("hash table put/get/overwrite/remove", TestRunner::hashBasics);
        run("hash table resizes and keeps every key", TestRunner::hashResize);
        run("linked list sorted insert is stable", TestRunner::listSorted);
        run("linked list removeIf fixes head, middle and tail", TestRunner::listRemoveIf);
        run("merge sort is correct and stable", TestRunner::mergeSort);
        run("binary search bounds find ranges", TestRunner::binarySearch);
        run("blood compatibility matrix", TestRunner::compatibility);
        run("O- is spent last", TestRunner::universalDonorLast);
        run("donor eligibility rules", TestRunner::eligibility);
        run("issue uses earliest expiry first (FEFO)", TestRunner::fefo);
        run("partial fulfilment reports shortfall", TestRunner::shortfall);
        run("expired units are purged, never issued", TestRunner::expiry);
        run("city search + compatible donors", TestRunner::citySearch);
        run("input validation", TestRunner::validation);
        run("CSV save/load round trip", TestRunner::persistence);
        System.out.printf("%n%d passed, %d failed%n", passed, failed);
        if (failed > 0) System.exit(1);
    }

    // ------------------------------------------------------------------ tests

    static void hashBasics() {
        CustomHashTable<String, Integer> t = new CustomHashTable<>();
        check(t.put("a", 1) == null, "first put returns null");
        check(t.put("a", 2) == 1, "overwrite returns old");
        check(t.get("a") == 2 && t.size() == 1, "get/size");
        check(t.get("zzz") == null && !t.containsKey("zzz"), "missing key");
        check(t.remove("a") == 2 && t.isEmpty(), "remove");
        check(t.remove("a") == null, "remove missing");
    }

    static void hashResize() {
        CustomHashTable<String, Integer> t = new CustomHashTable<>();
        for (int i = 0; i < 5000; i++) t.put("key" + i, i);
        check(t.size() == 5000 && t.resizes() > 0, "resized");
        for (int i = 0; i < 5000; i++) check(t.get("key" + i) == i, "lost key" + i);
        int counted = 0;
        for (var e : t) counted++;
        check(counted == 5000, "iterator visits all entries");
        check(t.loadFactor() <= 0.75, "load factor bounded");
    }

    static void listSorted() {
        SinglyLinkedList<int[]> l = new SinglyLinkedList<>();
        Comparator<int[]> c = Comparator.comparingInt(a -> a[0]);
        l.insertSorted(new int[]{5, 1}, c); l.insertSorted(new int[]{3, 2}, c);
        l.insertSorted(new int[]{5, 3}, c); l.insertSorted(new int[]{9, 4}, c); l.insertSorted(new int[]{1, 5}, c);
        StringBuilder sb = new StringBuilder();
        for (int[] a : l) sb.append(a[0]).append(':').append(a[1]).append(' ');
        check(sb.toString().trim().equals("1:5 3:2 5:1 5:3 9:4"), "got " + sb);
        check(l.size() == 5, "size");
    }

    static void listRemoveIf() {
        SinglyLinkedList<Integer> l = new SinglyLinkedList<>();
        for (int i = 1; i <= 8; i++) l.addLast(i);
        check(l.removeIf(x -> x == 1 || x == 4 || x == 8) == 3, "removed count");
        check(l.toList().equals(List.of(2, 3, 5, 6, 7)), "contents " + l.toList());
        l.addLast(99);                                   // tail pointer must still be valid
        check(l.toList().get(5) == 99, "tail intact");
        check(l.removeIf(x -> true) == 6 && l.isEmpty(), "remove all");
        l.addLast(1);
        check(l.peekFirst() == 1, "usable after emptying");
    }

    static void mergeSort() {
        Integer[][] data = {{3, 0}, {1, 1}, {3, 2}, {2, 3}, {1, 4}};
        Sorting.mergeSort(data, Comparator.comparingInt(a -> a[0]));
        StringBuilder sb = new StringBuilder();
        for (Integer[] a : data) sb.append(a[0]).append(':').append(a[1]).append(' ');
        check(sb.toString().trim().equals("1:1 1:4 2:3 3:0 3:2"), "got " + sb);
        Integer[] big = new Integer[2000];
        for (int i = 0; i < big.length; i++) big[i] = (i * 7919) % 2003;
        Sorting.mergeSort(big, Comparator.naturalOrder());
        for (int i = 1; i < big.length; i++) check(big[i - 1] <= big[i], "order at " + i);
        Sorting.mergeSort(new Integer[0], Comparator.naturalOrder());
    }

    static void binarySearch() {
        Integer[] a = {1, 2, 2, 2, 5, 8};
        var id = (java.util.function.Function<Integer, Integer>) x -> x;
        check(BinarySearch.lowerBound(a, 2, id, Integer::compare) == 1, "lower 2");
        check(BinarySearch.upperBound(a, 2, id, Integer::compare) == 4, "upper 2");
        check(BinarySearch.lowerBound(a, 0, id, Integer::compare) == 0, "below all");
        check(BinarySearch.lowerBound(a, 9, id, Integer::compare) == 6, "above all");
        check(BinarySearch.lowerBound(a, 3, id, Integer::compare) == BinarySearch.upperBound(a, 3, id, Integer::compare), "absent key = empty range");
    }

    static void compatibility() {
        check(BloodGroup.AB_POS.canReceiveFrom(BloodGroup.O_NEG), "AB+ takes O-");
        check(BloodGroup.AB_POS.canReceiveFrom(BloodGroup.B_POS), "AB+ takes B+");
        check(BloodGroup.O_NEG.canReceiveFrom(BloodGroup.O_NEG), "O- takes O-");
        check(!BloodGroup.O_NEG.canReceiveFrom(BloodGroup.O_POS), "O- must not take O+");
        check(!BloodGroup.A_POS.canReceiveFrom(BloodGroup.B_POS), "A+ must not take B+");
        check(!BloodGroup.B_NEG.canReceiveFrom(BloodGroup.B_POS), "B- must not take B+");
        check(BloodGroup.A_POS.canReceiveFrom(BloodGroup.A_NEG), "A+ takes A-");
        int total = 0;
        for (BloodGroup r : BloodGroup.values()) for (BloodGroup d : BloodGroup.values()) if (r.canReceiveFrom(d)) total++;
        check(total == 27, "27 valid donor/recipient pairs, got " + total);
        check(BloodGroup.parse(" ab positive ") == BloodGroup.AB_POS, "parse words");
        check(BloodGroup.parse("o-") == BloodGroup.O_NEG, "parse lower-case");
    }

    static void universalDonorLast() {
        List<BloodGroup> order = BloodGroup.A_POS.donorPreferenceOrder();
        check(order.get(0) == BloodGroup.A_POS, "exact first");
        check(order.get(order.size() - 1) == BloodGroup.O_NEG, "O- last: " + order);
        check(order.size() == 4, "A+ has 4 donor groups");
    }

    static void eligibility() {
        AtomicReference<LocalDate> now = new AtomicReference<>(LocalDate.of(2026, 1, 1));
        BloodBankService s = new BloodBankService(now::get);
        Donor d = s.registerDonor("Test One", LocalDate.of(2000, 1, 1), 60, BloodGroup.O_POS, "Raipur", "9876543210");
        s.recordDonation(d.getId());
        now.set(LocalDate.of(2026, 3, 1));               // 59 days later
        expectError(() -> s.recordDonation(d.getId()), "next eligible");
        now.set(LocalDate.of(2026, 4, 2));               // 91 days later
        s.recordDonation(d.getId());
        check(d.getDonationCount() == 2, "second donation after gap");
        Donor light = s.registerDonor("Light Weight", LocalDate.of(2000, 1, 1), 40, BloodGroup.A_POS, "Raipur", "9876543211");
        expectError(() -> s.recordDonation(light.getId()), "weight");
        Donor young = s.registerDonor("Too Young", LocalDate.of(2010, 1, 1), 60, BloodGroup.A_POS, "Raipur", "9876543212");
        expectError(() -> s.recordDonation(young.getId()), "age");
    }

    static void fefo() {
        AtomicReference<LocalDate> now = new AtomicReference<>(LocalDate.of(2026, 1, 1));
        BloodBankService s = new BloodBankService(now::get);
        Donor a = reg(s, "Alpha", BloodGroup.B_POS, "9000000011");
        Donor b = reg(s, "Bravo", BloodGroup.B_POS, "9000000012");
        now.set(LocalDate.of(2026, 1, 10)); BloodUnit late = s.recordDonation(b.getId());
        now.set(LocalDate.of(2026, 1, 5));  BloodUnit early = s.recordDonation(a.getId());   // inserted second but expires first
        now.set(LocalDate.of(2026, 1, 11));
        IssueResult r = s.issueBlood("Ward 1", BloodGroup.B_POS, 1, false);
        check(r.issued().get(0).getId().equals(early.getId()), "earliest expiry must go first");
        check(s.stockSummary().get(BloodGroup.B_POS) == 1, "one left");
        check(late.getId() != null, "sanity");
    }

    static void shortfall() {
        BloodBankService s = new BloodBankService(() -> LocalDate.of(2026, 1, 1));
        Donor o = reg(s, "Oh Neg", BloodGroup.O_NEG, "9000000021");
        Donor a = reg(s, "A Pos", BloodGroup.A_POS, "9000000022");
        s.recordDonation(o.getId()); s.recordDonation(a.getId());
        IssueResult r = s.issueBlood("Hospital", BloodGroup.A_POS, 5, true);
        check(r.issued().size() == 2 && r.shortfall() == 3 && !r.fullyServed(), "2 of 5");
        check(r.issued().get(0).getGroup() == BloodGroup.A_POS, "exact group first");
        IssueResult none = s.issueBlood("Hospital", BloodGroup.B_NEG, 1, true);
        check(none.issued().isEmpty() && none.shortfall() == 1, "nothing compatible left");
        s.recordDonation(reg(s, "Another O", BloodGroup.O_POS, "9000000023").getId());
        IssueResult strict = s.issueBlood("Hospital", BloodGroup.A_POS, 1, false);
        check(strict.issued().isEmpty(), "compatible disabled -> exact only");
    }

    static void expiry() {
        AtomicReference<LocalDate> now = new AtomicReference<>(LocalDate.of(2026, 1, 1));
        BloodBankService s = new BloodBankService(now::get);
        Donor d = reg(s, "Gone Off", BloodGroup.O_POS, "9000000031");
        s.recordDonation(d.getId());
        now.set(LocalDate.of(2026, 2, 5));               // day 35 -> still valid
        check(s.stockSummary().get(BloodGroup.O_POS) == 1, "valid on last day");
        now.set(LocalDate.of(2026, 2, 6));
        check(s.issueBlood("X", BloodGroup.O_POS, 1, true).issued().isEmpty(), "expired not issued");
        check(s.stockSummary().get(BloodGroup.O_POS) == 0, "purged");
    }

    static void citySearch() {
        BloodBankService s = new BloodBankService(() -> LocalDate.of(2026, 1, 1));
        reg(s, "Zed", BloodGroup.O_POS, "Raipur", "9000000041");
        reg(s, "Amy", BloodGroup.A_POS, "RAIPUR", "9000000042");
        reg(s, "Bob", BloodGroup.AB_POS, "Bhilai", "9000000043");
        reg(s, "Cat", BloodGroup.O_NEG, "Durg", "9000000044");
        List<Donor> raipur = s.searchDonors("raipur", null, false);
        check(raipur.size() == 2 && raipur.get(0).getName().equals("Amy"), "case-insensitive, sorted by name");
        check(s.searchDonors("Raipur", BloodGroup.A_POS, false).size() == 1, "group filter");
        check(s.searchDonors("Nowhere", null, false).isEmpty(), "unknown city");
        reg(s, "Dan", BloodGroup.B_POS, "Raipur", "9000000045");     // index must refresh after new registration
        check(s.searchDonors("Raipur", null, false).size() == 3, "index rebuilt");
        check(s.findCompatibleDonors("Raipur", BloodGroup.AB_POS).size() == 3, "AB+ can receive from all");
        check(s.findCompatibleDonors("Raipur", BloodGroup.O_NEG).isEmpty(), "O- patient: no O- donor in Raipur");
    }

    static void validation() {
        BloodBankService s = new BloodBankService(() -> LocalDate.of(2026, 1, 1));
        LocalDate dob = LocalDate.of(2000, 1, 1);
        expectError(() -> s.registerDonor("", dob, 60, BloodGroup.A_POS, "X", "9000000051"), "Name");
        expectError(() -> s.registerDonor("N", dob, 60, BloodGroup.A_POS, "X", "123"), "Phone");
        expectError(() -> s.registerDonor("N", LocalDate.of(2030, 1, 1), 60, BloodGroup.A_POS, "X", "9000000051"), "birth");
        expectError(() -> s.registerDonor("N", dob, 0, BloodGroup.A_POS, "X", "9000000051"), "Weight");
        s.registerDonor("Dup", dob, 60, BloodGroup.A_POS, "X", "9000000052");
        expectError(() -> s.registerDonor("dup", dob, 60, BloodGroup.A_POS, "X", "9000000052"), "already");
        expectError(() -> s.recordDonation("D9999"), "No donor");
        expectError(() -> s.issueBlood("P", BloodGroup.A_POS, 0, true), "Units");
    }

    static void persistence() throws Exception {
        Path dir = Files.createTempDirectory("bloodbank-test");
        BloodBankService s = new BloodBankService(() -> LocalDate.of(2026, 1, 1));
        Donor d = reg(s, "Round Trip", BloodGroup.AB_NEG, "Raipur", "9000000061");
        s.recordDonation(d.getId());
        reg(s, "Never Donated", BloodGroup.O_POS, "Durg", "9000000062");
        CsvStore.save(s, dir);

        BloodBankService t = new BloodBankService(() -> LocalDate.of(2026, 1, 1));
        CsvStore.load(t, dir);
        check(t.donorCount() == 2, "donors restored");
        check(t.getDonor(d.getId()).getDonationCount() == 1 && t.getDonor(d.getId()).getLastDonation() != null, "donation history");
        check(t.getDonor("D0002").getLastDonation() == null, "null last donation");
        check(t.stockSummary().get(BloodGroup.AB_NEG) == 1, "units restored");
        Donor next = reg(t, "After Restart", BloodGroup.A_POS, "Raipur", "9000000063");
        check(next.getId().equals("D0003"), "id sequence continues: " + next.getId());
    }

    // ---------------------------------------------------------------- helpers

    private static Donor reg(BloodBankService s, String name, BloodGroup g, String phone) { return reg(s, name, g, "Raipur", phone); }

    private static Donor reg(BloodBankService s, String name, BloodGroup g, String city, String phone) {
        return s.registerDonor(name, LocalDate.of(1995, 6, 15), 70, g, city, phone);
    }

    private static void check(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }

    private static void expectError(Runnable r, String fragment) {
        try { r.run(); }
        catch (BloodBankException e) {
            if (e.getMessage().toLowerCase().contains(fragment.toLowerCase())) return;
            throw new AssertionError("wrong message: " + e.getMessage() + " (expected '" + fragment + "')");
        }
        throw new AssertionError("expected BloodBankException containing '" + fragment + "'");
    }

    private interface Body { void run() throws Exception; }

    private static void run(String name, Body body) {
        try { body.run(); passed++; System.out.println("  PASS  " + name); }
        catch (Throwable t) { failed++; System.out.println("  FAIL  " + name + " -> " + t.getMessage()); }
    }
}
