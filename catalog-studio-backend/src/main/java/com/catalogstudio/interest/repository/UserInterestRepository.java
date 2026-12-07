package com.catalogstudio.interest.repository;

import com.catalogstudio.interest.entity.UserInterest;
import com.catalogstudio.interest.entity.UserInterest.Source;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserInterestRepository extends JpaRepository<UserInterest, Long> {

    @EntityGraph(attributePaths = "interest")
    List<UserInterest> findByUser_IdAndSourceOrderByInterest_SortOrderAscInterest_NameAsc(
            Long userId, Source source);
}
