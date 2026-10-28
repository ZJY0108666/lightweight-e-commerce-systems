package com.ec.platform.favorite;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

    List<Favorite> findByUserIdOrderByIdDesc(Long userId);

    Optional<Favorite> findByUserIdAndSpuId(Long userId, Long spuId);

    boolean existsByUserIdAndSpuId(Long userId, Long spuId);

    long countByUserId(Long userId);

    void deleteByUserIdAndSpuId(Long userId, Long spuId);
}
