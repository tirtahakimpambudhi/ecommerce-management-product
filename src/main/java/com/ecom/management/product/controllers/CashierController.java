package com.ecom.management.product.controllers;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.ecom.management.product.repositories.OrderItems;
import com.ecom.management.product.repositories.Orders;
import com.ecom.management.product.repositories.Orders.PaymentMethod;
import com.ecom.management.product.repositories.Products;

/**
 * Controller layar kasir. Mengelola state keranjang belanja, pemilihan metode
 * bayar, validasi, dan pengiriman transaksi ke database.
 *
 * <p>Alur state internal:
 * <ol>
 *   <li>CART — kasir menambah/hapus item</li>
 *   <li>PAYMENT — kasir memilih metode bayar; jika Cash, isi nominal</li>
 *   <li>RECEIPT — struk sukses ditampilkan</li>
 * </ol>
 */
public class CashierController {

    /** Sub-layar dalam alur kasir. */
    public enum CashierPage {
        CART, PAYMENT, RECEIPT
    }

    /** Item yang sedang ada di keranjang. */
    public static class CartItem {
        public final int productId;
        public final String productSku;
        public final String productName;
        public final long unitPrice;
        public int qty;

        public CartItem(int productId, String productSku, String productName, long unitPrice, int qty) {
            this.productId   = productId;
            this.productSku  = productSku;
            this.productName = productName;
            this.unitPrice   = unitPrice;
            this.qty         = qty;
        }

        public long subtotal() {
            return unitPrice * qty;
        }
    }

    // ---------------------------------------------------------------- state

    private CashierPage page = CashierPage.CART;
    private final List<CartItem> cart = new ArrayList<>();
    private int cartIndex = 0;              // indeks item terpilih di keranjang

    // state form tambah item
    private boolean addingItem = false;
    private String addSkuInput = "";
    private String addQtyInput = "";
    private boolean addingQty  = false;     // false = isi SKU, true = isi qty
    private String addError    = "";
    private int addResultIndex = 0;
    private Products selectedProduct;

    // state pembayaran
    private PaymentMethod paymentMethod = PaymentMethod.CASH;
    private int paymentIndex = 0;           // indeks pilihan metode bayar
    private String paidInput = "";          // nominal yang diketik (Cash)
    private String paymentError = "";

    // state struk
    private Orders lastOrder;
    private List<OrderItems> lastItems;
    private long lastChange;

    // status bar
    private String status;
    private boolean statusError;

    // ---------------------------------------------------------------- produk repository

    private final Products productRepo;
    private List<Products> allProducts = List.of();

    public CashierController() throws Exception {
        this.productRepo = new Products();
    }

    // ---------------------------------------------------------------- getter state

    public CashierPage page()          { return page; }
    public List<CartItem> cart()       { return cart; }
    public int cartIndex()             { return cartIndex; }
    public boolean isAddingItem()      { return addingItem; }
    public String addSkuInput()        { return addSkuInput; }
    public String addQtyInput()        { return addQtyInput; }
    public boolean isAddingQty()       { return addingQty; }
    public String addError()           { return addError; }
    public int addResultIndex()        { return addResultIndex; }
    public Products selectedProduct()  { return selectedProduct; }
    public List<Products> addSearchResults() {
        String query = addSkuInput.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return List.of();
        }
        return allProducts.stream()
                .filter(product -> product.sku.toLowerCase(Locale.ROOT).contains(query)
                        || product.name.toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }
    public PaymentMethod paymentMethod() { return paymentMethod; }
    public int paymentIndex()          { return paymentIndex; }
    public String paidInput()          { return paidInput; }
    public String paymentError()       { return paymentError; }
    public Orders lastOrder()          { return lastOrder; }
    public List<OrderItems> lastItems() { return lastItems; }
    public long lastChange()           { return lastChange; }
    public String status()             { return status; }
    public boolean statusIsError()     { return statusError; }
    public void clearStatus()          { status = null; }

    // ---------------------------------------------------------------- navigasi keranjang

    public void cartMoveUp() {
        if (!cart.isEmpty()) {
            cartIndex = Math.max(0, cartIndex - 1);
        }
    }

    public void cartMoveDown() {
        if (!cart.isEmpty()) {
            cartIndex = Math.min(cart.size() - 1, cartIndex + 1);
        }
    }

