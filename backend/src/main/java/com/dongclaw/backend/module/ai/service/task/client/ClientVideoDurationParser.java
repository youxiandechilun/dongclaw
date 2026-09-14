package com.dongclaw.backend.module.ai.service.task.client;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ClientVideoDurationParser {

    private static final int DEFAULT_SECONDS = 5;
    private static final int MAX_SECONDS = 60;
    private static final Pattern COMMAND = Pattern.compile(
            "--duration\\s+(60|[1-5][0-9]|[1-9])", Pattern.CASE_INSENSITIVE);
    private static final Pattern NATURAL = Pattern.compile(
            "(?<!\\d)(60|[1-5][0-9]|[1-9])\\s*(?:秒|s(?:ec(?:ond)?s?)?)(?![a-z])",
            Pattern.CASE_INSENSITIVE);

    private ClientVideoDurationParser() {
    }

    public static int requestedSeconds(String content) {
        final String source = content == null ? "" : content;
        final Matcher command = COMMAND.matcher(source);
        if (command.find()) return normalized(command.group(1));
        final Matcher natural = NATURAL.matcher(source);
        return natural.find() ? normalized(natural.group(1)) : DEFAULT_SECONDS;
    }

    private static int normalized(String value) {
        return Math.max(DEFAULT_SECONDS, Math.min(MAX_SECONDS, Integer.parseInt(value)));
    }
}
