package org.example.saved;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * 已保存材料的增删查接口（均需登录）。
 */
@RestController
@RequestMapping("/api/saved")
public class SavedMaterialController {

    private static final String ID_PATTERN = "[A-Za-z0-9-]{1,64}";

    private final SavedStore store;

    public SavedMaterialController(SavedStore store) {
        this.store = store;
    }

    @GetMapping
    public List<SavedSummary> list() {
        return store.list().stream().map(SavedMaterialController::summary).toList();
    }

    @GetMapping("/{id}")
    public SavedMaterial get(@PathVariable String id) {
        SavedMaterial material = store.get(validId(id));
        if (material == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "未找到该保存内容");
        }
        return material;
    }

    @PostMapping
    public SavedMaterial save(@RequestBody SaveRequest request) throws IOException {
        if (isBlank(request.title()) || isBlank(request.questions())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少标题或题目内容");
        }
        SavedMaterial material = new SavedMaterial(
                UUID.randomUUID().toString(),
                request.title().trim(),
                request.subject(),
                request.grade(),
                request.type(),
                request.questions(),
                request.answers() == null ? "" : request.answers(),
                System.currentTimeMillis());
        return store.save(material);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) throws IOException {
        if (!store.delete(validId(id))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "未找到该保存内容");
        }
    }

    private static SavedSummary summary(SavedMaterial material) {
        return new SavedSummary(
                material.id(),
                material.title(),
                material.subject(),
                material.grade(),
                material.type(),
                material.createdAt(),
                material.questions() == null ? 0 : material.questions().length(),
                material.answers() != null && !material.answers().isBlank());
    }

    private static String validId(String id) {
        if (id == null || !id.matches(ID_PATTERN)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "非法 ID");
        }
        return id;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public record SaveRequest(String title, String subject, String grade, String type, String questions, String answers) {}

    public record SavedSummary(String id, String title, String subject, String grade, String type,
                               long createdAt, int questionChars, boolean hasAnswers) {}
}
