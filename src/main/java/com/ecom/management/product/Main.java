package com.ecom.management.product;

import com.ecom.management.product.controllers.AppController;
import com.ecom.management.product.database.Database;
import com.ecom.management.product.views.AppView;

import dev.tamboui.toolkit.Toolkit;
import dev.tamboui.toolkit.app.ToolkitApp;
import dev.tamboui.toolkit.element.Element;

/**
 * Titik masuk aplikasi TUI manajemen produk e-commerce.
 */
public class Main extends ToolkitApp {

    private AppView view;
    private String startupError;
    private boolean supplierComparisonRequested;

    @Override
    protected void onStart() {
        try {
            view = new AppView(AppController.create(), this::quit, this::requestSupplierComparison);
        } catch (Exception e) {
            startupError = e.getMessage() != null ? e.getMessage() : e.toString();
            if (e instanceof NullPointerException) {
                startupError = "Variabel DATABASE belum diatur. Buat file .env berisi "
                        + "DATABASE=database/database.sqlite (lihat .env.example).";
            }
        }
    }

    private void requestSupplierComparison() {
        supplierComparisonRequested = true;
        quit();
    }

    private static void runTui() throws Exception {
        boolean openSupplierComparison;
        do {
            Main app = new Main();
            app.run();
            openSupplierComparison = app.supplierComparisonRequested;
            if (openSupplierComparison) {
                SupplierComparison.run();
            }
        } while (openSupplierComparison);
    }

    @Override
    protected Element render() {
        if (view != null) {
            return view.render();
        }
        return Toolkit.panel("Gagal memulai",
                Toolkit.text(startupError == null ? "Aplikasi belum siap." : startupError).red().bold(),
                Toolkit.spacer(),
                Toolkit.text("Tekan 'q' untuk keluar").dim()).rounded();
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--supplier-compare".equals(args[0])) {
            SupplierComparison.run();
            return;
        }
        try {
            runTui();
        } finally {
            Database.shutdown();
        }
    }
}
