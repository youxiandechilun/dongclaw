package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.module.ai.mapper.AiConnectionMapper;
import com.dongclaw.backend.module.ai.mapper.AiModelMapper;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientTaskMediaInputRecord;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationResult;
import com.dongclaw.backend.module.ai.provider.model.AiProviderUsage;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.ai.service.generation.AiMediaProviderService;
import com.dongclaw.backend.module.ai.service.generation.AiTextProviderService;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import com.dongclaw.backend.module.ai.service.task.client.budget.ClientTaskPointBudgetGuard;
import com.dongclaw.backend.module.conversation.service.context.ClientSessionContextService;
import com.dongclaw.backend.module.local.model.ClientLocalActions;
import com.dongclaw.backend.module.local.service.ArtifactFileNameService;
import com.dongclaw.backend.module.local.service.ClientLocalActionService;
import com.dongclaw.backend.module.skill.service.runtime.SkillExecutionContextService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClientMultimodalTaskExecutionServiceTest {

    @Test
    void shouldRecognizeImagesBeforeTextReasoningWithoutPassingImageBytesToTextModel() {
        final ClientAiTaskLifecycleService lifecycle = mock(
                ClientAiTaskLifecycleService.class);
        final ClientTaskMediaInputService mediaInputs = mock(
                ClientTaskMediaInputService.class);
        final AiSceneRouteService routes = mock(AiSceneRouteService.class);
        final AiModelMapper models = mock(AiModelMapper.class);
        final AiConnectionMapper connections = mock(AiConnectionMapper.class);
        final AiMediaProviderService mediaProvider = mock(AiMediaProviderService.class);
        final AiTextProviderService textProvider = mock(AiTextProviderService.class);
        final SkillExecutionContextService skills = mock(SkillExecutionContextService.class);
        final ClientTaskDeliveryPreferenceService delivery = mock(
                ClientTaskDeliveryPreferenceService.class);
        final ClientTaskStreamService stream = mock(ClientTaskStreamService.class);
        final ClientSessionContextService context = mock(ClientSessionContextService.class);
        final ClientTaskPointBudgetGuard budget = mock(ClientTaskPointBudgetGuard.class);
        final ClientLocalActionService localActions = mock(ClientLocalActionService.class);
        final ClientVideoProductionPlanService videoPlans = mock(
                ClientVideoProductionPlanService.class);
        final ClientMultimodalTaskExecutionService service =
                new ClientMultimodalTaskExecutionService(
                        lifecycle, mediaInputs, routes, models, connections,
                        mediaProvider, textProvider, skills, delivery, stream, context,
                        budget, localActions, videoPlans, new ArtifactFileNameService());

        final ClientAiTaskRecord task = mock(ClientAiTaskRecord.class);
        final AiSceneRouteRecord visionRoute = mock(AiSceneRouteRecord.class);
        final AiSceneRouteRecord textRoute = mock(AiSceneRouteRecord.class);
        final AiModelRecord visionModel = model(101, 1001);
        final AiModelRecord textModel = model(202, 2002);
        final AiConnectionRecord visionConnection = mock(AiConnectionRecord.class);
        final AiConnectionRecord textConnection = mock(AiConnectionRecord.class);
        final ClientTaskMediaInputRecord image = new ClientTaskMediaInputRecord(
                1, 7, "123e4567-e89b-42d3-a456-426614174000",
                "clipboard.png", "image/png",
                "image-content".getBytes(StandardCharsets.UTF_8), "sha256", 13);

        when(task.taskType()).thenReturn("VISION_TEXT");
        when(task.id()).thenReturn(7L);
        when(task.userId()).thenReturn(8L);
        when(task.publicId()).thenReturn("task-public-id");
        when(task.sessionPublicId()).thenReturn("session-public-id");
        when(task.routeSceneCode()).thenReturn("DOCUMENT_WORK");
        when(task.modelId()).thenReturn(202L);
        when(task.sourceMessageContent()).thenReturn("解释图片中的内容");
        when(task.assistantRoleInstruction()).thenReturn("严谨回答");
        when(mediaInputs.active(7L)).thenReturn(List.of(image));
        when(routes.requiredActiveBySceneCode("DOCUMENT_WORK_IMAGE_UNDERSTANDING"))
                .thenReturn(visionRoute);
        when(routes.requiredActiveBySceneCode("DOCUMENT_WORK")).thenReturn(textRoute);
        when(visionRoute.primaryModelId()).thenReturn(101L);
        when(textRoute.primaryModelId()).thenReturn(202L);
        when(models.findById(101L)).thenReturn(visionModel);
        when(models.findById(202L)).thenReturn(textModel);
        when(connections.findById(1001L)).thenReturn(visionConnection);
        when(connections.findById(2002L)).thenReturn(textConnection);
        when(lifecycle.startStage(task, 1, "IMAGE_UNDERSTANDING")).thenReturn(11L);
        when(lifecycle.startStage(task, 2, "PROMPT_REASONING")).thenReturn(12L);
        final AiTextGenerationResult understood = new AiTextGenerationResult(
                "vision-request", "图片里有一只橙色虾和中文标题。",
                new AiProviderUsage(120L, 30L), 25L);
        when(mediaProvider.understand(
                eq(visionModel), eq(visionConnection), anyString(), anyList(),
                anyInt(), anyInt())).thenReturn(understood);
        when(skills.appendTo(7L, "严谨回答")).thenReturn("严谨回答\n技能说明");
        when(delivery.appendTo(8L, "严谨回答\n技能说明"))
                .thenReturn("严谨回答\n技能说明\n中文交付");
        when(context.prompt(8L, "session-public-id")).thenReturn("本会话最近消息");
        final var pointBudget = mock(
                com.dongclaw.backend.module.ai.service.task.client.budget.ClientTaskPointBudget.class);
        when(budget.open(eq(task), anyString(), anyString(), eq(120L), eq(30L)))
                .thenReturn(pointBudget);
        final AiTextGenerationResult answer = new AiTextGenerationResult(
                "text-request", "这是一张 dong虾产品图。",
                new AiProviderUsage(80L, 20L), 30L);
        when(textProvider.generateStreaming(
                eq(textModel), eq(textConnection), anyString(), anyString(),
                anyInt(), anyInt(), any())).thenReturn(answer);

        service.execute(task, System.nanoTime() + 5_000_000_000L);

        final InOrder order = inOrder(mediaProvider, textProvider);
        order.verify(mediaProvider).understand(
                eq(visionModel), eq(visionConnection), anyString(), anyList(),
                anyInt(), anyInt());
        final ArgumentCaptor<String> textContent = ArgumentCaptor.forClass(String.class);
        order.verify(textProvider).generateStreaming(
                eq(textModel), eq(textConnection), anyString(), textContent.capture(),
                anyInt(), anyInt(), any());
        assertThat(textContent.getValue())
                .contains("本会话最近消息", "当前消息所附图片的识别结果", "图片里有一只橙色虾和中文标题")
                .doesNotContain("data:image/", "aW1hZ2UtY29udGVudA==");
        verify(lifecycle).succeedWithPriorUsage(
                task, 12L, textModel, textConnection, answer, 120L, 30L);
        verify(mediaInputs).clear(7L);
    }

    @Test
    void shouldPassOriginalImageAndPromptDirectlyToImageModel() {
        final Dependencies dependencies = dependencies();
        final String originalPrompt = "把背景改成海边，其他不要变";
        final ClientAiTaskRecord task = mediaTask(
                "IMAGE_GENERATION", 303L, originalPrompt);
        final ClientTaskMediaInputRecord image = image(7L);
        final List<String> originalImages = List.of(
                "data:image/png;base64,aW1hZ2UtY29udGVudA==");
        final AiModelRecord imageModel = model(303, 3003);
        final AiConnectionRecord imageConnection = mock(AiConnectionRecord.class);
        when(dependencies.mediaInputs.active(7L)).thenReturn(List.of(image));
        when(dependencies.models.findById(303L)).thenReturn(imageModel);
        when(dependencies.connections.findById(3003L)).thenReturn(imageConnection);
        when(dependencies.lifecycle.startStage(task, 1, "IMAGE_GENERATION")).thenReturn(13L);
        when(dependencies.mediaProvider.generateImage(
                eq(imageModel), eq(imageConnection), eq(originalPrompt),
                eq(originalImages), anyInt())).thenReturn(new AiMediaGenerationResult(
                "image-request", "https://cdn.example.test/result.jpg",
                "image", null, 100L));

        dependencies.service.execute(task, System.nanoTime() + 5_000_000_000L);

        final InOrder order = inOrder(
                dependencies.mediaProvider, dependencies.localActions,
                dependencies.mediaInputs);
        order.verify(dependencies.mediaProvider).generateImage(
                eq(imageModel), eq(imageConnection), eq(originalPrompt),
                eq(originalImages), anyInt());
        final ArgumentCaptor<ClientLocalActions.Plan> plan = ArgumentCaptor.forClass(
                ClientLocalActions.Plan.class);
        order.verify(dependencies.localActions).queue(
                eq(task), plan.capture(), eq(13L), eq(2),
                eq(imageModel), eq(imageConnection), any());
        order.verify(dependencies.mediaInputs).clear(7L);
        assertThat(plan.getValue().actions()).singleElement().satisfies(action -> {
            assertThat(action.type()).isEqualTo(ClientLocalActions.Type.IMPORT_MEDIA);
            assertThat(action.path()).isEqualTo("把背景改成海边-其他不要变.jpg");
            assertThat(action.content()).isEqualTo("https://cdn.example.test/result.jpg");
            assertThat(action.arguments()).containsExactly("IMAGE");
        });
    }

    @Test
    void shouldQueueGeneratedVideoWithSafeDefaultDuration() {
        final Dependencies dependencies = dependencies();
        final String originalPrompt = "让图里的人走起来";
        final ClientAiTaskRecord task = mediaTask(
                "VIDEO_GENERATION", 404L, originalPrompt);
        final List<String> originalImages = List.of(
                "data:image/png;base64,aW1hZ2UtY29udGVudA==");
        final AiModelRecord videoModel = model(404, 4004);
        final AiConnectionRecord videoConnection = mock(AiConnectionRecord.class);
        when(dependencies.mediaInputs.active(7L)).thenReturn(List.of(image(7L)));
        when(dependencies.models.findById(404L)).thenReturn(videoModel);
        when(dependencies.connections.findById(4004L)).thenReturn(videoConnection);
        when(dependencies.lifecycle.startStage(task, 1, "VIDEO_GENERATION")).thenReturn(21L);
        when(dependencies.mediaProvider.generateVideo(
                eq(videoModel), eq(videoConnection), eq(originalPrompt),
                eq(originalImages), eq(5), anyInt())).thenReturn(new AiMediaGenerationResult(
                "video-request", "https://cdn.example.test/result.mp4",
                "video", null, 200L));

        dependencies.service.execute(task, System.nanoTime() + 5_000_000_000L);

        final ArgumentCaptor<ClientLocalActions.Plan> plan = ArgumentCaptor.forClass(
                ClientLocalActions.Plan.class);
        verify(dependencies.localActions).queue(
                eq(task), plan.capture(), eq(21L), eq(2),
                eq(videoModel), eq(videoConnection), any());
        assertThat(plan.getValue().actions()).singleElement().satisfies(action -> {
            assertThat(action.type()).isEqualTo(ClientLocalActions.Type.IMPORT_MEDIA);
            assertThat(action.path()).isEqualTo("让图里的人走起来.mp4");
            assertThat(action.arguments()).containsExactly("VIDEO", "5");
        });
    }

    private Dependencies dependencies() {
        final ClientAiTaskLifecycleService lifecycle = mock(ClientAiTaskLifecycleService.class);
        final ClientTaskMediaInputService mediaInputs = mock(ClientTaskMediaInputService.class);
        final AiSceneRouteService routes = mock(AiSceneRouteService.class);
        final AiModelMapper models = mock(AiModelMapper.class);
        final AiConnectionMapper connections = mock(AiConnectionMapper.class);
        final AiMediaProviderService mediaProvider = mock(AiMediaProviderService.class);
        final AiTextProviderService textProvider = mock(AiTextProviderService.class);
        final ClientLocalActionService localActions = mock(ClientLocalActionService.class);
        final ClientVideoProductionPlanService videoPlans = mock(
                ClientVideoProductionPlanService.class);
        final ClientMultimodalTaskExecutionService service = new ClientMultimodalTaskExecutionService(
                lifecycle, mediaInputs, routes, models, connections, mediaProvider,
                textProvider, mock(SkillExecutionContextService.class),
                mock(ClientTaskDeliveryPreferenceService.class),
                mock(ClientTaskStreamService.class), mock(ClientSessionContextService.class),
                mock(ClientTaskPointBudgetGuard.class), localActions, videoPlans,
                new ArtifactFileNameService());
        return new Dependencies(service, lifecycle, mediaInputs, routes, models,
                connections, mediaProvider, textProvider, localActions);
    }

    private ClientAiTaskRecord mediaTask(String taskType, long modelId, String content) {
        final ClientAiTaskRecord task = mock(ClientAiTaskRecord.class);
        when(task.taskType()).thenReturn(taskType);
        when(task.id()).thenReturn(7L);
        when(task.publicId()).thenReturn("task-public-id");
        when(task.routeSceneCode()).thenReturn("DOCUMENT_WORK");
        when(task.modelId()).thenReturn(modelId);
        when(task.sourceMessageContent()).thenReturn(content);
        return task;
    }

    private ClientTaskMediaInputRecord image(long taskId) {
        return new ClientTaskMediaInputRecord(
                1, taskId, "123e4567-e89b-42d3-a456-426614174000",
                "clipboard.png", "image/png",
                "image-content".getBytes(StandardCharsets.UTF_8), "sha256", 13);
    }

    private AiModelRecord model(long id, long connectionId) {
        final AiModelRecord model = mock(AiModelRecord.class);
        when(model.id()).thenReturn(id);
        when(model.connectionVersionId()).thenReturn(connectionId);
        when(model.maximumOutputUnits()).thenReturn(2_048L);
        return model;
    }

    private record Dependencies(
            ClientMultimodalTaskExecutionService service,
            ClientAiTaskLifecycleService lifecycle,
            ClientTaskMediaInputService mediaInputs,
            AiSceneRouteService routes,
            AiModelMapper models,
            AiConnectionMapper connections,
            AiMediaProviderService mediaProvider,
            AiTextProviderService textProvider,
            ClientLocalActionService localActions) {
    }
}
