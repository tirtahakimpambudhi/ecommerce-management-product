package com.ecom.management.product.views;

import static dev.tamboui.toolkit.Toolkit.column;
import static dev.tamboui.toolkit.Toolkit.fill;
import static dev.tamboui.toolkit.Toolkit.length;
import static dev.tamboui.toolkit.Toolkit.panel;
import static dev.tamboui.toolkit.Toolkit.row;
import static dev.tamboui.toolkit.Toolkit.spacer;
import static dev.tamboui.toolkit.Toolkit.table;
import static dev.tamboui.toolkit.Toolkit.text;

import java.util.List;

import com.ecom.management.product.controllers.AnalysisController;
import com.ecom.management.product.controllers.AppController.Screen;
import com.ecom.management.product.repositories.Analytics;
import com.ecom.management.product.repositories.Analytics.BrandSummary;
import com.ecom.management.product.repositories.Analytics.CategorySummary;
import com.ecom.management.product.repositories.Analytics.GroupRow;
import com.ecom.management.product.repositories.Analytics.ProductRow;
import com.ecom.management.product.repositories.Analytics.ProductSummary;

import dev.tamboui.layout.Constraint;
import dev.tamboui.style.Color;
import dev.tamboui.style.Style;
import dev.tamboui.toolkit.element.Element;
import dev.tamboui.widgets.table.Row;
import dev.tamboui.widgets.table.TableState;

/**
 * Layar analisis read-only untuk satu fitur: kartu ringkasan, tabel agregat, dan bar proporsi.
 */
public class AnalysisView {

    private static final int MAX_ROWS = 8;
    private static final int BAR_WIDTH = 18;

    private final AnalysisController analysis;

    AnalysisView(AnalysisController analysis) {
        this.analysis = analysis;
    }

    public String help() {
        return "r hitung ulang  Esc kembali ke menu";
    }

    public Element render(Screen screen) {
        if (analysis.error() != null) {
            return panel("Analisis " + screen.label(),
                    text(analysis.error()).red().bold(),
                    spacer(),
                    text("Tekan 'r' untuk mencoba lagi.").dim()).rounded().borderColor(Color.RED).fill();
        }
        switch (screen) {
            case CATEGORIES:
                return categories();
            case BRANDS:
                return brands();
            default:
                return products();
        }
    }

    public void refresh(Screen screen) {
        analysis.load(screen);
    }

    // ---------------------------------------------------------------- produk

    private Element products() {
        ProductSummary s = analysis.productSummary();
        if (s == null || s.total == 0) {
            return empty("Analisis Produk", "Belum ada produk untuk dianalisis.");
        }
        Element summary = panel("Ringkasan Produk",
                row(stat("Total produk", Integer.toString(s.total), Color.CYAN),
                        stat("Aktif", s.active + " (" + percent(s.active, s.total) + ")", Color.GREEN),
                        stat("Nonaktif", Integer.toString(s.inactive), Color.DARK_GRAY)),
                row(stat("Stok habis", Integer.toString(s.outOfStock), s.outOfStock > 0 ? Color.RED : Color.GREEN),
                        stat("Stok menipis (<=" + Analytics.LOW_STOCK + ")", Integer.toString(s.lowStock),
                                s.lowStock > 0 ? Color.YELLOW : Color.GREEN),
                        stat("Total unit", Long.toString(s.totalUnits), Color.CYAN)),
                row(stat("Nilai inventori", Formats.rupiah(s.inventoryValue), Color.GREEN),
                        stat("Harga rata-rata", Formats.rupiah(s.avgPrice), Color.CYAN),
                        stat("Harga min / maks", Formats.rupiah(s.minPrice) + " / " + Formats.rupiah(s.maxPrice),
                                Color.CYAN)))
                .rounded().borderColor(Color.CYAN).length(8);

        Element top = panel("Top 5 Nilai Inventori",
                productTable(analysis.topProducts(), false)).rounded().borderColor(Color.CYAN).fill();
        Element low = panel("Perlu Restock (aktif, stok <= " + Analytics.LOW_STOCK + ")",
                analysis.lowStock().isEmpty()
                        ? text("Semua produk aktif stoknya aman.").green()
                        : productTable(analysis.lowStock(), true))
                .rounded().borderColor(Color.YELLOW).fill();

        Element byCategory = groupPanel("Per Kategori", "Kategori", analysis.productsByCategory(), false);
        Element byBrand = groupPanel("Per Brand", "Brand", analysis.productsByBrand(), false);

        return column(summary, row(top, low).fill(), row(byCategory, byBrand).fill()).fill();
    }

    private Element productTable(List<ProductRow> rows, boolean showStock) {
        var t = table()
                .header(showStock ? new String[] { "SKU", "Nama", "Stok", "Harga" }
                        : new String[] { "SKU", "Nama", "Nilai" })
                .widths(showStock ? new Constraint[] { length(10), fill(), length(5), length(14) }
                        : new Constraint[] { length(10), fill(), length(15) })
                .columnSpacing(1)
                .state(new TableState());
        for (ProductRow r : rows) {
            String[] cells = showStock
                    ? new String[] { r.sku, r.name, Integer.toString(r.stock), Formats.rupiah(r.price) }
                    : new String[] { r.sku, r.name, Formats.rupiah(r.inventoryValue) };
            Style style = showStock && r.stock == 0 ? Style.EMPTY.fg(Color.RED) : Style.EMPTY;
            t.row(Row.from(cells).style(style));
        }
        return t;
    }

