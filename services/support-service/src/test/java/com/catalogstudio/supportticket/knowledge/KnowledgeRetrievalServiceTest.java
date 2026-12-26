package com.catalogstudio.supportticket.knowledge;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.catalogstudio.support.config.SupportProperties;
import com.catalogstudio.supportticket.ai.OpenAiEmbeddingClient;
import com.catalogstudio.supportticket.entity.SupportKnowledgeArticle;
import com.catalogstudio.supportticket.repository.SupportKnowledgeArticleRepository;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class KnowledgeRetrievalServiceTest {

    @Mock
    SupportKnowledgeArticleRepository articleRepository;
    @Mock
    KnowledgeChunkStore chunkStore;
    @Mock
    OpenAiEmbeddingClient embeddingClient;

    KnowledgeRetrievalService service;

    @BeforeEach
    void setUp() {
        SupportProperties properties = new SupportProperties(
                new SupportProperties.Jwt("secret", 15, 30),
                new SupportProperties.Cors(List.of("http://localhost:5173")),
                new SupportProperties.Storage("local", "./uploads"),
                new SupportProperties.Upload(10_485_760, List.of()),
                new SupportProperties.Platform("http://localhost:8082", "key"),
                new SupportProperties.Support(
                        30,
                        20,
                        10,
                        new SupportProperties.Support.Ai(
                                "mock",
                                "",
                                "gpt-4o-mini",
                                "gemini-2.0-flash",
                                25,
                                2000,
                                10,
                                500,
                                80,
                                true,
                                true,
                                "text-embedding-3-small",
                                1536,
                                6,
                                0.42,
                                false),
                        new SupportProperties.Support.Sla(60_000)));
        service = new KnowledgeRetrievalService(
                articleRepository, chunkStore, embeddingClient, properties);
    }

    @Test
    void tokenizeDropsNoiseWordsAndExpandsPartyKhata() {
        Set<String> tokens = service.tokenize("what is use of party khata? how we can use?");
        assertFalse(tokens.contains("is"));
        assertFalse(tokens.contains("of"));
        assertFalse(tokens.contains("use"));
        assertFalse(tokens.contains("what"));
        assertFalse(tokens.contains("how"));
        assertTrue(tokens.contains("party"));
        assertTrue(tokens.contains("khata"));
        assertTrue(tokens.contains("udhaar"));
    }

    @Test
    void tokenizeExpandsLabelCropAndProfitCalculator() {
        Set<String> labelTokens = service.tokenize("how to use label crop for meesho shipping label pdf?");
        assertTrue(labelTokens.contains("crop"));
        assertTrue(labelTokens.contains("labels") || labelTokens.contains("label"));
        assertTrue(labelTokens.contains("shipping"));

        Set<String> calcTokens = service.tokenize("how does meesho profit calculator return and rto work?");
        assertTrue(calcTokens.contains("calculator"));
        assertTrue(calcTokens.contains("profit"));
        assertTrue(calcTokens.contains("meesho"));

        Set<String> trendTokens = service.tokenize("show trending products bestsellers on flipkart");
        assertTrue(trendTokens.contains("trending"));
        assertTrue(trendTokens.contains("bestseller"));
    }

    @Test
    void tokenizeNormalizesHeavySpellingMistakesForRagRetrieval() {
        Set<String> manualTokens = service.tokenize("how we use manula bill benificary");
        assertTrue(manualTokens.contains("manual"));
        assertTrue(manualTokens.contains("bill"));

        Set<String> secretTokens = service.tokenize("what is stre secrete key");
        assertTrue(secretTokens.contains("store"));
        assertTrue(secretTokens.contains("secret"));
        assertTrue(secretTokens.contains("key"));
        assertTrue(secretTokens.contains("security"));

        Set<String> extTokens = service.tokenize("how to use crome extention");
        assertTrue(extTokens.contains("chrome"));
        assertTrue(extTokens.contains("extension"));
        assertTrue(extTokens.contains("autofill"));

        Set<String> shootTokens = service.tokenize("ai foto shut for mesho");
        assertTrue(shootTokens.contains("photo"));
        assertTrue(shootTokens.contains("shoot"));
        assertTrue(shootTokens.contains("meesho"));
    }

    @Test
    void retrieveGroundsPartyKhataFromKeywordBoostWithoutEmbeddings() {
        when(embeddingClient.available()).thenReturn(false);
        SupportKnowledgeArticle article = SupportKnowledgeArticle.builder()
                .id(1L)
                .slug("party-khata-udhaar-ledger")
                .title("Party Khata — credit (udhaar), balances, and payments")
                .summary("Party Khata is your supplier credit book")
                .body("Open Live Stock → Khata & Stock Ledger. Track udhaar per party.")
                .tags("party khata,khata,udhaar,party")
                .locale("en")
                .active(true)
                .verified(true)
                .build();
        when(articleRepository.searchVerified(eq("en"), anyString(), any(Pageable.class)))
                .thenAnswer(invocation -> {
                    String q = invocation.getArgument(1);
                    return article.getTags().contains(q) || article.getTitle().toLowerCase().contains(q)
                            ? List.of(article)
                            : List.of();
                });

        RetrievalResult result = service.retrieve("en", "what is use of party khata?");
        assertTrue(result.grounded());
        assertTrue(result.context().toLowerCase().contains("party khata"));
        assertFalse(result.context().toLowerCase().contains("google sign-in"));
    }
}
