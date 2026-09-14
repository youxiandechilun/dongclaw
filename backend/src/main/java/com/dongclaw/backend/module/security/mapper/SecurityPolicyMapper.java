package com.dongclaw.backend.module.security.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.security.model.record.SecurityPolicyCreation;
import com.dongclaw.backend.module.security.model.record.SecurityPolicyRecord;
import com.dongclaw.backend.module.security.model.record.SecurityPolicyUpdate;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface SecurityPolicyMapper {

    @Select("SELECT COUNT(*) FROM security_policy_versions")
    long count();

    @SelectProvider(type = SecurityPolicySqlProvider.class, method = "page")
    List<SecurityPolicyRecord> page(PageQuery query);

    @SelectProvider(type = SecurityPolicySqlProvider.class, method = "findByPublicId")
    SecurityPolicyRecord findByPublicId(@Param("publicId") String publicId);

    @Select("""
            SELECT COALESCE(MAX(policy_version), 0)
            FROM security_policy_versions
            WHERE policy_key = #{policyKey}
            FOR UPDATE
            """)
    long maxVersionForUpdate(@Param("policyKey") String policyKey);

    @Insert("""
            INSERT INTO security_policy_versions (
                public_id, policy_key, policy_version, policy_type, risk_level,
                subject, status, window_seconds, max_attempts, lock_seconds,
                amount_threshold_fen, require_mfa, retention_days,
                validation_code, validation_message, last_validated_at, created_by
            ) VALUES (
                #{publicId}, #{policyKey}, #{policyVersion}, #{policyType}, #{riskLevel},
                #{subject}, #{status}, #{windowSeconds}, #{maxAttempts}, #{lockSeconds},
                #{amountThresholdFen}, #{requireMfa}, #{retentionDays},
                #{validationCode}, #{validationMessage}, #{lastValidatedAt}, #{createdBy}
            )
            """)
    int insert(SecurityPolicyCreation creation);

    @Update("""
            UPDATE security_policy_versions
            SET risk_level = #{riskLevel}, subject = #{subject},
                window_seconds = #{windowSeconds}, max_attempts = #{maxAttempts},
                lock_seconds = #{lockSeconds}, amount_threshold_fen = #{amountThresholdFen},
                require_mfa = #{requireMfa}, retention_days = #{retentionDays},
                validation_code = #{validationCode}, validation_message = #{validationMessage},
                last_validated_at = #{lastValidatedAt}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int updateDraft(SecurityPolicyUpdate update);

    @Select("""
            SELECT cidr FROM security_policy_ip_ranges
            WHERE policy_version_id = #{policyId}
            ORDER BY cidr
            """)
    List<String> ipRanges(@Param("policyId") long policyId);

    @Delete("DELETE FROM security_policy_ip_ranges WHERE policy_version_id = #{policyId}")
    int deleteIpRanges(@Param("policyId") long policyId);

    @Insert("""
            INSERT INTO security_policy_ip_ranges (policy_version_id, cidr)
            VALUES (#{policyId}, #{cidr})
            """)
    int insertIpRange(@Param("policyId") long policyId, @Param("cidr") String cidr);

    @Update("""
            UPDATE security_policy_versions
            SET status = 'SUPERSEDED', version = version + 1
            WHERE policy_key = #{policyKey} AND status = 'PUBLISHED' AND id <> #{excludedId}
            """)
    int supersedePublished(
            @Param("policyKey") String policyKey,
            @Param("excludedId") long excludedId);

    @Update("""
            UPDATE security_policy_versions
            SET status = 'PUBLISHED', published_at = #{publishedAt}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("version") long version,
            @Param("publishedAt") OffsetDateTime publishedAt);
}
