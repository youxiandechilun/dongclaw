package com.dongclaw.backend.module.ai.service.price;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.mapper.AiModelPriceMapper;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.model.price.AiModelPriceCreation;
import com.dongclaw.backend.module.ai.model.price.AiModelPriceRecord;
import com.dongclaw.backend.module.ai.model.price.AiModelPriceStatus;
import com.dongclaw.backend.module.ai.model.price.AiModelPriceUpdate;
import com.dongclaw.backend.module.ai.model.price.AiUsageCostEstimate;
import com.dongclaw.backend.module.ai.model.request.price.AiModelPriceCreateRequest;
import com.dongclaw.backend.module.ai.model.request.price.AiModelPricePageQuery;
import com.dongclaw.backend.module.ai.model.request.price.AiModelPriceUpdateRequest;
import com.dongclaw.backend.module.ai.model.response.price.AiModelPriceResponse;
import com.dongclaw.backend.module.ai.service.model.AiModelService;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;

@Service
public class AiModelPriceService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final BigInteger ONE_MILLION = BigInteger.valueOf(1_000_000);

    private final AiModelPriceMapper priceMapper;
    private final AiModelService modelService;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public AiModelPriceService(
            AiModelPriceMapper priceMapper, AiModelService modelService,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.priceMapper = priceMapper;
        this.modelService = modelService;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional(readOnly = true)
    public PageResult<AiModelPriceResponse> page(AiModelPricePageQuery query) {
        final long total = priceMapper.count(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(priceMapper.page(query).stream().map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    @Transactional(readOnly = true)
    public AiModelPriceResponse detail(String priceVersionId) {
        return response(required(priceVersionId));
    }

    @Transactional
    public AiModelPriceResponse create(
            AiModelPriceCreateRequest request, AdminPrincipal principal, String ipAddress) {
        final AiModelRecord model = modelService.requiredByPublicId(request.modelId());
        final PriceValues values = values(
                request.inputCostPerMillionMinor(), request.outputCostPerMillionMinor(),
                request.imageCostMinor(), request.videoSecondCostMinor());
        final String publicId = publicIdGenerator.generate();
        if (priceMapper.insert(new AiModelPriceCreation(
                publicId, model.id(), priceMapper.maxVersionForUpdate(model.id()) + 1,
                request.currency(), values.input(), values.output(), values.image(),
                values.videoSecond(), request.effectiveAt(), principal.administratorId())) != 1) {
            throw new IllegalStateException("AI 模型价格版本写入异常");
        }
        record(principal, AdminOperationEventType.AI_MODEL_PRICE_CREATED, publicId, ipAddress);
        return detail(publicId);
    }

    @Transactional
    public AiModelPriceResponse update(
            String priceVersionId, AiModelPriceUpdateRequest request,
            AdminPrincipal principal, String ipAddress) {
        final AiModelPriceRecord current = requiredForUpdate(priceVersionId);
        if (current.status() != AiModelPriceStatus.DRAFT) {
            throw statusConflict("只有草稿价格版本可以修改");
        }
        final PriceValues values = values(
                request.inputCostPerMillionMinor(), request.outputCostPerMillionMinor(),
                request.imageCostMinor(), request.videoSecondCostMinor());
        if (priceMapper.updateDraft(new AiModelPriceUpdate(
                current.id(), request.currency(), values.input(), values.output(),
                values.image(), values.videoSecond(), request.effectiveAt(),
                parseVersion(request.version()))) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.AI_MODEL_PRICE_UPDATED,
                priceVersionId, ipAddress);
        return detail(priceVersionId);
    }

    @Transactional
    public AiModelPriceResponse publish(
            String priceVersionId, AdminPrincipal principal, String ipAddress) {
        final AiModelPriceRecord current = requiredForUpdate(priceVersionId);
        if (current.status() != AiModelPriceStatus.DRAFT) {
            throw statusConflict("只有草稿价格版本可以发布");
        }
        final AiModelRecord model = modelService.requiredByPublicId(current.modelPublicId());
        if (model.status() != AiConfigurationStatus.ACTIVE) {
            throw invalid("只有生效模型可以发布价格版本");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final OffsetDateTime effectiveAt = current.effectiveAt() == null
                ? now : current.effectiveAt();
        if (effectiveAt.isAfter(now)) {
            throw invalid("价格生效时间不能晚于发布时间");
        }
        priceMapper.disableOtherActive(current.modelId(), current.id());
        if (priceMapper.publish(current.id(), current.version(), effectiveAt, now) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.AI_MODEL_PRICE_PUBLISHED,
                priceVersionId, ipAddress);
        return detail(priceVersionId);
    }

    @Transactional
    public AiModelPriceResponse disable(
            String priceVersionId, AdminPrincipal principal, String ipAddress) {
        final AiModelPriceRecord current = requiredForUpdate(priceVersionId);
        if (current.status() != AiModelPriceStatus.ACTIVE) {
            throw statusConflict("只有生效价格版本可以停用");
        }
        if (priceMapper.disable(current.id(), current.version()) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.AI_MODEL_PRICE_DISABLED,
                priceVersionId, ipAddress);
        return detail(priceVersionId);
    }

    @Transactional(readOnly = true)
    public Optional<AiUsageCostEstimate> estimateTextCost(
            long modelId, Long inputUnits, Long outputUnits) {
        final AiModelPriceRecord price = priceMapper.findActiveByModelId(modelId);
        if (price == null) {
            return Optional.empty();
        }
        BigInteger numerator = BigInteger.ZERO;
        boolean measurable = false;
        if (inputUnits != null) {
            if (inputUnits > 0 && price.inputCostPerMillionMinor() == null) {
                return Optional.empty();
            }
            if (price.inputCostPerMillionMinor() != null) {
                numerator = numerator.add(product(inputUnits, price.inputCostPerMillionMinor()));
                measurable = true;
            }
        }
        if (outputUnits != null) {
            if (outputUnits > 0 && price.outputCostPerMillionMinor() == null) {
                return Optional.empty();
            }
            if (price.outputCostPerMillionMinor() != null) {
                numerator = numerator.add(product(outputUnits, price.outputCostPerMillionMinor()));
                measurable = true;
            }
        }
        if (!measurable) {
            return Optional.empty();
        }
        final BigInteger rounded = numerator.add(ONE_MILLION.subtract(BigInteger.ONE))
                .divide(ONE_MILLION);
        if (rounded.bitLength() > 63) {
            throw new IllegalStateException("AI 上游成本估算超出数据库范围");
        }
        return Optional.of(new AiUsageCostEstimate(
                price.id(), rounded.longValueExact(), price.currency()));
    }

    @Transactional(readOnly = true)
    public Optional<AiUsageCostEstimate> estimateImageCost(long modelId) {
        final AiModelPriceRecord price = priceMapper.findActiveByModelId(modelId);
        if (price == null || price.imageCostMinor() == null) return Optional.empty();
        return Optional.of(new AiUsageCostEstimate(
                price.id(), price.imageCostMinor(), price.currency()));
    }

    @Transactional(readOnly = true)
    public Optional<AiUsageCostEstimate> estimateVideoCost(
            long modelId, long durationSeconds) {
        final AiModelPriceRecord price = priceMapper.findActiveByModelId(modelId);
        if (price == null || price.videoSecondCostMinor() == null) return Optional.empty();
        return Optional.of(new AiUsageCostEstimate(
                price.id(), Math.multiplyExact(
                price.videoSecondCostMinor(), durationSeconds), price.currency()));
    }

    private BigInteger product(long units, long price) {
        return BigInteger.valueOf(units).multiply(BigInteger.valueOf(price));
    }

    private PriceValues values(String input, String output, String image, String videoSecond) {
        final PriceValues values = new PriceValues(
                parseOptional(input), parseOptional(output),
                parseOptional(image), parseOptional(videoSecond));
        if (values.input() == null && values.output() == null
                && values.image() == null && values.videoSecond() == null) {
            throw invalid("价格版本至少需要配置一种可核验计费单价");
        }
        return values;
    }

    private Long parseOptional(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw invalid("价格超出允许范围");
        }
    }

    private long parseVersion(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw versionConflict();
        }
    }

    private AiModelPriceRecord required(String priceVersionId) {
        final AiModelPriceRecord price = priceMapper.findByPublicId(priceVersionId);
        if (price == null) {
            throw new BusinessException(BusinessCode.AI_MODEL_PRICE_NOT_FOUND,
                    "AI 模型价格版本不存在");
        }
        return price;
    }

    private AiModelPriceRecord requiredForUpdate(String priceVersionId) {
        final AiModelPriceRecord price = priceMapper.findByPublicIdForUpdate(priceVersionId);
        if (price == null) {
            throw new BusinessException(BusinessCode.AI_MODEL_PRICE_NOT_FOUND,
                    "AI 模型价格版本不存在");
        }
        return price;
    }

    private AiModelPriceResponse response(AiModelPriceRecord price) {
        return new AiModelPriceResponse(
                price.publicId(), price.modelPublicId(), price.modelName(),
                Long.toString(price.priceVersion()), price.status(), price.currency(),
                string(price.inputCostPerMillionMinor()),
                string(price.outputCostPerMillionMinor()), string(price.imageCostMinor()),
                string(price.videoSecondCostMinor()), price.effectiveAt(), price.publishedAt(),
                Long.toString(price.version()), price.createdAt(), price.updatedAt());
    }

    private String string(Long value) {
        return value == null ? null : Long.toString(value);
    }

    private void record(
            AdminPrincipal principal, AdminOperationEventType event,
            String priceVersionId, String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.AI_MODEL_PRICE,
                priceVersionId, ipAddress);
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AI_MODEL_PRICE_INVALID, message);
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.AI_MODEL_PRICE_STATUS_CONFLICT, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                "AI 模型价格版本已经变化，请刷新后重试");
    }

    private record PriceValues(Long input, Long output, Long image, Long videoSecond) {
    }
}
