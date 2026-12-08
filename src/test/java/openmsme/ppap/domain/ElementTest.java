package openmsme.ppap.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ElementTest {

    @Test
    void eighteenElementsNumberedInOrder() {
        assertEquals(18, Element.values().length);
        for (int i = 0; i < 18; i++) {
            assertEquals(i + 1, Element.values()[i].number());
            assertEquals(Element.values()[i], Element.of(i + 1));
        }
        assertThrows(IllegalArgumentException.class, () -> Element.of(19));
    }

    @Test
    void warrantIsSubmittedAtLevelsOneToFourAndRetainedAtFive() {
        for (int l = 1; l <= 4; l++) {
            assertEquals(Requirement.SUBMIT, Element.PSW.defaultFor(SubmissionLevel.of(l)));
        }
        assertEquals(Requirement.RETAIN, Element.PSW.defaultFor(SubmissionLevel.L5));
    }

    @Test
    void levelOneSubmitsOnlyWarrantAndAppearanceReport() {
        for (Element e : Element.values()) {
            boolean submitted = e.defaultFor(SubmissionLevel.L1) == Requirement.SUBMIT;
            assertEquals(e == Element.PSW || e == Element.APPEARANCE_APPROVAL, submitted, e.title());
        }
    }

    @Test
    void levelThreeSubmitsAllButMasterSampleAndCheckingAids() {
        for (Element e : Element.values()) {
            Requirement r = e.defaultFor(SubmissionLevel.L3);
            boolean retained = e == Element.MASTER_SAMPLE || e == Element.CHECKING_AIDS;
            assertEquals(retained ? Requirement.RETAIN : Requirement.SUBMIT, r, e.title());
        }
    }

    @Test
    void levelFourLeavesEverythingButTheWarrantToTheCustomer() {
        for (Element e : Element.values()) {
            Requirement r = e.defaultFor(SubmissionLevel.L4);
            assertEquals(e == Element.PSW ? Requirement.SUBMIT : Requirement.CUSTOMER, r, e.title());
        }
    }

    @Test
    void levelFiveRetainsEverything() {
        for (Element e : Element.values()) {
            assertEquals(Requirement.RETAIN, e.defaultFor(SubmissionLevel.L5));
        }
    }

    @Test
    void onlyConditionalElementsCarryACondition() {
        for (Element e : Element.values()) {
            assertEquals(e.conditional(), !e.condition().isEmpty(), e.title());
        }
        assertFalse(Element.PSW.conditional());
        assertFalse(Element.CONTROL_PLAN.conditional());
        assertTrue(Element.APPEARANCE_APPROVAL.conditional());
        assertTrue(Element.DESIGN_FMEA.conditional());
    }

    @Test
    void parsesRequirementCodes() {
        assertEquals(Requirement.SUBMIT, Requirement.parse("s"));
        assertEquals(Requirement.RETAIN, Requirement.parse(" R "));
        assertEquals(Requirement.CUSTOMER, Requirement.parse("*"));
        assertEquals(null, Requirement.parse(""));
        assertThrows(IllegalArgumentException.class, () -> Requirement.parse("X"));
        assertThrows(IllegalArgumentException.class, () -> SubmissionLevel.of(6));
    }
}
