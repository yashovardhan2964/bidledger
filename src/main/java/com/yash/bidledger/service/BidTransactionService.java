package com.yash.bidledger.service;

import com.yash.bidledger.dto.BidDtos.PlaceBidRequest;
import com.yash.bidledger.entity.Auction;
import com.yash.bidledger.entity.Bid;
import com.yash.bidledger.entity.User;
import com.yash.bidledger.enums.AuctionStatus;
import com.yash.bidledger.exception.AuctionNotActiveException;
import com.yash.bidledger.exception.BidTooLowException;
import com.yash.bidledger.exception.SelfOutbidException;
import com.yash.bidledger.repository.AuctionRepository;
import com.yash.bidledger.repository.BidRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
public class BidTransactionService {

    private final AuctionRepository auctionRepository;
    private final BidRepository bidRepository;

    @Transactional
    public Bid attemptBid(Long auctionId, User bidder, PlaceBidRequest request) {
        Auction auction = auctionRepository.findById(auctionId)
                .orElseThrow(() -> new NoSuchElementException("Auction not found: " + auctionId));

        validateAuctionIsActive(auction);
        validateBidAmount(auction, request.amount());
        validateNotSelfOutbid(auction, bidder);

        auction.setCurrentHighestBid(request.amount());
        auction.setCurrentHighestBidder(bidder);
        auctionRepository.save(auction);

        Bid bid = Bid.builder()
                .auction(auction)
                .bidder(bidder)
                .amount(request.amount())
                .idempotencyKey(request.idempotencyKey())
                .build();

        return bidRepository.save(bid);
    }

    private void validateAuctionIsActive(Auction auction) {
        Instant now = Instant.now();
        if (auction.getStatus() != AuctionStatus.ACTIVE
                || now.isBefore(auction.getStartTime())
                || now.isAfter(auction.getEndTime())) {
            throw new AuctionNotActiveException("This auction is not currently accepting bids.");
        }
    }

    private void validateBidAmount(Auction auction, BigDecimal amount) {
        BigDecimal minAcceptable = auction.getCurrentHighestBid() != null
                ? auction.getCurrentHighestBid().add(auction.getMinIncrement())
                : auction.getStartingPrice();

        if (amount.compareTo(minAcceptable) < 0) {
            throw new BidTooLowException("Bid must be at least " + minAcceptable);
        }
    }

    private void validateNotSelfOutbid(Auction auction, User bidder) {
        if (auction.getCurrentHighestBidder() != null
                && auction.getCurrentHighestBidder().getId().equals(bidder.getId())) {
            throw new SelfOutbidException("You are already the highest bidder.");
        }
    }
}