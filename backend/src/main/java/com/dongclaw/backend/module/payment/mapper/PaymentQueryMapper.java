package com.dongclaw.backend.module.payment.mapper;

import com.dongclaw.backend.module.payment.mapper.provider.PaymentQuerySqlProvider;
import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.request.PaymentAdminPageQuery;
import com.dongclaw.backend.module.payment.model.response.admin.AdminPaymentCallbackResponse;
import com.dongclaw.backend.module.payment.model.response.admin.AdminPaymentChannelResponse;
import com.dongclaw.backend.module.payment.model.response.admin.AdminRechargeOrderResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;

import java.util.List;

@Mapper
public interface PaymentQueryMapper {

    String CHANNEL_SELECT = """
            SELECT pc.channel_code, c.environment, c.status AS configuration_status,
                   COALESCE(c.create_order_enabled, FALSE) AS create_order_enabled,
                   COALESCE(c.refund_enabled, FALSE) AS refund_enabled,
                   c.last_validated_at, c.last_payment_at, c.last_callback_at,
                   CAST((SELECT COUNT(*) FROM recharge_orders ro
                         INNER JOIN payment_channel_configurations oc
                           ON oc.id = ro.payment_configuration_id
                         WHERE oc.channel_id = pc.id AND ro.created_at >= CURRENT_DATE) AS CHAR)
                       AS today_orders,
                   CAST(COALESCE((SELECT ROUND(100 * SUM(ro.status IN ('PAID','CREDITED','REFUNDING','REFUNDED'))
                                      / NULLIF(COUNT(*), 0), 2)
                                  FROM recharge_orders ro
                                  INNER JOIN payment_channel_configurations oc
                                    ON oc.id = ro.payment_configuration_id
                                  WHERE oc.channel_id = pc.id
                                    AND ro.created_at >= CURRENT_DATE), 0) AS CHAR) AS success_rate,
                   c.certificate_expires_at,
                   CAST(c.configuration_version AS CHAR) AS active_version
            FROM payment_channels pc
            LEFT JOIN payment_channel_configurations c
              ON c.channel_id = pc.id AND c.status = 'ACTIVE'
            """;

    @Select(CHANNEL_SELECT + " ORDER BY pc.channel_code ASC LIMIT #{pageSize} OFFSET #{offset}")
    List<AdminPaymentChannelResponse> pageChannels(
            @Param("pageSize") int pageSize,
            @Param("offset") int offset);

    @Select("SELECT COUNT(*) FROM payment_channels")
    long countChannels();

    @Select(CHANNEL_SELECT + " WHERE pc.channel_code = #{channelCode}")
    AdminPaymentChannelResponse findChannel(@Param("channelCode") PaymentChannelCode channelCode);

    @SelectProvider(type = PaymentQuerySqlProvider.class, method = "pageOrders")
    List<AdminRechargeOrderResponse> pageOrders(PaymentAdminPageQuery query);

    @SelectProvider(type = PaymentQuerySqlProvider.class, method = "countOrders")
    long countOrders(PaymentAdminPageQuery query);

    @Select(PaymentQuerySqlProvider.ORDER_SELECT + " WHERE ro.public_id = #{orderId}")
    AdminRechargeOrderResponse findOrder(@Param("orderId") String orderId);

    @Select(PaymentQuerySqlProvider.ORDER_SELECT
            + " WHERE u.public_id = #{userId} ORDER BY ro.created_at DESC, ro.id DESC"
            + " LIMIT #{pageSize} OFFSET #{offset}")
    List<AdminRechargeOrderResponse> pageOrdersByUser(
            @Param("userId") String userId,
            @Param("pageSize") int pageSize,
            @Param("offset") int offset);

    @Select("""
            SELECT COUNT(*) FROM recharge_orders ro
            INNER JOIN users u ON u.id = ro.user_id WHERE u.public_id = #{userId}
            """)
    long countOrdersByUser(@Param("userId") String userId);

    @SelectProvider(type = PaymentQuerySqlProvider.class, method = "pageCallbacks")
    List<AdminPaymentCallbackResponse> pageCallbacks(PaymentAdminPageQuery query);

    @SelectProvider(type = PaymentQuerySqlProvider.class, method = "countCallbacks")
    long countCallbacks(PaymentAdminPageQuery query);

    @Select(PaymentQuerySqlProvider.CALLBACK_SELECT + " WHERE cb.public_id = #{callbackId}")
    AdminPaymentCallbackResponse findCallback(@Param("callbackId") String callbackId);
}