    /** Hapus item yang sedang dipilih dari keranjang. */
    public void removeSelected() {
        if (cart.isEmpty()) return;
        cart.remove(cartIndex);
        cartIndex = Math.max(0, Math.min(cartIndex, cart.size() - 1));
        ok("Item dihapus dari keranjang.");
    }

    /** Total belanja seluruh keranjang. */
    public long cartTotal() {
        return cart.stream().mapToLong(CartItem::subtotal).sum();
    }

    // ---------------------------------------------------------------- tambah item

    /** Memulai form tambah item (input SKU). */
    public void startAddItem() {
        addingItem = true;
        addingQty  = false;
        addSkuInput = "";
        addQtyInput = "";
        addError    = "";
        addResultIndex = 0;
        selectedProduct = null;
        allProducts = List.of();
        try {
            allProducts = productRepo.readAll();
        } catch (Exception e) {
            addError = "Gagal memuat produk: " + e.getMessage();
        }
    }

    /** Menambahkan karakter ke input SKU atau qty. */
    public void addInputChar(char c) {
        if (!addingQty) {
            addSkuInput += c;
            addResultIndex = 0;
        } else {
            if (Character.isDigit(c) && addQtyInput.length() < 6) {
                addQtyInput += c;
            }
        }
        addError = "";
    }

    /** Menghapus karakter terakhir dari input aktif. */
    public void addInputBackspace() {
        if (!addingQty) {
            if (!addSkuInput.isEmpty()) {
                addSkuInput = addSkuInput.substring(0, addSkuInput.length() - 1);
                addResultIndex = 0;
            }
        } else {
            if (!addQtyInput.isEmpty()) {
                addQtyInput = addQtyInput.substring(0, addQtyInput.length() - 1);
            }
        }
        addError = "";
    }

