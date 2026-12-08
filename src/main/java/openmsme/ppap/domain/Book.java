package openmsme.ppap.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * All the packages a supplier is keeping, and the operations on them. Every
 * change goes through here so the rules are enforced in one place.
 */
public final class Book {
    private final List<PpapPackage> packages = new ArrayList<>();
    private int nextId = 1;

    public List<PpapPackage> packages() {
        return Collections.unmodifiableList(packages);
    }

    public int nextId() {
        return nextId;
    }

    public PpapPackage get(String id) {
        for (PpapPackage p : packages) {
            if (p.id().equals(id)) {
                return p;
            }
        }
        throw new IllegalArgumentException("no package " + id);
    }

    /** Creates a package. The same part number and change level for the same customer is refused as a duplicate. */
    public PpapPackage create(String customer, String partNumber, String partName, String drawingNumber,
                              String changeLevel, SubmissionLevel level, SubmissionReason reason, String notes) {
        String id = "P" + nextId;
        PpapPackage p = new PpapPackage(id);
        p.setHeader(customer, partNumber, partName, drawingNumber, changeLevel, level, reason, notes);
        requireUnique(p, null);
        nextId++;
        packages.add(p);
        return p;
    }

    public PpapPackage updateHeader(String id, String customer, String partNumber, String partName,
                                    String drawingNumber, String changeLevel, SubmissionLevel level,
                                    SubmissionReason reason, String notes) {
        PpapPackage p = get(id);
        PpapPackage probe = new PpapPackage(id);
        probe.setHeader(customer, partNumber, partName, drawingNumber, changeLevel, level, reason, notes);
        requireUnique(probe, id);
        p.setHeader(customer, partNumber, partName, drawingNumber, changeLevel, level, reason, notes);
        return p;
    }

    public void delete(String id) {
        packages.remove(get(id));
    }

    public Revision addRevision(String id, Element e, Revision r) {
        get(id).file(e).add(r);
        return r;
    }

    public Revision release(String id, Element e, String rev) {
        return get(id).file(e).release(rev);
    }

    public void discardDraft(String id, Element e, String rev) {
        get(id).file(e).discardDraft(rev);
    }

    /** Sets applicability and the customer override in one go. */
    public ElementFile setElement(String id, Element e, boolean notApplicable, String reason, Requirement override) {
        ElementFile f = get(id).file(e);
        if (notApplicable) {
            f.markNotApplicable(reason);
        } else {
            f.markApplicable();
        }
        f.setOverride(override);
        return f;
    }

    /**
     * Freezes the package as submitted on {@code date}. Refused while the
     * package has blockers, or while an earlier submission still awaits the
     * customer's disposition.
     */
    public Submission recordSubmission(String id, LocalDate date, LocalDate today) {
        if (date == null) {
            throw new IllegalArgumentException("a submission needs the date it was sent");
        }
        PpapPackage p = get(id);
        Submission last = p.lastSubmission();
        if (last != null && last.disposition() == Submission.Disposition.PENDING) {
            throw new IllegalStateException("submission " + last.number()
                    + " is still awaiting the customer; record its disposition first");
        }
        if (last != null && date.isBefore(last.date())) {
            throw new IllegalArgumentException("submission date " + date + " is before submission "
                    + last.number() + " (" + last.date() + ")");
        }
        PackageIndex index = PackageIndex.compile(p, today);
        if (!index.ready()) {
            throw new IllegalStateException("the package has " + index.count(Finding.Severity.BLOCKER)
                    + " blocker(s) and cannot be recorded as submitted");
        }
        List<Submission.Entry> entries = new ArrayList<>();
        for (PackageIndex.Row r : index.rows()) {
            Revision c = r.current();
            entries.add(new Submission.Entry(r.element().number(), r.requirementCode(),
                    c == null ? "" : c.rev(), c == null ? null : c.date(),
                    c == null ? "" : c.changeLevel(), c == null ? "" : c.reference()));
        }
        Submission s = new Submission(last == null ? 1 : last.number() + 1, date, p.level(), p.changeLevel(),
                p.reason(), entries);
        p.addSubmission(s);
        return s;
    }

    public Submission decide(String id, int number, Submission.Disposition d, LocalDate on, String note) {
        Submission s = get(id).submission(number);
        s.decide(d, on, note);
        return s;
    }

    /** For loading a saved file only. */
    public void restore(List<PpapPackage> loaded, int next) {
        packages.clear();
        packages.addAll(loaded);
        int floor = 1;
        for (PpapPackage p : loaded) {
            if (p.id().matches("P\\d+")) {
                floor = Math.max(floor, Integer.parseInt(p.id().substring(1)) + 1);
            }
        }
        nextId = Math.max(next, floor);
    }

    private void requireUnique(PpapPackage candidate, String exceptId) {
        for (PpapPackage p : packages) {
            if (p.id().equals(exceptId)) {
                continue;
            }
            if (!candidate.partNumber().isEmpty()
                    && p.customer().equalsIgnoreCase(candidate.customer())
                    && p.partNumber().equalsIgnoreCase(candidate.partNumber())
                    && p.changeLevel().equalsIgnoreCase(candidate.changeLevel())) {
                throw new IllegalArgumentException("package " + p.id() + " already covers part "
                        + p.partNumber() + " at change level " + p.changeLevel() + " for " + p.customer());
            }
        }
    }
}
