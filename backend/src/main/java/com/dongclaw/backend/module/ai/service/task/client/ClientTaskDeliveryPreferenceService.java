package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.module.settings.mapper.ClientSettingsMapper;
import com.dongclaw.backend.module.settings.model.SettingsModels;
import org.springframework.stereotype.Service;

/** 把账号默认交付格式转换为模型可执行的明确约束。 */
@Service
public class ClientTaskDeliveryPreferenceService {

    private final ClientSettingsMapper settingsMapper;

    public ClientTaskDeliveryPreferenceService(ClientSettingsMapper settingsMapper) {
        this.settingsMapper = settingsMapper;
    }

    public String appendTo(long userId, String instruction) {
        final SettingsModels.PreferenceRecord preferences = settingsMapper.preferences(userId);
        final String format = preferences == null
                ? "ORIGINAL" : preferences.defaultDeliveryFormat();
        final String delivery = switch (format) {
            case "WORD" -> "默认将可下载成果交付为可继续编辑的 Word 文档（DOCX）。";
            case "EXCEL" -> "默认将结构化成果交付为可继续编辑的 Excel 工作簿（XLSX）。";
            case "PPT" -> "默认将演示成果交付为可继续编辑的 PowerPoint 文件（PPTX）。";
            case "PDF" -> "默认将定稿成果交付为 PDF；若用户明确要求可编辑源文件，仍应同时提供源文件。";
            default -> "默认保持用户输入资料或明确要求的交付格式，不擅自转换文件类型。";
        };
        return instruction + "\n\n账号默认交付格式：" + delivery
                + "用户在当前任务中的明确格式要求优先级更高。";
    }
}
