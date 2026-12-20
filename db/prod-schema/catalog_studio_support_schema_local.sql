--
-- PostgreSQL database dump
--

\restrict odPK9njbeGYH3eRfOvoSt9ldg2jElDlForee2QUz1MhPWNBYLTVC6GevrcvUKRT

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


--
-- Name: vector; Type: EXTENSION; Schema: -; Owner: -
--

CREATE EXTENSION IF NOT EXISTS vector WITH SCHEMA public;


--
-- Name: EXTENSION vector; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON EXTENSION vector IS 'vector data type and ivfflat and hnsw access methods';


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
-- Name: support_chat_messages; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_chat_messages (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    session_id bigint NOT NULL,
    role character varying(32) NOT NULL,
    content text NOT NULL,
    metadata text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_support_chat_role CHECK (((role)::text = ANY ((ARRAY['USER'::character varying, 'ASSISTANT'::character varying, 'SYSTEM'::character varying])::text[])))
);


--
-- Name: support_chat_messages_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_chat_messages_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_chat_messages_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_chat_messages_id_seq OWNED BY public.support_chat_messages.id;


--
-- Name: support_chat_sessions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_chat_sessions (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    customer_user_id bigint NOT NULL,
    locale character varying(16) DEFAULT 'en'::character varying NOT NULL,
    status character varying(32) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_support_chat_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'ESCALATED'::character varying, 'CLOSED'::character varying])::text[])))
);


--
-- Name: support_chat_sessions_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_chat_sessions_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_chat_sessions_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_chat_sessions_id_seq OWNED BY public.support_chat_sessions.id;


