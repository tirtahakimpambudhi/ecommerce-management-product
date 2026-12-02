package com.ecom.management.product.views;

import static dev.tamboui.toolkit.Toolkit.column;
import static dev.tamboui.toolkit.Toolkit.panel;
import static dev.tamboui.toolkit.Toolkit.row;
import static dev.tamboui.toolkit.Toolkit.spacer;
import static dev.tamboui.toolkit.Toolkit.stack;
import static dev.tamboui.toolkit.Toolkit.text;

import com.ecom.management.product.controllers.AppController;
import com.ecom.management.product.controllers.AppController.Action;
import com.ecom.management.product.controllers.AppController.CashierAction;
import com.ecom.management.product.controllers.AppController.Page;
import com.ecom.management.product.controllers.AppController.Screen;
import com.ecom.management.product.controllers.CashierController.CashierPage;
import com.ecom.management.product.controllers.CrudController;

import dev.tamboui.style.Color;
import dev.tamboui.toolkit.element.Element;
import dev.tamboui.toolkit.elements.DialogElement;
import dev.tamboui.toolkit.elements.Row;
import dev.tamboui.toolkit.elements.TextElement;
import dev.tamboui.toolkit.event.EventResult;
import dev.tamboui.tui.event.KeyEvent;

/**
 * Tampilan root. Alur: menu utama (pilih fitur) -> menu aksi (lihat/tambah/ubah/hapus/analisis) ->
 * halaman aksi. Form tambah/ubah dan konfirmasi hapus tampil sebagai dialog modal TamboUI.
 */
public class AppView {

    private final AppController app;
    private final Runnable quit;
    private final Runnable supplierComparison;
    private final ProductView productView;
    private final CategoryView categoryView;
    private final BrandView brandView;
    private final AnalysisView analysisView;
    private final CashierView cashierView;
    private final SalesAnalysisView salesAnalysisView;

    /**
     * @param quit aksi keluar dari aplikasi; dipakai agar Ctrl+C tetap berfungsi saat dialog modal terbuka
     */
    public AppView(AppController app, Runnable quit, Runnable supplierComparison) {
        this.app = app;
        this.quit = quit;
        this.supplierComparison = supplierComparison;
        this.productView = new ProductView(app.products());
        this.categoryView = new CategoryView(app.categories());
        this.brandView = new BrandView(app.brands());
        this.analysisView = new AnalysisView(app.analysis());
        this.cashierView = new CashierView(app.cashier());
        this.salesAnalysisView = new SalesAnalysisView(app.salesAnalysis());
    }

    private ResourceView<?> current() {
        switch (app.screen()) {
            case CATEGORIES:
                return categoryView;
            case BRANDS:
                return brandView;
            default:
                return productView;
        }
    }

    // ---------------------------------------------------------------- render

    /** Dipanggil setiap frame oleh {@code ToolkitApp.render()}. */
    public Element render() {
        Page pageId = app.page();
        DialogElement dialog = null;
        Element body;
        String help;

        switch (pageId) {
            case HOME:
                body = homeMenu();
                help = "↑↓ pilih  Enter buka  q keluar";
                break;
            case MENU:
            case CREATE:
                body = actionMenu();
                help = "↑↓ pilih  Enter jalankan  Esc/← kembali  q keluar";
                break;
            case ANALYSIS:
                body = analysisView.render(app.screen());
                help = analysisView.help();
                break;
            case CASHIER_MENU:
                body = cashierMenu();
                help = "↑↓ pilih  Enter jalankan  Esc kembali";
                break;
            case CASHIER_CART:
                body = cashierView.render();
                help = cashierView.help();
                dialog = cashierView.overlay();
                break;
            case CASHIER_ANALYSIS:
                body = salesAnalysisView.renderAnalysis();
                help = salesAnalysisView.analysisHelp();
                break;
            case CASHIER_ORDERS:
                body = salesAnalysisView.renderOrders();
                help = salesAnalysisView.ordersHelp();
                break;
            default: // READ, UPDATE, DELETE
                body = current().list(pageId);
                help = current().help(pageId);
                dialog = current().overlay();
                break;
        }
        if (pageId == Page.CREATE) {
            dialog = current().overlay();
        }

        Element page = column(header().length(1), body, statusBar(help).length(1)).fill();

        if (dialog == null) {
            // Hanya saat tidak ada dialog, root jadi fokus dan menerima pintasan keyboard.
            return stack(page).fill().focusable().id("root").onKeyEvent(this::handleKey);
        }
        // Saat dialog terbuka, root tidak fokus agar field form yang menerima input.
        dialog.onKeyEvent(this::handleDialogKey);
        return stack(page, dialog).fill();
    }

