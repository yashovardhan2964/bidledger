package com.yash.bidledger.service;

import com.yash.bidledger.dto.AuctionDtos.*;
import com.yash.bidledger.entity.Auction;
import com.yash.bidledger.entity.User;
import com.yash.bidledger.enums.AuctionStatus;
import com.yash.bidledger.repository.AuctionRepository;
import com.yash.bidledger.repository.BidRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuctionService {

    private final AuctionRepository auctionRepository;
    private final BidRepository bidRepository;
    @Transactional
    public void deleteAuction(Long id) {
        Auction auction = auctionRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Auction not found with id: " + id));

        if (bidRepository.existsByAuctionId(id)) {
            throw new IllegalStateException("Auction already has bids and cannot be deleted.");
        }

        auctionRepository.delete(auction);
    }

    public AuctionResponse createAuction(CreateAuctionRequest request, User creator) {
        if (!request.endTime().isAfter(request.startTime())) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }

        AuctionStatus initialStatus = request.startTime().isAfter(Instant.now())
                ? AuctionStatus.SCHEDULED
                : AuctionStatus.ACTIVE;

        Auction auction = Auction.builder()
                .itemName(request.itemName())
                .description(request.description())
                .startingPrice(request.startingPrice())
                .minIncrement(request.minIncrement())
                .startTime(request.startTime())
                .endTime(request.endTime())
                .status(initialStatus)
                .createdBy(creator)
                .build();

        auction = auctionRepository.save(auction);
        return toResponse(auction);
    }

    public AuctionResponse getAuction(Long id) {
        Auction auction = auctionRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Auction not found with id: " + id));
        return toResponse(auction);
    }

    public List<AuctionResponse> listAuctions(AuctionStatus status) {
        List<Auction> auctions = status != null
                ? auctionRepository.findByStatus(status)
                : auctionRepository.findAll();

        return auctions.stream().map(this::toResponse).toList();
    }

    private AuctionResponse toResponse(Auction a) {
        return new AuctionResponse(
                a.getId(),
                a.getItemName(),
                a.getDescription(),
                a.getStartingPrice(),
                a.getMinIncrement(),
                a.getCurrentHighestBid(),
                a.getCurrentHighestBidder() != null ? a.getCurrentHighestBidder().getName() : null,
                a.getStartTime(),
                a.getEndTime(),
                a.getStatus()
        );
    }
}