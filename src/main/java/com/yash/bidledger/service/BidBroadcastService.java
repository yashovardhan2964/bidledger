package com.yash.bidledger.service;

import com.yash.bidledger.entity.Auction;
import com.yash.bidledger.repository.AuctionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class BidBroadcastService {

    private final SimpMessagingTemplate messagingTemplate;
    private final AuctionRepository auctionRepository;

    @Transactional(readOnly = true)
    public void broadcastNewHighestBid(Long auctionId) {
        try {
            Auction auction = auctionRepository.findById(auctionId).orElse(null);
            if (auction == null) return;

            Map<String, Object> payload = new HashMap<>();
            payload.put("auctionId", auction.getId());
            payload.put("currentHighestBid", auction.getCurrentHighestBid());
            payload.put("currentHighestBidderName",
                    auction.getCurrentHighestBidder() != null
                            ? auction.getCurrentHighestBidder().getName() : null);
            payload.put("timestamp", Instant.now().toString());

            messagingTemplate.convertAndSend(
                    "/topic/auctions/" + auctionId,
                    (Object) payload
            );
        } catch (Exception e) {
            log.warn("Broadcast failed for auction {}", auctionId, e);
        }
    }
}