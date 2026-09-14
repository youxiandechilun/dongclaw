package com.dongclaw.backend.module.conversation.service.context;

import org.springframework.stereotype.Component;

/** 用稳定、保守的规则估算中英文混合文本所占模型上下文单位。 */
@Component
public class ConversationUnitEstimator {

    public long estimate(String value) {
        if (value == null || value.isEmpty()) {
            return 0;
        }
        long nonAscii = 0;
        long ascii = 0;
        for (int offset = 0; offset < value.length();) {
            final int codePoint = value.codePointAt(offset);
            if (codePoint <= 0x7f) {
                ascii++;
            } else {
                nonAscii++;
            }
            offset += Character.charCount(codePoint);
        }
        return Math.addExact(nonAscii, (ascii + 3) / 4);
    }
}
