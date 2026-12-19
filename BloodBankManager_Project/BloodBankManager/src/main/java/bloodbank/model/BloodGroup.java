package bloodbank.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The 8 ABO/Rh groups, with real transfusion compatibility rules. */
public enum BloodGroup {
    O_NEG("O-", 0, false), O_POS("O+", 0, true),
    A_NEG("A-", 1, false), A_POS("A+", 1, true),
    B_NEG("B-", 2, false), B_POS("B+", 2, true),
    AB_NEG("AB-", 3, false), AB_POS("AB+", 3, true);

    private final String label;
    private final int antigens;      // bit 0 = A antigen, bit 1 = B antigen
    private final boolean rhPositive;

    BloodGroup(String label, int antigens, boolean rhPositive) {
        this.label = label;
        this.antigens = antigens;
        this.rhPositive = rhPositive;
    }

    public String label() { return label; }
    @Override public String toString() { return label; }

    public static BloodGroup parse(String text) {
        if (text == null) throw new IllegalArgumentException("Blood group is required");
        String t = text.trim().toUpperCase().replace("POSITIVE", "+").replace("POS", "+")
                .replace("NEGATIVE", "-").replace("NEG", "-").replace(" ", "");
        for (BloodGroup g : values()) if (g.label.equals(t)) return g;
        throw new IllegalArgumentException("Unknown blood group: " + text + " (use A+, A-, B+, B-, AB+, AB-, O+, O-)");
    }

    /** True if a patient of this group can safely receive red cells from the donor group. */
    public boolean canReceiveFrom(BloodGroup donor) {
        boolean abo = (donor.antigens & ~this.antigens) == 0;     // donor may not bring an antigen the patient lacks
        boolean rh = !donor.rhPositive || this.rhPositive;        // Rh+ blood must never go to an Rh- patient
        return abo && rh;
    }

    /** How many groups can receive this one – O- is the most "universal", so it is the most precious. */
    private int versatility() {
        int n = 0;
        for (BloodGroup r : values()) if (r.canReceiveFrom(this)) n++;
        return n;
    }

    /**
     * Donor groups usable for this patient: the exact match first, then compatible groups ordered
     * from least to most versatile, so universal donor blood (O-) is spent last.
     */
    public List<BloodGroup> donorPreferenceOrder() {
        List<BloodGroup> list = new ArrayList<>();
        for (BloodGroup g : values()) if (g != this && canReceiveFrom(g)) list.add(g);
        list.sort(Comparator.comparingInt(BloodGroup::versatility));
        list.add(0, this);
        return list;
    }
}