    /**
     * Enter di form tambah item:
     * - Fase SKU: cari produk; jika ditemukan pindah ke fase qty
     * - Fase qty: validasi & masukkan ke keranjang
     */
    public void addInputConfirm() {
        if (!addingQty) {
            String query = addSkuInput.trim();
            if (query.isEmpty()) {
                addError = "Masukkan nama produk atau SKU untuk mencari.";
                return;
            }
            List<Products> matches = addSearchResults();
            if (matches.isEmpty()) {
                addError = "Tidak ada produk yang cocok dengan '" + query + "'.";
                return;
            }
            Products found = matches.get(Math.min(addResultIndex, matches.size() - 1));
            if (!found.isActive) {
                addError = "Produk '" + found.name + "' tidak aktif.";
                return;
            }
            if (found.stock <= 0) {
                addError = "Stok '" + found.name + "' habis (0).";
                return;
            }
            selectedProduct = found;
            addingQty  = true;
            addQtyInput = "";
            addError    = "";
        } else {
            Products found = selectedProduct;
            if (found == null) {
                addError = "Pilih produk terlebih dahulu.";
                addingItem = false;
                return;
            }
            int qty;
            try {
                qty = Integer.parseInt(addQtyInput.trim());
            } catch (NumberFormatException e) {
                addError = "Jumlah harus berupa angka.";
                return;
            }
            if (qty <= 0) {
                addError = "Jumlah harus lebih dari 0.";
                return;
            }
            // Hitung qty yang sudah ada di keranjang untuk produk yang sama
            int alreadyInCart = 0;
            for (CartItem ci : cart) {
                if (ci.productId == found.getId()) {
                    alreadyInCart = ci.qty;
                    break;
                }
            }
            if (alreadyInCart + qty > found.stock) {
                addError = "Stok tidak mencukupi. Tersedia: " + found.stock
                        + ", sudah di keranjang: " + alreadyInCart + ".";
                return;
            }
            // Tambahkan / gabungkan ke keranjang
            boolean merged = false;
            for (CartItem ci : cart) {
                if (ci.productId == found.getId()) {
                    ci.qty += qty;
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                cart.add(new CartItem(found.getId(), found.sku, found.name, found.price, qty));
                cartIndex = cart.size() - 1;
            }
            addingItem = false;
            selectedProduct = null;
            ok("'" + found.name + "' (x" + qty + ") ditambahkan ke keranjang.");
        }
    }

    public void addResultMoveUp() {
        addResultIndex = Math.max(0, addResultIndex - 1);
    }

    public void addResultMoveDown() {
        int resultCount = addSearchResults().size();
        if (resultCount > 0) {
            addResultIndex = Math.min(resultCount - 1, addResultIndex + 1);
        }
    }

    /** Batalkan form tambah item. */
    public void cancelAddItem() {
        addingItem = false;
        addError   = "";
        selectedProduct = null;
    }

    // ---------------------------------------------------------------- navigasi pembayaran

    private static final PaymentMethod[] METHODS = PaymentMethod.values();

    public void paymentMoveUp() {
        paymentIndex = Math.max(0, paymentIndex - 1);
        paymentMethod = METHODS[paymentIndex];
        paidInput = "";
        paymentError = "";
    }

    public void paymentMoveDown() {
        paymentIndex = Math.min(METHODS.length - 1, paymentIndex + 1);
        paymentMethod = METHODS[paymentIndex];
        paidInput = "";
        paymentError = "";
    }

    /** Pindah ke layar pilih metode bayar. */
    public void goToPayment() {
        if (cart.isEmpty()) {
            warn("Keranjang masih kosong.");
            return;
        }
        page = CashierPage.PAYMENT;
        paymentIndex = 0;
        paymentMethod = METHODS[0];
        paidInput = "";
        paymentError = "";
    }

    // ---------------------------------------------------------------- input nominal (Cash)

    public void paidInputChar(char c) {
        if (Character.isDigit(c) && paidInput.length() < 12) {
            paidInput += c;
            paymentError = "";
        }
    }

    public void paidInputBackspace() {
        if (!paidInput.isEmpty()) {
            paidInput = paidInput.substring(0, paidInput.length() - 1);
            paymentError = "";
        }
    }

    // ---------------------------------------------------------------- konfirmasi transaksi

    /**
     * Konfirmasi pembayaran dan simpan transaksi.
     * Untuk QRIS: langsung commit.
     * Untuk CASH: validasi nominal dulu.
     */
    public void confirmPayment() {
        long total = cartTotal();
        long paid;
        long change;

        if (paymentMethod == PaymentMethod.CASH) {
            if (paidInput.trim().isEmpty()) {
                paymentError = "Masukkan jumlah uang yang diterima.";
                return;
            }
            try {
                paid = Long.parseLong(paidInput.trim());
            } catch (NumberFormatException e) {
                paymentError = "Nominal harus berupa angka.";
                return;
            }
            if (paid < total) {
                paymentError = "Uang kurang. Total: " + total + ", diterima: " + paid + ".";
                return;
            }
            change = paid - total;
        } else {
            // QRIS: auto-lunas
            paid   = total;
            change = 0;
        }

        // Buat order
        try {
            String invoiceNo = Orders.generateInvoiceNo();

            Orders order = new Orders();
            order.invoiceNo     = invoiceNo;
            order.paymentMethod = paymentMethod;
            order.totalAmount   = total;
            order.paidAmount    = paid;
            order.changeAmount  = change;

            List<OrderItems> items = new ArrayList<>();
            for (CartItem ci : cart) {
                items.add(new OrderItems(ci.productId, ci.productSku, ci.productName, ci.unitPrice, ci.qty));
            }

            order.createWithItems(items);

            // Ambil items yang tersimpan untuk struk
            OrderItems itemRepo = new OrderItems();
            lastItems  = itemRepo.readByOrderId(order.getId());
            lastOrder  = order;
            lastChange = change;

            cart.clear();
            cartIndex = 0;
            page = CashierPage.RECEIPT;

        } catch (Exception e) {
            paymentError = e.getMessage() != null ? e.getMessage() : e.toString();
        }
    }

    /** Kembali ke layar Cart dari Payment (batal bayar). */
    public void backToCart() {
        page = CashierPage.CART;
        paymentError = "";
    }

    /** Mulai transaksi baru setelah struk ditampilkan. */
    public void newTransaction() {
        page = CashierPage.CART;
        cart.clear();
        cartIndex = 0;
        lastOrder = null;
        lastItems = null;
        clearStatus();
    }

    // ---------------------------------------------------------------- helpers

    private void ok(String msg)   { status = msg; statusError = false; }
    private void warn(String msg) { status = msg; statusError = true; }
}
