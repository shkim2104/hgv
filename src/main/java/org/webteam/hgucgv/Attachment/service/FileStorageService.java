package org.webteam.hgucgv.Attachment.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.webteam.hgucgv.Attachment.entity.Attachment;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Set<String> ALLOWED = Set.of("jpg", "jpeg", "png", "gif", "pdf", "txt");
    private final Path uploadDir;

    public FileStorageService(@Value("${app.upload-dir}") String path) throws IOException {
        uploadDir = Path.of(path).toAbsolutePath().normalize();
        Files.createDirectories(uploadDir);
    }

    public Attachment store(MultipartFile file) {
        if (file.isEmpty()) throw new IllegalArgumentException("빈 파일은 업로드할 수 없습니다.");
        String original = file.getOriginalFilename();
        if (original == null || original.isBlank() || original.contains("/") || original.contains("\\") || original.contains(".."))
            throw new IllegalArgumentException("잘못된 파일 이름입니다.");
        if (original.length() > 240) throw new IllegalArgumentException("파일 이름이 너무 깁니다.");

        // 파일명에서 확장자를 추출하고, 추출한 확장자를 소문자로 변환하는 코드
        // lastIndexOf - 문자열에서 마지막으로 등장하는 .의 위치를 반환
        int dot = original.lastIndexOf('.');
        // <0 : 확장자가 없다. | 0 > . 뒤의 문자열을 가져와 소문자로 변환
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!ALLOWED.contains(ext)) throw new IllegalArgumentException("허용 형식: jpg, jpeg, png, gif, pdf, txt");
        if (file.getSize() > 10L * 1024 * 1024) throw new IllegalArgumentException("파일은 10MB 이하만 가능합니다.");

        // 원본 파일명이 아닌 UUID로 변환한 파일명으로 저장
        String stored = UUID.randomUUID() + "." + ext;

        /*
        resolve - 경로를 결합한다.
        stored - uuid로 변환된 파일 명
        = uploadDir의 경로와 stored를 결합한다. : 파일 경로를 만든다.
        이후 normalize 로 파일 경로를 정리하는데 . 이나 .. 등을 정리한다.
        /images/../cat.png -> /cat.png
         */
        Path target = uploadDir.resolve(stored).normalize();

        // 파일의 경로가 합당한 경로인지 확인
        if (!target.startsWith(uploadDir)) throw new IllegalArgumentException("잘못된 파일 경로입니다.");
        /*
        file : MultipartFile 객체
        getInputStream : 업로드된 파일의 데이터를 읽을 수 있는 입력 스트림을 반환
        InputStream : 파일의 데이터를 바이트 단위로 읽기 위한 Java의 추상 클래스
         */
        try (InputStream input = file.getInputStream()) {
            // 실제 파일이 저장되는 곳
            // input : 복사할 원본 데이터의 입력 스트림
            // target : 데이터를 저장할 파일 경로
            // StandardCopyOption.REPLACE_EXISTING : 대상 파일이 이미 존재하면 덮어쓰기
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            // Teaching sample: MIME type is inferred by extension, not trusted from request headers.
            String contentType = switch (ext) {
                case "jpg", "jpeg" -> "image/jpeg";
                case "png" -> "image/png";
                case "gif" -> "image/gif";
                case "pdf" -> "application/pdf";
                default -> "text/plain";
            };
            // metadata 객체 생성
            return new Attachment(original, stored, contentType, file.getSize());
        } catch (IOException e) {
            try { Files.deleteIfExists(target); } catch (IOException ignored) {}
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "파일 저장 실패", e);
        }
    }

    public Resource load(Attachment attachment) {
        Path target = uploadDir.resolve(attachment.getStoredFilename()).normalize();
        if (!target.startsWith(uploadDir) || !Files.isRegularFile(target))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "파일이 없습니다.");
        // 파일 시스템의 경로를 기반으로 파일에 접근할 수 있도록 하는 Resource 구현체
        // 파일의 경로(Path)를 가지고 있고, 해당 경로를 통해 실제 파일에 접근할 수 있는 기능을 제공
        return new PathResource(target);
    }

    public void deleteIfExists(Attachment attachment) {
        try {
            Files.deleteIfExists(uploadDir.resolve(attachment.getStoredFilename()).normalize());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "파일 삭제 실패", e);
        }
    }
}
