package openmsme.ppap.domain;

/** The reasons for submission listed on the AIAG part submission warrant. */
public enum SubmissionReason {
    INITIAL("Initial submission"),
    ENGINEERING_CHANGE("Engineering change(s)"),
    TOOLING("Tooling: transfer, replacement, refurbishment, or additional"),
    CORRECTION("Correction of discrepancy"),
    TOOLING_INACTIVE("Tooling inactive for more than one year"),
    OPTIONAL_CONSTRUCTION("Change to optional construction or material"),
    SUBSUPPLIER_CHANGE("Sub-supplier or material source change"),
    PROCESS_CHANGE("Change in part processing"),
    ADDITIONAL_LOCATION("Parts produced at additional location"),
    OTHER("Other");

    private final String label;

    SubmissionReason(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static SubmissionReason parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return INITIAL;
        }
        try {
            return valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("\"" + raw + "\" is not a reason for submission");
        }
    }
}
