--
-- PostgreSQL database dump
--

\restrict evoZnccWYaiZNtfmFGduVBLHq8jRLy9iGShuqMBWWKXbigB3GtFfzWqxoSmk7at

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
-- Name: audit_logs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.audit_logs (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint,
    action character varying(80) NOT NULL,
    entity_type character varying(80),
    entity_id character varying(80),
    ip_address character varying(64),
    metadata jsonb,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: audit_logs_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.audit_logs_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: audit_logs_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.audit_logs_id_seq OWNED BY public.audit_logs.id;


--
-- Name: autofill_profiles; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.autofill_profiles (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    name character varying(160) NOT NULL,
    marketplace character varying(40) NOT NULL,
    profile_json jsonb DEFAULT '{}'::jsonb NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: autofill_profiles_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.autofill_profiles_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: autofill_profiles_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.autofill_profiles_id_seq OWNED BY public.autofill_profiles.id;


--
-- Name: billing_promo_codes; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.billing_promo_codes (
    id bigint NOT NULL,
    uuid uuid NOT NULL,
    code character varying(40) NOT NULL,
    description character varying(255),
    discount_type character varying(20) NOT NULL,
    discount_value numeric(10,2) NOT NULL,
    max_uses integer,
    used_count integer DEFAULT 0 NOT NULL,
    valid_from date,
    valid_until date,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_by_user_id bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_billing_promo_discount CHECK (((discount_type)::text = ANY ((ARRAY['PERCENT'::character varying, 'FIXED'::character varying])::text[]))),
    CONSTRAINT chk_billing_promo_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'DISABLED'::character varying])::text[]))),
    CONSTRAINT chk_billing_promo_value CHECK ((discount_value >= (0)::numeric))
);


--
-- Name: billing_promo_codes_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.billing_promo_codes_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: billing_promo_codes_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.billing_promo_codes_id_seq OWNED BY public.billing_promo_codes.id;


--
-- Name: billing_settings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.billing_settings (
    id bigint NOT NULL,
    settings_key character varying(40) DEFAULT 'default'::character varying NOT NULL,
    trial_days integer DEFAULT 1 NOT NULL,
    trial_plan character varying(40) DEFAULT 'PRO'::character varying NOT NULL,
    whatsapp_number character varying(40) DEFAULT '919560111849'::character varying NOT NULL,
    whatsapp_message_template text NOT NULL,
    upi_id character varying(120) DEFAULT 'catalogstudio@upi'::character varying NOT NULL,
    payee_name character varying(160) DEFAULT 'Catalog Studio'::character varying NOT NULL,
    qr_image_url character varying(500),
    payment_instructions text NOT NULL,
    recharge_headline character varying(200) DEFAULT 'Recharge to keep using Catalog Studio'::character varying NOT NULL,
    recharge_body text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    payment_provider character varying(40) DEFAULT 'MANUAL'::character varying NOT NULL,
    company_legal_name character varying(160) DEFAULT 'Catalog Studio'::character varying NOT NULL,
    company_gstin character varying(20) DEFAULT ''::character varying NOT NULL,
    parent_company_name character varying(120) DEFAULT 'Shirtaji'::character varying NOT NULL,
    service_charge_percent numeric(6,2) DEFAULT 0 NOT NULL,
    gst_percent numeric(6,2) DEFAULT 18 NOT NULL,
    CONSTRAINT chk_billing_trial_days CHECK ((trial_days >= 0))
);


--
-- Name: billing_settings_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.billing_settings_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: billing_settings_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.billing_settings_id_seq OWNED BY public.billing_settings.id;


--
-- Name: businesses; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.businesses (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    business_name character varying(200) NOT NULL,
    gst_number character varying(32),
    address text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    address_line1 character varying(255),
    address_line2 character varying(255),
    city character varying(120),
    state character varying(120),
    postal_code character varying(20),
    country character varying(80),
    landmark character varying(160),
    google_place_id character varying(255),
    latitude numeric(10,7),
    longitude numeric(10,7)
);


--
-- Name: businesses_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.businesses_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: businesses_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.businesses_id_seq OWNED BY public.businesses.id;


--
-- Name: campaign_run_items; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.campaign_run_items (
    id bigint NOT NULL,
    campaign_run_id bigint NOT NULL,
    user_id bigint,
    email character varying(255),
    mobile character varying(20),
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    skip_reason character varying(255),
    error_message text,
    sent_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_campaign_run_items_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'SENT'::character varying, 'SKIPPED'::character varying, 'FAILED'::character varying])::text[])))
);


--
-- Name: campaign_run_items_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.campaign_run_items_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: campaign_run_items_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.campaign_run_items_id_seq OWNED BY public.campaign_run_items.id;


--
-- Name: campaign_runs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.campaign_runs (
    id bigint NOT NULL,
    uuid uuid NOT NULL,
    campaign_type character varying(40) NOT NULL,
    channel character varying(20) NOT NULL,
    promo_code character varying(40),
    triggered_by_user_id bigint,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    total_recipients integer DEFAULT 0 NOT NULL,
    sent_count integer DEFAULT 0 NOT NULL,
    skipped_count integer DEFAULT 0 NOT NULL,
    failed_count integer DEFAULT 0 NOT NULL,
    notes text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    started_at timestamp with time zone,
    finished_at timestamp with time zone,
    max_prior_sends integer,
    tip_video_id bigint,
    pause_reason text,
    CONSTRAINT chk_campaign_runs_channel CHECK (((channel)::text = ANY ((ARRAY['EMAIL'::character varying, 'WHATSAPP'::character varying, 'BOTH'::character varying])::text[]))),
    CONSTRAINT chk_campaign_runs_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'RUNNING'::character varying, 'DONE'::character varying, 'FAILED'::character varying])::text[]))),
    CONSTRAINT chk_campaign_runs_type CHECK (((campaign_type)::text = ANY ((ARRAY['NO_PURCHASE'::character varying, 'TRIAL_EXPIRED'::character varying, 'EXPIRING_SOON'::character varying, 'PAID_ACTIVE'::character varying, 'TRIAL_ACTIVE'::character varying])::text[])))
);


--
-- Name: campaign_runs_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.campaign_runs_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: campaign_runs_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.campaign_runs_id_seq OWNED BY public.campaign_runs.id;


--
-- Name: coupon_program_settings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.coupon_program_settings (
    id bigint NOT NULL,
    settings_key character varying(40) DEFAULT 'default'::character varying NOT NULL,
    referral_program_enabled boolean DEFAULT true NOT NULL,
    signup_coupon_enabled boolean DEFAULT true NOT NULL,
    checkout_coupons_enabled boolean DEFAULT true NOT NULL,
    landing_discounts_enabled boolean DEFAULT true NOT NULL,
    referral_reward_type character varying(20) DEFAULT 'PERCENT'::character varying NOT NULL,
    referral_reward_value numeric(10,2) DEFAULT 20.00 NOT NULL,
    referral_max_discount numeric(10,2),
    referral_expiry_days integer,
    updated_by_user_id bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_coupon_reward_type CHECK (((referral_reward_type)::text = ANY ((ARRAY['PERCENT'::character varying, 'FIXED'::character varying])::text[]))),
    CONSTRAINT chk_coupon_reward_value CHECK ((referral_reward_value >= (0)::numeric))
);


--
-- Name: coupon_program_settings_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.coupon_program_settings_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: coupon_program_settings_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.coupon_program_settings_id_seq OWNED BY public.coupon_program_settings.id;


--
-- Name: email_templates; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.email_templates (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    slug character varying(80) NOT NULL,
    name character varying(160) NOT NULL,
    subject character varying(255) NOT NULL,
    html_body text NOT NULL,
    text_body text,
    variables_json jsonb DEFAULT '[]'::jsonb NOT NULL,
    enabled boolean DEFAULT true NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: email_templates_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.email_templates_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: email_templates_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.email_templates_id_seq OWNED BY public.email_templates.id;


--
-- Name: email_verification_tokens; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.email_verification_tokens (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    token_hash character varying(255) NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    used_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: email_verification_tokens_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.email_verification_tokens_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: email_verification_tokens_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.email_verification_tokens_id_seq OWNED BY public.email_verification_tokens.id;


--
-- Name: enquiries; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.enquiries (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    name character varying(120) NOT NULL,
    email character varying(255) NOT NULL,
    phone character varying(40),
    store_name character varying(200),
    subject character varying(200),
    message text NOT NULL,
    status character varying(32) DEFAULT 'NEW'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    reply_body text,
    replied_at timestamp with time zone,
    replied_by_user_id bigint,
    CONSTRAINT chk_enquiries_status CHECK (((status)::text = ANY ((ARRAY['NEW'::character varying, 'READ'::character varying, 'REPLIED'::character varying, 'ARCHIVED'::character varying])::text[])))
);


--
-- Name: enquiries_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.enquiries_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: enquiries_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.enquiries_id_seq OWNED BY public.enquiries.id;


--
-- Name: extension_activity_logs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.extension_activity_logs (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    marketplace character varying(40),
    action character varying(80) NOT NULL,
    product_id bigint,
    details jsonb,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: extension_activity_logs_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.extension_activity_logs_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: extension_activity_logs_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.extension_activity_logs_id_seq OWNED BY public.extension_activity_logs.id;


--
-- Name: extension_devices; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.extension_devices (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    device_name character varying(160) NOT NULL,
    extension_key_hash character varying(255) NOT NULL,
    last_active_at timestamp with time zone,
    status character varying(32) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    locked_shop_name character varying(191),
    locked_shop_uid character varying(80),
    CONSTRAINT chk_ext_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'REVOKED'::character varying])::text[])))
);


--
-- Name: extension_devices_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.extension_devices_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: extension_devices_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.extension_devices_id_seq OWNED BY public.extension_devices.id;


