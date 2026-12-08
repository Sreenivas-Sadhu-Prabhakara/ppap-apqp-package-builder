package openmsme.ppap.domain;

import java.util.List;

/**
 * Renders a compiled package as a printable HTML index sheet (the cover of the
 * binder) or as CSV. Pure string building; every user value is escaped.
 */
public final class IndexRenderer {

    private IndexRenderer() {
    }

    public static String html(PackageIndex index) {
        PpapPackage p = index.pkg();
        StringBuilder b = new StringBuilder(8192);
        b.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
                .append("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'self'; ")
                .append("style-src 'self'; script-src 'self'\">\n")
                .append("<title>PPAP index · ").append(esc(p.partNumber())).append(" · ")
                .append(esc(p.customer())).append("</title>\n")
                .append("<link rel=\"stylesheet\" href=\"/assets/style.css\">\n")
                .append("<link rel=\"stylesheet\" href=\"/assets/accent.css\">\n")
                .append("<link rel=\"stylesheet\" href=\"/assets/app.css\">\n")
                .append("</head>\n<body class=\"sheet\">\n<main class=\"wrap\">\n");

        b.append("<h1>PPAP submission index</h1>\n<table class=\"meta\">\n");
        meta(b, "Customer", p.customer());
        meta(b, "Part number", p.partNumber());
        meta(b, "Part name", p.partName());
        meta(b, "Drawing number", p.drawingNumber());
        meta(b, "Engineering change level", p.changeLevel());
        meta(b, "Submission level", p.level().number() + " — " + p.level().description());
        meta(b, "Reason for submission", p.reason().label());
        meta(b, "Compiled on", String.valueOf(index.compiledOn()));
        b.append("</table>\n");

        if (index.ready()) {
            b.append("<p class=\"verdict ok\">Complete: every applicable element has a released revision at change level ")
                    .append(esc(p.changeLevel())).append(".</p>\n");
        } else {
            b.append("<p class=\"verdict bad\">NOT READY — ").append(index.count(Finding.Severity.BLOCKER))
                    .append(" blocker(s). Do not send this package.</p>\n");
        }

        b.append("<table class=\"index\">\n<thead><tr><th>Tab</th><th>#</th><th>Element</th><th>Req.</th>")
                .append("<th>Rev</th><th>Dated</th><th>Change level</th><th>Kept at</th></tr></thead>\n<tbody>\n");
        for (PackageIndex.Row r : index.rows()) {
            Revision c = r.current();
            b.append("<tr").append(r.requirement() == null ? " class=\"na\"" : "").append("><td>")
                    .append(r.tab() > 0 ? String.valueOf(r.tab()) : "")
                    .append("</td><td>").append(r.element().number())
                    .append("</td><td>").append(esc(r.element().title()));
            if (r.requirement() == null) {
                b.append("<br><small>Not applicable: ").append(esc(r.naReason())).append("</small>");
            }
            b.append("</td><td>").append(esc(r.requirementCode()))
                    .append("</td><td>").append(c == null ? (r.requirement() == null ? "" : "MISSING") : esc(c.rev()))
                    .append("</td><td>").append(c == null ? "" : c.date())
                    .append("</td><td>").append(c == null ? "" : esc(c.changeLevel()))
                    .append("</td><td>").append(c == null ? "" : esc(c.reference()))
                    .append("</td></tr>\n");
        }
        b.append("</tbody>\n</table>\n<p class=\"legend\">S = submitted to the customer · R = retained at the")
                .append(" supplier and available on request · N/A = ruled not applicable to this part.</p>\n");

        List<Finding> findings = index.findings();
        if (!findings.isEmpty()) {
            b.append("<h2>Findings</h2>\n<ul class=\"findings\">\n");
            for (Finding f : findings) {
                b.append("<li class=\"").append(f.severity() == Finding.Severity.BLOCKER ? "bad" : "warn")
                        .append("\"><strong>").append(f.severity().name().toLowerCase()).append("</strong> ")
                        .append(f.element() > 0 ? "element " + f.element() + ": " : "")
                        .append(esc(f.message())).append("</li>\n");
            }
            b.append("</ul>\n");
        }
        b.append("<p class=\"legend\">Compiled by PPAP/APQP Package Builder (Open MSME). A checklist aid: the")
                .append(" customer's own requirements and the current AIAG PPAP manual govern.</p>\n")
                .append("</main>\n</body>\n</html>\n");
        return b.toString();
    }

    public static String csv(PackageIndex index) {
        PpapPackage p = index.pkg();
        StringBuilder b = new StringBuilder();
        b.append("customer,part_number,change_level,level,tab,element,title,requirement,rev,rev_date,")
                .append("rev_change_level,kept_at,not_applicable_reason\r\n");
        for (PackageIndex.Row r : index.rows()) {
            Revision c = r.current();
            b.append(cell(p.customer())).append(',')
                    .append(cell(p.partNumber())).append(',')
                    .append(cell(p.changeLevel())).append(',')
                    .append(p.level().number()).append(',')
                    .append(r.tab() > 0 ? r.tab() : "").append(',')
                    .append(r.element().number()).append(',')
                    .append(cell(r.element().title())).append(',')
                    .append(r.requirementCode()).append(',')
                    .append(c == null ? "" : cell(c.rev())).append(',')
                    .append(c == null ? "" : c.date()).append(',')
                    .append(c == null ? "" : cell(c.changeLevel())).append(',')
                    .append(c == null ? "" : cell(c.reference())).append(',')
                    .append(cell(r.naReason())).append("\r\n");
        }
        return b.toString();
    }

    private static void meta(StringBuilder b, String k, String v) {
        b.append("<tr><th>").append(esc(k)).append("</th><td>").append(esc(v)).append("</td></tr>\n");
    }

    static String esc(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder b = new StringBuilder(s.length());
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '&' -> b.append("&amp;");
                case '<' -> b.append("&lt;");
                case '>' -> b.append("&gt;");
                case '"' -> b.append("&quot;");
                case '\'' -> b.append("&#39;");
                default -> b.append(ch);
            }
        }
        return b.toString();
    }

    // Quotes when needed, and defuses a leading = + - @ so a spreadsheet does not run it as a formula.
    static String cell(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        String v = "=+-@".indexOf(s.charAt(0)) >= 0 ? "'" + s : s;
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
