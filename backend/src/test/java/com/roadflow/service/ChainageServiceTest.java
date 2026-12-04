package com.roadflow.service;

import com.roadflow.util.Chainage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChainageServiceTest {

    private final ChainageService service = new ChainageService();

    // --- parse / format -------------------------------------------------

    @Test
    void parseKmPlusM() {
        assertEquals(12300, Chainage.parse("12+300"));
        assertEquals(0, Chainage.parse("0+000"));
        assertEquals(20000, Chainage.parse("20+000"));
        assertEquals(500, Chainage.parse("0+500"));
    }

    @Test
    void parsePlainMetres() {
        assertEquals(12300, Chainage.parse("12300"));
    }

    @Test
    void parseInvalid() {
        assertThrows(IllegalArgumentException.class, () -> Chainage.parse("12+1300"));
        assertThrows(IllegalArgumentException.class, () -> Chainage.parse("abc"));
        assertThrows(IllegalArgumentException.class, () -> Chainage.parse("12+"));
        assertThrows(IllegalArgumentException.class, () -> Chainage.parse("-1+000"));
    }

    @Test
    void formatRoundTrip() {
        assertEquals("12+300", Chainage.format(12300));
        assertEquals("0+000", Chainage.format(0));
        assertEquals("10+050", Chainage.format(10050));
        assertEquals("12+300", Chainage.format(Chainage.parse("12+300")));
    }

    // --- union merge ----------------------------------------------------

    @Test
    void mergeUnionCountsOverlapOnce() {
        // Spec example: 10+000–10+500 and 10+300–10+700 -> 700 m, not 900 m.
        List<ChainageService.Interval> merged = service.mergeUnion(List.of(
                new ChainageService.Interval(10000, 10500),
                new ChainageService.Interval(10300, 10700)));
        assertEquals(1, merged.size());
        assertEquals(700, merged.get(0).length());
        assertEquals(700, service.approvedMetres(List.of(
                new ChainageService.Interval(10000, 10500),
                new ChainageService.Interval(10300, 10700))));
    }

    @Test
    void mergeUnionAdjacentTouchingMerges() {
        List<ChainageService.Interval> merged = service.mergeUnion(List.of(
                new ChainageService.Interval(0, 500),
                new ChainageService.Interval(500, 700)));
        assertEquals(1, merged.size());
        assertEquals(700, merged.get(0).length());
    }

    @Test
    void mergeUnionDisjointStaysSeparate() {
        List<ChainageService.Interval> merged = service.mergeUnion(List.of(
                new ChainageService.Interval(10000, 10500),
                new ChainageService.Interval(10700, 11000)));
        assertEquals(2, merged.size());
        assertEquals(800, service.approvedMetres(List.of(
                new ChainageService.Interval(10000, 10500),
                new ChainageService.Interval(10700, 11000))));
    }

    @Test
    void mergeUnionUnsortedAndNested() {
        List<ChainageService.Interval> merged = service.mergeUnion(List.of(
                new ChainageService.Interval(5000, 9000),
                new ChainageService.Interval(1000, 2000),
                new ChainageService.Interval(1500, 6000)));
        assertEquals(1, merged.size());
        assertEquals(8000, merged.get(0).length());
    }

    // --- missing intervals ----------------------------------------------

    @Test
    void missingIntervalsSingleGap() {
        // Approved 10+000–10+500; request 10+000–11+000 -> missing 10+500–11+000.
        List<ChainageService.Interval> missing = service.findMissingIntervals(10000, 11000,
                List.of(new ChainageService.Interval(10000, 10500)));
        assertEquals(List.of(new ChainageService.Interval(10500, 11000)), missing);
    }

    @Test
    void missingIntervalsPanelScenario() {
        // Panel scenario: GSB approved 10+000–10+500 and 10+700–11+000.
        // Request 10+000–11+000 -> missing exactly the 10+500–10+700 gap.
        List<ChainageService.Interval> missing = service.findMissingIntervals(10000, 11000, List.of(
                new ChainageService.Interval(10000, 10500),
                new ChainageService.Interval(10700, 11000)));
        assertEquals(List.of(new ChainageService.Interval(10500, 10700)), missing);
        assertEquals("GSB not approved on 10+500 to 10+700",
                service.missingIntervalsMessage("GSB", missing));
    }

    @Test
    void missingIntervalsNoneWhenFullyCovered() {
        List<ChainageService.Interval> missing = service.findMissingIntervals(10000, 11000, List.of(
                new ChainageService.Interval(9000, 10500),
                new ChainageService.Interval(10400, 12000)));
        assertTrue(missing.isEmpty());
    }

    @Test
    void missingIntervalsMultipleGaps() {
        List<ChainageService.Interval> missing = service.findMissingIntervals(0, 10000, List.of(
                new ChainageService.Interval(1000, 2000),
                new ChainageService.Interval(5000, 6000)));
        assertEquals(List.of(
                new ChainageService.Interval(0, 1000),
                new ChainageService.Interval(2000, 5000),
                new ChainageService.Interval(6000, 10000)), missing);
    }

    @Test
    void missingIntervalsNothingApproved() {
        List<ChainageService.Interval> missing = service.findMissingIntervals(10000, 11000, List.of());
        assertEquals(List.of(new ChainageService.Interval(10000, 11000)), missing);
    }

    // --- overlap ----------------------------------------------------------

    @Test
    void overlapsAnyTrueForPartialOverlap() {
        assertTrue(service.overlapsAny(10400, 10600,
                List.of(new ChainageService.Interval(10000, 10500))));
        assertTrue(service.overlapsAny(9000, 10100,
                List.of(new ChainageService.Interval(10000, 10500))));
        assertTrue(service.overlapsAny(10000, 10500,
                List.of(new ChainageService.Interval(10000, 10500))));
    }

    @Test
    void overlapsAnyFalseForAdjacentTouching() {
        // Adjacent intervals touching at endpoints are OK, not overlap.
        assertFalse(service.overlapsAny(10500, 10700,
                List.of(new ChainageService.Interval(10000, 10500))));
        assertFalse(service.overlapsAny(9000, 10000,
                List.of(new ChainageService.Interval(10000, 10500))));
    }

    // --- range validation -------------------------------------------------

    @Test
    void validateRangeRejectsReversedAndOutOfPackage() {
        assertThrows(IllegalArgumentException.class, () -> service.validateRange(5000, 5000, 0, 20000));
        assertThrows(IllegalArgumentException.class, () -> service.validateRange(6000, 5000, 0, 20000));
        assertThrows(IllegalArgumentException.class, () -> service.validateRange(-100, 5000, 0, 20000));
        assertThrows(IllegalArgumentException.class, () -> service.validateRange(19000, 21000, 0, 20000));
    }

    @Test
    void validateRangeRejectsBelowMinimumLength() {
        assertThrows(IllegalArgumentException.class, () -> service.validateRange(10000, 10050, 0, 20000));
        assertThrows(IllegalArgumentException.class, () -> service.validateRange(10000, 10099, 0, 20000));
    }

    @Test
    void validateRangeAcceptsMinimumLength() {
        assertDoesNotThrow(() -> service.validateRange(10000, 10100, 0, 20000));
        assertDoesNotThrow(() -> service.validateRange(0, 20000, 0, 20000));
    }
}
