package openmsme.ppap.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Checks a package against its submission level before it goes out. The
 * blockers are the reasons a PPAP pack comes back: an element missing, a record
 * made against an old engineering change level, a level-4 element nobody asked
 * the customer about, an element waved off as not applicable without a reason.
 */
public final class Checker {

    private Checker() {
    }

    public static List<Finding> check(PpapPackage pkg, LocalDate today) {
        List<Finding> out = new ArrayList<>();
        if (pkg.customer().isEmpty()) {
            out.add(Finding.blocker(0, "Name the customer the package is for."));
        }
        if (pkg.partNumber().isEmpty()) {
            out.add(Finding.blocker(0, "Enter the customer part number."));
        }
        if (pkg.changeLevel().isEmpty()) {
            out.add(Finding.blocker(0, "Enter the engineering change level of the design record;"
                    + " every record is checked against it."));
        }

        for (Element e : Element.values()) {
            ElementFile f = pkg.file(e);
            int n = e.number();
            if (f.notApplicable()) {
                if (!e.conditional()) {
                    out.add(Finding.blocker(n, e.title() + " applies to every part and cannot be not applicable."));
                } else if (f.naReason().isEmpty()) {
                    out.add(Finding.blocker(n, e.title() + " is marked not applicable without a reason."));
                }
                continue;
            }

            Requirement req = pkg.requirement(e);
            if (req == Requirement.CUSTOMER) {
                out.add(Finding.blocker(n, "Level 4: record whether the customer wants " + e.title()
                        + " submitted (S) or retained (R)."));
            }

            Revision cur = f.current();
            List<Revision> drafts = f.pendingDrafts();
            if (cur == null) {
                String where = req == Requirement.SUBMIT ? "must be submitted" : "must be on file at the supplier";
                String draftNote = drafts.isEmpty() ? "" : " (revision " + drafts.get(drafts.size() - 1).rev()
                        + " is still a draft)";
                out.add(Finding.blocker(n, e.title() + " " + where + " but has no released revision" + draftNote
                        + "."));
                continue;
            }

            if (cur.changeLevel().isEmpty()) {
                out.add(Finding.warning(n, e.title() + " rev " + cur.rev()
                        + " does not say which engineering change level it was made against."));
            } else if (!pkg.changeLevel().isEmpty() && !cur.changeLevel().equalsIgnoreCase(pkg.changeLevel())) {
                out.add(Finding.blocker(n, e.title() + " rev " + cur.rev() + " was made against change level "
                        + cur.changeLevel() + ", but the part is at change level " + pkg.changeLevel() + "."));
            }
            if (cur.reference().isEmpty()) {
                out.add(Finding.warning(n, e.title() + " rev " + cur.rev()
                        + " does not say where the document is kept."));
            }
            if (today != null && cur.date().isAfter(today)) {
                out.add(Finding.warning(n, e.title() + " rev " + cur.rev() + " is dated " + cur.date()
                        + ", which is in the future."));
            }
            for (Revision d : drafts) {
                out.add(Finding.warning(n, e.title() + " has draft rev " + d.rev()
                        + " not yet released; the package uses rev " + cur.rev() + "."));
            }
        }

        checkWarrantIsLast(pkg, out);
        return out;
    }

    // The warrant declares that the records behind it are complete, so a record
    // revised after the warrant was signed means the warrant no longer covers it.
    private static void checkWarrantIsLast(PpapPackage pkg, List<Finding> out) {
        Revision psw = pkg.file(Element.PSW).current();
        if (psw == null) {
            return;
        }
        for (Element e : Element.values()) {
            if (e == Element.PSW || pkg.requirement(e) == null) {
                continue;
            }
            Revision cur = pkg.file(e).current();
            if (cur != null && cur.date().isAfter(psw.date())) {
                out.add(Finding.warning(Element.PSW.number(), "The warrant (rev " + psw.rev() + ", " + psw.date()
                        + ") is older than " + e.title() + " rev " + cur.rev() + " (" + cur.date()
                        + "); re-sign the warrant after the last record changes."));
            }
        }
    }

    public static boolean hasBlockers(List<Finding> findings) {
        for (Finding f : findings) {
            if (f.severity() == Finding.Severity.BLOCKER) {
                return true;
            }
        }
        return false;
    }
}
