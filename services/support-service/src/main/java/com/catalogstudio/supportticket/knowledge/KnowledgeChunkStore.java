package com.catalogstudio.supportticket.knowledge;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Slf4j
@Repository
@RequiredArgsConstructor
public class KnowledgeChunkStore {

    private final JdbcTemplate jdbcTemplate;

    public void replaceArticleChunks(
            long articleId,
            String locale,
            List<String> contents,
            List<String> hashes,
            List<float[]> embeddings,
            String embeddingModel
    ) {
        if (contents.size() != hashes.size() || contents.size() != embeddings.size()) {
            throw new IllegalArgumentException("Chunk payload size mismatch");
        }
        jdbcTemplate.update("DELETE FROM support_knowledge_chunks WHERE article_id = ?", articleId);
        for (int i = 0; i < contents.size(); i++) {
            final int index = i;
            jdbcTemplate.update(connection -> {
                PreparedStatement ps = connection.prepareStatement("""
                        INSERT INTO support_knowledge_chunks
                            (article_id, locale, chunk_index, content, content_hash, embedding, embedding_model, created_at, updated_at)
                        VALUES (?, ?, ?, ?, ?, ?::vector, ?, NOW(), NOW())
                        """);
                ps.setLong(1, articleId);
                ps.setString(2, locale);
                ps.setInt(3, index);
                ps.setString(4, contents.get(index));
                ps.setString(5, hashes.get(index));
                ps.setString(6, toVectorLiteral(embeddings.get(index)));
                ps.setString(7, embeddingModel);
                return ps;
            });
        }
    }

    public void deleteByArticleId(long articleId) {
        jdbcTemplate.update("DELETE FROM support_knowledge_chunks WHERE article_id = ?", articleId);
    }

    public List<ScoredChunk> searchSimilar(String locale, float[] queryEmbedding, int topK) {
        String vector = toVectorLiteral(queryEmbedding);
        try {
            return jdbcTemplate.query("""
                            SELECT c.content,
                                   a.title,
                                   a.slug,
                                   (1 - (c.embedding <=> ?::vector)) AS similarity
                            FROM support_knowledge_chunks c
                            JOIN support_knowledge_articles a ON a.id = c.article_id
                            WHERE a.active = TRUE
                              AND a.verified = TRUE
                              AND a.locale = ?
                              AND c.embedding IS NOT NULL
                            ORDER BY c.embedding <=> ?::vector
                            LIMIT ?
                            """,
                    (rs, rowNum) -> mapChunk(rs),
                    vector, locale, vector, topK);
        } catch (Exception ex) {
            log.warn("Vector search unavailable (is pgvector installed?): {}", ex.toString());
            return List.of();
        }
    }

    public long countEmbeddedChunks() {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM support_knowledge_chunks WHERE embedding IS NOT NULL",
                Long.class);
        return count == null ? 0L : count;
    }

    public boolean hasChunksForArticle(long articleId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM support_knowledge_chunks WHERE article_id = ?",
                Long.class,
                articleId);
        return count != null && count > 0;
    }

    public List<String> getArticleChunkHashes(long articleId) {
        return jdbcTemplate.query(
                "SELECT content_hash FROM support_knowledge_chunks WHERE article_id = ? ORDER BY chunk_index ASC",
                (rs, rowNum) -> rs.getString("content_hash"),
                articleId);
    }

    private static ScoredChunk mapChunk(ResultSet rs) throws SQLException {
        return new ScoredChunk(
                rs.getString("content"),
                rs.getString("title"),
                rs.getString("slug"),
                rs.getDouble("similarity"));
    }

    static String toVectorLiteral(float[] embedding) {
        StringBuilder sb = new StringBuilder(embedding.length * 8);
        sb.append('[');
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(embedding[i]);
        }
        sb.append(']');
        return sb.toString();
    }

    public record ScoredChunk(String content, String title, String slug, double similarity) {}
}
