package com.yash.bidledger.controller;

import com.yash.bidledger.dto.BidDtos.*;
import com.yash.bidledger.security.UserPrincipal;
import com.yash.bidledger.service.BidService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auctions/{auctionId}/bids")
@RequiredArgsConstructor
public class BidController {

    private final BidService bidService;

    @PostMapping
    public ResponseEntity<BidResponse> placeBid(@PathVariable Long auctionId,
                                                @Valid @RequestBody PlaceBidRequest request,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        BidResponse response = bidService.placeBid(auctionId, principal.getUser(), request);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<BidResponse>> history(@PathVariable Long auctionId) {
        return ResponseEntity.ok(bidService.getBidHistory(auctionId));
    }
}