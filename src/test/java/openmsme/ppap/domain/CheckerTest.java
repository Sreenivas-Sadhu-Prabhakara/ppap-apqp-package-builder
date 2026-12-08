package openmsme.ppap.domain;

import static openmsme.ppap.domain.Fixtures.TODAY;
import static openmsme.ppap.domain.Fixtures.complete;
import static openmsme.ppap.domain.Fixtures.draft;
import static openmsme.ppap.domain.Fixtures.rel;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class CheckerTest {

    private static List<Finding> blockers(PpapPackage p) {
        return Checker.check(p, TODAY).stream().filter(f -> f.severity() == Finding.Severity.BLOCKER).toList();
    }

    private static List<Finding> warnings(PpapPackage p) {
        return Checker.check(p, TODAY).stream().filter(f -> f.severity() == Finding.Severity.WARNING).toList();
    }

    @Test
    void aCompletePackageHasNoFindings() {
        assertEquals(List.of(), Checker.check(complete(SubmissionLevel.L3), TODAY));
    }

    @Test
    void anEmptyPackageIsBlockedOnEveryElementAndTheHeader() {
        PpapPackage p = new PpapPackage("P9");
        List<Finding> b = blockers(p);
        assertEquals(18 + 3, b.size());
        assertTrue(b.stream().anyMatch(f -> f.element() == 0 && f.message().contains("change level")));
    }

    @Test
    void aRecordAtAnOldChangeLevelBlocks() {
        PpapPackage p = complete(SubmissionLevel.L3);
        p.file(Element.CONTROL_PLAN).add(rel("B", "2026-11-25", "B"));
        List<Finding> b = blockers(p);
        assertEquals(1, b.size());
        assertEquals(7, b.get(0).element());
        assertTrue(b.get(0).message().contains("change level B"));
    }

    @Test
    void changeLevelComparisonIgnoresCase() {
        PpapPackage p = complete(SubmissionLevel.L3);
        p.file(Element.CONTROL_PLAN).add(rel("B", "2026-11-25", "c"));
        assertTrue(blockers(p).isEmpty());
    }

    @Test
    void anEngineeringChangeMakesEveryOldRecordMisRevisioned() {
        PpapPackage p = complete(SubmissionLevel.L3);
        p.setHeader(p.customer(), p.partNumber(), p.partName(), p.drawingNumber(), "D", p.level(),
                SubmissionReason.ENGINEERING_CHANGE, "");
        assertEquals(18, blockers(p).size());
    }

    @Test
    void aRetainedElementMustStillBeOnFile() {
        PpapPackage p = complete(SubmissionLevel.L3);
        PpapPackage fresh = new PpapPackage("P2");
        fresh.setHeader("Acme", "X", "", "", "C", SubmissionLevel.L3, null, "");
        for (Element e : Element.values()) {
            if (e != Element.MASTER_SAMPLE) {
                for (Revision r : p.file(e).revisions()) {
                    fresh.file(e).add(r);
                }
            }
        }
        List<Finding> b = blockers(fresh);
        assertEquals(1, b.size());
        assertTrue(b.get(0).message().contains("must be on file at the supplier"));
    }

    @Test
    void aDraftDoesNotCountAndIsNamed() {
        PpapPackage p = new PpapPackage("P3");
        p.file(Element.MSA).add(draft("A", "2026-11-01", "C"));
        Finding f = blockers(p).stream().filter(x -> x.element() == 8).findFirst().orElseThrow();
        assertTrue(f.message().contains("revision A is still a draft"));
    }

    @Test
    void levelFourNeedsTheCustomersDecisionPerElement() {
        PpapPackage p = complete(SubmissionLevel.L4);
        assertEquals(17, blockers(p).size());
        for (Element e : Element.values()) {
            if (e != Element.PSW) {
                p.file(e).setOverride(Requirement.RETAIN);
            }
        }
        assertTrue(blockers(p).isEmpty());
    }

    @Test
    void notApplicableNeedsAConditionalElementAndAReason() {
        PpapPackage p = complete(SubmissionLevel.L3);
        p.file(Element.APPEARANCE_APPROVAL).markNotApplicable("functional bracket, no appearance designation");
        assertTrue(blockers(p).isEmpty());
        // A hand-edited data file can still carry a bad N/A; the checker catches it.
        p.file(Element.PROCESS_FMEA).restore(List.of(), true, "", null);
        assertEquals(1, blockers(p).size());
    }

    @Test
    void warrantOlderThanARecordIsWarned() {
        PpapPackage p = complete(SubmissionLevel.L3);
        p.file(Element.DIMENSIONAL_RESULTS).add(rel("B", "2026-12-05", "C"));
        List<Finding> w = warnings(p);
        assertEquals(1, w.size());
        assertEquals(18, w.get(0).element());
        assertTrue(w.get(0).message().contains("re-sign"));
        assertTrue(blockers(p).isEmpty());
    }

    @Test
    void futureDatesMissingReferencesAndPendingDraftsWarn() {
        PpapPackage p = complete(SubmissionLevel.L3);
        p.file(Element.MSA).add(new Revision("B", TODAY.plusDays(3), "C", "", "", true));
        p.file(Element.CONTROL_PLAN).add(draft("B", "2026-12-02", "C"));
        List<Finding> w = warnings(p);
        assertTrue(w.stream().anyMatch(f -> f.element() == 8 && f.message().contains("future")));
        assertTrue(w.stream().anyMatch(f -> f.element() == 8 && f.message().contains("where the document is kept")));
        assertTrue(w.stream().anyMatch(f -> f.element() == 7 && f.message().contains("draft rev B")));
        assertFalse(Checker.hasBlockers(Checker.check(p, TODAY)));
    }

    @Test
    void blankChangeLevelOnARecordWarns() {
        PpapPackage p = complete(SubmissionLevel.L3);
        p.file(Element.MSA).add(new Revision("B", TODAY.minusDays(10), "", "lab", "", true));
        assertTrue(warnings(p).stream().anyMatch(f -> f.element() == 8 && f.message().contains("does not say which")));
    }
}
