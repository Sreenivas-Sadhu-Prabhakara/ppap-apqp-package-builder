package openmsme.ppap.domain;

import static openmsme.ppap.domain.Fixtures.TODAY;
import static openmsme.ppap.domain.Fixtures.complete;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class PackageIndexTest {

    @Test
    void levelThreeBinderPutsWarrantFirstThenSubmittedThenRetained() {
        PackageIndex idx = PackageIndex.compile(complete(SubmissionLevel.L3), TODAY);
        assertTrue(idx.ready());
        List<PackageIndex.Row> rows = idx.rows();
        assertEquals(18, rows.size());
        assertEquals(Element.PSW, rows.get(0).element());
        assertEquals(1, rows.get(0).tab());
        assertEquals(Element.DESIGN_RECORD, rows.get(1).element());
        assertEquals(2, rows.get(1).tab());
        assertEquals(16, rows.get(15).tab());
        assertEquals(Element.MASTER_SAMPLE, rows.get(16).element());
        assertEquals(0, rows.get(16).tab());
        assertEquals("R", rows.get(17).requirementCode());
    }

    @Test
    void levelOneSubmitsTwoTabsAndNotApplicableGoesLast() {
        PpapPackage p = complete(SubmissionLevel.L1);
        p.file(Element.DESIGN_FMEA).markNotApplicable("customer is design-responsible");
        PackageIndex idx = PackageIndex.compile(p, TODAY);
        long tabs = idx.rows().stream().filter(r -> r.tab() > 0).count();
        assertEquals(2, tabs);
        PackageIndex.Row last = idx.rows().get(17);
        assertEquals(Element.DESIGN_FMEA, last.element());
        assertNull(last.requirement());
        assertEquals("N/A", last.requirementCode());
    }

    @Test
    void levelFiveHasNoTabs() {
        PackageIndex idx = PackageIndex.compile(complete(SubmissionLevel.L5), TODAY);
        assertTrue(idx.rows().stream().allMatch(r -> r.tab() == 0));
        assertEquals(Element.DESIGN_RECORD, idx.rows().get(0).element());
    }

    @Test
    void overrideMovesAnElementBetweenSubmittedAndRetained() {
        PpapPackage p = complete(SubmissionLevel.L3);
        p.file(Element.MASTER_SAMPLE).setOverride(Requirement.SUBMIT);
        p.file(Element.DESIGN_FMEA).setOverride(Requirement.RETAIN);
        PackageIndex idx = PackageIndex.compile(p, TODAY);
        assertEquals(16, idx.rows().stream().filter(r -> r.tab() > 0).count());
        assertTrue(idx.rows().stream().anyMatch(r -> r.element() == Element.MASTER_SAMPLE && r.tab() > 0));
    }

    @Test
    void aBlockedPackageIsNotReady() {
        PpapPackage p = new PpapPackage("P5");
        PackageIndex idx = PackageIndex.compile(p, TODAY);
        assertFalse(idx.ready());
        assertEquals(21, idx.count(Finding.Severity.BLOCKER));
    }
}
