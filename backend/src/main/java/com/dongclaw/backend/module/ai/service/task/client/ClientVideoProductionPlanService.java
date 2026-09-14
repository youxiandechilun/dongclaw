package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.module.ai.model.task.client.ClientTaskMediaInputRecord;
import com.dongclaw.backend.module.ai.provider.model.AiMediaGenerationResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ClientVideoProductionPlanService {

    private static final int MODEL_CLIP_SECONDS = 10;
    private final ObjectMapper objectMapper;

    public ClientVideoProductionPlanService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public boolean required(String prompt, List<ClientTaskMediaInputRecord> media) {
        return ClientVideoDurationParser.requestedSeconds(prompt) > MODEL_CLIP_SECONDS
                || media.size() > 1
                || media.stream().anyMatch(item -> item.mimeType().startsWith("audio/")
                || item.mimeType().startsWith("video/"));
    }

    public List<ClipRequest> clipRequests(String prompt) {
        final int target = ClientVideoDurationParser.requestedSeconds(prompt);
        final int count = Math.max(1, (target + MODEL_CLIP_SECONDS - 1) / MODEL_CLIP_SECONDS);
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(index -> new ClipRequest(
                        Math.min(MODEL_CLIP_SECONDS, Math.max(5,
                                target - index * MODEL_CLIP_SECONDS)),
                        prompt + "\n\n这是完整视频的第 " + (index + 1) + "/" + count
                                + " 个连续分镜。保持主体、服装、色彩和场景连续，"
                                + "镜头内容向前推进，不要重复上一镜。"))
                .toList();
    }

    public String serialize(
            String prompt,
            List<ClientTaskMediaInputRecord> media,
            List<AiMediaGenerationResult> generated) {
        final List<String> visualMaterialIds = media.stream()
                .filter(item -> item.mimeType().startsWith("image/")
                        || item.mimeType().startsWith("video/"))
                .map(ClientTaskMediaInputRecord::materialId).toList();
        final List<String> audioMaterialIds = media.stream()
                .filter(item -> item.mimeType().startsWith("audio/"))
                .map(ClientTaskMediaInputRecord::materialId).toList();
        final List<RemoteClip> clips = generated.stream()
                .map(item -> new RemoteClip(item.mediaUrl(),
                        item.durationSeconds() == null ? MODEL_CLIP_SECONDS
                                : item.durationSeconds()))
                .toList();
        final boolean portrait = prompt != null && (prompt.contains("9:16")
                || prompt.contains("竖屏") || prompt.contains("竖版"));
        final ProductionPlan plan = new ProductionPlan(
                ClientVideoDurationParser.requestedSeconds(prompt),
                portrait ? 1080 : 1920, portrait ? 1920 : 1080, 30,
                visualMaterialIds, audioMaterialIds, clips);
        try {
            return objectMapper.writeValueAsString(plan);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("长视频剪辑计划无法序列化", exception);
        }
    }

    public record ClipRequest(int durationSeconds, String prompt) {
    }

    private record RemoteClip(String sourceUrl, int durationSeconds) {
    }

    private record ProductionPlan(
            int targetDurationSeconds,
            int width,
            int height,
            int frameRate,
            List<String> visualMaterialIds,
            List<String> audioMaterialIds,
            List<RemoteClip> remoteClips) {
    }
}
