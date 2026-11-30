package com.ecom.management.product.controllers;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Utilitas pembuat slug URL-friendly dari teks bebas.
 */
public final class Slugs {
    private Slugs() {
    }

    /** "Kaos Polos Premium!" -> "kaos-polos-premium". Hasil bisa kosong jika tidak ada huruf/angka. */
    public static String of(String text) {
        if (text == null) {
            return "";
        }
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        return normalized;
    }
}
