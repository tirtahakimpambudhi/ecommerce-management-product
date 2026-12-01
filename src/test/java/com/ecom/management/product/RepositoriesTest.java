package com.ecom.management.product;

import static org.junit.jupiter.api.Assertions.*;

import com.ecom.management.product.database.Database;
import com.ecom.management.product.repositories.Brands;
import com.ecom.management.product.repositories.Categories;
import com.ecom.management.product.repositories.Products;

import java.time.Instant;
import java.util.List;
import org.hibernate.JDBCException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RepositoriesTest {

    private Categories categoriesRepo;
    private Brands brandsRepo;
    private Products productsRepo;

    @BeforeEach
    void setUp() throws Exception {
        Database.inTransaction(session -> {
            session.createMutationQuery("delete from Product").executeUpdate();
            session.createMutationQuery("delete from Brand").executeUpdate();
            session.createMutationQuery("delete from Category").executeUpdate();
            return null;
        });

        categoriesRepo = new Categories();
        brandsRepo = new Brands();
        productsRepo = new Products();
    }

    @Test
    void testCategoriesCrudAndDuplicateSlug() throws Exception {
        categoriesRepo.name = "Keyboards";
        categoriesRepo.slug = "keyboards";
        assertTrue(categoriesRepo.create());
        assertNotNull(categoriesRepo.createdAt);
        assertNotNull(categoriesRepo.updatedAt);

        // Duplikat slug harus gagal
        Categories duplicate = new Categories();
        duplicate.name = "Keyboards 2";
        duplicate.slug = "keyboards";
        assertThrows(JDBCException.class, duplicate::create);

        List<Categories> all = categoriesRepo.readAll();
        assertEquals(1, all.size());
        int createdId = all.get(0).getId();

        Categories found = categoriesRepo.readById(createdId);
        assertNotNull(found);
        assertEquals("Keyboards", found.name);
        assertNull(categoriesRepo.readById(9999));

        Database.inTransaction(session -> {
            session.createNativeMutationQuery(
                    "update categories set updated_at = :timestamp where id = :id")
                    .setParameter("timestamp", "2000-01-01T00:00:00.000Z")
                    .setParameter("id", createdId)
                    .executeUpdate();
            return null;
        });
        found = categoriesRepo.readById(createdId);
        assertNotNull(found);
        String previousUpdatedAt = found.updatedAt;
        found.name = "Mechanical Keyboards";
        found.slug = "mechanical-keyboards";
        assertTrue(found.update());
        assertNotEquals(previousUpdatedAt, found.updatedAt);

        assertTrue(found.delete());
        assertNull(categoriesRepo.readById(createdId));
    }

    @Test
    void legacyEpochTimestampsCanBeRead() throws Exception {
        categoriesRepo.name = "Legacy";
        categoriesRepo.slug = "legacy";
        assertTrue(categoriesRepo.create());

        long legacyTimestamp = 1_796_150_388_575L;
        Database.inTransaction(session -> {
            session.createNativeMutationQuery("""
                    update categories
                    set created_at = :timestamp, updated_at = :timestamp
                    where id = :id
                    """)
                    .setParameter("timestamp", Long.toString(legacyTimestamp))
                    .setParameter("id", categoriesRepo.getId())
                    .executeUpdate();
            return null;
        });

        Categories loaded = categoriesRepo.readById(categoriesRepo.getId());
        assertNotNull(loaded);
        assertEquals(Instant.ofEpochMilli(legacyTimestamp).toString(), loaded.createdAt);
        assertEquals(Instant.ofEpochMilli(legacyTimestamp).toString(), loaded.updatedAt);
    }

    @Test
    void testBrandsCrud() {
        brandsRepo.name = "Keychron";
        brandsRepo.slug = "keychron";
        assertTrue(brandsRepo.create());

        List<Brands> all = brandsRepo.readAll();
        assertEquals(1, all.size());

        Brands brand = brandsRepo.readById(all.get(0).getId());
        assertNotNull(brand);
        assertEquals("Keychron", brand.name);

        brand.name = "Keychron Official";
        assertTrue(brand.update());
        assertEquals("Keychron Official", brandsRepo.readById(brand.getId()).name);

        assertTrue(brand.delete());
        assertNull(brandsRepo.readById(brand.getId()));
    }

    @Test
    void testProductsCrudNullableBrandAndForeignKeyConstraints() throws Exception {
        categoriesRepo.name = "Mouse";
        categoriesRepo.slug = "mouse";
        categoriesRepo.create();
        int categoryId = categoriesRepo.readAll().get(0).getId();

        brandsRepo.name = "Logitech";
        brandsRepo.slug = "logitech";
        brandsRepo.create();
        int brandId = brandsRepo.readAll().get(0).getId();

        // Produk tanpa brand (brandId = null)
        productsRepo.categoryId = categoryId;
        productsRepo.brandId = null;
        productsRepo.sku = "SKU-M001";
        productsRepo.name = "Generic Wireless Mouse";
        productsRepo.slug = "generic-wireless-mouse";
        productsRepo.description = null;
        productsRepo.price = 150000L;
        productsRepo.stock = 10;
        productsRepo.isActive = true;
        assertTrue(productsRepo.create());

        // Produk dengan brand
        Products branded = new Products();
        branded.categoryId = categoryId;
        branded.brandId = brandId;
        branded.sku = "SKU-L001";
        branded.name = "Logitech G304";
        branded.slug = "logitech-g304";
        branded.description = "Lightweight gaming mouse";
        branded.price = 550000L;
        branded.stock = 25;
        branded.isActive = true;
        assertTrue(branded.create());

        // Foreign key category tidak ada harus gagal
        Products invalidCategory = new Products();
        invalidCategory.categoryId = 9999;
        invalidCategory.sku = "SKU-ERR";
        invalidCategory.name = "Invalid";
        invalidCategory.slug = "invalid";
        assertThrows(IllegalArgumentException.class, invalidCategory::create);

        // Hapus kategori yang masih dipakai produk harus gagal (ON DELETE RESTRICT)
        categoriesRepo.setId(categoryId);
        assertThrows(IllegalStateException.class, categoriesRepo::delete);
        brandsRepo.setId(brandId);
        assertThrows(IllegalStateException.class, brandsRepo::delete);

        List<Products> list = productsRepo.readAll();
        assertEquals(2, list.size());
        assertNull(list.get(0).brandId);
        assertEquals(brandId, list.get(1).brandId);

        Products target = productsRepo.readById(list.get(1).getId());
        assertNotNull(target);
        target.stock = 12;
        target.isActive = false;
        assertTrue(target.update());

        Products updated = productsRepo.readById(target.getId());
        assertEquals(12, updated.stock);
        assertFalse(updated.isActive);

        assertTrue(updated.delete());
        assertNull(productsRepo.readById(updated.getId()));
    }
}