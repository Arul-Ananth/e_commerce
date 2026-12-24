package com.ecommerce.platform.modules.checkout.payment.stripe;

import com.ecommerce.platform.modules.checkout.payment.core.PaymentLineItem;

import java.util.List;

public interface StripeCheckoutGateway {
    StripeCheckoutSession createHostedCheckoutSession(Long orderId,
                                                      String currency,
                                                      List<PaymentLineItem> lineItems,
                                                      String idempotencyKey);
}
