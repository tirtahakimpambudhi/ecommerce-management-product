package com.ecom.management.product.repositories;

import java.time.Instant;
import java.util.List;

import com.ecom.management.product.database.Database;
import com.ecom.management.product.models.Category;

public class Categories {
    private int id;
    public String name = "";
    public String slug = "";
    public String createdAt;
    public String updatedAt;

    public Categories() {
    }

    public Categories(int id, String name, String slug, String createdAt, String updatedAt) {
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

    public List<Categories> readAll() {
        return Database.read(session -> session
                .createQuery("from Category c order by c.id", Category.class)
                .getResultList()
                .stream()
                .map(Categories::fromEntity)
                .toList());
    }

    public Categories readById(int id) {
        return Database.read(session -> {
            Category category = session.find(Category.class, id);
            return category == null ? null : fromEntity(category);
        });
    }

    public boolean create() {
        Category category = new Category(name, slug);
        Database.inTransaction(session -> {
            session.persist(category);
            return null;
        });
        copyFrom(category);
        return true;
    }

    public boolean update() {
        Category updated = Database.inTransaction(session -> {
            Category category = session.find(Category.class, id);
            if (category == null) {
                return null;
            }
            category.setName(name);
            category.setSlug(slug);
            return category;
        });
        if (updated == null) {
            return false;
        }
        copyFrom(updated);
        return true;
    }

    public boolean delete() {
        return Database.inTransaction(session -> {
            Category category = session.find(Category.class, id);
            if (category == null) {
                return false;
            }
            long productCount = session.createQuery(
                    "select count(p) from Product p where p.category.id = :categoryId", Long.class)
                    .setParameter("categoryId", id)
                    .getSingleResult();
            if (productCount > 0) {
                throw new IllegalStateException("Cannot delete a category that has products");
            }
            session.remove(category);
            return true;
        });
    }

    private static Categories fromEntity(Category category) {
        return new Categories(category.getId(), category.getName(), category.getSlug(),
                format(category.getCreatedAt()), format(category.getUpdatedAt()));
    }

    private void copyFrom(Category category) {
        id = category.getId();
        createdAt = format(category.getCreatedAt());
        updatedAt = format(category.getUpdatedAt());
    }

    private static String format(Instant value) {
        return value == null ? null : value.toString();
    }
}
