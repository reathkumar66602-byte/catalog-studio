package com.catalogstudio.billingledger;

import com.catalogstudio.common.secretmgr.SecretManagerBootstrap;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BillingLedgerApplication {
    public static void main(String[] args) {
        SecretManagerBootstrap.loadIfEnabled();
        SpringApplication.run(BillingLedgerApplication.class, args);
    }
}
