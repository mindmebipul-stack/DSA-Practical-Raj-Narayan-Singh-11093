package bloodbank.service;

import bloodbank.ds.BinarySearch;
import bloodbank.ds.CustomHashTable;
import bloodbank.ds.SinglyLinkedList;
import bloodbank.ds.Sorting;
import bloodbank.model.BloodGroup;
import bloodbank.model.BloodUnit;
import bloodbank.model.Donor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Core business logic. Where each data structure is used:
 *  - Hash table      : donor registry (id -> Donor) and inventory (blood group -> unit list), O(1) lookups
 *  - Linked list     : per-group stock kept sorted by expiry (FEFO); audit log
 *  - Merge sort      : orders donors / units for reports and searches
 *  - Binary search   : city lookup among donors, expiry-window lookup among units
 */
public class BloodBankService {
    private static final Pattern PHONE = Pattern.compile("\\d{10}");
    private static final Comparator<BloodUnit> BY_EXPIRY =
            Comparator.comparing(BloodUnit::expiresOn).thenComparing(BloodUnit::getId);
    private static final Comparator<Donor> BY_CITY_THEN_NAME =
            Comparator.comparing((Donor d) -> d.getCity().toLowerCase()).thenComparing(d -> d.getName().toLowerCase());

    private final CustomHashTable<String, Donor> donors = new CustomHashTable<>();
    private final CustomHashTable<BloodGroup, SinglyLinkedList<BloodUnit>> inventory = new CustomHashTable<>();
    private final SinglyLinkedList<String> auditLog = new SinglyLinkedList<>();
    private final Supplier<LocalDate> clock;

    private int nextDonorSeq = 1;
    private int nextUnitSeq = 1;
    private Donor[] cityIndex;          // donors sorted by city; rebuilt lazily after a registration
    private boolean cityIndexDirty = true;

    public BloodBankService() { this(LocalDate::now); }

    public BloodBankService(Supplier<LocalDate> clock) {
        this.clock = clock;
        for (BloodGroup g : BloodGroup.values()) inventory.put(g, new SinglyLinkedList<>());
    }

    public LocalDate today() { return clock.get(); }

    // ---------------------------------------------------------------- donors

    public Donor registerDonor(String name, LocalDate dob, int weightKg, BloodGroup group, String city, String phone) {
        name = clean(name);
        city = clean(city);
        phone = phone == null ? "" : phone.trim();
        if (name.isEmpty()) throw new BloodBankException("Name is required");
        if (city.isEmpty()) throw new BloodBankException("City is required");
        if (dob == null || !dob.isBefore(today())) throw new BloodBankException("Date of birth must be in the past");
        if (weightKg <= 0 || weightKg > 250) throw new BloodBankException("Weight must be between 1 and 250 kg");
        if (!PHONE.matcher(phone).matches()) throw new BloodBankException("Phone must be exactly 10 digits");
        for (var e : donors)
            if (e.getValue().getPhone().equals(phone) && e.getValue().getName().equalsIgnoreCase(name))
                throw new BloodBankException("Donor already registered as " + e.getKey());

        String id = String.format("D%04d", nextDonorSeq++);
        Donor d = new Donor(id, name, dob, weightKg, group, city, phone, null, 0);
        donors.put(id, d);
        cityIndexDirty = true;
        log("REGISTER " + id + " " + name + " (" + group + ", " + city + ")");
        return d;
    }

    public Donor getDonor(String id) {
        Donor d = id == null ? null : donors.get(id.trim().toUpperCase());
        if (d == null) throw new BloodBankException("No donor with id " + id);
        return d;
    }

    /** Checks eligibility, collects a unit and adds it to stock in expiry order. */
    public BloodUnit recordDonation(String donorId) {
        Donor d = getDonor(donorId);
        LocalDate today = today();
        String problem = d.eligibilityProblem(today);
        if (problem != null) throw new BloodBankException(d.getName() + " cannot donate: " + problem);

        BloodUnit unit = new BloodUnit(String.format("U%05d", nextUnitSeq++), d.getGroup(), d.getId(),
                today, today.plusDays(BloodUnit.SHELF_LIFE_DAYS));
        inventory.get(d.getGroup()).insertSorted(unit, BY_EXPIRY);
        d.recordDonation(today);
        log("DONATE " + unit.getId() + " " + d.getGroup() + " from " + d.getId());
        return unit;
    }

    // ----------------------------------------------------------------- stock

    /**
     * Issues blood for a patient. Exact group first, then compatible groups (least versatile first,
     * O- last). Inside a group the unit closest to expiry is used first (FEFO), so nothing is wasted.
     */
    public IssueResult issueBlood(String patient, BloodGroup needed, int units, boolean allowCompatible) {
        if (units <= 0) throw new BloodBankException("Units must be at least 1");
        patient = clean(patient);
        if (patient.isEmpty()) throw new BloodBankException("Patient / hospital name is required");
        purgeExpired();

        List<BloodGroup> order = allowCompatible ? needed.donorPreferenceOrder() : List.of(needed);
        List<BloodUnit> issued = new ArrayList<>();
        for (BloodGroup g : order) {
            SinglyLinkedList<BloodUnit> stock = inventory.get(g);
            while (issued.size() < units && !stock.isEmpty()) issued.add(stock.removeFirst());
            if (issued.size() == units) break;
        }
        IssueResult result = new IssueResult(issued, units);
        log("ISSUE " + issued.size() + "/" + units + " of " + needed + " to " + patient
                + (issued.isEmpty() ? "" : " [" + joinIds(issued) + "]"));
        return result;
    }