--
-- Name: extension_inventory_photos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.extension_inventory_photos (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    source_id character varying(120) NOT NULL,
    thumb_url text,
    storage_key character varying(255),
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: extension_inventory_photos_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.extension_inventory_photos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: extension_inventory_photos_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.extension_inventory_photos_id_seq OWNED BY public.extension_inventory_photos.id;


--
-- Name: extension_user_settings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.extension_user_settings (
    user_id bigint NOT NULL,
    settings_json jsonb DEFAULT '{}'::jsonb NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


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
-- Name: gcp_cloud_billing_balance; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.gcp_cloud_billing_balance (
    id integer NOT NULL,
    remaining_balance numeric(14,2),
    as_of date,
    notes text DEFAULT ''::text NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: gcp_cloud_payment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.gcp_cloud_payment (
    id bigint NOT NULL,
    paid_on date NOT NULL,
    amount numeric(14,2) NOT NULL,
    currency character varying(8) DEFAULT 'INR'::character varying NOT NULL,
    method character varying(40) DEFAULT 'OTHER'::character varying NOT NULL,
    reference character varying(120) DEFAULT ''::character varying NOT NULL,
    notes text DEFAULT ''::text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: gcp_cloud_payment_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.gcp_cloud_payment_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: gcp_cloud_payment_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.gcp_cloud_payment_id_seq OWNED BY public.gcp_cloud_payment.id;


--
-- Name: geo_cities; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.geo_cities (
    id bigint NOT NULL,
    state_id bigint NOT NULL,
    name character varying(120) NOT NULL,
    sort_order integer DEFAULT 0 NOT NULL,
    active boolean DEFAULT true NOT NULL
);


--
-- Name: geo_cities_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.geo_cities_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: geo_cities_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.geo_cities_id_seq OWNED BY public.geo_cities.id;


--
-- Name: geo_states; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.geo_states (
    id bigint NOT NULL,
    code character varying(10) NOT NULL,
    name character varying(120) NOT NULL,
    country_code character varying(2) DEFAULT 'IN'::character varying NOT NULL,
    sort_order integer DEFAULT 0 NOT NULL,
    active boolean DEFAULT true NOT NULL
);


--
-- Name: geo_states_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.geo_states_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: geo_states_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.geo_states_id_seq OWNED BY public.geo_states.id;


--
-- Name: interest_categories; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.interest_categories (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    parent_id bigint,
    code character varying(80) NOT NULL,
    name character varying(160) NOT NULL,
    sort_order integer DEFAULT 0 NOT NULL,
    active boolean DEFAULT true NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: interest_categories_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.interest_categories_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: interest_categories_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.interest_categories_id_seq OWNED BY public.interest_categories.id;


--
-- Name: inventory_levels; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.inventory_levels (
    id bigint NOT NULL,
    variant_id bigint NOT NULL,
    location_code character varying(40) DEFAULT 'DEFAULT'::character varying NOT NULL,
    on_hand integer DEFAULT 0 NOT NULL,
    reserved integer DEFAULT 0 NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_inventory_on_hand CHECK ((on_hand >= 0)),
    CONSTRAINT chk_inventory_reserved CHECK ((reserved >= 0))
);


--
-- Name: inventory_levels_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.inventory_levels_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: inventory_levels_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.inventory_levels_id_seq OWNED BY public.inventory_levels.id;


--
-- Name: inventory_movements; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.inventory_movements (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    variant_id bigint NOT NULL,
    movement_type character varying(32) NOT NULL,
    quantity integer NOT NULL,
    on_hand_after integer NOT NULL,
    reserved_after integer NOT NULL,
    reference character varying(120),
    note text,
    created_by bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_inventory_movements_type CHECK (((movement_type)::text = ANY ((ARRAY['ADJUST'::character varying, 'RESERVE'::character varying, 'RELEASE'::character varying, 'SALE'::character varying, 'RETURN'::character varying, 'RECEIPT'::character varying])::text[])))
);


--
-- Name: inventory_movements_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.inventory_movements_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: inventory_movements_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.inventory_movements_id_seq OWNED BY public.inventory_movements.id;


--
-- Name: listing_templates; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.listing_templates (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    name character varying(160) NOT NULL,
    marketplace character varying(40) NOT NULL,
    product_type character varying(120),
    template_json jsonb DEFAULT '{}'::jsonb NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: listing_templates_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.listing_templates_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: listing_templates_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.listing_templates_id_seq OWNED BY public.listing_templates.id;


--
-- Name: marketing_consents; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.marketing_consents (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    channel character varying(20) NOT NULL,
    status character varying(20) DEFAULT 'OPTED_IN'::character varying NOT NULL,
    source character varying(40) DEFAULT 'SYSTEM_DEFAULT'::character varying NOT NULL,
    legal_version character varying(40),
    granted_at timestamp with time zone,
    revoked_at timestamp with time zone,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_marketing_consent_channel CHECK (((channel)::text = ANY ((ARRAY['EMAIL'::character varying, 'WHATSAPP'::character varying, 'SMS'::character varying])::text[]))),
    CONSTRAINT chk_marketing_consent_status CHECK (((status)::text = ANY ((ARRAY['OPTED_IN'::character varying, 'OPTED_OUT'::character varying, 'UNKNOWN'::character varying])::text[])))
);


--
-- Name: marketing_consents_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.marketing_consents_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: marketing_consents_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.marketing_consents_id_seq OWNED BY public.marketing_consents.id;


--
-- Name: marketplace_attribute_mappings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.marketplace_attribute_mappings (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    marketplace character varying(40) NOT NULL,
    internal_attribute character varying(120) NOT NULL,
    marketplace_attribute character varying(160) NOT NULL,
    internal_value character varying(160) NOT NULL,
    marketplace_value character varying(160) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: marketplace_attribute_mappings_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.marketplace_attribute_mappings_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: marketplace_attribute_mappings_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.marketplace_attribute_mappings_id_seq OWNED BY public.marketplace_attribute_mappings.id;


--
-- Name: marketplace_channel_orders; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.marketplace_channel_orders (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    connection_id bigint NOT NULL,
    user_id bigint NOT NULL,
    marketplace character varying(40) DEFAULT 'MEESHO'::character varying NOT NULL,
    external_order_id character varying(120) NOT NULL,
    external_sub_order_id character varying(120) DEFAULT ''::character varying NOT NULL,
    status character varying(40) DEFAULT 'PENDING'::character varying NOT NULL,
    sku character varying(120),
    quantity integer DEFAULT 1 NOT NULL,
    buyer_name character varying(160),
    shipping_city character varying(120),
    awb character varying(80),
    label_url text,
    label_status character varying(32) DEFAULT 'NONE'::character varying NOT NULL,
    raw_json jsonb DEFAULT '{}'::jsonb NOT NULL,
    ordered_at timestamp with time zone,
    last_synced_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    channel_status character varying(40),
    price numeric(12,2),
    currency character varying(8) DEFAULT 'INR'::character varying,
    courier_code character varying(40),
    tracking_url text,
    inventory_reserved boolean DEFAULT false NOT NULL,
    oms_status character varying(40),
    return_status character varying(40),
    CONSTRAINT chk_mco_label_status CHECK (((label_status)::text = ANY ((ARRAY['NONE'::character varying, 'PENDING'::character varying, 'READY'::character varying, 'ERROR'::character varying])::text[])))
);


--
-- Name: marketplace_channel_orders_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.marketplace_channel_orders_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: marketplace_channel_orders_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.marketplace_channel_orders_id_seq OWNED BY public.marketplace_channel_orders.id;


--
-- Name: marketplace_connections; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.marketplace_connections (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    marketplace character varying(40) NOT NULL,
    connection_type character varying(40) DEFAULT 'EXTENSION'::character varying NOT NULL,
    status character varying(32) DEFAULT 'NOT_CONNECTED'::character varying NOT NULL,
    configuration_json jsonb DEFAULT '{}'::jsonb NOT NULL,
    last_activity_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_mc_status CHECK (((status)::text = ANY ((ARRAY['CONNECTED'::character varying, 'NOT_CONNECTED'::character varying, 'ERROR'::character varying])::text[])))
);


--
-- Name: marketplace_connections_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.marketplace_connections_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: marketplace_connections_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.marketplace_connections_id_seq OWNED BY public.marketplace_connections.id;


--
-- Name: marketplace_listings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.marketplace_listings (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    variant_id bigint NOT NULL,
    connection_id bigint NOT NULL,
    external_listing_id character varying(120),
    external_sku character varying(120),
    price numeric(12,2),
    stock_mirror integer,
    status character varying(32) DEFAULT 'DRAFT'::character varying NOT NULL,
    last_synced_at timestamp with time zone,
    last_error text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    last_pushed_stock integer,
    last_pushed_price numeric(12,2),
    offer_title character varying(255),
    CONSTRAINT chk_marketplace_listings_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'LIVE'::character varying, 'PAUSED'::character varying, 'ERROR'::character varying])::text[])))
);


--
-- Name: marketplace_listings_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.marketplace_listings_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: marketplace_listings_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.marketplace_listings_id_seq OWNED BY public.marketplace_listings.id;


--
-- Name: marketplace_sync_runs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.marketplace_sync_runs (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    connection_id bigint NOT NULL,
    user_id bigint NOT NULL,
    marketplace character varying(40) DEFAULT 'MEESHO'::character varying NOT NULL,
    sync_type character varying(32) NOT NULL,
    status character varying(32) DEFAULT 'RUNNING'::character varying NOT NULL,
    items_ok integer DEFAULT 0 NOT NULL,
    items_failed integer DEFAULT 0 NOT NULL,
    message text,
    started_at timestamp with time zone DEFAULT now() NOT NULL,
    finished_at timestamp with time zone,
    CONSTRAINT chk_msr_status CHECK (((status)::text = ANY ((ARRAY['RUNNING'::character varying, 'SUCCESS'::character varying, 'PARTIAL'::character varying, 'FAILED'::character varying])::text[]))),
    CONSTRAINT chk_msr_sync_type CHECK (((sync_type)::text = ANY ((ARRAY['ORDERS'::character varying, 'STOCK'::character varying, 'LABELS'::character varying, 'FULL'::character varying, 'OFFERS'::character varying, 'RETURNS'::character varying, 'SHIP'::character varying, 'PRICES'::character varying, 'STATUS'::character varying])::text[])))
);


--
-- Name: marketplace_sync_runs_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.marketplace_sync_runs_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: marketplace_sync_runs_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.marketplace_sync_runs_id_seq OWNED BY public.marketplace_sync_runs.id;


--
-- Name: monitoring_alert_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.monitoring_alert_config (
    id integer NOT NULL,
    enabled boolean DEFAULT true NOT NULL,
    failure_threshold integer DEFAULT 2 NOT NULL,
    alert_cooldown_minutes integer DEFAULT 30 NOT NULL,
    error_alert_cooldown_minutes integer DEFAULT 15 NOT NULL,
    email_enabled boolean DEFAULT true NOT NULL,
    alert_emails text DEFAULT 'support@catalogstudio.in'::text NOT NULL,
    whatsapp_enabled boolean DEFAULT false NOT NULL,
    alert_whatsapp_numbers text DEFAULT ''::text NOT NULL,
    muted_services text DEFAULT ''::text NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT monitoring_alert_config_id_check CHECK ((id = 1))
);


--
-- Name: notification_templates; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.notification_templates (
    id bigint NOT NULL,
    uuid uuid NOT NULL,
    slug character varying(80) NOT NULL,
    name character varying(160) NOT NULL,
    channel character varying(20) NOT NULL,
    campaign_type character varying(40) NOT NULL,
    subject character varying(255),
    body_text text NOT NULL,
    body_html text,
    variables_json jsonb DEFAULT '[]'::jsonb NOT NULL,
    enabled boolean DEFAULT true NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    provider_template_name character varying(120),
    template_language character varying(16) DEFAULT 'en'::character varying,
    CONSTRAINT chk_notification_templates_channel CHECK (((channel)::text = ANY ((ARRAY['EMAIL'::character varying, 'WHATSAPP'::character varying])::text[]))),
    CONSTRAINT chk_notification_templates_type CHECK (((campaign_type)::text = ANY ((ARRAY['NO_PURCHASE'::character varying, 'TRIAL_EXPIRED'::character varying, 'EXPIRING_SOON'::character varying, 'PAID_ACTIVE'::character varying, 'TRIAL_ACTIVE'::character varying])::text[])))
);


--
-- Name: COLUMN notification_templates.provider_template_name; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.notification_templates.provider_template_name IS 'Provider template id/name (Meta Cloud API template name, or MSG91 flow/template_id when used for SMS).';


--
-- Name: COLUMN notification_templates.template_language; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.notification_templates.template_language IS 'Meta template language code (e.g. en, en_US). Ignored for non-Meta channels.';


--
-- Name: notification_templates_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.notification_templates_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: notification_templates_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.notification_templates_id_seq OWNED BY public.notification_templates.id;


--
-- Name: oms_auto_actions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.oms_auto_actions (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    name character varying(120) NOT NULL,
    enabled boolean DEFAULT true NOT NULL,
    trigger_event character varying(64) NOT NULL,
    channel character varying(40),
    condition_json jsonb DEFAULT '{}'::jsonb NOT NULL,
    action_json jsonb DEFAULT '{}'::jsonb NOT NULL,
    last_run_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_oms_auto_trigger CHECK (((trigger_event)::text = ANY ((ARRAY['ORDER_IMPORTED'::character varying, 'ORDER_STATUS'::character varying, 'STOCK_CHANGED'::character varying, 'PRICE_CHANGED'::character varying, 'MANUAL'::character varying])::text[])))
);


--
-- Name: oms_auto_actions_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.oms_auto_actions_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: oms_auto_actions_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.oms_auto_actions_id_seq OWNED BY public.oms_auto_actions.id;


--
-- Name: oms_courier_shipments; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.oms_courier_shipments (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    channel_order_id bigint,
    provider character varying(40) NOT NULL,
    status character varying(40) DEFAULT 'CREATED'::character varying NOT NULL,
    awb character varying(80),
    label_url text,
    tracking_url text,
    raw_json jsonb DEFAULT '{}'::jsonb NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_oms_courier_provider CHECK (((provider)::text = ANY ((ARRAY['MARKETPLACE'::character varying, 'SHIPROCKET'::character varying, 'DELHIVERY'::character varying, 'MANUAL'::character varying])::text[])))
);


--
-- Name: oms_courier_shipments_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.oms_courier_shipments_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: oms_courier_shipments_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.oms_courier_shipments_id_seq OWNED BY public.oms_courier_shipments.id;


--
-- Name: oms_status_mappings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.oms_status_mappings (
    id bigint NOT NULL,
    marketplace character varying(40) NOT NULL,
    internal_status character varying(40) NOT NULL,
    channel_status character varying(80) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: oms_status_mappings_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.oms_status_mappings_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: oms_status_mappings_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.oms_status_mappings_id_seq OWNED BY public.oms_status_mappings.id;


--
-- Name: otp_challenges; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.otp_challenges (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint,
    email character varying(255) NOT NULL,
    purpose character varying(40) NOT NULL,
    code_hash character varying(255) NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    attempts integer DEFAULT 0 NOT NULL,
    max_attempts integer DEFAULT 5 NOT NULL,
    consumed_at timestamp with time zone,
    last_sent_at timestamp with time zone DEFAULT now() NOT NULL,
    remember_device boolean DEFAULT false NOT NULL,
    device_name character varying(200),
    ip_address character varying(64),
    user_agent character varying(500),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    mobile character varying(20),
    channel character varying(16) DEFAULT 'EMAIL'::character varying NOT NULL,
    CONSTRAINT chk_otp_channel CHECK (((channel)::text = ANY ((ARRAY['EMAIL'::character varying, 'SMS'::character varying, 'WHATSAPP'::character varying])::text[]))),
    CONSTRAINT chk_otp_purpose CHECK (((purpose)::text = ANY ((ARRAY['REGISTER'::character varying, 'LOGIN'::character varying, 'VERIFY_EMAIL'::character varying, 'VERIFY_MOBILE'::character varying, 'UPDATE_MOBILE'::character varying])::text[])))
);


--
-- Name: otp_challenges_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.otp_challenges_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: otp_challenges_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.otp_challenges_id_seq OWNED BY public.otp_challenges.id;


--
-- Name: password_reset_tokens; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.password_reset_tokens (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    token_hash character varying(255) NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    used_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: password_reset_tokens_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.password_reset_tokens_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: password_reset_tokens_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.password_reset_tokens_id_seq OWNED BY public.password_reset_tokens.id;


--
-- Name: payment_transactions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.payment_transactions (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    plan_id bigint,
    plan_name character varying(40) NOT NULL,
    amount numeric(10,2) DEFAULT 0 NOT NULL,
    currency character varying(8) DEFAULT 'INR'::character varying NOT NULL,
    provider character varying(40) DEFAULT 'MANUAL'::character varying NOT NULL,
    reference character varying(120),
    type character varying(32) NOT NULL,
    status character varying(32) NOT NULL,
    billing_cycle character varying(20),
    notes character varying(500),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    base_amount numeric(10,2),
    service_charge numeric(10,2) DEFAULT 0 NOT NULL,
    gst_amount numeric(10,2) DEFAULT 0 NOT NULL,
    discount_amount numeric(10,2) DEFAULT 0 NOT NULL,
    promo_code character varying(40),
    company_gstin character varying(20),
    invoice_number character varying(40),
    gateway_link_id character varying(80),
    gateway_cf_link_id character varying(40),
    gateway_order_id character varying(120),
    gateway_payment_id character varying(120),
    paid_at timestamp with time zone,
    CONSTRAINT chk_payment_txn_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'REPORTED'::character varying, 'SUCCESS'::character varying, 'FAILED'::character varying, 'EXPIRED'::character varying])::text[]))),
    CONSTRAINT chk_payment_txn_type CHECK (((type)::text = ANY ((ARRAY['TRIAL'::character varying, 'CHECKOUT'::character varying, 'PAYMENT_SENT'::character varying, 'ACTIVATION'::character varying, 'PLAN_CHANGE'::character varying, 'DEACTIVATION'::character varying])::text[])))
);


--
-- Name: payment_transactions_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.payment_transactions_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: payment_transactions_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.payment_transactions_id_seq OWNED BY public.payment_transactions.id;


--
-- Name: payment_webhook_events; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.payment_webhook_events (
    id bigint NOT NULL,
    provider character varying(40) NOT NULL,
    event_key character varying(160) NOT NULL,
    event_type character varying(80),
    link_id character varying(80),
    payload_hash character varying(64),
    processed_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: payment_webhook_events_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.payment_webhook_events_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: payment_webhook_events_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.payment_webhook_events_id_seq OWNED BY public.payment_webhook_events.id;


--
-- Name: product_analysis; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.product_analysis (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    product_id bigint,
    user_id bigint NOT NULL,
    provider character varying(40) NOT NULL,
    model character varying(80) NOT NULL,
    request_data jsonb,
    response_data jsonb,
    overall_confidence numeric(5,4),
    status character varying(32) DEFAULT 'PENDING'::character varying NOT NULL,
    error_message text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_analysis_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'COMPLETED'::character varying, 'FAILED'::character varying])::text[])))
);


--
-- Name: product_analysis_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.product_analysis_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: product_analysis_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.product_analysis_id_seq OWNED BY public.product_analysis.id;


--
-- Name: product_attributes; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.product_attributes (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    product_id bigint NOT NULL,
    attribute_name character varying(120) NOT NULL,
    attribute_value text,
    confidence numeric(5,4),
    source character varying(32) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_attr_source CHECK (((source)::text = ANY ((ARRAY['AI'::character varying, 'USER'::character varying, 'MARKETPLACE'::character varying])::text[])))
);


--
-- Name: product_attributes_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.product_attributes_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: product_attributes_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.product_attributes_id_seq OWNED BY public.product_attributes.id;


--
-- Name: product_images; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.product_images (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    product_id bigint NOT NULL,
    image_url character varying(500) NOT NULL,
    storage_key character varying(255) NOT NULL,
    image_order integer DEFAULT 0 NOT NULL,
    is_primary boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: product_images_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.product_images_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: product_images_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.product_images_id_seq OWNED BY public.product_images.id;


--
-- Name: product_shoot_images; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.product_shoot_images (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    shoot_id bigint NOT NULL,
    kind character varying(32) NOT NULL,
    is_generated boolean DEFAULT false NOT NULL,
    storage_key character varying(255) NOT NULL,
    public_url text NOT NULL,
    content_type character varying(80) NOT NULL,
    sort_order integer DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: product_shoot_images_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.product_shoot_images_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: product_shoot_images_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.product_shoot_images_id_seq OWNED BY public.product_shoot_images.id;


--
-- Name: product_shoots; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.product_shoots (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    mode character varying(16) NOT NULL,
    model_age character varying(16) NOT NULL,
    marketplace boolean DEFAULT false NOT NULL,
    trial_limited boolean DEFAULT false NOT NULL,
    status character varying(16) NOT NULL,
    error_message text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_product_shoots_mode CHECK (((mode)::text = ANY ((ARRAY['SINGLE'::character varying, 'COMBO'::character varying])::text[]))),
    CONSTRAINT chk_product_shoots_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'COMPLETED'::character varying, 'PARTIAL'::character varying, 'FAILED'::character varying])::text[])))
);


--
-- Name: product_shoots_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.product_shoots_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: product_shoots_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.product_shoots_id_seq OWNED BY public.product_shoots.id;


--
-- Name: product_titles; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.product_titles (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    product_id bigint NOT NULL,
    title character varying(255) NOT NULL,
    is_selected boolean DEFAULT false NOT NULL,
    source character varying(32) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_title_source CHECK (((source)::text = ANY ((ARRAY['AI'::character varying, 'USER'::character varying, 'MARKETPLACE'::character varying])::text[])))
);


--
-- Name: product_titles_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.product_titles_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: product_titles_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.product_titles_id_seq OWNED BY public.product_titles.id;


--
-- Name: product_variants; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.product_variants (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    product_id bigint NOT NULL,
    sku character varying(80) NOT NULL,
    size_label character varying(40),
    color_label character varying(80),
    barcode character varying(80),
    price numeric(12,2),
    status character varying(32) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_product_variants_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])))
);


--
-- Name: product_variants_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.product_variants_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: product_variants_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.product_variants_id_seq OWNED BY public.product_variants.id;


--
-- Name: products; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.products (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    business_id bigint,
    name character varying(255),
    product_type character varying(120),
    category character varying(120),
    subcategory character varying(120),
    gender character varying(40),
    age_group character varying(40),
    primary_color character varying(80),
    pattern character varying(80),
    material character varying(80),
    sleeve_type character varying(80),
    neck_type character varying(80),
    collar_type character varying(80),
    fit character varying(80),
    occasion character varying(80),
    style character varying(80),
    description text,
    status character varying(32) DEFAULT 'DRAFT'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    sku character varying(80),
    base_price numeric(12,2),
    mrp numeric(12,2),
    CONSTRAINT chk_products_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'ACTIVE'::character varying, 'ARCHIVED'::character varying])::text[])))
);


