package com.dongclaw.backend.module.skill.support;

import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class InMemoryMultipartFile implements MultipartFile {

    private final String name;
    private final String filename;
    private final String contentType;
    private final byte[] content;

    public InMemoryMultipartFile(String name, String filename, String contentType, byte[] content) {
        this.name = name;
        this.filename = filename;
        this.contentType = contentType;
        this.content = content.clone();
    }

    @Override public String getName() { return name; }
    @Override public String getOriginalFilename() { return filename; }
    @Override public String getContentType() { return contentType; }
    @Override public boolean isEmpty() { return content.length == 0; }
    @Override public long getSize() { return content.length; }
    @Override public byte[] getBytes() { return content.clone(); }
    @Override public InputStream getInputStream() { return new ByteArrayInputStream(content); }

    @Override
    public void transferTo(File destination) throws IOException {
        Files.write(destination.toPath(), content);
    }

    @Override
    public void transferTo(Path destination) throws IOException {
        Files.write(destination, content);
    }
}