    /** Removes expired bags from every list; returns how many were discarded. */
    public int purgeExpired() {
        LocalDate today = today();
        int removed = 0;
        for (var e : inventory) removed += e.getValue().removeIf(u -> u.isExpired(today));
        if (removed > 0) log("PURGE " + removed + " expired unit(s)");
        return removed;
    }

    public Map<BloodGroup, Integer> stockSummary() {
        purgeExpired();
        Map<BloodGroup, Integer> map = new EnumMap<>(BloodGroup.class);
        for (BloodGroup g : BloodGroup.values()) map.put(g, inventory.get(g).size());
        return map;
    }

    public List<BloodGroup> lowStock(int threshold) {
        List<BloodGroup> low = new ArrayList<>();
        for (var e : stockSummary().entrySet()) if (e.getValue() < threshold) low.add(e.getKey());
        return low;
    }

    /** Units expiring within the next N days (sorted by expiry). Uses merge sort + two binary searches. */
    public List<BloodUnit> expiringWithin(int days) {
        BloodUnit[] all = allUnits().toArray(new BloodUnit[0]);
        Sorting.mergeSort(all, BY_EXPIRY);
        LocalDate today = today();
        int from = BinarySearch.lowerBound(all, today, BloodUnit::expiresOn, LocalDate::compareTo);
        int to = BinarySearch.upperBound(all, today.plusDays(days), BloodUnit::expiresOn, LocalDate::compareTo);
        List<BloodUnit> out = new ArrayList<>();
        for (int i = from; i < to; i++) out.add(all[i]);
        return out;
    }

    // ---------------------------------------------------------------- search

    /** Finds donors in a city (optionally of one blood group). Binary search on the cached city index. */
    public List<Donor> searchDonors(String city, BloodGroup group, boolean onlyEligible) {
        ensureCityIndex();
        String key = clean(city).toLowerCase();
        int lo = BinarySearch.lowerBound(cityIndex, key, d -> d.getCity().toLowerCase(), String::compareTo);
        int hi = BinarySearch.upperBound(cityIndex, key, d -> d.getCity().toLowerCase(), String::compareTo);
        List<Donor> out = new ArrayList<>();
        LocalDate today = today();
        for (int i = lo; i < hi; i++) {
            Donor d = cityIndex[i];
            if (group != null && d.getGroup() != group) continue;
            if (onlyEligible && !d.isEligible(today)) continue;
            out.add(d);
        }
        return out;
    }

    /** Donors who can give blood to a patient of the given group, in a city, ready to donate today. */
    public List<Donor> findCompatibleDonors(String city, BloodGroup patientGroup) {
        List<Donor> out = new ArrayList<>();
        for (Donor d : searchDonors(city, null, true))
            if (patientGroup.canReceiveFrom(d.getGroup())) out.add(d);
        return out;
    }

    public List<Donor> topDonors(int k) {
        Donor[] all = donors();
        Sorting.mergeSort(all, Comparator.comparingInt(Donor::getDonationCount).reversed()
                .thenComparing(Donor::getId));
        List<Donor> out = new ArrayList<>();
        for (int i = 0; i < Math.min(k, all.length); i++) if (all[i].getDonationCount() > 0) out.add(all[i]);
        return out;
    }

    private void ensureCityIndex() {
        if (!cityIndexDirty && cityIndex != null) return;
        cityIndex = donors();
        Sorting.mergeSort(cityIndex, BY_CITY_THEN_NAME);
        cityIndexDirty = false;
    }

    // ------------------------------------------------------ views / persistence

    private Donor[] donors() {
        Donor[] arr = new Donor[donors.size()];
        int i = 0;
        for (var e : donors) arr[i++] = e.getValue();
        return arr;
    }

    public List<Donor> allDonors() {
        Donor[] arr = donors();
        Sorting.mergeSort(arr, Comparator.comparing(Donor::getId));
        return new ArrayList<>(List.of(arr));
    }

    public List<BloodUnit> allUnits() {
        List<BloodUnit> out = new ArrayList<>();
        for (var e : inventory) for (BloodUnit u : e.getValue()) out.add(u);
        return out;
    }

    /** Re-loads saved state into a fresh service. */
    public void restore(List<Donor> savedDonors, List<BloodUnit> savedUnits) {
        for (Donor d : savedDonors) {
            donors.put(d.getId(), d);
            nextDonorSeq = Math.max(nextDonorSeq, numericPart(d.getId()) + 1);
        }
        for (BloodUnit u : savedUnits) {
            inventory.get(u.getGroup()).insertSorted(u, BY_EXPIRY);
            nextUnitSeq = Math.max(nextUnitSeq, numericPart(u.getId()) + 1);
        }
        cityIndexDirty = true;
    }

    public int donorCount() { return donors.size(); }

    public String hashTableStats() {
        return String.format("Donor table: %d entries, capacity %d, load %.2f, collisions %d, longest chain %d, resizes %d",
                donors.size(), donors.capacity(), donors.loadFactor(), donors.collisions(), donors.longestChain(), donors.resizes());
    }

    public List<String> recentLog(int n) {
        List<String> all = auditLog.toList();
        return all.subList(Math.max(0, all.size() - n), all.size());
    }

    // --------------------------------------------------------------- helpers

    private void log(String msg) { auditLog.addLast(today() + "  " + msg); }

    private static String clean(String s) { return s == null ? "" : s.replace(',', ' ').trim().replaceAll("\\s+", " "); }

    private static int numericPart(String id) { return Integer.parseInt(id.substring(1)); }

    private static String joinIds(List<BloodUnit> units) {
        StringBuilder sb = new StringBuilder();
        for (BloodUnit u : units) { if (sb.length() > 0) sb.append(' '); sb.append(u.getId()); }
        return sb.toString();
    }
}
