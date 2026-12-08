package openmsme.ppap.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The compiled, indexed package: every element in binder order with what is
 * owed for it, the revision that will go in, and a tab number for each item
 * that is submitted to the customer.
 *
 * <p>Binder order puts the warrant first, then the submitted elements in
 * element order, then what is retained at the supplier, then what was ruled
 * not applicable. Tabs number only the submitted items, 1 upwards.
 */
public record PackageIndex(PpapPackage pkg, LocalDate compiledOn, List<Row> rows, List<Finding> findings) {

    /**
     * @param tab         binder tab for a submitted item, or 0
     * @param requirement null when ruled not applicable
     * @param current     the revision that goes in, or null if none is released
     */
    public record Row(int tab, Element element, Requirement requirement, Revision current, String naReason) {
        public String requirementCode() {
            return requirement == null ? "N/A" : requirement.code();
        }
    }

    public boolean ready() {
        return !Checker.hasBlockers(findings);
    }

    public int count(Finding.Severity severity) {
        int n = 0;
        for (Finding f : findings) {
            if (f.severity() == severity) {
                n++;
            }
        }
        return n;
    }

    public static PackageIndex compile(PpapPackage pkg, LocalDate today) {
        List<Element> submitted = new ArrayList<>();
        List<Element> retained = new ArrayList<>();
        List<Element> notApplicable = new ArrayList<>();
        if (pkg.requirement(Element.PSW) == Requirement.SUBMIT) {
            submitted.add(Element.PSW);
        }
        for (Element e : Element.values()) {
            Requirement r = pkg.requirement(e);
            if (r == null) {
                notApplicable.add(e);
            } else if (r == Requirement.SUBMIT) {
                if (e != Element.PSW) {
                    submitted.add(e);
                }
            } else {
                retained.add(e);
            }
        }

        List<Row> rows = new ArrayList<>();
        int tab = 0;
        for (Element e : submitted) {
            rows.add(row(pkg, e, ++tab));
        }
        for (Element e : retained) {
            rows.add(row(pkg, e, 0));
        }
        for (Element e : notApplicable) {
            rows.add(row(pkg, e, 0));
        }
        return new PackageIndex(pkg, today, List.copyOf(rows), Checker.check(pkg, today));
    }

    private static Row row(PpapPackage pkg, Element e, int tab) {
        ElementFile f = pkg.file(e);
        return new Row(tab, e, pkg.requirement(e), f.current(), f.naReason());
    }
}
