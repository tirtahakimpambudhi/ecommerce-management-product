package com.ecom.management.product.views;

import static dev.tamboui.toolkit.Toolkit.column;
import static dev.tamboui.toolkit.Toolkit.dialog;
import static dev.tamboui.toolkit.Toolkit.fill;
import static dev.tamboui.toolkit.Toolkit.length;
import static dev.tamboui.toolkit.Toolkit.panel;
import static dev.tamboui.toolkit.Toolkit.row;
import static dev.tamboui.toolkit.Toolkit.spacer;
import static dev.tamboui.toolkit.Toolkit.table;
import static dev.tamboui.toolkit.Toolkit.text;

import java.util.ArrayList;
import java.util.List;

import com.ecom.management.product.controllers.CashierController;
import com.ecom.management.product.controllers.CashierController.CartItem;
import com.ecom.management.product.controllers.CashierController.CashierPage;
import com.ecom.management.product.repositories.OrderItems;
import com.ecom.management.product.repositories.Orders;
import com.ecom.management.product.repositories.Orders.PaymentMethod;
import com.ecom.management.product.repositories.Products;

import dev.tamboui.style.Color;
import dev.tamboui.style.Style;
import dev.tamboui.toolkit.element.Element;
import dev.tamboui.toolkit.elements.DialogElement;
import dev.tamboui.toolkit.event.EventResult;
import dev.tamboui.tui.event.KeyEvent;
import dev.tamboui.widgets.table.Row;
import dev.tamboui.widgets.table.TableState;

/**
 * Layar kasir: keranjang belanja, pilih metode bayar, dan struk.
 */
public class CashierView {

    private static final PaymentMethod[] METHODS = PaymentMethod.values();

    private final CashierController cashier;
    private final TableState cartTableState = new TableState();

    public CashierView(CashierController cashier) {
        this.cashier = cashier;
    }

    // ---------------------------------------------------------------- render utama

    public Element render() {
        switch (cashier.page()) {
            case PAYMENT: return renderPaymentPage();
            case RECEIPT: return renderReceiptPage();
            default:      return renderCartPage();
        }
    }

    public String help() {
        switch (cashier.page()) {
            case PAYMENT: return "↑↓ metode  Enter konfirmasi  Esc kembali ke keranjang";
            case RECEIPT: return "n transaksi baru  Esc kembali ke menu kasir";
            default:      return "a tambah  d hapus  Enter bayar  Esc kembali ke menu kasir";
        }
    }

    /** Dialog overlay (form tambah item), atau null jika tidak ada. */
    public DialogElement overlay() {
        if (cashier.isAddingItem()) {
            return addItemDialog();
        }
        return null;
    }

    // ---------------------------------------------------------------- keranjang

    private Element renderCartPage() {
        List<CartItem> cart = cashier.cart();
        cartTableState.select(cashier.cartIndex());

        String title = "Keranjang Belanja (" + cart.size() + " item)";

        if (cart.isEmpty()) {
            return panel(title,
                    spacer(),
                    text("Keranjang kosong. Tekan 'a' untuk menambah produk.").dim(),
                    spacer(),
                    text("Total: Rp 0").bold().cyan())
                    .rounded().borderColor(Color.CYAN).fill();
        }

        var t = table()
                .header(new String[]{"SKU", "Nama Produk", "Harga Satuan", "Qty", "Subtotal"})
                .widths(new dev.tamboui.layout.Constraint[]{
                        length(12), fill(3), length(15), length(5), length(15)})
                .columnSpacing(2)
                .state(cartTableState)
                .highlightSymbol("▶ ")
                .highlightStyle(Style.EMPTY.bg(Color.CYAN).fg(Color.BLACK));

        for (CartItem item : cart) {
            t.row(Row.from(new String[]{
                    item.productSku,
                    item.productName,
                    Formats.rupiah(item.unitPrice),
                    Integer.toString(item.qty),
                    Formats.rupiah(item.subtotal())
            }));
        }

        Element totalBar = row(
                spacer(),
                text("TOTAL: " + Formats.rupiah(cashier.cartTotal())).bold().cyan()
        ).length(1);

        return panel(title, t, spacer(1), totalBar).rounded().borderColor(Color.CYAN).fill();
    }

    // ---------------------------------------------------------------- dialog tambah item

