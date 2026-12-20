-- Cashfree payment_session_id values can exceed 120 characters.
ALTER TABLE store_seat_payments
    ALTER COLUMN payment_session_id TYPE VARCHAR(255);
