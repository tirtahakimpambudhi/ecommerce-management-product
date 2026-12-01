package com.ecom.management.product;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ecom.management.product.controllers.AppController;
import com.ecom.management.product.controllers.AppController.Page;
import com.ecom.management.product.controllers.AppController.Screen;
import com.ecom.management.product.controllers.CashierController;
import com.ecom.management.product.controllers.CashierController.CashierPage;
import com.ecom.management.product.database.Database;
import com.ecom.management.product.repositories.Categories;
import com.ecom.management.product.repositories.OrderItems;
import com.ecom.management.product.repositories.Orders;
import com.ecom.management.product.repositories.Orders.PaymentMethod;
import com.ecom.management.product.repositories.Orders.Status;
import com.ecom.management.product.repositories.Products;
import com.ecom.management.product.repositories.SalesAnalytics;
import com.ecom.management.product.repositories.SalesAnalytics.PaymentMethodRow;
import com.ecom.management.product.repositories.SalesAnalytics.SalesSummary;
import com.ecom.management.product.repositories.SalesAnalytics.TopProductRow;

class CashierTest {

    private Products p1;
    private Products p2;
    private Products inactiveProduct;

    @BeforeEach
    void setUp() throws Exception {
        Database.inTransaction(session -> {
            session.createMutationQuery("delete from OrderItem").executeUpdate();
            session.createMutationQuery("delete from Order").executeUpdate();
            session.createMutationQuery("delete from Product").executeUpdate();
            session.createMutationQuery("delete from Brand").executeUpdate();
            session.createMutationQuery("delete from Category").executeUpdate();
            return null;
        });

        Categories cat = new Categories();
        cat.name = "Elektronik";
        cat.slug = "elektronik";
        assertTrue(cat.create());
        int catId = cat.readAll().get(0).getId();

        Products repo = new Products();

        Products item1 = new Products();
        item1.categoryId = catId;
        item1.sku = "SKU-001";
        item1.name = "Mouse Wireless";
        item1.slug = "mouse-wireless";
        item1.price = 150_000L;
        item1.stock = 10;
        item1.isActive = true;
        assertTrue(item1.create());

        Products item2 = new Products();
        item2.categoryId = catId;
        item2.sku = "SKU-002";
        item2.name = "Keyboard Mechanical";
        item2.slug = "keyboard-mechanical";
        item2.price = 500_000L;
        item2.stock = 5;
        item2.isActive = true;
        assertTrue(item2.create());

        Products item3 = new Products();
        item3.categoryId = catId;
        item3.sku = "SKU-OFF";
        item3.name = "Produk Nonaktif";
        item3.slug = "produk-nonaktif";
        item3.price = 100_000L;
        item3.stock = 10;
        item3.isActive = false;
        assertTrue(item3.create());

        List<Products> all = repo.readAll();
        p1 = all.get(0);
        p2 = all.get(1);
        inactiveProduct = all.get(2);

    }

    @Test
    void testCreateOrderWithItemsAndAtomicStockReduction() throws Exception {
        String inv = Orders.generateInvoiceNo();
        assertTrue(inv.startsWith("TRX-"));
        assertTrue(inv.endsWith("-0001"));

        Orders order = new Orders();
        order.invoiceNo = inv;
        order.paymentMethod = PaymentMethod.CASH;
        order.totalAmount = 150_000L * 2 + 500_000L;
        order.paidAmount = 1_000_000L;
        order.changeAmount = 200_000L;

        List<OrderItems> items = List.of(
                new OrderItems(p1.getId(), p1.sku, p1.name, p1.price, 2),
                new OrderItems(p2.getId(), p2.sku, p2.name, p2.price, 1)
        );
        int orderId = order.createWithItems(items);
        assertTrue(orderId > 0);

        // Cek stok berkurang
        Products repo = new Products();
        assertEquals(8, repo.readById(p1.getId()).stock);
        assertEquals(4, repo.readById(p2.getId()).stock);

        // Cek order & items tersimpan
        Orders saved = new Orders().readById(orderId);
        assertNotNull(saved);
        assertEquals(inv, saved.invoiceNo);
        assertEquals(PaymentMethod.CASH, saved.paymentMethod);
        assertEquals(Status.COMPLETED, saved.status);
        assertEquals(800_000L, saved.totalAmount);
        assertEquals(1_000_000L, saved.paidAmount);
        assertEquals(200_000L, saved.changeAmount);

        List<OrderItems> savedItems = new OrderItems().readByOrderId(orderId);
        assertEquals(2, savedItems.size());
        assertEquals(300_000L, savedItems.get(0).subtotal);

        Products productWithHistory = new Products();
        productWithHistory.setId(p1.getId());
        assertThrows(IllegalStateException.class, productWithHistory::delete);
    }

