-- 为场景路由补充可验证的模型能力要求。
USE dongclaw;

ALTER TABLE ai_scene_routes
    ADD COLUMN required_capability VARCHAR(32) NOT NULL
        COMMENT '场景所需模型能力' AFTER status,
    ADD CONSTRAINT ck_ai_scene_routes_capability CHECK (
        required_capability IN (
            'TEXT_GENERATION',
            'IMAGE_UNDERSTANDING',
            'IMAGE_GENERATION',
            'VIDEO_GENERATION',
            'TOOL_CALLING'
        )
    );
