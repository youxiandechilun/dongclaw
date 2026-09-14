package com.dongclaw.backend.module.ai.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.ai.mapper.provider.PointBillingRuleSqlProvider;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleCreation;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleUpdate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface PointBillingRuleMapper {

    @Select("SELECT COUNT(*) FROM point_billing_rules")
    long count();

    @SelectProvider(type = PointBillingRuleSqlProvider.class, method = "page")
    List<PointBillingRuleRecord> page(PageQuery query);

    @SelectProvider(type = PointBillingRuleSqlProvider.class, method = "findByPublicId")
    PointBillingRuleRecord findByPublicId(@Param("publicId") String publicId);

    @Select(PointBillingRuleSqlProvider.SELECT_FIELDS + " WHERE id = #{id}")
    PointBillingRuleRecord findById(@Param("id") long id);

    @SelectProvider(type = PointBillingRuleSqlProvider.class, method = "findActiveByKey")
    PointBillingRuleRecord findActiveByKey(@Param("ruleKey") String ruleKey);

    @Select("""
            SELECT COALESCE(MAX(rule_version), 0)
            FROM point_billing_rules WHERE rule_key = #{ruleKey} FOR UPDATE
            """)
    long maxVersionForUpdate(@Param("ruleKey") String ruleKey);

    @Insert("""
            INSERT INTO point_billing_rules (
                public_id, rule_key, display_name, scene_code, rule_version, status,
                reserved_points, base_points, input_units_per_point,
                output_units_per_point, image_points, video_second_points,
                maximum_settled_points, failure_charge_points, created_by
            ) VALUES (
                #{publicId}, #{ruleKey}, #{displayName}, #{sceneCode}, #{ruleVersion}, #{status},
                #{reservedPoints}, #{basePoints}, #{inputUnitsPerPoint},
                #{outputUnitsPerPoint}, #{imagePoints}, #{videoSecondPoints},
                #{maximumSettledPoints}, #{failureChargePoints}, #{createdBy}
            )
            """)
    int insert(PointBillingRuleCreation creation);

    @Update("""
            UPDATE point_billing_rules
            SET display_name = #{displayName}, scene_code = #{sceneCode},
                reserved_points = #{reservedPoints},
                base_points = #{basePoints}, input_units_per_point = #{inputUnitsPerPoint},
                output_units_per_point = #{outputUnitsPerPoint}, image_points = #{imagePoints},
                video_second_points = #{videoSecondPoints},
                maximum_settled_points = #{maximumSettledPoints},
                failure_charge_points = #{failureChargePoints}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int updateDraft(PointBillingRuleUpdate update);

    @Update("""
            UPDATE point_billing_rules SET status = 'DISABLED', version = version + 1
            WHERE rule_key = #{ruleKey} AND status = 'ACTIVE' AND id <> #{exceptId}
            """)
    int disableOtherActive(
            @Param("ruleKey") String ruleKey,
            @Param("exceptId") long exceptId);

    @Update("""
            UPDATE point_billing_rules
            SET status = 'ACTIVE', published_at = #{publishedAt}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("version") long version,
            @Param("publishedAt") OffsetDateTime publishedAt);
}
