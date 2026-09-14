import * as detailApi from "@/api/modules/details";
import { fallback, formatDateTime, formatInteger } from "@/utils/format";
import { toneOf } from "@/pages/resources/display";
import type { DetailAction, DetailData } from "../detail-types";

export async function loadSkill(id: string): Promise<DetailData> {
  const skill = await detailApi.loadSkill(id);
  const actions: DetailAction[] = [];
  if (skill.status === "PUBLISHED")
    actions.push({
      key: "pause",
      label: "暂停新安装",
      description: "暂停后不影响已经安装的用户，但阻止新安装。",
      recovery: "后续可通过发布合规版本恢复可安装状态。",
      tone: "warning",
      confirmationText: id,
      fields: [],
      execute: () => detailApi.pauseSkill(id),
    });
  if (skill.status !== "REMOVED")
    actions.push({
      key: "remove",
      label: "下架 Skill",
      description: "从大厅下架该 Skill，影响所有新的查找与安装。",
      recovery: "历史安装和操作记录保留；恢复需按新的发布流程处理。",
      tone: "danger",
      confirmationText: id,
      fields: [],
      execute: () => detailApi.removeSkill(id),
    });
  return {
    id,
    title: fallback(skill.name),
    description: "Skill 可由用户安装到已启用的官方或自定义 dong虾；包摘要、签名和权限等级用于发布审查。",
    status: fallback(skill.status),
    statusTone: toneOf(skill.status),
    backPath: "/product/skills",
    sections: [
      {
        title: "基本信息",
        items: [
          { label: "Skill 编号", value: id },
          { label: "Skill Key", value: fallback(skill.skillKey) },
          { label: "分类", value: fallback(skill.category) },
          { label: "发布者", value: fallback(skill.publisher) },
          {
            label: "发布者认证",
            value: skill.publisherVerified ? "已认证" : "未认证",
          },
          { label: "摘要", value: fallback(skill.summary) },
        ],
      },
      {
        title: "版本与安全",
        items: [
          { label: "当前版本", value: fallback(skill.currentVersion) },
          {
            label: "历史版本数量",
            value: formatInteger(skill.versions?.length),
          },
          {
            label: "最低客户端版本",
            value: fallback(skill.minimumClientVersion),
          },
          { label: "包摘要", value: fallback(skill.packageDigest) },
          { label: "签名状态", value: fallback(skill.signatureStatus) },
          { label: "权限等级", value: fallback(skill.permissionLevel) },
          { label: "更新时间", value: formatDateTime(skill.updatedAt) },
        ],
      },
    ],
    actions,
  };
}

export async function loadRelease(id: string): Promise<DetailData> {
  const release = await detailApi.loadRelease(id);
  const actions: DetailAction[] = [];
  if (release.status === "DRAFT" || release.signatureStatus !== "VERIFIED")
    actions.push({
      key: "verify",
      label: "验证更新包",
      description: "真实校验文件摘要、签名和包结构。",
      recovery: "验证失败不会发布版本，可修正包后重新验证。",
      tone: "primary",
      fields: [],
      execute: () => detailApi.verifyRelease(id),
    });
  if (release.status === "READY_TO_PUBLISH")
    actions.push({
      key: "publish",
      label: "发布版本",
      description: "向对应渠道发布该 Windows 客户端版本。",
      recovery: "如发布后发现问题，可暂停版本，已下载用户不自动回退。",
      tone: "danger",
      confirmationText: fallback(release.version),
      fields: [],
      execute: () => detailApi.publishRelease(id),
    });
  if (release.status === "PUBLISHED")
    actions.push({
      key: "pause",
      label: "暂停版本",
      description: "停止继续向新用户分发该版本。",
      recovery: "恢复前需重新核验发布条件。",
      tone: "warning",
      confirmationText: fallback(release.version),
      fields: [],
      execute: () => detailApi.pauseRelease(id),
    });
  return {
    id,
    title: `客户端 ${fallback(release.version)}`,
    description: "Windows 客户端版本的包摘要、签名、组件版本和运行质量均来自真实后端记录。",
    status: fallback(release.status),
    statusTone: toneOf(release.status),
    backPath: "/product/releases",
    sections: [
      {
        title: "发布信息",
        items: [
          { label: "版本编号", value: id },
          { label: "版本号", value: fallback(release.version) },
          { label: "渠道", value: fallback(release.channel) },
          { label: "最低版本", value: fallback(release.minimumVersion) },
          { label: "强制更新", value: release.forcedUpdate ? "是" : "否" },
          { label: "发布时间", value: formatDateTime(release.publishedAt) },
        ],
      },
      {
        title: "包与签名",
        items: [
          { label: "包大小", value: `${formatInteger(release.packageSize)} B` },
          { label: "文件摘要", value: fallback(release.fileDigest) },
          { label: "签名状态", value: fallback(release.signatureStatus) },
          {
            label: "官方 Skill 版本",
            value: fallback(release.officialSkillVersion),
          },
          {
            label: "Skill 包格式",
            value: fallback(release.skillPackageFormatVersion),
          },
          {
            label: "组件",
            value: release.components?.map((component) => `${fallback(component.name)} ${fallback(component.version)}`).join("、") ?? "暂不可用",
          },
        ],
      },
      {
        title: "运行质量",
        items: [
          { label: "用户数", value: formatInteger(release.users) },
          { label: "崩溃率", value: fallback(release.crashRate) },
          { label: "任务失败率", value: fallback(release.taskFailureRate) },
          { label: "创建时间", value: formatDateTime(release.createdAt) },
          { label: "乐观锁版本", value: fallback(release.lockVersion) },
        ],
      },
    ],
    actions,
  };
}
