package openmsme.ppap.domain;

/**
 * What a submission level asks of one PPAP element, using the codes of the
 * AIAG PPAP retention/submission table.
 */
public enum Requirement {
    /** Submit to the customer, and retain a copy at the supplier. */
    SUBMIT("S", "Submit to customer"),
    /** Retain at the supplier and make available to the customer on request. */
    RETAIN("R", "Retain at supplier"),
    /** Level 4: the customer defines whether it is submitted. Must be decided before compiling. */
    CUSTOMER("*", "Customer to define");

    private final String code;
    private final String label;

    Requirement(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    /** Parses "S", "R" or "*" (or the enum name). Blank means no value. */
    public static Requirement parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String s = raw.trim();
        for (Requirement r : values()) {
            if (r.code.equalsIgnoreCase(s) || r.name().equalsIgnoreCase(s)) {
                return r;
            }
        }
        throw new IllegalArgumentException("\"" + raw + "\" is not a requirement: use S, R or *");
    }
}
