package openmsme.ppap.domain;

/**
 * One problem with a package. A blocker stops the package being compiled as
 * ready or recorded as submitted; a warning is shown but does not.
 *
 * @param element the element number, or 0 for the package as a whole
 */
public record Finding(Severity severity, int element, String message) {
    public enum Severity { BLOCKER, WARNING }

    static Finding blocker(int element, String message) {
        return new Finding(Severity.BLOCKER, element, message);
    }

    static Finding warning(int element, String message) {
        return new Finding(Severity.WARNING, element, message);
    }
}
