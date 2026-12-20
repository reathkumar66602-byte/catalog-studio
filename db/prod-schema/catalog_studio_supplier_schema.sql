--
-- PostgreSQL database dump
--

\restrict QTUR5edrihqwAopgRuTaQ14zcumKyEwahe2E5S1VOh6Pn3hnE5cThVUEOR2SDBi

-- Dumped from database version 16.16 (Debian 16.16-1.pgdg13+1)
-- Dumped by pg_dump version 16.16 (Debian 16.16-1.pgdg13+1)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Name: dblink; Type: EXTENSION; Schema: -; Owner: -
--

CREATE EXTENSION IF NOT EXISTS dblink WITH SCHEMA public;


--
-- Name: EXTENSION dblink; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON EXTENSION dblink IS 'connect to other PostgreSQL databases from within a database';


--
-- Name: pg_trgm; Type: EXTENSION; Schema: -; Owner: -
--

CREATE EXTENSION IF NOT EXISTS pg_trgm WITH SCHEMA public;


--
-- Name: EXTENSION pg_trgm; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON EXTENSION pg_trgm IS 'text similarity measurement and index searching based on trigrams';


--
-- Name: pgcrypto; Type: EXTENSION; Schema: -; Owner: -
--

CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA public;


--
-- Name: EXTENSION pgcrypto; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON EXTENSION pgcrypto IS 'cryptographic functions';


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: flyway_schema_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.flyway_schema_history (
    installed_rank integer NOT NULL,
    version character varying(50),
    description character varying(200) NOT NULL,
    type character varying(20) NOT NULL,
    script character varying(1000) NOT NULL,
    checksum integer,
    installed_by character varying(100) NOT NULL,
    installed_on timestamp without time zone DEFAULT now() NOT NULL,
    execution_time integer NOT NULL,
    success boolean NOT NULL
);


--
-- Name: goods_receipt_items; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.goods_receipt_items (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    receipt_id bigint NOT NULL,
    order_item_id bigint NOT NULL,
    sku character varying(120),
    product_title character varying(255) NOT NULL,
    ordered_qty integer NOT NULL,
    received_qty integer NOT NULL,
    missing_qty integer NOT NULL,
    damaged_qty integer NOT NULL,
    rejected_qty integer NOT NULL,
    accepted_qty integer NOT NULL,
    CONSTRAINT chk_goods_receipt_items_nonneg CHECK (((ordered_qty > 0) AND (received_qty >= 0) AND (missing_qty >= 0) AND (damaged_qty >= 0) AND (rejected_qty >= 0) AND (accepted_qty >= 0) AND (received_qty <= ordered_qty) AND ((damaged_qty + rejected_qty) <= received_qty) AND (missing_qty = (ordered_qty - received_qty)) AND (accepted_qty = ((received_qty - damaged_qty) - rejected_qty))))
);


--
-- Name: goods_receipt_items_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.goods_receipt_items_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: goods_receipt_items_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.goods_receipt_items_id_seq OWNED BY public.goods_receipt_items.id;


--
-- Name: goods_receipts; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.goods_receipts (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    order_id bigint NOT NULL,
    buyer_user_id bigint NOT NULL,
    status character varying(32) DEFAULT 'PENDING'::character varying NOT NULL,
    note text,
    last_error text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    confirmed_at timestamp with time zone,
    CONSTRAINT chk_goods_receipts_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'CONFIRMED'::character varying, 'FAILED'::character varying])::text[])))
);


--
-- Name: goods_receipts_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.goods_receipts_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: goods_receipts_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.goods_receipts_id_seq OWNED BY public.goods_receipts.id;


--
-- Name: wholesale_categories; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_categories (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    name character varying(120) NOT NULL,
    slug character varying(140) NOT NULL,
    sort_order integer DEFAULT 0 NOT NULL,
    status character varying(32) DEFAULT 'ACTIVE'::character varying NOT NULL,
    product_count integer DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_wholesale_categories_count CHECK ((product_count >= 0)),
    CONSTRAINT chk_wholesale_categories_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])))
);


--
-- Name: wholesale_categories_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_categories_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_categories_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_categories_id_seq OWNED BY public.wholesale_categories.id;


--
-- Name: wholesale_coupon_redemptions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_coupon_redemptions (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    order_id bigint NOT NULL,
    coupon_id bigint,
    discount_amount numeric(14,2) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    buyer_user_id bigint,
    coupon_source character varying(24) DEFAULT 'SUPPLIER_STORE'::character varying NOT NULL,
    coupon_code character varying(40)
);


--
-- Name: wholesale_coupon_redemptions_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_coupon_redemptions_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_coupon_redemptions_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_coupon_redemptions_id_seq OWNED BY public.wholesale_coupon_redemptions.id;


--
-- Name: wholesale_coupons; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_coupons (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    store_id bigint NOT NULL,
    code character varying(40) NOT NULL,
    discount_type character varying(16) NOT NULL,
    discount_value numeric(14,2) NOT NULL,
    min_order numeric(14,2) DEFAULT 0 NOT NULL,
    max_discount numeric(14,2),
    starts_at timestamp with time zone,
    ends_at timestamp with time zone,
    usage_limit integer,
    used_count integer DEFAULT 0 NOT NULL,
    active boolean DEFAULT true NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    approval_status character varying(24) DEFAULT 'PENDING_APPROVAL'::character varying NOT NULL,
    reviewed_by_user_id bigint,
    reviewed_at timestamp with time zone,
    rejection_reason character varying(500),
    one_time_per_buyer boolean DEFAULT true NOT NULL,
    CONSTRAINT chk_wholesale_coupons_type CHECK (((discount_type)::text = ANY ((ARRAY['PERCENT'::character varying, 'FIXED'::character varying])::text[]))),
    CONSTRAINT chk_wholesale_coupons_value CHECK ((discount_value > (0)::numeric))
);


