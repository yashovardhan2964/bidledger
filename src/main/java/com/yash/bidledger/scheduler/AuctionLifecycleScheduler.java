package com.yash.bidledger.scheduler;

import com.yash.bidledger.entity.Auction;
import com.yash.bidledger.enums.AuctionStatus;
import com.yash.bidledger.repository.AuctionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuctionLifecycleScheduler {

    private final AuctionRepository auctionRepository;

    @Scheduled(fixedRateString = "${auction.lifecycle.scan-rate-ms}")
    public void activateDueAuctions() {
        Instant now = Instant.now();
        List<Auction> due = auctionRepository.findByStatusAndStartTimeLessThanEqual(AuctionStatus.SCHEDULED, now);

        for (Auction auction : due) {
            transitionStatus(auction.getId(), AuctionStatus.ACTIVE);
        }
    }

    @Scheduled(fixedRateString = "${auction.lifecycle.scan-rate-ms}")
    public void closeExpiredAuctions() {
        Instant now = Instant.now();
        List<Auction> due = auctionRepository.findByStatusAndEndTimeLessThanEqual(AuctionStatus.ACTIVE, now);

        for (Auction auction : due) {
            transitionStatus(auction.getId(), AuctionStatus.CLOSED);
        }
    }

    @Transactional
    protected void transitionStatus(Long auctionId, AuctionStatus newStatus) {
        try {
            Auction auction = auctionRepository.findById(auctionId).orElse(null);
            if (auction == null) return;

            auction.setStatus(newStatus);
            auctionRepository.save(auction);
            log.info("Auction {} transitioned to {}", auctionId, newStatus);

        } catch (OptimisticLockingFailureException e) {
            log.debug("Auction {} was already transitioned by another process, skipping.", auctionId);
        }
    }
}