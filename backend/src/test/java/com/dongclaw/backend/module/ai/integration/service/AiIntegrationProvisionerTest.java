package com.dongclaw.backend.module.ai.integration.service;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.integration.support.AiIntegrationModelSpec;
import com.dongclaw.backend.module.ai.integration.support.AiPointPricingPolicy;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.response.billing.PointBillingRuleResponse;
import com.dongclaw.backend.module.ai.model.response.model.AiModelResponse;
import com.dongclaw.backend.module.ai.model.response.price.AiModelPriceResponse;
import com.dongclaw.backend.module.ai.service.billing.PointBillingRuleService;
import com.dongclaw.backend.module.ai.service.model.AiModelService;
import com.dongclaw.backend.module.ai.service.model.AiModelValidationStateService;
import com.dongclaw.backend.module.ai.service.price.AiModelPriceService;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiIntegrationProvisionerTest {

    @Test
    void shouldReconcilePricesAndBillingRulesForExistingActiveModels() {
        final AiModelService modelService = mock(AiModelService.class);
        final AiModelPriceService priceService = mock(AiModelPriceService.class);
        final PointBillingRuleService billingRuleService = mock(PointBillingRuleService.class);
        final AiIntegrationProvisioner provisioner = new AiIntegrationProvisioner(
                modelService, mock(AiModelValidationStateService.class),
                mock(AiSceneRouteService.class), priceService, billingRuleService,
                new AiPointPricingPolicy());
        final String configurationId = "01MODELRECONCILECONFIG00000";
        final List<AiModelResponse> models = List.of(
                model("01TEXTMODEL0000000000000000", configurationId, "text-model"),
                model("01IMAGEMODEL00000000000000", configurationId, "image-model"),
                model("01VIDEOMODEL00000000000000", configurationId, "video-model"));
        when(modelService.page(any())).thenReturn(PageResult.of(models, 1, 100, 3));
        when(priceService.page(any())).thenReturn(PageResult.empty(1, 1));
        final AiModelPriceResponse price = mock(AiModelPriceResponse.class);
        when(price.priceVersionId()).thenReturn("01PRICE0000000000000000000");
        when(priceService.create(any(), any(), anyString())).thenReturn(price);
        when(billingRuleService.page(any())).thenReturn(PageResult.empty(1, 100));
        final PointBillingRuleResponse rule = mock(PointBillingRuleResponse.class);
        when(rule.ruleId()).thenReturn("01RULE00000000000000000000");
        when(billingRuleService.create(any(), any(), anyString())).thenReturn(rule);

        final var result = provisioner.reconcileCommercials(configurationId, List.of(
                spec("text-model", 300L, 1500L, null, null),
                spec("image-model", null, null, 60L, null),
                spec("video-model", null, null, null, 374L)),
                mock(AdminPrincipal.class), "127.0.0.1");

        assertThat(result.priceCount()).isEqualTo(3);
        assertThat(result.warnings()).isEmpty();
        verify(priceService, times(3)).create(any(), any(), anyString());
        verify(priceService, times(3)).publish(anyString(), any(), anyString());
        verify(billingRuleService, times(12)).create(any(), any(), anyString());
        verify(billingRuleService, times(12)).publish(anyString(), any(), anyString());
    }

    private AiModelResponse model(String id, String configurationId, String identifier) {
        final AiModelResponse model = mock(AiModelResponse.class);
        when(model.modelId()).thenReturn(id);
        when(model.connectionConfigurationId()).thenReturn(configurationId);
        when(model.providerModelIdentifier()).thenReturn(identifier);
        when(model.status()).thenReturn(AiConfigurationStatus.ACTIVE);
        return model;
    }

    private AiIntegrationModelSpec spec(
            String identifier, Long input, Long output, Long image, Long video) {
        return new AiIntegrationModelSpec(identifier, identifier,
                input != null, false, image != null, video != null,
                200_000L, 32_768L, input, output, image, video, "测试目录");
    }
}
