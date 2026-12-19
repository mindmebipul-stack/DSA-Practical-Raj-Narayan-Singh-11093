package bloodbank.model;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;

public class Donor {
    public static final int MIN_AGE = 18, MAX_AGE = 65, MIN_WEIGHT_KG = 45, GAP_DAYS = 90;

    private final String id;
    private final String name;
    private final LocalDate dob;
    private final int weightKg;
    private final BloodGroup group;
    private final String city;
    private final String phone;
    private LocalDate lastDonation;
    private int donationCount;

    public Donor(String id, String name, LocalDate dob, int weightKg, BloodGroup group,
                 String city, String phone, LocalDate lastDonation, int donationCount) {
        this.id = id; this.name = name; this.dob = dob; this.weightKg = weightKg; this.group = group;
        this.city = city; this.phone = phone; this.lastDonation = lastDonation; this.donationCount = donationCount;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public LocalDate getDob() { return dob; }
    public int getWeightKg() { return weightKg; }
    public BloodGroup getGroup() { return group; }
    public String getCity() { return city; }
    public String getPhone() { return phone; }
    public LocalDate getLastDonation() { return lastDonation; }
    public int getDonationCount() { return donationCount; }

    public int ageOn(LocalDate date) { return Period.between(dob, date).getYears(); }

    /** Returns null when the donor may donate on the given date, otherwise the reason they may not. */
    public String eligibilityProblem(LocalDate on) {
        int age = ageOn(on);
        if (age < MIN_AGE || age > MAX_AGE) return "age " + age + " is outside the allowed range " + MIN_AGE + "-" + MAX_AGE;
        if (weightKg < MIN_WEIGHT_KG) return "weight " + weightKg + " kg is below the minimum of " + MIN_WEIGHT_KG + " kg";
        if (lastDonation != null) {
            long days = ChronoUnit.DAYS.between(lastDonation, on);
            if (days < GAP_DAYS)
                return "donated " + days + " days ago; next eligible on " + lastDonation.plusDays(GAP_DAYS);
        }
        return null;
    }

    public boolean isEligible(LocalDate on) { return eligibilityProblem(on) == null; }

    public void recordDonation(LocalDate on) { lastDonation = on; donationCount++; }

    @Override public String toString() {
        return String.format("%-6s %-22s %-4s %-12s %s  donations=%d", id, name, group, city, phone, donationCount);
    }
}