--
-- Name: products_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.products_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: products_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.products_id_seq OWNED BY public.products.id;


--
-- Name: promo_campaign_delivery_logs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.promo_campaign_delivery_logs (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    recipient_id bigint NOT NULL,
    channel character varying(20) NOT NULL,
    status character varying(24) NOT NULL,
    provider character varying(40),
    provider_message_id character varying(120),
    error_message text,
    attempt_count integer DEFAULT 1 NOT NULL,
    idempotency_key character varying(120) NOT NULL,
    sent_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_promo_delivery_channel CHECK (((channel)::text = ANY ((ARRAY['EMAIL'::character varying, 'WHATSAPP'::character varying, 'SMS'::character varying])::text[]))),
    CONSTRAINT chk_promo_delivery_status CHECK (((status)::text = ANY ((ARRAY['SUBMITTED'::character varying, 'ACCEPTED'::character varying, 'DELIVERED'::character varying, 'FAILED'::character varying, 'SKIPPED'::character varying, 'BOUNCED'::character varying])::text[])))
);


--
-- Name: promo_campaign_delivery_logs_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.promo_campaign_delivery_logs_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: promo_campaign_delivery_logs_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.promo_campaign_delivery_logs_id_seq OWNED BY public.promo_campaign_delivery_logs.id;


--
-- Name: promo_campaign_images; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.promo_campaign_images (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    request_id bigint NOT NULL,
    storage_key character varying(512) NOT NULL,
    content_type character varying(120),
    original_name character varying(255),
    sort_order integer DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: promo_campaign_images_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.promo_campaign_images_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: promo_campaign_images_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.promo_campaign_images_id_seq OWNED BY public.promo_campaign_images.id;


--
-- Name: promo_campaign_payments; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.promo_campaign_payments (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    request_id bigint NOT NULL,
    provider character varying(40) DEFAULT 'CASHFREE'::character varying NOT NULL,
    order_id character varying(120) NOT NULL,
    payment_session_id character varying(255),
    amount_inr numeric(12,2) NOT NULL,
    status character varying(40) DEFAULT 'CREATED'::character varying NOT NULL,
    expires_at timestamp with time zone,
    paid_at timestamp with time zone,
    gateway_payment_id character varying(120),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    refund_id character varying(80),
    refund_amount_inr numeric(12,2),
    refund_status character varying(40),
    refunded_at timestamp with time zone,
    refund_note text,
    gateway_refund_id character varying(120),
    coupon_code character varying(40),
    discount_amount numeric(10,2) DEFAULT 0 NOT NULL,
    CONSTRAINT chk_promo_pay_status CHECK (((status)::text = ANY ((ARRAY['CREATED'::character varying, 'SENT'::character varying, 'PAID'::character varying, 'EXPIRED'::character varying, 'FAILED'::character varying, 'CANCELLED'::character varying, 'REFUND_PENDING'::character varying, 'REFUNDED'::character varying, 'REFUND_FAILED'::character varying])::text[])))
);


--
-- Name: promo_campaign_payments_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.promo_campaign_payments_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: promo_campaign_payments_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.promo_campaign_payments_id_seq OWNED BY public.promo_campaign_payments.id;


--
-- Name: promo_campaign_pricing_settings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.promo_campaign_pricing_settings (
    id bigint NOT NULL,
    profit_percent numeric(8,2) DEFAULT 10.00 NOT NULL,
    platform_fee_percent numeric(8,2) DEFAULT 1.00 NOT NULL,
    gst_percent numeric(8,2),
    minimum_charge_inr numeric(12,2) DEFAULT 0.00 NOT NULL,
    currency character varying(8) DEFAULT 'INR'::character varying NOT NULL,
    active boolean DEFAULT true NOT NULL,
    updated_by_user_id bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    email_provider_cost_inr numeric(10,4) DEFAULT 0.0500 NOT NULL,
    whatsapp_provider_cost_inr numeric(10,4) DEFAULT 0.9500 NOT NULL,
    sms_provider_cost_inr numeric(10,4) DEFAULT 0.2000 NOT NULL
);


--
-- Name: promo_campaign_pricing_settings_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.promo_campaign_pricing_settings_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: promo_campaign_pricing_settings_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.promo_campaign_pricing_settings_id_seq OWNED BY public.promo_campaign_pricing_settings.id;


--
-- Name: promo_campaign_rate_cards; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.promo_campaign_rate_cards (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    channel character varying(20) NOT NULL,
    audience_band character varying(20) NOT NULL,
    recurrence_count integer NOT NULL,
    interval_class character varying(32) NOT NULL,
    platform_cost_inr numeric(12,2) NOT NULL,
    active boolean DEFAULT true NOT NULL,
    version_label character varying(40) DEFAULT 'v1'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_promo_rate_audience CHECK (((audience_band)::text = ANY ((ARRAY['500'::character varying, '100'::character varying, '1000'::character varying, '10000'::character varying, '100000'::character varying, '1000000'::character varying, 'CUSTOM'::character varying, 'MAX'::character varying])::text[]))),
    CONSTRAINT chk_promo_rate_channel CHECK (((channel)::text = ANY ((ARRAY['EMAIL'::character varying, 'WHATSAPP'::character varying, 'SMS'::character varying])::text[]))),
    CONSTRAINT chk_promo_rate_interval CHECK (((interval_class)::text = ANY ((ARRAY['SAME_DAY'::character varying, 'NEXT_DAY'::character varying, 'PLUS_10_DAYS'::character varying, 'MONTHLY'::character varying, 'QUARTERLY'::character varying, 'HALF_YEARLY'::character varying, 'YEARLY'::character varying])::text[]))),
    CONSTRAINT chk_promo_rate_recurrence CHECK (((recurrence_count >= 1) AND (recurrence_count <= 52)))
);


--
-- Name: promo_campaign_rate_cards_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.promo_campaign_rate_cards_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: promo_campaign_rate_cards_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.promo_campaign_rate_cards_id_seq OWNED BY public.promo_campaign_rate_cards.id;


--
-- Name: promo_campaign_recipients; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.promo_campaign_recipients (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    request_id bigint NOT NULL,
    schedule_id bigint NOT NULL,
    user_id bigint,
    email_snapshot character varying(320),
    mobile_snapshot character varying(32),
    selection_reason character varying(255),
    status character varying(24) DEFAULT 'PENDING'::character varying NOT NULL,
    claimed_at timestamp with time zone,
    claimed_by character varying(80),
    processed_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_promo_recipient_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'CLAIMED'::character varying, 'SENT'::character varying, 'PARTIAL'::character varying, 'FAILED'::character varying, 'SKIPPED'::character varying])::text[])))
);


--
-- Name: promo_campaign_recipients_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.promo_campaign_recipients_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: promo_campaign_recipients_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.promo_campaign_recipients_id_seq OWNED BY public.promo_campaign_recipients.id;


--
-- Name: promo_campaign_requests; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.promo_campaign_requests (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    requester_user_id bigint NOT NULL,
    kind character varying(40) NOT NULL,
    description text NOT NULL,
    channels_csv character varying(80) NOT NULL,
    audience_band character varying(20) NOT NULL,
    recurrence_count integer NOT NULL,
    interval_class character varying(32) NOT NULL,
    status character varying(40) DEFAULT 'DRAFT'::character varying NOT NULL,
    platform_cost_inr numeric(12,2),
    profit_inr numeric(12,2),
    gst_inr numeric(12,2),
    payable_inr numeric(12,2),
    gst_rate numeric(6,2),
    rate_card_version character varying(40),
    quoted_at timestamp with time zone,
    reject_reason text,
    approved_by_user_id bigint,
    approved_at timestamp with time zone,
    submitted_at timestamp with time zone,
    paid_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    name character varying(200),
    objective character varying(120),
    promotional_title character varying(240),
    short_description character varying(500),
    landing_page_url character varying(1000),
    cta_text character varying(120),
    timezone character varying(64) DEFAULT 'Asia/Kolkata'::character varying,
    start_at timestamp with time zone,
    end_at timestamp with time zone,
    priority integer DEFAULT 0,
    coupon_code character varying(80),
    discount_details text,
    recipient_limit integer,
    registration_sort character varying(32) DEFAULT 'NEWEST_FIRST'::character varying,
    registered_from timestamp with time zone,
    registered_to timestamp with time zone,
    interest_match_mode character varying(8) DEFAULT 'OR'::character varying,
    account_types_csv character varying(200),
    states_csv character varying(1000),
    cities_csv character varying(1000),
    countries_csv character varying(400),
    interest_ids_csv character varying(2000),
    platform_fee_inr numeric(12,2),
    review_comment text,
    estimated_audience integer,
    audience_confirmed_at timestamp with time zone,
    mid_join_date timestamp with time zone,
    sms_template_shape character varying(16),
    sms_greeting character varying(30),
    audience_mode character varying(16) DEFAULT 'FILTER'::character varying NOT NULL,
    target_user_ids jsonb DEFAULT '[]'::jsonb NOT NULL,
    CONSTRAINT chk_promo_req_audience CHECK (((audience_band)::text = ANY ((ARRAY['500'::character varying, '100'::character varying, '1000'::character varying, '10000'::character varying, '100000'::character varying, '1000000'::character varying, 'CUSTOM'::character varying, 'MAX'::character varying])::text[]))),
    CONSTRAINT chk_promo_req_audience_mode CHECK (((audience_mode)::text = ANY ((ARRAY['FILTER'::character varying, 'SELECTED'::character varying])::text[]))),
    CONSTRAINT chk_promo_req_interest_mode CHECK (((interest_match_mode IS NULL) OR ((interest_match_mode)::text = ANY ((ARRAY['OR'::character varying, 'AND'::character varying])::text[])))),
    CONSTRAINT chk_promo_req_interval CHECK (((interval_class)::text = ANY ((ARRAY['SAME_DAY'::character varying, 'NEXT_DAY'::character varying, 'PLUS_10_DAYS'::character varying, 'MONTHLY'::character varying, 'QUARTERLY'::character varying, 'HALF_YEARLY'::character varying, 'YEARLY'::character varying])::text[]))),
    CONSTRAINT chk_promo_req_kind CHECK (((kind)::text = ANY ((ARRAY['STORE_FLAT_DISCOUNT'::character varying, 'NEWLY_LAUNCH_PRODUCT'::character varying, 'SUPPLIER_PRODUCT'::character varying, 'NEW_SUPPLIER'::character varying, 'NEW_COMPANY'::character varying, 'CATEGORY_ELECTRONICS'::character varying, 'CATEGORY_GENERAL'::character varying, 'SEASONAL_OFFER'::character varying, 'CUSTOM_PROMO'::character varying, 'SPECIAL_OFFER'::character varying, 'PRODUCT_PROMOTION'::character varying, 'STORE_PROMOTION'::character varying, 'GENERAL_ANNOUNCEMENT'::character varying, 'FESTIVAL_SEASONAL'::character varying])::text[]))),
    CONSTRAINT chk_promo_req_recurrence CHECK (((recurrence_count >= 1) AND (recurrence_count <= 52))),
    CONSTRAINT chk_promo_req_reg_sort CHECK (((registration_sort IS NULL) OR ((registration_sort)::text = ANY ((ARRAY['NEWEST_FIRST'::character varying, 'OLDEST_FIRST'::character varying, 'ALL'::character varying, 'ASCENDING'::character varying, 'DESCENDING'::character varying, 'MID_FROM_DATE'::character varying])::text[])))),
    CONSTRAINT chk_promo_req_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'PENDING_APPROVAL'::character varying, 'CHANGES_REQUESTED'::character varying, 'REJECTED'::character varying, 'APPROVED_AWAITING_PAYMENT'::character varying, 'PAYMENT_EXPIRED'::character varying, 'PAID'::character varying, 'SCHEDULED'::character varying, 'RUNNING'::character varying, 'PAUSED'::character varying, 'COMPLETED'::character varying, 'FAILED'::character varying, 'CANCELLED'::character varying])::text[])))
);


--
-- Name: COLUMN promo_campaign_requests.sms_template_shape; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.promo_campaign_requests.sms_template_shape IS 'CONTENT or LINK — India DLT approved promo shell';


--
-- Name: COLUMN promo_campaign_requests.sms_greeting; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.promo_campaign_requests.sms_greeting IS 'Short alphanumeric greeting for CONTENT shell (max 30)';


--
-- Name: promo_campaign_requests_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.promo_campaign_requests_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: promo_campaign_requests_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.promo_campaign_requests_id_seq OWNED BY public.promo_campaign_requests.id;


--
-- Name: promo_campaign_reviews; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.promo_campaign_reviews (
    id bigint NOT NULL,
    request_id bigint NOT NULL,
    action character varying(40) NOT NULL,
    comment text,
    actor_user_id bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_promo_review_action CHECK (((action)::text = ANY ((ARRAY['REQUEST_CHANGES'::character varying, 'APPROVE'::character varying, 'REJECT'::character varying, 'RESUBMIT'::character varying, 'PAUSE'::character varying, 'RESUME'::character varying])::text[])))
);


--
-- Name: promo_campaign_reviews_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.promo_campaign_reviews_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: promo_campaign_reviews_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.promo_campaign_reviews_id_seq OWNED BY public.promo_campaign_reviews.id;


--
-- Name: promo_campaign_schedules; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.promo_campaign_schedules (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    request_id bigint NOT NULL,
    wave_index integer NOT NULL,
    run_at timestamp with time zone NOT NULL,
    status character varying(32) DEFAULT 'PENDING'::character varying NOT NULL,
    sent_count integer DEFAULT 0 NOT NULL,
    failed_count integer DEFAULT 0 NOT NULL,
    last_error text,
    started_at timestamp with time zone,
    finished_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_promo_schedule_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'RUNNING'::character varying, 'COMPLETED'::character varying, 'FAILED'::character varying, 'CANCELLED'::character varying])::text[])))
);


--
-- Name: promo_campaign_schedules_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.promo_campaign_schedules_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: promo_campaign_schedules_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.promo_campaign_schedules_id_seq OWNED BY public.promo_campaign_schedules.id;


