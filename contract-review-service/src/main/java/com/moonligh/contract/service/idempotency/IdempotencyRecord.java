package com.moonligh.contract.service.idempotency;

/** 幂等记录值对象。 */
public record IdempotencyRecord(
        String scope,
        String requestDigest,
        String responseJson,
        boolean complete
) {
}
