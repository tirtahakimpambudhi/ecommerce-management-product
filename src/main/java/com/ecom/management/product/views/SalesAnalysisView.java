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

import com.ecom.management.product.controllers.SalesAnalysisController;
import com.ecom.management.product.repositories.OrderItems;
import com.ecom.management.product.repositories.Orders;
import com.ecom.management.product.repositories.SalesAnalytics.PaymentMethodRow;
import com.ecom.management.product.repositories.SalesAnalytics.SalesSummary;
import com.ecom.management.product.repositories.SalesAnalytics.TopProductRow;

import dev.tamboui.style.Color;
import dev.tamboui.style.Style;
import dev.tamboui.toolkit.element.Element;
import dev.tamboui.toolkit.event.EventResult;
import dev.tamboui.tui.event.KeyEvent;
import dev.tamboui.widgets.table.Row;
import dev.tamboui.widgets.table.TableState;

/**
 * View untuk dua sub-layar kasir:
 * <ul>
 *   <li>Analisis Penjualan — statistik, produk terlaris, breakdown metode bayar</li>
 *   <li>Riwayat Transaksi — daftar order + detail item</li>
 * </ul>
 */
public class SalesAnalysisView {

    private static final int BAR_WIDTH = 16;

    private final SalesAnalysisController ctrl;

    public SalesAnalysisView(SalesAnalysisController ctrl) {
        this.ctrl = ctrl;
    }

    // ---------------------------------------------------------------- analisis

    public Element renderAnalysis() {
        if (ctrl.error() != null) {
            return panel("Analisis Penjualan",
                    text(ctrl.error()).red().bold(), spacer(),
                    text("Tekan 'r' untuk mencoba lagi.").dim())
                    .rounded().borderColor(Color.RED).fill();
        }

        SalesSummary s = ctrl.summary();
        if (s == null || s.totalOrders == 0) {
            return panel("Analisis Penjualan",
                    spacer(),
                    text("Belum ada transaksi untuk dianalisis.").dim(),
                    spacer())
                    .rounded().borderColor(Color.CYAN).fill();
        }

        Element summaryPanel = panel("Ringkasan Penjualan",
                row(stat("Total Transaksi",  Integer.toString(s.totalOrders),   Color.CYAN),
                    stat("Hari Ini",          Integer.toString(s.todayOrders),   Color.GREEN),
                    stat("Total Item Terjual", Integer.toString(s.totalItemsSold), Color.CYAN)),
                row(stat("Revenue Total",    Formats.rupiah(s.totalRevenue),    Color.GREEN),
                    stat("Revenue Hari Ini", Formats.rupiah(s.todayRevenue),    Color.YELLOW),
                    stat("Rata-rata / Transaksi", Formats.rupiah(s.avgOrderValue), Color.CYAN)))
                .rounded().borderColor(Color.CYAN).length(8);

        Element topPanel = renderTopProducts();
        Element methodPanel = renderByMethod();

        return column(summaryPanel, row(topPanel, methodPanel).fill()).fill();
    }

    public String analysisHelp() {
        return "r hitung ulang  Esc kembali ke menu kasir";
    }

    private Element renderTopProducts() {
        List<TopProductRow> rows = ctrl.topProducts();
        if (rows.isEmpty()) {
            return panel("Top 5 Produk Terlaris",
                    text("Belum ada data.").dim()).rounded().borderColor(Color.CYAN).fill();
        }
        var t = table()
                .header(new String[]{"SKU", "Nama", "Terjual", "Revenue"})
                .widths(new dev.tamboui.layout.Constraint[]{length(12), fill(), length(8), length(14)})
                .columnSpacing(1)
                .state(new TableState());
        for (TopProductRow r : rows) {
            t.row(Row.from(new String[]{
                    r.productSku,
                    Formats.truncate(r.productName, 20),
                    Integer.toString(r.qtySold),
                    Formats.rupiah(r.revenue)
            }));
        }
        return panel("Top 5 Produk Terlaris", t).rounded().borderColor(Color.CYAN).fill();
    }

    private Element renderByMethod() {
        List<PaymentMethodRow> rows = ctrl.byMethod();
        if (rows.isEmpty()) {
            return panel("Metode Pembayaran",
                    text("Belum ada data.").dim()).rounded().borderColor(Color.CYAN).fill();
        }

        long maxRev = rows.stream().mapToLong(r -> r.revenue).max().orElse(0);

        var t = table()
                .header(new String[]{"Metode", "Transaksi", "Revenue", ""})
                .widths(new dev.tamboui.layout.Constraint[]{length(8), length(10), length(14), length(BAR_WIDTH)})
                .columnSpacing(1)
                .state(new TableState());
        for (PaymentMethodRow r : rows) {
            String bar = bar(r.revenue, maxRev);
            t.row(Row.from(new String[]{r.methodLabel, Integer.toString(r.orderCount), Formats.rupiah(r.revenue), bar}));
        }
        return panel("Breakdown Metode Bayar", t).rounded().borderColor(Color.CYAN).fill();
    }

    // ---------------------------------------------------------------- riwayat transaksi