--
-- Name: promo_campaign_status_events; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.promo_campaign_status_events (
    id bigint NOT NULL,
    request_id bigint NOT NULL,
    from_status character varying(40),
    to_status character varying(40) NOT NULL,
    actor_user_id bigint,
    note text,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: promo_campaign_status_events_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.promo_campaign_status_events_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: promo_campaign_status_events_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.promo_campaign_status_events_id_seq OWNED BY public.promo_campaign_status_events.id;


--
-- Name: referral_codes; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.referral_codes (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint,
    code character varying(40) NOT NULL,
    discount_type character varying(20) NOT NULL,
    discount_value numeric(10,2) NOT NULL,
    trial_days integer DEFAULT 0 NOT NULL,
    description character varying(255),
    status character varying(32) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_ref_discount CHECK (((discount_type)::text = ANY ((ARRAY['PERCENT'::character varying, 'FIXED'::character varying, 'TRIAL'::character varying])::text[])))
);


--
-- Name: referral_codes_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.referral_codes_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: referral_codes_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.referral_codes_id_seq OWNED BY public.referral_codes.id;


--
-- Name: referrals; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.referrals (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    referrer_user_id bigint,
    referred_user_id bigint NOT NULL,
    referral_code character varying(40) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    status character varying(24) DEFAULT 'PENDING_VERIFICATION'::character varying NOT NULL,
    rewarded_at timestamp with time zone,
    reward_coupon_id bigint
);


--
-- Name: referrals_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.referrals_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: referrals_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.referrals_id_seq OWNED BY public.referrals.id;


--
-- Name: service_health_status; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.service_health_status (
    id bigint NOT NULL,
    service_name character varying(64) NOT NULL,
    display_name character varying(120) NOT NULL,
    health_url character varying(512) NOT NULL,
    status character varying(24) DEFAULT 'UNKNOWN'::character varying NOT NULL,
    http_status integer,
    response_time_ms bigint,
    consecutive_failures integer DEFAULT 0 NOT NULL,
    last_error text,
    last_checked_at timestamp with time zone,
    last_up_at timestamp with time zone,
    last_down_at timestamp with time zone,
    last_alert_sent_at timestamp with time zone,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: service_health_status_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.service_health_status_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: service_health_status_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.service_health_status_id_seq OWNED BY public.service_health_status.id;


--
-- Name: service_incident_log; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.service_incident_log (
    id bigint NOT NULL,
    service_name character varying(64) NOT NULL,
    event_type character varying(24) NOT NULL,
    severity character varying(24) DEFAULT 'CRITICAL'::character varying NOT NULL,
    title character varying(255) NOT NULL,
    message text,
    trace_id character varying(64),
    request_path character varying(512),
    exception_class character varying(255),
    stack_trace text,
    notified_email boolean DEFAULT false NOT NULL,
    notified_whatsapp boolean DEFAULT false NOT NULL,
    resolved boolean DEFAULT false NOT NULL,
    resolved_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: service_incident_log_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.service_incident_log_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: service_incident_log_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.service_incident_log_id_seq OWNED BY public.service_incident_log.id;


--
-- Name: site_settings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.site_settings (
    id bigint NOT NULL,
    site_key character varying(40) DEFAULT 'default'::character varying NOT NULL,
    site_name character varying(120) NOT NULL,
    tagline character varying(255),
    hero_title text NOT NULL,
    hero_subtitle text,
    logo_url character varying(500),
    primary_color character varying(20),
    accent_color character varying(20),
    hero_background character varying(20),
    footer_text text,
    support_email character varying(255) NOT NULL,
    support_phone character varying(40),
    enquiry_enabled boolean DEFAULT true NOT NULL,
    enquiry_intro text,
    enquiry_success_message text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    mail_from_email character varying(255),
    mail_from_name character varying(120)
);


--
-- Name: site_settings_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.site_settings_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: site_settings_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.site_settings_id_seq OWNED BY public.site_settings.id;


--
-- Name: store_seat_payments; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.store_seat_payments (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    request_uuid uuid NOT NULL,
    store_number bigint NOT NULL,
    owner_user_id bigint NOT NULL,
    extra_seats integer NOT NULL,
    amount_inr numeric(12,2) NOT NULL,
    order_id character varying(80) NOT NULL,
    payment_session_id character varying(255),
    checkout_url text,
    status character varying(32) DEFAULT 'CREATED'::character varying NOT NULL,
    gateway_payment_id character varying(80),
    expires_at timestamp with time zone NOT NULL,
    paid_at timestamp with time zone,
    created_by bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_store_seat_payments_amount CHECK ((amount_inr > (0)::numeric)),
    CONSTRAINT chk_store_seat_payments_extra CHECK ((extra_seats >= 1)),
    CONSTRAINT chk_store_seat_payments_status CHECK (((status)::text = ANY ((ARRAY['CREATED'::character varying, 'SENT'::character varying, 'PAID'::character varying, 'EXPIRED'::character varying, 'CANCELLED'::character varying])::text[])))
);


--
-- Name: store_seat_payments_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.store_seat_payments_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: store_seat_payments_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.store_seat_payments_id_seq OWNED BY public.store_seat_payments.id;


--
-- Name: subscription_plans; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.subscription_plans (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    name character varying(40) NOT NULL,
    price numeric(10,2) DEFAULT 0 NOT NULL,
    billing_cycle character varying(20) DEFAULT 'MONTHLY'::character varying NOT NULL,
    features_json jsonb DEFAULT '{}'::jsonb NOT NULL,
    status character varying(32) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: subscription_plans_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.subscription_plans_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: subscription_plans_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.subscription_plans_id_seq OWNED BY public.subscription_plans.id;


--
-- Name: subscriptions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.subscriptions (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    plan_id bigint NOT NULL,
    status character varying(32) DEFAULT 'ACTIVE'::character varying NOT NULL,
    start_date date NOT NULL,
    end_date date,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    trial_started_at timestamp with time zone,
    pending_plan_id bigint,
    pending_promo_code character varying(40),
    pending_base_amount numeric(10,2),
    pending_discount_amount numeric(10,2),
    pending_service_charge numeric(10,2),
    pending_gst_amount numeric(10,2),
    pending_total_amount numeric(10,2),
    CONSTRAINT chk_sub_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'CANCELLED'::character varying, 'EXPIRED'::character varying, 'TRIAL'::character varying, 'PAYMENT_PENDING'::character varying])::text[])))
);


--
-- Name: subscriptions_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.subscriptions_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: subscriptions_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.subscriptions_id_seq OWNED BY public.subscriptions.id;


--
-- Name: third_party_integration; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.third_party_integration (
    id bigint NOT NULL,
    service_key character varying(64) NOT NULL,
    display_name character varying(120) NOT NULL,
    vendor character varying(120) NOT NULL,
    category character varying(64) NOT NULL,
    description text DEFAULT ''::text NOT NULL,
    menu_features jsonb DEFAULT '[]'::jsonb NOT NULL,
    microservices jsonb DEFAULT '[]'::jsonb NOT NULL,
    portal_url character varying(512) DEFAULT ''::character varying NOT NULL,
    docs_url character varying(512) DEFAULT ''::character varying NOT NULL,
    wallet_balance numeric(14,2),
    wallet_currency character varying(8) DEFAULT 'INR'::character varying NOT NULL,
    warning_threshold numeric(14,2),
    critical_threshold numeric(14,2),
    subscription_ends_on date,
    notes text DEFAULT ''::text NOT NULL,
    sort_order integer DEFAULT 100 NOT NULL,
    active boolean DEFAULT true NOT NULL,
    last_reviewed_at timestamp with time zone,
    updated_by_user_id bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: third_party_integration_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.third_party_integration_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: third_party_integration_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.third_party_integration_id_seq OWNED BY public.third_party_integration.id;


--
-- Name: tip_video_comments; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tip_video_comments (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    tip_video_id bigint NOT NULL,
    user_id bigint NOT NULL,
    parent_id bigint,
    body text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_tip_video_comments_body CHECK (((char_length(btrim(body)) >= 1) AND (char_length(btrim(body)) <= 4000)))
);


--
-- Name: tip_video_comments_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.tip_video_comments_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: tip_video_comments_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.tip_video_comments_id_seq OWNED BY public.tip_video_comments.id;


--
-- Name: tip_video_settings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tip_video_settings (
    id bigint NOT NULL,
    settings_key character varying(40) NOT NULL,
    max_count integer DEFAULT 5 NOT NULL,
    max_total_bytes bigint DEFAULT 524288000 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_tip_video_settings_max_bytes CHECK (((max_total_bytes >= 1048576) AND (max_total_bytes <= '10737418240'::bigint))),
    CONSTRAINT chk_tip_video_settings_max_count CHECK (((max_count >= 1) AND (max_count <= 50)))
);


--
-- Name: tip_video_settings_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.tip_video_settings_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: tip_video_settings_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.tip_video_settings_id_seq OWNED BY public.tip_video_settings.id;


--
-- Name: tip_videos; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.tip_videos (
    id bigint NOT NULL,
    uuid uuid NOT NULL,
    title character varying(200) NOT NULL,
    storage_key character varying(255) NOT NULL,
    public_url character varying(500) NOT NULL,
    content_type character varying(100) NOT NULL,
    size_bytes bigint NOT NULL,
    uploaded_by_user_id bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    kind character varying(32) DEFAULT 'ECOMMERCE_TUTORIAL'::character varying NOT NULL,
    language character varying(8) DEFAULT 'EN'::character varying NOT NULL,
    series_key uuid NOT NULL,
    CONSTRAINT chk_tip_videos_kind CHECK (((kind)::text = ANY ((ARRAY['APP_GUIDE'::character varying, 'ECOMMERCE_TUTORIAL'::character varying])::text[]))),
    CONSTRAINT chk_tip_videos_size CHECK ((size_bytes > 0))
);


--
-- Name: tip_videos_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.tip_videos_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: tip_videos_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.tip_videos_id_seq OWNED BY public.tip_videos.id;


--
-- Name: trending_feed_items; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.trending_feed_items (
    id bigint NOT NULL,
    marketplace character varying(16) NOT NULL,
    category_key character varying(64) NOT NULL,
    rank_index integer NOT NULL,
    external_id character varying(128) NOT NULL,
    title character varying(500) NOT NULL,
    brand character varying(160),
    price_label character varying(64),
    mrp_label character varying(64),
    rating character varying(32),
    review_count character varying(32),
    image_url text,
    product_url text NOT NULL,
    fetched_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_trending_feed_marketplace CHECK (((marketplace)::text = ANY ((ARRAY['FLIPKART'::character varying, 'MEESHO'::character varying, 'AMAZON'::character varying])::text[])))
);


--
-- Name: trending_feed_items_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.trending_feed_items_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: trending_feed_items_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.trending_feed_items_id_seq OWNED BY public.trending_feed_items.id;


--
-- Name: trending_feed_state; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.trending_feed_state (
    id bigint NOT NULL,
    marketplace character varying(16) NOT NULL,
    category_key character varying(64) NOT NULL,
    next_cursor text,
    next_page integer DEFAULT 1 NOT NULL,
    item_count integer DEFAULT 0 NOT NULL,
    fetched_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_trending_feed_state_marketplace CHECK (((marketplace)::text = ANY ((ARRAY['FLIPKART'::character varying, 'MEESHO'::character varying, 'AMAZON'::character varying])::text[])))
);


--
-- Name: trending_feed_state_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.trending_feed_state_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: trending_feed_state_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.trending_feed_state_id_seq OWNED BY public.trending_feed_state.id;


--
-- Name: user_feature_access; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_feature_access (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    feature_key character varying(80) NOT NULL,
    enabled boolean DEFAULT true NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: user_feature_access_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.user_feature_access_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: user_feature_access_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.user_feature_access_id_seq OWNED BY public.user_feature_access.id;


--
-- Name: user_interest_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_interest_history (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    interest_id bigint NOT NULL,
    action character varying(20) NOT NULL,
    source character varying(40) NOT NULL,
    actor_user_id bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_user_interest_hist_action CHECK (((action)::text = ANY ((ARRAY['ADDED'::character varying, 'REMOVED'::character varying, 'UPDATED'::character varying])::text[])))
);


--
-- Name: user_interest_history_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.user_interest_history_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: user_interest_history_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.user_interest_history_id_seq OWNED BY public.user_interest_history.id;


--
-- Name: user_interests; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_interests (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    interest_id bigint NOT NULL,
    source character varying(40) DEFAULT 'PROFILE'::character varying NOT NULL,
    score numeric(6,2) DEFAULT 1.00 NOT NULL,
    first_observed_at timestamp with time zone DEFAULT now() NOT NULL,
    last_observed_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_user_interest_source CHECK (((source)::text = ANY ((ARRAY['REGISTRATION'::character varying, 'PROFILE'::character varying, 'PURCHASE'::character varying, 'WISHLIST'::character varying, 'BROWSE'::character varying, 'SEARCH'::character varying, 'ADMIN'::character varying])::text[])))
);


--
-- Name: user_interests_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.user_interests_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: user_interests_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.user_interests_id_seq OWNED BY public.user_interests.id;


--
-- Name: user_notifications; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_notifications (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    category character varying(40) DEFAULT 'CAMPAIGN'::character varying NOT NULL,
    title character varying(200) NOT NULL,
    body text,
    deep_link character varying(500),
    payload_json text,
    read_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: user_notifications_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.user_notifications_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: user_notifications_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.user_notifications_id_seq OWNED BY public.user_notifications.id;


--
-- Name: user_reward_coupons; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_reward_coupons (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    owner_user_id bigint NOT NULL,
    referral_id bigint,
    code character varying(40) NOT NULL,
    discount_type character varying(20) NOT NULL,
    discount_value numeric(10,2) NOT NULL,
    max_discount numeric(10,2),
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    reserved_for_order character varying(120),
    reserved_at timestamp with time zone,
    used_at timestamp with time zone,
    used_payment_type character varying(32),
    used_reference character varying(120),
    discount_applied numeric(10,2),
    expires_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_reward_coupon_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'RESERVED'::character varying, 'USED'::character varying, 'EXPIRED'::character varying, 'REVOKED'::character varying])::text[]))),
    CONSTRAINT chk_reward_coupon_type CHECK (((discount_type)::text = ANY ((ARRAY['PERCENT'::character varying, 'FIXED'::character varying])::text[]))),
    CONSTRAINT chk_reward_coupon_value CHECK ((discount_value > (0)::numeric))
);


--
-- Name: user_reward_coupons_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.user_reward_coupons_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: user_reward_coupons_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.user_reward_coupons_id_seq OWNED BY public.user_reward_coupons.id;


--
-- Name: user_sessions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_sessions (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    user_id bigint NOT NULL,
    refresh_token_hash character varying(255) NOT NULL,
    device_name character varying(200),
    ip_address character varying(64),
    user_agent character varying(500),
    trusted_device boolean DEFAULT false NOT NULL,
    revoked boolean DEFAULT false NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    last_used_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: user_sessions_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.user_sessions_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: user_sessions_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.user_sessions_id_seq OWNED BY public.user_sessions.id;


--
-- Name: user_trending_products; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_trending_products (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    marketplace character varying(16) NOT NULL,
    category_key character varying(64) NOT NULL,
    page_index integer NOT NULL,
    slot integer NOT NULL,
    external_id character varying(128) NOT NULL,
    title character varying(500) NOT NULL,
    brand character varying(160),
    price_label character varying(64),
    mrp_label character varying(64),
    rating character varying(32),
    review_count character varying(32),
    image_url text,
    product_url text NOT NULL,
    seen_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_user_trending_marketplace CHECK (((marketplace)::text = ANY ((ARRAY['FLIPKART'::character varying, 'MEESHO'::character varying, 'AMAZON'::character varying])::text[]))),
    CONSTRAINT chk_user_trending_slot CHECK (((slot >= 0) AND (slot < 10)))
);


--
-- Name: user_trending_products_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.user_trending_products_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: user_trending_products_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.user_trending_products_id_seq OWNED BY public.user_trending_products.id;


--
-- Name: users; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.users (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    name character varying(120) NOT NULL,
    email character varying(255) NOT NULL,
    mobile character varying(20),
    password_hash character varying(255),
    role character varying(32) DEFAULT 'SELLER'::character varying NOT NULL,
    status character varying(32) DEFAULT 'ACTIVE'::character varying NOT NULL,
    email_verified boolean DEFAULT false NOT NULL,
    mobile_verified boolean DEFAULT false NOT NULL,
    preferred_ai_provider character varying(32),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    username character varying(80),
    preferred_locale character varying(16) DEFAULT 'en'::character varying NOT NULL,
    deactivated_at timestamp with time zone,
    terms_accepted_at timestamp with time zone,
    terms_version character varying(40),
    google_sub character varying(255),
    auth_provider character varying(32) DEFAULT 'LOCAL'::character varying NOT NULL,
    CONSTRAINT chk_users_role CHECK (((role)::text = ANY ((ARRAY['SUPERADMIN'::character varying, 'ADMIN'::character varying, 'USER'::character varying, 'SELLER'::character varying, 'TEAM_MEMBER'::character varying])::text[]))),
    CONSTRAINT chk_users_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'DISABLED'::character varying, 'PENDING'::character varying])::text[])))
);


--
-- Name: COLUMN users.terms_accepted_at; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.users.terms_accepted_at IS 'When the user accepted Terms of Service / Privacy Policy';


--
-- Name: COLUMN users.terms_version; Type: COMMENT; Schema: public; Owner: -
--

COMMENT ON COLUMN public.users.terms_version IS 'Legal document version string accepted at registration';


--
-- Name: users_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.users_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: users_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.users_id_seq OWNED BY public.users.id;


--
-- Name: audit_logs id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_logs ALTER COLUMN id SET DEFAULT nextval('public.audit_logs_id_seq'::regclass);


--
-- Name: autofill_profiles id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.autofill_profiles ALTER COLUMN id SET DEFAULT nextval('public.autofill_profiles_id_seq'::regclass);


--
-- Name: billing_promo_codes id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.billing_promo_codes ALTER COLUMN id SET DEFAULT nextval('public.billing_promo_codes_id_seq'::regclass);


--
-- Name: billing_settings id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.billing_settings ALTER COLUMN id SET DEFAULT nextval('public.billing_settings_id_seq'::regclass);


--
-- Name: businesses id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.businesses ALTER COLUMN id SET DEFAULT nextval('public.businesses_id_seq'::regclass);


--
-- Name: campaign_run_items id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.campaign_run_items ALTER COLUMN id SET DEFAULT nextval('public.campaign_run_items_id_seq'::regclass);


--
-- Name: campaign_runs id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.campaign_runs ALTER COLUMN id SET DEFAULT nextval('public.campaign_runs_id_seq'::regclass);


