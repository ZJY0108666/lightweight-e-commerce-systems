package com.ec.platform.catalog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShopRepository extends JpaRepository<Shop, Long> {

    Optional<Shop> findFirstByOrderByIdAsc();

    Optional<Shop> findFirstByName(String name);

    List<Shop> findByStatusOrderByIdAsc(ShopStatus status);

    @Query("""
            select s from Shop s
            where (:status is null or s.status = :status)
              and (:keyword is null
                   or lower(s.name) like lower(concat('%', :keyword, '%'))
                   or lower(s.intro) like lower(concat('%', :keyword, '%')))
            order by s.id asc
            """)
    Page<Shop> searchForAdmin(@Param("status") ShopStatus status,
                              @Param("keyword") String keyword,
                              Pageable pageable);
}