    /** Dialog modal menelan semua tombol, jadi Ctrl+C harus ditangani di sini agar tidak terjebak. */
    private EventResult handleDialogKey(KeyEvent event) {
        if (event.isPress() && event.isCtrlC()) {
            quit.run();
            return EventResult.HANDLED;
        }
        return EventResult.UNHANDLED;
    }

    private Row header() {
        String trail = " Manajemen Produk ";
        TextElement title = text(trail).bold().cyan();
        if (app.page() == Page.HOME) {
            return row(title);
        }
        String crumb = " > " + app.screen().label() + (crumbAction() == null ? "" : " > " + crumbAction()) + " ";
        return row(title, text(crumb).bold().black().bg(Color.CYAN)).spacing(1);
    }

    private String crumbAction() {
        switch (app.page()) {
            case READ:
                return Action.READ.label();
            case CREATE:
                return Action.CREATE.label();
            case UPDATE:
                return Action.UPDATE.label();
            case DELETE:
                return Action.DELETE.label();
            case ANALYSIS:
                return Action.ANALYSIS.label();
            case CASHIER_MENU:
                return "Menu Kasir";
            case CASHIER_CART:
                return "Penjualan";
            case CASHIER_ORDERS:
                return "Riwayat Transaksi";
            case CASHIER_ANALYSIS:
                return "Analisis Penjualan";
            default:
                return null;
        }
    }

    private Element homeMenu() {
        Element[] items = new Element[app.homeSize()];
        for (int i = 0; i < items.length; i++) {
            String label = i < Screen.values().length ? Screen.values()[i].label()
                    : i == app.homeSize() - 2 ? "Perbandingan penawaran supplier" : "Keluar";
            items[i] = menuItem(label, i == app.homeIndex());
        }
        return panel("Menu Utama - pilih fitur", withHint("Pilih data yang ingin dikelola:", items))
                .rounded().borderColor(Color.CYAN).fill();
    }

    private Element actionMenu() {
        Element[] items = new Element[app.menuSize()];
        for (int i = 0; i < items.length; i++) {
            String label = i < Action.values().length
                    ? Action.values()[i].label() + "  [" + Action.values()[i].tag() + "]"
                    : "Kembali";
            items[i] = menuItem(label, i == app.menuIndex());
        }
        return panel("Menu " + app.screen().label() + " - pilih aksi",
                withHint("Apa yang ingin dilakukan pada " + app.screen().label().toLowerCase() + "?", items))
                .rounded().borderColor(Color.CYAN).fill();
    }

    private Element cashierMenu() {
        Element[] items = new Element[app.cashierMenuSize()];
        for (int i = 0; i < items.length; i++) {
            items[i] = menuItem(CashierAction.values()[i].label(), i == app.cashierMenuIndex());
        }
        return panel("Menu Kasir", withHint("Pilih aksi kasir:", items))
                .rounded().borderColor(Color.CYAN).fill();
    }

    private static Element[] withHint(String hint, Element[] items) {
        Element[] all = new Element[items.length + 2];
        all[0] = text(hint).dim();
        all[1] = spacer(1);
        System.arraycopy(items, 0, all, 2, items.length);
        return all;
    }

    private static Element menuItem(String label, boolean selected) {
        return selected
                ? text(" ▶ " + label + " ").bold().black().bg(Color.CYAN)
                : text("   " + label + " ");
    }

