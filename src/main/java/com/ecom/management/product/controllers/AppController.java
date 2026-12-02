package com.ecom.management.product.controllers;

import com.ecom.management.product.database.Database;

/**
 * Controller tingkat aplikasi: menyiapkan database, memegang controller tiap fitur, dan mengatur
 * alur menu: pilih fitur -> pilih aksi (lihat/tambah/ubah/hapus/analisis).
 */
public class AppController {

    /** Fitur (resource) yang bisa dikelola. */
    public enum Screen {
        PRODUCTS("Produk"), CATEGORIES("Kategori"), BRANDS("Brand"), CASHIER("Kasir");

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
        HOME, MENU, READ, CREATE, UPDATE, DELETE, ANALYSIS,
        CASHIER_MENU, CASHIER_CART, CASHIER_ORDERS, CASHIER_ANALYSIS
    }

    public enum CashierAction {
        NEW_SALE("Penjualan baru"),
        ORDERS("Riwayat transaksi"),
        SALES_ANALYSIS("Analisis penjualan"),
        BACK("Kembali");

        private final String label;

        CashierAction(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private final CategoryController categories;
    private final BrandController brands;
    private final ProductController products;
    private final AnalysisController analysis;
    private final CashierController cashier;
    private final SalesAnalysisController salesAnalysis;

    private Page page = Page.HOME;
    private Screen screen = Screen.PRODUCTS;
    private int homeIndex = 0;
    private int menuIndex = 0;
    private int cashierMenuIndex = 0;

    private AppController(CategoryController categories, BrandController brands, ProductController products,
            AnalysisController analysis, CashierController cashier, SalesAnalysisController salesAnalysis) {
        this.categories = categories;
        this.brands = brands;
        this.products = products;
        this.analysis = analysis;
        this.cashier = cashier;
        this.salesAnalysis = salesAnalysis;

        // Setelah form Tambah ditutup (simpan/batal), kembali ke menu aksi.
        for (CrudController<?> controller : new CrudController<?>[] { categories, brands, products }) {
            controller.onFormClosed(() -> {
                if (page == Page.CREATE) {
                    page = Page.MENU;
                }
            });
        }
    }

    /** Inisialisasi session factory dan skema database. */
    public static AppController create() throws Exception {
        Database.getSessionFactory();
        CategoryController categories = new CategoryController();
        BrandController brands = new BrandController();
        ProductController products = new ProductController();
        AnalysisController analysis = new AnalysisController();
        CashierController cashier = new CashierController();
        SalesAnalysisController salesAnalysis = new SalesAnalysisController();
        return new AppController(categories, brands, products, analysis, cashier, salesAnalysis);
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
        return Screen.values().length + 2;
    }

    public boolean isQuitSelected() {
        return homeIndex == Screen.values().length + 1;
    }

    public boolean isSupplierComparisonSelected() {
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

    public CashierController cashier() {
        return cashier;
    }

    public SalesAnalysisController salesAnalysis() {
        return salesAnalysis;
    }

    /** Pesan status (hasil tambah/ubah/hapus, atau peringatan) dari controller fitur aktif. */
    public String status() {
        return screen == Screen.CASHIER ? cashier.status() : active().status();
    }

    public boolean statusIsError() {
        return screen == Screen.CASHIER ? cashier.statusIsError() : active().statusIsError();
    }

    public void clearStatus() {
        if (screen == Screen.CASHIER) {
            cashier.clearStatus();
        } else {
            active().clearStatus();
        }
    }

    // ---------------------------------------------------------------- navigasi

    public void moveHome(int delta) {
        homeIndex = wrap(homeIndex + delta, homeSize());
    }

    public void moveMenu(int delta) {
        menuIndex = wrap(menuIndex + delta, menuSize());
    }

    public int cashierMenuIndex() {
        return cashierMenuIndex;
    }

    public int cashierMenuSize() {
        return CashierAction.values().length;
    }

    public void moveCashierMenu(int delta) {
        cashierMenuIndex = wrap(cashierMenuIndex + delta, cashierMenuSize());
    }

    public void runSelectedCashierAction() {
        CashierAction action = CashierAction.values()[cashierMenuIndex];
        switch (action) {
            case NEW_SALE:
                cashier.newTransaction();
                page = Page.CASHIER_CART;
                break;
            case ORDERS:
                salesAnalysis.loadOrders();
                page = Page.CASHIER_ORDERS;
                break;
            case SALES_ANALYSIS:
                salesAnalysis.load();
                page = Page.CASHIER_ANALYSIS;
                break;
            case BACK:
                page = Page.HOME;
                break;
            default:
                break;
        }
    }

    /** Dari menu utama: membuka menu aksi untuk fitur terpilih. Mengembalikan false bila "Keluar". */
    public boolean openSelectedScreen() {
        if (isQuitSelected() || isSupplierComparisonSelected()) {
            return false;
        }
        screen = Screen.values()[homeIndex];
        menuIndex = 0;
        cashierMenuIndex = 0;
        clearStatus();
        page = screen == Screen.CASHIER ? Page.CASHIER_MENU : Page.MENU;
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
            case CASHIER_MENU:
                page = Page.HOME;
                break;
            case CASHIER_CART:
                page = Page.CASHIER_MENU;
                break;
            case CASHIER_ORDERS:
                if (salesAnalysis.isShowingDetail()) {
                    salesAnalysis.closeDetail();
                } else {
                    page = Page.CASHIER_MENU;
                }
                break;
            case CASHIER_ANALYSIS:
                page = Page.CASHIER_MENU;
                break;
            default:
                break;
        }
    }

    private static int wrap(int value, int size) {
        return ((value % size) + size) % size;
    }
}