--
-- Name: wholesale_coupons_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_coupons_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_coupons_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_coupons_id_seq OWNED BY public.wholesale_coupons.id;


--
-- Name: wholesale_order_items; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_order_items (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    order_id bigint NOT NULL,
    variant_id bigint NOT NULL,
    product_id bigint NOT NULL,
    product_title character varying(255) NOT NULL,
    color_label character varying(80),
    size_label character varying(40),
    sku character varying(120),
    hsn_sac character varying(16),
    unit_price numeric(12,2) NOT NULL,
    accepted_unit_price numeric(12,2),
    quantity integer NOT NULL,
    line_total numeric(14,2) NOT NULL,
    CONSTRAINT chk_wholesale_order_items_qty CHECK ((quantity > 0))
);


--
-- Name: wholesale_order_items_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_order_items_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_order_items_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_order_items_id_seq OWNED BY public.wholesale_order_items.id;


--
-- Name: wholesale_order_status_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_order_status_history (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    order_id bigint NOT NULL,
    from_status character varying(40),
    to_status character varying(40) NOT NULL,
    actor_user_id bigint,
    actor_role character varying(20),
    note text,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: wholesale_order_status_history_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_order_status_history_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_order_status_history_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_order_status_history_id_seq OWNED BY public.wholesale_order_status_history.id;


--
-- Name: wholesale_orders; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_orders (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    order_number character varying(40) NOT NULL,
    buyer_user_id bigint,
    store_id bigint NOT NULL,
    status character varying(40) DEFAULT 'PLACED'::character varying NOT NULL,
    source character varying(16) DEFAULT 'ONLINE'::character varying NOT NULL,
    buyer_note text,
    supplier_note text,
    subtotal numeric(14,2) DEFAULT 0 NOT NULL,
    accepted_total numeric(14,2),
    discount_amount numeric(14,2) DEFAULT 0 NOT NULL,
    taxable_amount numeric(14,2),
    cgst_amount numeric(14,2) DEFAULT 0 NOT NULL,
    sgst_amount numeric(14,2) DEFAULT 0 NOT NULL,
    gst_percent numeric(5,2),
    grand_total numeric(14,2),
    coupon_code character varying(40),
    buyer_name character varying(160),
    buyer_email character varying(255),
    buyer_mobile character varying(20),
    buyer_mobile_updated_at timestamp with time zone,
    buyer_gstin character varying(20),
    buyer_address character varying(500),
    bill_pdf_url character varying(500),
    bill_pdf_storage_key character varying(255),
    bill_emailed_at timestamp with time zone,
    paid_at timestamp with time zone,
    currency character varying(3) DEFAULT 'INR'::character varying NOT NULL,
    placed_at timestamp with time zone DEFAULT now() NOT NULL,
    accepted_at timestamp with time zone,
    rejected_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    estimated_dispatch_at timestamp with time zone,
    payment_confirmation_note text,
    payment_receipt_url character varying(500),
    payment_receipt_storage_key character varying(255),
    payment_submitted_at timestamp with time zone,
    courier_name character varying(120),
    courier_tracking_number character varying(120),
    courier_tracking_url character varying(500),
    dispatched_at timestamp with time zone,
    return_type character varying(20),
    return_reason text,
    return_courier_name character varying(120),
    return_tracking_number character varying(120),
    return_tracking_url character varying(500),
    return_shipped_at timestamp with time zone,
    return_received_at timestamp with time zone,
    product_check_result character varying(20),
    product_check_note text,
    product_checked_at timestamp with time zone,
    refund_initiated_at timestamp with time zone,
    refunded_at timestamp with time zone,
    refund_note text,
    buyer_refund_bank_account_name character varying(160),
    buyer_refund_bank_account_number character varying(40),
    buyer_refund_bank_name character varying(120),
    buyer_refund_bank_ifsc character varying(20),
    buyer_refund_bank_branch character varying(120),
    buyer_refund_bank_verified_at timestamp with time zone,
    exchange_courier_name character varying(120),
    exchange_tracking_number character varying(120),
    exchange_tracking_url character varying(500),
    exchange_dispatched_at timestamp with time zone,
    igst_amount numeric(14,2) DEFAULT 0.00 NOT NULL,
    supply_type character varying(16) DEFAULT 'INTRA_STATE'::character varying NOT NULL,
    CONSTRAINT chk_wholesale_orders_check_result CHECK (((product_check_result IS NULL) OR ((product_check_result)::text = ANY ((ARRAY['PASSED'::character varying, 'FAILED'::character varying])::text[])))),
    CONSTRAINT chk_wholesale_orders_return_type CHECK (((return_type IS NULL) OR ((return_type)::text = ANY ((ARRAY['RETURN'::character varying, 'EXCHANGE'::character varying, 'CANCEL'::character varying])::text[])))),
    CONSTRAINT chk_wholesale_orders_source CHECK (((source)::text = ANY ((ARRAY['ONLINE'::character varying, 'MANUAL'::character varying])::text[]))),
    CONSTRAINT chk_wholesale_orders_status CHECK (((status)::text = ANY ((ARRAY['PLACED'::character varying, 'ACCEPTED'::character varying, 'REJECTED'::character varying, 'CANCELLED'::character varying, 'PAYMENT_SUBMITTED'::character varying, 'READY_FOR_DISPATCH'::character varying, 'DISPATCHED'::character varying, 'RETURN_REQUESTED'::character varying, 'RETURN_IN_TRANSIT'::character varying, 'RETURN_RECEIVED'::character varying, 'PRODUCT_CHECKING'::character varying, 'REFUND_INITIATED'::character varying, 'REFUNDED'::character varying, 'EXCHANGE_REQUESTED'::character varying, 'EXCHANGE_IN_TRANSIT'::character varying, 'EXCHANGE_RECEIVED'::character varying, 'EXCHANGE_CHECKING'::character varying, 'EXCHANGE_ACCEPTED'::character varying, 'EXCHANGE_READY_TO_SHIP'::character varying, 'EXCHANGE_DISPATCHED'::character varying, 'FULFILLED'::character varying])::text[])))
);


--
-- Name: wholesale_orders_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_orders_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_orders_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_orders_id_seq OWNED BY public.wholesale_orders.id;


--
-- Name: wholesale_otp_challenges; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_otp_challenges (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    purpose character varying(40) NOT NULL,
    principal_type character varying(20) NOT NULL,
    principal_id bigint NOT NULL,
    email character varying(255) NOT NULL,
    code_hash character varying(128) NOT NULL,
    payload_hash character varying(128),
    order_id bigint,
    store_id bigint,
    attempts integer DEFAULT 0 NOT NULL,
    max_attempts integer DEFAULT 5 NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    consumed_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_wholesale_otp_principal CHECK (((principal_type)::text = 'USER'::text)),
    CONSTRAINT chk_wholesale_otp_purpose CHECK (((purpose)::text = ANY ((ARRAY['SUPPLIER_BANK_UPDATE'::character varying, 'BUYER_REFUND_BANK'::character varying])::text[])))
);


--
-- Name: wholesale_otp_challenges_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_otp_challenges_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_otp_challenges_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_otp_challenges_id_seq OWNED BY public.wholesale_otp_challenges.id;


--
-- Name: wholesale_parties; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_parties (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    store_id bigint NOT NULL,
    name character varying(160) NOT NULL,
    phone character varying(20),
    email character varying(255),
    gstin character varying(20),
    address character varying(500),
    opening_balance numeric(14,2) DEFAULT 0.00 NOT NULL,
    current_balance numeric(14,2) DEFAULT 0.00 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: wholesale_parties_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_parties_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_parties_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_parties_id_seq OWNED BY public.wholesale_parties.id;


--
-- Name: wholesale_party_entries; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_party_entries (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    store_id bigint NOT NULL,
    party_id bigint NOT NULL,
    entry_type character varying(24) NOT NULL,
    amount numeric(14,2) NOT NULL,
    balance_after numeric(14,2) NOT NULL,
    payment_mode character varying(24),
    reference_id character varying(80),
    note character varying(500),
    actor_user_id bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_party_entry_amount CHECK ((amount >= (0)::numeric)),
    CONSTRAINT chk_party_entry_type CHECK (((entry_type)::text = ANY ((ARRAY['OPENING'::character varying, 'DEBIT_BILL'::character varying, 'CREDIT_PAYMENT'::character varying, 'CREDIT_NOTE'::character varying])::text[])))
);


--
-- Name: wholesale_party_entries_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_party_entries_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_party_entries_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_party_entries_id_seq OWNED BY public.wholesale_party_entries.id;


--
-- Name: wholesale_product_images; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_product_images (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    product_id bigint NOT NULL,
    storage_key character varying(255) NOT NULL,
    public_url text NOT NULL,
    sort_order integer DEFAULT 0 NOT NULL,
    color_label character varying(80),
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: wholesale_product_images_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_product_images_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_product_images_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_product_images_id_seq OWNED BY public.wholesale_product_images.id;


--
-- Name: wholesale_products; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_products (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    store_id bigint NOT NULL,
    category_id bigint NOT NULL,
    title character varying(255) NOT NULL,
    slug character varying(300) NOT NULL,
    product_code character varying(60) NOT NULL,
    description text,
    details_text text,
    mrp numeric(12,2),
    status character varying(32) DEFAULT 'DRAFT'::character varying NOT NULL,
    booked_count integer DEFAULT 0 NOT NULL,
    min_price numeric(12,2),
    max_price numeric(12,2),
    total_stock integer DEFAULT 0 NOT NULL,
    primary_image_url text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    hsn_code character varying(16),
    CONSTRAINT chk_wholesale_products_booked CHECK ((booked_count >= 0)),
    CONSTRAINT chk_wholesale_products_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'ACTIVE'::character varying, 'ARCHIVED'::character varying])::text[]))),
    CONSTRAINT chk_wholesale_products_stock CHECK ((total_stock >= 0))
);


