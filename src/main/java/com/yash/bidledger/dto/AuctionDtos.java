package com.yash.bidledger.dto;

import com.yash.bidledger.enums.AuctionStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public class AuctionDtos {

    public record CreateAuctionRequest(
            @NotBlank String itemName,
            String description,
            @NotNull @DecimalMin(value = "0.01") BigDecimal startingPrice,
            @NotNull @DecimalMin(value = "0.01") BigDecimal minIncrement,
            @NotNull @Future Instant startTime,
            @NotNull @Future Instant endTime
    ) {}

    public record AuctionResponse(
            Long id,
            String itemName,
            String description,
            BigDecimal startingPrice,
            BigDecimal minIncrement,
            BigDecimal currentHighestBid,
            String currentHighestBidderName,
            Instant startTime,
            Instant endTime,
            AuctionStatus status
    ) {}
}