package com.ecom.management.product.repositories;

import com.ecom.management.product.database.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class Categories {
    String[] fields = {
            "name",
            "slug",
            "created_at",
            "updated_at",
    };

    private int id = 0;
    public String name = "";
    public String slug = "";
    public String createdAt;
    public String updatedAt;

    private Database database;

    public Categories() throws SQLException, Exception {
        try {
            database = Database.get();
            init();
        } catch (SQLException e) {
            throw e;
        } catch (Exception e) {
            throw e;
        }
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

    private void init() throws SQLException {
        String sql = """
                CREATE TABLE IF NOT EXISTS categories (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    slug TEXT NOT NULL UNIQUE,
                    created_at TEXT NOT NULL,
                    updated_at TEXT NOT NULL
                )
                """;
        try (Statement stmt = database.connection.createStatement()) {
            stmt.execute(sql);
        } catch (SQLException e) {
            throw e;
        }
    }

    public List<Categories> readAll() throws SQLException {
        List<Categories> categories = new ArrayList<>();
        String sql = "SELECT id, name, slug, created_at, updated_at FROM categories ORDER BY id ASC";

        try (PreparedStatement ps = database.connection.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                categories.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw e;
        }

        return categories;
    }

    public Categories readById(int id) throws SQLException {
        String sql = "SELECT id, name, slug, created_at, updated_at FROM categories WHERE id = ?";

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

    private Categories mapRow(ResultSet rs) throws SQLException {
        try {
            Categories category = new Categories(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getString("slug"),
                rs.getString("created_at"),
                rs.getString("updated_at")
            );
            category.database = Database.get();
            return category;
        } catch (Exception e) {
            throw new SQLException("Failed to initialize database for mapped row", e);
        }
    }

    public boolean create() throws SQLException {
        String now = Instant.now().toString();
        String sql = "INSERT INTO categories (name, slug, created_at, updated_at) VALUES (?, ?, ?, ?)";

        try (PreparedStatement ps = database.connection.prepareStatement(sql)) {
            ps.setString(1, this.name);
            ps.setString(2, this.slug);
            ps.setString(3, now);
            ps.setString(4, now);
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
        String sql = "UPDATE categories SET name = ?, slug = ?, updated_at = ? WHERE id = ?";

        try (PreparedStatement ps = database.connection.prepareStatement(sql)) {
            ps.setString(1, this.name);
            ps.setString(2, this.slug);
            ps.setString(3, now);
            ps.setInt(4, this.id);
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
        String sql = "DELETE FROM categories WHERE id = ?";

        try (PreparedStatement ps = database.connection.prepareStatement(sql)) {
            ps.setInt(1, this.id);
            int affectedRows = ps.executeUpdate();
            return affectedRows > 0;
        } catch (SQLException e) {
            throw e;
        }
    }
}