--
-- Name: wholesale_products_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_products_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_products_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_products_id_seq OWNED BY public.wholesale_products.id;


--
-- Name: wholesale_stock_movements; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_stock_movements (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    store_id bigint NOT NULL,
    product_id bigint NOT NULL,
    variant_id bigint NOT NULL,
    movement_type character varying(32) NOT NULL,
    qty_delta integer NOT NULL,
    on_hand_after integer NOT NULL,
    reserved_after integer NOT NULL,
    reference_type character varying(32),
    reference_id character varying(80),
    note character varying(500),
    actor_user_id bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_stock_mov_type CHECK (((movement_type)::text = ANY ((ARRAY['OPENING'::character varying, 'MANUAL_ADJUST'::character varying, 'ONLINE_RESERVE'::character varying, 'ONLINE_RELEASE'::character varying, 'ONLINE_SALE'::character varying, 'OFFLINE_BILL'::character varying, 'RESTOCK_CANCEL'::character varying, 'INWARD_GRN'::character varying])::text[])))
);


--
-- Name: wholesale_stock_movements_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_stock_movements_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_stock_movements_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_stock_movements_id_seq OWNED BY public.wholesale_stock_movements.id;


--
-- Name: wholesale_store_categories; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_store_categories (
    store_id bigint NOT NULL,
    category_id bigint NOT NULL
);


--
-- Name: wholesale_store_members; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_store_members (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    store_id bigint NOT NULL,
    user_id bigint NOT NULL,
    role character varying(32) NOT NULL,
    status character varying(32) DEFAULT 'INVITED'::character varying NOT NULL,
    invited_by bigint,
    invited_at timestamp with time zone DEFAULT now() NOT NULL,
    activated_at timestamp with time zone,
    disabled_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_wholesale_store_members_role CHECK (((role)::text = ANY ((ARRAY['OWNER'::character varying, 'MANAGER'::character varying, 'BILLING'::character varying, 'INVENTORY'::character varying])::text[]))),
    CONSTRAINT chk_wholesale_store_members_status CHECK (((status)::text = ANY ((ARRAY['INVITED'::character varying, 'ACTIVE'::character varying, 'DISABLED'::character varying])::text[])))
);


