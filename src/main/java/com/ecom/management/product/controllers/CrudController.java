package com.ecom.management.product.controllers;

import java.util.List;

import dev.tamboui.widgets.form.FormState;
import dev.tamboui.widgets.table.TableState;
import org.hibernate.JDBCException;

/**
 * Basis controller CRUD untuk satu entitas. Menyimpan state layar (daftar, form, konfirmasi hapus)
 * sehingga view cukup membaca state dan memanggil aksi, tanpa tahu apa pun tentang SQL.
 *
 * @param <T> tipe entitas (kelas repository yang juga berperan sebagai model)
 */
public abstract class CrudController<T> {

    public enum Mode {
        LIST, FORM, CONFIRM_DELETE
    }

    private final TableState tableState = new TableState();
    private List<T> items = List.of();
    private Mode mode = Mode.LIST;
    private T editing;
    private FormState form;
    private String formError;
    private String status;
    private boolean statusError;
    private Runnable formClosed;

    // ---------------------------------------------------------------- hook subclass

    /** Nama entitas untuk pesan ke pengguna, mis. "produk". */
    public abstract String entityName();

    protected abstract List<T> fetchAll() throws Exception;

    protected abstract int idOf(T item);

    /** Membuat state form; {@code existing == null} berarti mode tambah. */
    protected abstract FormState buildForm(T existing) throws Exception;

    /** Memvalidasi lalu menyimpan form. Lempar {@link FormException} untuk input tidak valid. */
    protected abstract void persist(T existing, FormState form) throws Exception;

    protected abstract void remove(T item) throws Exception;

    /** Deskripsi singkat untuk dialog konfirmasi hapus. */
    public abstract String describe(T item);

    // ---------------------------------------------------------------- state untuk view

    public Mode mode() {
        return mode;
    }

    public List<T> items() {
        return items;
    }

    public TableState tableState() {
        return tableState;
    }

    public FormState form() {
        return form;
    }

    public T editing() {
        return editing;
    }

    public boolean isEditing() {
        return editing != null;
    }

    public String formError() {
        return formError;
    }

    public String status() {
        return status;
    }

    public boolean statusIsError() {
        return statusError;
    }

    public T selected() {
        Integer index = tableState.selected();
        if (index == null || index < 0 || index >= items.size()) {
            return null;
        }
        return items.get(index);
    }

    // ---------------------------------------------------------------- navigasi daftar

    public void reload() {
        reloadKeeping(selected() == null ? null : idOf(selected()));
    }

    private void reloadKeeping(Integer id) {
        try {
            items = fetchAll();
        } catch (Exception e) {
            items = List.of();
            fail("Gagal memuat data: " + friendly(e));
        }
        if (items.isEmpty()) {
            tableState.clearSelection();
            return;
        }
        int index = 0;
        if (id != null) {
            for (int i = 0; i < items.size(); i++) {
                if (idOf(items.get(i)) == id) {
                    index = i;
                    break;
                }
            }
        }
        tableState.select(index);
    }

    public void selectNext() {
        if (!items.isEmpty()) {
            tableState.selectNext(items.size());
        }
    }

    public void selectPrevious() {
        if (!items.isEmpty()) {
            tableState.selectPrevious();
        }
    }

    public void selectFirst() {
        if (!items.isEmpty()) {
            tableState.selectFirst();
        }
    }

    public void selectLast() {
        if (!items.isEmpty()) {
            tableState.selectLast(items.size());
        }
    }

    public void selectBy(int delta) {
        if (items.isEmpty()) {
            return;
        }
        Integer current = tableState.selected();
        int next = Math.max(0, Math.min(items.size() - 1, (current == null ? 0 : current) + delta));
        tableState.select(next);
    }

    // ---------------------------------------------------------------- aksi CRUD

    public void startCreate() {
        openForm(null);
    }

    public void startEdit() {
        T item = selected();
        if (item == null) {
            warn("Pilih " + entityName() + " yang ingin diubah terlebih dahulu.");
            return;
        }
        openForm(item);
    }

    private void openForm(T existing) {
        try {
            form = buildForm(existing);
            editing = existing;
            formError = null;
            mode = Mode.FORM;
            status = null;
        } catch (FormException e) {
            warn(e.getMessage());
        } catch (Exception e) {
            fail("Gagal membuka form: " + friendly(e));
        }
    }

