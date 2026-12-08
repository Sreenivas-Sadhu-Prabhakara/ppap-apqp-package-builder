package openmsme.ppap.app;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import openmsme.ppap.domain.Book;
import openmsme.ppap.domain.Element;
import openmsme.ppap.domain.ElementFile;
import openmsme.ppap.domain.Finding;
import openmsme.ppap.domain.PackageIndex;
import openmsme.ppap.domain.PpapPackage;
import openmsme.ppap.domain.Requirement;
import openmsme.ppap.domain.Revision;
import openmsme.ppap.domain.Submission;
import openmsme.ppap.domain.SubmissionLevel;
import openmsme.ppap.domain.SubmissionReason;

/** Converts the domain to and from the plain maps and lists {@link Json} reads and writes. */
final class Codec {

    static final int FORMAT = 1;

    private Codec() {
    }

    // ---------- the data file ----------

    static Map<String, Object> book(Book book) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("format", FORMAT);
        m.put("nextId", book.nextId());
        List<Object> list = new ArrayList<>();
        for (PpapPackage p : book.packages()) {
            list.add(pkg(p));
        }
        m.put("packages", list);
        return m;
    }

    static Book book(Map<String, Object> m) {
        Book book = new Book();
        List<PpapPackage> loaded = new ArrayList<>();
        for (Object o : list(m, "packages")) {
            loaded.add(pkg(asMap(o)));
        }
        book.restore(loaded, integer(m, "nextId", 1));
        return book;
    }

    static Map<String, Object> pkg(PpapPackage p) {
        Map<String, Object> m = header(p);
        List<Object> els = new ArrayList<>();
        for (Element e : Element.values()) {
            ElementFile f = p.file(e);
            Map<String, Object> em = new LinkedHashMap<>();
            em.put("element", e.number());
            em.put("notApplicable", f.notApplicable());
            em.put("naReason", f.naReason());
            em.put("override", f.override() == null ? "" : f.override().code());
            List<Object> revs = new ArrayList<>();
            for (Revision r : f.revisions()) {
                revs.add(revision(r));
            }
            em.put("revisions", revs);
            els.add(em);
        }
        m.put("elements", els);
        List<Object> subs = new ArrayList<>();
        for (Submission s : p.submissions()) {
            subs.add(submission(s));
        }
        m.put("submissions", subs);
        return m;
    }

    static Map<String, Object> header(PpapPackage p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.id());
        m.put("customer", p.customer());
        m.put("partNumber", p.partNumber());
        m.put("partName", p.partName());
        m.put("drawingNumber", p.drawingNumber());
        m.put("changeLevel", p.changeLevel());
        m.put("level", p.level().number());
        m.put("reason", p.reason().name());
        m.put("notes", p.notes());
        return m;
    }

    static PpapPackage pkg(Map<String, Object> m) {
        PpapPackage p = new PpapPackage(str(m, "id"));
        p.setHeader(str(m, "customer"), str(m, "partNumber"), str(m, "partName"), str(m, "drawingNumber"),
                str(m, "changeLevel"), SubmissionLevel.of(integer(m, "level", 3)),
                SubmissionReason.parse(str(m, "reason")), str(m, "notes"));
        for (Object o : list(m, "elements")) {
            Map<String, Object> em = asMap(o);
            Element e = Element.of(integer(em, "element", 0));
            List<Revision> revs = new ArrayList<>();
            for (Object r : list(em, "revisions")) {
                revs.add(revision(asMap(r)));
            }
            p.file(e).restore(revs, bool(em, "notApplicable"), str(em, "naReason"),
                    Requirement.parse(str(em, "override")));
        }
        for (Object o : list(m, "submissions")) {
            p.addSubmission(submission(asMap(o)));
        }
        return p;
    }

    static Map<String, Object> revision(Revision r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rev", r.rev());
        m.put("date", r.date().toString());
        m.put("changeLevel", r.changeLevel());
        m.put("reference", r.reference());
        m.put("author", r.author());
        m.put("released", r.released());
        return m;
    }

    static Revision revision(Map<String, Object> m) {
        return new Revision(str(m, "rev"), date(m, "date"), str(m, "changeLevel"), str(m, "reference"),
                str(m, "author"), bool(m, "released"));
    }

    static Map<String, Object> submission(Submission s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("number", s.number());
        m.put("date", s.date().toString());
        m.put("level", s.level().number());
        m.put("changeLevel", s.changeLevel());
        m.put("reason", s.reason().name());
        m.put("disposition", s.disposition().name());
        m.put("dispositionDate", s.dispositionDate() == null ? "" : s.dispositionDate().toString());
        m.put("dispositionNote", s.dispositionNote());
        List<Object> entries = new ArrayList<>();
        for (Submission.Entry e : s.entries()) {
            Map<String, Object> em = new LinkedHashMap<>();
            em.put("element", e.element());
            em.put("requirement", e.requirement());
            em.put("rev", e.rev());
            em.put("revDate", e.revDate() == null ? "" : e.revDate().toString());
            em.put("changeLevel", e.changeLevel());
            em.put("reference", e.reference());
            entries.add(em);
        }
        m.put("entries", entries);
        return m;
    }

    static Submission submission(Map<String, Object> m) {
        List<Submission.Entry> entries = new ArrayList<>();
        for (Object o : list(m, "entries")) {
            Map<String, Object> em = asMap(o);
            entries.add(new Submission.Entry(integer(em, "element", 0), str(em, "requirement"), str(em, "rev"),
                    date(em, "revDate"), str(em, "changeLevel"), str(em, "reference")));
        }
        Submission s = new Submission(integer(m, "number", 1), date(m, "date"),
                SubmissionLevel.of(integer(m, "level", 3)), str(m, "changeLevel"),
                SubmissionReason.parse(str(m, "reason")), entries);
        String d = str(m, "disposition");
        if (!d.isEmpty()) {
            s.decide(Submission.Disposition.parse(d), date(m, "dispositionDate"), str(m, "dispositionNote"));
        }
        return s;
    }

    // ---------- API views ----------

    static Map<String, Object> view(PackageIndex index) {
        PpapPackage p = index.pkg();
        Map<String, Object> m = pkg(p);
        m.put("ready", index.ready());
        m.put("blockers", index.count(Finding.Severity.BLOCKER));
        m.put("warnings", index.count(Finding.Severity.WARNING));
        List<Object> reqs = new ArrayList<>();
        for (Element e : Element.values()) {
            Requirement r = p.requirement(e);
            Map<String, Object> rm = new LinkedHashMap<>();
            rm.put("element", e.number());
            rm.put("requirement", r == null ? "N/A" : r.code());
            rm.put("default", e.defaultFor(p.level()).code());
            Revision cur = p.file(e).current();
            rm.put("current", cur == null ? null : revision(cur));
            reqs.add(rm);
        }
        m.put("status", reqs);
        List<Object> rows = new ArrayList<>();
        for (PackageIndex.Row r : index.rows()) {
            Map<String, Object> rm = new LinkedHashMap<>();
            rm.put("tab", r.tab());
            rm.put("element", r.element().number());
            rm.put("requirement", r.requirementCode());
            rows.add(rm);
        }
        m.put("index", rows);
        List<Object> fs = new ArrayList<>();
        for (Finding f : index.findings()) {
            Map<String, Object> fm = new LinkedHashMap<>();
            fm.put("severity", f.severity().name());
            fm.put("element", f.element());
            fm.put("message", f.message());
            fs.add(fm);
        }
        m.put("findings", fs);
        return m;
    }

    // ---------- field helpers ----------

    @SuppressWarnings("unchecked")
    static Map<String, Object> asMap(Object o) {
        if (o instanceof Map) {
            return (Map<String, Object>) o;
        }
        throw new IllegalArgumentException("expected a JSON object");
    }

    static List<Object> list(Map<String, Object> m, String k) {
        Object v = m.get(k);
        if (v == null) {
            return List.of();
        }
        if (v instanceof List<?> l) {
            return new ArrayList<>(l);
        }
        throw new IllegalArgumentException(k + " must be a list");
    }

    static String str(Map<String, Object> m, String k) {
        Object v = m.get(k);
        if (v == null) {
            return "";
        }
        if (v instanceof String s) {
            return s;
        }
        if (v instanceof BigDecimal || v instanceof Boolean) {
            return v.toString();
        }
        throw new IllegalArgumentException(k + " must be text");
    }

    static boolean bool(Map<String, Object> m, String k) {
        Object v = m.get(k);
        if (v == null) {
            return false;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        throw new IllegalArgumentException(k + " must be true or false");
    }

    static int integer(Map<String, Object> m, String k, int fallback) {
        Object v = m.get(k);
        if (v == null || (v instanceof String s && s.isBlank())) {
            return fallback;
        }
        try {
            if (v instanceof BigDecimal d) {
                return d.intValueExact();
            }
            if (v instanceof String s) {
                return Integer.parseInt(s.trim());
            }
        } catch (ArithmeticException | NumberFormatException e) {
            // fall through to the error below
        }
        throw new IllegalArgumentException(k + " must be a whole number");
    }

    static LocalDate date(Map<String, Object> m, String k) {
        String s = str(m, k).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(k + " \"" + s + "\" is not a date (use YYYY-MM-DD)");
        }
    }
}
