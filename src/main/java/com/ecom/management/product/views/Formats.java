package com.ecom.management.product.views;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Pemformat teks untuk tampilan terminal. */
final class Formats {
    private Formats() {
    }

    /** 1500000 -> "Rp 1.500.000" (tanpa bergantung pada data locale JDK). */
    static String rupiah(long amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator('.');
        return "Rp " + new DecimalFormat("#,##0", symbols).format(amount);
    }

    static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, Math.max(0, max - 1)) + "…";
    }

    /** Tanggal ISO-8601 (Instant) -> "2026-11-30 17:17"; teks lain dikembalikan apa adanya. */
    static String timestamp(String iso) {
        if (iso == null || iso.length() < 16) {
            return iso == null ? "" : iso;
        }
        return iso.substring(0, 10) + " " + iso.substring(11, 16);
    }
}
