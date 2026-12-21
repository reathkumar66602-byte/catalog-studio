package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.WholesaleGstinMultiStoreAllow;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WholesaleGstinMultiStoreAllowRepository
        extends JpaRepository<WholesaleGstinMultiStoreAllow, String> {

    List<WholesaleGstinMultiStoreAllow> findAllByOrderByCreatedAtDesc();
}
