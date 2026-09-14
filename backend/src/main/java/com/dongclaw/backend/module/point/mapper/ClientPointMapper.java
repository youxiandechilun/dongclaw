package com.dongclaw.backend.module.point.mapper;

import com.dongclaw.backend.module.point.model.record.ClientPointFlowRecord;
import com.dongclaw.backend.module.point.model.record.ClientPointSummaryRecord;
import com.dongclaw.backend.module.point.model.request.ClientPointFlowQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;

import java.util.List;

@Mapper
public interface ClientPointMapper {

    @Select("""
            SELECT pa.available_points,
                   COALESCE(SUM(CASE WHEN pt.transaction_type = 'RECHARGE'
                       AND pt.points_delta > 0 THEN pt.points_delta ELSE 0 END), 0) AS recharged_points,
                   COALESCE(SUM(CASE WHEN pt.transaction_type IN ('GIFT', 'ADMIN_ADJUSTMENT')
                       AND pt.points_delta > 0 THEN pt.points_delta ELSE 0 END), 0) AS granted_points,
                   COALESCE(SUM(CASE WHEN pt.transaction_type IN ('TASK_SETTLEMENT', 'ADMIN_ADJUSTMENT')
                       AND pt.points_delta < 0
                       THEN -pt.points_delta ELSE 0 END), 0) AS consumed_points,
                   COALESCE(SUM(CASE WHEN pt.transaction_type IN ('TASK_SETTLEMENT', 'ADMIN_ADJUSTMENT')
                       AND pt.points_delta < 0
                       AND pt.created_at >= DATE_FORMAT(CURRENT_DATE, '%Y-%m-01')
                       THEN -pt.points_delta ELSE 0 END), 0) AS monthly_consumed_points,
                   (SELECT COUNT(*) FROM ai_tasks task
                    WHERE task.user_id = #{userId}
                      AND task.created_at >= DATE_FORMAT(CURRENT_DATE, '%Y-%m-01')) AS monthly_task_count
            FROM point_accounts pa
            LEFT JOIN point_transactions pt ON pt.account_id = pa.id
            WHERE pa.user_id = #{userId}
            GROUP BY pa.id, pa.available_points
            """)
    ClientPointSummaryRecord summary(@Param("userId") long userId);

    @SelectProvider(type = ClientPointFlowSqlProvider.class, method = "page")
    List<ClientPointFlowRecord> pageFlows(ClientPointFlowQuery query);

    @SelectProvider(type = ClientPointFlowSqlProvider.class, method = "count")
    long countFlows(ClientPointFlowQuery query);
}
