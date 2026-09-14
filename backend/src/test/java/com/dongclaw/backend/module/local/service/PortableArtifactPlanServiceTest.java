package com.dongclaw.backend.module.local.service;

import com.dongclaw.backend.module.local.model.ClientLocalActions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PortableArtifactPlanServiceTest {

    private final PortableArtifactPlanService service = new PortableArtifactPlanService(
            new ArtifactFileNameService());

    @Test
    void shouldBuildDeterministicWordArtifactInsteadOfModelActionJson() {
        final PortableArtifactPlanService.Intent intent = service.detect(
                "给我做一个工作报告的 Word 文档").orElseThrow();

        assertThat(intent.extension()).isEqualTo("docx");
        assertThat(intent.fileName()).isEqualTo("工作报告.docx");
        assertThat(service.systemInstruction("你是文档助手", intent))
                .contains("直接输出完整的 Markdown 成果正文")
                .doesNotContain("CREATE_ARTIFACT");

        final ClientLocalActions.Plan plan = service.plan(intent,
                "# 工作报告\n\n真实正文");
        assertThat(plan.actions()).singleElement().satisfies(action -> {
            assertThat(action.type()).isEqualTo(ClientLocalActions.Type.CREATE_ARTIFACT);
            assertThat(action.path()).isEqualTo("工作报告.docx");
            assertThat(action.content()).contains("真实正文");
        });
    }

    @Test
    void shouldNotTreatOrdinaryWorkspaceConversationAsArtifactCreation() {
        assertThat(service.detect("帮我看看工作区里的报告有没有问题")).isEmpty();
        assertThat(service.detect("你好")).isEmpty();
    }

    @Test
    void shouldKeepStructuredSourceForSpreadsheetAndPresentation() {
        assertThat(service.detect("创建 Excel 表格")).get()
                .extracting(PortableArtifactPlanService.Intent::extension)
                .isEqualTo("xlsx");
        assertThat(service.detect("生成 PPT 演示文稿")).get()
                .extracting(PortableArtifactPlanService.Intent::extension)
                .isEqualTo("pptx");
    }

    @Test
    void shouldCreateNamedCodeAndStructuredTextArtifacts() {
        assertThat(service.detect("创建一个 app.py，写入可运行代码")).get()
                .satisfies(intent -> {
                    assertThat(intent.extension()).isEqualTo("py");
                    assertThat(intent.fileName()).isEqualTo("app.py");
                });
        assertThat(service.detect("帮我创建一个server.go并写入服务代码")).get()
                .extracting(PortableArtifactPlanService.Intent::fileName)
                .isEqualTo("server.go");
        assertThat(service.detect("生成 config.yaml 配置文件")).get()
                .extracting(PortableArtifactPlanService.Intent::fileName)
                .isEqualTo("config.yaml");
        assertThat(service.detect("创建 TypeScript 代码文件")).get()
                .extracting(PortableArtifactPlanService.Intent::fileName)
                .isEqualTo("main.ts");
        assertThat(service.detect("创建 Vue 组件文件")).get()
                .extracting(PortableArtifactPlanService.Intent::fileName)
                .isEqualTo("App.vue");
        assertThat(service.detect("生成 C++ 代码文件")).get()
                .extracting(PortableArtifactPlanService.Intent::fileName)
                .isEqualTo("main.cpp");
        assertThat(service.detect("创建 PowerShell 脚本")).get()
                .extracting(PortableArtifactPlanService.Intent::fileName)
                .isEqualTo("main.ps1");
    }

    @Test
    void shouldNameArtifactsFromTheirRequestAndGeneratedContent() {
        final PortableArtifactPlanService.Intent research = service.detect(
                "帮我创建一个 Excel，整理目前国内中转站现状").orElseThrow();
        assertThat(service.plan(research,
                "{\"sheets\":[{\"name\":\"国内中转站现状\",\"rows\":[[\"地区\"]]}]}")
                .actions()).singleElement()
                .extracting(ClientLocalActions.Planned::path)
                .isEqualTo("国内中转站现状.xlsx");

        final PortableArtifactPlanService.Intent named = service.detect(
                "创建 2026中转站调研.docx").orElseThrow();
        assertThat(service.plan(named, "# 其他标题\n\n正文").actions()).singleElement()
                .extracting(ClientLocalActions.Planned::path)
                .isEqualTo("2026中转站调研.docx");

        final PortableArtifactPlanService.Intent directory = service.detect(
                "E:\\同于野\\账号凭证 看一下目录，不要修改，给我创建一个 Excel 表格")
                .orElseThrow();
        assertThat(service.plan(directory,
                "{\"sheets\":[{\"name\":\"账号凭证\",\"rows\":[[\"文件名\"]]}]}")
                .actions()).singleElement()
                .extracting(ClientLocalActions.Planned::path)
                .isEqualTo("账号凭证.xlsx");

        final PortableArtifactPlanService.Intent desktopFolder = service.detect(
                "看一下我的桌面里的账号凭证文件夹，给我生成 Excel 表格").orElseThrow();
        assertThat(service.plan(desktopFolder,
                "{\"sheets\":[{\"name\":\"清单\",\"rows\":[[\"名称\"]]}]}")
                .actions()).singleElement()
                .extracting(ClientLocalActions.Planned::path)
                .isEqualTo("账号凭证.xlsx");
    }
}
