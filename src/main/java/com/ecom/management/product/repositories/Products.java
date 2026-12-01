package com.ecom.management.product.repositories;

import java.time.Instant;
import java.util.List;

import org.hibernate.Session;

import com.ecom.management.product.database.Database;
import com.ecom.management.product.models.Brand;
import com.ecom.management.product.models.Category;
import com.ecom.management.product.models.Product;

public class Products {
    private int id;
    public int categoryId;
    public Integer brandId;
    public String sku = "";
    public String name = "";
    public String slug = "";
    public String description;
    public long price;
    public int stock;
    public boolean isActive = true;
    public String createdAt;
    public String updatedAt;

    public Products() {
    }

    public Products(int id, int categoryId, Integer brandId, String sku, String name, String slug,
            String description, long price, int stock, boolean isActive, String createdAt, String updatedAt) {
        this.id = id;
        this.categoryId = categoryId;
        this.brandId = brandId;
        this.sku = sku;
        this.name = name;
        this.slug = slug;
        this.description = description;
        this.price = price;
        this.stock = stock;
        this.isActive = isActive;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public List<Products> readAll() {
        return Database.read(session -> session
                .createQuery("from Product p order by p.id", Product.class)
                .getResultList()
                .stream()
                .map(Products::fromEntity)
                .toList());
    }

    public Products readById(int id) {
        return Database.read(session -> {
            Product product = session.find(Product.class, id);
            return product == null ? null : fromEntity(product);
        });
    }

    public boolean create() {
        Product product = toEntity();
        Database.inTransaction(session -> {
            setRelations(session, product);
            session.persist(product);
            return null;
        });
        copyFrom(product);
        return true;
    }

    public boolean update() {
        Product updated = Database.inTransaction(session -> {
            Product product = session.find(Product.class, id);
            if (product == null) {
                return null;
            }
            copyFields(product);
            setRelations(session, product);
            return product;
        });
        if (updated == null) {
            return false;
        }
        copyFrom(updated);
        return true;
    }

    public boolean delete() {
        return Database.inTransaction(session -> {
            Product product = session.find(Product.class, id);
            if (product == null) {
                return false;
            }
            long orderItemCount = session.createQuery(
                    "select count(item) from OrderItem item where item.product.id = :productId", Long.class)
                    .setParameter("productId", id)
                    .getSingleResult();
            if (orderItemCount > 0) {
                throw new IllegalStateException("Cannot delete a product with order history");
            }
            session.remove(product);
            return true;
        });
    }

    private Product toEntity() {
        Product product = new Product();
        copyFields(product);
        return product;
    }

    private void copyFields(Product product) {
        product.setSku(sku);
        product.setName(name);
        product.setSlug(slug);
        product.setDescription(description);
        product.setPrice(price);
        product.setStock(stock);
        product.setActive(isActive);
    }

    private void setRelations(Session session, Product product) {
        Category category = session.find(Category.class, categoryId);
        if (category == null) {
            throw new IllegalArgumentException("Category does not exist: " + categoryId);
        }
        product.setCategory(category);
        if (brandId == null) {
            product.setBrand(null);
            return;
        }
        Brand brand = session.find(Brand.class, brandId);
        if (brand == null) {
            throw new IllegalArgumentException("Brand does not exist: " + brandId);
        }
        product.setBrand(brand);
    }

    private static Products fromEntity(Product product) {
        Integer mappedBrandId = product.getBrand() == null ? null : product.getBrand().getId();
        return new Products(product.getId(), product.getCategory().getId(), mappedBrandId,
                product.getSku(), product.getName(), product.getSlug(), product.getDescription(),
                product.getPrice(), product.getStock(), product.isActive(),
                format(product.getCreatedAt()), format(product.getUpdatedAt()));
    }

    private void copyFrom(Product product) {
        id = product.getId();
        categoryId = product.getCategory().getId();
        brandId = product.getBrand() == null ? null : product.getBrand().getId();
        createdAt = format(product.getCreatedAt());
        updatedAt = format(product.getUpdatedAt());
    }

    private static String format(Instant value) {
        return value == null ? null : value.toString();
    }
}
