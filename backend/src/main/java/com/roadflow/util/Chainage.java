package com.roadflow.util;

/**
 * Chainage helpers. Internally everything is integer metres; the display
 * format is "km+m", e.g. 12300 m = "12+300".
 */
public final class Chainage {

    private Chainage() {
    }

    /** Parse "12+300" (or a plain metre number like "12300") into metres. */
    public static int parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Chainage must not be empty");
        }
        String v = value.trim();
        if (v.contains("+")) {
            String[] parts = v.split("\\+");
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid chainage format (expected km+m): " + value);
            }
            try {
                int km = Integer.parseInt(parts[0].trim());
                int m = Integer.parseInt(parts[1].trim());
                if (km < 0 || m < 0 || m >= 1000) {
                    throw new IllegalArgumentException("Invalid chainage (km >= 0, 0 <= m < 1000): " + value);
                }
                return km * 1000 + m;
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid chainage format (expected km+m): " + value, e);
            }
        }
        try {
            int metres = Integer.parseInt(v);
            if (metres < 0) {
                throw new IllegalArgumentException("Chainage must be >= 0: " + value);
            }
            return metres;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid chainage format (expected km+m): " + value, e);
        }
    }

    /** Format metres as "km+m", e.g. 12300 -> "12+300". */
    public static String format(int metres) {
        return (metres / 1000) + "+" + String.format("%03d", metres % 1000);
    }

    /** Format an interval, e.g. "10+500 to 10+700". */
    public static String formatRange(int startM, int endM) {
        return format(startM) + " to " + format(endM);
    }
}