--
-- Name: coupon_program_settings id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.coupon_program_settings ALTER COLUMN id SET DEFAULT nextval('public.coupon_program_settings_id_seq'::regclass);


--
-- Name: email_templates id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_templates ALTER COLUMN id SET DEFAULT nextval('public.email_templates_id_seq'::regclass);


--
-- Name: email_verification_tokens id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_verification_tokens ALTER COLUMN id SET DEFAULT nextval('public.email_verification_tokens_id_seq'::regclass);


--
-- Name: enquiries id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.enquiries ALTER COLUMN id SET DEFAULT nextval('public.enquiries_id_seq'::regclass);


--
-- Name: extension_activity_logs id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_activity_logs ALTER COLUMN id SET DEFAULT nextval('public.extension_activity_logs_id_seq'::regclass);


--
-- Name: extension_devices id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_devices ALTER COLUMN id SET DEFAULT nextval('public.extension_devices_id_seq'::regclass);


--
-- Name: extension_inventory_photos id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_inventory_photos ALTER COLUMN id SET DEFAULT nextval('public.extension_inventory_photos_id_seq'::regclass);


--
-- Name: gcp_cloud_payment id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.gcp_cloud_payment ALTER COLUMN id SET DEFAULT nextval('public.gcp_cloud_payment_id_seq'::regclass);


--
-- Name: geo_cities id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_cities ALTER COLUMN id SET DEFAULT nextval('public.geo_cities_id_seq'::regclass);


--
-- Name: geo_states id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_states ALTER COLUMN id SET DEFAULT nextval('public.geo_states_id_seq'::regclass);


--
-- Name: interest_categories id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.interest_categories ALTER COLUMN id SET DEFAULT nextval('public.interest_categories_id_seq'::regclass);


--
-- Name: inventory_levels id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inventory_levels ALTER COLUMN id SET DEFAULT nextval('public.inventory_levels_id_seq'::regclass);


--
-- Name: inventory_movements id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inventory_movements ALTER COLUMN id SET DEFAULT nextval('public.inventory_movements_id_seq'::regclass);


--
-- Name: listing_templates id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.listing_templates ALTER COLUMN id SET DEFAULT nextval('public.listing_templates_id_seq'::regclass);


--
-- Name: marketing_consents id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketing_consents ALTER COLUMN id SET DEFAULT nextval('public.marketing_consents_id_seq'::regclass);


--
-- Name: marketplace_attribute_mappings id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_attribute_mappings ALTER COLUMN id SET DEFAULT nextval('public.marketplace_attribute_mappings_id_seq'::regclass);


--
-- Name: marketplace_channel_orders id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_channel_orders ALTER COLUMN id SET DEFAULT nextval('public.marketplace_channel_orders_id_seq'::regclass);


--
-- Name: marketplace_connections id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_connections ALTER COLUMN id SET DEFAULT nextval('public.marketplace_connections_id_seq'::regclass);


--
-- Name: marketplace_listings id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_listings ALTER COLUMN id SET DEFAULT nextval('public.marketplace_listings_id_seq'::regclass);


--
-- Name: marketplace_sync_runs id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_sync_runs ALTER COLUMN id SET DEFAULT nextval('public.marketplace_sync_runs_id_seq'::regclass);


--
-- Name: notification_templates id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notification_templates ALTER COLUMN id SET DEFAULT nextval('public.notification_templates_id_seq'::regclass);


--
-- Name: oms_auto_actions id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_auto_actions ALTER COLUMN id SET DEFAULT nextval('public.oms_auto_actions_id_seq'::regclass);


--
-- Name: oms_courier_shipments id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_courier_shipments ALTER COLUMN id SET DEFAULT nextval('public.oms_courier_shipments_id_seq'::regclass);


--
-- Name: oms_status_mappings id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_status_mappings ALTER COLUMN id SET DEFAULT nextval('public.oms_status_mappings_id_seq'::regclass);


--
-- Name: otp_challenges id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.otp_challenges ALTER COLUMN id SET DEFAULT nextval('public.otp_challenges_id_seq'::regclass);


--
-- Name: password_reset_tokens id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_tokens ALTER COLUMN id SET DEFAULT nextval('public.password_reset_tokens_id_seq'::regclass);


--
-- Name: payment_transactions id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.payment_transactions ALTER COLUMN id SET DEFAULT nextval('public.payment_transactions_id_seq'::regclass);


--
-- Name: payment_webhook_events id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.payment_webhook_events ALTER COLUMN id SET DEFAULT nextval('public.payment_webhook_events_id_seq'::regclass);


--
-- Name: product_analysis id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_analysis ALTER COLUMN id SET DEFAULT nextval('public.product_analysis_id_seq'::regclass);


--
-- Name: product_attributes id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_attributes ALTER COLUMN id SET DEFAULT nextval('public.product_attributes_id_seq'::regclass);


--
-- Name: product_images id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_images ALTER COLUMN id SET DEFAULT nextval('public.product_images_id_seq'::regclass);


--
-- Name: product_shoot_images id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_shoot_images ALTER COLUMN id SET DEFAULT nextval('public.product_shoot_images_id_seq'::regclass);


--
-- Name: product_shoots id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_shoots ALTER COLUMN id SET DEFAULT nextval('public.product_shoots_id_seq'::regclass);


--
-- Name: product_titles id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_titles ALTER COLUMN id SET DEFAULT nextval('public.product_titles_id_seq'::regclass);


--
-- Name: product_variants id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_variants ALTER COLUMN id SET DEFAULT nextval('public.product_variants_id_seq'::regclass);


--
-- Name: products id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.products ALTER COLUMN id SET DEFAULT nextval('public.products_id_seq'::regclass);


--
-- Name: promo_campaign_delivery_logs id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_delivery_logs ALTER COLUMN id SET DEFAULT nextval('public.promo_campaign_delivery_logs_id_seq'::regclass);


--
-- Name: promo_campaign_images id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_images ALTER COLUMN id SET DEFAULT nextval('public.promo_campaign_images_id_seq'::regclass);


--
-- Name: promo_campaign_payments id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_payments ALTER COLUMN id SET DEFAULT nextval('public.promo_campaign_payments_id_seq'::regclass);


--
-- Name: promo_campaign_pricing_settings id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_pricing_settings ALTER COLUMN id SET DEFAULT nextval('public.promo_campaign_pricing_settings_id_seq'::regclass);


--
-- Name: promo_campaign_rate_cards id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_rate_cards ALTER COLUMN id SET DEFAULT nextval('public.promo_campaign_rate_cards_id_seq'::regclass);


--
-- Name: promo_campaign_recipients id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_recipients ALTER COLUMN id SET DEFAULT nextval('public.promo_campaign_recipients_id_seq'::regclass);


--
-- Name: promo_campaign_requests id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_requests ALTER COLUMN id SET DEFAULT nextval('public.promo_campaign_requests_id_seq'::regclass);


--
-- Name: promo_campaign_reviews id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_reviews ALTER COLUMN id SET DEFAULT nextval('public.promo_campaign_reviews_id_seq'::regclass);


--
-- Name: promo_campaign_schedules id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_schedules ALTER COLUMN id SET DEFAULT nextval('public.promo_campaign_schedules_id_seq'::regclass);


--
-- Name: promo_campaign_status_events id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_status_events ALTER COLUMN id SET DEFAULT nextval('public.promo_campaign_status_events_id_seq'::regclass);


--
-- Name: referral_codes id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.referral_codes ALTER COLUMN id SET DEFAULT nextval('public.referral_codes_id_seq'::regclass);


--
-- Name: referrals id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.referrals ALTER COLUMN id SET DEFAULT nextval('public.referrals_id_seq'::regclass);


--
-- Name: service_health_status id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.service_health_status ALTER COLUMN id SET DEFAULT nextval('public.service_health_status_id_seq'::regclass);


--
-- Name: service_incident_log id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.service_incident_log ALTER COLUMN id SET DEFAULT nextval('public.service_incident_log_id_seq'::regclass);


--
-- Name: site_settings id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.site_settings ALTER COLUMN id SET DEFAULT nextval('public.site_settings_id_seq'::regclass);


--
-- Name: store_seat_payments id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.store_seat_payments ALTER COLUMN id SET DEFAULT nextval('public.store_seat_payments_id_seq'::regclass);


--
-- Name: subscription_plans id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subscription_plans ALTER COLUMN id SET DEFAULT nextval('public.subscription_plans_id_seq'::regclass);


--
-- Name: subscriptions id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subscriptions ALTER COLUMN id SET DEFAULT nextval('public.subscriptions_id_seq'::regclass);


--
-- Name: third_party_integration id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.third_party_integration ALTER COLUMN id SET DEFAULT nextval('public.third_party_integration_id_seq'::regclass);


--
-- Name: tip_video_comments id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_video_comments ALTER COLUMN id SET DEFAULT nextval('public.tip_video_comments_id_seq'::regclass);


--
-- Name: tip_video_settings id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_video_settings ALTER COLUMN id SET DEFAULT nextval('public.tip_video_settings_id_seq'::regclass);


--
-- Name: tip_videos id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_videos ALTER COLUMN id SET DEFAULT nextval('public.tip_videos_id_seq'::regclass);


--
-- Name: trending_feed_items id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trending_feed_items ALTER COLUMN id SET DEFAULT nextval('public.trending_feed_items_id_seq'::regclass);


--
-- Name: trending_feed_state id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trending_feed_state ALTER COLUMN id SET DEFAULT nextval('public.trending_feed_state_id_seq'::regclass);


--
-- Name: user_feature_access id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_feature_access ALTER COLUMN id SET DEFAULT nextval('public.user_feature_access_id_seq'::regclass);


--
-- Name: user_interest_history id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_interest_history ALTER COLUMN id SET DEFAULT nextval('public.user_interest_history_id_seq'::regclass);


--
-- Name: user_interests id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_interests ALTER COLUMN id SET DEFAULT nextval('public.user_interests_id_seq'::regclass);


--
-- Name: user_notifications id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_notifications ALTER COLUMN id SET DEFAULT nextval('public.user_notifications_id_seq'::regclass);


--
-- Name: user_reward_coupons id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_reward_coupons ALTER COLUMN id SET DEFAULT nextval('public.user_reward_coupons_id_seq'::regclass);


--
-- Name: user_sessions id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_sessions ALTER COLUMN id SET DEFAULT nextval('public.user_sessions_id_seq'::regclass);


--
-- Name: user_trending_products id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_trending_products ALTER COLUMN id SET DEFAULT nextval('public.user_trending_products_id_seq'::regclass);


--
-- Name: users id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users ALTER COLUMN id SET DEFAULT nextval('public.users_id_seq'::regclass);


--
-- Name: audit_logs audit_logs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_logs
    ADD CONSTRAINT audit_logs_pkey PRIMARY KEY (id);


--
-- Name: audit_logs audit_logs_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_logs
    ADD CONSTRAINT audit_logs_uuid_key UNIQUE (uuid);


--
-- Name: autofill_profiles autofill_profiles_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.autofill_profiles
    ADD CONSTRAINT autofill_profiles_pkey PRIMARY KEY (id);


--
-- Name: autofill_profiles autofill_profiles_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.autofill_profiles
    ADD CONSTRAINT autofill_profiles_uuid_key UNIQUE (uuid);


--
-- Name: billing_promo_codes billing_promo_codes_code_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.billing_promo_codes
    ADD CONSTRAINT billing_promo_codes_code_key UNIQUE (code);


--
-- Name: billing_promo_codes billing_promo_codes_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.billing_promo_codes
    ADD CONSTRAINT billing_promo_codes_pkey PRIMARY KEY (id);


--
-- Name: billing_promo_codes billing_promo_codes_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.billing_promo_codes
    ADD CONSTRAINT billing_promo_codes_uuid_key UNIQUE (uuid);


--
-- Name: billing_settings billing_settings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.billing_settings
    ADD CONSTRAINT billing_settings_pkey PRIMARY KEY (id);


--
-- Name: billing_settings billing_settings_settings_key_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.billing_settings
    ADD CONSTRAINT billing_settings_settings_key_key UNIQUE (settings_key);


--
-- Name: businesses businesses_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.businesses
    ADD CONSTRAINT businesses_pkey PRIMARY KEY (id);


--
-- Name: businesses businesses_user_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.businesses
    ADD CONSTRAINT businesses_user_id_key UNIQUE (user_id);


--
-- Name: businesses businesses_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.businesses
    ADD CONSTRAINT businesses_uuid_key UNIQUE (uuid);


--
-- Name: campaign_run_items campaign_run_items_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.campaign_run_items
    ADD CONSTRAINT campaign_run_items_pkey PRIMARY KEY (id);


--
-- Name: campaign_runs campaign_runs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.campaign_runs
    ADD CONSTRAINT campaign_runs_pkey PRIMARY KEY (id);


--
-- Name: campaign_runs campaign_runs_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.campaign_runs
    ADD CONSTRAINT campaign_runs_uuid_key UNIQUE (uuid);


--
-- Name: coupon_program_settings coupon_program_settings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.coupon_program_settings
    ADD CONSTRAINT coupon_program_settings_pkey PRIMARY KEY (id);


--
-- Name: coupon_program_settings coupon_program_settings_settings_key_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.coupon_program_settings
    ADD CONSTRAINT coupon_program_settings_settings_key_key UNIQUE (settings_key);


--
-- Name: email_templates email_templates_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_templates
    ADD CONSTRAINT email_templates_pkey PRIMARY KEY (id);


--
-- Name: email_templates email_templates_slug_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_templates
    ADD CONSTRAINT email_templates_slug_key UNIQUE (slug);


--
-- Name: email_templates email_templates_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_templates
    ADD CONSTRAINT email_templates_uuid_key UNIQUE (uuid);


--
-- Name: email_verification_tokens email_verification_tokens_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_verification_tokens
    ADD CONSTRAINT email_verification_tokens_pkey PRIMARY KEY (id);


--
-- Name: email_verification_tokens email_verification_tokens_token_hash_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_verification_tokens
    ADD CONSTRAINT email_verification_tokens_token_hash_key UNIQUE (token_hash);


--
-- Name: email_verification_tokens email_verification_tokens_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_verification_tokens
    ADD CONSTRAINT email_verification_tokens_uuid_key UNIQUE (uuid);


--
-- Name: enquiries enquiries_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.enquiries
    ADD CONSTRAINT enquiries_pkey PRIMARY KEY (id);


--
-- Name: enquiries enquiries_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.enquiries
    ADD CONSTRAINT enquiries_uuid_key UNIQUE (uuid);


--
-- Name: extension_activity_logs extension_activity_logs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_activity_logs
    ADD CONSTRAINT extension_activity_logs_pkey PRIMARY KEY (id);


--
-- Name: extension_activity_logs extension_activity_logs_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_activity_logs
    ADD CONSTRAINT extension_activity_logs_uuid_key UNIQUE (uuid);


--
-- Name: extension_devices extension_devices_extension_key_hash_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_devices
    ADD CONSTRAINT extension_devices_extension_key_hash_key UNIQUE (extension_key_hash);


--
-- Name: extension_devices extension_devices_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_devices
    ADD CONSTRAINT extension_devices_pkey PRIMARY KEY (id);


--
-- Name: extension_devices extension_devices_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_devices
    ADD CONSTRAINT extension_devices_uuid_key UNIQUE (uuid);


--
-- Name: extension_inventory_photos extension_inventory_photos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_inventory_photos
    ADD CONSTRAINT extension_inventory_photos_pkey PRIMARY KEY (id);


--
-- Name: extension_inventory_photos extension_inventory_photos_user_id_source_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_inventory_photos
    ADD CONSTRAINT extension_inventory_photos_user_id_source_id_key UNIQUE (user_id, source_id);


--
-- Name: extension_inventory_photos extension_inventory_photos_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_inventory_photos
    ADD CONSTRAINT extension_inventory_photos_uuid_key UNIQUE (uuid);


--
-- Name: extension_user_settings extension_user_settings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_user_settings
    ADD CONSTRAINT extension_user_settings_pkey PRIMARY KEY (user_id);


--
-- Name: flyway_schema_history flyway_schema_history_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.flyway_schema_history
    ADD CONSTRAINT flyway_schema_history_pk PRIMARY KEY (installed_rank);


--
-- Name: gcp_cloud_billing_balance gcp_cloud_billing_balance_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.gcp_cloud_billing_balance
    ADD CONSTRAINT gcp_cloud_billing_balance_pkey PRIMARY KEY (id);


