package com.student.management.students.storage.impl;

import com.student.management.exception.ResourceNotFoundException;
import com.student.management.students.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;

@Slf4j
@Component
@Profile("(dev | h2) & !prod")
@RequiredArgsConstructor
public class LocalFileStorageImpl implements FileStorage {
    private final Environment environment;

    private Path path(String key) {
        var root = Path.of(environment.getProperty("storage.documents.root",
                System.getProperty("user.home") + "/.student-management/documents")).toAbsolutePath().normalize();
        var file = root.resolve(key).normalize();
        if (!file.startsWith(root) || file.equals(root)) throw new IllegalArgumentException("Invalid storage key.");
        return file;
    }

    @Override
    public void put(String key, byte[] content) {
        var file = path(key);
        try {
            if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                Files.createDirectories(file.getParent(), PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
            } else {
                Files.createDirectories(file.getParent());
            }
            var stream = Files.newOutputStream(file, StandardOpenOption.CREATE_NEW);
            try (stream) {
                stream.write(content);
            } catch (IOException failure) {
                discard(key);
                throw failure;
            }
        } catch (IOException failure) {
            throw new IllegalStateException("Document storage write failed.");
        }
    }

    @Override
    public byte[] read(String key) {
        try {
            return Files.readAllBytes(path(key));
        } catch (NoSuchFileException missing) {
            throw new ResourceNotFoundException("Document file not found.");
        } catch (IOException failure) {
            throw new IllegalStateException("Document storage read failed.");
        }
    }

    @Override
    public void discard(String key) {
        try {
            purge(key);
        } catch (IllegalStateException failure) {
            log.error("operation=document_cleanup outcome=failed error={}", failure.getClass().getSimpleName());
        }
    }

    @Override
    public void purge(String key) {
        try {
            Files.deleteIfExists(path(key));
        } catch (IOException failure) {
            throw new IllegalStateException("Document cleanup failed.");
        }
    }
}