--
-- Name: wholesale_store_members_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_store_members_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_store_members_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_store_members_id_seq OWNED BY public.wholesale_store_members.id;


--
-- Name: wholesale_store_seat_requests; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_store_seat_requests (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    store_id bigint NOT NULL,
    requested_by bigint NOT NULL,
    extra_seats integer NOT NULL,
    note character varying(1000),
    status character varying(32) DEFAULT 'PENDING'::character varying NOT NULL,
    admin_note character varying(1000),
    amount_inr numeric(12,2),
    payment_order_id character varying(80),
    payment_expires_at timestamp with time zone,
    contacted_at timestamp with time zone,
    paid_at timestamp with time zone,
    fulfilled_at timestamp with time zone,
    reviewed_by bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_wholesale_store_seat_requests_extra CHECK (((extra_seats >= 1) AND (extra_seats <= 50))),
    CONSTRAINT chk_wholesale_store_seat_requests_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'CONTACTED'::character varying, 'PAYMENT_SENT'::character varying, 'PAID'::character varying, 'FULFILLED'::character varying, 'REJECTED'::character varying, 'EXPIRED'::character varying])::text[])))
);


--
-- Name: wholesale_store_seat_requests_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_store_seat_requests_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_store_seat_requests_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_store_seat_requests_id_seq OWNED BY public.wholesale_store_seat_requests.id;


--
-- Name: wholesale_stores; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_stores (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    owner_user_id bigint NOT NULL,
    store_name character varying(160) NOT NULL,
    slug character varying(180) NOT NULL,
    gstin character varying(15) NOT NULL,
    gst_legal_name character varying(255),
    gst_verified_at timestamp with time zone,
    gst_verification_status character varying(32) DEFAULT 'PENDING'::character varying NOT NULL,
    description text,
    city character varying(120),
    state character varying(120),
    address_line character varying(500),
    pincode character varying(12),
    pan character varying(20),
    phone character varying(20),
    email character varying(255),
    bank_account_name character varying(160),
    bank_account_number character varying(40),
    bank_name character varying(120),
    bank_ifsc character varying(20),
    bank_branch character varying(120),
    invoice_terms text,
    gst_percent numeric(5,2) DEFAULT 18.00 NOT NULL,
    status character varying(32) DEFAULT 'DRAFT'::character varying NOT NULL,
    product_count integer DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    return_policy_title character varying(160),
    return_policy_description text,
    exchange_policy_title character varying(160),
    exchange_policy_description text,
    deletion_requested_at timestamp with time zone,
    deletion_visible_until timestamp with time zone,
    purge_after timestamp with time zone,
    deletion_revoked_at timestamp with time zone,
    staff_seat_limit integer DEFAULT 3 NOT NULL,
    CONSTRAINT chk_wholesale_stores_count CHECK ((product_count >= 0)),
    CONSTRAINT chk_wholesale_stores_gst_status CHECK (((gst_verification_status)::text = ANY ((ARRAY['PENDING'::character varying, 'VERIFIED'::character varying, 'FAILED'::character varying])::text[]))),
    CONSTRAINT chk_wholesale_stores_staff_seat_limit CHECK (((staff_seat_limit >= 1) AND (staff_seat_limit <= 200))),
    CONSTRAINT chk_wholesale_stores_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'ACTIVE'::character varying, 'SUSPENDED'::character varying, 'CLOSING'::character varying, 'PENDING_PURGE'::character varying])::text[])))
);


--
-- Name: wholesale_stores_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_stores_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_stores_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_stores_id_seq OWNED BY public.wholesale_stores.id;


--
-- Name: wholesale_variants; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.wholesale_variants (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    product_id bigint NOT NULL,
    sku character varying(120) NOT NULL,
    color_label character varying(80) DEFAULT 'Default'::character varying NOT NULL,
    size_label character varying(40) DEFAULT 'Free'::character varying NOT NULL,
    color_hex character varying(9),
    price numeric(12,2) NOT NULL,
    mrp numeric(12,2),
    on_hand integer DEFAULT 0 NOT NULL,
    reserved integer DEFAULT 0 NOT NULL,
    version integer DEFAULT 0 NOT NULL,
    status character varying(32) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_wholesale_variants_on_hand CHECK ((on_hand >= 0)),
    CONSTRAINT chk_wholesale_variants_price CHECK ((price >= (0)::numeric)),
    CONSTRAINT chk_wholesale_variants_reserved CHECK (((reserved >= 0) AND (reserved <= on_hand))),
    CONSTRAINT chk_wholesale_variants_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])))
);


--
-- Name: wholesale_variants_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.wholesale_variants_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: wholesale_variants_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.wholesale_variants_id_seq OWNED BY public.wholesale_variants.id;


--
-- Name: goods_receipt_items id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.goods_receipt_items ALTER COLUMN id SET DEFAULT nextval('public.goods_receipt_items_id_seq'::regclass);


--
-- Name: goods_receipts id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.goods_receipts ALTER COLUMN id SET DEFAULT nextval('public.goods_receipts_id_seq'::regclass);


--
-- Name: wholesale_categories id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_categories ALTER COLUMN id SET DEFAULT nextval('public.wholesale_categories_id_seq'::regclass);


--
-- Name: wholesale_coupon_redemptions id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_coupon_redemptions ALTER COLUMN id SET DEFAULT nextval('public.wholesale_coupon_redemptions_id_seq'::regclass);


--
-- Name: wholesale_coupons id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_coupons ALTER COLUMN id SET DEFAULT nextval('public.wholesale_coupons_id_seq'::regclass);


--
-- Name: wholesale_order_items id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_order_items ALTER COLUMN id SET DEFAULT nextval('public.wholesale_order_items_id_seq'::regclass);