--
-- Name: gcp_cloud_payment gcp_cloud_payment_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.gcp_cloud_payment
    ADD CONSTRAINT gcp_cloud_payment_pkey PRIMARY KEY (id);


--
-- Name: geo_cities geo_cities_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_cities
    ADD CONSTRAINT geo_cities_pkey PRIMARY KEY (id);


--
-- Name: geo_states geo_states_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_states
    ADD CONSTRAINT geo_states_pkey PRIMARY KEY (id);


--
-- Name: interest_categories interest_categories_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.interest_categories
    ADD CONSTRAINT interest_categories_pkey PRIMARY KEY (id);


--
-- Name: interest_categories interest_categories_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.interest_categories
    ADD CONSTRAINT interest_categories_uuid_key UNIQUE (uuid);


--
-- Name: inventory_levels inventory_levels_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inventory_levels
    ADD CONSTRAINT inventory_levels_pkey PRIMARY KEY (id);


--
-- Name: inventory_levels inventory_levels_variant_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inventory_levels
    ADD CONSTRAINT inventory_levels_variant_id_key UNIQUE (variant_id);


--
-- Name: inventory_movements inventory_movements_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inventory_movements
    ADD CONSTRAINT inventory_movements_pkey PRIMARY KEY (id);


--
-- Name: inventory_movements inventory_movements_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inventory_movements
    ADD CONSTRAINT inventory_movements_uuid_key UNIQUE (uuid);


--
-- Name: listing_templates listing_templates_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.listing_templates
    ADD CONSTRAINT listing_templates_pkey PRIMARY KEY (id);


--
-- Name: listing_templates listing_templates_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.listing_templates
    ADD CONSTRAINT listing_templates_uuid_key UNIQUE (uuid);


--
-- Name: marketing_consents marketing_consents_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketing_consents
    ADD CONSTRAINT marketing_consents_pkey PRIMARY KEY (id);


--
-- Name: marketplace_attribute_mappings marketplace_attribute_mappings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_attribute_mappings
    ADD CONSTRAINT marketplace_attribute_mappings_pkey PRIMARY KEY (id);


--
-- Name: marketplace_attribute_mappings marketplace_attribute_mappings_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_attribute_mappings
    ADD CONSTRAINT marketplace_attribute_mappings_uuid_key UNIQUE (uuid);


--
-- Name: marketplace_channel_orders marketplace_channel_orders_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_channel_orders
    ADD CONSTRAINT marketplace_channel_orders_pkey PRIMARY KEY (id);


--
-- Name: marketplace_channel_orders marketplace_channel_orders_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_channel_orders
    ADD CONSTRAINT marketplace_channel_orders_uuid_key UNIQUE (uuid);


--
-- Name: marketplace_connections marketplace_connections_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_connections
    ADD CONSTRAINT marketplace_connections_pkey PRIMARY KEY (id);


--
-- Name: marketplace_connections marketplace_connections_user_id_marketplace_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_connections
    ADD CONSTRAINT marketplace_connections_user_id_marketplace_key UNIQUE (user_id, marketplace);


--
-- Name: marketplace_connections marketplace_connections_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_connections
    ADD CONSTRAINT marketplace_connections_uuid_key UNIQUE (uuid);


--
-- Name: marketplace_listings marketplace_listings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_listings
    ADD CONSTRAINT marketplace_listings_pkey PRIMARY KEY (id);


--
-- Name: marketplace_listings marketplace_listings_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_listings
    ADD CONSTRAINT marketplace_listings_uuid_key UNIQUE (uuid);


--
-- Name: marketplace_sync_runs marketplace_sync_runs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_sync_runs
    ADD CONSTRAINT marketplace_sync_runs_pkey PRIMARY KEY (id);


--
-- Name: marketplace_sync_runs marketplace_sync_runs_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_sync_runs
    ADD CONSTRAINT marketplace_sync_runs_uuid_key UNIQUE (uuid);


--
-- Name: monitoring_alert_config monitoring_alert_config_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.monitoring_alert_config
    ADD CONSTRAINT monitoring_alert_config_pkey PRIMARY KEY (id);


--
-- Name: notification_templates notification_templates_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notification_templates
    ADD CONSTRAINT notification_templates_pkey PRIMARY KEY (id);


--
-- Name: notification_templates notification_templates_slug_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notification_templates
    ADD CONSTRAINT notification_templates_slug_key UNIQUE (slug);


--
-- Name: notification_templates notification_templates_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.notification_templates
    ADD CONSTRAINT notification_templates_uuid_key UNIQUE (uuid);


--
-- Name: oms_auto_actions oms_auto_actions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_auto_actions
    ADD CONSTRAINT oms_auto_actions_pkey PRIMARY KEY (id);


--
-- Name: oms_auto_actions oms_auto_actions_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_auto_actions
    ADD CONSTRAINT oms_auto_actions_uuid_key UNIQUE (uuid);


--
-- Name: oms_courier_shipments oms_courier_shipments_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_courier_shipments
    ADD CONSTRAINT oms_courier_shipments_pkey PRIMARY KEY (id);


--
-- Name: oms_courier_shipments oms_courier_shipments_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_courier_shipments
    ADD CONSTRAINT oms_courier_shipments_uuid_key UNIQUE (uuid);


--
-- Name: oms_status_mappings oms_status_mappings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_status_mappings
    ADD CONSTRAINT oms_status_mappings_pkey PRIMARY KEY (id);


--
-- Name: otp_challenges otp_challenges_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.otp_challenges
    ADD CONSTRAINT otp_challenges_pkey PRIMARY KEY (id);


--
-- Name: otp_challenges otp_challenges_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.otp_challenges
    ADD CONSTRAINT otp_challenges_uuid_key UNIQUE (uuid);


--
-- Name: password_reset_tokens password_reset_tokens_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_tokens
    ADD CONSTRAINT password_reset_tokens_pkey PRIMARY KEY (id);


--
-- Name: password_reset_tokens password_reset_tokens_token_hash_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_tokens
    ADD CONSTRAINT password_reset_tokens_token_hash_key UNIQUE (token_hash);


--
-- Name: password_reset_tokens password_reset_tokens_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_tokens
    ADD CONSTRAINT password_reset_tokens_uuid_key UNIQUE (uuid);


--
-- Name: payment_transactions payment_transactions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.payment_transactions
    ADD CONSTRAINT payment_transactions_pkey PRIMARY KEY (id);


--
-- Name: payment_transactions payment_transactions_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.payment_transactions
    ADD CONSTRAINT payment_transactions_uuid_key UNIQUE (uuid);


--
-- Name: payment_webhook_events payment_webhook_events_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.payment_webhook_events
    ADD CONSTRAINT payment_webhook_events_pkey PRIMARY KEY (id);


--
-- Name: product_analysis product_analysis_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_analysis
    ADD CONSTRAINT product_analysis_pkey PRIMARY KEY (id);


--
-- Name: product_analysis product_analysis_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_analysis
    ADD CONSTRAINT product_analysis_uuid_key UNIQUE (uuid);


--
-- Name: product_attributes product_attributes_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_attributes
    ADD CONSTRAINT product_attributes_pkey PRIMARY KEY (id);


--
-- Name: product_attributes product_attributes_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_attributes
    ADD CONSTRAINT product_attributes_uuid_key UNIQUE (uuid);


--
-- Name: product_images product_images_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_images
    ADD CONSTRAINT product_images_pkey PRIMARY KEY (id);


--
-- Name: product_images product_images_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_images
    ADD CONSTRAINT product_images_uuid_key UNIQUE (uuid);


--
-- Name: product_shoot_images product_shoot_images_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_shoot_images
    ADD CONSTRAINT product_shoot_images_pkey PRIMARY KEY (id);


--
-- Name: product_shoot_images product_shoot_images_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_shoot_images
    ADD CONSTRAINT product_shoot_images_uuid_key UNIQUE (uuid);


--
-- Name: product_shoots product_shoots_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_shoots
    ADD CONSTRAINT product_shoots_pkey PRIMARY KEY (id);


--
-- Name: product_shoots product_shoots_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_shoots
    ADD CONSTRAINT product_shoots_uuid_key UNIQUE (uuid);


--
-- Name: product_titles product_titles_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_titles
    ADD CONSTRAINT product_titles_pkey PRIMARY KEY (id);


--
-- Name: product_titles product_titles_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_titles
    ADD CONSTRAINT product_titles_uuid_key UNIQUE (uuid);


--
-- Name: product_variants product_variants_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_variants
    ADD CONSTRAINT product_variants_pkey PRIMARY KEY (id);


--
-- Name: product_variants product_variants_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_variants
    ADD CONSTRAINT product_variants_uuid_key UNIQUE (uuid);


--
-- Name: products products_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.products
    ADD CONSTRAINT products_pkey PRIMARY KEY (id);


--
-- Name: products products_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.products
    ADD CONSTRAINT products_uuid_key UNIQUE (uuid);


--
-- Name: promo_campaign_delivery_logs promo_campaign_delivery_logs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_delivery_logs
    ADD CONSTRAINT promo_campaign_delivery_logs_pkey PRIMARY KEY (id);


--
-- Name: promo_campaign_delivery_logs promo_campaign_delivery_logs_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_delivery_logs
    ADD CONSTRAINT promo_campaign_delivery_logs_uuid_key UNIQUE (uuid);


--
-- Name: promo_campaign_images promo_campaign_images_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_images
    ADD CONSTRAINT promo_campaign_images_pkey PRIMARY KEY (id);


--
-- Name: promo_campaign_images promo_campaign_images_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_images
    ADD CONSTRAINT promo_campaign_images_uuid_key UNIQUE (uuid);


--
-- Name: promo_campaign_payments promo_campaign_payments_order_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_payments
    ADD CONSTRAINT promo_campaign_payments_order_id_key UNIQUE (order_id);


--
-- Name: promo_campaign_payments promo_campaign_payments_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_payments
    ADD CONSTRAINT promo_campaign_payments_pkey PRIMARY KEY (id);


--
-- Name: promo_campaign_payments promo_campaign_payments_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_payments
    ADD CONSTRAINT promo_campaign_payments_uuid_key UNIQUE (uuid);


--
-- Name: promo_campaign_pricing_settings promo_campaign_pricing_settings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_pricing_settings
    ADD CONSTRAINT promo_campaign_pricing_settings_pkey PRIMARY KEY (id);


--
-- Name: promo_campaign_rate_cards promo_campaign_rate_cards_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_rate_cards
    ADD CONSTRAINT promo_campaign_rate_cards_pkey PRIMARY KEY (id);


--
-- Name: promo_campaign_rate_cards promo_campaign_rate_cards_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_rate_cards
    ADD CONSTRAINT promo_campaign_rate_cards_uuid_key UNIQUE (uuid);


--
-- Name: promo_campaign_recipients promo_campaign_recipients_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_recipients
    ADD CONSTRAINT promo_campaign_recipients_pkey PRIMARY KEY (id);


--
-- Name: promo_campaign_recipients promo_campaign_recipients_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_recipients
    ADD CONSTRAINT promo_campaign_recipients_uuid_key UNIQUE (uuid);


--
-- Name: promo_campaign_requests promo_campaign_requests_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_requests
    ADD CONSTRAINT promo_campaign_requests_pkey PRIMARY KEY (id);


--
-- Name: promo_campaign_requests promo_campaign_requests_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_requests
    ADD CONSTRAINT promo_campaign_requests_uuid_key UNIQUE (uuid);


--
-- Name: promo_campaign_reviews promo_campaign_reviews_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_reviews
    ADD CONSTRAINT promo_campaign_reviews_pkey PRIMARY KEY (id);


--
-- Name: promo_campaign_schedules promo_campaign_schedules_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_schedules
    ADD CONSTRAINT promo_campaign_schedules_pkey PRIMARY KEY (id);


--
-- Name: promo_campaign_schedules promo_campaign_schedules_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_schedules
    ADD CONSTRAINT promo_campaign_schedules_uuid_key UNIQUE (uuid);


--
-- Name: promo_campaign_status_events promo_campaign_status_events_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_status_events
    ADD CONSTRAINT promo_campaign_status_events_pkey PRIMARY KEY (id);


--
-- Name: referral_codes referral_codes_code_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.referral_codes
    ADD CONSTRAINT referral_codes_code_key UNIQUE (code);


--
-- Name: referral_codes referral_codes_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.referral_codes
    ADD CONSTRAINT referral_codes_pkey PRIMARY KEY (id);


--
-- Name: referral_codes referral_codes_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.referral_codes
    ADD CONSTRAINT referral_codes_uuid_key UNIQUE (uuid);


--
-- Name: referrals referrals_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.referrals
    ADD CONSTRAINT referrals_pkey PRIMARY KEY (id);


--
-- Name: referrals referrals_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.referrals
    ADD CONSTRAINT referrals_uuid_key UNIQUE (uuid);


--
-- Name: service_health_status service_health_status_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.service_health_status
    ADD CONSTRAINT service_health_status_pkey PRIMARY KEY (id);


--
-- Name: service_health_status service_health_status_service_name_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.service_health_status
    ADD CONSTRAINT service_health_status_service_name_key UNIQUE (service_name);


--
-- Name: service_incident_log service_incident_log_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.service_incident_log
    ADD CONSTRAINT service_incident_log_pkey PRIMARY KEY (id);


--
-- Name: site_settings site_settings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.site_settings
    ADD CONSTRAINT site_settings_pkey PRIMARY KEY (id);


--
-- Name: site_settings site_settings_site_key_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.site_settings
    ADD CONSTRAINT site_settings_site_key_key UNIQUE (site_key);


--
-- Name: store_seat_payments store_seat_payments_order_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.store_seat_payments
    ADD CONSTRAINT store_seat_payments_order_id_key UNIQUE (order_id);


--
-- Name: store_seat_payments store_seat_payments_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.store_seat_payments
    ADD CONSTRAINT store_seat_payments_pkey PRIMARY KEY (id);


--
-- Name: store_seat_payments store_seat_payments_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.store_seat_payments
    ADD CONSTRAINT store_seat_payments_uuid_key UNIQUE (uuid);


--
-- Name: subscription_plans subscription_plans_name_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subscription_plans
    ADD CONSTRAINT subscription_plans_name_key UNIQUE (name);


--
-- Name: subscription_plans subscription_plans_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subscription_plans
    ADD CONSTRAINT subscription_plans_pkey PRIMARY KEY (id);


--
-- Name: subscription_plans subscription_plans_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subscription_plans
    ADD CONSTRAINT subscription_plans_uuid_key UNIQUE (uuid);


--
-- Name: subscriptions subscriptions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subscriptions
    ADD CONSTRAINT subscriptions_pkey PRIMARY KEY (id);


--
-- Name: subscriptions subscriptions_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subscriptions
    ADD CONSTRAINT subscriptions_uuid_key UNIQUE (uuid);


--
-- Name: third_party_integration third_party_integration_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.third_party_integration
    ADD CONSTRAINT third_party_integration_pkey PRIMARY KEY (id);


--
-- Name: third_party_integration third_party_integration_service_key_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.third_party_integration
    ADD CONSTRAINT third_party_integration_service_key_key UNIQUE (service_key);


--
-- Name: tip_video_comments tip_video_comments_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_video_comments
    ADD CONSTRAINT tip_video_comments_pkey PRIMARY KEY (id);


--
-- Name: tip_video_comments tip_video_comments_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_video_comments
    ADD CONSTRAINT tip_video_comments_uuid_key UNIQUE (uuid);


--
-- Name: tip_video_settings tip_video_settings_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_video_settings
    ADD CONSTRAINT tip_video_settings_pkey PRIMARY KEY (id);


--
-- Name: tip_video_settings tip_video_settings_settings_key_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_video_settings
    ADD CONSTRAINT tip_video_settings_settings_key_key UNIQUE (settings_key);


--
-- Name: tip_videos tip_videos_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_videos
    ADD CONSTRAINT tip_videos_pkey PRIMARY KEY (id);


--
-- Name: tip_videos tip_videos_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_videos
    ADD CONSTRAINT tip_videos_uuid_key UNIQUE (uuid);


--
-- Name: trending_feed_items trending_feed_items_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trending_feed_items
    ADD CONSTRAINT trending_feed_items_pkey PRIMARY KEY (id);


--
-- Name: trending_feed_state trending_feed_state_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trending_feed_state
    ADD CONSTRAINT trending_feed_state_pkey PRIMARY KEY (id);


--
-- Name: geo_cities uq_geo_cities_state_name; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_cities
    ADD CONSTRAINT uq_geo_cities_state_name UNIQUE (state_id, name);


