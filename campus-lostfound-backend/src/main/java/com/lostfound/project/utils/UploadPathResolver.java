package com.lostfound.project.utils;

import com.lostfound.project.entity.FileInfo;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/** Resolves current uploads, portable relative paths and confirmed legacy directory rows. */
public final class UploadPathResolver {

    private UploadPathResolver() {
    }

    /** Returns an existing regular file inside the configured upload root, or null. */
    public static Path resolveExistingFile(String uploadPath, FileInfo fileInfo) {
        if (!StringUtils.hasText(uploadPath) || fileInfo == null || !StringUtils.hasText(fileInfo.getFilePath())) {
            return null;
        }
        try {
            Path root = Path.of(uploadPath).toAbsolutePath().normalize();
            Path stored = Path.of(fileInfo.getFilePath());
            Path target = (stored.isAbsolute() ? stored : root.resolve(stored)).normalize();
            if (!target.startsWith(root)) {
                return null;
            }
            // Uploads store full file paths; only historical directory rows need file_name appended.
            if (Files.isDirectory(target)) {
                String name = fileInfo.getFileName();
                if (!StringUtils.hasText(name) || name.contains("/") || name.contains("\\")
                        || name.contains(":") || ".".equals(name) || "..".equals(name)) {
                    return null;
                }
                target = target.resolve(name).normalize();
            }
            if (!Files.isRegularFile(target)) {
                return null;
            }
            Path realRoot = root.toRealPath();
            Path realTarget = target.toRealPath();
            // Normalization alone cannot prevent symlinks or NTFS junctions escaping the root.
            return realTarget.startsWith(realRoot) ? realTarget : null;
        } catch (IOException | InvalidPathException | SecurityException e) {
            return null;
        }
    }
}