    private DialogElement addItemDialog() {
        String phase = cashier.isAddingQty()
                ? "Masukkan jumlah (qty):"
                : "Cari produk berdasarkan nama atau SKU:";

        String input = cashier.isAddingQty()
                ? "  Qty: [" + cashier.addQtyInput() + "█]"
                : "  Cari: [" + cashier.addSkuInput() + "█]";
        Element phaseText  = text(phase).dim();
        Element inputText  = text(input).bold().cyan()
                .focusable()
                .id("cashier-add-input")
                .onKeyEvent(this::handleAddItemKey);
        List<Element> content = new ArrayList<>();
        content.add(phaseText);
        content.add(spacer(1));
        content.add(inputText);

        if (cashier.isAddingQty()) {
            Products selected = cashier.selectedProduct();
            if (selected != null) {
                content.add(text("Produk: " + selected.sku + " — "
                        + Formats.truncate(selected.name, 40)).dim());
                content.add(text(Formats.rupiah(selected.price) + " · Stok " + selected.stock).dim());
            }
        } else {
            List<Products> results = cashier.addSearchResults();
            if (results.isEmpty()) {
                content.add(text(cashier.addSkuInput().isBlank()
                        ? "Ketik nama atau SKU untuk melihat produk."
                        : "Tidak ada produk yang cocok.").dim());
            } else {
                int visibleCount = Math.min(results.size(), 5);
                int start = Math.max(0, Math.min(cashier.addResultIndex() - visibleCount / 2,
                        results.size() - visibleCount));
                for (int i = start; i < start + visibleCount; i++) {
                    Products product = results.get(i);
                    boolean selected = i == cashier.addResultIndex();
                    String label = (selected ? "▶ " : "  ") + product.sku + " — "
                            + Formats.truncate(product.name, 36);
                    content.add(selected ? text(label).bold().cyan() : text(label));
                    content.add(text("   " + Formats.rupiah(product.price) + " · Stok " + product.stock).dim());
                }
                if (results.size() > visibleCount) {
                    content.add(text((cashier.addResultIndex() + 1) + "/" + results.size()
                            + " hasil").dim());
                }
            }
        }

        Element errorLine  = cashier.addError().isEmpty()
                ? spacer(0)
                : text("✗ " + cashier.addError()).red().bold();

        content.add(errorLine);
        content.add(spacer(1));
        content.add(text(cashier.isAddingQty()
                ? "Enter tambah  Esc batal  Backspace hapus"
                : "↑↓ pilih hasil  Enter pilih  Esc batal  Backspace hapus").dim());

        return dialog("Tambah Produk ke Keranjang", content.toArray(new Element[0]))
                .rounded()
                .borderColor(Color.GREEN)
                .width(68)
                .padding(1)
                .onCancel(cashier::cancelAddItem);
    }

    // ---------------------------------------------------------------- pilih metode bayar

    private Element renderPaymentPage() {
        long total = cashier.cartTotal();

        // Panel pilihan metode
        Element[] methodItems = new Element[METHODS.length];
        for (int i = 0; i < METHODS.length; i++) {
            PaymentMethod m = METHODS[i];
            boolean sel = i == cashier.paymentIndex();
            String label = m.label();
            methodItems[i] = sel
                    ? text(" ▶ " + label + " ").bold().black().bg(Color.CYAN)
                    : text("   " + label + " ");
        }

        var methodPanel = panel("Metode Pembayaran",
                text("Pilih cara pembayaran:").dim(),
                spacer(1),
                column(methodItems))
                .rounded().borderColor(Color.CYAN).fill();

        // Panel total + nominal (Cash)
        Element totalLine = row(
                text("Total Belanja:").dim(),
                spacer(),
                text(Formats.rupiah(total)).bold().cyan()
        ).length(1);

        Element nominalPanel;
        if (cashier.paymentMethod() == PaymentMethod.CASH) {
            String paidText = "  [" + cashier.paidInput() + "█]";
            Element nominalLabel = text("Jumlah diterima (Rp):").dim();
            Element nominalInput = text(paidText).bold().yellow();
            long changePreview = 0;
            boolean canPreview = false;
            try {
                if (!cashier.paidInput().isEmpty()) {
                    long p = Long.parseLong(cashier.paidInput());
                    changePreview = p - total;
                    canPreview    = p >= total;
                }
            } catch (NumberFormatException ignored) {}
            var changeLine = canPreview
                    ? row(text("Kembalian:").dim(), spacer(), text(Formats.rupiah(changePreview)).bold().green()).length(1)
                    : text("Kembalian: —").dim().length(1);
            nominalPanel = panel("Detail Pembayaran",
                    totalLine, spacer(1), nominalLabel, nominalInput, spacer(1), changeLine)
                    .rounded().borderColor(Color.YELLOW).fill();
        } else {
            // QRIS: langsung lunas
            nominalPanel = panel("Detail Pembayaran",
                    totalLine, spacer(1),
                    text("Pembayaran QRIS — scan QR lalu konfirmasi.").dim(),
                    spacer(1),
                    text("Kembalian: Rp 0").dim())
                    .rounded().borderColor(Color.GREEN).fill();
        }

        Element errorBar = cashier.paymentError().isEmpty()
                ? spacer(0)
                : text("✗ " + cashier.paymentError()).red().bold();

        var hint = text("↑↓ ganti metode  Enter konfirmasi  Esc kembali").dim().length(1);

        return panel("Pembayaran",
                row(methodPanel, nominalPanel).fill(),
                errorBar,
                hint)
                .rounded().borderColor(Color.CYAN).fill();
    }