--
-- Name: wholesale_order_status_history id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_order_status_history ALTER COLUMN id SET DEFAULT nextval('public.wholesale_order_status_history_id_seq'::regclass);


--
-- Name: wholesale_orders id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_orders ALTER COLUMN id SET DEFAULT nextval('public.wholesale_orders_id_seq'::regclass);


--
-- Name: wholesale_otp_challenges id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_otp_challenges ALTER COLUMN id SET DEFAULT nextval('public.wholesale_otp_challenges_id_seq'::regclass);


--
-- Name: wholesale_parties id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_parties ALTER COLUMN id SET DEFAULT nextval('public.wholesale_parties_id_seq'::regclass);


--
-- Name: wholesale_party_entries id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_party_entries ALTER COLUMN id SET DEFAULT nextval('public.wholesale_party_entries_id_seq'::regclass);


--
-- Name: wholesale_product_images id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_product_images ALTER COLUMN id SET DEFAULT nextval('public.wholesale_product_images_id_seq'::regclass);


--
-- Name: wholesale_products id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_products ALTER COLUMN id SET DEFAULT nextval('public.wholesale_products_id_seq'::regclass);


--
-- Name: wholesale_stock_movements id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_stock_movements ALTER COLUMN id SET DEFAULT nextval('public.wholesale_stock_movements_id_seq'::regclass);


--
-- Name: wholesale_store_members id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_members ALTER COLUMN id SET DEFAULT nextval('public.wholesale_store_members_id_seq'::regclass);


--
-- Name: wholesale_store_seat_requests id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_seat_requests ALTER COLUMN id SET DEFAULT nextval('public.wholesale_store_seat_requests_id_seq'::regclass);


--
-- Name: wholesale_stores id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_stores ALTER COLUMN id SET DEFAULT nextval('public.wholesale_stores_id_seq'::regclass);


--
-- Name: wholesale_variants id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_variants ALTER COLUMN id SET DEFAULT nextval('public.wholesale_variants_id_seq'::regclass);


--
-- Name: flyway_schema_history flyway_schema_history_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.flyway_schema_history
    ADD CONSTRAINT flyway_schema_history_pk PRIMARY KEY (installed_rank);


--
-- Name: goods_receipt_items goods_receipt_items_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.goods_receipt_items
    ADD CONSTRAINT goods_receipt_items_pkey PRIMARY KEY (id);


--
-- Name: goods_receipt_items goods_receipt_items_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.goods_receipt_items
    ADD CONSTRAINT goods_receipt_items_uuid_key UNIQUE (uuid);


--
-- Name: goods_receipts goods_receipts_order_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.goods_receipts
    ADD CONSTRAINT goods_receipts_order_id_key UNIQUE (order_id);


--
-- Name: goods_receipts goods_receipts_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.goods_receipts
    ADD CONSTRAINT goods_receipts_pkey PRIMARY KEY (id);


--
-- Name: goods_receipts goods_receipts_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.goods_receipts
    ADD CONSTRAINT goods_receipts_uuid_key UNIQUE (uuid);


--
-- Name: goods_receipt_items uq_goods_receipt_items_line; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.goods_receipt_items
    ADD CONSTRAINT uq_goods_receipt_items_line UNIQUE (receipt_id, order_item_id);


--
-- Name: wholesale_coupons uq_wholesale_coupons_store_code; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_coupons
    ADD CONSTRAINT uq_wholesale_coupons_store_code UNIQUE (store_id, code);


--
-- Name: wholesale_products uq_wholesale_products_store_code; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_products
    ADD CONSTRAINT uq_wholesale_products_store_code UNIQUE (store_id, product_code);


--
-- Name: wholesale_store_members uq_wholesale_store_members_store_user; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_members
    ADD CONSTRAINT uq_wholesale_store_members_store_user UNIQUE (store_id, user_id);


--
-- Name: wholesale_variants uq_wholesale_variants_product_sku; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_variants
    ADD CONSTRAINT uq_wholesale_variants_product_sku UNIQUE (product_id, sku);


--
-- Name: wholesale_categories wholesale_categories_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_categories
    ADD CONSTRAINT wholesale_categories_pkey PRIMARY KEY (id);


--
-- Name: wholesale_categories wholesale_categories_slug_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_categories
    ADD CONSTRAINT wholesale_categories_slug_key UNIQUE (slug);


--
-- Name: wholesale_categories wholesale_categories_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_categories
    ADD CONSTRAINT wholesale_categories_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_coupon_redemptions wholesale_coupon_redemptions_order_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_coupon_redemptions
    ADD CONSTRAINT wholesale_coupon_redemptions_order_id_key UNIQUE (order_id);


--
-- Name: wholesale_coupon_redemptions wholesale_coupon_redemptions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_coupon_redemptions
    ADD CONSTRAINT wholesale_coupon_redemptions_pkey PRIMARY KEY (id);


--
-- Name: wholesale_coupon_redemptions wholesale_coupon_redemptions_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_coupon_redemptions
    ADD CONSTRAINT wholesale_coupon_redemptions_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_coupons wholesale_coupons_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_coupons
    ADD CONSTRAINT wholesale_coupons_pkey PRIMARY KEY (id);


--
-- Name: wholesale_coupons wholesale_coupons_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_coupons
    ADD CONSTRAINT wholesale_coupons_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_order_items wholesale_order_items_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_order_items
    ADD CONSTRAINT wholesale_order_items_pkey PRIMARY KEY (id);


--
-- Name: wholesale_order_items wholesale_order_items_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_order_items
    ADD CONSTRAINT wholesale_order_items_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_order_status_history wholesale_order_status_history_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_order_status_history
    ADD CONSTRAINT wholesale_order_status_history_pkey PRIMARY KEY (id);


--
-- Name: wholesale_order_status_history wholesale_order_status_history_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_order_status_history
    ADD CONSTRAINT wholesale_order_status_history_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_orders wholesale_orders_order_number_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_orders
    ADD CONSTRAINT wholesale_orders_order_number_key UNIQUE (order_number);