--
-- Name: geo_states uq_geo_states_code; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_states
    ADD CONSTRAINT uq_geo_states_code UNIQUE (code);


--
-- Name: geo_states uq_geo_states_name; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_states
    ADD CONSTRAINT uq_geo_states_name UNIQUE (name);


--
-- Name: interest_categories uq_interest_category_code; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.interest_categories
    ADD CONSTRAINT uq_interest_category_code UNIQUE (code);


--
-- Name: marketing_consents uq_marketing_consent; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketing_consents
    ADD CONSTRAINT uq_marketing_consent UNIQUE (user_id, channel);


--
-- Name: marketplace_listings uq_marketplace_listings_variant_connection; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_listings
    ADD CONSTRAINT uq_marketplace_listings_variant_connection UNIQUE (variant_id, connection_id);


--
-- Name: marketplace_channel_orders uq_mco_connection_order; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_channel_orders
    ADD CONSTRAINT uq_mco_connection_order UNIQUE (connection_id, external_order_id, external_sub_order_id);


--
-- Name: oms_status_mappings uq_oms_status_mapping; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_status_mappings
    ADD CONSTRAINT uq_oms_status_mapping UNIQUE (marketplace, internal_status);


--
-- Name: product_variants uq_product_variants_product_sku; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_variants
    ADD CONSTRAINT uq_product_variants_product_sku UNIQUE (product_id, sku);


--
-- Name: promo_campaign_delivery_logs uq_promo_delivery_idempotency; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_delivery_logs
    ADD CONSTRAINT uq_promo_delivery_idempotency UNIQUE (idempotency_key);


--
-- Name: promo_campaign_rate_cards uq_promo_rate_card; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_rate_cards
    ADD CONSTRAINT uq_promo_rate_card UNIQUE (channel, audience_band, recurrence_count, interval_class, version_label);


--
-- Name: promo_campaign_recipients uq_promo_recipient_wave_user; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_recipients
    ADD CONSTRAINT uq_promo_recipient_wave_user UNIQUE (schedule_id, user_id);


--
-- Name: promo_campaign_schedules uq_promo_schedule_wave; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_schedules
    ADD CONSTRAINT uq_promo_schedule_wave UNIQUE (request_id, wave_index);


--
-- Name: trending_feed_items uq_trending_feed_rank; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trending_feed_items
    ADD CONSTRAINT uq_trending_feed_rank UNIQUE (marketplace, category_key, rank_index);


--
-- Name: trending_feed_state uq_trending_feed_state; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.trending_feed_state
    ADD CONSTRAINT uq_trending_feed_state UNIQUE (marketplace, category_key);


--
-- Name: user_interests uq_user_interest; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_interests
    ADD CONSTRAINT uq_user_interest UNIQUE (user_id, interest_id, source);


--
-- Name: user_trending_products uq_user_trending_slot; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_trending_products
    ADD CONSTRAINT uq_user_trending_slot UNIQUE (user_id, marketplace, category_key, slot);


--
-- Name: user_feature_access user_feature_access_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_feature_access
    ADD CONSTRAINT user_feature_access_pkey PRIMARY KEY (id);


--
-- Name: user_feature_access user_feature_access_user_id_feature_key_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_feature_access
    ADD CONSTRAINT user_feature_access_user_id_feature_key_key UNIQUE (user_id, feature_key);


--
-- Name: user_feature_access user_feature_access_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_feature_access
    ADD CONSTRAINT user_feature_access_uuid_key UNIQUE (uuid);


--
-- Name: user_interest_history user_interest_history_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_interest_history
    ADD CONSTRAINT user_interest_history_pkey PRIMARY KEY (id);


--
-- Name: user_interests user_interests_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_interests
    ADD CONSTRAINT user_interests_pkey PRIMARY KEY (id);


--
-- Name: user_notifications user_notifications_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_notifications
    ADD CONSTRAINT user_notifications_pkey PRIMARY KEY (id);


--
-- Name: user_notifications user_notifications_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_notifications
    ADD CONSTRAINT user_notifications_uuid_key UNIQUE (uuid);


--
-- Name: user_reward_coupons user_reward_coupons_code_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_reward_coupons
    ADD CONSTRAINT user_reward_coupons_code_key UNIQUE (code);


--
-- Name: user_reward_coupons user_reward_coupons_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_reward_coupons
    ADD CONSTRAINT user_reward_coupons_pkey PRIMARY KEY (id);


--
-- Name: user_reward_coupons user_reward_coupons_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_reward_coupons
    ADD CONSTRAINT user_reward_coupons_uuid_key UNIQUE (uuid);


--
-- Name: user_sessions user_sessions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_sessions
    ADD CONSTRAINT user_sessions_pkey PRIMARY KEY (id);


--
-- Name: user_sessions user_sessions_refresh_token_hash_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_sessions
    ADD CONSTRAINT user_sessions_refresh_token_hash_key UNIQUE (refresh_token_hash);


--
-- Name: user_sessions user_sessions_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_sessions
    ADD CONSTRAINT user_sessions_uuid_key UNIQUE (uuid);


--
-- Name: user_trending_products user_trending_products_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_trending_products
    ADD CONSTRAINT user_trending_products_pkey PRIMARY KEY (id);


--
-- Name: users users_email_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_email_key UNIQUE (email);


--
-- Name: users users_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_pkey PRIMARY KEY (id);


--
-- Name: users users_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_uuid_key UNIQUE (uuid);


--
-- Name: payment_webhook_events ux_payment_webhook_events_provider_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.payment_webhook_events
    ADD CONSTRAINT ux_payment_webhook_events_provider_key UNIQUE (provider, event_key);


--
-- Name: flyway_schema_history_s_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX flyway_schema_history_s_idx ON public.flyway_schema_history USING btree (success);


--
-- Name: idx_audit_logs_action; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_audit_logs_action ON public.audit_logs USING btree (action);


--
-- Name: idx_audit_logs_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_audit_logs_user ON public.audit_logs USING btree (user_id, created_at DESC);


--
-- Name: idx_autofill_profiles_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_autofill_profiles_user ON public.autofill_profiles USING btree (user_id);


--
-- Name: idx_billing_promo_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_billing_promo_status ON public.billing_promo_codes USING btree (status, code);


--
-- Name: idx_campaign_run_items_pending; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_campaign_run_items_pending ON public.campaign_run_items USING btree (status, id) WHERE ((status)::text = 'PENDING'::text);


--
-- Name: idx_campaign_runs_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_campaign_runs_created ON public.campaign_runs USING btree (created_at DESC);


--
-- Name: idx_enquiries_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_enquiries_created ON public.enquiries USING btree (created_at DESC);


--
-- Name: idx_enquiries_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_enquiries_status ON public.enquiries USING btree (status);


--
-- Name: idx_ext_activity_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_ext_activity_user ON public.extension_activity_logs USING btree (user_id, created_at DESC);


--
-- Name: idx_ext_photos_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_ext_photos_user ON public.extension_inventory_photos USING btree (user_id, created_at DESC);


--
-- Name: idx_extension_devices_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_extension_devices_user ON public.extension_devices USING btree (user_id);


--
-- Name: idx_gcp_cloud_payment_paid_on; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_gcp_cloud_payment_paid_on ON public.gcp_cloud_payment USING btree (paid_on DESC, id DESC);


--
-- Name: idx_geo_cities_active_sort; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_geo_cities_active_sort ON public.geo_cities USING btree (active, sort_order, name);


--
-- Name: idx_geo_cities_state_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_geo_cities_state_id ON public.geo_cities USING btree (state_id);


--
-- Name: idx_geo_states_active_sort; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_geo_states_active_sort ON public.geo_states USING btree (active, sort_order, name);


--
-- Name: idx_interest_categories_parent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_interest_categories_parent ON public.interest_categories USING btree (parent_id, sort_order);


--
-- Name: idx_inventory_movements_variant; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_inventory_movements_variant ON public.inventory_movements USING btree (variant_id, created_at DESC);


--
-- Name: idx_listing_templates_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_listing_templates_user ON public.listing_templates USING btree (user_id);


--
-- Name: idx_mam_marketplace; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_mam_marketplace ON public.marketplace_attribute_mappings USING btree (marketplace, internal_attribute);


--
-- Name: idx_marketing_consents_channel_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_marketing_consents_channel_status ON public.marketing_consents USING btree (channel, status);


--
-- Name: idx_marketplace_listings_connection; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_marketplace_listings_connection ON public.marketplace_listings USING btree (connection_id);


--
-- Name: idx_marketplace_listings_external_sku; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_marketplace_listings_external_sku ON public.marketplace_listings USING btree (connection_id, external_sku);


--
-- Name: idx_mco_connection; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_mco_connection ON public.marketplace_channel_orders USING btree (connection_id, last_synced_at DESC);


--
-- Name: idx_mco_user_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_mco_user_status ON public.marketplace_channel_orders USING btree (user_id, status, ordered_at DESC);


--
-- Name: idx_msr_user_started; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_msr_user_started ON public.marketplace_sync_runs USING btree (user_id, started_at DESC);


--
-- Name: idx_oms_auto_actions_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_oms_auto_actions_user ON public.oms_auto_actions USING btree (user_id, enabled);


--
-- Name: idx_oms_courier_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_oms_courier_user ON public.oms_courier_shipments USING btree (user_id, created_at DESC);


--
-- Name: idx_otp_challenges_email; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_otp_challenges_email ON public.otp_challenges USING btree (email);


--
-- Name: idx_otp_challenges_mobile; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_otp_challenges_mobile ON public.otp_challenges USING btree (mobile) WHERE (mobile IS NOT NULL);


--
-- Name: idx_otp_challenges_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_otp_challenges_user ON public.otp_challenges USING btree (user_id);


--
-- Name: idx_payment_txn_user_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_payment_txn_user_created ON public.payment_transactions USING btree (user_id, created_at DESC);


--
-- Name: idx_product_analysis_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_product_analysis_created ON public.product_analysis USING btree (created_at DESC);


--
-- Name: idx_product_analysis_product; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_product_analysis_product ON public.product_analysis USING btree (product_id);


--
-- Name: idx_product_analysis_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_product_analysis_user ON public.product_analysis USING btree (user_id);


--
-- Name: idx_product_attributes_product; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_product_attributes_product ON public.product_attributes USING btree (product_id);


--
-- Name: idx_product_images_product; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_product_images_product ON public.product_images USING btree (product_id);


--
-- Name: idx_product_shoot_images_shoot; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_product_shoot_images_shoot ON public.product_shoot_images USING btree (shoot_id, sort_order);


--
-- Name: idx_product_shoots_user_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_product_shoots_user_created ON public.product_shoots USING btree (user_id, created_at DESC);


--
-- Name: idx_product_titles_product; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_product_titles_product ON public.product_titles USING btree (product_id);


--
-- Name: idx_product_variants_product; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_product_variants_product ON public.product_variants USING btree (product_id);


--
-- Name: idx_products_category; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_products_category ON public.products USING btree (category);


--
-- Name: idx_products_color; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_products_color ON public.products USING btree (primary_color);


--
-- Name: idx_products_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_products_created ON public.products USING btree (created_at DESC);


--
-- Name: idx_products_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_products_status ON public.products USING btree (status);


--
-- Name: idx_products_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_products_user ON public.products USING btree (user_id);


--
-- Name: idx_promo_delivery_recipient; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_delivery_recipient ON public.promo_campaign_delivery_logs USING btree (recipient_id, channel);


--
-- Name: idx_promo_images_request; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_images_request ON public.promo_campaign_images USING btree (request_id, sort_order);


--
-- Name: idx_promo_pay_request; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_pay_request ON public.promo_campaign_payments USING btree (request_id, created_at DESC);


--
-- Name: idx_promo_recipients_claim; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_recipients_claim ON public.promo_campaign_recipients USING btree (schedule_id, status, id);


--
-- Name: idx_promo_recipients_request; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_recipients_request ON public.promo_campaign_recipients USING btree (request_id);


--
-- Name: idx_promo_req_requester; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_req_requester ON public.promo_campaign_requests USING btree (requester_user_id, created_at DESC);


--
-- Name: idx_promo_req_requester_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_req_requester_created ON public.promo_campaign_requests USING btree (requester_user_id, created_at DESC);


--
-- Name: idx_promo_req_requester_status_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_req_requester_status_created ON public.promo_campaign_requests USING btree (requester_user_id, status, created_at DESC);


--
-- Name: idx_promo_req_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_req_status ON public.promo_campaign_requests USING btree (status, created_at DESC);


--
-- Name: idx_promo_reviews_request; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_reviews_request ON public.promo_campaign_reviews USING btree (request_id, created_at DESC);


--
-- Name: idx_promo_schedules_due; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_schedules_due ON public.promo_campaign_schedules USING btree (status, run_at);


--
-- Name: idx_promo_status_events_request; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_promo_status_events_request ON public.promo_campaign_status_events USING btree (request_id, created_at DESC);


--
-- Name: idx_referral_codes_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_referral_codes_user ON public.referral_codes USING btree (user_id);


--
-- Name: idx_referrals_referrer_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_referrals_referrer_created ON public.referrals USING btree (referrer_user_id, created_at DESC);


--
-- Name: idx_reward_coupons_code_upper; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_reward_coupons_code_upper ON public.user_reward_coupons USING btree (upper((code)::text));


--
-- Name: idx_reward_coupons_owner_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_reward_coupons_owner_status ON public.user_reward_coupons USING btree (owner_user_id, status, created_at DESC);


--
-- Name: idx_service_incident_log_created_at; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_service_incident_log_created_at ON public.service_incident_log USING btree (created_at DESC);


--
-- Name: idx_service_incident_log_service_type; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_service_incident_log_service_type ON public.service_incident_log USING btree (service_name, event_type, created_at DESC);


--
-- Name: idx_store_seat_payments_owner; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_store_seat_payments_owner ON public.store_seat_payments USING btree (owner_user_id, status);


--
-- Name: idx_store_seat_payments_request; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_store_seat_payments_request ON public.store_seat_payments USING btree (request_uuid, created_at DESC);


--
-- Name: idx_subscriptions_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_subscriptions_user ON public.subscriptions USING btree (user_id);


--
-- Name: idx_third_party_integration_active_sort; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_third_party_integration_active_sort ON public.third_party_integration USING btree (active, sort_order);


--
-- Name: idx_tip_video_comments_parent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_tip_video_comments_parent ON public.tip_video_comments USING btree (parent_id);


--
-- Name: idx_tip_video_comments_video; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_tip_video_comments_video ON public.tip_video_comments USING btree (tip_video_id, created_at DESC);


--
-- Name: idx_tip_videos_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_tip_videos_created ON public.tip_videos USING btree (created_at);


--
-- Name: idx_tip_videos_kind_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_tip_videos_kind_created ON public.tip_videos USING btree (kind, created_at DESC);


--
-- Name: idx_tip_videos_kind_language; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_tip_videos_kind_language ON public.tip_videos USING btree (kind, language);


--
-- Name: idx_tip_videos_series_key; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_tip_videos_series_key ON public.tip_videos USING btree (series_key);


--
-- Name: idx_trending_feed_lookup; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_trending_feed_lookup ON public.trending_feed_items USING btree (marketplace, category_key, rank_index);


--
-- Name: idx_user_feature_access_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_feature_access_user ON public.user_feature_access USING btree (user_id);


--
-- Name: idx_user_interests_interest; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_interests_interest ON public.user_interests USING btree (interest_id);


--
-- Name: idx_user_interests_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_interests_user ON public.user_interests USING btree (user_id);


--
-- Name: idx_user_notifications_inbox; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_notifications_inbox ON public.user_notifications USING btree (user_id, created_at DESC);


--
-- Name: idx_user_sessions_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_sessions_user ON public.user_sessions USING btree (user_id);


--
-- Name: idx_user_trending_lookup; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_trending_lookup ON public.user_trending_products USING btree (user_id, marketplace, category_key);


--
-- Name: idx_users_deactivated_at; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_users_deactivated_at ON public.users USING btree (deactivated_at) WHERE (deactivated_at IS NOT NULL);


--
-- Name: idx_users_email; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_users_email ON public.users USING btree (email);


--
-- Name: idx_users_email_lower; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_users_email_lower ON public.users USING btree (lower((email)::text));


--
-- Name: idx_users_google_sub; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX idx_users_google_sub ON public.users USING btree (google_sub) WHERE (google_sub IS NOT NULL);


