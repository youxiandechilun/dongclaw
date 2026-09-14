package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.local.service.ClientLocalActionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class ClientAiTaskWorker {

    private static final Logger LOGGER = LoggerFactory.getLogger(ClientAiTaskWorker.class);
    private final ClientAiTaskExecutionService executionService;

    public ClientAiTaskWorker(ClientAiTaskExecutionService executionService) {
        this.executionService = executionService;
    }

    @Async
    public void execute(UserPrincipal principal, String taskId) {
        LOGGER.info("Client AI task worker started taskId={}", taskId);
        try {
            executionService.execute(principal, taskId);
            LOGGER.info("Client AI task worker completed taskId={}", taskId);
        } catch (RuntimeException exception) {
            LOGGER.error("Client AI task worker failed taskId={}", taskId, exception);
        }
    }

    @Async
    public void continueLocal(ClientLocalActionService.ContinuationContext context) {
        final String taskId = context.task().publicId();
        LOGGER.info("Client AI local continuation started taskId={}", taskId);
        try {
            executionService.continueLocal(context);
            LOGGER.info("Client AI local continuation completed taskId={}", taskId);
        } catch (RuntimeException exception) {
            LOGGER.error("Client AI local continuation failed taskId={}", taskId, exception);
        }
    }
}