--
-- Name: wholesale_orders wholesale_orders_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_orders
    ADD CONSTRAINT wholesale_orders_pkey PRIMARY KEY (id);


--
-- Name: wholesale_orders wholesale_orders_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_orders
    ADD CONSTRAINT wholesale_orders_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_otp_challenges wholesale_otp_challenges_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_otp_challenges
    ADD CONSTRAINT wholesale_otp_challenges_pkey PRIMARY KEY (id);


--
-- Name: wholesale_otp_challenges wholesale_otp_challenges_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_otp_challenges
    ADD CONSTRAINT wholesale_otp_challenges_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_parties wholesale_parties_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_parties
    ADD CONSTRAINT wholesale_parties_pkey PRIMARY KEY (id);


--
-- Name: wholesale_parties wholesale_parties_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_parties
    ADD CONSTRAINT wholesale_parties_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_party_entries wholesale_party_entries_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_party_entries
    ADD CONSTRAINT wholesale_party_entries_pkey PRIMARY KEY (id);


--
-- Name: wholesale_party_entries wholesale_party_entries_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_party_entries
    ADD CONSTRAINT wholesale_party_entries_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_product_images wholesale_product_images_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_product_images
    ADD CONSTRAINT wholesale_product_images_pkey PRIMARY KEY (id);


--
-- Name: wholesale_product_images wholesale_product_images_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_product_images
    ADD CONSTRAINT wholesale_product_images_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_products wholesale_products_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_products
    ADD CONSTRAINT wholesale_products_pkey PRIMARY KEY (id);


--
-- Name: wholesale_products wholesale_products_slug_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_products
    ADD CONSTRAINT wholesale_products_slug_key UNIQUE (slug);


--
-- Name: wholesale_products wholesale_products_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_products
    ADD CONSTRAINT wholesale_products_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_stock_movements wholesale_stock_movements_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_stock_movements
    ADD CONSTRAINT wholesale_stock_movements_pkey PRIMARY KEY (id);


--
-- Name: wholesale_stock_movements wholesale_stock_movements_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_stock_movements
    ADD CONSTRAINT wholesale_stock_movements_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_store_categories wholesale_store_categories_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_categories
    ADD CONSTRAINT wholesale_store_categories_pkey PRIMARY KEY (store_id, category_id);


--
-- Name: wholesale_store_members wholesale_store_members_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_members
    ADD CONSTRAINT wholesale_store_members_pkey PRIMARY KEY (id);


--
-- Name: wholesale_store_members wholesale_store_members_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_members
    ADD CONSTRAINT wholesale_store_members_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_store_seat_requests wholesale_store_seat_requests_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_seat_requests
    ADD CONSTRAINT wholesale_store_seat_requests_pkey PRIMARY KEY (id);


--
-- Name: wholesale_store_seat_requests wholesale_store_seat_requests_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_seat_requests
    ADD CONSTRAINT wholesale_store_seat_requests_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_stores wholesale_stores_owner_user_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_stores
    ADD CONSTRAINT wholesale_stores_owner_user_id_key UNIQUE (owner_user_id);


--
-- Name: wholesale_stores wholesale_stores_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_stores
    ADD CONSTRAINT wholesale_stores_pkey PRIMARY KEY (id);


--
-- Name: wholesale_stores wholesale_stores_slug_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_stores
    ADD CONSTRAINT wholesale_stores_slug_key UNIQUE (slug);


--
-- Name: wholesale_stores wholesale_stores_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_stores
    ADD CONSTRAINT wholesale_stores_uuid_key UNIQUE (uuid);


--
-- Name: wholesale_variants wholesale_variants_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_variants
    ADD CONSTRAINT wholesale_variants_pkey PRIMARY KEY (id);


--
-- Name: wholesale_variants wholesale_variants_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_variants
    ADD CONSTRAINT wholesale_variants_uuid_key UNIQUE (uuid);


--
-- Name: flyway_schema_history_s_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX flyway_schema_history_s_idx ON public.flyway_schema_history USING btree (success);


--
-- Name: idx_goods_receipt_items_receipt; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_goods_receipt_items_receipt ON public.goods_receipt_items USING btree (receipt_id, id);


--
-- Name: idx_goods_receipts_buyer; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_goods_receipts_buyer ON public.goods_receipts USING btree (buyer_user_id, created_at DESC);


--
-- Name: idx_party_entries_party_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_party_entries_party_created ON public.wholesale_party_entries USING btree (party_id, created_at DESC);


--
-- Name: idx_party_entries_store_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_party_entries_store_created ON public.wholesale_party_entries USING btree (store_id, created_at DESC);


--
-- Name: idx_redemptions_coupon_buyer; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_redemptions_coupon_buyer ON public.wholesale_coupon_redemptions USING btree (coupon_id, buyer_user_id);


--
-- Name: idx_stock_mov_store_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_stock_mov_store_created ON public.wholesale_stock_movements USING btree (store_id, created_at DESC);


--
-- Name: idx_stock_mov_variant_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_stock_mov_variant_created ON public.wholesale_stock_movements USING btree (variant_id, created_at DESC);


--
-- Name: idx_wholesale_categories_slug; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_categories_slug ON public.wholesale_categories USING btree (slug);


--
-- Name: idx_wholesale_categories_status_sort; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_categories_status_sort ON public.wholesale_categories USING btree (status, sort_order);


--
-- Name: idx_wholesale_coupon_redemptions_coupon; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_coupon_redemptions_coupon ON public.wholesale_coupon_redemptions USING btree (coupon_id);


--
-- Name: idx_wholesale_coupons_approval; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_coupons_approval ON public.wholesale_coupons USING btree (approval_status, active, created_at DESC);


--
-- Name: idx_wholesale_coupons_store; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_coupons_store ON public.wholesale_coupons USING btree (store_id);