    /** Dipanggil saat pengguna menyimpan form. Form tetap terbuka bila ada kesalahan. */
    public void submit() {
        if (mode != Mode.FORM) {
            return;
        }
        boolean creating = editing == null;
        try {
            persist(editing, form);
        } catch (FormException e) {
            formError = e.getMessage();
            return;
        } catch (Exception e) {
            formError = friendly(e);
            return;
        }
        Integer keepId = creating ? null : idOf(editing);
        closeForm();
        reloadKeeping(keepId);
        if (creating) {
            selectLast();
        }
        ok(capitalize(entityName()) + (creating ? " berhasil ditambahkan." : " berhasil diperbarui."));
    }

    public void cancel() {
        if (mode == Mode.FORM) {
            closeForm();
        } else if (mode == Mode.CONFIRM_DELETE) {
            mode = Mode.LIST;
        }
    }

    public void startDelete() {
        if (selected() == null) {
            warn("Pilih " + entityName() + " yang ingin dihapus terlebih dahulu.");
            return;
        }
        mode = Mode.CONFIRM_DELETE;
    }

    public void confirmDelete() {
        if (mode != Mode.CONFIRM_DELETE) {
            return;
        }
        mode = Mode.LIST;
        T item = selected();
        if (item == null) {
            return;
        }
        int index = tableState.selected();
        try {
            remove(item);
        } catch (Exception e) {
            fail("Tidak dapat menghapus: " + friendly(e));
            return;
        }
        reloadKeeping(null);
        if (!items.isEmpty()) {
            tableState.select(Math.min(index, items.size() - 1));
        }
        ok(capitalize(entityName()) + " berhasil dihapus.");
    }

    private void closeForm() {
        mode = Mode.LIST;
        form = null;
        editing = null;
        formError = null;
        if (formClosed != null) {
            formClosed.run();
        }
    }

    /** Dipanggil setiap form ditutup (setelah simpan berhasil maupun dibatalkan). */
    public void onFormClosed(Runnable callback) {
        this.formClosed = callback;
    }

    // ---------------------------------------------------------------- status bar

    protected void ok(String message) {
        status = message;
        statusError = false;
    }

    protected void warn(String message) {
        status = message;
        statusError = true;
    }

    protected void fail(String message) {
        status = message;
        statusError = true;
    }

    public void clearStatus() {
        status = null;
    }

    // ---------------------------------------------------------------- util

    /** Menerjemahkan error persistensi menjadi pesan yang bisa dipahami pengguna. */
    protected String friendly(Exception e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        if (e instanceof JDBCException) {
            int at = message.indexOf("UNIQUE constraint failed: ");
            if (at >= 0) {
                String column = message.substring(at + "UNIQUE constraint failed: ".length());
                int paren = column.indexOf(')');
                if (paren >= 0) {
                    column = column.substring(0, paren);
                }
                String field = column.contains(".") ? column.substring(column.lastIndexOf('.') + 1) : column;
                return "Nilai '" + field + "' sudah dipakai data lain.";
            }
            if (message.contains("FOREIGN KEY constraint failed")) {
                return "Data masih terhubung dengan data lain (mis. kategori/brand masih dipakai produk).";
            }
        }
        if (message.startsWith("Cannot delete a category")) {
            return "Kategori masih dipakai produk.";
        }
        if (message.startsWith("Cannot delete a brand")) {
            return "Brand masih dipakai produk.";
        }
        if (message.startsWith("Cannot delete a product")) {
            return "Produk sudah tercatat pada riwayat transaksi.";
        }
        if (message.startsWith("Category does not exist:")) {
            return "Kategori yang dipilih tidak ditemukan.";
        }
        if (message.startsWith("Brand does not exist:")) {
            return "Brand yang dipilih tidak ditemukan.";
        }
        return message;
    }

    protected static String capitalize(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    protected static String required(FormState form, String field, String label) throws FormException {
        String value = form.textValue(field).trim();
        if (value.isEmpty()) {
            throw new FormException(label + " wajib diisi.");
        }
        return value;
    }
}