    // ---------------------------------------------------------------- struk

    private Element renderReceiptPage() {
        Orders order = cashier.lastOrder();
        List<OrderItems> items = cashier.lastItems();

        if (order == null) {
            return panel("Struk", text("Tidak ada data struk.").red()).rounded().fill();
        }

        Element header = panel("✅ Transaksi Berhasil!",
                row(text("Invoice:").dim(),   spacer(), text(order.invoiceNo).bold().cyan()),
                row(text("Tanggal:").dim(),   spacer(), text(Formats.timestamp(order.createdAt)).bold()),
                row(text("Pembayaran:").dim(), spacer(), text(order.paymentMethod.label()).bold()))
                .rounded().borderColor(Color.GREEN).length(7);

        // Tabel item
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

        Element itemPanel = panel("Item Pembelian", t).rounded().borderColor(Color.CYAN).fill();

        Element totalPanel = panel("Ringkasan",
                row(text("Total:").dim(),    spacer(), text(Formats.rupiah(order.totalAmount)).bold().cyan()),
                row(text("Dibayar:").dim(),  spacer(), text(Formats.rupiah(order.paidAmount)).bold()),
                row(text("Kembalian:").dim(), spacer(),
                        text(Formats.rupiah(order.changeAmount)).bold()
                                .fg(order.changeAmount > 0 ? Color.GREEN : Color.CYAN)))
                .rounded().borderColor(Color.GREEN).length(7);

        var hint = text(" n transaksi baru  Esc kembali ke menu kasir").dim().length(1);

        return column(header, itemPanel, totalPanel, hint).fill();
    }

    // ---------------------------------------------------------------- event handler

    public EventResult handleKey(KeyEvent event) {
        if (event.isRelease()) return EventResult.UNHANDLED;

        switch (cashier.page()) {
            case CART:    return handleCartKey(event);
            case PAYMENT: return handlePaymentKey(event);
            case RECEIPT: return handleReceiptKey(event);
            default:      return EventResult.UNHANDLED;
        }
    }

    private EventResult handleCartKey(KeyEvent event) {
        if (cashier.isAddingItem()) {
            return handleAddItemKey(event);
        }
        if (event.isUp())    { cashier.cartMoveUp();    return EventResult.HANDLED; }
        if (event.isDown())  { cashier.cartMoveDown();  return EventResult.HANDLED; }
        if (event.isChar('a')) { cashier.startAddItem(); return EventResult.HANDLED; }
        if (event.isChar('d')) { cashier.removeSelected(); return EventResult.HANDLED; }
        if (event.isConfirm() || event.isRight()) {
            cashier.goToPayment();
            return EventResult.HANDLED;
        }
        return EventResult.UNHANDLED;
    }

    private EventResult handleAddItemKey(KeyEvent event) {
        if (event.isCancel()) { cashier.cancelAddItem(); return EventResult.HANDLED; }
        if (!cashier.isAddingQty() && event.isUp()) {
            cashier.addResultMoveUp();
            return EventResult.HANDLED;
        }
        if (!cashier.isAddingQty() && event.isDown()) {
            cashier.addResultMoveDown();
            return EventResult.HANDLED;
        }
        if (event.isConfirm()) { cashier.addInputConfirm(); return EventResult.HANDLED; }
        if (event.isDeleteBackward()) { cashier.addInputBackspace(); return EventResult.HANDLED; }
        char c = event.character();
        if (c != 0 && !Character.isISOControl(c)) {
            cashier.addInputChar(c);
            return EventResult.HANDLED;
        }
        return EventResult.UNHANDLED;
    }

    private EventResult handlePaymentKey(KeyEvent event) {
        if (event.isCancel() || event.isLeft()) { cashier.backToCart(); return EventResult.HANDLED; }
        if (event.isUp())    { cashier.paymentMoveUp();   return EventResult.HANDLED; }
        if (event.isDown())  { cashier.paymentMoveDown(); return EventResult.HANDLED; }
        if (event.isConfirm()) {
            cashier.confirmPayment();
            return EventResult.HANDLED;
        }
        // Input nominal (hanya di mode Cash)
        if (cashier.paymentMethod() == PaymentMethod.CASH) {
            if (event.isDeleteBackward()) { cashier.paidInputBackspace(); return EventResult.HANDLED; }
            char c = event.character();
            if (Character.isDigit(c)) { cashier.paidInputChar(c); return EventResult.HANDLED; }
        }
        return EventResult.UNHANDLED;
    }

    private EventResult handleReceiptKey(KeyEvent event) {
        if (event.isChar('n')) { cashier.newTransaction(); return EventResult.HANDLED; }
        return EventResult.UNHANDLED;
    }
}
