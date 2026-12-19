package bloodbank.model;

import java.time.LocalDate;

/** One bag of whole blood. Shelf life is 35 days (CPDA-1 bag). */
public class BloodUnit {
    public static final int SHELF_LIFE_DAYS = 35;

    private final String id;
    private final BloodGroup group;
    private final String donorId;
    private final LocalDate collectedOn;
    private final LocalDate expiresOn;

    public BloodUnit(String id, BloodGroup group, String donorId, LocalDate collectedOn, LocalDate expiresOn) {
        this.id = id; this.group = group; this.donorId = donorId;
        this.collectedOn = collectedOn; this.expiresOn = expiresOn;
    }

    public String getId() { return id; }
    public BloodGroup getGroup() { return group; }
    public String getDonorId() { return donorId; }
    public LocalDate collectedOn() { return collectedOn; }
    public LocalDate expiresOn() { return expiresOn; }

    public boolean isExpired(LocalDate today) { return today.isAfter(expiresOn); }

    @Override public String toString() {
        return String.format("%-7s %-4s donor=%-6s collected=%s expires=%s", id, group, donorId, collectedOn, expiresOn);
    }
}
