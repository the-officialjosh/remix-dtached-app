package com.dtached.dtached.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(50)
                .expireAfterWrite(60, TimeUnit.SECONDS));

        // Register specific caches with custom TTLs via registerCustomCache
        manager.registerCustomCache("publishedEvents",
                Caffeine.newBuilder()
                        .maximumSize(10)
                        .expireAfterWrite(60, TimeUnit.SECONDS)
                        .build());

        manager.registerCustomCache("leaderboard",
                Caffeine.newBuilder()
                        .maximumSize(20)
                        .expireAfterWrite(30, TimeUnit.SECONDS)
                        .build());

        manager.registerCustomCache("teams",
                Caffeine.newBuilder()
                        .maximumSize(20)
                        .expireAfterWrite(60, TimeUnit.SECONDS)
                        .build());

        manager.registerCustomCache("media",
                Caffeine.newBuilder()
                        .maximumSize(5)
                        .expireAfterWrite(5, TimeUnit.MINUTES)
                        .build());

        manager.registerCustomCache("featureFlags",
                Caffeine.newBuilder()
                        .maximumSize(5)
                        .expireAfterWrite(5, TimeUnit.MINUTES)
                        .build());

        manager.registerCustomCache("paymentTiers",
                Caffeine.newBuilder()
                        .maximumSize(5)
                        .expireAfterWrite(5, TimeUnit.MINUTES)
                        .build());

        return manager;
    }
}
