package com.example.binancepriceservice.repository.mapper;

import com.example.binancepriceservice.model.dto.PriceSnapshotDto;
import com.example.binancepriceservice.model.entity.PriceSnapshot;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.util.UUID;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PriceSnapshotMapper {

    PriceSnapshotDto toDto(PriceSnapshot snapshot);

    @Mapping(target = "pollId", source = "pollId")
    PriceSnapshot toEntity(PriceSnapshotDto dto, UUID pollId);
}
