package com.example.binancepriceservice.repository.mapper;

import com.example.binancepriceservice.client.binance.BinanceAveragePriceResponse;
import com.example.binancepriceservice.model.entity.PriceSnapshot;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.Instant;
import java.util.UUID;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BinanceAveragePriceMapper {

    @Mapping(target = "price", source = "response.price")
    @Mapping(target = "symbol", source = "symbol")
    @Mapping(target = "fetchedAt", source = "fetchedAt")
    @Mapping(target = "pollId", source = "pollId")
    PriceSnapshot toEntity(BinanceAveragePriceResponse response, String symbol, Instant fetchedAt, UUID pollId);
}
