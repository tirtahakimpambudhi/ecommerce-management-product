package com.ecom.management.product;

import com.ecom.management.product.controllers.AppController;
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

    @Override
    protected void onStart() {
        try {
            view = new AppView(AppController.create(), this::quit);
        } catch (Exception e) {
            startupError = e.getMessage() != null ? e.getMessage() : e.toString();
            if (e instanceof NullPointerException) {
                startupError = "Variabel DATABASE belum diatur. Buat file .env berisi "
                        + "DATABASE=database/database.sqlite (lihat .env.example).";
            }
        }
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
        new Main().run();
    }
}
