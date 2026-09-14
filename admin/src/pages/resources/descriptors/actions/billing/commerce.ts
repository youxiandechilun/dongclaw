import { api } from "@/api/core/http";
import type { components } from "@/api/generated/schema";
import type { ResourceAction } from "../../../display";
import { booleanValue, dateTime, ensureAction, generatedTechnicalKey, numberValue, optionalNumber, required, requireRow } from "../core/shared";
import type { PageActionMap } from "../core/types";

type S = components["schemas"];
type PackageCreate = S["com.dongclaw.backend.module.payment.model.request.RechargePackageCreateRequest"];
type GiftCreate = S["com.dongclaw.backend.module.point.model.GiftRuleModels.Create"];

const createPackage: ResourceAction = {
  key: "create-package",
  label: "创建套餐草稿",
  description: "创建新的充值套餐草稿；发布前不会出现在客户端。",
  recovery: "草稿可继续修改；已发布版本不被覆盖，调整需创建新版本。",
  tone: "primary",
  fields: [
    { key: "title", label: "套餐名称", placeholder: "客户端展示名称", required: true },
    { key: "priceFen", label: "价格（分）", placeholder: "例如 1000", type: "number", required: true },
    { key: "basePoints", label: "基础积分", placeholder: "例如 1000", type: "number", required: true },
    { key: "bonusPoints", label: "赠送积分", placeholder: "没有赠送时填写 0", type: "number", required: true },
    { key: "recommended", label: "推荐套餐", placeholder: "", type: "switch" },
    { key: "purchaseLimitPerUser", label: "每用户限购", placeholder: "留空表示后端默认", type: "number" },
    { key: "effectiveAt", label: "计划生效日期", placeholder: "选择日期", type: "date" },
    { key: "expiresAt", label: "计划失效日期", placeholder: "选择日期", type: "date" },
  ],
  initialValues: async () => new Map([["packageKey", generatedTechnicalKey("RECHARGE_PACKAGE")]]),
  async execute(values) {
    const body = {
      packageKey: required(values, "packageKey", "内部套餐标识"),
      title: required(values, "title", "套餐名称"),
      priceFen: numberValue(values, "priceFen", "价格"),
      basePoints: numberValue(values, "basePoints", "基础积分"),
      bonusPoints: numberValue(values, "bonusPoints", "赠送积分"),
      recommended: booleanValue(values, "recommended"),
      purchaseLimitPerUser: optionalNumber(values, "purchaseLimitPerUser"),
      effectiveAt: dateTime(values, "effectiveAt"),
      expiresAt: dateTime(values, "expiresAt"),
    } satisfies PackageCreate;
    ensureAction(await api.POST("/api/admin/v1/recharge-packages", { body }), "充值套餐草稿创建失败。");
  },
};

const publishPackage: ResourceAction = {
  key: "publish-package",
  label: "发布套餐",
  description: "发布后套餐将按生效时间进入客户端可购买范围。",
  recovery: "不能覆盖已发布版本；需创建新版本调整，并保留历史记录。",
  tone: "danger",
  fields: [],
  visible: (row) => row.status === "DRAFT",
  confirmationText: (row) => row?.id,
  async execute(_values, row) {
    const packageId = requireRow(row).id;
    ensureAction(await api.POST("/api/admin/v1/recharge-packages/{packageId}/publish", { params: { path: { packageId } } }), "充值套餐发布失败。");
  },
};

const deletePackage: ResourceAction = {
  key: "delete-package",
  label: "删除套餐",
  description: "从套餐管理和客户端购买列表中删除该套餐；已有订单的历史账务关联会保留。",
  recovery: "删除后不能恢复；已产生的订单、积分和审计记录不会被删除。",
  tone: "danger",
  fields: [],
  visible: (row) => row.status !== undefined && ["DRAFT", "ACTIVE", "DISABLED"].includes(row.status),
  confirmationText: (row) => row?.id,
  async execute(_values, row) {
    const packageId = requireRow(row).id;
    ensureAction(
      await api.DELETE("/api/admin/v1/recharge-packages/{packageId}", { params: { path: { packageId } } }),
      "充值套餐删除失败。",
    );
  },
};

const disablePackage: ResourceAction = {
  key: "disable-package",
  label: "下架套餐",
  description: "下架已发布套餐，客户端将不再允许新购买；历史订单和审计记录保留。",
  recovery: "已发布历史不会删除；如需重新提供，应创建并发布新的套餐版本。",
  tone: "danger",
  fields: [],
  visible: (row) => row.status === "ACTIVE",
  confirmationText: (row) => row?.id,
  async execute(_values, row) {
    const packageId = requireRow(row).id;
    ensureAction(
      await api.POST("/api/admin/v1/recharge-packages/{packageId}/disable", { params: { path: { packageId } } }),
      "充值套餐下架失败。",
    );
  },
};

const createGift: ResourceAction = {
  key: "create-gift",
  label: "创建赠送规则版本",
  description: "创建注册赠送或活动赠送的新草稿版本，不覆盖历史规则。",
  recovery: "未发布规则不会生效；需要调整时继续创建新版本。",
  tone: "primary",
  fields: [
    {
      key: "type",
      label: "规则类型",
      placeholder: "选择规则类型",
      type: "select",
      required: true,
      options: [
        { label: "注册赠送", value: "REGISTRATION" },
        { label: "活动赠送", value: "ACTIVITY" },
      ],
    },
    { key: "name", label: "规则名称", placeholder: "运营可识别名称", required: true },
    { key: "giftPoints", label: "赠送积分", placeholder: "例如 100", type: "number", required: true },
    { key: "startsAt", label: "开始日期", placeholder: "选择日期", type: "date" },
    { key: "endsAt", label: "结束日期", placeholder: "选择日期", type: "date" },
    { key: "perUserLimit", label: "每用户次数上限", placeholder: "例如 1", type: "number", required: true },
  ],
  initialValues: async () => new Map([["ruleKey", generatedTechnicalKey("GIFT_RULE")]]),
  async execute(values) {
    const type = required(values, "type", "规则类型");
    if (type !== "REGISTRATION" && type !== "ACTIVITY") throw new Error("规则类型无效。");
    const body = {
      ruleKey: required(values, "ruleKey", "内部规则标识"),
      type,
      name: required(values, "name", "规则名称"),
      giftPoints: numberValue(values, "giftPoints", "赠送积分"),
      startsAt: dateTime(values, "startsAt"),
      endsAt: dateTime(values, "endsAt"),
      perUserLimit: numberValue(values, "perUserLimit", "每用户次数上限"),
    } satisfies GiftCreate;
    ensureAction(await api.POST("/api/admin/v1/gift-rules", { body }), "赠送规则版本创建失败。");
  },
};

const publishGift: ResourceAction = {
  key: "publish-gift",
  label: "发布赠送规则",
  description: "发布后规则将在配置的时间范围内参与真实积分赠送。",
  recovery: "已发布记录不会删除；需要调整时创建新的规则版本。",
  tone: "danger",
  fields: [],
  visible: (row) => row.status === "DRAFT",
  confirmationText: (row) => row?.id,
  async execute(_values, row) {
    const ruleId = requireRow(row).id;
    ensureAction(await api.POST("/api/admin/v1/gift-rules/{ruleId}/publish", { params: { path: { ruleId } } }), "赠送规则发布失败。");
  },
};

export const commerceActionMap: PageActionMap = {
  packages: {
    packages: { actions: [createPackage], rowActions: [publishPackage, disablePackage, deletePackage] },
    gifts: { actions: [createGift], rowActions: [publishGift] },
  },
};
