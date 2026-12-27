package com.restaurant.erp.branch.repository;

import com.restaurant.erp.branch.entity.Branch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BranchRepository extends JpaRepository<Branch, Integer> {
    Optional<Branch> findByCode(String code);

    @Query("SELECT b FROM Branch b WHERE " +
            ":keyword IS NULL OR " +
            "(LOWER(b.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(b.address) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    List<Branch> searchByKeyword(@Param("keyword") String keyword);
}