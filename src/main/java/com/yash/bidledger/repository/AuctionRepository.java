package com.yash.bidledger.repository;

import com.yash.bidledger.entity.Auction;
import com.yash.bidledger.enums.AuctionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface AuctionRepository extends JpaRepository<Auction, Long> {

    List<Auction> findByStatus(AuctionStatus status);

    List<Auction> findByStatusAndStartTimeLessThanEqual(AuctionStatus status, Instant time);

    List<Auction> findByStatusAndEndTimeLessThanEqual(AuctionStatus status, Instant time);
}