    private TextElement statusBar(String help) {
        String status = app.status();
        if (status != null) {
            TextElement message = text(" " + status);
            return app.statusIsError() ? message.red().bold() : message.green();
        }
        return text(" " + help).dim();
    }

    // ---------------------------------------------------------------- input

    private EventResult handleKey(KeyEvent event) {
        if (event.isRelease()) {
            return EventResult.UNHANDLED;
        }
        switch (app.page()) {
            case HOME:
                return handleHomeKey(event);
            case MENU:
                return handleMenuKey(event);
            case CASHIER_MENU:
                return handleCashierMenuKey(event);
            case CASHIER_CART:
                if (event.isCancel()
                        && (app.cashier().page() == CashierPage.CART
                                || app.cashier().page() == CashierPage.RECEIPT)) {
                    app.back();
                    return EventResult.HANDLED;
                }
                return cashierView.handleKey(event);
            case CASHIER_ANALYSIS:
                if (event.isCancel() || event.isLeft()) {
                    app.back();
                    return EventResult.HANDLED;
                }
                return salesAnalysisView.handleAnalysisKey(event);
            case CASHIER_ORDERS:
                if ((event.isCancel() || event.isLeft()) && !app.salesAnalysis().isShowingDetail()) {
                    app.back();
                    return EventResult.HANDLED;
                }
                return salesAnalysisView.handleOrdersKey(event);
            case ANALYSIS:
                return handleAnalysisKey(event);
            case READ:
            case UPDATE:
            case DELETE:
                return handleListKey(event);
            default:
                return EventResult.UNHANDLED;
        }
    }

    private EventResult handleHomeKey(KeyEvent event) {
        if (event.isUp()) {
            app.moveHome(-1);
            return EventResult.HANDLED;
        }
        if (event.isDown()) {
            app.moveHome(1);
            return EventResult.HANDLED;
        }
        if (event.isConfirm() || event.isRight()) {
            if (app.isSupplierComparisonSelected()) {
                supplierComparison.run();
            } else if (!app.openSelectedScreen()) {
                quit.run();
            }
            return EventResult.HANDLED;
        }
        return EventResult.UNHANDLED;
    }

    private EventResult handleCashierMenuKey(KeyEvent event) {
        if (event.isUp()) {
            app.moveCashierMenu(-1);
            return EventResult.HANDLED;
        }
        if (event.isDown()) {
            app.moveCashierMenu(1);
            return EventResult.HANDLED;
        }
        if (event.isConfirm() || event.isRight()) {
            app.runSelectedCashierAction();
            return EventResult.HANDLED;
        }
        if (event.isCancel() || event.isLeft()) {
            app.back();
            return EventResult.HANDLED;
        }
        return EventResult.UNHANDLED;
    }

    private EventResult handleMenuKey(KeyEvent event) {
        if (event.isUp()) {
            app.clearStatus();
            app.moveMenu(-1);
            return EventResult.HANDLED;
        }
        if (event.isDown()) {
            app.clearStatus();
            app.moveMenu(1);
            return EventResult.HANDLED;
        }
        if (event.isConfirm()) {
            app.runSelectedAction();
            return EventResult.HANDLED;
        }
        if (event.isCancel() || event.isLeft()) {
            app.back();
            return EventResult.HANDLED;
        }
        return EventResult.UNHANDLED;
    }

    private EventResult handleAnalysisKey(KeyEvent event) {
        if (event.isCancel() || event.isLeft()) {
            app.back();
            return EventResult.HANDLED;
        }
        if (event.isChar('r')) {
            analysisView.refresh(app.screen());
            return EventResult.HANDLED;
        }
        return EventResult.UNHANDLED;
    }

    private EventResult handleListKey(KeyEvent event) {
        CrudController<?> controller = app.active();
        if (controller.mode() != CrudController.Mode.LIST) {
            return EventResult.UNHANDLED;
        }
        if (event.isCancel() || event.isLeft()) {
            app.back();
            return EventResult.HANDLED;
        }
        // Pesan status hanya bertahan sampai tombol berikutnya ditekan.
        controller.clearStatus();
        return current().handleListKey(event, app.page());
    }
}
