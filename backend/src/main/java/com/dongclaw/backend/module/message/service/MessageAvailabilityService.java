package com.dongclaw.backend.module.message.service;

import com.dongclaw.backend.module.message.mapper.MessageConfigurationMapper;
import org.springframework.stereotype.Service;

@Service
public class MessageAvailabilityService {

    private final MessageConfigurationMapper messageConfigurationMapper;

    public MessageAvailabilityService(MessageConfigurationMapper messageConfigurationMapper) {
        this.messageConfigurationMapper = messageConfigurationMapper;
    }

    public boolean isSmsVerificationAvailable() {
        return messageConfigurationMapper.findActive() != null;
    }
}
