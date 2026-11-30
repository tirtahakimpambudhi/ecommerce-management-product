package com.ecom.management.product.views;

import static dev.tamboui.toolkit.Toolkit.dialog;
import static dev.tamboui.toolkit.Toolkit.panel;
import static dev.tamboui.toolkit.Toolkit.spacer;
import static dev.tamboui.toolkit.Toolkit.table;
import static dev.tamboui.toolkit.Toolkit.text;

import java.util.ArrayList;
import java.util.List;

import com.ecom.management.product.controllers.AppController.Page;
import com.ecom.management.product.controllers.CrudController;

import dev.tamboui.layout.Constraint;
import dev.tamboui.style.Color;
import dev.tamboui.style.Style;
import dev.tamboui.toolkit.element.Element;
import dev.tamboui.toolkit.elements.DialogElement;
import dev.tamboui.toolkit.elements.TableElement;
import dev.tamboui.toolkit.event.EventResult;
import dev.tamboui.tui.event.KeyEvent;
import dev.tamboui.widgets.form.FormState;
import dev.tamboui.widgets.table.Row;

/**
 * View generik untuk satu entitas: tabel daftar, dialog form tambah/ubah, dan dialog konfirmasi hapus.
 * Subclass cukup mendeskripsikan kolom tabel dan field form.
 */
abstract class ResourceView<T> {

    protected static final int LABEL_WIDTH = 12;

    protected final CrudController<T> controller;

    protected ResourceView(CrudController<T> controller) {
        this.controller = controller;
    }

    // ---------------------------------------------------------------- hook subclass

    /** Judul panel daftar, mis. "Daftar Produk". */
    protected abstract String title();

    protected abstract String[] header();

    protected abstract Constraint[] widths();

    protected abstract String[] cells(T item);

    /** Field form; setiap field wajib punya id unik dan {@code onSubmit} ke {@code submit}. */
    protected abstract List<Element> formFields(FormState form);

    /** Lebar dialog form dalam kolom terminal. */
    protected int formWidth() {
        return 60;
    }

    /** Petunjuk tombol di bagian bawah dialog form. */
    protected String formHint() {
        return "Tab pindah • Enter simpan • Esc batal";
    }

    /** Gaya baris (mis. meredupkan produk nonaktif). */
    protected Style rowStyle(T item) {
        return Style.EMPTY;
    }

    /** Pintasan tambahan khusus layar ini, ditampilkan di bar bantuan. */
    protected String extraHelp() {
        return "";
    }

    protected EventResult handleExtraKey(KeyEvent event) {
        return EventResult.UNHANDLED;
    }

    // ---------------------------------------------------------------- tampilan

    public String help(Page page) {
        switch (page) {
            case UPDATE:
                return "↑↓ pilih  Enter/e ubah" + extraHelp() + "  r muat ulang  Esc kembali ke menu";
            case DELETE:
                return "↑↓ pilih  Enter/d hapus  r muat ulang  Esc kembali ke menu";
            default:
                return "↑↓ pilih  PgUp/PgDn lompat  r muat ulang  Esc kembali ke menu";
        }
    }

    /** Panel berisi tabel (atau pesan kosong). */
    public Element list(Page page) {
        List<T> items = controller.items();
        String panelTitle = title() + " (" + items.size() + ") - " + pageLabel(page);

        if (items.isEmpty()) {
            return panel(panelTitle,
                    spacer(),
                    text("Belum ada " + controller.entityName() + ". Pilih menu 'Tambah baru' untuk menambah.").dim(),
                    spacer())
                    .rounded().borderColor(Color.CYAN).fill();
        }

        TableElement table = table()
                .header(header())
                .widths(widths())
                .columnSpacing(2)
                .state(controller.tableState())
                .highlightSymbol("▶ ")
                .highlightStyle(Style.EMPTY.bg(Color.CYAN).fg(Color.BLACK));
        for (T item : items) {
            table.row(Row.from(cells(item)).style(rowStyle(item)));
        }
        return panel(panelTitle, table).rounded().borderColor(Color.CYAN).fill();
    }

    private static String pageLabel(Page page) {
        switch (page) {
            case UPDATE:
                return "pilih data untuk diubah";
            case DELETE:
                return "pilih data untuk dihapus";
            default:
                return "mode lihat";
        }
    }

    /** Dialog modal sesuai mode controller, atau {@code null} bila sedang menampilkan daftar. */
    public DialogElement overlay() {
        switch (controller.mode()) {
            case FORM:
                return formDialog();
            case CONFIRM_DELETE:
                return confirmDialog();
            default:
                return null;
        }
    }

    private DialogElement formDialog() {
        List<Element> children = new ArrayList<>(formFields(controller.form()));
        children.add(spacer(1));
        if (controller.formError() != null) {
            children.add(text("✗ " + Formats.truncate(controller.formError(), formWidth() - 6)).red().bold());
        }
        children.add(text(formHint()).dim());

        String title = (controller.isEditing() ? "Ubah " : "Tambah ") + controller.entityName();
        return dialog(title, children.toArray(new Element[0]))
                .rounded()
                .borderColor(controller.isEditing() ? Color.YELLOW : Color.GREEN)
                .width(formWidth())
                .padding(1)
                .onConfirm(controller::submit)
                .onCancel(controller::cancel);
    }

    private DialogElement confirmDialog() {
        T item = controller.selected();
        String what = item == null ? controller.entityName() : controller.describe(item);

        // Elemen fokus kecil yang menangkap y/n, karena dialog modal tidak meneruskan tombol lain.
        Element keys = text("[y] Ya, hapus    [n / Esc] Batal").bold()
                .focusable()
                .id("confirm-delete")
                .onKeyEvent(this::handleConfirmKey);

        return dialog("Hapus " + controller.entityName(),
                text("Hapus " + controller.entityName() + " berikut?"),
                text(Formats.truncate(what, 52)).bold().yellow(),
                spacer(1),
                keys)
                .rounded()
                .borderColor(Color.RED)
                .width(58)
                .onCancel(controller::cancel);
    }

    private EventResult handleConfirmKey(KeyEvent event) {
        if (event.isChar('y') || event.isChar('Y')) {
            controller.confirmDelete();
            return EventResult.HANDLED;
        }
        if (event.isChar('n') || event.isChar('N') || event.isCancel()) {
            controller.cancel();
            return EventResult.HANDLED;
        }
        return EventResult.UNHANDLED;
    }

    // ---------------------------------------------------------------- input mode daftar

    public EventResult handleListKey(KeyEvent event, Page page) {
        if (event.isUp()) {
            controller.selectPrevious();
            return EventResult.HANDLED;
        }
        if (event.isDown()) {
            controller.selectNext();
            return EventResult.HANDLED;
        }
        if (event.isPageUp()) {
            controller.selectBy(-10);
            return EventResult.HANDLED;
        }
        if (event.isPageDown()) {
            controller.selectBy(10);
            return EventResult.HANDLED;
        }
        if (event.isHome()) {
            controller.selectFirst();
            return EventResult.HANDLED;
        }
        if (event.isEnd()) {
            controller.selectLast();
            return EventResult.HANDLED;
        }
        if (event.isChar('r')) {
            controller.reload();
            return EventResult.HANDLED;
        }
        if (page == Page.UPDATE) {
            if (event.isChar('e') || event.isConfirm()) {
                controller.startEdit();
                return EventResult.HANDLED;
            }
            return handleExtraKey(event);
        }
        if (page == Page.DELETE && (event.isChar('d') || event.isConfirm())) {
            controller.startDelete();
            return EventResult.HANDLED;
        }
        return EventResult.UNHANDLED;
    }

}