--
-- Name: idx_users_mobile; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_users_mobile ON public.users USING btree (mobile);


--
-- Name: idx_users_name_lower; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_users_name_lower ON public.users USING btree (lower((name)::text));


--
-- Name: idx_users_role; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_users_role ON public.users USING btree (role);


--
-- Name: idx_users_status_role_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_users_status_role_created ON public.users USING btree (status, role, created_at DESC);


--
-- Name: idx_users_username_lower; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX idx_users_username_lower ON public.users USING btree (lower((username)::text));


--
-- Name: ix_payment_webhook_events_link_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_payment_webhook_events_link_id ON public.payment_webhook_events USING btree (link_id);


--
-- Name: uq_inventory_movements_gr_reference; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_inventory_movements_gr_reference ON public.inventory_movements USING btree (reference) WHERE ((reference IS NOT NULL) AND ((reference)::text ~~ 'GR:%'::text));


--
-- Name: uq_products_user_sku; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_products_user_sku ON public.products USING btree (user_id, sku) WHERE ((sku IS NOT NULL) AND (btrim((sku)::text) <> ''::text));


--
-- Name: uq_promo_pay_refund_id; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_promo_pay_refund_id ON public.promo_campaign_payments USING btree (refund_id) WHERE (refund_id IS NOT NULL);


--
-- Name: uq_referrals_referred_user; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uq_referrals_referred_user ON public.referrals USING btree (referred_user_id);


--
-- Name: ux_payment_transactions_gateway_link_id; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX ux_payment_transactions_gateway_link_id ON public.payment_transactions USING btree (gateway_link_id) WHERE (gateway_link_id IS NOT NULL);


--
-- Name: audit_logs audit_logs_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.audit_logs
    ADD CONSTRAINT audit_logs_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: autofill_profiles autofill_profiles_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.autofill_profiles
    ADD CONSTRAINT autofill_profiles_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: businesses businesses_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.businesses
    ADD CONSTRAINT businesses_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: campaign_run_items campaign_run_items_campaign_run_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.campaign_run_items
    ADD CONSTRAINT campaign_run_items_campaign_run_id_fkey FOREIGN KEY (campaign_run_id) REFERENCES public.campaign_runs(id) ON DELETE CASCADE;


--
-- Name: campaign_run_items campaign_run_items_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.campaign_run_items
    ADD CONSTRAINT campaign_run_items_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: campaign_runs campaign_runs_tip_video_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.campaign_runs
    ADD CONSTRAINT campaign_runs_tip_video_id_fkey FOREIGN KEY (tip_video_id) REFERENCES public.tip_videos(id) ON DELETE SET NULL;


--
-- Name: campaign_runs campaign_runs_triggered_by_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.campaign_runs
    ADD CONSTRAINT campaign_runs_triggered_by_user_id_fkey FOREIGN KEY (triggered_by_user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: email_verification_tokens email_verification_tokens_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_verification_tokens
    ADD CONSTRAINT email_verification_tokens_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: enquiries enquiries_replied_by_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.enquiries
    ADD CONSTRAINT enquiries_replied_by_user_id_fkey FOREIGN KEY (replied_by_user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: extension_activity_logs extension_activity_logs_product_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_activity_logs
    ADD CONSTRAINT extension_activity_logs_product_id_fkey FOREIGN KEY (product_id) REFERENCES public.products(id) ON DELETE SET NULL;


--
-- Name: extension_activity_logs extension_activity_logs_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_activity_logs
    ADD CONSTRAINT extension_activity_logs_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: extension_devices extension_devices_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_devices
    ADD CONSTRAINT extension_devices_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: extension_inventory_photos extension_inventory_photos_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_inventory_photos
    ADD CONSTRAINT extension_inventory_photos_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: extension_user_settings extension_user_settings_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.extension_user_settings
    ADD CONSTRAINT extension_user_settings_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: geo_cities geo_cities_state_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.geo_cities
    ADD CONSTRAINT geo_cities_state_id_fkey FOREIGN KEY (state_id) REFERENCES public.geo_states(id);


--
-- Name: interest_categories interest_categories_parent_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.interest_categories
    ADD CONSTRAINT interest_categories_parent_id_fkey FOREIGN KEY (parent_id) REFERENCES public.interest_categories(id) ON DELETE CASCADE;


--
-- Name: inventory_levels inventory_levels_variant_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inventory_levels
    ADD CONSTRAINT inventory_levels_variant_id_fkey FOREIGN KEY (variant_id) REFERENCES public.product_variants(id) ON DELETE CASCADE;


--
-- Name: inventory_movements inventory_movements_created_by_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inventory_movements
    ADD CONSTRAINT inventory_movements_created_by_fkey FOREIGN KEY (created_by) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: inventory_movements inventory_movements_variant_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.inventory_movements
    ADD CONSTRAINT inventory_movements_variant_id_fkey FOREIGN KEY (variant_id) REFERENCES public.product_variants(id) ON DELETE CASCADE;


--
-- Name: listing_templates listing_templates_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.listing_templates
    ADD CONSTRAINT listing_templates_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: marketing_consents marketing_consents_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketing_consents
    ADD CONSTRAINT marketing_consents_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: marketplace_channel_orders marketplace_channel_orders_connection_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_channel_orders
    ADD CONSTRAINT marketplace_channel_orders_connection_id_fkey FOREIGN KEY (connection_id) REFERENCES public.marketplace_connections(id) ON DELETE CASCADE;


--
-- Name: marketplace_channel_orders marketplace_channel_orders_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_channel_orders
    ADD CONSTRAINT marketplace_channel_orders_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: marketplace_connections marketplace_connections_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_connections
    ADD CONSTRAINT marketplace_connections_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: marketplace_listings marketplace_listings_connection_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_listings
    ADD CONSTRAINT marketplace_listings_connection_id_fkey FOREIGN KEY (connection_id) REFERENCES public.marketplace_connections(id) ON DELETE CASCADE;


--
-- Name: marketplace_listings marketplace_listings_variant_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_listings
    ADD CONSTRAINT marketplace_listings_variant_id_fkey FOREIGN KEY (variant_id) REFERENCES public.product_variants(id) ON DELETE CASCADE;


--
-- Name: marketplace_sync_runs marketplace_sync_runs_connection_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_sync_runs
    ADD CONSTRAINT marketplace_sync_runs_connection_id_fkey FOREIGN KEY (connection_id) REFERENCES public.marketplace_connections(id) ON DELETE CASCADE;


--
-- Name: marketplace_sync_runs marketplace_sync_runs_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.marketplace_sync_runs
    ADD CONSTRAINT marketplace_sync_runs_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: oms_auto_actions oms_auto_actions_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_auto_actions
    ADD CONSTRAINT oms_auto_actions_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: oms_courier_shipments oms_courier_shipments_channel_order_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_courier_shipments
    ADD CONSTRAINT oms_courier_shipments_channel_order_id_fkey FOREIGN KEY (channel_order_id) REFERENCES public.marketplace_channel_orders(id) ON DELETE SET NULL;


--
-- Name: oms_courier_shipments oms_courier_shipments_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.oms_courier_shipments
    ADD CONSTRAINT oms_courier_shipments_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: otp_challenges otp_challenges_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.otp_challenges
    ADD CONSTRAINT otp_challenges_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: password_reset_tokens password_reset_tokens_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.password_reset_tokens
    ADD CONSTRAINT password_reset_tokens_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: payment_transactions payment_transactions_plan_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.payment_transactions
    ADD CONSTRAINT payment_transactions_plan_id_fkey FOREIGN KEY (plan_id) REFERENCES public.subscription_plans(id) ON DELETE SET NULL;


--
-- Name: payment_transactions payment_transactions_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.payment_transactions
    ADD CONSTRAINT payment_transactions_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: product_analysis product_analysis_product_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_analysis
    ADD CONSTRAINT product_analysis_product_id_fkey FOREIGN KEY (product_id) REFERENCES public.products(id) ON DELETE SET NULL;


--
-- Name: product_analysis product_analysis_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_analysis
    ADD CONSTRAINT product_analysis_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: product_attributes product_attributes_product_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_attributes
    ADD CONSTRAINT product_attributes_product_id_fkey FOREIGN KEY (product_id) REFERENCES public.products(id) ON DELETE CASCADE;


--
-- Name: product_images product_images_product_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_images
    ADD CONSTRAINT product_images_product_id_fkey FOREIGN KEY (product_id) REFERENCES public.products(id) ON DELETE CASCADE;


--
-- Name: product_shoot_images product_shoot_images_shoot_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_shoot_images
    ADD CONSTRAINT product_shoot_images_shoot_id_fkey FOREIGN KEY (shoot_id) REFERENCES public.product_shoots(id) ON DELETE CASCADE;


--
-- Name: product_shoots product_shoots_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_shoots
    ADD CONSTRAINT product_shoots_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: product_titles product_titles_product_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_titles
    ADD CONSTRAINT product_titles_product_id_fkey FOREIGN KEY (product_id) REFERENCES public.products(id) ON DELETE CASCADE;


--
-- Name: product_variants product_variants_product_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.product_variants
    ADD CONSTRAINT product_variants_product_id_fkey FOREIGN KEY (product_id) REFERENCES public.products(id) ON DELETE CASCADE;


--
-- Name: products products_business_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.products
    ADD CONSTRAINT products_business_id_fkey FOREIGN KEY (business_id) REFERENCES public.businesses(id) ON DELETE SET NULL;


--
-- Name: products products_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.products
    ADD CONSTRAINT products_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: promo_campaign_delivery_logs promo_campaign_delivery_logs_recipient_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_delivery_logs
    ADD CONSTRAINT promo_campaign_delivery_logs_recipient_id_fkey FOREIGN KEY (recipient_id) REFERENCES public.promo_campaign_recipients(id) ON DELETE CASCADE;


--
-- Name: promo_campaign_images promo_campaign_images_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_images
    ADD CONSTRAINT promo_campaign_images_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.promo_campaign_requests(id) ON DELETE CASCADE;


--
-- Name: promo_campaign_payments promo_campaign_payments_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_payments
    ADD CONSTRAINT promo_campaign_payments_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.promo_campaign_requests(id) ON DELETE CASCADE;


--
-- Name: promo_campaign_pricing_settings promo_campaign_pricing_settings_updated_by_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_pricing_settings
    ADD CONSTRAINT promo_campaign_pricing_settings_updated_by_user_id_fkey FOREIGN KEY (updated_by_user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: promo_campaign_recipients promo_campaign_recipients_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_recipients
    ADD CONSTRAINT promo_campaign_recipients_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.promo_campaign_requests(id) ON DELETE CASCADE;


--
-- Name: promo_campaign_recipients promo_campaign_recipients_schedule_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_recipients
    ADD CONSTRAINT promo_campaign_recipients_schedule_id_fkey FOREIGN KEY (schedule_id) REFERENCES public.promo_campaign_schedules(id) ON DELETE CASCADE;


--
-- Name: promo_campaign_recipients promo_campaign_recipients_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_recipients
    ADD CONSTRAINT promo_campaign_recipients_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: promo_campaign_requests promo_campaign_requests_approved_by_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_requests
    ADD CONSTRAINT promo_campaign_requests_approved_by_user_id_fkey FOREIGN KEY (approved_by_user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: promo_campaign_requests promo_campaign_requests_requester_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_requests
    ADD CONSTRAINT promo_campaign_requests_requester_user_id_fkey FOREIGN KEY (requester_user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: promo_campaign_reviews promo_campaign_reviews_actor_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_reviews
    ADD CONSTRAINT promo_campaign_reviews_actor_user_id_fkey FOREIGN KEY (actor_user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: promo_campaign_reviews promo_campaign_reviews_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_reviews
    ADD CONSTRAINT promo_campaign_reviews_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.promo_campaign_requests(id) ON DELETE CASCADE;


--
-- Name: promo_campaign_schedules promo_campaign_schedules_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_schedules
    ADD CONSTRAINT promo_campaign_schedules_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.promo_campaign_requests(id) ON DELETE CASCADE;


--
-- Name: promo_campaign_status_events promo_campaign_status_events_actor_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_status_events
    ADD CONSTRAINT promo_campaign_status_events_actor_user_id_fkey FOREIGN KEY (actor_user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: promo_campaign_status_events promo_campaign_status_events_request_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.promo_campaign_status_events
    ADD CONSTRAINT promo_campaign_status_events_request_id_fkey FOREIGN KEY (request_id) REFERENCES public.promo_campaign_requests(id) ON DELETE CASCADE;


--
-- Name: referral_codes referral_codes_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.referral_codes
    ADD CONSTRAINT referral_codes_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: referrals referrals_referred_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.referrals
    ADD CONSTRAINT referrals_referred_user_id_fkey FOREIGN KEY (referred_user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: referrals referrals_referrer_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.referrals
    ADD CONSTRAINT referrals_referrer_user_id_fkey FOREIGN KEY (referrer_user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: store_seat_payments store_seat_payments_owner_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.store_seat_payments
    ADD CONSTRAINT store_seat_payments_owner_user_id_fkey FOREIGN KEY (owner_user_id) REFERENCES public.users(id);


--
-- Name: subscriptions subscriptions_pending_plan_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subscriptions
    ADD CONSTRAINT subscriptions_pending_plan_id_fkey FOREIGN KEY (pending_plan_id) REFERENCES public.subscription_plans(id);


--
-- Name: subscriptions subscriptions_plan_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subscriptions
    ADD CONSTRAINT subscriptions_plan_id_fkey FOREIGN KEY (plan_id) REFERENCES public.subscription_plans(id);


--
-- Name: subscriptions subscriptions_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.subscriptions
    ADD CONSTRAINT subscriptions_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: tip_video_comments tip_video_comments_parent_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_video_comments
    ADD CONSTRAINT tip_video_comments_parent_id_fkey FOREIGN KEY (parent_id) REFERENCES public.tip_video_comments(id) ON DELETE CASCADE;


--
-- Name: tip_video_comments tip_video_comments_tip_video_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_video_comments
    ADD CONSTRAINT tip_video_comments_tip_video_id_fkey FOREIGN KEY (tip_video_id) REFERENCES public.tip_videos(id) ON DELETE CASCADE;


--
-- Name: tip_video_comments tip_video_comments_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_video_comments
    ADD CONSTRAINT tip_video_comments_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: tip_videos tip_videos_uploaded_by_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.tip_videos
    ADD CONSTRAINT tip_videos_uploaded_by_user_id_fkey FOREIGN KEY (uploaded_by_user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: user_feature_access user_feature_access_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_feature_access
    ADD CONSTRAINT user_feature_access_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: user_interest_history user_interest_history_actor_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_interest_history
    ADD CONSTRAINT user_interest_history_actor_user_id_fkey FOREIGN KEY (actor_user_id) REFERENCES public.users(id) ON DELETE SET NULL;


--
-- Name: user_interest_history user_interest_history_interest_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_interest_history
    ADD CONSTRAINT user_interest_history_interest_id_fkey FOREIGN KEY (interest_id) REFERENCES public.interest_categories(id) ON DELETE CASCADE;


--
-- Name: user_interest_history user_interest_history_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_interest_history
    ADD CONSTRAINT user_interest_history_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: user_interests user_interests_interest_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_interests
    ADD CONSTRAINT user_interests_interest_id_fkey FOREIGN KEY (interest_id) REFERENCES public.interest_categories(id) ON DELETE CASCADE;


--
-- Name: user_interests user_interests_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_interests
    ADD CONSTRAINT user_interests_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: user_notifications user_notifications_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_notifications
    ADD CONSTRAINT user_notifications_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: user_reward_coupons user_reward_coupons_owner_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_reward_coupons
    ADD CONSTRAINT user_reward_coupons_owner_user_id_fkey FOREIGN KEY (owner_user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: user_reward_coupons user_reward_coupons_referral_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_reward_coupons
    ADD CONSTRAINT user_reward_coupons_referral_id_fkey FOREIGN KEY (referral_id) REFERENCES public.referrals(id) ON DELETE SET NULL;


--
-- Name: user_sessions user_sessions_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_sessions
    ADD CONSTRAINT user_sessions_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- Name: user_trending_products user_trending_products_user_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_trending_products
    ADD CONSTRAINT user_trending_products_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;


--
-- PostgreSQL database dump complete
--

\unrestrict evoZnccWYaiZNtfmFGduVBLHq8jRLy9iGShuqMBWWKXbigB3GtFfzWqxoSmk7at

