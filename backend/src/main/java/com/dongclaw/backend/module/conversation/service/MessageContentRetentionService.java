package com.dongclaw.backend.module.conversation.service;

import com.dongclaw.backend.module.conversation.mapper.ChatMessageMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class MessageContentRetentionService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final ChatMessageMapper messageMapper;

    public MessageContentRetentionService(ChatMessageMapper messageMapper) {
        this.messageMapper = messageMapper;
    }

    @Scheduled(fixedDelay = 3_600_000L)
    @Transactional
    public void clearExpiredContents() {
        messageMapper.clearExpiredContent(OffsetDateTime.now(BUSINESS_ZONE));
    }
}