--
-- Name: idx_wholesale_order_items_order; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_order_items_order ON public.wholesale_order_items USING btree (order_id);


--
-- Name: idx_wholesale_order_items_variant; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_order_items_variant ON public.wholesale_order_items USING btree (variant_id);


--
-- Name: idx_wholesale_order_status_history_order; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_order_status_history_order ON public.wholesale_order_status_history USING btree (order_id, created_at);


--
-- Name: idx_wholesale_orders_buyer_placed; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_orders_buyer_placed ON public.wholesale_orders USING btree (buyer_user_id, placed_at DESC);


--
-- Name: idx_wholesale_orders_placed_at; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_orders_placed_at ON public.wholesale_orders USING btree (placed_at);


--
-- Name: idx_wholesale_orders_store_source; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_orders_store_source ON public.wholesale_orders USING btree (store_id, source, placed_at DESC);


--
-- Name: idx_wholesale_orders_store_status_placed; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_orders_store_status_placed ON public.wholesale_orders USING btree (store_id, status, placed_at DESC);


--
-- Name: idx_wholesale_otp_order; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_otp_order ON public.wholesale_otp_challenges USING btree (order_id, purpose, created_at DESC);


--
-- Name: idx_wholesale_otp_principal; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_otp_principal ON public.wholesale_otp_challenges USING btree (principal_type, principal_id, purpose, created_at DESC);


--
-- Name: idx_wholesale_parties_store_name; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_parties_store_name ON public.wholesale_parties USING btree (store_id, name);


--
-- Name: idx_wholesale_parties_store_phone; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_parties_store_phone ON public.wholesale_parties USING btree (store_id, phone);


--
-- Name: idx_wholesale_product_images_product; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_product_images_product ON public.wholesale_product_images USING btree (product_id, sort_order);


--
-- Name: idx_wholesale_products_category_status_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_products_category_status_created ON public.wholesale_products USING btree (category_id, status, created_at DESC);


--
-- Name: idx_wholesale_products_code_trgm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_products_code_trgm ON public.wholesale_products USING gin (product_code public.gin_trgm_ops);


--
-- Name: idx_wholesale_products_status_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_products_status_created ON public.wholesale_products USING btree (status, created_at DESC);


--
-- Name: idx_wholesale_products_store_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_products_store_status ON public.wholesale_products USING btree (store_id, status);


--
-- Name: idx_wholesale_products_title_trgm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_products_title_trgm ON public.wholesale_products USING gin (title public.gin_trgm_ops);


--
-- Name: idx_wholesale_store_categories_category; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_store_categories_category ON public.wholesale_store_categories USING btree (category_id, store_id);


--
-- Name: idx_wholesale_store_members_store; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_store_members_store ON public.wholesale_store_members USING btree (store_id, status);


--
-- Name: idx_wholesale_store_members_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_store_members_user ON public.wholesale_store_members USING btree (user_id, status);


--
-- Name: idx_wholesale_store_seat_requests_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_store_seat_requests_status ON public.wholesale_store_seat_requests USING btree (status, created_at DESC);


--
-- Name: idx_wholesale_store_seat_requests_store; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_store_seat_requests_store ON public.wholesale_store_seat_requests USING btree (store_id, created_at DESC);


--
-- Name: idx_wholesale_stores_purge; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_stores_purge ON public.wholesale_stores USING btree (status, deletion_visible_until, purge_after);


--
-- Name: idx_wholesale_stores_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_stores_status ON public.wholesale_stores USING btree (status);


--
-- Name: idx_wholesale_variants_product; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_wholesale_variants_product ON public.wholesale_variants USING btree (product_id);


--
-- Name: uq_wholesale_store_seat_requests_open; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_wholesale_store_seat_requests_open ON public.wholesale_store_seat_requests USING btree (store_id) WHERE ((status)::text = ANY ((ARRAY['PENDING'::character varying, 'CONTACTED'::character varying, 'PAYMENT_SENT'::character varying, 'PAID'::character varying])::text[]));


--
-- Name: uq_wholesale_stores_gstin; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_wholesale_stores_gstin ON public.wholesale_stores USING btree (gstin);


--
-- Name: uq_wholesale_variants_product_color_size; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_wholesale_variants_product_color_size ON public.wholesale_variants USING btree (product_id, lower((color_label)::text), lower((size_label)::text));


--
-- Name: goods_receipt_items goods_receipt_items_order_item_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.goods_receipt_items
    ADD CONSTRAINT goods_receipt_items_order_item_id_fkey FOREIGN KEY (order_item_id) REFERENCES public.wholesale_order_items(id) ON DELETE CASCADE;


--
-- Name: goods_receipt_items goods_receipt_items_receipt_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.goods_receipt_items
    ADD CONSTRAINT goods_receipt_items_receipt_id_fkey FOREIGN KEY (receipt_id) REFERENCES public.goods_receipts(id) ON DELETE CASCADE;


--
-- Name: goods_receipts goods_receipts_order_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.goods_receipts
    ADD CONSTRAINT goods_receipts_order_id_fkey FOREIGN KEY (order_id) REFERENCES public.wholesale_orders(id) ON DELETE CASCADE;


--
-- Name: wholesale_coupon_redemptions wholesale_coupon_redemptions_coupon_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_coupon_redemptions
    ADD CONSTRAINT wholesale_coupon_redemptions_coupon_id_fkey FOREIGN KEY (coupon_id) REFERENCES public.wholesale_coupons(id) ON DELETE RESTRICT;


--
-- Name: wholesale_coupon_redemptions wholesale_coupon_redemptions_order_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_coupon_redemptions
    ADD CONSTRAINT wholesale_coupon_redemptions_order_id_fkey FOREIGN KEY (order_id) REFERENCES public.wholesale_orders(id) ON DELETE CASCADE;


--
-- Name: wholesale_coupons wholesale_coupons_store_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_coupons
    ADD CONSTRAINT wholesale_coupons_store_id_fkey FOREIGN KEY (store_id) REFERENCES public.wholesale_stores(id) ON DELETE CASCADE;


