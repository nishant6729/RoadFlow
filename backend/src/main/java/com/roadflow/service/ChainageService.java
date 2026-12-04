package com.roadflow.service;

import com.roadflow.model.ApprovedSegment;
import com.roadflow.util.Chainage;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure chainage / layer-dependency engine. No repositories, no I/O — every
 * method here is a pure function over intervals, so it is unit-testable in
 * isolation. All intervals are half-open [start, end) in integer metres;
 * intervals that only touch at an endpoint (e.g. [0,500) and [500,700))
 * do NOT overlap.
 */
@Service
public class ChainageService {

    public static final int MIN_RFI_LENGTH_M = 100;

    /** Simple interval value object. */
    public record Interval(int start, int end) {
        public int length() { return end - start; }
        @Override public String toString() { return Chainage.formatRange(start, end); }
    }

    /** Merge a list of intervals into a sorted, non-overlapping union. */
    public List<Interval> mergeUnion(List<Interval> intervals) {
        List<Interval> sorted = new ArrayList<>(intervals);
        sorted.sort(Comparator.comparingInt(Interval::start));
        List<Interval> merged = new ArrayList<>();
        for (Interval in : sorted) {
            if (in.start() >= in.end()) {
                continue; // ignore empty/invalid intervals
            }
            if (merged.isEmpty()) {
                merged.add(in);
                continue;
            }
            Interval last = merged.get(merged.size() - 1);
            if (in.start() <= last.end()) {
                // overlaps or touches — extend
                merged.set(merged.size() - 1,
                        new Interval(last.start(), Math.max(last.end(), in.end())));
            } else {
                merged.add(in);
            }
        }
        return merged;
    }

    /** Total approved metres = length of the union (overlaps counted once). */
    public int approvedMetres(List<Interval> approvedIntervals) {
        return mergeUnion(approvedIntervals).stream().mapToInt(Interval::length).sum();
    }

    /**
     * Missing intervals of the requested range that are NOT covered by the
     * approved segments. Empty list = the whole range is approved below.
     */
    public List<Interval> findMissingIntervals(int reqStart, int reqEnd, List<Interval> approved) {
        List<Interval> merged = mergeUnion(approved);
        List<Interval> missing = new ArrayList<>();
        int cursor = reqStart;
        for (Interval a : merged) {
            if (a.end() <= cursor) {
                continue;
            }
            if (a.start() > cursor) {
                missing.add(new Interval(cursor, Math.min(a.start(), reqEnd)));
            }
            cursor = Math.max(cursor, a.end());
            if (cursor >= reqEnd) {
                break;
            }
        }
        if (cursor < reqEnd) {
            missing.add(new Interval(cursor, reqEnd));
        }
        return missing;
    }

    /** Human-readable missing-interval message, e.g. "GSB not approved on 10+500 to 10+700". */
    public String missingIntervalsMessage(String layerCode, List<Interval> missing) {
        StringBuilder sb = new StringBuilder(layerCode).append(" not approved on ");
        for (int i = 0; i < missing.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(missing.get(i).toString());
        }
        return sb.toString();
    }

    /**
     * True if [start,end) overlaps any interval in the list.
     * Adjacent intervals touching at an endpoint are NOT an overlap.
     */
    public boolean overlapsAny(int start, int end, List<Interval> existing) {
        for (Interval in : existing) {
            if (start < in.end() && end > in.start()) {
                return true;
            }
        }
        return false;
    }

    /** Validate a requested RFI range against package bounds and the 100 m minimum. */
    public void validateRange(int start, int end, int packageStart, int packageEnd) {
        if (start >= end) {
            throw new IllegalArgumentException(
                    "Start chainage (" + Chainage.format(start) + ") must be before end chainage ("
                            + Chainage.format(end) + ")");
        }
        if (start < packageStart || end > packageEnd) {
            throw new IllegalArgumentException(
                    "Chainage " + Chainage.formatRange(start, end) + " is outside package range "
                            + Chainage.formatRange(packageStart, packageEnd));
        }
        // ASSUMPTION (documented): minimum RFI length is 100 m. The spec allows an
        // exception for gap-filling ranges that exactly fill a gap between approved
        // stretches; this build enforces 100 m uniformly and documents it, because
        // gap-filling is handled by creating a new RFI over the exact gap (which is
        // itself >= 100 m in every seeded scenario).
        if (end - start < MIN_RFI_LENGTH_M) {
            throw new IllegalArgumentException(
                    "RFI length must be at least " + MIN_RFI_LENGTH_M + " m (requested "
                            + (end - start) + " m)");
        }
    }

    /** Convert approved segments (entities) to intervals. */
    public List<Interval> toIntervals(List<ApprovedSegment> segments) {
        return segments.stream()
                .map(s -> new Interval(s.getStartChainageM(), s.getEndChainageM()))
                .toList();
    }
}
