package com.dongclaw.backend.module.ai.model.route;

import java.util.List;

public final class AssistantCapabilityRouteCatalog {

    private static final String VISION_SUFFIX = "_IMAGE_UNDERSTANDING";
    private static final String IMAGE_SUFFIX = "_IMAGE_GENERATION";
    private static final String VIDEO_SUFFIX = "_VIDEO_GENERATION";

    public static final List<BaseScene> BASE_SCENES = List.of(
            new BaseScene("DOCUMENT_WORK", "文档工作"),
            new BaseScene("SPREADSHEET_WORK", "表格工作"),
            new BaseScene("FINANCE_WORK", "财务工作"),
            new BaseScene("CODE_WORK", "编程工作"),
            new BaseScene("PRESENTATION_WORK", "演示工作"),
            new BaseScene("RESEARCH_WORK", "研究工作"),
            new BaseScene("PLANNING_WORK", "策划工作"),
            new BaseScene("COMMUNICATION_WORK", "沟通工作"),
            new BaseScene("TRANSLATION_WORK", "翻译工作"),
            new BaseScene("CREATIVE_WORK", "创意工作"));

    private AssistantCapabilityRouteCatalog() {
    }

    public static String imageUnderstanding(String baseSceneCode) {
        return requireBase(baseSceneCode) + VISION_SUFFIX;
    }

    public static String imageGeneration(String baseSceneCode) {
        return requireBase(baseSceneCode) + IMAGE_SUFFIX;
    }

    public static String videoGeneration(String baseSceneCode) {
        return requireBase(baseSceneCode) + VIDEO_SUFFIX;
    }

    public static String baseScene(String sceneCode) {
        for (String suffix : List.of(VISION_SUFFIX, IMAGE_SUFFIX, VIDEO_SUFFIX)) {
            if (sceneCode != null && sceneCode.endsWith(suffix)) {
                return requireBase(sceneCode.substring(0, sceneCode.length() - suffix.length()));
            }
        }
        return requireBase(sceneCode);
    }

    public static List<RequiredRoute> requiredRoutes(String baseSceneCode) {
        final String base = requireBase(baseSceneCode);
        return List.of(
                new RequiredRoute(base, AiSceneCapability.TEXT_GENERATION),
                new RequiredRoute(imageUnderstanding(base), AiSceneCapability.IMAGE_UNDERSTANDING),
                new RequiredRoute(imageGeneration(base), AiSceneCapability.IMAGE_GENERATION),
                new RequiredRoute(videoGeneration(base), AiSceneCapability.VIDEO_GENERATION));
    }

    public static boolean supportsBaseScene(String sceneCode) {
        return sceneCode != null && sceneCode.length() <= 43
                && sceneCode.matches("[A-Z][A-Z0-9_]*");
    }

    private static String requireBase(String sceneCode) {
        if (!supportsBaseScene(sceneCode)) {
            throw new IllegalArgumentException("不支持的 dong虾基础场景：" + sceneCode);
        }
        return sceneCode;
    }

    public record BaseScene(String code, String name) {
    }

    public record RequiredRoute(String sceneCode, AiSceneCapability capability) {
    }
}
