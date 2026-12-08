package openmsme.ppap.domain;

/**
 * The five PPAP submission levels (AIAG PPAP, 4th edition). Level 3 is the
 * default when the customer has not said otherwise.
 */
public enum SubmissionLevel {
    L1(1, "Warrant only (and, for designated appearance items, an Appearance Approval Report) submitted to the customer."),
    L2(2, "Warrant with product samples and limited supporting data submitted to the customer."),
    L3(3, "Warrant with product samples and complete supporting data submitted to the customer."),
    L4(4, "Warrant and other requirements as defined by the customer."),
    L5(5, "Warrant with product samples and complete supporting data reviewed at the supplier's manufacturing location.");

    public static final SubmissionLevel DEFAULT = L3;

    private final int number;
    private final String description;

    SubmissionLevel(int number, String description) {
        this.number = number;
        this.description = description;
    }

    public int number() {
        return number;
    }

    public String description() {
        return description;
    }

    public static SubmissionLevel of(int number) {
        for (SubmissionLevel l : values()) {
            if (l.number == number) {
                return l;
            }
        }
        throw new IllegalArgumentException("submission level must be 1 to 5, not " + number);
    }
}
