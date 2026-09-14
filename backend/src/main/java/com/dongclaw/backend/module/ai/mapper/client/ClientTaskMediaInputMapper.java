package com.dongclaw.backend.module.ai.mapper.client;

import com.dongclaw.backend.module.ai.model.task.client.ClientTaskMediaInputCreation;
import com.dongclaw.backend.module.ai.model.task.client.ClientTaskMediaInputRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface ClientTaskMediaInputMapper {

    @Insert("""
            INSERT INTO ai_task_media_inputs (
                task_id, material_id, file_name, mime_type,
                content, content_sha256, size_bytes
            ) VALUES (
                #{taskId}, #{materialId}, #{fileName}, #{mimeType},
                #{content}, #{contentSha256}, #{sizeBytes}
            )
            """)
    int insert(ClientTaskMediaInputCreation creation);

    @Select("""
            SELECT id, task_id, material_id, file_name, mime_type,
                   content, content_sha256, size_bytes
            FROM ai_task_media_inputs
            WHERE task_id = #{taskId} AND content IS NOT NULL
            ORDER BY id
            """)
    List<ClientTaskMediaInputRecord> findActiveByTaskId(@Param("taskId") long taskId);

    @Update("""
            UPDATE ai_task_media_inputs
            SET content = NULL, cleared_at = #{clearedAt}
            WHERE task_id = #{taskId} AND content IS NOT NULL
            """)
    int clearByTaskId(
            @Param("taskId") long taskId,
            @Param("clearedAt") OffsetDateTime clearedAt);

    @Insert("""
            INSERT INTO ai_task_media_inputs (
                task_id, material_id, file_name, mime_type,
                content, content_sha256, size_bytes
            )
            SELECT #{targetTaskId}, material_id, file_name, mime_type,
                   content, content_sha256, size_bytes
            FROM ai_task_media_inputs
            WHERE task_id = #{sourceTaskId} AND content IS NOT NULL
            """)
    int copyActive(
            @Param("sourceTaskId") long sourceTaskId,
            @Param("targetTaskId") long targetTaskId);
}
