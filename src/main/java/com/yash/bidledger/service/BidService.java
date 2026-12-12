package com.yash.bidledger.service;

import com.yash.bidledger.dto.BidDtos.*;
import com.yash.bidledger.entity.Bid;
import com.yash.bidledger.entity.User;
import com.yash.bidledger.exception.ConcurrentBidConflictException;
import com.yash.bidledger.repository.BidRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class BidService {

    private static final int MAX_RETRIES = 5;

    private final BidRepository bidRepository;
    private final BidTransactionService bidTransactionService;
    private final BidBroadcastService broadcastService;

    public BidResponse placeBid(Long auctionId, User bidder, PlaceBidRequest request) {


        // Idempotency check - agar ye key pehle use ho chuki hai, purani bid wapas do
        Optional<Bid> existing = bidRepository.findByIdempotencyKey(request.idempotencyKey());
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        int attempt = 0;

        while (true) {

            try {
                // Transaction BidTransactionService ke andar hai (alag bean, isliye proxy chalta hai)
                Bid savedBid = bidTransactionService.attemptBid(auctionId, bidder, request);
                broadcastService.broadcastNewHighestBid(auctionId);
                return toResponse(savedBid);

            } catch (OptimisticLockingFailureException conflict) {
                attempt++;
                if (attempt >= MAX_RETRIES) {
                    throw new ConcurrentBidConflictException(
                            "Too many people are bidding on this right now. Please try again.");
                }
                sleepBriefly(attempt);

            } catch (DataIntegrityViolationException duplicate) {
                // Do identical requests race hue, DB ke unique constraint ne doosre ko roka.
                // Pehli request already successful hai, wahi bid wapas do.
                return bidRepository.findByIdempotencyKey(request.idempotencyKey())
                        .map(this::toResponse)
                        .orElseThrow(() -> duplicate);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<BidResponse> getBidHistory(Long auctionId) {
        return bidRepository.findByAuctionIdOrderByAmountDesc(auctionId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private void sleepBriefly(int attempt) {
        try {
            Thread.sleep(20L * attempt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private BidResponse toResponse(Bid bid) {
        return new BidResponse(
                bid.getId(),
                bid.getAuction().getId(),
                bid.getBidder().getId(),
                bid.getBidder().getName(),
                bid.getAmount(),
                bid.getPlacedAt()
        );
    }
}