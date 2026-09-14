package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.module.ai.model.route.AssistantCapabilityRouteCatalog;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class ClientTaskIntentResolver {

    public static final String IMAGE_GENERATION_RULE = "MEDIA_IMAGE_GENERATION_STANDARD";
    public static final String VIDEO_GENERATION_RULE = "MEDIA_VIDEO_GENERATION_STANDARD";
    public static final String TEXT_INPUT = "TEXT";
    public static final String VISION_INPUT = "VISION_IMAGE";
    public static final String TEXT_TO_IMAGE_INPUT = "TEXT_TO_IMAGE";
    public static final String IMAGE_TO_IMAGE_INPUT = "IMAGE_TO_IMAGE";
    public static final String TEXT_TO_VIDEO_INPUT = "TEXT_TO_VIDEO";
    public static final String IMAGE_TO_VIDEO_INPUT = "IMAGE_TO_VIDEO";

    private static final String[] IMAGE_ACTIONS = {
            "创建", "生成", "制作", "设计", "画", "出一张", "做", "绘制"
    };
    private static final String[] IMAGE_OBJECTS = {
            "图片", "照片", "图像", "插画", "海报", "头像", "视觉图",
            "封面", "壁纸", "配图", "宣传图", "效果图", "卡通图"
    };
    private static final String[] IMAGE_GENERATION_EXPRESSIONS = {
            "生图", "文生图", "图生图", "重新生成一张", "生成类似图片",
            "生成同款图片", "参考这张图生成", "根据这张图生成",
            "生成一只", "画一只", "imagegeneration", "generateimage", "generatephoto"
    };
    private static final String[] IMAGE_EDIT_EXPRESSIONS = {
            "修图", "改图", "编辑图片", "编辑照片", "修改图片", "修改照片",
            "重绘", "扩图", "局部重绘", "换背景", "改背景", "去背景", "抠图",
            "保持其他不变", "保持其余不变", "其他不要变", "其余不要变",
            "换成", "改成", "变成", "加上", "添加到图", "从图中删除", "从图片中移除"
    };
    private static final String[] VIDEO_GENERATION_EXPRESSIONS = {
            "生成视频", "创建视频", "制作视频", "做一个视频", "做段视频",
            "生成短片", "制作短片", "生视频", "文生视频", "图生视频",
            "转成视频", "做成视频", "剪辑视频", "剪视频", "视频剪辑",
            "自动分镜", "自动成片", "image-to-video", "text-to-video"
    };
    private static final String[] VIDEO_ACTIONS = {
            "生成", "创建", "制作", "做", "转成"
    };
    private static final String[] VIDEO_OBJECTS = {
            "视频", "短片", "动画", "动态影像"
    };
    private static final String[] IMAGE_MOTION_EXPRESSIONS = {
            "把图片动起来", "让图片动起来", "让照片动起来", "让图里的人动起来",
            "让图中的人动起来", "让图里的人走起来", "让图中的人走起来",
            "让图里的人跑起来", "让图中的人跑起来", "让图里的人说话",
            "让图中的人说话", "让画面动起来", "让它动起来", "首帧生成视频"
    };
    private static final String[] VISION_DOCUMENT_EXPRESSIONS = {
            "图片转文字", "图片转换成文字", "转成word", "转成excel", "转成文档",
            "整理成文档", "根据图片写", "根据截图写", "看图写", "提取表格"
    };
    private static final String[] IMAGE_NEGATIONS = {
            "不要生成图片", "不生成图片", "不用生成图片", "无需生成图片", "别生成图片",
            "不要生图", "不用生图", "不要改图", "不用改图", "别改图"
    };
    private static final String[] VIDEO_NEGATIONS = {
            "不要生成视频", "不生成视频", "不用生成视频", "无需生成视频", "别生成视频",
            "不是让你生成视频", "不要生视频", "不用生视频"
    };
    private static final String[] VISION_ONLY_EXPRESSIONS = {
            "只分析", "仅分析", "只识别", "仅识别", "只看图", "只解释",
            "只需要分析", "只需要识别", "不要修改，只", "不要生成，只"
    };

    public TaskIntent resolve(String content, boolean hasImages, String assistantSceneCode) {
        final String normalized = normalize(content);
        final boolean imageDenied = containsAny(normalized, IMAGE_NEGATIONS);
        final boolean videoDenied = containsAny(normalized, VIDEO_NEGATIONS);
        if (hasImages && containsAny(normalized, VISION_ONLY_EXPRESSIONS)) {
            return vision(assistantSceneCode);
        }
        if (!videoDenied && requestsVideo(normalized)) {
            return generation(assistantSceneCode, true, hasImages);
        }
        if (!imageDenied && requestsImage(normalized, hasImages)) {
            return generation(assistantSceneCode, false, hasImages);
        }
        if (hasImages) {
            return vision(assistantSceneCode);
        }
        return new TaskIntent(assistantSceneCode, "TEXT", TEXT_INPUT, null);
    }

    private TaskIntent generation(String scene, boolean video, boolean hasImages) {
        if (video) {
            return new TaskIntent(AssistantCapabilityRouteCatalog.videoGeneration(scene),
                    "VIDEO_GENERATION", hasImages ? IMAGE_TO_VIDEO_INPUT : TEXT_TO_VIDEO_INPUT,
                    VIDEO_GENERATION_RULE);
        }
        return new TaskIntent(AssistantCapabilityRouteCatalog.imageGeneration(scene),
                "IMAGE_GENERATION", hasImages ? IMAGE_TO_IMAGE_INPUT : TEXT_TO_IMAGE_INPUT,
                IMAGE_GENERATION_RULE);
    }

    private TaskIntent vision(String scene) {
        return new TaskIntent(scene, "VISION_TEXT", VISION_INPUT, null);
    }

    private boolean requestsImage(String content, boolean hasImages) {
        if (containsAny(content, IMAGE_GENERATION_EXPRESSIONS)) return true;
        if (hasImages && containsAny(content, IMAGE_EDIT_EXPRESSIONS)
                && !containsAny(content, VISION_DOCUMENT_EXPRESSIONS)) return true;
        return containsAny(content, IMAGE_ACTIONS) && containsAny(content, IMAGE_OBJECTS)
                && !containsAny(content, VISION_DOCUMENT_EXPRESSIONS);
    }

    private boolean requestsVideo(String content) {
        return containsAny(content, VIDEO_GENERATION_EXPRESSIONS)
                || containsAny(content, IMAGE_MOTION_EXPRESSIONS)
                || containsAny(content, VIDEO_ACTIONS) && containsAny(content, VIDEO_OBJECTS);
    }

    private String normalize(String content) {
        return content == null ? "" : content.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private boolean containsAny(String content, String[] candidates) {
        for (String candidate : candidates) {
            if (content.contains(candidate)) return true;
        }
        return false;
    }

    public record TaskIntent(
            String sceneCode,
            String taskType,
            String inputType,
            String billingRuleKey) {
    }
}
