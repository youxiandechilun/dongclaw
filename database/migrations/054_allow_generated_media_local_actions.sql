-- 允许 Windows 客户端把供应商生成的图片或视频下载到授权 U 盘成果目录。
ALTER TABLE ai_local_actions
    DROP CHECK ck_ai_local_actions_type;

ALTER TABLE ai_local_actions
    ADD CONSTRAINT ck_ai_local_actions_type
        CHECK (action_type IN (
            'READ_TEXT', 'WRITE_TEXT', 'SEARCH_TEXT', 'RUN_PYTHON',
            'CREATE_ARTIFACT', 'IMPORT_MEDIA'
        ));
