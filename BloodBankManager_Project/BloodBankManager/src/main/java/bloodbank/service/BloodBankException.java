package bloodbank.service;

/** Business-rule violation (unknown donor, ineligible donor, bad input...). */
public class BloodBankException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public BloodBankException(String message) { super(message); }
}
