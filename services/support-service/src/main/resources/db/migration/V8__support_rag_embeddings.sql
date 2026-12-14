-- Curated RAG: pgvector chunks for semantic retrieval over verified knowledge articles.
-- Requires Postgres with the vector extension (pgvector/pgvector image in compose).

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS support_knowledge_chunks (
    id              BIGSERIAL PRIMARY KEY,
    article_id      BIGINT NOT NULL REFERENCES support_knowledge_articles(id) ON DELETE CASCADE,
    locale          VARCHAR(16) NOT NULL,
    chunk_index     INT NOT NULL,
    content         TEXT NOT NULL,
    content_hash    VARCHAR(64) NOT NULL,
    embedding       vector(1536),
    embedding_model VARCHAR(64),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_support_kb_chunk UNIQUE (article_id, chunk_index)
);

CREATE INDEX IF NOT EXISTS idx_support_kb_chunks_article
    ON support_knowledge_chunks (article_id);

CREATE INDEX IF NOT EXISTS idx_support_kb_chunks_locale
    ON support_knowledge_chunks (locale);

-- Cosine distance index for semantic search (small curated KB; lists fine too).
CREATE INDEX IF NOT EXISTS idx_support_kb_chunks_embedding
    ON support_knowledge_chunks
    USING hnsw (embedding vector_cosine_ops);

-- Dedicated seller-language Party Khata article (UI label vs older "Khata / Stock Ledger" wording).
INSERT INTO support_knowledge_articles (slug, locale, title, summary, body, tags, category, active, verified, sort_order)
VALUES
(
    'party-khata-udhaar-ledger',
    'en',
    'Party Khata — credit (udhaar), balances, and payments',
    'Party Khata is your supplier credit book: track what each buyer/party owes (udhaar), record partial payments, and see running balances.',
    'What is Party Khata?
Party Khata (also called Khata / udhaar ledger) is Catalog Studio''s credit account book for wholesale suppliers. Each "party" is a buyer or customer you sell to on credit.

How to use Party Khata:
1. Open Live Stock → Khata & Stock Ledger (sidebar: Khata & Stock Ledger).
2. Open the Khata tab.
3. Select or find a party (buyer) to see their credit balance, bills on credit, and payment history.
4. Record partial or full payments against outstanding udhaar so balances stay accurate.
5. Use the Stock Ledger tab next to Khata to audit stock movements (orders, manual bills, restocks) — that is inventory history, not money credit.

When to use it:
- You sold goods on credit (udhaar) and need to know who owes how much.
- A party paid part of their bill and you need to update the balance.
- You want a clear party-wise credit statement without Excel.

Related:
- Store bills / My bills / GSTR-1 Excel export are under Live Stock → Store bills (or My bills for buyers).
- Manual offline bills deduct stock and can create bill PDFs from Supplier Inventory → Manual bill.

Do not confuse Party Khata with:
- Product Inventory (SKU on-hand stock)
- Subscription / Cashfree billing (your Catalog Studio plan payment)',
    'party khata,party,khata,udhaar,credit,ledger,balance,partial payment,wholesale,supplier,buyer,accounting,stock ledger',
    'wholesale',
    TRUE,
    TRUE,
    20
)
ON CONFLICT (slug) DO UPDATE
SET
    title = EXCLUDED.title,
    summary = EXCLUDED.summary,
    body = EXCLUDED.body,
    tags = EXCLUDED.tags,
    category = EXCLUDED.category,
    active = TRUE,
    verified = TRUE,
    sort_order = EXCLUDED.sort_order;

-- Strengthen tags on the older combined article so keyword fallback also hits "party".
UPDATE support_knowledge_articles
SET tags = COALESCE(tags, '') || ',party khata,party,udhaar khata'
WHERE slug = 'bill-history-gstr1-and-khata-ledger'
  AND locale = 'en'
  AND COALESCE(tags, '') NOT ILIKE '%party khata%';
