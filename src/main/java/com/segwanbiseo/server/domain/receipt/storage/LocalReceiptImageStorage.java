package com.segwanbiseo.server.domain.receipt.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LocalReceiptImageStorage implements ReceiptImageStorage {  // 영수증 이미지를 서버의 폴더에 저장하는 구현 (임시)

    private final Path root;

    LocalReceiptImageStorage(@Value("${receipt.storage.local-path}") String localPath) {
        this.root = Path.of(localPath).toAbsolutePath().normalize();
    }

    @Override
    public void save(String key, byte[] content) {
        Path path = resolve(key);
        try {
            Files.createDirectories(path.getParent());
            // 같은 키가 이미 있으면 덮어쓰지 않고 실패한다
            Files.write(path, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException exception) {
            throw new UncheckedIOException("영수증 이미지를 저장하지 못했습니다.", exception);
        }
    }

    @Override
    public byte[] load(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (IOException exception) {
            throw new UncheckedIOException("영수증 이미지를 읽지 못했습니다.", exception);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException exception) {
            throw new UncheckedIOException("영수증 이미지를 삭제하지 못했습니다.", exception);
        }
    }

    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();

        if (path.equals(root) || !path.startsWith(root)) {
            throw new IllegalArgumentException("올바르지 않은 저장 키입니다.");
        }

        return path;
    }

}
