package com.ecom.management.product.config;

import io.github.cdimascio.dotenv.*;


public class Config {
    private Dotenv dotEnv; 
    private static Config instance; 

    private Config() {
        String rootDir = System.getProperty("user.dir");
        this.dotEnv = Dotenv
            .configure()
            .directory(rootDir)
            .ignoreIfMissing()
            .load();
    }

    public static Dotenv env() {
        if (instance == null) {
            instance = new Config();
        }
        return instance.dotEnv;
    }
    
}