--
-- Name: support_email_logs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_email_logs (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    ticket_id bigint,
    event_type character varying(64) NOT NULL,
    recipient character varying(255) NOT NULL,
    template_slug character varying(120),
    idempotency_key character varying(120) NOT NULL,
    status character varying(32) DEFAULT 'QUEUED'::character varying NOT NULL,
    error text,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: support_email_logs_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_email_logs_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_email_logs_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_email_logs_id_seq OWNED BY public.support_email_logs.id;


--
-- Name: support_knowledge_articles; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_knowledge_articles (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    slug character varying(180) NOT NULL,
    title character varying(255) NOT NULL,
    summary text,
    body text NOT NULL,
    locale character varying(16) DEFAULT 'en'::character varying NOT NULL,
    category character varying(64),
    tags character varying(500),
    active boolean DEFAULT true NOT NULL,
    verified boolean DEFAULT false NOT NULL,
    sort_order integer DEFAULT 0 NOT NULL,
    created_by bigint,
    updated_by bigint,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: support_knowledge_articles_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_knowledge_articles_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_knowledge_articles_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_knowledge_articles_id_seq OWNED BY public.support_knowledge_articles.id;


--
-- Name: support_knowledge_chunks; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_knowledge_chunks (
    id bigint NOT NULL,
    article_id bigint NOT NULL,
    locale character varying(16) NOT NULL,
    chunk_index integer NOT NULL,
    content text NOT NULL,
    content_hash character varying(64) NOT NULL,
    embedding public.vector(1536),
    embedding_model character varying(64),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: support_knowledge_chunks_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_knowledge_chunks_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_knowledge_chunks_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_knowledge_chunks_id_seq OWNED BY public.support_knowledge_chunks.id;


--
-- Name: support_sla_configurations; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_sla_configurations (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    name character varying(160) NOT NULL,
    timezone character varying(64) DEFAULT 'Asia/Kolkata'::character varying NOT NULL,
    working_days character varying(64) DEFAULT 'MON-FRI'::character varying NOT NULL,
    work_start time without time zone DEFAULT '09:00:00'::time without time zone NOT NULL,
    work_end time without time zone DEFAULT '18:00:00'::time without time zone NOT NULL,
    initial_response_business_days integer DEFAULT 1 NOT NULL,
    warn_hours_before integer DEFAULT 4 NOT NULL,
    active boolean DEFAULT true NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: support_sla_configurations_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_sla_configurations_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_sla_configurations_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_sla_configurations_id_seq OWNED BY public.support_sla_configurations.id;


--
-- Name: support_sla_holidays; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_sla_holidays (
    id bigint NOT NULL,
    sla_config_id bigint NOT NULL,
    holiday_date date NOT NULL,
    name character varying(160) NOT NULL
);


--
-- Name: support_sla_holidays_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_sla_holidays_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_sla_holidays_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_sla_holidays_id_seq OWNED BY public.support_sla_holidays.id;


--
-- Name: support_ticket_activity_logs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_ticket_activity_logs (
    id bigint NOT NULL,
    ticket_id bigint NOT NULL,
    actor_user_id bigint,
    actor_name character varying(160),
    action character varying(64) NOT NULL,
    from_value character varying(255),
    to_value character varying(255),
    metadata text,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: support_ticket_activity_logs_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_ticket_activity_logs_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_ticket_activity_logs_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_ticket_activity_logs_id_seq OWNED BY public.support_ticket_activity_logs.id;


--
-- Name: support_ticket_attachments; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_ticket_attachments (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    ticket_id bigint,
    message_id bigint,
    stored_name character varying(255) NOT NULL,
    original_name character varying(255) NOT NULL,
    content_type character varying(120) NOT NULL,
    size_bytes bigint NOT NULL,
    checksum character varying(128),
    created_by_user_id bigint NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_support_attachment_size CHECK ((size_bytes >= 0))
);


--
-- Name: support_ticket_attachments_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_ticket_attachments_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_ticket_attachments_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_ticket_attachments_id_seq OWNED BY public.support_ticket_attachments.id;


--
-- Name: support_ticket_categories; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_ticket_categories (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(64) NOT NULL,
    name character varying(160) NOT NULL,
    description text,
    active boolean DEFAULT true NOT NULL,
    sort_order integer DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL
);


--
-- Name: support_ticket_categories_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_ticket_categories_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_ticket_categories_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_ticket_categories_id_seq OWNED BY public.support_ticket_categories.id;


--
-- Name: support_ticket_messages; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_ticket_messages (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    ticket_id bigint NOT NULL,
    author_user_id bigint,
    author_name character varying(160),
    author_role character varying(32) NOT NULL,
    body text NOT NULL,
    internal boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT chk_support_msg_role CHECK (((author_role)::text = ANY ((ARRAY['CUSTOMER'::character varying, 'ADMIN'::character varying, 'BOT'::character varying, 'SYSTEM'::character varying])::text[])))
);


--
-- Name: support_ticket_messages_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_ticket_messages_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_ticket_messages_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_ticket_messages_id_seq OWNED BY public.support_ticket_messages.id;


--
-- Name: support_tickets; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.support_tickets (
    id bigint NOT NULL,
    uuid uuid DEFAULT gen_random_uuid() NOT NULL,
    ticket_number character varying(32) NOT NULL,
    customer_user_id bigint NOT NULL,
    customer_email character varying(255) NOT NULL,
    customer_name character varying(160),
    subject character varying(255) NOT NULL,
    description text NOT NULL,
    category_id bigint,
    priority character varying(16) DEFAULT 'MEDIUM'::character varying NOT NULL,
    status character varying(32) DEFAULT 'OPEN'::character varying NOT NULL,
    locale character varying(16) DEFAULT 'en'::character varying NOT NULL,
    assigned_admin_user_id bigint,
    assigned_admin_name character varying(160),
    chat_session_id bigint,
    sla_deadline_at timestamp with time zone,
    sla_warned_at timestamp with time zone,
    sla_breached_at timestamp with time zone,
    first_response_at timestamp with time zone,
    resolved_at timestamp with time zone,
    closed_at timestamp with time zone,
    resolution_summary text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    deleted_at timestamp with time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT chk_support_ticket_priority CHECK (((priority)::text = ANY ((ARRAY['LOW'::character varying, 'MEDIUM'::character varying, 'HIGH'::character varying, 'URGENT'::character varying])::text[]))),
    CONSTRAINT chk_support_ticket_status CHECK (((status)::text = ANY ((ARRAY['OPEN'::character varying, 'ASSIGNED'::character varying, 'IN_PROGRESS'::character varying, 'WAITING_FOR_CUSTOMER'::character varying, 'RESOLVED'::character varying, 'CLOSED'::character varying, 'REOPENED'::character varying])::text[])))
);


--
-- Name: support_tickets_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.support_tickets_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: support_tickets_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.support_tickets_id_seq OWNED BY public.support_tickets.id;


--
-- Name: support_chat_messages id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_chat_messages ALTER COLUMN id SET DEFAULT nextval('public.support_chat_messages_id_seq'::regclass);


--
-- Name: support_chat_sessions id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_chat_sessions ALTER COLUMN id SET DEFAULT nextval('public.support_chat_sessions_id_seq'::regclass);


--
-- Name: support_email_logs id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_email_logs ALTER COLUMN id SET DEFAULT nextval('public.support_email_logs_id_seq'::regclass);


--
-- Name: support_knowledge_articles id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_knowledge_articles ALTER COLUMN id SET DEFAULT nextval('public.support_knowledge_articles_id_seq'::regclass);


--
-- Name: support_knowledge_chunks id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_knowledge_chunks ALTER COLUMN id SET DEFAULT nextval('public.support_knowledge_chunks_id_seq'::regclass);


--
-- Name: support_sla_configurations id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_sla_configurations ALTER COLUMN id SET DEFAULT nextval('public.support_sla_configurations_id_seq'::regclass);


--
-- Name: support_sla_holidays id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_sla_holidays ALTER COLUMN id SET DEFAULT nextval('public.support_sla_holidays_id_seq'::regclass);


--
-- Name: support_ticket_activity_logs id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_activity_logs ALTER COLUMN id SET DEFAULT nextval('public.support_ticket_activity_logs_id_seq'::regclass);


--
-- Name: support_ticket_attachments id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_attachments ALTER COLUMN id SET DEFAULT nextval('public.support_ticket_attachments_id_seq'::regclass);


--
-- Name: support_ticket_categories id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_categories ALTER COLUMN id SET DEFAULT nextval('public.support_ticket_categories_id_seq'::regclass);


--
-- Name: support_ticket_messages id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_messages ALTER COLUMN id SET DEFAULT nextval('public.support_ticket_messages_id_seq'::regclass);


--
-- Name: support_tickets id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_tickets ALTER COLUMN id SET DEFAULT nextval('public.support_tickets_id_seq'::regclass);


--
-- Name: flyway_schema_history flyway_schema_history_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.flyway_schema_history
    ADD CONSTRAINT flyway_schema_history_pk PRIMARY KEY (installed_rank);


--
-- Name: support_chat_messages support_chat_messages_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_chat_messages
    ADD CONSTRAINT support_chat_messages_pkey PRIMARY KEY (id);


--
-- Name: support_chat_messages support_chat_messages_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_chat_messages
    ADD CONSTRAINT support_chat_messages_uuid_key UNIQUE (uuid);


--
-- Name: support_chat_sessions support_chat_sessions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_chat_sessions
    ADD CONSTRAINT support_chat_sessions_pkey PRIMARY KEY (id);


--
-- Name: support_chat_sessions support_chat_sessions_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_chat_sessions
    ADD CONSTRAINT support_chat_sessions_uuid_key UNIQUE (uuid);


--
-- Name: support_email_logs support_email_logs_idempotency_key_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_email_logs
    ADD CONSTRAINT support_email_logs_idempotency_key_key UNIQUE (idempotency_key);


--
-- Name: support_email_logs support_email_logs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_email_logs
    ADD CONSTRAINT support_email_logs_pkey PRIMARY KEY (id);


--
-- Name: support_email_logs support_email_logs_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_email_logs
    ADD CONSTRAINT support_email_logs_uuid_key UNIQUE (uuid);


--
-- Name: support_knowledge_articles support_knowledge_articles_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_knowledge_articles
    ADD CONSTRAINT support_knowledge_articles_pkey PRIMARY KEY (id);


--
-- Name: support_knowledge_articles support_knowledge_articles_slug_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_knowledge_articles
    ADD CONSTRAINT support_knowledge_articles_slug_key UNIQUE (slug);


--
-- Name: support_knowledge_articles support_knowledge_articles_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_knowledge_articles
    ADD CONSTRAINT support_knowledge_articles_uuid_key UNIQUE (uuid);


--
-- Name: support_knowledge_chunks support_knowledge_chunks_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_knowledge_chunks
    ADD CONSTRAINT support_knowledge_chunks_pkey PRIMARY KEY (id);


--
-- Name: support_sla_configurations support_sla_configurations_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_sla_configurations
    ADD CONSTRAINT support_sla_configurations_pkey PRIMARY KEY (id);


--
-- Name: support_sla_configurations support_sla_configurations_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_sla_configurations
    ADD CONSTRAINT support_sla_configurations_uuid_key UNIQUE (uuid);


--
-- Name: support_sla_holidays support_sla_holidays_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_sla_holidays
    ADD CONSTRAINT support_sla_holidays_pkey PRIMARY KEY (id);


--
-- Name: support_ticket_activity_logs support_ticket_activity_logs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_activity_logs
    ADD CONSTRAINT support_ticket_activity_logs_pkey PRIMARY KEY (id);


--
-- Name: support_ticket_attachments support_ticket_attachments_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_attachments
    ADD CONSTRAINT support_ticket_attachments_pkey PRIMARY KEY (id);


--
-- Name: support_ticket_attachments support_ticket_attachments_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_attachments
    ADD CONSTRAINT support_ticket_attachments_uuid_key UNIQUE (uuid);


--
-- Name: support_ticket_categories support_ticket_categories_code_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_categories
    ADD CONSTRAINT support_ticket_categories_code_key UNIQUE (code);


--
-- Name: support_ticket_categories support_ticket_categories_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_categories
    ADD CONSTRAINT support_ticket_categories_pkey PRIMARY KEY (id);


--
-- Name: support_ticket_categories support_ticket_categories_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_categories
    ADD CONSTRAINT support_ticket_categories_uuid_key UNIQUE (uuid);


--
-- Name: support_ticket_messages support_ticket_messages_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_messages
    ADD CONSTRAINT support_ticket_messages_pkey PRIMARY KEY (id);


--
-- Name: support_ticket_messages support_ticket_messages_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_messages
    ADD CONSTRAINT support_ticket_messages_uuid_key UNIQUE (uuid);


--
-- Name: support_tickets support_tickets_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_tickets
    ADD CONSTRAINT support_tickets_pkey PRIMARY KEY (id);


--
-- Name: support_tickets support_tickets_ticket_number_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_tickets
    ADD CONSTRAINT support_tickets_ticket_number_key UNIQUE (ticket_number);


--
-- Name: support_tickets support_tickets_uuid_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_tickets
    ADD CONSTRAINT support_tickets_uuid_key UNIQUE (uuid);


--
-- Name: support_knowledge_chunks uq_support_kb_chunk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_knowledge_chunks
    ADD CONSTRAINT uq_support_kb_chunk UNIQUE (article_id, chunk_index);


--
-- Name: support_sla_holidays uq_support_sla_holiday; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_sla_holidays
    ADD CONSTRAINT uq_support_sla_holiday UNIQUE (sla_config_id, holiday_date);


--
-- Name: flyway_schema_history_s_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX flyway_schema_history_s_idx ON public.flyway_schema_history USING btree (success);


--
-- Name: idx_support_activity_ticket; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_activity_ticket ON public.support_ticket_activity_logs USING btree (ticket_id, created_at);


--
-- Name: idx_support_attachments_creator; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_attachments_creator ON public.support_ticket_attachments USING btree (created_by_user_id, created_at DESC);


--
-- Name: idx_support_attachments_ticket; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_attachments_ticket ON public.support_ticket_attachments USING btree (ticket_id);


--
-- Name: idx_support_attachments_uuid; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_attachments_uuid ON public.support_ticket_attachments USING btree (uuid);


--
-- Name: idx_support_categories_active_sort; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_categories_active_sort ON public.support_ticket_categories USING btree (active, sort_order);


--
-- Name: idx_support_chat_messages_session; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_chat_messages_session ON public.support_chat_messages USING btree (session_id, created_at);


--
-- Name: idx_support_chat_sessions_customer; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_chat_sessions_customer ON public.support_chat_sessions USING btree (customer_user_id, created_at DESC);


--
-- Name: idx_support_chat_sessions_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_chat_sessions_status ON public.support_chat_sessions USING btree (status);


--
-- Name: idx_support_email_logs_ticket; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_email_logs_ticket ON public.support_email_logs USING btree (ticket_id, created_at DESC);


--
-- Name: idx_support_kb_category; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_kb_category ON public.support_knowledge_articles USING btree (category);


--
-- Name: idx_support_kb_chunks_article; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_kb_chunks_article ON public.support_knowledge_chunks USING btree (article_id);


--
-- Name: idx_support_kb_chunks_embedding; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_kb_chunks_embedding ON public.support_knowledge_chunks USING hnsw (embedding public.vector_cosine_ops);


--
-- Name: idx_support_kb_chunks_locale; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_kb_chunks_locale ON public.support_knowledge_chunks USING btree (locale);


--
-- Name: idx_support_kb_locale_active; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_kb_locale_active ON public.support_knowledge_articles USING btree (locale, active, verified);


--
-- Name: idx_support_sla_active; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_sla_active ON public.support_sla_configurations USING btree (active);


--
-- Name: idx_support_sla_holidays_config; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_sla_holidays_config ON public.support_sla_holidays USING btree (sla_config_id, holiday_date);


--
-- Name: idx_support_ticket_messages_ticket; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_ticket_messages_ticket ON public.support_ticket_messages USING btree (ticket_id, created_at);


--
-- Name: idx_support_tickets_assignee; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_tickets_assignee ON public.support_tickets USING btree (assigned_admin_user_id) WHERE (deleted_at IS NULL);


--
-- Name: idx_support_tickets_category; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_tickets_category ON public.support_tickets USING btree (category_id) WHERE (deleted_at IS NULL);


--
-- Name: idx_support_tickets_customer; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_tickets_customer ON public.support_tickets USING btree (customer_user_id, created_at DESC) WHERE (deleted_at IS NULL);


--
-- Name: idx_support_tickets_number; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_tickets_number ON public.support_tickets USING btree (ticket_number);


--
-- Name: idx_support_tickets_priority; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_tickets_priority ON public.support_tickets USING btree (priority) WHERE (deleted_at IS NULL);


--
-- Name: idx_support_tickets_sla; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_tickets_sla ON public.support_tickets USING btree (sla_deadline_at) WHERE ((deleted_at IS NULL) AND ((status)::text <> ALL ((ARRAY['RESOLVED'::character varying, 'CLOSED'::character varying])::text[])));


--
-- Name: idx_support_tickets_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_support_tickets_status ON public.support_tickets USING btree (status, created_at DESC) WHERE (deleted_at IS NULL);


--
-- Name: support_chat_messages support_chat_messages_session_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_chat_messages
    ADD CONSTRAINT support_chat_messages_session_id_fkey FOREIGN KEY (session_id) REFERENCES public.support_chat_sessions(id) ON DELETE CASCADE;


--
-- Name: support_email_logs support_email_logs_ticket_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_email_logs
    ADD CONSTRAINT support_email_logs_ticket_id_fkey FOREIGN KEY (ticket_id) REFERENCES public.support_tickets(id) ON DELETE SET NULL;


--
-- Name: support_knowledge_chunks support_knowledge_chunks_article_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_knowledge_chunks
    ADD CONSTRAINT support_knowledge_chunks_article_id_fkey FOREIGN KEY (article_id) REFERENCES public.support_knowledge_articles(id) ON DELETE CASCADE;


--
-- Name: support_sla_holidays support_sla_holidays_sla_config_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_sla_holidays
    ADD CONSTRAINT support_sla_holidays_sla_config_id_fkey FOREIGN KEY (sla_config_id) REFERENCES public.support_sla_configurations(id) ON DELETE CASCADE;


--
-- Name: support_ticket_activity_logs support_ticket_activity_logs_ticket_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_activity_logs
    ADD CONSTRAINT support_ticket_activity_logs_ticket_id_fkey FOREIGN KEY (ticket_id) REFERENCES public.support_tickets(id) ON DELETE CASCADE;


--
-- Name: support_ticket_attachments support_ticket_attachments_message_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_attachments
    ADD CONSTRAINT support_ticket_attachments_message_id_fkey FOREIGN KEY (message_id) REFERENCES public.support_ticket_messages(id) ON DELETE SET NULL;


--
-- Name: support_ticket_attachments support_ticket_attachments_ticket_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_attachments
    ADD CONSTRAINT support_ticket_attachments_ticket_id_fkey FOREIGN KEY (ticket_id) REFERENCES public.support_tickets(id) ON DELETE CASCADE;


--
-- Name: support_ticket_messages support_ticket_messages_ticket_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_ticket_messages
    ADD CONSTRAINT support_ticket_messages_ticket_id_fkey FOREIGN KEY (ticket_id) REFERENCES public.support_tickets(id) ON DELETE CASCADE;


--
-- Name: support_tickets support_tickets_category_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_tickets
    ADD CONSTRAINT support_tickets_category_id_fkey FOREIGN KEY (category_id) REFERENCES public.support_ticket_categories(id);


--
-- Name: support_tickets support_tickets_chat_session_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.support_tickets
    ADD CONSTRAINT support_tickets_chat_session_id_fkey FOREIGN KEY (chat_session_id) REFERENCES public.support_chat_sessions(id);


--
-- PostgreSQL database dump complete
--

\unrestrict odPK9njbeGYH3eRfOvoSt9ldg2jElDlForee2QUz1MhPWNBYLTVC6GevrcvUKRT

