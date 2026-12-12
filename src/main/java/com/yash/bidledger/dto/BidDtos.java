package com.yash.bidledger.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public class BidDtos {

    public record PlaceBidRequest(
            @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
            @NotBlank String idempotencyKey
    ) {}

    public record BidResponse(
            Long id,
            Long auctionId,
            Long bidderId,
            String bidderName,
            BigDecimal amount,
            Instant placedAt
    ) {}
}