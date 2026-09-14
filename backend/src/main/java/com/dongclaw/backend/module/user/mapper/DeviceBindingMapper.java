package com.dongclaw.backend.module.user.mapper;

import com.dongclaw.backend.module.user.model.enums.DeviceBindingStatus;
import com.dongclaw.backend.module.user.model.record.DeviceBindingRecord;
import com.dongclaw.backend.module.user.model.record.DeviceBindingCreation;
import com.dongclaw.backend.module.user.model.record.DeviceRebindingApprovalCreation;
import com.dongclaw.backend.module.user.model.record.UsbDeviceCreation;
import com.dongclaw.backend.module.user.model.record.ClientDeviceRecords;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface DeviceBindingMapper {

    String CLIENT_BINDING_FIELDS = """
            SELECT binding.id, binding.public_id, binding.user_id,
                   user.public_id AS user_public_id,
                   binding.device_id, device.public_id AS device_public_id,
                   device.factory_code, binding.status,
                   device.status AS device_status, binding.bound_at,
                   binding.unbound_at, binding.frozen_at,
                   binding.last_verified_at,
                   binding.bind_idempotency_key_hash,
                   binding.bind_request_fingerprint,
                   binding.unbind_idempotency_key_hash,
                   binding.unbind_request_fingerprint,
                   binding.version
            FROM device_bindings binding
            INNER JOIN users user ON user.id = binding.user_id
            INNER JOIN usb_devices device ON device.id = binding.device_id
            """;

    @Insert("""
            INSERT INTO usb_devices (
                public_id, factory_code, hardware_serial_hash, product_batch, status
            )
            VALUES (
                #{publicId}, #{factoryCode}, #{hardwareSerialHash}, #{productBatch}, #{status}
            )
            """)
    int insertDevice(UsbDeviceCreation creation);

    @Select("""
            SELECT id, public_id, factory_code, status
            FROM usb_devices
            WHERE hardware_serial_hash = #{hardwareSerialHash}
            """)
    ClientDeviceRecords.Device findDeviceBySerialHash(
            @Param("hardwareSerialHash") String hardwareSerialHash);

    @Update("""
            UPDATE usb_devices
            SET status = 'ACTIVE'
            WHERE id = #{id} AND status = 'PENDING_ACTIVATION'
            """)
    int activatePendingDevice(@Param("id") long id);

    @Select("""
            SELECT id
            FROM usb_devices
            WHERE public_id = #{publicId}
            """)
    Long findDeviceIdByPublicId(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO device_bindings (public_id, user_id, device_id, status)
            VALUES (#{publicId}, #{userId}, #{deviceId}, #{status})
            """)
    int insertBinding(DeviceBindingCreation creation);

    @Insert("""
            INSERT IGNORE INTO device_bindings (
                public_id, user_id, device_id, status, last_verified_at,
                bind_idempotency_key_hash, bind_request_fingerprint
            ) VALUES (
                #{publicId}, #{userId}, #{deviceId}, 'ACTIVE', #{lastVerifiedAt},
                #{bindIdempotencyKeyHash}, #{bindRequestFingerprint}
            )
            """)
    int insertClientBinding(ClientDeviceRecords.BindingCreation creation);

    @Select(CLIENT_BINDING_FIELDS + """
            WHERE binding.user_id = #{userId}
              AND binding.bind_idempotency_key_hash = #{keyHash}
            """)
    ClientDeviceRecords.Binding findByBindIdempotencyHash(
            @Param("userId") long userId,
            @Param("keyHash") String keyHash);

    @Select(CLIENT_BINDING_FIELDS + """
            WHERE binding.user_id = #{userId}
              AND binding.unbind_idempotency_key_hash = #{keyHash}
            """)
    ClientDeviceRecords.Binding findByUnbindIdempotencyHash(
            @Param("userId") long userId,
            @Param("keyHash") String keyHash);

    @Select(CLIENT_BINDING_FIELDS + """
            WHERE binding.user_id = #{userId}
              AND binding.status = 'ACTIVE'
            ORDER BY binding.id DESC
            LIMIT 1
            FOR UPDATE
            """)
    ClientDeviceRecords.Binding findActiveByUserForUpdate(@Param("userId") long userId);

    @Select(CLIENT_BINDING_FIELDS + """
            WHERE binding.device_id = #{deviceId}
              AND binding.status = 'ACTIVE'
            ORDER BY binding.id DESC
            LIMIT 1
            FOR UPDATE
            """)
    ClientDeviceRecords.Binding findActiveByDeviceForUpdate(@Param("deviceId") long deviceId);

    @Select(CLIENT_BINDING_FIELDS + """
            WHERE binding.user_id = #{userId}
            ORDER BY binding.id DESC
            LIMIT 1
            """)
    ClientDeviceRecords.Binding findLatestByUser(@Param("userId") long userId);

    @Select(CLIENT_BINDING_FIELDS + """
            WHERE binding.user_id = #{userId}
              AND binding.public_id = #{bindingPublicId}
            FOR UPDATE
            """)
    ClientDeviceRecords.Binding findClientBindingForUpdate(
            @Param("userId") long userId,
            @Param("bindingPublicId") String bindingPublicId);

    @Select(CLIENT_BINDING_FIELDS + """
            WHERE binding.user_id = #{userId}
            ORDER BY binding.bound_at DESC, binding.id DESC
            """)
    List<ClientDeviceRecords.Binding> findClientBindingsByUser(@Param("userId") long userId);

    @Update("""
            UPDATE device_bindings
            SET last_verified_at = #{verifiedAt}, version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE'
            """)
    int markVerified(
            @Param("id") long id,
            @Param("verifiedAt") OffsetDateTime verifiedAt);

    @Update("""
            UPDATE device_bindings
            SET status = 'UNBOUND', unbound_at = #{unboundAt},
                unbind_idempotency_key_hash = #{idempotencyKeyHash},
                unbind_request_fingerprint = #{requestFingerprint},
                version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE' AND version = #{version}
            """)
    int unbind(ClientDeviceRecords.UnbindCommand command);

    @Update("""
            UPDATE device_binding_conflicts
            SET status = 'RESOLVED', resolved_at = #{resolvedAt}
            WHERE user_id = #{userId} AND status = 'OPEN'
            """)
    int resolveOpenConflicts(
            @Param("userId") long userId,
            @Param("resolvedAt") OffsetDateTime resolvedAt);

    @Insert("""
            INSERT INTO device_binding_conflicts (
                public_id, user_id, candidate_device_id, source_binding_id, status
            ) VALUES (
                #{publicId}, #{userId}, #{candidateDeviceId}, #{sourceBindingId}, 'OPEN'
            )
            """)
    int insertConflict(ClientDeviceRecords.ConflictCreation creation);

    @Select("""
            SELECT conflict.public_id AS conflict_id, conflict.user_id,
                   conflict.candidate_device_id,
                   candidate.public_id AS candidate_device_public_id,
                   candidate.factory_code AS candidate_factory_code,
                   candidate.status AS candidate_device_status,
                   conflict.source_binding_id,
                   source.public_id AS source_binding_public_id,
                   source_device.public_id AS source_device_public_id,
                   source_device.factory_code AS source_factory_code,
                   source_device.status AS source_device_status,
                   source.last_verified_at AS source_last_verified_at
            FROM device_binding_conflicts conflict
            INNER JOIN usb_devices candidate
                ON candidate.id = conflict.candidate_device_id
            INNER JOIN device_bindings source
                ON source.id = conflict.source_binding_id
            INNER JOIN usb_devices source_device
                ON source_device.id = source.device_id
            WHERE conflict.user_id = #{userId} AND conflict.status = 'OPEN'
            ORDER BY conflict.id DESC
            LIMIT 1
            """)
    ClientDeviceRecords.Conflict findOpenConflict(@Param("userId") long userId);

    @Select("""
            SELECT approval.id, approval.source_binding_id, approval.version
            FROM device_rebinding_approvals approval
            WHERE approval.user_id = #{userId}
              AND approval.source_binding_id = #{sourceBindingId}
              AND approval.status = 'APPROVED'
              AND approval.consumed_at IS NULL
              AND approval.expires_at > #{now}
            ORDER BY approval.id DESC
            LIMIT 1
            FOR UPDATE
            """)
    ClientDeviceRecords.RebindingApproval findUsableApprovalForUpdate(
            @Param("userId") long userId,
            @Param("sourceBindingId") long sourceBindingId,
            @Param("now") OffsetDateTime now);

    @Update("""
            UPDATE device_rebinding_approvals
            SET consumed_at = #{consumedAt}, version = version + 1
            WHERE id = #{id} AND status = 'APPROVED'
              AND consumed_at IS NULL AND version = #{version}
            """)
    int consumeApproval(
            @Param("id") long id,
            @Param("version") long version,
            @Param("consumedAt") OffsetDateTime consumedAt);

    @Select("""
            SELECT db.id, db.public_id, db.user_id, u.public_id AS user_public_id,
                   d.public_id AS device_public_id, d.factory_code, d.product_batch,
                   db.status, d.status AS device_status, db.bound_at, db.unbound_at,
                   db.frozen_at, db.frozen_reason, db.version
            FROM device_bindings db
            INNER JOIN users u ON u.id = db.user_id
            INNER JOIN usb_devices d ON d.id = db.device_id
            WHERE u.public_id = #{userPublicId}
            ORDER BY db.bound_at DESC, db.id DESC
            """)
    List<DeviceBindingRecord> findByUserPublicId(@Param("userPublicId") String userPublicId);

    @Select("""
            SELECT COUNT(*)
            FROM device_bindings db
            INNER JOIN users u ON u.id = db.user_id
            WHERE u.public_id = #{userPublicId}
              AND db.status = 'ACTIVE'
            """)
    long countActiveByUserPublicId(@Param("userPublicId") String userPublicId);

    @Select("""
            SELECT COUNT(*)
            FROM device_bindings binding
            INNER JOIN users user ON user.id = binding.user_id
            INNER JOIN usb_devices device ON device.id = binding.device_id
            WHERE user.public_id = #{userPublicId}
              AND device.hardware_serial_hash = #{serialHash}
              AND binding.status = 'ACTIVE'
              AND device.status = 'ACTIVE'
            """)
    long countAuthorizedDevice(
            @Param("userPublicId") String userPublicId,
            @Param("serialHash") String serialHash);

    @Select("""
            SELECT db.id, db.public_id, db.user_id, u.public_id AS user_public_id,
                   d.public_id AS device_public_id, d.factory_code, d.product_batch,
                   db.status, d.status AS device_status, db.bound_at, db.unbound_at,
                   db.frozen_at, db.frozen_reason, db.version
            FROM device_bindings db
            INNER JOIN users u ON u.id = db.user_id
            INNER JOIN usb_devices d ON d.id = db.device_id
            WHERE u.public_id = #{userPublicId}
              AND db.public_id = #{bindingPublicId}
            """)
    DeviceBindingRecord findByUserAndPublicId(
            @Param("userPublicId") String userPublicId,
            @Param("bindingPublicId") String bindingPublicId);

    @Update("""
            UPDATE device_bindings
            SET status = 'FROZEN',
                frozen_at = #{frozenAt},
                frozen_reason = #{reason},
                frozen_by = #{administratorId},
                version = version + 1
            WHERE id = #{id}
              AND status = #{expectedStatus}
              AND version = #{version}
            """)
    int freeze(
            @Param("id") long id,
            @Param("expectedStatus") DeviceBindingStatus expectedStatus,
            @Param("version") long version,
            @Param("reason") String reason,
            @Param("administratorId") long administratorId,
            @Param("frozenAt") OffsetDateTime frozenAt);

    @Select("""
            SELECT COUNT(*)
            FROM device_rebinding_approvals
            WHERE user_id = #{userId}
              AND status = 'APPROVED'
              AND expires_at > #{now}
            """)
    long countUsableApprovals(@Param("userId") long userId, @Param("now") OffsetDateTime now);

    @Insert("""
            INSERT INTO device_rebinding_approvals (
                public_id, user_id, source_binding_id, administrator_id,
                status, reason, expires_at
            )
            VALUES (
                #{publicId}, #{userId}, #{sourceBindingId}, #{administratorId},
                #{status}, #{reason}, #{expiresAt}
            )
            """)
    int insertRebindingApproval(DeviceRebindingApprovalCreation creation);
}
