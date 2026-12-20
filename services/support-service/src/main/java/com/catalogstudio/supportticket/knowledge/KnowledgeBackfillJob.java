package com.catalogstudio.supportticket.knowledge;

import com.catalogstudio.support.config.SupportProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class KnowledgeBackfillJob implements ApplicationRunner {

    private final KnowledgeIndexer knowledgeIndexer;
    private final KnowledgeChunkStore chunkStore;
    private final SupportProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        var ai = properties.support().ai();
        if (!ai.ragEnabled() || !ai.ragBackfillOnStartup()) {
            return;
        }
        try {
            long existing = chunkStore.countEmbeddedChunks();
            if (existing > 0) {
                int indexed = knowledgeIndexer.backfillMissingVerified();
                log.info(
                        "Support RAG: {} embedded chunks already present — indexed {} new verified articles",
                        existing,
                        indexed);
                return;
            }
            int indexed = knowledgeIndexer.backfillAllVerified();
            log.info("Support RAG startup backfill indexed {} verified articles", indexed);
        } catch (Exception ex) {
            log.warn("Support RAG startup backfill failed (keyword retrieval still works): {}", ex.toString());
        }
    }
}
