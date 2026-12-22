package com.example.binancepriceservice.model.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "price_snapshots", schema = "\"binance-service\"")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@RequiredArgsConstructor
public class PriceSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @NonNull
    @NotNull
    @Column(name = "poll_id", nullable = false)
    private UUID pollId;

    @NonNull
    @NotNull
    @Column(name = "symbol", nullable = false, columnDefinition = "TEXT")
    private String symbol;

    @NonNull
    @NotNull
    @Column(name = "price", nullable = false, columnDefinition = "NUMERIC")
    private BigDecimal price;

    @NonNull
    @NotNull
    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    @PrePersist
    public void prePersist() {
        this.fetchedAt = Instant.now();
    }
}
