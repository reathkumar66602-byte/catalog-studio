package com.catalogstudio.supportticket.chat;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.security.AuthUser;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.supportticket.SupportedLocales;
import com.catalogstudio.supportticket.ai.SupportAiClient;
import com.catalogstudio.supportticket.ai.SupportAiClientResolver;
import com.catalogstudio.supportticket.ai.SupportAiPrompts;
import com.catalogstudio.supportticket.ai.SupportChatGuard;
import com.catalogstudio.supportticket.ai.SupportProductGuide;
import com.catalogstudio.supportticket.dto.ChatMessageRequest;
import com.catalogstudio.supportticket.dto.ChatMessageResponse;
import com.catalogstudio.supportticket.dto.ChatSessionResponse;
import com.catalogstudio.supportticket.dto.CreateChatSessionRequest;
import com.catalogstudio.supportticket.dto.UpdateChatLocaleRequest;
import com.catalogstudio.supportticket.entity.ChatMessageRole;
import com.catalogstudio.supportticket.entity.ChatSessionStatus;
import com.catalogstudio.supportticket.entity.SupportChatMessage;
import com.catalogstudio.supportticket.entity.SupportChatSession;
import com.catalogstudio.supportticket.knowledge.KnowledgeRetrievalService;
import com.catalogstudio.supportticket.repository.SupportChatMessageRepository;
import com.catalogstudio.supportticket.repository.SupportChatSessionRepository;
import com.catalogstudio.supportticket.service.SupportMapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final SupportChatSessionRepository sessionRepository;
    private final SupportChatMessageRepository messageRepository;
    private final KnowledgeRetrievalService knowledgeRetrievalService;
    private final SupportAiClientResolver aiClientResolver;
    private final SupportChatGuard chatGuard;

    @Transactional
    public ChatSessionResponse createSession(CreateChatSessionRequest request) {
        AuthUser user = SecurityUtils.currentUser();
        SupportChatSession session = sessionRepository.save(SupportChatSession.builder()
                .customerUserId(user.id())
                .locale(SupportedLocales.normalize(request == null ? null : request.locale()))
                .status(ChatSessionStatus.ACTIVE)
                .build());
        return SupportMapper.toChatSession(session);
    }

    @Transactional
    public ChatMessageResponse postMessage(UUID sessionUuid, ChatMessageRequest request) {
        AuthUser user = SecurityUtils.currentUser();
        SupportChatSession session = sessionRepository
                .findByUuidAndCustomerUserId(sessionUuid, user.id())
                .orElseThrow(() -> ApiException.notFound("Chat session not found"));
        if (session.getStatus() == ChatSessionStatus.CLOSED) {
            throw ApiException.badRequest("Chat session is closed");
        }

        String content = chatGuard.sanitizeUserMessage(request.content());
        chatGuard.assertDailyQuota(user.id());

        SupportChatMessage userMessage = messageRepository.save(SupportChatMessage.builder()
                .sessionId(session.getId())
                .role(ChatMessageRole.USER)
                .content(content)
                .build());

        SupportAiClient.AiReply reply = aiClientResolver.isExternalLlmConfigured()
                ? SupportProductGuide.replyIfNative(session.getLocale(), content)
                : SupportProductGuide.reply(session.getLocale(), content);
        if (reply == null) {
            int maxTurns = chatGuard.historyTurnLimit();
            List<SupportChatMessage> history = new ArrayList<>(messageRepository.findRecentTurns(
                    session.getId(), userMessage.getId(), PageRequest.of(0, maxTurns)));
            Collections.reverse(history);
            List<SupportAiClient.ChatTurn> turns = history.stream()
                    .map(m -> new SupportAiClient.ChatTurn(
                            m.getRole() == ChatMessageRole.ASSISTANT ? "assistant" : "user",
                            m.getContent()))
                    .toList();

            var retrieval = knowledgeRetrievalService.retrieve(session.getLocale(), content);
            // Only pass curated KB when retrieval is grounded — prevents wrong-doc hallucinations.
            String kb = retrieval.grounded() ? retrieval.context() : "";
            reply = aiClientResolver.reply(session.getLocale(), turns, content, kb);

            // Empty/ungrounded retrieval → escalate to human ticket rather than invent features.
            if (!retrieval.grounded() && (reply == null || !reply.confident())) {
                reply = SupportAiClient.AiReply.escalate(SupportAiPrompts.escalateMessage(session.getLocale()));
            }
        }

        if (reply.suggestTicket()) {
            session.setStatus(ChatSessionStatus.ESCALATED);
            sessionRepository.save(session);
        }

        SupportChatMessage assistant = messageRepository.save(SupportChatMessage.builder()
                .sessionId(session.getId())
                .role(ChatMessageRole.ASSISTANT)
                .content(reply.content())
                .metadata(reply.suggestTicket() ? "{\"suggestTicket\":true}" : null)
                .build());
        return SupportMapper.toChatMessage(assistant, reply.suggestTicket());
    }

    @Transactional(readOnly = true)
    public ChatSessionResponse getSession(UUID sessionUuid) {
        AuthUser user = SecurityUtils.currentUser();
        SupportChatSession session = sessionRepository
                .findByUuidAndCustomerUserId(sessionUuid, user.id())
                .orElseThrow(() -> ApiException.notFound("Chat session not found"));
        return SupportMapper.toChatSession(session);
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> listMessages(UUID sessionUuid) {
        AuthUser user = SecurityUtils.currentUser();
        SupportChatSession session = sessionRepository
                .findByUuidAndCustomerUserId(sessionUuid, user.id())
                .orElseThrow(() -> ApiException.notFound("Chat session not found"));
        List<SupportChatMessage> recent = new ArrayList<>(
                messageRepository.findBySessionIdOrderByCreatedAtDesc(session.getId(), PageRequest.of(0, 200)));
        Collections.reverse(recent);
        return recent.stream()
                .map(m -> SupportMapper.toChatMessage(
                        m, m.getMetadata() != null && m.getMetadata().contains("suggestTicket")))
                .toList();
    }

    @Transactional
    public ChatSessionResponse updateLocale(UUID sessionUuid, UpdateChatLocaleRequest request) {
        AuthUser user = SecurityUtils.currentUser();
        SupportChatSession session = sessionRepository
                .findByUuidAndCustomerUserId(sessionUuid, user.id())
                .orElseThrow(() -> ApiException.notFound("Chat session not found"));
        session.setLocale(SupportedLocales.normalize(request.locale()));
        return SupportMapper.toChatSession(sessionRepository.save(session));
    }
}
