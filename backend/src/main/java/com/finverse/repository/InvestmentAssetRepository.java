package com.finverse.repository;

import com.finverse.entity.InvestmentAsset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InvestmentAssetRepository extends JpaRepository<InvestmentAsset, Long> {
    List<InvestmentAsset> findByUser_UserIdOrderByCurrentValueDesc(Long userId);
    Optional<InvestmentAsset> findByUser_UserIdAndAssetId(Long userId, Long assetId);
}
