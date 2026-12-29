package com.example.binancepriceservice.repository;

import com.example.binancepriceservice.model.entity.PriceSnapshot;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PriceSnapshotRepository extends JpaRepository<PriceSnapshot, Long> {

    @Modifying
    @Transactional
    @NativeQuery("""
            INSERT INTO "binance-service".price_snapshots (poll_id, symbol, price, fetched_at)
            VALUES (:pollId, :symbol, :price, :fetchedAt)
            ON CONFLICT (poll_id) DO NOTHING
            """)
    void insertIfAbsent(
            @Param("pollId") UUID pollId,
            @Param("symbol") String symbol,
            @Param("price") BigDecimal price,
            @Param("fetchedAt") Instant fetchedAt
    );

    Optional<PriceSnapshot> findFirstBySymbolOrderByFetchedAtDescIdDesc(String symbol);

    // PostgreSQL returns NUMERIC for AVG(price), whereas JPQL AVG returns Double.
    @NativeQuery("""
            SELECT AVG(price)
            FROM "binance-service".price_snapshots
            WHERE symbol = :symbol AND fetched_at BETWEEN :from AND :to
            """)
    Optional<BigDecimal> findAveragePrice(
            @Param("symbol") String symbol,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    Page<PriceSnapshot> findBySymbolAndFetchedAtBetweenOrderByFetchedAtDescIdDesc(
            String symbol, Instant from, Instant to, Pageable pageable
    );

    Optional<PriceSnapshot> findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtAscIdAsc(
            String symbol, Instant from, Instant to
    );

    Optional<PriceSnapshot> findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtDescIdDesc(
            String symbol, Instant from, Instant to
    );
}
