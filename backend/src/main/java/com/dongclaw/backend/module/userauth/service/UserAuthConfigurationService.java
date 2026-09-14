package com.dongclaw.backend.module.userauth.service;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.userauth.mapper.RequiredAgreementMapper;
import com.dongclaw.backend.module.userauth.mapper.UserAuthConfigurationMapper;
import com.dongclaw.backend.module.userauth.model.configuration.RequiredAgreementCreation;
import com.dongclaw.backend.module.userauth.model.configuration.RequiredAgreementRecord;
import com.dongclaw.backend.module.userauth.model.configuration.UserAuthConfigurationCreation;
import com.dongclaw.backend.module.userauth.model.configuration.UserAuthConfigurationRecord;
import com.dongclaw.backend.module.userauth.model.configuration.UserAuthConfigurationUpdate;
import com.dongclaw.backend.module.userauth.model.enums.UserAuthConfigurationStatus;
import com.dongclaw.backend.module.userauth.model.enums.UserLoginMethod;
import com.dongclaw.backend.module.userauth.model.request.RequiredAgreementRequest;
import com.dongclaw.backend.module.userauth.model.request.UserAuthConfigurationCreateRequest;
import com.dongclaw.backend.module.userauth.model.request.UserAuthConfigurationUpdateRequest;
import com.dongclaw.backend.module.userauth.model.response.LoginMethodCatalogResponse;
import com.dongclaw.backend.module.userauth.model.response.LoginMethodOptionResponse;
import com.dongclaw.backend.module.userauth.model.response.RequiredAgreementResponse;
import com.dongclaw.backend.module.userauth.model.response.UserAuthConfigurationResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
@Service
public class UserAuthConfigurationService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final UserAuthConfigurationMapper configurationMapper;
    private final RequiredAgreementMapper requiredAgreementMapper;
    private final UserAuthDependencyValidationService dependencyValidationService;
    private final AdminOperationLogService adminOperationLogService;
    private final PublicIdGenerator publicIdGenerator;
    private final boolean developmentLoginEnabled;

    public UserAuthConfigurationService(
            UserAuthConfigurationMapper configurationMapper,
            RequiredAgreementMapper requiredAgreementMapper,
            UserAuthDependencyValidationService dependencyValidationService,
            AdminOperationLogService adminOperationLogService,
            PublicIdGenerator publicIdGenerator,
            @Value("${dongclaw.development-login.enabled:false}") boolean developmentLoginEnabled) {
        this.configurationMapper = configurationMapper;
        this.requiredAgreementMapper = requiredAgreementMapper;
        this.dependencyValidationService = dependencyValidationService;
        this.adminOperationLogService = adminOperationLogService;
        this.publicIdGenerator = publicIdGenerator;
        this.developmentLoginEnabled = developmentLoginEnabled;
    }

    public PageResult<UserAuthConfigurationResponse> page(PageQuery query) {
        final long total = configurationMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                configurationMapper.page(query).stream().map(this::toResponse).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public UserAuthConfigurationResponse detail(String configurationId) {
        return toResponse(required(configurationId));
    }

    public LoginMethodCatalogResponse methods() {
        final UserAuthConfigurationRecord active = configurationMapper.findActive();
        final boolean loginEnabled = active != null && active.loginEnabled();
        final boolean smsEnabled = loginEnabled
                && active.smsEnabled()
                && dependencyValidationService.isSmsAvailable();
        final boolean wechatEnabled = loginEnabled
                && active.wechatEnabled()
                && dependencyValidationService.isWechatAvailable(active);
        return new LoginMethodCatalogResponse(List.of(
                new LoginMethodOptionResponse(
                        UserLoginMethod.PHONE_CODE,
                        "手机号验证码",
                        smsEnabled,
                        smsEnabled && active.defaultMethod() == UserLoginMethod.PHONE_CODE),
                new LoginMethodOptionResponse(
                        UserLoginMethod.WECHAT_QR,
                        "微信扫码",
                        wechatEnabled,
                        wechatEnabled && active.defaultMethod() == UserLoginMethod.WECHAT_QR)),
                developmentLoginEnabled);
    }

    @Transactional
    public UserAuthConfigurationResponse create(
            UserAuthConfigurationCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        validateSelection(request.loginEnabled(), request.smsEnabled(), request.wechatEnabled(),
                request.defaultMethod());
        validateAgreements(request.requiredAgreements());
        final String publicId = publicIdGenerator.generate();
        final UserAuthConfigurationCreation creation = creation(
                publicId,
                configurationMapper.maxConfigurationVersionForUpdate() + 1,
                request,
                principal.administratorId());
        if (configurationMapper.insert(creation) != 1) {
            throw new IllegalStateException("用户登录配置写入异常");
        }
        final UserAuthConfigurationRecord created = required(publicId);
        replaceAgreements(created.id(), request.requiredAgreements());
        record(principal, AdminOperationEventType.USER_AUTH_CONFIGURATION_CREATED, publicId, ipAddress);
        return toResponse(created);
    }

    @Transactional
    public UserAuthConfigurationResponse update(
            String configurationId,
            UserAuthConfigurationUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        validateSelection(request.loginEnabled(), request.smsEnabled(), request.wechatEnabled(),
                request.defaultMethod());
        validateAgreements(request.requiredAgreements());
        final UserAuthConfigurationRecord current = required(configurationId);
        if (current.status() != UserAuthConfigurationStatus.DRAFT) {
            throw configInvalid("只有草稿状态的用户登录配置可以修改");
        }
        final UserAuthConfigurationUpdate update = new UserAuthConfigurationUpdate(
                current.id(), request.registrationEnabled(), request.loginEnabled(),
                request.smsEnabled(), request.wechatEnabled(), request.defaultMethod(),
                request.allowMethodSwitch(), request.autoRegisterPhone(), request.autoRegisterWechat(),
                normalize(request.wechatAppId()), request.wechatCredentialId(),
                normalize(request.wechatCallbackUri()), request.accessTokenSeconds(),
                request.refreshTokenSeconds(), request.maxActiveSessions(),
                request.inactiveSessionSeconds(), parseVersion(request.version()));
        if (configurationMapper.updateDraft(update) != 1) {
            throw versionConflict();
        }
        replaceAgreements(current.id(), request.requiredAgreements());
        record(principal, AdminOperationEventType.USER_AUTH_CONFIGURATION_UPDATED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public UserAuthConfigurationResponse validate(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final UserAuthConfigurationRecord current = required(configurationId);
        if (current.status() != UserAuthConfigurationStatus.DRAFT
                && current.status() != UserAuthConfigurationStatus.ERROR) {
            throw configInvalid("只有草稿或校验失败的用户登录配置可以重新校验");
        }
        if (configurationMapper.updateStatus(
                current.id(), current.status(), UserAuthConfigurationStatus.VALIDATING,
                current.version()) != 1) {
            throw versionConflict();
        }
        try {
            validateDependencies(current);
        } catch (BusinessException exception) {
            completeValidation(current.id(), UserAuthConfigurationStatus.ERROR,
                    exception.code(), exception.getMessage());
            throw exception;
        }
        completeValidation(current.id(), UserAuthConfigurationStatus.READY_TO_PUBLISH,
                "OK", "已启用登录方式均通过真实依赖校验");
        record(principal, AdminOperationEventType.USER_AUTH_CONFIGURATION_VALIDATED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    @Transactional
    public UserAuthConfigurationResponse publish(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final UserAuthConfigurationRecord current = required(configurationId);
        if (current.status() != UserAuthConfigurationStatus.READY_TO_PUBLISH) {
            throw configInvalid("只有校验通过的用户登录配置可以发布");
        }
        validateDependencies(current);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        configurationMapper.disableOtherActive(current.id(), now);
        if (configurationMapper.publish(current.id(), current.version(), now) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.USER_AUTH_CONFIGURATION_PUBLISHED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    @Transactional
    public UserAuthConfigurationResponse restoreAsDraft(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final UserAuthConfigurationRecord source = required(configurationId);
        if (source.status() == UserAuthConfigurationStatus.DRAFT
                || source.status() == UserAuthConfigurationStatus.VALIDATING) {
            throw configInvalid("当前配置状态不能恢复为新的草稿");
        }
        final String publicId = publicIdGenerator.generate();
        final UserAuthConfigurationCreation creation = copyAsDraft(
                publicId,
                configurationMapper.maxConfigurationVersionForUpdate() + 1,
                source,
                principal.administratorId());
        if (configurationMapper.insert(creation) != 1) {
            throw new IllegalStateException("恢复的用户登录草稿写入异常");
        }
        final UserAuthConfigurationRecord restored = required(publicId);
        copyAgreements(source.id(), restored.id());
        record(principal, AdminOperationEventType.USER_AUTH_CONFIGURATION_RESTORED,
                publicId, ipAddress);
        return toResponse(restored);
    }

    UserAuthConfigurationRecord activeRequired() {
        final UserAuthConfigurationRecord active = configurationMapper.findActive();
        if (active == null || !active.loginEnabled()) {
            throw new BusinessException(
                    BusinessCode.USER_AUTH_METHOD_UNAVAILABLE,
                    "用户登录当前不可用");
        }
        return active;
    }

    List<RequiredAgreementRecord> requiredAgreements(long configurationId) {
        return requiredAgreementMapper.findByConfigurationId(configurationId);
    }

    UserAuthConfigurationRecord requiredById(long configurationId) {
        final UserAuthConfigurationRecord configuration = configurationMapper.findById(configurationId);
        if (configuration == null) {
            throw new BusinessException(
                    BusinessCode.USER_AUTH_CONFIG_NOT_FOUND,
                    "扫码登录对应的用户登录配置不存在");
        }
        return configuration;
    }

    private void validateDependencies(UserAuthConfigurationRecord configuration) {
        dependencyValidationService.validate(configuration);
    }

    private void validateSelection(
            boolean loginEnabled,
            boolean smsEnabled,
            boolean wechatEnabled,
            UserLoginMethod defaultMethod) {
        if (loginEnabled && !smsEnabled && !wechatEnabled) {
            throw configInvalid("启用用户登录时至少需要一种登录方式");
        }
        if (defaultMethod == UserLoginMethod.PHONE_CODE && !smsEnabled
                || defaultMethod == UserLoginMethod.WECHAT_QR && !wechatEnabled) {
            throw new BusinessException(
                    BusinessCode.USER_AUTH_DEFAULT_METHOD_INVALID,
                    "默认登录方式必须属于已启用方式");
        }
    }

    private void validateAgreements(List<RequiredAgreementRequest> agreements) {
        final Set<String> documentKeys = new HashSet<>();
        for (RequiredAgreementRequest agreement : agreements) {
            if (!documentKeys.add(agreement.documentKey())) {
                throw configInvalid("同一协议文档不能配置多个必选版本");
            }
        }
    }

    private UserAuthConfigurationCreation creation(
            String publicId,
            long configurationVersion,
            UserAuthConfigurationCreateRequest request,
            long administratorId) {
        return new UserAuthConfigurationCreation(
                publicId, configurationVersion, UserAuthConfigurationStatus.DRAFT,
                request.registrationEnabled(), request.loginEnabled(), request.smsEnabled(),
                request.wechatEnabled(), request.defaultMethod(), request.allowMethodSwitch(),
                request.autoRegisterPhone(), request.autoRegisterWechat(), normalize(request.wechatAppId()),
                request.wechatCredentialId(), normalize(request.wechatCallbackUri()),
                request.accessTokenSeconds(), request.refreshTokenSeconds(),
                request.maxActiveSessions(), request.inactiveSessionSeconds(), administratorId);
    }

    private UserAuthConfigurationCreation copyAsDraft(
            String publicId,
            long configurationVersion,
            UserAuthConfigurationRecord source,
            long administratorId) {
        return new UserAuthConfigurationCreation(
                publicId, configurationVersion, UserAuthConfigurationStatus.DRAFT,
                source.registrationEnabled(), source.loginEnabled(), source.smsEnabled(),
                source.wechatEnabled(), source.defaultMethod(), source.allowMethodSwitch(),
                source.autoRegisterPhone(), source.autoRegisterWechat(), source.wechatAppId(),
                source.wechatCredentialPublicId(), source.wechatCallbackUri(),
                source.accessTokenSeconds(), source.refreshTokenSeconds(), source.maxActiveSessions(),
                source.inactiveSessionSeconds(), administratorId);
    }

    private void replaceAgreements(long configurationId, List<RequiredAgreementRequest> agreements) {
        requiredAgreementMapper.deleteByConfigurationId(configurationId);
        for (RequiredAgreementRequest agreement : agreements) {
            insertAgreement(configurationId, agreement.documentKey(), agreement.documentVersion());
        }
    }

    private void copyAgreements(long sourceId, long targetId) {
        for (RequiredAgreementRecord agreement : requiredAgreementMapper.findByConfigurationId(sourceId)) {
            insertAgreement(targetId, agreement.documentKey(), agreement.documentVersion());
        }
    }

    private void insertAgreement(long configurationId, String documentKey, String documentVersion) {
        if (requiredAgreementMapper.insert(new RequiredAgreementCreation(
                publicIdGenerator.generate(), configurationId, documentKey, documentVersion)) != 1) {
            throw new IllegalStateException("用户登录必选协议写入异常");
        }
    }

    private UserAuthConfigurationRecord required(String configurationId) {
        final UserAuthConfigurationRecord configuration = configurationMapper.findByPublicId(configurationId);
        if (configuration == null) {
            throw new BusinessException(BusinessCode.USER_AUTH_CONFIG_NOT_FOUND, "用户登录配置不存在");
        }
        return configuration;
    }

    private UserAuthConfigurationResponse toResponse(UserAuthConfigurationRecord configuration) {
        final List<RequiredAgreementResponse> agreements = requiredAgreementMapper
                .findByConfigurationId(configuration.id()).stream()
                .map(item -> new RequiredAgreementResponse(item.documentKey(), item.documentVersion()))
                .toList();
        return new UserAuthConfigurationResponse(
                configuration.publicId(), Long.toString(configuration.configurationVersion()),
                configuration.status(), configuration.registrationEnabled(), configuration.loginEnabled(),
                configuration.smsEnabled(), configuration.wechatEnabled(), configuration.defaultMethod(),
                configuration.allowMethodSwitch(), configuration.autoRegisterPhone(),
                configuration.autoRegisterWechat(), configuration.wechatAppId(),
                configuration.wechatCredentialPublicId(), configuration.wechatCallbackUri(),
                configuration.accessTokenSeconds(), configuration.refreshTokenSeconds(),
                configuration.maxActiveSessions(), configuration.inactiveSessionSeconds(), agreements,
                configuration.lastValidationCode(), configuration.lastValidationMessage(),
                configuration.lastValidatedAt(), configuration.publishedAt(), configuration.disabledAt(),
                Long.toString(configuration.version()), configuration.createdAt(), configuration.updatedAt());
    }

    private void completeValidation(
            long id,
            UserAuthConfigurationStatus status,
            String code,
            String message) {
        if (configurationMapper.completeValidation(
                id, status, code, message, OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("用户登录配置校验状态写入异常");
        }
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String publicId,
            String ipAddress) {
        adminOperationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.USER_AUTH_CONFIGURATION,
                publicId, ipAddress);
    }

    private long parseVersion(String version) {
        try {
            return Long.parseLong(version);
        } catch (NumberFormatException exception) {
            throw configInvalid("版本号超出允许范围");
        }
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private BusinessException configInvalid(String message) {
        return new BusinessException(BusinessCode.USER_AUTH_CONFIG_INVALID, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(
                BusinessCode.COMMON_VERSION_CONFLICT,
                "用户登录配置已被其他操作修改，请刷新后重试");
    }
}
