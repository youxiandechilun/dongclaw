package com.dongclaw.backend.module.point.mapper;

import com.dongclaw.backend.module.point.model.GiftRuleModels;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface GiftRuleMapper {
    @Select("SELECT COUNT(*) FROM gift_rule_versions") long count();

    @Select("""
            SELECT id, public_id, rule_key, rule_version, rule_type, name,
                   gift_points, starts_at, ends_at, per_user_limit, status,
                   published_at, created_by, version, created_at, updated_at
            FROM gift_rule_versions ORDER BY created_at DESC, id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<GiftRuleModels.Record> page(@Param("limit") int limit, @Param("offset") int offset);

    @Select("""
            SELECT id, public_id, rule_key, rule_version, rule_type, name,
                   gift_points, starts_at, ends_at, per_user_limit, status,
                   published_at, created_by, version, created_at, updated_at
            FROM gift_rule_versions WHERE public_id = #{publicId} FOR UPDATE
            """)
    GiftRuleModels.Record findForUpdate(@Param("publicId") String publicId);

    @Select("SELECT COALESCE(MAX(rule_version), 0) FROM gift_rule_versions WHERE rule_key = #{key} FOR UPDATE")
    long maxVersion(@Param("key") String key);

    @Insert("""
            INSERT INTO gift_rule_versions (public_id, rule_key, rule_version,
                rule_type, name, gift_points, starts_at, ends_at, per_user_limit, created_by)
            VALUES (#{publicId}, #{request.ruleKey}, #{ruleVersion}, #{request.type},
                #{request.name}, #{request.giftPoints}, #{request.startsAt}, #{request.endsAt},
                #{request.perUserLimit}, #{administratorId})
            """)
    int insert(@Param("publicId") String publicId, @Param("ruleVersion") long ruleVersion,
               @Param("request") GiftRuleModels.Create request,
               @Param("administratorId") long administratorId);

    @Update("""
            UPDATE gift_rule_versions SET status = 'SUPERSEDED', version = version + 1
            WHERE status = 'PUBLISHED' AND (rule_key = #{ruleKey}
              OR (#{type} = 'REGISTRATION' AND rule_type = 'REGISTRATION'))
            """)
    int supersede(@Param("ruleKey") String ruleKey, @Param("type") GiftRuleModels.Type type);

    @Update("""
            UPDATE gift_rule_versions SET status = 'PUBLISHED', published_at = #{now}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int publish(@Param("id") long id, @Param("version") long version, @Param("now") OffsetDateTime now);

    @Select("""
            SELECT id, public_id, rule_key, rule_version, rule_type, name,
                   gift_points, starts_at, ends_at, per_user_limit, status,
                   published_at, created_by, version, created_at, updated_at
            FROM gift_rule_versions
            WHERE status = 'PUBLISHED' AND rule_type = 'REGISTRATION'
              AND (starts_at IS NULL OR starts_at <= #{now})
              AND (ends_at IS NULL OR ends_at > #{now})
            LIMIT 1
            """)
    GiftRuleModels.Record activeRegistration(@Param("now") OffsetDateTime now);

    @Insert("""
            INSERT INTO gift_grants (public_id, rule_version_id, user_id,
                point_transaction_id, granted_points, granted_at)
            VALUES (#{publicId}, #{ruleId}, #{userId}, #{transactionId}, #{points}, #{now})
            """)
    int insertGrant(@Param("publicId") String publicId, @Param("ruleId") long ruleId,
                    @Param("userId") long userId, @Param("transactionId") long transactionId,
                    @Param("points") long points, @Param("now") OffsetDateTime now);
}
