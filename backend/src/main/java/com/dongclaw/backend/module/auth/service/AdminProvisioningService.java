package com.dongclaw.backend.module.auth.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.mapper.AdminOperationLogMapper;
import com.dongclaw.backend.module.auth.mapper.AdminRoleMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.model.enums.AdminRoleCode;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.auth.model.record.AdminOperationLogCreation;
import com.dongclaw.backend.module.auth.model.record.AdminRoleCreation;
import com.dongclaw.backend.module.auth.model.request.AdminProvisioningRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminProvisioningService {

    private static final String SUPER_ADMIN_ROLE_NAME = "超级管理员";
    private static final String LOCAL_IP_ADDRESS = "127.0.0.1";

    private final AdminAccountMapper adminAccountMapper;
    private final AdminRoleMapper adminRoleMapper;
    private final AdminOperationLogMapper adminOperationLogMapper;
    private final PasswordEncoder passwordEncoder;
    private final PublicIdGenerator publicIdGenerator;

    public AdminProvisioningService(
            AdminAccountMapper adminAccountMapper,
            AdminRoleMapper adminRoleMapper,
            AdminOperationLogMapper adminOperationLogMapper,
            PasswordEncoder passwordEncoder,
            PublicIdGenerator publicIdGenerator) {
        this.adminAccountMapper = adminAccountMapper;
        this.adminRoleMapper = adminRoleMapper;
        this.adminOperationLogMapper = adminOperationLogMapper;
        this.passwordEncoder = passwordEncoder;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public String provision(AdminProvisioningRequest request) {
        if (adminAccountMapper.countAll() != 0) {
            throw new IllegalStateException("管理员账号已经完成初始化");
        }
        final long roleId = ensureSuperAdminRole();
        final String administratorPublicId = publicIdGenerator.generate();
        final AdminAccountCreation creation = new AdminAccountCreation(
                administratorPublicId,
                request.username(),
                passwordEncoder.encode(request.password()),
                request.displayName(),
                AdminStatus.ACTIVE);
        if (adminAccountMapper.insert(creation) != 1) {
            throw new IllegalStateException("初始管理员账号写入异常");
        }
        final AdminAccountRecord account = adminAccountMapper.findByUsername(request.username());
        if (account == null) {
            throw new IllegalStateException("初始管理员账号回查异常");
        }
        if (adminRoleMapper.insertAssignment(publicIdGenerator.generate(), account.id(), roleId) != 1) {
            throw new IllegalStateException("初始管理员角色分配异常");
        }
        insertOperationLog(account, AdminOperationEventType.ADMIN_PROVISIONED);
        return administratorPublicId;
    }

    @Transactional
    public void resetPassword(AdminProvisioningRequest request) {
        final AdminAccountRecord account = adminAccountMapper.findByUsername(request.username());
        if (account == null) {
            throw new IllegalStateException("管理员账号不存在");
        }
        if (adminAccountMapper.resetPassword(
                request.username(), passwordEncoder.encode(request.password())) != 1) {
            throw new IllegalStateException("管理员口令更新异常");
        }
        insertOperationLog(account, AdminOperationEventType.ADMIN_PASSWORD_RESET);
    }

    private long ensureSuperAdminRole() {
        final Long existingRoleId = adminRoleMapper.findIdByCode(AdminRoleCode.SUPER_ADMIN);
        if (existingRoleId != null) {
            return existingRoleId;
        }
        final AdminRoleCreation role = new AdminRoleCreation(
                publicIdGenerator.generate(),
                AdminRoleCode.SUPER_ADMIN,
                SUPER_ADMIN_ROLE_NAME,
                AdminStatus.ACTIVE);
        if (adminRoleMapper.insert(role) != 1) {
            throw new IllegalStateException("超级管理员角色写入异常");
        }
        final Long createdRoleId = adminRoleMapper.findIdByCode(AdminRoleCode.SUPER_ADMIN);
        if (createdRoleId == null) {
            throw new IllegalStateException("超级管理员角色回查异常");
        }
        return createdRoleId;
    }

    private void insertOperationLog(
            AdminAccountRecord account,
            AdminOperationEventType eventType) {
        final AdminOperationLogCreation log = new AdminOperationLogCreation(
                publicIdGenerator.generate(),
                account.id(),
                eventType,
                AdminResourceType.ADMINISTRATOR,
                account.publicId(),
                BusinessCode.COMMON_SUCCESS,
                RequestContext.requestId(),
                LOCAL_IP_ADDRESS);
        if (adminOperationLogMapper.insert(log) != 1) {
            throw new IllegalStateException("管理员维护操作日志写入异常");
        }
    }
}
