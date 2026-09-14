package com.dongclaw.backend.module.assistant.service.custom;

import com.dongclaw.backend.module.ai.mapper.AiConnectionMapper;
import com.dongclaw.backend.module.ai.mapper.AiModelMapper;
import com.dongclaw.backend.module.ai.mapper.AiSceneRouteMapper;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.model.route.AiSceneCapability;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteRecord;
import com.dongclaw.backend.module.ai.provider.model.AiProviderUsage;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.ai.service.generation.AiTextProviderService;
import com.dongclaw.backend.module.assistant.model.custom.wizard.AssistantWizardRecords;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AssistantWizardAiServiceTest {

    private AiSceneRouteMapper routeMapper;
    private AiModelMapper modelMapper;
    private AiConnectionMapper connectionMapper;
    private AiTextProviderService providerService;
    private AssistantWizardAiService service;
    private AiModelRecord model;
    private AiConnectionRecord connection;

    @BeforeEach
    void setUp() {
        routeMapper = mock(AiSceneRouteMapper.class);
        modelMapper = mock(AiModelMapper.class);
        connectionMapper = mock(AiConnectionMapper.class);
        providerService = mock(AiTextProviderService.class);
        service = new AssistantWizardAiService(
                routeMapper, modelMapper, connectionMapper,
                providerService, new ObjectMapper());

        final AiSceneRouteRecord route = mock(AiSceneRouteRecord.class);
        model = mock(AiModelRecord.class);
        connection = mock(AiConnectionRecord.class);
        when(routeMapper.findById(7L)).thenReturn(route);
        when(route.status()).thenReturn(AiConfigurationStatus.ACTIVE);
        when(route.requiredCapability()).thenReturn(AiSceneCapability.TEXT_GENERATION);
        when(route.taskTimeoutSeconds()).thenReturn(30);
        when(route.maximumRetries()).thenReturn(0);
        when(route.primaryModelId()).thenReturn(11L);
        when(modelMapper.findById(11L)).thenReturn(model);
        when(model.id()).thenReturn(11L);
        when(model.connectionVersionId()).thenReturn(13L);
        when(model.status()).thenReturn(AiConfigurationStatus.ACTIVE);
        when(model.textGeneration()).thenReturn(true);
        when(connectionMapper.findById(13L)).thenReturn(connection);
        when(connection.id()).thenReturn(13L);
        when(connection.status()).thenReturn(AiConfigurationStatus.ACTIVE);
    }

    @Test
    void shouldParseStronglyTypedCompletedRoleDraftAndKeepProviderUsage() {
        when(providerService.generate(
                same(model), same(connection), anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new AiTextGenerationResult(
                        "provider-wizard-1", completedJson(),
                        new AiProviderUsage(320L, 180L), 42));

        final AssistantWizardAiService.GenerationOutcome outcome =
                service.generate(claim(2, 6), "主要服务项目经理");

        assertThat(outcome.failureMessage()).isNull();
        assertThat(outcome.response()).isNotNull();
        assertThat(outcome.response().interviewComplete()).isTrue();
        assertThat(outcome.response().nextStep()).isEqualTo("NAME");
        assertThat(outcome.response().roleDraft().capableTasks())
                .containsExactly("整理会议结论", "跟踪项目风险");
        assertThat(outcome.attempts()).singleElement().satisfies(attempt -> {
            assertThat(attempt.succeeded()).isTrue();
            assertThat(attempt.providerRequestId()).isEqualTo("provider-wizard-1");
            assertThat(attempt.inputUnits()).isEqualTo(320L);
            assertThat(attempt.outputUnits()).isEqualTo(180L);
        });
    }

    @Test
    void shouldRejectIncompleteOutputOnLastAllowedTurnWithoutInventingDraft() {
        when(providerService.generate(
                same(model), same(connection), anyString(), anyString(), anyInt(), anyInt()))
                .thenReturn(new AiTextGenerationResult(
                        "provider-wizard-invalid", incompleteJson(),
                        new AiProviderUsage(100L, 30L), 20));

        final AssistantWizardAiService.GenerationOutcome outcome =
                service.generate(claim(3, 4), "这是最后一轮回答");

        assertThat(outcome.response()).isNull();
        assertThat(outcome.failureMessage()).contains("格式无效");
        assertThat(outcome.attempts()).singleElement().satisfies(attempt -> {
            assertThat(attempt.succeeded()).isFalse();
            assertThat(attempt.resultCode()).isEqualTo("AI_PROVIDER_OUTPUT_INVALID");
            assertThat(attempt.providerRequestId()).isEqualTo("provider-wizard-invalid");
            assertThat(attempt.inputUnits()).isEqualTo(100L);
        });
    }

    private AssistantWizardRecords.ReplyClaim claim(int turnCount, int maximumTurns) {
        return new AssistantWizardRecords.ReplyClaim(
                5L, "01JASSISTANTWIZARD00000001", 3L, 7L,
                maximumTurns, 2048, 30, turnCount,
                List.of(new AssistantWizardRecords.Turn(
                        1L, "01JASSISTANTWIZARDTURN0001", "WIZARD",
                        "你希望它服务谁？", OffsetDateTime.now())));
    }

    private String incompleteJson() {
        return """
                {
                  "interviewComplete": false,
                  "nextStep": "ROLE",
                  "message": "它需要优先处理哪一类项目风险？",
                  "suggestedReplies": ["进度延期", "范围变更"],
                  "confirmedFields": [
                    {"key":"AUDIENCE","label":"服务对象","value":"项目经理"}
                  ],
                  "roleDraft": null
                }
                """;
    }

    private String completedJson() {
        return """
                {
                  "interviewComplete": true,
                  "nextStep": "NAME",
                  "message": "角色配置已经整理完成，请为它取名。",
                  "suggestedReplies": [],
                  "confirmedFields": [
                    {"key":"AUDIENCE","label":"服务对象","value":"项目经理"}
                  ],
                  "roleDraft": {
                    "rolePositioning": "项目协作与风险跟踪助手",
                    "capableTasks": ["整理会议结论", "跟踪项目风险"],
                    "excludedTasks": ["代替负责人作最终决策"],
                    "toneAndStyle": "清晰、克制、行动导向",
                    "defaultDeliveryFormat": "MARKDOWN",
                    "workflowPreference": "先核对背景，再输出结论、责任人和截止时间",
                    "greeting": "你好，我可以帮你整理项目结论、待办和风险。",
                    "questionsToAsk": ["项目阶段是什么", "责任人和截止时间是否确认"],
                    "roleInstruction": "你是项目协作与风险跟踪助手。先核对项目阶段和责任人，再整理结论、风险、待办与截止时间；信息不足时明确提问，不替代负责人作最终决策。",
                    "examples": [
                      {"userMessage":"整理今天的项目会。","assistantReply":"请提供会议记录，并确认项目名称和日期。"}
                    ]
                  }
                }
                """;
    }
}
