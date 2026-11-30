package com.ecom.management.product.controllers;

import java.sql.Statement;

import com.ecom.management.product.database.Database;

/**
 * Controller tingkat aplikasi: menyiapkan database, memegang controller tiap fitur, dan mengatur
 * alur menu: pilih fitur -> pilih aksi (lihat/tambah/ubah/hapus/analisis).
 */
public class AppController {

    /** Fitur (resource) yang bisa dikelola. */
    public enum Screen {
        PRODUCTS("Produk"), CATEGORIES("Kategori"), BRANDS("Brand");

        private final String label;

        Screen(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** Aksi pada satu fitur, ditampilkan sebagai menu kedua. */
    public enum Action {
        READ("Lihat daftar", "Read"),
        CREATE("Tambah baru", "Create"),
        UPDATE("Ubah data", "Update"),
        DELETE("Hapus data", "Delete"),
        ANALYSIS("Analisis", "Analisis");

        private final String label;
        private final String tag;

        Action(String label, String tag) {
            this.label = label;
            this.tag = tag;
        }

        public String label() {
            return label;
        }

        public String tag() {
            return tag;
        }
    }

    /** Halaman yang sedang tampil. */
    public enum Page {
        HOME, MENU, READ, CREATE, UPDATE, DELETE, ANALYSIS
    }

    private final CategoryController categories;
    private final BrandController brands;
    private final ProductController products;
    private final AnalysisController analysis;

    private Page page = Page.HOME;
    private Screen screen = Screen.PRODUCTS;
    private int homeIndex = 0;
    private int menuIndex = 0;

    private AppController(CategoryController categories, BrandController brands, ProductController products,
            AnalysisController analysis) {
        this.categories = categories;
        this.brands = brands;
        this.products = products;
        this.analysis = analysis;

        // Setelah form Tambah ditutup (simpan/batal), kembali ke menu aksi.
        for (CrudController<?> controller : new CrudController<?>[] { categories, brands, products }) {
            controller.onFormClosed(() -> {
                if (page == Page.CREATE) {
                    page = Page.MENU;
                }
            });
        }
    }

    /** Membuka koneksi, mengaktifkan foreign key SQLite, membuat tabel bila perlu. */
    public static AppController create() throws Exception {
        Database db = Database.get();
        try (Statement stmt = db.connection.createStatement()) {
            // SQLite mematikan foreign key secara default; tanpa ini ON DELETE RESTRICT tidak berlaku.
            stmt.execute("PRAGMA foreign_keys = ON;");
        }
        // Urutan penting: products punya FK ke categories dan brands.
        CategoryController categories = new CategoryController();
        BrandController brands = new BrandController();
        ProductController products = new ProductController();
        AnalysisController analysis = new AnalysisController();
        return new AppController(categories, brands, products, analysis);
    }

    // ---------------------------------------------------------------- state

    public Page page() {
        return page;
    }

    public Screen screen() {
        return screen;
    }

    public int homeIndex() {
        return homeIndex;
    }

    public int menuIndex() {
        return menuIndex;
    }

    /** Jumlah item menu utama: semua fitur ditambah "Keluar". */
    public int homeSize() {
        return Screen.values().length + 1;
    }

    public boolean isQuitSelected() {
        return homeIndex == Screen.values().length;
    }

    /** Jumlah item menu aksi: semua aksi ditambah "Kembali". */
    public int menuSize() {
        return Action.values().length + 1;
    }

    public boolean isBackSelected() {
        return menuIndex == Action.values().length;
    }

    public CrudController<?> active() {
        switch (screen) {
            case CATEGORIES:
                return categories;
            case BRANDS:
                return brands;
            default:
                return products;
        }
    }

    public CategoryController categories() {
        return categories;
    }

    public BrandController brands() {
        return brands;
    }

    public ProductController products() {
        return products;
    }

    public AnalysisController analysis() {
        return analysis;
    }

    /** Pesan status (hasil tambah/ubah/hapus, atau peringatan) dari controller fitur aktif. */
    public String status() {
        return active().status();
    }

    public boolean statusIsError() {
        return active().statusIsError();
    }

    public void clearStatus() {
        active().clearStatus();
    }

    // ---------------------------------------------------------------- navigasi

    public void moveHome(int delta) {
        homeIndex = wrap(homeIndex + delta, homeSize());
    }

    public void moveMenu(int delta) {
        menuIndex = wrap(menuIndex + delta, menuSize());
    }

    /** Dari menu utama: membuka menu aksi untuk fitur terpilih. Mengembalikan false bila "Keluar". */
    public boolean openSelectedScreen() {
        if (isQuitSelected()) {
            return false;
        }
        screen = Screen.values()[homeIndex];
        menuIndex = 0;
        clearStatus();
        page = Page.MENU;
        return true;
    }

    /** Dari menu aksi: menjalankan aksi terpilih, atau kembali ke menu utama. */
    public void runSelectedAction() {
        if (isBackSelected()) {
            back();
            return;
        }
        run(Action.values()[menuIndex]);
    }

    private void run(Action action) {
        clearStatus();
        CrudController<?> controller = active();
        switch (action) {
            case READ:
                controller.reload();
                page = Page.READ;
                break;
            case UPDATE:
                controller.reload();
                page = Page.UPDATE;
                break;
            case DELETE:
                controller.reload();
                page = Page.DELETE;
                break;
            case CREATE:
                page = Page.CREATE;
                controller.startCreate();
                if (controller.mode() != CrudController.Mode.FORM) {
                    // Form gagal dibuka (mis. belum ada kategori); pesan ada di status controller.
                    page = Page.MENU;
                }
                break;
            case ANALYSIS:
                analysis.load(screen);
                page = Page.ANALYSIS;
                break;
            default:
                break;
        }
    }

    /** Mundur satu level. Dari halaman daftar/analisis -> menu aksi; dari menu aksi -> menu utama. */
    public void back() {
        switch (page) {
            case MENU:
                clearStatus();
                page = Page.HOME;
                break;
            case READ:
            case UPDATE:
            case DELETE:
            case ANALYSIS:
                if (active().mode() == CrudController.Mode.LIST) {
                    page = Page.MENU;
                }
                break;
            default:
                break;
        }
    }

    private static int wrap(int value, int size) {
        return ((value % size) + size) % size;
    }
}
