package com.catalogstudio.supportticket.knowledge;

import com.catalogstudio.support.config.SupportProperties;
import com.catalogstudio.supportticket.ai.OpenAiEmbeddingClient;
import com.catalogstudio.supportticket.entity.SupportKnowledgeArticle;
import com.catalogstudio.supportticket.repository.SupportKnowledgeArticleRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeIndexer {

    private final SupportKnowledgeArticleRepository articleRepository;
    private final KnowledgeChunker chunker;
    private final KnowledgeChunkStore chunkStore;
    private final OpenAiEmbeddingClient embeddingClient;
    private final SupportProperties properties;

    @Async
    public void indexArticleAsync(Long articleId) {
        try {
            indexArticle(articleId);
        } catch (Exception ex) {
            log.warn("Async KB index failed for article {}: {}", articleId, ex.toString());
        }
    }

    @Transactional
    public void indexArticle(Long articleId) {
        if (articleId == null) {
            return;
        }
        SupportKnowledgeArticle article = articleRepository.findById(articleId).orElse(null);
        if (article == null) {
            return;
        }
        if (!article.isActive() || !article.isVerified()) {
            chunkStore.deleteByArticleId(articleId);
            return;
        }
        if (!embeddingClient.available()) {
            log.debug("Skipping KB embed for article {} — RAG/embeddings not available", articleId);
            return;
        }

        List<String> chunks = chunker.chunk(article);
        if (chunks.isEmpty()) {
            chunkStore.deleteByArticleId(articleId);
            return;
        }
        List<float[]> vectors = embeddingClient.embedBatch(chunks);
        List<String> hashes = new ArrayList<>(chunks.size());
        for (String chunk : chunks) {
            hashes.add(sha256(chunk));
        }
        chunkStore.replaceArticleChunks(
                articleId,
                article.getLocale(),
                chunks,
                hashes,
                vectors,
                properties.support().ai().embeddingModel());
        log.info("Indexed {} KB chunks for article {} ({})", chunks.size(), articleId, article.getSlug());
    }

    @Transactional
    public int backfillMissingVerified() {
        if (!embeddingClient.available()) {
            return 0;
        }
        int indexed = 0;
        for (SupportKnowledgeArticle article : articleRepository.findAll()) {
            if (!article.isActive() || !article.isVerified() || article.getId() == null) {
                continue;
            }
            List<String> expectedHashes = chunker.chunk(article).stream()
                    .map(KnowledgeIndexer::sha256)
                    .toList();
            List<String> existingHashes = chunkStore.getArticleChunkHashes(article.getId());
            if (!expectedHashes.isEmpty() && expectedHashes.equals(existingHashes)) {
                continue;
            }
            try {
                indexArticle(article.getId());
                indexed++;
            } catch (Exception ex) {
                log.warn("KB missing/stale-article backfill failed for {}: {}", article.getSlug(), ex.toString());
            }
        }
        return indexed;
    }

    @Transactional
    public int backfillAllVerified() {
        if (!embeddingClient.available()) {
            log.info("KB embedding backfill skipped — OpenAI RAG embeddings not configured");
            return 0;
        }
        List<SupportKnowledgeArticle> articles = articleRepository.findAll().stream()
                .filter(SupportKnowledgeArticle::isActive)
                .filter(SupportKnowledgeArticle::isVerified)
                .toList();
        int indexed = 0;
        for (SupportKnowledgeArticle article : articles) {
            try {
                indexArticle(article.getId());
                indexed++;
            } catch (Exception ex) {
                log.warn("KB backfill failed for {}: {}", article.getSlug(), ex.toString());
            }
        }
        return indexed;
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception ex) {
            return Integer.toHexString(value.hashCode());
        }
    }
}
