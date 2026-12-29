package com.ecommerce.platform.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class CacheConfigConditionTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(RedisCacheConfig.class, CaffeineCacheConfig.class);

    @Test
    void registersOnlyCaffeineCacheManagerWhenCacheTypeIsCaffeine() {
        contextRunner
                .withPropertyValues("spring.cache.type=caffeine")
                .run(context -> {
                    assertThat(context).hasSingleBean(CacheManager.class);
                    assertThat(context.getBean(CacheManager.class)).isInstanceOf(CaffeineCacheManager.class);
                    assertThat(context).doesNotHaveBean(RedisCacheConfig.class);
                    assertThat(context).hasSingleBean(CaffeineCacheConfig.class);
                });
    }

    @Test
    void registersOnlyRedisCacheManagerWhenCacheTypeIsRedis() {
        contextRunner
                .withPropertyValues("spring.cache.type=redis")
                .withBean(RedisConnectionFactory.class, () -> mock(RedisConnectionFactory.class))
                .run(context -> {
                    assertThat(context).hasSingleBean(CacheManager.class);
                    assertThat(context.getBean(CacheManager.class)).isInstanceOf(RedisCacheManager.class);
                    assertThat(context).hasSingleBean(RedisCacheConfig.class);
                    assertThat(context).doesNotHaveBean(CaffeineCacheConfig.class);
                });
    }

    @Test
    void failsFastWhenRedisSelectedWithoutConnectionFactory() {
        contextRunner
                .withPropertyValues("spring.cache.type=redis")
                .run(context -> assertThat(context).hasFailed());
    }
}
