package com.ecom.management.product.repositories;

import com.ecom.management.product.database.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class Products {
    String[] fields = {
            "category_id",
            "brand_id",
            "sku",
            "name",
            "slug",
            "description",
            "price",
            "stock",
            "is_active",
            "created_at",
            "updated_at",
    };

    private int id = 0;
    public int categoryId = 0;
    public Integer brandId = null;
    public String sku = "";
    public String name = "";
    public String slug = "";
    public String description = null;
    public long price = 0L;
    public int stock = 0;
    public boolean isActive = true;
    public String createdAt;
    public String updatedAt;

    private Database database;

    public Products() throws SQLException, Exception {
        try {
            database = Database.get();
            init();
        } catch (SQLException e) {
            throw e;
        } catch (Exception e) {
            throw e;
        }
    }

    public Products(
            int id,
            int categoryId,
            Integer brandId,
            String sku,
            String name,
            String slug,
            String description,
            long price,
            int stock,
            boolean isActive,
            String createdAt,
            String updatedAt) {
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

    private void init() throws SQLException {
        String sql = """
                CREATE TABLE IF NOT EXISTS products (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    category_id INTEGER NOT NULL,
                    brand_id INTEGER,
                    sku TEXT NOT NULL UNIQUE,
                    name TEXT NOT NULL,
                    slug TEXT NOT NULL UNIQUE,
                    description TEXT,
                    price INTEGER NOT NULL DEFAULT 0,
                    stock INTEGER NOT NULL DEFAULT 0,
                    is_active INTEGER NOT NULL DEFAULT 1,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL,
                    FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT,
                    FOREIGN KEY (brand_id) REFERENCES brands(id) ON DELETE RESTRICT
                )
                """;
        try (Statement stmt = database.connection.createStatement()) {
            stmt.execute(sql);
        } catch (SQLException e) {
            throw e;
        }
    }

    public List<Products> readAll() throws SQLException {
        List<Products> products = new ArrayList<>();
        String sql = """
                SELECT id, category_id, brand_id, sku, name, slug, description,
                       price, stock, is_active, created_at, updated_at
                FROM products
                ORDER BY id ASC
                """;

        try (PreparedStatement ps = database.connection.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                products.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw e;
        }

        return products;
    }

    public Products readById(int id) throws SQLException {
        String sql = """
                SELECT id, category_id, brand_id, sku, name, slug, description,
                       price, stock, is_active, created_at, updated_at
                FROM products
                WHERE id = ?
                """;

        try (PreparedStatement ps = database.connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
                return null;
            }
        } catch (SQLException e) {
            throw e;
        }
    }

    public boolean create() throws SQLException {
        String now = Instant.now().toString();
        String sql = """
                INSERT INTO products
                (category_id, brand_id, sku, name, slug, description, price, stock, is_active, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement ps = database.connection.prepareStatement(sql)) {
            bindCommonFields(ps);
            ps.setString(10, now);
            ps.setString(11, now);

            int affectedRows = ps.executeUpdate();
            if (affectedRows > 0) {
                this.createdAt = now;
                this.updatedAt = now;
                return true;
            }
            return false;
        } catch (SQLException e) {
            throw e;
        }
    }

    public boolean update() throws SQLException {
        String now = Instant.now().toString();
        String sql = """
                UPDATE products
                SET category_id = ?, brand_id = ?, sku = ?, name = ?, slug = ?,
                    description = ?, price = ?, stock = ?, is_active = ?, updated_at = ?
                WHERE id = ?
                """;

        try (PreparedStatement ps = database.connection.prepareStatement(sql)) {
            bindCommonFields(ps);
            ps.setString(10, now);
            ps.setInt(11, this.id);

            int affectedRows = ps.executeUpdate();
            if (affectedRows > 0) {
                this.updatedAt = now;
                return true;
            }
            return false;
        } catch (SQLException e) {
            throw e;
        }
    }

    public boolean delete() throws SQLException {
        String sql = "DELETE FROM products WHERE id = ?";

        try (PreparedStatement ps = database.connection.prepareStatement(sql)) {
            ps.setInt(1, this.id);
            int affectedRows = ps.executeUpdate();
            return affectedRows > 0;
        } catch (SQLException e) {
            throw e;
        }
    }

    private void bindCommonFields(PreparedStatement ps) throws SQLException {
        ps.setInt(1, this.categoryId);
        if (this.brandId != null) {
            ps.setInt(2, this.brandId);
        } else {
            ps.setNull(2, Types.INTEGER);
        }
        ps.setString(3, this.sku);
        ps.setString(4, this.name);
        ps.setString(5, this.slug);
        if (this.description != null) {
            ps.setString(6, this.description);
        } else {
            ps.setNull(6, Types.VARCHAR);
        }
        ps.setLong(7, this.price);
        ps.setInt(8, this.stock);
        ps.setInt(9, this.isActive ? 1 : 0);
    }

    private Products mapRow(ResultSet rs) throws SQLException {
        try {
            int rawBrandId = rs.getInt("brand_id");
            Integer mappedBrandId = rs.wasNull() ? null : rawBrandId;

            Products product = new Products(
                    rs.getInt("id"),
                    rs.getInt("category_id"),
                    mappedBrandId,
                    rs.getString("sku"),
                    rs.getString("name"),
                    rs.getString("slug"),
                    rs.getString("description"),
                    rs.getLong("price"),
                    rs.getInt("stock"),
                    rs.getInt("is_active") == 1,
                    rs.getString("created_at"),
                    rs.getString("updated_at"));
            product.database = Database.get();
            return product;
        } catch (Exception e) {
            throw new SQLException("Failed to initialize database for mapped row", e);
        }
    }
}