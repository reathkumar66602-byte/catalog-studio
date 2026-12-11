-- Trigram GIN indexes so Live Stock title/code search stays sub-10ms at 1M+ rows
-- (standard B-tree indexes cannot accelerate leading-wildcard ILIKE '%term%').
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX IF NOT EXISTS idx_wholesale_products_title_trgm
    ON wholesale_products USING GIN (title gin_trgm_ops);

CREATE INDEX IF NOT EXISTS idx_wholesale_products_code_trgm
    ON wholesale_products USING GIN (product_code gin_trgm_ops);
