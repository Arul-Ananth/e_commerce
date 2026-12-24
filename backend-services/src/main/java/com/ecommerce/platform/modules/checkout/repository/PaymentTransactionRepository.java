package com.ecommerce.platform.modules.checkout.repository;

import com.ecommerce.platform.modules.checkout.model.PaymentProvider;
import com.ecommerce.platform.modules.checkout.model.PaymentTransaction;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentTransaction p join fetch p.order o where o.id = :orderId")
    Optional<PaymentTransaction> findByOrderIdForUpdate(@Param("orderId") Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentTransaction p join fetch p.order o where p.provider = :provider and p.providerSessionId = :providerSessionId")
    Optional<PaymentTransaction> findByProviderAndProviderSessionId(@Param("provider") PaymentProvider provider,
                                                                    @Param("providerSessionId") String providerSessionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentTransaction p join fetch p.order o where p.provider = :provider and p.paymentIntentId = :paymentIntentId")
    Optional<PaymentTransaction> findByProviderAndPaymentIntentId(@Param("provider") PaymentProvider provider,
                                                                  @Param("paymentIntentId") String paymentIntentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PaymentTransaction p join fetch p.order o where p.provider = :provider and o.id = :orderId")
    Optional<PaymentTransaction> findByProviderAndOrderId(@Param("provider") PaymentProvider provider,
                                                          @Param("orderId") Long orderId);
}
