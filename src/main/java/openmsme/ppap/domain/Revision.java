package openmsme.ppap.domain;

import java.time.LocalDate;

/**
 * One revision of one PPAP element's record. The document itself is never
 * stored: {@code reference} says where it is kept (a path, a binder tab, a
 * document-control number).
 *
 * @param rev         the revision label printed on the document (A, B, 01, ...)
 * @param date        the date on the document
 * @param changeLevel the part's engineering change level the record was made against
 * @param reference   where the document is kept
 * @param author      who prepared it
 * @param released    false for a draft, which is never compiled into a package
 */
public record Revision(String rev, LocalDate date, String changeLevel, String reference, String author,
                       boolean released) {

    public Revision {
        rev = clean(rev);
        changeLevel = clean(changeLevel);
        reference = clean(reference);
        author = clean(author);
        if (rev.isEmpty()) {
            throw new IllegalArgumentException("a revision needs a revision label");
        }
        if (date == null) {
            throw new IllegalArgumentException("revision " + rev + " needs the date on the document");
        }
    }

    public Revision release() {
        return new Revision(rev, date, changeLevel, reference, author, true);
    }

    static String clean(String s) {
        return s == null ? "" : s.strip();
    }
}
