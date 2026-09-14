package com.dongclaw.backend.module.payment.model.invoice;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public final class InvoiceConfigurationModels {
    private InvoiceConfigurationModels() {}
    public enum Mode { MANUAL, ELECTRONIC }
    public enum Status { DRAFT, READY, ERROR, PUBLISHED, SUPERSEDED }

    public record Create(@NotNull Mode mode, @NotBlank @Size(max=128) String enterpriseName,
            @NotBlank @Size(max=64) String taxpayerNumber,
            @NotBlank @Email @Size(max=254) String contactEmail,
            @Size(max=128) String providerName, @Size(max=1024) String providerApiUri,
            @Pattern(regexp="[0-9A-HJKMNP-TV-Z]{26}") String credentialId) {}

    public record Update(@NotNull Mode mode, @NotBlank @Size(max=128) String enterpriseName,
            @NotBlank @Size(max=64) String taxpayerNumber,
            @NotBlank @Email @Size(max=254) String contactEmail,
            @Size(max=128) String providerName, @Size(max=1024) String providerApiUri,
            @Pattern(regexp="[0-9A-HJKMNP-TV-Z]{26}") String credentialId,
            @NotBlank @Pattern(regexp="[0-9]+") String version) {}

    public record Record(long id, String publicId, long configurationVersion,
            Mode mode, Status status, String enterpriseName, String taxpayerNumber,
            String contactEmail, String providerName, String providerApiUri,
            String credentialPublicId, String lastValidationCode,
            String lastValidationMessage, OffsetDateTime lastValidatedAt,
            OffsetDateTime publishedAt, long createdBy, long version,
            OffsetDateTime createdAt, OffsetDateTime updatedAt) {}

    public record Response(String configId, String configurationVersion, Mode mode,
            Status status, String enterpriseName, String taxpayerNumberMasked,
            String contactEmailMasked, String providerName, String providerApiUri,
            String credentialId, String lastValidationCode, String lastValidationMessage,
            OffsetDateTime lastValidatedAt, OffsetDateTime publishedAt,
            String version, OffsetDateTime createdAt, OffsetDateTime updatedAt) {}
}