    public Element renderOrders() {
        if (ctrl.error() != null) {
            return panel("Riwayat Transaksi",
                    text(ctrl.error()).red().bold(), spacer(),
                    text("Tekan 'r' untuk muat ulang.").dim())
                    .rounded().borderColor(Color.RED).fill();
        }

        if (ctrl.isShowingDetail()) {
            return renderOrderDetail();
        }
        return renderOrderList();
    }

    public String ordersHelp() {
        if (ctrl.isShowingDetail()) {
            return "Esc/← kembali ke daftar";
        }
        return "↑↓ pilih  Enter/→ detail  r muat ulang  Esc kembali ke menu kasir";
    }

    private Element renderOrderList() {
        List<Orders> orders = ctrl.recentOrders();
        TableState ts = new TableState();
        ts.select(ctrl.orderListIndex());

        String title = "Riwayat Transaksi (" + orders.size() + ")";
        if (orders.isEmpty()) {
            return panel(title,
                    spacer(), text("Belum ada transaksi.").dim(), spacer())
                    .rounded().borderColor(Color.CYAN).fill();
        }

        var t = table()
                .header(new String[]{"Invoice", "Tanggal", "Metode", "Total", "Status"})
                .widths(new dev.tamboui.layout.Constraint[]{
                        length(18), length(17), length(7), length(15), length(10)})
                .columnSpacing(2)
                .state(ts)
                .highlightSymbol("▶ ")
                .highlightStyle(Style.EMPTY.bg(Color.CYAN).fg(Color.BLACK));

        for (Orders o : orders) {
            Style style = "VOIDED".equals(o.status.name())
                    ? Style.EMPTY.fg(Color.DARK_GRAY) : Style.EMPTY;
            t.row(Row.from(new String[]{
                    o.invoiceNo,
                    Formats.timestamp(o.createdAt),
                    o.paymentMethod.label(),
                    Formats.rupiah(o.totalAmount),
                    o.status.name()
            }).style(style));
        }

        return panel(title, t).rounded().borderColor(Color.CYAN).fill();
    }

    private Element renderOrderDetail() {
        Orders order = ctrl.selectedOrder();
        List<OrderItems> items = ctrl.detailItems();

        if (order == null) {
            return panel("Detail Transaksi",
                    text("Tidak ada data.").dim()).rounded().fill();
        }

        Element header = panel("Detail Transaksi — " + order.invoiceNo,
                row(text("Tanggal:").dim(),   spacer(), text(Formats.timestamp(order.createdAt)).bold()),
                row(text("Metode:").dim(),     spacer(), text(order.paymentMethod.label()).bold()),
                row(text("Status:").dim(),     spacer(), text(order.status.name()).bold()
                        .fg("VOIDED".equals(order.status.name()) ? Color.RED : Color.GREEN)),
                row(text("Total:").dim(),      spacer(), text(Formats.rupiah(order.totalAmount)).bold().cyan()),
                row(text("Dibayar:").dim(),    spacer(), text(Formats.rupiah(order.paidAmount)).bold()),
                row(text("Kembalian:").dim(),  spacer(), text(Formats.rupiah(order.changeAmount)).bold()))
                .rounded().borderColor(Color.CYAN).length(10);

        var t = table()
                .header(new String[]{"SKU", "Nama", "Harga", "Qty", "Subtotal"})
                .widths(new dev.tamboui.layout.Constraint[]{
                        length(12), fill(2), length(13), length(4), length(13)})
                .columnSpacing(1)
                .state(new TableState());
        for (OrderItems oi : items) {
            t.row(Row.from(new String[]{
                    oi.productSku, oi.productName,
                    Formats.rupiah(oi.unitPrice),
                    Integer.toString(oi.qty),
                    Formats.rupiah(oi.subtotal)
            }));
        }

        Element itemPanel = panel("Item (" + items.size() + ")", t)
                .rounded().borderColor(Color.CYAN).fill();

        return column(header, itemPanel).fill();
    }

    // ---------------------------------------------------------------- event

    public EventResult handleAnalysisKey(KeyEvent event) {
        if (event.isChar('r')) { ctrl.load(); return EventResult.HANDLED; }
        return EventResult.UNHANDLED;
    }

    public EventResult handleOrdersKey(KeyEvent event) {
        if (ctrl.isShowingDetail()) {
            if (event.isCancel() || event.isLeft()) {
                ctrl.closeDetail();
                return EventResult.HANDLED;
            }
            return EventResult.UNHANDLED;
        }
        if (event.isUp())    { ctrl.listMoveUp();   return EventResult.HANDLED; }
        if (event.isDown())  { ctrl.listMoveDown(); return EventResult.HANDLED; }
        if (event.isConfirm() || event.isRight()) {
            ctrl.openSelectedOrder();
            return EventResult.HANDLED;
        }
        if (event.isChar('r')) { ctrl.loadOrders(); return EventResult.HANDLED; }
        return EventResult.UNHANDLED;
    }

    // ---------------------------------------------------------------- helpers

    private static Element stat(String label, String value, Color color) {
        return column(text(label).dim(), text(value).bold().fg(color)).fill();
    }

    private static String bar(long value, long max) {
        if (max <= 0 || value <= 0) return "";
        int filled = (int) Math.max(1, Math.round((double) value / max * BAR_WIDTH));
        return "█".repeat(Math.min(filled, BAR_WIDTH));
    }
}
