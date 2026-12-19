package bloodbank.service;

import bloodbank.model.BloodUnit;
import java.util.List;

public record IssueResult(List<BloodUnit> issued, int requested) {
    public int shortfall() { return requested - issued.size(); }
    public boolean fullyServed() { return shortfall() == 0; }
}
