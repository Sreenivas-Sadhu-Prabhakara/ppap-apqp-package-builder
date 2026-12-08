package openmsme.ppap.domain;

import static openmsme.ppap.domain.Fixtures.TODAY;
import static openmsme.ppap.domain.Fixtures.complete;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class IndexRendererTest {

    @Test
    void htmlEscapesUserTextAndShowsVerdict() {
        PpapPackage p = complete(SubmissionLevel.L3);
        p.setHeader("<script>alert(1)</script>", "AM-1001", "", "", "C", SubmissionLevel.L3, null, "");
        String html = IndexRenderer.html(PackageIndex.compile(p, TODAY));
        assertFalse(html.contains("<script>alert"));
        assertTrue(html.contains("&lt;script&gt;"));
        assertTrue(html.contains("Complete: every applicable element"));
        assertTrue(html.contains("Part submission warrant (PSW)"));
    }

    @Test
    void htmlMarksMissingElementsAndNotReady() {
        PpapPackage p = new PpapPackage("P1");
        String html = IndexRenderer.html(PackageIndex.compile(p, TODAY));
        assertTrue(html.contains("NOT READY"));
        assertTrue(html.contains("MISSING"));
    }

    @Test
    void csvHasOneRowPerElementAndDefusesFormulas() {
        PpapPackage p = complete(SubmissionLevel.L3);
        p.file(Element.MSA).add(new Revision("B", LocalDate.of(2026, 11, 25), "C", "=HYPERLINK(\"x\"),y", "", true));
        String csv = IndexRenderer.csv(PackageIndex.compile(p, TODAY));
        String[] lines = csv.split("\r\n");
        assertEquals(19, lines.length);
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"x\"\"),y\""));
    }

    @Test
    void cellQuotesOnlyWhenNeeded() {
        assertEquals("plain", IndexRenderer.cell("plain"));
        assertEquals("\"a,b\"", IndexRenderer.cell("a,b"));
        assertEquals("'-1", IndexRenderer.cell("-1"));
        assertEquals("", IndexRenderer.cell(null));
    }
}
