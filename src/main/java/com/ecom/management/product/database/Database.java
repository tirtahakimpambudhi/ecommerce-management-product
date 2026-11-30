package com.ecom.management.product.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import com.ecom.management.product.config.Config;

import java.nio.file.Path;

public class Database {
    private static Database instance;

    public Connection connection;

    private Database() throws SQLException {
        try {
            this.connection = DriverManager.getConnection("jdbc:sqlite:"
                    + Path.of(System.getProperty("user.dir")).resolve(Config.env().get("DATABASE")).toString());
        } catch (SQLException e) {
            throw e;
        } catch (Exception e) {
            throw e;
        }
    }

    public static Database get() throws SQLException {
        if (instance == null) {
            try {
                instance = new Database();
            } catch (SQLException e) {
                throw e;
            } catch (Exception e) {
                throw e;
            }
        }
        return instance;
    }
}
