package com.dongclaw.backend.module.payment.model.response;

import java.util.List;

public record RechargeCatalogResponse(
        List<ClientRechargePackageResponse> packages,
        List<PaymentChannelOptionResponse> channels,
        String refundPolicyUrl) {

    public RechargeCatalogResponse {
        packages = List.copyOf(packages);
        channels = List.copyOf(channels);
    }
}
