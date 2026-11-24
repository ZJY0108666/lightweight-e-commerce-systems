package com.ec.platform.prep;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SpuIngredientRepository extends JpaRepository<SpuIngredient, Long> {

    List<SpuIngredient> findBySpuIdOrderBySortOrderAscIdAsc(Long spuId);

    List<SpuIngredient> findBySpuIdInOrderBySpuIdAscSortOrderAscIdAsc(Collection<Long> spuIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from SpuIngredient i where i.spuId = :spuId")
    void deleteBySpuId(@Param("spuId") Long spuId);
}
