package openmsme.ppap.domain;

import static openmsme.ppap.domain.Requirement.CUSTOMER;
import static openmsme.ppap.domain.Requirement.RETAIN;
import static openmsme.ppap.domain.Requirement.SUBMIT;

/**
 * The eighteen PPAP elements, in the order the AIAG PPAP manual lists them,
 * with the default retention/submission code for each of the five levels.
 *
 * <p>The matrix is the one commonly reproduced from the PPAP 4th edition
 * retention/submission table. A customer's own requirements override it, which
 * is why every element of a package can carry an override.
 *
 * <p>"Conditional" elements are the ones the manual makes depend on the part or
 * the customer (design responsibility, appearance items, customer request);
 * only those may be marked not applicable, and only with a reason.
 */
public enum Element {
    DESIGN_RECORD(1, "Design records", false, "", RETAIN, SUBMIT, SUBMIT, CUSTOMER, RETAIN),
    ENGINEERING_CHANGES(2, "Authorized engineering change documents", true,
            "only for changes not yet recorded in the design record", RETAIN, SUBMIT, SUBMIT, CUSTOMER, RETAIN),
    CUSTOMER_ENGINEERING_APPROVAL(3, "Customer engineering approval", true,
            "when the customer requires it", RETAIN, RETAIN, SUBMIT, CUSTOMER, RETAIN),
    DESIGN_FMEA(4, "Design FMEA", true,
            "when the supplier is design-responsible", RETAIN, RETAIN, SUBMIT, CUSTOMER, RETAIN),
    PROCESS_FLOW(5, "Process flow diagram", false, "", RETAIN, RETAIN, SUBMIT, CUSTOMER, RETAIN),
    PROCESS_FMEA(6, "Process FMEA", false, "", RETAIN, RETAIN, SUBMIT, CUSTOMER, RETAIN),
    CONTROL_PLAN(7, "Control plan", false, "", RETAIN, RETAIN, SUBMIT, CUSTOMER, RETAIN),
    MSA(8, "Measurement system analysis studies", false, "", RETAIN, RETAIN, SUBMIT, CUSTOMER, RETAIN),
    DIMENSIONAL_RESULTS(9, "Dimensional results", false, "", RETAIN, SUBMIT, SUBMIT, CUSTOMER, RETAIN),
    MATERIAL_PERFORMANCE(10, "Records of material / performance test results", false, "",
            RETAIN, SUBMIT, SUBMIT, CUSTOMER, RETAIN),
    INITIAL_PROCESS_STUDIES(11, "Initial process studies", true,
            "when special characteristics are designated", RETAIN, RETAIN, SUBMIT, CUSTOMER, RETAIN),
    QUALIFIED_LAB(12, "Qualified laboratory documentation", false, "", RETAIN, SUBMIT, SUBMIT, CUSTOMER, RETAIN),
    APPEARANCE_APPROVAL(13, "Appearance approval report (AAR)", true,
            "only for designated appearance items", SUBMIT, SUBMIT, SUBMIT, CUSTOMER, RETAIN),
    SAMPLE_PARTS(14, "Sample production parts", false, "", RETAIN, SUBMIT, SUBMIT, CUSTOMER, RETAIN),
    MASTER_SAMPLE(15, "Master sample", false, "", RETAIN, RETAIN, RETAIN, CUSTOMER, RETAIN),
    CHECKING_AIDS(16, "Checking aids", true,
            "when part-specific checking aids are used or requested", RETAIN, RETAIN, RETAIN, CUSTOMER, RETAIN),
    CUSTOMER_SPECIFIC(17, "Records of compliance with customer-specific requirements", true,
            "when the customer has specific requirements", RETAIN, RETAIN, SUBMIT, CUSTOMER, RETAIN),
    PSW(18, "Part submission warrant (PSW)", false, "", SUBMIT, SUBMIT, SUBMIT, SUBMIT, RETAIN);

    private final int number;
    private final String title;
    private final boolean conditional;
    private final String condition;
    private final Requirement[] byLevel;

    Element(int number, String title, boolean conditional, String condition, Requirement... byLevel) {
        this.number = number;
        this.title = title;
        this.conditional = conditional;
        this.condition = condition;
        this.byLevel = byLevel;
    }

    public int number() {
        return number;
    }

    public String title() {
        return title;
    }

    /** Whether the element may be marked not applicable to a part. */
    public boolean conditional() {
        return conditional;
    }

    /** When a conditional element applies, in a few words. */
    public String condition() {
        return condition;
    }

    /** The default code for this element at the given level. */
    public Requirement defaultFor(SubmissionLevel level) {
        return byLevel[level.number() - 1];
    }

    public static Element of(int number) {
        for (Element e : values()) {
            if (e.number == number) {
                return e;
            }
        }
        throw new IllegalArgumentException("PPAP elements are numbered 1 to 18, not " + number);
    }
}
