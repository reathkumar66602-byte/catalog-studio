package com.catalogstudio.catalogsearch;

import com.catalogstudio.common.secretmgr.SecretManagerBootstrap;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@EnableCaching
@SpringBootApplication
public class CatalogSearchApplication {
    public static void main(String[] args) {
        SecretManagerBootstrap.loadIfEnabled();
        SpringApplication.run(CatalogSearchApplication.class, args);
    }
}
