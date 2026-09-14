package com.dongclaw.backend.module.payment.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.payment.mapper.provider.RechargePackageSqlProvider;
import com.dongclaw.backend.module.payment.model.recharge.RechargePackageCreation;
import com.dongclaw.backend.module.payment.model.recharge.RechargePackageRecord;
import com.dongclaw.backend.module.payment.model.recharge.RechargePackageUpdate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface RechargePackageMapper {

    @Select("SELECT COUNT(*) FROM recharge_packages WHERE status <> 'REMOVED'")
    long count();

    @SelectProvider(type = RechargePackageSqlProvider.class, method = "page")
    List<RechargePackageRecord> page(PageQuery query);

    @Select(RechargePackageSqlProvider.SELECT_FIELDS
            + " WHERE public_id = #{publicId} AND status <> 'REMOVED'")
    RechargePackageRecord findByPublicId(@Param("publicId") String publicId);

    @Select("""
            SELECT COALESCE(MAX(package_version), 0)
            FROM recharge_packages
            WHERE package_key = #{packageKey}
            FOR UPDATE
            """)
    long maxVersionForUpdate(@Param("packageKey") String packageKey);

    @Insert("""
            INSERT INTO recharge_packages (
                public_id, package_key, package_version, status, title, price_fen,
                base_points, bonus_points, recommended, purchase_limit_per_user,
                effective_at, expires_at, created_by
            ) VALUES (
                #{publicId}, #{packageKey}, #{packageVersion}, #{status}, #{title}, #{priceFen},
                #{basePoints}, #{bonusPoints}, #{recommended}, #{purchaseLimitPerUser},
                #{effectiveAt}, #{expiresAt}, #{createdBy}
            )
            """)
    int insert(RechargePackageCreation creation);

    @Update("""
            UPDATE recharge_packages
            SET title = #{title}, price_fen = #{priceFen}, base_points = #{basePoints},
                bonus_points = #{bonusPoints}, recommended = #{recommended},
                purchase_limit_per_user = #{purchaseLimitPerUser},
                effective_at = #{effectiveAt}, expires_at = #{expiresAt},
                version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int updateDraft(RechargePackageUpdate update);

    @Update("""
            UPDATE recharge_packages
            SET status = 'DISABLED', version = version + 1
            WHERE package_key = #{packageKey} AND status = 'ACTIVE' AND id <> #{exceptId}
            """)
    int disableOtherVersions(
            @Param("packageKey") String packageKey,
            @Param("exceptId") long exceptId);

    @Update("""
            UPDATE recharge_packages
            SET recommended = FALSE, version = version + 1
            WHERE status = 'ACTIVE' AND recommended = TRUE AND id <> #{exceptId}
            """)
    int clearOtherRecommendations(@Param("exceptId") long exceptId);

    @Update("""
            UPDATE recharge_packages
            SET status = 'ACTIVE', published_at = #{publishedAt}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("version") long version,
            @Param("publishedAt") OffsetDateTime publishedAt);

    @Delete("DELETE FROM recharge_packages WHERE id = #{id} AND status <> 'REMOVED' AND version = #{version}")
    int deleteUnreferenced(@Param("id") long id, @Param("version") long version);

    @Select("SELECT COUNT(*) FROM recharge_orders WHERE package_id = #{packageId}")
    long countOrders(@Param("packageId") long packageId);

    @Update("""
            UPDATE recharge_packages
            SET status = 'REMOVED', recommended = FALSE, version = version + 1
            WHERE id = #{id} AND status <> 'REMOVED' AND version = #{version}
            """)
    int markRemoved(@Param("id") long id, @Param("version") long version);

    @Update("""
            UPDATE recharge_packages
            SET status = 'DISABLED', recommended = FALSE, version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE' AND version = #{version}
            """)
    int disable(@Param("id") long id, @Param("version") long version);

    @Select("""
            SELECT id, public_id, package_key, package_version, status, title,
                   price_fen, base_points, bonus_points, recommended,
                   purchase_limit_per_user, effective_at, expires_at, published_at,
                   created_by, version, created_at, updated_at
            FROM recharge_packages
            WHERE status = 'ACTIVE'
              AND (effective_at IS NULL OR effective_at <= #{now})
              AND (expires_at IS NULL OR expires_at > #{now})
            ORDER BY recommended DESC, price_fen ASC, id ASC
            """)
    List<RechargePackageRecord> findCurrentlyActive(@Param("now") OffsetDateTime now);
}
