package com.yash.bidledger;

import com.yash.bidledger.dto.BidDtos.PlaceBidRequest;
import com.yash.bidledger.entity.Auction;
import com.yash.bidledger.entity.User;
import com.yash.bidledger.enums.AuctionStatus;
import com.yash.bidledger.enums.Role;
import com.yash.bidledger.exception.BidTooLowException;
import com.yash.bidledger.exception.ConcurrentBidConflictException;
import com.yash.bidledger.repository.AuctionRepository;
import com.yash.bidledger.repository.BidRepository;
import com.yash.bidledger.repository.UserRepository;
import com.yash.bidledger.service.BidService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SpringBootTest
@ActiveProfiles("test")
class ConcurrentBiddingTest {

    static {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
    }
    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16")
            .withDatabaseName("bidledger_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void configureProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired private BidService bidService;
    @Autowired private AuctionRepository auctionRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BidRepository bidRepository;

    private Auction auction;
    private final List<User> bidders = new ArrayList<>();
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    @BeforeEach
    void setUp() {
        bidRepository.deleteAll();
        auctionRepository.deleteAll();
        userRepository.deleteAll();
        bidders.clear();

        User seller = userRepository.save(User.builder()
                .name("Seller")
                .email("seller@test.com")
                .passwordHash(ENCODER.encode("pw"))
                .role(Role.ADMIN)
                .build());

        auction = auctionRepository.save(Auction.builder()
                .itemName("Vintage Watch")
                .description("Test item")
                .startingPrice(new BigDecimal("100.00"))
                .minIncrement(new BigDecimal("5.00"))
                .startTime(Instant.now().minus(1, ChronoUnit.HOURS))
                .endTime(Instant.now().plus(1, ChronoUnit.HOURS))
                .status(AuctionStatus.ACTIVE)
                .createdBy(seller)
                .build());

        for (int i = 0; i < 50; i++) {
            bidders.add(userRepository.save(User.builder()
                    .name("Bidder" + i)
                    .email("bidder" + i + "@test.com")
                    .passwordHash(ENCODER.encode("pw"))
                    .role(Role.USER)
                    .build()));
        }
    }

    @Test
    void fiftyConcurrentBids_onlyOneSucceeds() throws InterruptedException {
        BigDecimal contestedAmount = new BigDecimal("150.00");
        int threadCount = bidders.size();

        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger rejections = new AtomicInteger();

        for (User bidder : bidders) {
            pool.submit(() -> {
                try {
                    startGate.await();
                    bidService.placeBid(auction.getId(), bidder,
                            new PlaceBidRequest(contestedAmount, UUID.randomUUID().toString()));
                    successes.incrementAndGet();
                } catch (BidTooLowException | ConcurrentBidConflictException expected) {
                    rejections.incrementAndGet();
                } catch (Exception unexpected) {
                    unexpected.printStackTrace();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startGate.countDown();
        boolean finished = doneLatch.await(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(finished).isTrue();
        assertThat(successes.get()).isEqualTo(1);
        assertThat(successes.get() + rejections.get()).isEqualTo(threadCount);

        Auction refreshed = auctionRepository.findById(auction.getId()).orElseThrow();
        assertThat(refreshed.getCurrentHighestBid()).isEqualByComparingTo(contestedAmount);

        long matchingBids = bidRepository.findByAuctionIdOrderByAmountDesc(auction.getId())
                .stream()
                .filter(b -> b.getAmount().compareTo(contestedAmount) == 0)
                .count();
        assertThat(matchingBids).isEqualTo(1);
    }
}