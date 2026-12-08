package openmsme.ppap.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * One PPAP package: one part number for one customer at one engineering change
 * level, holding all eighteen elements and the history of its submissions.
 */
public final class PpapPackage {
    private final String id;
    private String customer = "";
    private String partNumber = "";
    private String partName = "";
    private String drawingNumber = "";
    private String changeLevel = "";
    private SubmissionLevel level = SubmissionLevel.DEFAULT;
    private SubmissionReason reason = SubmissionReason.INITIAL;
    private String notes = "";
    private final Map<Element, ElementFile> elements = new EnumMap<>(Element.class);
    private final List<Submission> submissions = new ArrayList<>();

    public PpapPackage(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("a package needs an id");
        }
        this.id = id;
        for (Element e : Element.values()) {
            elements.put(e, new ElementFile(e));
        }
    }

    public String id() {
        return id;
    }

    public String customer() {
        return customer;
    }

    public String partNumber() {
        return partNumber;
    }

    public String partName() {
        return partName;
    }

    public String drawingNumber() {
        return drawingNumber;
    }

    /** The engineering change level of the design record; every record is checked against it. */
    public String changeLevel() {
        return changeLevel;
    }

    public SubmissionLevel level() {
        return level;
    }

    public SubmissionReason reason() {
        return reason;
    }

    public String notes() {
        return notes;
    }

    public ElementFile file(Element e) {
        return elements.get(e);
    }

    public List<Submission> submissions() {
        return Collections.unmodifiableList(submissions);
    }

    public Submission lastSubmission() {
        return submissions.isEmpty() ? null : submissions.get(submissions.size() - 1);
    }

    public Submission submission(int number) {
        for (Submission s : submissions) {
            if (s.number() == number) {
                return s;
            }
        }
        throw new IllegalArgumentException("package " + id + " has no submission " + number);
    }

    /**
     * What this package owes for the element: the customer override if one is
     * set, otherwise the level's default; null when ruled not applicable.
     */
    public Requirement requirement(Element e) {
        ElementFile f = elements.get(e);
        if (f.notApplicable()) {
            return null;
        }
        return f.override() != null ? f.override() : e.defaultFor(level);
    }

    public void setHeader(String customer, String partNumber, String partName, String drawingNumber,
                          String changeLevel, SubmissionLevel level, SubmissionReason reason, String notes) {
        this.customer = Revision.clean(customer);
        this.partNumber = Revision.clean(partNumber);
        this.partName = Revision.clean(partName);
        this.drawingNumber = Revision.clean(drawingNumber);
        this.changeLevel = Revision.clean(changeLevel);
        this.level = level == null ? SubmissionLevel.DEFAULT : level;
        this.reason = reason == null ? SubmissionReason.INITIAL : reason;
        this.notes = Revision.clean(notes);
    }

    /** Appends a submission; Book records new ones, and loading a saved file restores old ones. */
    public void addSubmission(Submission s) {
        submissions.add(s);
    }
}