    @Test
    void testAtomicRollbackWhenStockInsufficient() throws Exception {
        Orders order = new Orders();
        order.invoiceNo = Orders.generateInvoiceNo();
        order.paymentMethod = PaymentMethod.QRIS;
        order.totalAmount = 150_000L * 2 + 500_000L * 99;
        order.paidAmount = order.totalAmount;
        order.changeAmount = 0L;

        // Item pertama cukup (2 <= 10), item kedua melebihi stok (99 > 5)
        List<OrderItems> items = List.of(
                new OrderItems(p1.getId(), p1.sku, p1.name, p1.price, 2),
                new OrderItems(p2.getId(), p2.sku, p2.name, p2.price, 99)
        );

        assertThrows(IllegalStateException.class, () -> order.createWithItems(items));

        // Tidak boleh ada order tersimpan dan stok p1 tidak boleh berkurang
        assertTrue(new Orders().readAll().isEmpty());
        assertEquals(10, new Products().readById(p1.getId()).stock);
        assertEquals(5, new Products().readById(p2.getId()).stock);
    }

    @Test
    void testCashierControllerCashAndQrisFlows() throws Exception {
        CashierController cashier = new CashierController();

        // 1. Tolak produk nonaktif
        cashier.startAddItem();
        for (char c : inactiveProduct.sku.toCharArray()) {
            cashier.addInputChar(c);
        }
        cashier.addInputConfirm();
        assertFalse(cashier.isAddingQty());
        assertTrue(cashier.addError().contains("tidak aktif"));
        cashier.cancelAddItem();

        // 2. Tambah SKU-001 (case-insensitive) qty 2
        cashier.startAddItem();
        for (char c : "sku-001".toCharArray()) {
            cashier.addInputChar(c);
        }
        cashier.addInputConfirm();
        assertTrue(cashier.isAddingQty());
        cashier.addInputChar('2');
        cashier.addInputConfirm();
        assertFalse(cashier.isAddingItem());
        assertEquals(1, cashier.cart().size());
        assertEquals(300_000L, cashier.cartTotal());

        // 3. Tambah lagi SKU-001 qty 9 (total 11 > stok 10) -> harus ditolak
        cashier.startAddItem();
        for (char c : "SKU-001".toCharArray()) {
            cashier.addInputChar(c);
        }
        cashier.addInputConfirm();
        assertTrue(cashier.isAddingQty());
        cashier.addInputChar('9');
        cashier.addInputConfirm();
        assertTrue(cashier.addError().contains("Stok tidak mencukupi"));
        cashier.cancelAddItem();

        // 4. Bayar dengan CASH (nominal kurang -> error, nominal cukup -> sukses)
        cashier.goToPayment();
        assertEquals(CashierPage.PAYMENT, cashier.page());
        assertEquals(PaymentMethod.CASH, cashier.paymentMethod());

        // Nominal kurang (100000 < 300000)
        for (char c : "100000".toCharArray()) {
            cashier.paidInputChar(c);
        }
        cashier.confirmPayment();
        assertEquals(CashierPage.PAYMENT, cashier.page());
        assertTrue(cashier.paymentError().contains("Uang kurang"));

        // Hapus & isi 350000
        for (int i = 0; i < 6; i++) {
            cashier.paidInputBackspace();
        }
        for (char c : "350000".toCharArray()) {
            cashier.paidInputChar(c);
        }
        cashier.confirmPayment();
        assertEquals(CashierPage.RECEIPT, cashier.page());
        assertNotNull(cashier.lastOrder());
        assertEquals(50_000L, cashier.lastChange());
        assertEquals(8, new Products().readById(p1.getId()).stock);

        // 5. Transaksi kedua dengan QRIS
        cashier.newTransaction();
        assertEquals(CashierPage.CART, cashier.page());

        cashier.startAddItem();
        for (char c : "SKU-002".toCharArray()) {
            cashier.addInputChar(c);
        }
        cashier.addInputConfirm();
        cashier.addInputChar('2');
        cashier.addInputConfirm();
        assertEquals(1_000_000L, cashier.cartTotal());

        cashier.goToPayment();
        cashier.paymentMoveDown(); // Pindah ke QRIS
        assertEquals(PaymentMethod.QRIS, cashier.paymentMethod());
        cashier.confirmPayment();

        assertEquals(CashierPage.RECEIPT, cashier.page());
        assertEquals(PaymentMethod.QRIS, cashier.lastOrder().paymentMethod);
        assertEquals(1_000_000L, cashier.lastOrder().paidAmount);
        assertEquals(0L, cashier.lastChange());
        assertEquals(3, new Products().readById(p2.getId()).stock);
    }

