package com.dongclaw.backend.module.auth.support;

import com.dongclaw.backend.module.auth.model.request.AdminProvisioningRequest;
import com.dongclaw.backend.module.auth.service.AdminProvisioningService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.stream.Collectors;

@Component
public class AdminProvisioningRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminProvisioningRunner.class);
    private static final String COMMAND_OPTION = "dongclaw.command";
    private static final String CREATE_ADMIN_COMMAND = "create-admin";
    private static final String RESET_ADMIN_PASSWORD_COMMAND = "reset-admin-password";

    private final AdminProvisioningService adminProvisioningService;
    private final Validator validator;

    public AdminProvisioningRunner(AdminProvisioningService adminProvisioningService, Validator validator) {
        this.adminProvisioningService = adminProvisioningService;
        this.validator = validator;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        final boolean createAdmin = isCommand(arguments, CREATE_ADMIN_COMMAND);
        final boolean resetPassword = isCommand(arguments, RESET_ADMIN_PASSWORD_COMMAND);
        if (!createAdmin && !resetPassword) {
            return;
        }
        final AdminProvisioningRequest request = new AdminProvisioningRequest(
                requiredEnvironment("DONGCLAW_ADMIN_USERNAME"),
                requiredEnvironment("DONGCLAW_ADMIN_PASSWORD"),
                createAdmin ? requiredEnvironment("DONGCLAW_ADMIN_DISPLAY_NAME") : "口令重置");
        validate(request);
        if (createAdmin) {
            final String administratorPublicId = adminProvisioningService.provision(request);
            log.info("初始管理员创建成功 administratorId={}", administratorPublicId);
        } else {
            adminProvisioningService.resetPassword(request);
            log.info("管理员口令重置成功 username={}", request.username());
        }
    }

    private boolean isCommand(ApplicationArguments arguments, String command) {
        final java.util.List<String> values = arguments.getOptionValues(COMMAND_OPTION);
        return values != null && values.contains(command);
    }

    private String requiredEnvironment(String name) {
        final String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("缺少管理员初始化输入：" + name);
        }
        return value;
    }

    private void validate(AdminProvisioningRequest request) {
        final Set<ConstraintViolation<AdminProvisioningRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            final String messages = violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .sorted()
                    .collect(Collectors.joining("；"));
            throw new IllegalArgumentException(messages);
        }
    }
}
