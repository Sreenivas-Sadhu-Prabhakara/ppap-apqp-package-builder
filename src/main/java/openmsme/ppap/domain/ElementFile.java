package openmsme.ppap.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Everything held for one PPAP element of one package: its revision history,
 * whether it was ruled not applicable (and why), and a customer override of the
 * level's default requirement.
 *
 * <p>Revision control rules: labels are unique within an element, history is
 * append-only, and the current revision is the one released last. Releasing a
 * revision dated before the current one is refused, so the current revision is
 * always the newest released document.
 */
public final class ElementFile {
    private final Element element;
    private final List<Revision> revisions = new ArrayList<>();
    private boolean notApplicable;
    private String naReason = "";
    private Requirement override;

    public ElementFile(Element element) {
        this.element = element;
    }

    public Element element() {
        return element;
    }

    /** Revisions in the order they entered the history (a released draft moves to the end). */
    public List<Revision> revisions() {
        return Collections.unmodifiableList(revisions);
    }

    public boolean notApplicable() {
        return notApplicable;
    }

    public String naReason() {
        return naReason;
    }

    public Requirement override() {
        return override;
    }

    /** The newest released revision, or null if nothing has been released. */
    public Revision current() {
        for (int i = revisions.size() - 1; i >= 0; i--) {
            if (revisions.get(i).released()) {
                return revisions.get(i);
            }
        }
        return null;
    }

    /** Drafts entered after the current revision (work in progress). */
    public List<Revision> pendingDrafts() {
        List<Revision> out = new ArrayList<>();
        for (Revision r : revisions) {
            if (!r.released()) {
                out.add(r);
            }
        }
        return out;
    }

    public void add(Revision revision) {
        for (Revision r : revisions) {
            if (r.rev().equalsIgnoreCase(revision.rev())) {
                throw new IllegalArgumentException("element " + element.number() + " already has a revision "
                        + r.rev() + "; revision labels cannot be reused");
            }
        }
        if (revision.released()) {
            requireNotOlderThanCurrent(revision);
        }
        revisions.add(revision);
    }

    /** Releases a draft, which then becomes the current revision. */
    public Revision release(String rev) {
        for (int i = 0; i < revisions.size(); i++) {
            Revision r = revisions.get(i);
            if (r.rev().equalsIgnoreCase(Revision.clean(rev))) {
                if (r.released()) {
                    throw new IllegalArgumentException("revision " + r.rev() + " is already released");
                }
                requireNotOlderThanCurrent(r);
                Revision released = r.release();
                revisions.remove(i);
                revisions.add(released);
                return released;
            }
        }
        throw new IllegalArgumentException("element " + element.number() + " has no revision " + rev);
    }

    /** Deletes a draft. Released revisions are history and cannot be deleted. */
    public void discardDraft(String rev) {
        for (int i = 0; i < revisions.size(); i++) {
            Revision r = revisions.get(i);
            if (r.rev().equalsIgnoreCase(Revision.clean(rev))) {
                if (r.released()) {
                    throw new IllegalArgumentException("revision " + r.rev()
                            + " is released; released revisions stay in the history");
                }
                revisions.remove(i);
                return;
            }
        }
        throw new IllegalArgumentException("element " + element.number() + " has no revision " + rev);
    }

    public void markApplicable() {
        notApplicable = false;
        naReason = "";
    }

    public void markNotApplicable(String reason) {
        if (!element.conditional()) {
            throw new IllegalArgumentException("element " + element.number() + " (" + element.title()
                    + ") applies to every part and cannot be marked not applicable");
        }
        String why = Revision.clean(reason);
        if (why.isEmpty()) {
            throw new IllegalArgumentException("say why element " + element.number() + " does not apply");
        }
        notApplicable = true;
        naReason = why;
    }

    public void setOverride(Requirement requirement) {
        if (requirement == Requirement.CUSTOMER) {
            throw new IllegalArgumentException("an override must be S (submit) or R (retain)");
        }
        override = requirement;
    }

    private void requireNotOlderThanCurrent(Revision candidate) {
        Revision cur = current();
        if (cur != null && candidate.date().isBefore(cur.date())) {
            throw new IllegalArgumentException("revision " + candidate.rev() + " is dated " + candidate.date()
                    + ", before the current revision " + cur.rev() + " (" + cur.date()
                    + "); a released revision cannot go back in time");
        }
    }

    /** For loading a saved file only: restores the history exactly as written, without re-validating it. */
    public void restore(List<Revision> history, boolean na, String reason, Requirement over) {
        revisions.clear();
        revisions.addAll(history);
        notApplicable = na;
        naReason = Revision.clean(reason);
        override = over;
    }
}
