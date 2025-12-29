package com.bsharan.order_service.controllers;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;

import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bsharan.order_service.dtos.BuyRequest;
import com.bsharan.order_service.entities.Order;
import com.bsharan.order_service.enums.InventoryResult;
import com.bsharan.order_service.repositories.OrderRepository;
import com.bsharan.order_service.services.InventoryService;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Slf4j
public class OrderController {

    // Each instance has: its own JVM, it's own MeterRegistry, it's own counters
    // http://localhost:9090/actuator/metrics/orders.success -> if we keep on hitting this URL in browser, NGINX will do it's actual job and all these request will be sent to different instances in RR fashion.

    private final InventoryService inventoryService;
    private final OrderRepository orderRepository;
    private final MeterRegistry meterRegistry;

    private Counter successCounter;
    private Counter soldOutCounter;
    private Counter alreadyPurchasedCounter;
    private Counter failedCounter;

    private final String hostname = getHostName();

    @PostConstruct
    void initMetrics() {
        this.successCounter = meterRegistry.counter("orders.success");
        this.soldOutCounter = meterRegistry.counter("orders.sold_out");
        this.alreadyPurchasedCounter = meterRegistry.counter("orders.already_purchased");
        this.failedCounter = meterRegistry.counter("orders.failed");
    }

    // Lua Scripts Based
    @PostMapping("/buy")
    public ResponseEntity<String> buy(@RequestBody BuyRequest request) {

        log.info(
                "Buy request received userId={} productId={} host={} corrId={}",
                request.getUserId(),
                request.getProductId(),
                hostname,
                MDC.get("correlationId")
        );

        InventoryResult result =
                inventoryService.reserve(
                        request.getUserId(),
                        request.getProductId()
                );

        return switch (result) {

            case SOLD_OUT -> {
                soldOutCounter.increment();
                yield ResponseEntity.status(409).body("SOLD_OUT");
            }

            case ALREADY_PURCHASED -> {
                alreadyPurchasedCounter.increment();
                yield ResponseEntity.status(409).body("ALREADY_PURCHASED");
            }

            case SUCCESS -> {
                orderRepository.save(
                        new Order(
                                null,
                                request.getUserId(),
                                request.getProductId(),
                                "CREATED",
                                Instant.now()
                        )
                );
                successCounter.increment();
                yield ResponseEntity.ok("SUCCESS");
            }

            default -> {
                failedCounter.increment();
                yield ResponseEntity.status(500).body("FAILED_TRY_AGAIN");
            }
        };
    }
    
    private static String getHostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "unknown-host";
        }
    }

    // @PostMapping("/buy")
    // public ResponseEntity<String> buy(@RequestBody BuyRequest request) {

    //     boolean firstAttempt = inventoryService.acquireUserLock(
    //             request.getUserId(),
    //             request.getProductId());

    //     if (!firstAttempt) {
    //         return ResponseEntity.status(HttpStatus.CONFLICT)
    //                 .body("ALREADY_PURCHASED");
    //     }

    //     Long remaining = inventoryService
    //             .decrementInventory(request.getProductId());

    //     if (remaining < 0) {
    //         inventoryService.incrementInventory(request.getProductId());
    //         return ResponseEntity.status(HttpStatus.CONFLICT)
    //                 .body("SOLD_OUT");
    //     }

    //     try {
    //         Order order = new Order(
    //                 null,
    //                 request.getUserId(),
    //                 request.getProductId(),
    //                 "CREATED",
    //                 Instant.now());
    //         orderRepository.save(order);
    //         return ResponseEntity.ok("SUCCESS");

    //     } catch (Exception ex) {
    //         inventoryService.incrementInventory(request.getProductId());
    //         return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
    //                 .body("FAILED_TRY_AGAIN");
    //     }
    // }
}