    @Test
    void testSearchProductsByNameAndSelectMatchingResult() throws Exception {
        CashierController cashier = new CashierController();
        cashier.startAddItem();

        for (char c : "SKU-00".toCharArray()) {
            cashier.addInputChar(c);
        }
        assertEquals(2, cashier.addSearchResults().size());

        cashier.addResultMoveDown();
        cashier.addInputConfirm();
        assertTrue(cashier.isAddingQty());
        cashier.addInputChar('1');
        cashier.addInputConfirm();
        assertEquals(p2.getId(), cashier.cart().get(0).productId);

        cashier.startAddItem();
        for (char c : "keyboard mechanical".toCharArray()) {
            cashier.addInputChar(c);
        }
        assertEquals(1, cashier.addSearchResults().size());
        cashier.addInputConfirm();
        assertTrue(cashier.isAddingQty());
        assertEquals("SKU-002", cashier.selectedProduct().sku);
    }

    @Test
    void testSalesAnalyticsSummaryTopProductsAndPaymentBreakdown() throws Exception {
        // Buat 2 transaksi: 1 CASH (300rb, 2x p1), 1 QRIS (1jt, 2x p2)
        Orders o1 = new Orders();
        o1.invoiceNo = Orders.generateInvoiceNo();
        o1.paymentMethod = PaymentMethod.CASH;
        o1.totalAmount = 300_000L;
        o1.paidAmount = 300_000L;
        o1.changeAmount = 0L;
        o1.createWithItems(List.of(new OrderItems(p1.getId(), p1.sku, p1.name, p1.price, 2)));

        Orders o2 = new Orders();
        o2.invoiceNo = Orders.generateInvoiceNo();
        o2.paymentMethod = PaymentMethod.QRIS;
        o2.totalAmount = 1_000_000L;
        o2.paidAmount = 1_000_000L;
        o2.changeAmount = 0L;
        o2.createWithItems(List.of(new OrderItems(p2.getId(), p2.sku, p2.name, p2.price, 2)));

        SalesAnalytics sa = new SalesAnalytics();
        SalesSummary sum = sa.summary();
        assertEquals(2, sum.totalOrders);
        assertEquals(2, sum.todayOrders);
        assertEquals(1_300_000L, sum.totalRevenue);
        assertEquals(1_300_000L, sum.todayRevenue);
        assertEquals(650_000L, sum.avgOrderValue);
        assertEquals(4, sum.totalItemsSold);

        List<TopProductRow> top = sa.topProducts(5);
        assertEquals(2, top.size());

        List<PaymentMethodRow> methods = sa.byPaymentMethod();
        assertEquals(2, methods.size());
        assertEquals("QRIS", methods.get(0).method);
        assertEquals(1_000_000L, methods.get(0).revenue);
        assertEquals("CASH", methods.get(1).method);
        assertEquals(300_000L, methods.get(1).revenue);
    }

    @Test
    void testAppControllerCashierNavigation() throws Exception {
        AppController app = AppController.create();
        assertEquals(Page.HOME, app.page());

        // Pilih Screen.CASHIER (index 3)
        app.moveHome(3);
        assertTrue(app.openSelectedScreen());
        assertEquals(Screen.CASHIER, app.screen());
        assertEquals(Page.CASHIER_MENU, app.page());

        // Sub-menu 0: NEW_SALE
        app.runSelectedCashierAction();
        assertEquals(Page.CASHIER_CART, app.page());
        app.back();
        assertEquals(Page.CASHIER_MENU, app.page());

        // Sub-menu 1: ORDERS
        app.moveCashierMenu(1);
        app.runSelectedCashierAction();
        assertEquals(Page.CASHIER_ORDERS, app.page());
        app.back();
        assertEquals(Page.CASHIER_MENU, app.page());

        // Sub-menu 2: SALES_ANALYSIS
        app.moveCashierMenu(1);
        app.runSelectedCashierAction();
        assertEquals(Page.CASHIER_ANALYSIS, app.page());
        app.back();
        assertEquals(Page.CASHIER_MENU, app.page());

        // Kembali ke HOME
        app.back();
        assertEquals(Page.HOME, app.page());
    }

    @Test
    void testBackFromReceiptReturnsToCashierMenu() throws Exception {
        AppController app = AppController.create();
        app.moveHome(3);
        assertTrue(app.openSelectedScreen());
        app.runSelectedCashierAction();

        CashierController cashier = app.cashier();
        cashier.startAddItem();
        for (char c : p1.sku.toCharArray()) {
            cashier.addInputChar(c);
        }
        cashier.addInputConfirm();
        cashier.addInputChar('1');
        cashier.addInputConfirm();
        cashier.goToPayment();
        cashier.paymentMoveDown();
        cashier.confirmPayment();
        assertEquals(CashierPage.RECEIPT, cashier.page());

        app.back();
        assertEquals(Page.CASHIER_MENU, app.page());
    }
}
