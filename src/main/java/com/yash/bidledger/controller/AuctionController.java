package com.yash.bidledger.controller;

import com.yash.bidledger.dto.AuctionDtos.*;
import com.yash.bidledger.enums.AuctionStatus;
import com.yash.bidledger.security.UserPrincipal;
import com.yash.bidledger.service.AuctionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auctions")
@RequiredArgsConstructor
public class AuctionController {

    private final AuctionService auctionService;
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        auctionService.deleteAuction(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AuctionResponse> create(@Valid @RequestBody CreateAuctionRequest request,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        AuctionResponse response = auctionService.createAuction(request, principal.getUser());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<AuctionResponse> getOne(@PathVariable Long id) {
        return ResponseEntity.ok(auctionService.getAuction(id));
    }

    @GetMapping
    public ResponseEntity<List<AuctionResponse>> list(@RequestParam(required = false) AuctionStatus status) {
        return ResponseEntity.ok(auctionService.listAuctions(status));

    }
}