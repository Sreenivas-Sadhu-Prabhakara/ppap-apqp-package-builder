package openmsme.ppap.domain;

import static openmsme.ppap.domain.Fixtures.TODAY;
import static openmsme.ppap.domain.Fixtures.rel;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class BookTest {

    private static PpapPackage fill(Book book, String id) {
        for (Element e : Element.values()) {
            book.addRevision(id, e, rel("A", e == Element.PSW ? "2026-12-01" : "2026-11-20", "C"));
        }
        return book.get(id);
    }

    @Test
    void createsSequentialIdsAndRefusesDuplicates() {
        Book b = new Book();
        assertEquals("P1", b.create("Acme", "X-1", "", "", "C", null, null, "").id());
        assertEquals("P2", b.create("Acme", "X-1", "", "", "D", null, null, "").id());
        assertEquals("P3", b.create("Other", "X-1", "", "", "C", null, null, "").id());
        assertThrows(IllegalArgumentException.class, () -> b.create("acme", "x-1", "", "", "c", null, null, ""));
        assertThrows(IllegalArgumentException.class,
                () -> b.updateHeader("P2", "Acme", "X-1", "", "", "C", null, null, ""));
        assertEquals(SubmissionLevel.L3, b.get("P1").level());
        assertThrows(IllegalArgumentException.class, () -> b.get("P99"));
    }

    @Test
    void submissionIsRefusedWhileBlocked() {
        Book b = new Book();
        b.create("Acme", "X-1", "", "", "C", SubmissionLevel.L3, null, "");
        assertThrows(IllegalStateException.class, () -> b.recordSubmission("P1", TODAY, TODAY));
        assertEquals(0, b.get("P1").submissions().size());
    }

    @Test
    void submissionFreezesTheRevisionsAndAwaitsDisposition() {
        Book b = new Book();
        b.create("Acme", "X-1", "", "", "C", SubmissionLevel.L3, null, "");
        fill(b, "P1");
        Submission s = b.recordSubmission("P1", LocalDate.of(2026, 12, 2), TODAY);
        assertEquals(1, s.number());
        assertEquals(18, s.entries().size());
        assertEquals(18, s.entries().get(0).element());
        assertEquals("A", s.entries().get(0).rev());

        // A later revision does not change what was submitted.
        b.addRevision("P1", Element.CONTROL_PLAN, rel("B", "2026-12-03", "C"));
        assertEquals("A", s.entries().stream().filter(e -> e.element() == 7).findFirst().orElseThrow().rev());

        assertThrows(IllegalStateException.class, () -> b.recordSubmission("P1", TODAY, TODAY));
        b.decide("P1", 1, Submission.Disposition.REJECTED, LocalDate.of(2026, 12, 5), "control plan missing a characteristic");
        Submission s2 = b.recordSubmission("P1", TODAY, TODAY);
        assertEquals(2, s2.number());
        assertEquals("B", s2.entries().stream().filter(e -> e.element() == 7).findFirst().orElseThrow().rev());
    }

    @Test
    void dispositionDatesAreChecked() {
        Book b = new Book();
        b.create("Acme", "X-1", "", "", "C", SubmissionLevel.L3, null, "");
        fill(b, "P1");
        b.recordSubmission("P1", LocalDate.of(2026, 12, 2), TODAY);
        assertThrows(IllegalArgumentException.class,
                () -> b.decide("P1", 1, Submission.Disposition.APPROVED, LocalDate.of(2026, 12, 1), ""));
        assertThrows(IllegalArgumentException.class,
                () -> b.decide("P1", 1, Submission.Disposition.APPROVED, null, ""));
        assertThrows(IllegalArgumentException.class,
                () -> b.decide("P1", 2, Submission.Disposition.APPROVED, TODAY, ""));
        b.decide("P1", 1, Submission.Disposition.APPROVED, TODAY, "PSW signed");
        assertEquals(Submission.Disposition.APPROVED, b.get("P1").lastSubmission().disposition());
        assertThrows(IllegalArgumentException.class,
                () -> b.recordSubmission("P1", LocalDate.of(2026, 11, 1), TODAY));
    }

    @Test
    void setElementAppliesApplicabilityAndOverride() {
        Book b = new Book();
        b.create("Acme", "X-1", "", "", "C", SubmissionLevel.L4, null, "");
        b.setElement("P1", Element.MSA, false, "", Requirement.SUBMIT);
        assertEquals(Requirement.SUBMIT, b.get("P1").requirement(Element.MSA));
        b.setElement("P1", Element.CHECKING_AIDS, true, "no part-specific aids", null);
        assertEquals(null, b.get("P1").requirement(Element.CHECKING_AIDS));
        assertThrows(IllegalArgumentException.class, () -> b.setElement("P1", Element.PSW, true, "x", null));
    }

    @Test
    void restoreNeverReusesAnId() {
        Book b = new Book();
        b.restore(java.util.List.of(new PpapPackage("P7")), 2);
        assertEquals(8, b.nextId());
    }
}