--
-- Name: wholesale_order_items wholesale_order_items_order_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_order_items
    ADD CONSTRAINT wholesale_order_items_order_id_fkey FOREIGN KEY (order_id) REFERENCES public.wholesale_orders(id) ON DELETE CASCADE;


--
-- Name: wholesale_order_items wholesale_order_items_product_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_order_items
    ADD CONSTRAINT wholesale_order_items_product_id_fkey FOREIGN KEY (product_id) REFERENCES public.wholesale_products(id) ON DELETE CASCADE;


--
-- Name: wholesale_order_items wholesale_order_items_variant_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_order_items
    ADD CONSTRAINT wholesale_order_items_variant_id_fkey FOREIGN KEY (variant_id) REFERENCES public.wholesale_variants(id) ON DELETE CASCADE;


--
-- Name: wholesale_order_status_history wholesale_order_status_history_order_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_order_status_history
    ADD CONSTRAINT wholesale_order_status_history_order_id_fkey FOREIGN KEY (order_id) REFERENCES public.wholesale_orders(id) ON DELETE CASCADE;


--
-- Name: wholesale_orders wholesale_orders_store_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_orders
    ADD CONSTRAINT wholesale_orders_store_id_fkey FOREIGN KEY (store_id) REFERENCES public.wholesale_stores(id) ON DELETE CASCADE;


--
-- Name: wholesale_otp_challenges wholesale_otp_challenges_order_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_otp_challenges
    ADD CONSTRAINT wholesale_otp_challenges_order_id_fkey FOREIGN KEY (order_id) REFERENCES public.wholesale_orders(id) ON DELETE CASCADE;


--
-- Name: wholesale_otp_challenges wholesale_otp_challenges_store_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_otp_challenges
    ADD CONSTRAINT wholesale_otp_challenges_store_id_fkey FOREIGN KEY (store_id) REFERENCES public.wholesale_stores(id) ON DELETE CASCADE;


--
-- Name: wholesale_parties wholesale_parties_store_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_parties
    ADD CONSTRAINT wholesale_parties_store_id_fkey FOREIGN KEY (store_id) REFERENCES public.wholesale_stores(id) ON DELETE CASCADE;


--
-- Name: wholesale_party_entries wholesale_party_entries_party_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_party_entries
    ADD CONSTRAINT wholesale_party_entries_party_id_fkey FOREIGN KEY (party_id) REFERENCES public.wholesale_parties(id) ON DELETE CASCADE;


--
-- Name: wholesale_party_entries wholesale_party_entries_store_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_party_entries
    ADD CONSTRAINT wholesale_party_entries_store_id_fkey FOREIGN KEY (store_id) REFERENCES public.wholesale_stores(id) ON DELETE CASCADE;


--
-- Name: wholesale_product_images wholesale_product_images_product_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_product_images
    ADD CONSTRAINT wholesale_product_images_product_id_fkey FOREIGN KEY (product_id) REFERENCES public.wholesale_products(id) ON DELETE CASCADE;


--
-- Name: wholesale_products wholesale_products_category_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_products
    ADD CONSTRAINT wholesale_products_category_id_fkey FOREIGN KEY (category_id) REFERENCES public.wholesale_categories(id);


--
-- Name: wholesale_products wholesale_products_store_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_products
    ADD CONSTRAINT wholesale_products_store_id_fkey FOREIGN KEY (store_id) REFERENCES public.wholesale_stores(id) ON DELETE CASCADE;


--
-- Name: wholesale_stock_movements wholesale_stock_movements_product_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_stock_movements
    ADD CONSTRAINT wholesale_stock_movements_product_id_fkey FOREIGN KEY (product_id) REFERENCES public.wholesale_products(id) ON DELETE CASCADE;


--
-- Name: wholesale_stock_movements wholesale_stock_movements_store_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_stock_movements
    ADD CONSTRAINT wholesale_stock_movements_store_id_fkey FOREIGN KEY (store_id) REFERENCES public.wholesale_stores(id) ON DELETE CASCADE;


--
-- Name: wholesale_stock_movements wholesale_stock_movements_variant_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_stock_movements
    ADD CONSTRAINT wholesale_stock_movements_variant_id_fkey FOREIGN KEY (variant_id) REFERENCES public.wholesale_variants(id) ON DELETE CASCADE;


--
-- Name: wholesale_store_categories wholesale_store_categories_category_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_categories
    ADD CONSTRAINT wholesale_store_categories_category_id_fkey FOREIGN KEY (category_id) REFERENCES public.wholesale_categories(id) ON DELETE CASCADE;


--
-- Name: wholesale_store_categories wholesale_store_categories_store_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_categories
    ADD CONSTRAINT wholesale_store_categories_store_id_fkey FOREIGN KEY (store_id) REFERENCES public.wholesale_stores(id) ON DELETE CASCADE;


--
-- Name: wholesale_store_members wholesale_store_members_store_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_members
    ADD CONSTRAINT wholesale_store_members_store_id_fkey FOREIGN KEY (store_id) REFERENCES public.wholesale_stores(id) ON DELETE CASCADE;


--
-- Name: wholesale_store_seat_requests wholesale_store_seat_requests_store_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_store_seat_requests
    ADD CONSTRAINT wholesale_store_seat_requests_store_id_fkey FOREIGN KEY (store_id) REFERENCES public.wholesale_stores(id) ON DELETE CASCADE;


--
-- Name: wholesale_variants wholesale_variants_product_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.wholesale_variants
    ADD CONSTRAINT wholesale_variants_product_id_fkey FOREIGN KEY (product_id) REFERENCES public.wholesale_products(id) ON DELETE CASCADE;


--
-- PostgreSQL database dump complete
--

\unrestrict QTUR5edrihqwAopgRuTaQ14zcumKyEwahe2E5S1VOh6Pn3hnE5cThVUEOR2SDBi

