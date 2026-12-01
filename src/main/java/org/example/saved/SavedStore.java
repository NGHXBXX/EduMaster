package org.example.saved;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * 已保存材料的本地文件存储（Demo 阶段不依赖数据库）。
 * 每个材料存为 data/saved/<id>.json，目录可用 saved.dir 覆盖（默认 ./data/saved，相对工作目录）。
 */
@Service
public class SavedStore {

    private final Path dir;
    private final ObjectMapper objectMapper;

    public SavedStore(@Value("${saved.dir:./data/saved}") String dir, ObjectMapper objectMapper) {
        this.dir = Paths.get(dir).toAbsolutePath().normalize();
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    void init() throws IOException {
        Files.createDirectories(dir);
    }

    public List<SavedMaterial> list() {
        try (Stream<Path> stream = Files.list(dir)) {
            return stream
                    .filter(path -> path.toString().endsWith(".json"))
                    .map(this::read)
                    .filter(Objects::nonNull)
                    .sorted(Comparator.comparingLong(SavedMaterial::createdAt).reversed())
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    public SavedMaterial get(String id) {
        return read(dir.resolve(id + ".json"));
    }

    public SavedMaterial save(SavedMaterial material) throws IOException {
        objectMapper.writeValue(dir.resolve(material.id() + ".json").toFile(), material);
        return material;
    }

    public boolean delete(String id) throws IOException {
        return Files.deleteIfExists(dir.resolve(id + ".json"));
    }

    private SavedMaterial read(Path file) {
        try {
            return objectMapper.readValue(file.toFile(), SavedMaterial.class);
        } catch (IOException e) {
            return null;
        }
    }
}
