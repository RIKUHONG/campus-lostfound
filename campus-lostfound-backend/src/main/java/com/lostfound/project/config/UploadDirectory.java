package com.lostfound.project.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class UploadDirectory {

    private final Path path;

    public UploadDirectory(
            @Value("${project.file.upload-path:}") String configuredPath,
            @Value("${user.dir}") String workingDirectory) {
        this.path = resolve(configuredPath, Path.of(workingDirectory));
    }

    public Path getPath() {
        return path;
    }

    static Path resolve(String configuredPath, Path workingDirectory) {
        Path working = workingDirectory.toAbsolutePath().normalize();
        if (configuredPath != null && !configuredPath.isBlank()) {
            Path configured = Path.of(configuredPath);
            return (configured.isAbsolute() ? configured : working.resolve(configured)).normalize();
        }

        for (Path current = working; current != null; current = current.getParent()) {
            Path moduleUploads = current.resolve("campus-lostfound-backend").resolve("uploads");
            if (Files.isDirectory(moduleUploads)) {
                return moduleUploads;
            }
            if (current.getFileName() != null
                    && current.getFileName().toString().equals("campus-lostfound-backend")
                    && Files.isDirectory(current.resolve("uploads"))) {
                return current.resolve("uploads");
            }
        }

        return working.resolve("uploads");
    }
}
