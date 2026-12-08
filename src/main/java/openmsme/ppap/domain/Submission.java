package openmsme.ppap.domain;

import java.time.LocalDate;
import java.util.List;

/**
 * A frozen record of one submission: which revision of which element went to
 * the customer (or was on file at the supplier) on that date, and what the
 * customer decided. Entries never change after recording; only the disposition
 * is filled in later.
 */
public final class Submission {

    /** The customer's disposition of a submission. */
    public enum Disposition {
        PENDING("Awaiting customer"),
        APPROVED("Approved"),
        INTERIM("Interim approval"),
        REJECTED("Rejected");

        private final String label;

        Disposition(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public static Disposition parse(String raw) {
            try {
                return valueOf(Revision.clean(raw).toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("\"" + raw + "\" is not a disposition");
            }
        }
    }

    /** One element as it stood in the submission. requirement is "S", "R" or "N/A". */
    public record Entry(int element, String requirement, String rev, LocalDate revDate, String changeLevel,
                        String reference) {
    }

    private final int number;
    private final LocalDate date;
    private final SubmissionLevel level;
    private final String changeLevel;
    private final SubmissionReason reason;
    private final List<Entry> entries;
    private Disposition disposition = Disposition.PENDING;
    private LocalDate dispositionDate;
    private String dispositionNote = "";

    public Submission(int number, LocalDate date, SubmissionLevel level, String changeLevel,
                      SubmissionReason reason, List<Entry> entries) {
        this.number = number;
        this.date = date;
        this.level = level;
        this.changeLevel = changeLevel;
        this.reason = reason;
        this.entries = List.copyOf(entries);
    }

    public int number() {
        return number;
    }

    public LocalDate date() {
        return date;
    }

    public SubmissionLevel level() {
        return level;
    }

    public String changeLevel() {
        return changeLevel;
    }

    public SubmissionReason reason() {
        return reason;
    }

    public List<Entry> entries() {
        return entries;
    }

    public Disposition disposition() {
        return disposition;
    }

    public LocalDate dispositionDate() {
        return dispositionDate;
    }

    public String dispositionNote() {
        return dispositionNote;
    }

    public void decide(Disposition d, LocalDate on, String note) {
        if (d == Disposition.PENDING) {
            dispositionDate = null;
        } else {
            if (on == null) {
                throw new IllegalArgumentException("a disposition needs the date the customer gave it");
            }
            if (on.isBefore(date)) {
                throw new IllegalArgumentException("the disposition date " + on
                        + " is before the submission date " + date);
            }
            dispositionDate = on;
        }
        disposition = d;
        dispositionNote = Revision.clean(note);
    }
}
