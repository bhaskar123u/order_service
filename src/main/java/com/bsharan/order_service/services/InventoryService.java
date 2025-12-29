package com.bsharan.order_service.services;

import java.util.List;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import com.bsharan.order_service.enums.InventoryResult;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class InventoryService {

    private final StringRedisTemplate redisTemplate;

    // inline lua script
    private static final String LUA_SCRIPT = """
        local stock = tonumber(redis.call("GET", KEYS[1]))
        if not stock or stock <= 0 then
          return -1
        end
        if redis.call("SETNX", KEYS[2], "1") == 0 then
          return -2
        end
        redis.call("DECR", KEYS[1])
        return 1
        """;

    private final RedisScript<Long> script =
            RedisScript.of(LUA_SCRIPT, Long.class);

    public InventoryResult reserve(Long userId, String productId) {

        String inventoryKey = "inventory:" + productId;
        String lockKey = "order:lock:" + productId + ":" + userId;

        long start = System.currentTimeMillis();

        Long result;
        try {
            result = redisTemplate.execute(
                    script,
                    List.of(inventoryKey, lockKey)
            );
        } catch (Exception ex) {
            log.error(
                "Redis Lua execution failed userId={} product={}",
                userId, productId, ex
            );
            return InventoryResult.ERROR;
        } finally {
            long duration = System.currentTimeMillis() - start;
            log.info(
                "Redis Lua reserve executed in {} ms product={}",
                duration, productId
            );
        }

        if (result == null) {
            log.error(
                "Redis Lua returned null userId={} product={}",
                userId, productId
            );
            return InventoryResult.ERROR;
        }

        InventoryResult decision = switch (result.intValue()) {
            case 1 -> InventoryResult.SUCCESS;
            case -1 -> InventoryResult.SOLD_OUT;
            case -2 -> InventoryResult.ALREADY_PURCHASED;
            default -> InventoryResult.ERROR;
        };

        log.info(
            "Inventory decision={} userId={} product={}",
            decision, userId, productId
        );

        return decision;
    }
}

// Inventory service without using LUA scripts
// @Service
// @AllArgsConstructor
// @Slf4j
// public class InventoryService {

//     private final StringRedisTemplate redisTemplate;

//     public boolean acquireUserLock(Long userId, String productId) {
//         String key = "order:lock:" + productId + ":" + userId;
//         Boolean success = redisTemplate.opsForValue()
//                 .setIfAbsent(key, "1");
//         return Boolean.TRUE.equals(success);
//     }

//         public Long decrementInventory(String productId) {
//                 long start = System.currentTimeMillis();
//                 try {
//                     return redisTemplate.opsForValue()
//                             .decrement("inventory:" + productId);
//                 } finally {
//                     log.info("Redis DECR inventory:{} took {} ms",
//                             productId,
//                             System.currentTimeMillis() - start);
//                 }
//         }

//         public void incrementInventory(String productId) {
//                 long start = System.currentTimeMillis();
//                 try {
//                     redisTemplate.opsForValue()
//                             .increment("inventory:" + productId);
//                 } finally {
//                     log.warn("Redis INCR inventory:{} took {} ms",
//                             productId,
//                             System.currentTimeMillis() - start);
//                 }
//         }
// }
