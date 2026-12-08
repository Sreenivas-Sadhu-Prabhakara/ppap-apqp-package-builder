package openmsme.ppap.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import openmsme.ppap.domain.Element;
import openmsme.ppap.domain.PpapPackage;
import openmsme.ppap.domain.Requirement;
import openmsme.ppap.domain.Revision;
import openmsme.ppap.domain.Submission;
import openmsme.ppap.domain.SubmissionLevel;
import openmsme.ppap.domain.SubmissionReason;

class StoreTest {

    @TempDir
    Path dir;

    @Test
    void openingAMissingFileCreatesNothing() throws IOException {
        Path f = dir.resolve("data.json");
        Store s = Store.open(f);
        assertEquals(0, (int) s.read(b -> b.packages().size()));
        assertFalse(Files.exists(f));
    }

    @Test
    void everythingSurvivesASaveAndReload() throws IOException {
        Path f = dir.resolve("data.json");
        Store s = Store.open(f);
        LocalDate d = LocalDate.of(2026, 11, 20);
        s.update(b -> {
            b.create("Acme", "AM-1", "Bracket", "DRG-1", "C", SubmissionLevel.L3, SubmissionReason.TOOLING, "n");
            for (Element e : Element.values()) {
                b.addRevision("P1", e, new Revision("A", d, "C", "QA/" + e.number(), "QE", true));
            }
            b.addRevision("P1", Element.MSA, new Revision("B", d.plusDays(1), "C", "", "", false));
            b.setElement("P1", Element.CHECKING_AIDS, false, "", Requirement.SUBMIT);
            b.setElement("P1", Element.APPEARANCE_APPROVAL, true, "not an appearance item", null);
            b.addRevision("P1", Element.PSW, new Revision("B", d.plusDays(5), "C", "QA/18", "QE", true));
            b.recordSubmission("P1", d.plusDays(6), d.plusDays(6));
            b.decide("P1", 1, Submission.Disposition.INTERIM, d.plusDays(9), "run-at-rate pending");
        });

        Store again = Store.open(f);
        String before = s.read(b -> Json.write(Codec.book(b)));
        String after = again.read(b -> Json.write(Codec.book(b)));
        assertEquals(before, after);
        PpapPackage p = again.read(b -> b.get("P1"));
        assertEquals("B", p.file(Element.MSA).revisions().get(1).rev());
        assertFalse(p.file(Element.MSA).revisions().get(1).released());
        assertTrue(p.file(Element.APPEARANCE_APPROVAL).notApplicable());
        assertEquals(Submission.Disposition.INTERIM, p.lastSubmission().disposition());
        assertEquals(SubmissionReason.TOOLING, p.reason());
        assertEquals(2, (int) again.read(b -> b.nextId()));
    }

    @Test
    void aRefusedChangeLeavesMemoryAndDiskUntouched() throws IOException {
        Path f = dir.resolve("data.json");
        Store s = Store.open(f);
        s.update(b -> b.create("Acme", "AM-1", "", "", "C", null, null, ""));
        String disk = Files.readString(f);
        assertThrows(IllegalArgumentException.class, () -> s.update(b -> {
            b.create("Acme", "AM-2", "", "", "C", null, null, "");
            b.create("Acme", "AM-2", "", "", "C", null, null, ""); // duplicate: whole change rolls back
        }));
        assertEquals(1, (int) s.read(b -> b.packages().size()));
        assertEquals(disk, Files.readString(f));
        try (var files = Files.list(dir)) {
            assertEquals(1, files.count(), "no temporary file left behind");
        }
    }

    @Test
    void aCorruptFileIsReportedNotOverwritten() throws IOException {
        Path f = dir.resolve("data.json");
        Files.writeString(f, "{ not json");
        IOException e = assertThrows(IOException.class, () -> Store.open(f));
        assertTrue(e.getMessage().contains("could not be read"));
        assertEquals("{ not json", Files.readString(f));
    }
}
