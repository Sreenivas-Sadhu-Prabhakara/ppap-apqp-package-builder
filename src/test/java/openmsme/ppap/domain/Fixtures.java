package openmsme.ppap.domain;

import java.time.LocalDate;

/** A package with every element released at change level "C", dated before the warrant. */
final class Fixtures {
    static final LocalDate TODAY = LocalDate.of(2026, 12, 8);

    private Fixtures() {
    }

    static Revision rel(String rev, String date, String changeLevel) {
        return new Revision(rev, LocalDate.parse(date), changeLevel, "QA/PPAP/" + rev, "QE", true);
    }

    static Revision draft(String rev, String date, String changeLevel) {
        return new Revision(rev, LocalDate.parse(date), changeLevel, "QA/PPAP/" + rev, "QE", false);
    }

    static PpapPackage complete(SubmissionLevel level) {
        PpapPackage p = new PpapPackage("P1");
        p.setHeader("Acme Motors", "AM-1001", "Bracket", "DRG-1001", "C", level, SubmissionReason.INITIAL, "");
        for (Element e : Element.values()) {
            if (e != Element.PSW) {
                p.file(e).add(rel("A", "2026-11-20", "C"));
            }
        }
        p.file(Element.PSW).add(rel("A", "2026-12-01", "C"));
        return p;
    }
}
