package com.ecom.management.product.repositories;

import java.time.Instant;
import java.util.List;

import com.ecom.management.product.database.Database;
import com.ecom.management.product.models.Brand;

public class Brands {
    private int id;
    public String name = "";
    public String slug = "";
    public String createdAt;
    public String updatedAt;

    public Brands() {
    }

    public Brands(int id, String name, String slug, String createdAt, String updatedAt) {
        this.id = id;
        this.name = name;
        this.slug = slug;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public List<Brands> readAll() {
        return Database.read(session -> session
                .createQuery("from Brand b order by b.id", Brand.class)
                .getResultList()
                .stream()
                .map(Brands::fromEntity)
                .toList());
    }

    public Brands readById(int id) {
        return Database.read(session -> {
            Brand brand = session.find(Brand.class, id);
            return brand == null ? null : fromEntity(brand);
        });
    }

    public boolean create() {
        Brand brand = new Brand(name, slug);
        Database.inTransaction(session -> {
            session.persist(brand);
            return null;
        });
        copyFrom(brand);
        return true;
    }

    public boolean update() {
        Brand updated = Database.inTransaction(session -> {
            Brand brand = session.find(Brand.class, id);
            if (brand == null) {
                return null;
            }
            brand.setName(name);
            brand.setSlug(slug);
            return brand;
        });
        if (updated == null) {
            return false;
        }
        copyFrom(updated);
        return true;
    }

    public boolean delete() {
        return Database.inTransaction(session -> {
            Brand brand = session.find(Brand.class, id);
            if (brand == null) {
                return false;
            }
            long productCount = session.createQuery(
                    "select count(p) from Product p where p.brand.id = :brandId", Long.class)
                    .setParameter("brandId", id)
                    .getSingleResult();
            if (productCount > 0) {
                throw new IllegalStateException("Cannot delete a brand that has products");
            }
            session.remove(brand);
            return true;
        });
    }

    private static Brands fromEntity(Brand brand) {
        return new Brands(brand.getId(), brand.getName(), brand.getSlug(),
                format(brand.getCreatedAt()), format(brand.getUpdatedAt()));
    }

    private void copyFrom(Brand brand) {
        id = brand.getId();
        createdAt = format(brand.getCreatedAt());
        updatedAt = format(brand.getUpdatedAt());
    }

    private static String format(Instant value) {
        return value == null ? null : value.toString();
    }
}
