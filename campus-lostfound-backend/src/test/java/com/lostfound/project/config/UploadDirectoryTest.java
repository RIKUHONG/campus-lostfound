package com.lostfound.project.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UploadDirectoryTest {

    @TempDir
    Path workspace;

    @Test
    void findsBackendUploadsWhenStartedFromRepositoryRoot() throws IOException {
        Files.createDirectory(workspace.resolve("uploads"));
        Path backend = Files.createDirectory(workspace.resolve("campus-lostfound-backend"));
        Path uploads = Files.createDirectory(backend.resolve("uploads"));

        assertEquals(uploads, UploadDirectory.resolve("", workspace));
    }

    @Test
    void usesModuleUploadsWhenStartedFromBackendDirectory() throws IOException {
        Path uploads = Files.createDirectory(workspace.resolve("uploads"));

        assertEquals(uploads, UploadDirectory.resolve("", workspace));
    }

    @Test
    void explicitPathOverridesWorkspaceDiscovery() throws IOException {
        Path backend = Files.createDirectory(workspace.resolve("campus-lostfound-backend"));
        Files.createDirectory(backend.resolve("uploads"));
        Path custom = Files.createDirectory(workspace.resolve("custom"));

        assertEquals(custom, UploadDirectory.resolve(custom.toString(), workspace));
    }
}
