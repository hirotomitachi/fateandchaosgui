package pl.fatechaos.gui.logic;

import java.util.Locale;

/** Pieniądze są przechowywane w groszach (long) - bez błędów zaokrągleń. */
public final class Money {
    private Money() {}

    public static long fromDouble(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0L;
        return Math.max(0L, Math.round(value * 100.0));
    }

    public static String format(long cents, String symbol) {
        long abs = Math.abs(cents);
        return (cents < 0 ? "-" : "") + (abs / 100) + "." + String.format(Locale.ROOT, "%02d", abs % 100) + " " + symbol;
    }
}
