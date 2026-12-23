package com.segwanbiseo.server.domain.receipt.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LocalReceiptImageStorageTest {

    private static final String KEY = "1/2/image";

    @TempDir
    private Path tempDir;

    private LocalReceiptImageStorage storage;

    @BeforeEach
    void setUp() {
        storage = new LocalReceiptImageStorage(tempDir.resolve("receipts").toString());
    }

    @Test
    void 저장한_이미지를_그대로_읽는다() {
        storage.save(KEY, new byte[] {1, 2, 3});

        assertThat(storage.load(KEY)).containsExactly(1, 2, 3);
    }

    @Test
    void 같은_키로_다시_저장하면_기존_이미지를_덮어쓰지_않는다() {
        storage.save(KEY, new byte[] {1});

        assertThatThrownBy(() -> storage.save(KEY, new byte[] {2})).isInstanceOf(UncheckedIOException.class);
        assertThat(storage.load(KEY)).containsExactly(1);
    }

    @Test
    void 삭제한_이미지는_읽을_수_없고_다시_삭제해도_예외가_없다() {
        storage.save(KEY, new byte[] {1});

        storage.delete(KEY);

        assertThatThrownBy(() -> storage.load(KEY)).isInstanceOf(UncheckedIOException.class);
        assertThatCode(() -> storage.delete(KEY)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"../secret", "1/../../secret", "", "."})
    void 저장_폴더를_벗어나는_키는_거부한다(String key) throws Exception {
        Path secret = Files.write(tempDir.resolve("secret"), new byte[] {9});

        assertThatThrownBy(() -> storage.save(key, new byte[] {1})).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.load(key)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.delete(key)).isInstanceOf(IllegalArgumentException.class);
        assertThat(secret).hasBinaryContent(new byte[] {9});
    }
}