    // ---------------------------------------------------------------- kategori

    private Element categories() {
        CategorySummary s = analysis.categorySummary();
        if (s == null || s.total == 0) {
            return empty("Analisis Kategori", "Belum ada kategori untuk dianalisis.");
        }
        Element summary = panel("Ringkasan Kategori",
                row(stat("Total kategori", Integer.toString(s.total), Color.CYAN),
                        stat("Berisi produk", Integer.toString(s.withProducts), Color.GREEN),
                        stat("Kosong", Integer.toString(s.empty), s.empty > 0 ? Color.YELLOW : Color.GREEN),
                        stat("Rata-rata produk", String.format("%.1f", s.avgProductsPerCategory), Color.CYAN)))
                .rounded().borderColor(Color.CYAN).length(4);
        return column(summary, groupPanel("Rincian per Kategori", "Kategori", analysis.categoryRows(), true))
                .fill();
    }

    // ---------------------------------------------------------------- brand

    private Element brands() {
        BrandSummary s = analysis.brandSummary();
        if (s == null || s.total == 0) {
            return empty("Analisis Brand", "Belum ada brand untuk dianalisis.");
        }
        Element summary = panel("Ringkasan Brand",
                row(stat("Total brand", Integer.toString(s.total), Color.CYAN),
                        stat("Berisi produk", Integer.toString(s.withProducts), Color.GREEN),
                        stat("Kosong", Integer.toString(s.empty), s.empty > 0 ? Color.YELLOW : Color.GREEN),
                        stat("Produk tanpa brand", Integer.toString(s.productsWithoutBrand),
                                s.productsWithoutBrand > 0 ? Color.YELLOW : Color.GREEN),
                        stat("Rata-rata produk", String.format("%.1f", s.avgProductsPerBrand), Color.CYAN)))
                .rounded().borderColor(Color.CYAN).length(4);
        return column(summary, groupPanel("Rincian per Brand", "Brand", analysis.brandRows(), true)).fill();
    }

    // ---------------------------------------------------------------- bersama

    /** Tabel agregat per kategori/brand dengan bar proporsi nilai inventori. */
    private Element groupPanel(String title, String label, List<GroupRow> rows, boolean detailed) {
        if (rows.isEmpty()) {
            return panel(title, text("Tidak ada data.").dim()).rounded().borderColor(Color.CYAN).fill();
        }
        long max = rows.stream().mapToLong(r -> r.inventoryValue).max().orElse(0);

        var t = table()
                .header(detailed
                        ? new String[] { label, "Produk", "Aktif", "Stok", "Harga rata-rata", "Nilai inventori", "" }
                        : new String[] { label, "Produk", "Nilai inventori", "" })
                .widths(detailed
                        ? new Constraint[] { fill(2), length(6), length(5), length(6), length(15), length(15),
                                length(BAR_WIDTH) }
                        : new Constraint[] { fill(), length(6), length(15), length(BAR_WIDTH) })
                .columnSpacing(1)
                .state(new TableState());

        int shown = Math.min(rows.size(), MAX_ROWS);
        for (int i = 0; i < shown; i++) {
            GroupRow r = rows.get(i);
            String bar = bar(r.inventoryValue, max);
            String[] cells = detailed
                    ? new String[] { Formats.truncate(r.name, 24), Integer.toString(r.products),
                            Integer.toString(r.activeProducts), Long.toString(r.units), Formats.rupiah(r.avgPrice),
                            Formats.rupiah(r.inventoryValue), bar }
                    : new String[] { Formats.truncate(r.name, 20), Integer.toString(r.products),
                            Formats.rupiah(r.inventoryValue), bar };
            Style style = r.products == 0 ? Style.EMPTY.fg(Color.DARK_GRAY) : Style.EMPTY;
            t.row(Row.from(cells).style(style));
        }

        String panelTitle = rows.size() > shown ? title + " (" + shown + " dari " + rows.size() + ")" : title;
        return panel(panelTitle, t).rounded().borderColor(Color.CYAN).fill();
    }

    private static String bar(long value, long max) {
        if (max <= 0 || value <= 0) {
            return "";
        }
        int filled = (int) Math.max(1, Math.round((double) value / max * BAR_WIDTH));
        return "█".repeat(Math.min(filled, BAR_WIDTH));
    }

    private static Element stat(String label, String value, Color color) {
        return column(text(label).dim(), text(value).bold().fg(color)).fill();
    }

    private static String percent(long part, long whole) {
        return whole == 0 ? "0%" : Math.round(part * 100.0 / whole) + "%";
    }

    private static Element empty(String title, String message) {
        return panel(title, spacer(), text(message).dim(), spacer()).rounded().borderColor(Color.CYAN).fill();
    }
}
