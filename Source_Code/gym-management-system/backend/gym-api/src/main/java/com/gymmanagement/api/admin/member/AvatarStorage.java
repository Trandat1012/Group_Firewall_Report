package com.gymmanagement.api.admin.member;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AvatarStorage {
    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp");

    private final Path directory;
    private final String publicPrefix;

    public AvatarStorage(
            @Value("${member.avatar-directory:./data/member-avatars}") String directory,
            @Value("${member.avatar-public-prefix:/uploads/member-avatars}") String publicPrefix) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        this.publicPrefix = publicPrefix;
    }

    public String save(MultipartFile file, String existingUrl) {
        if (file == null || file.isEmpty()) {
            return existingUrl;
        }
        if (file.getSize() > MAX_SIZE) {
            throw new IllegalArgumentException("Ảnh đại diện không được vượt quá 5 MB.");
        }
        String extension = EXTENSIONS.get(file.getContentType());
        if (extension == null) {
            throw new IllegalArgumentException("Ảnh đại diện chỉ hỗ trợ JPG, PNG hoặc WEBP.");
        }
        try {
            Files.createDirectories(directory);
            String fileName = UUID.randomUUID() + extension;
            Files.copy(file.getInputStream(), directory.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
            return publicPrefix + "/" + fileName;
        } catch (IOException exception) {
            throw new IllegalStateException("Không thể lưu ảnh đại diện.", exception);
        }
    }

    public Path directory() {
        return directory;
    }
}
