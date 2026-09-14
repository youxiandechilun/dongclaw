package com.dongclaw.backend.module.security.model.request;

import com.dongclaw.backend.module.security.model.enums.SecurityPolicyType;
import com.dongclaw.backend.module.security.model.enums.SecurityRiskLevel;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SecurityPolicyCreateRequest(
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String policyKey,
        @NotNull SecurityPolicyType type,
        @NotNull SecurityRiskLevel riskLevel,
        @NotBlank @Size(max = 128) String subject,
        @Min(1) @Max(2_592_000) Integer windowSeconds,
        @Min(1) @Max(1_000_000) Integer maxAttempts,
        @Min(1) @Max(31_536_000) Integer lockSeconds,
        @Min(1) Long amountThresholdFen,
        Boolean requireMfa,
        @Min(1) @Max(3650) Integer retentionDays,
        @Size(max = 100) List<@NotBlank @Size(max = 64) String> ipCidrs) {

    public SecurityPolicyCreateRequest {
        ipCidrs = ipCidrs == null ? List.of() : List.copyOf(ipCidrs);
    }
}
