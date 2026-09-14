package com.dongclaw.backend.module.ai.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.ai.mapper.provider.AiSceneRouteSqlProvider;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteCreation;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteRecord;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteUpdate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AiSceneRouteMapper {

    @Select("SELECT COUNT(*) FROM ai_scene_routes")
    long count();

    @SelectProvider(type = AiSceneRouteSqlProvider.class, method = "page")
    List<AiSceneRouteRecord> page(PageQuery query);

    @SelectProvider(type = AiSceneRouteSqlProvider.class, method = "findByPublicId")
    AiSceneRouteRecord findByPublicId(@Param("publicId") String publicId);

    @Select(AiSceneRouteSqlProvider.SELECT_FIELDS + " WHERE r.id = #{id}")
    AiSceneRouteRecord findById(@Param("id") long id);

    @SelectProvider(type = AiSceneRouteSqlProvider.class, method = "findActiveBySceneCode")
    AiSceneRouteRecord findActiveBySceneCode(@Param("sceneCode") String sceneCode);

    @Select("""
            SELECT COALESCE(MAX(route_version), 0)
            FROM ai_scene_routes WHERE scene_code = #{sceneCode} FOR UPDATE
            """)
    long maxVersionForUpdate(@Param("sceneCode") String sceneCode);

    @Insert("""
            INSERT INTO ai_scene_routes (
                public_id, scene_code, route_version, status, required_capability,
                primary_model_id, fallback_model_id, maximum_retries,
                task_timeout_seconds, created_by
            ) VALUES (
                #{publicId}, #{sceneCode}, #{routeVersion}, #{status}, #{requiredCapability},
                #{primaryModelId}, #{fallbackModelId}, #{maximumRetries},
                #{taskTimeoutSeconds}, #{createdBy}
            )
            """)
    int insert(AiSceneRouteCreation creation);

    @Update("""
            UPDATE ai_scene_routes
            SET required_capability = #{requiredCapability},
                primary_model_id = #{primaryModelId}, fallback_model_id = #{fallbackModelId},
                maximum_retries = #{maximumRetries},
                task_timeout_seconds = #{taskTimeoutSeconds}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int updateDraft(AiSceneRouteUpdate update);

    @Update("""
            UPDATE ai_scene_routes
            SET status = 'DISABLED', version = version + 1
            WHERE scene_code = #{sceneCode} AND status = 'ACTIVE' AND id <> #{exceptId}
            """)
    int disableOtherActive(
            @Param("sceneCode") String sceneCode,
            @Param("exceptId") long exceptId);

    @Update("""
            UPDATE ai_scene_routes
            SET status = 'ACTIVE', published_at = #{publishedAt}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("version") long version,
            @Param("publishedAt") OffsetDateTime publishedAt);
}
