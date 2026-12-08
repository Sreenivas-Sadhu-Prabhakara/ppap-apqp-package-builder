package openmsme.ppap.domain;

import static openmsme.ppap.domain.Fixtures.draft;
import static openmsme.ppap.domain.Fixtures.rel;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class ElementFileTest {

    @Test
    void currentIsTheLastReleasedRevision() {
        ElementFile f = new ElementFile(Element.CONTROL_PLAN);
        assertNull(f.current());
        f.add(rel("A", "2026-01-10", "B"));
        f.add(rel("B", "2026-03-01", "C"));
        f.add(draft("C", "2026-04-01", "C"));
        assertEquals("B", f.current().rev());
        assertEquals(1, f.pendingDrafts().size());
    }

    @Test
    void releasingADraftMakesItCurrent() {
        ElementFile f = new ElementFile(Element.PROCESS_FMEA);
        f.add(draft("02", "2026-05-01", "C"));
        f.add(rel("01", "2026-04-01", "C"));
        assertEquals("01", f.current().rev());
        f.release("02");
        assertEquals("02", f.current().rev());
        assertTrue(f.pendingDrafts().isEmpty());
        assertEquals("02", f.revisions().get(1).rev());
    }

    @Test
    void revisionLabelsAreUniqueIgnoringCase() {
        ElementFile f = new ElementFile(Element.MSA);
        f.add(rel("a", "2026-01-01", "C"));
        assertThrows(IllegalArgumentException.class, () -> f.add(draft("A", "2026-02-01", "C")));
    }

    @Test
    void aReleaseCannotGoBackInTime() {
        ElementFile f = new ElementFile(Element.MSA);
        f.add(rel("B", "2026-06-01", "C"));
        assertThrows(IllegalArgumentException.class, () -> f.add(rel("C", "2026-05-01", "C")));
        f.add(draft("D", "2026-05-15", "C"));
        assertThrows(IllegalArgumentException.class, () -> f.release("D"));
        f.add(rel("E", "2026-06-01", "C")); // same day is fine
        assertEquals("E", f.current().rev());
    }

    @Test
    void releasedHistoryCannotBeDiscarded() {
        ElementFile f = new ElementFile(Element.MSA);
        f.add(rel("A", "2026-01-01", "C"));
        f.add(draft("B", "2026-02-01", "C"));
        assertThrows(IllegalArgumentException.class, () -> f.discardDraft("A"));
        assertThrows(IllegalArgumentException.class, () -> f.release("A"));
        assertThrows(IllegalArgumentException.class, () -> f.release("Z"));
        f.discardDraft("b");
        assertEquals(1, f.revisions().size());
    }

    @Test
    void onlyConditionalElementsMayBeNotApplicableAndOnlyWithAReason() {
        ElementFile pfmea = new ElementFile(Element.PROCESS_FMEA);
        assertThrows(IllegalArgumentException.class, () -> pfmea.markNotApplicable("no"));
        ElementFile aar = new ElementFile(Element.APPEARANCE_APPROVAL);
        assertThrows(IllegalArgumentException.class, () -> aar.markNotApplicable("  "));
        aar.markNotApplicable("not a designated appearance item");
        assertTrue(aar.notApplicable());
        aar.markApplicable();
        assertFalse(aar.notApplicable());
        assertEquals("", aar.naReason());
    }

    @Test
    void overrideMustBeSubmitOrRetain() {
        ElementFile f = new ElementFile(Element.MSA);
        assertThrows(IllegalArgumentException.class, () -> f.setOverride(Requirement.CUSTOMER));
        f.setOverride(Requirement.SUBMIT);
        assertEquals(Requirement.SUBMIT, f.override());
    }

    @Test
    void revisionNeedsLabelAndDate() {
        assertThrows(IllegalArgumentException.class, () -> new Revision(" ", LocalDate.now(), "", "", "", true));
        assertThrows(IllegalArgumentException.class, () -> new Revision("A", null, "", "", "", true));
        assertEquals("A", new Revision(" A ", LocalDate.now(), null, null, null, false).rev());
    }
}
