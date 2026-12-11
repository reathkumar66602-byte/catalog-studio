# Wholesale enterprise lifecycle — dry run

**Do not deploy to prod. Do not start Playwright MCP until explicitly asked.**

## Status machine

```
PLACED
  ├─ reject → REJECTED
  ├─ cancel → CANCELLED
  └─ accept (+ estimatedDispatchAt) → ACCEPTED (+ invoice email)
       ├─ cancel → CANCELLED (restock)
       └─ buyer call-confirm + receipt → PAYMENT_SUBMITTED → READY_FOR_DISPATCH
            ├─ cancel → CANCELLED (restock)
            └─ supplier courier + tracking → DISPATCHED
                 ├─ RETURN/CANCEL + refund-bank OTP → RETURN_REQUESTED
                 │    └─ buyer self-courier → RETURN_IN_TRANSIT
                 │         └─ supplier received → RETURN_RECEIVED → PRODUCT_CHECKING
                 │              └─ check PASSED → initiate refund (buyer bank shown) → REFUND_INITIATED → REFUNDED
                 └─ EXCHANGE + refund-bank OTP → EXCHANGE_REQUESTED
                      └─ buyer self-courier → EXCHANGE_IN_TRANSIT
                           └─ received → EXCHANGE_RECEIVED → EXCHANGE_CHECKING
                                └─ PASSED → EXCHANGE_ACCEPTED → EXCHANGE_READY_TO_SHIP → EXCHANGE_DISPATCHED
```

## Extra enterprise gaps covered

1. Supplier bank update requires email OTP.
2. Buyer refund bank on return requires email OTP; full details shown to supplier at refund initiate.
3. Call-supplier confirmation note before payment receipt upload.
4. Status history timeline on order cards.
5. Store return/exchange policies shown on product detail.
6. Cancel blocked after DISPATCHED (post-dispatch uses return/exchange).
7. Playwright suite `O_WHOLESALE_LIFECYCLE` + G08–G11 / H01b–H04d steps registered in `.cursor/qa-test-catalog.json`.

## Local dry-run checklist

1. Flyway `V3__order_lifecycle_enterprise.sql` applied on supplier DB.
2. Compile `supplier-service` (JDK 21).
3. Dashboard loads `/supplier/store` OTP panel when bank fields change.
4. Accept requires datetime-local estimated dispatch.
5. Buyer ACCEPTED card shows bank + payment panel.
6. After dummy receipt → READY_FOR_DISPATCH → dispatch tracking → buyer sees tracking.
7. Return OTP panel + supplier refund bank visibility.

## Playwright MCP

- Namespace: `user-playwright`
- Base: `https://www.catalogstudio.in`
- Catalog: `.cursor/qa-test-catalog.json`
- New suite: `O_WHOLESALE_LIFECYCLE`
- Safety: ask before any OTP consume / status mutation / receipt upload on prod
