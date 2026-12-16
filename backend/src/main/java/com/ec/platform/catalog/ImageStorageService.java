package com.ec.platform.catalog;

import com.ec.platform.common.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class ImageStorageService {

    private static final long MAX_SIZE = 2L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp");

    private final Path uploadDir;

    public ImageStorageService(@Value("${ec.upload-dir:./uploads}") String uploadDir) {
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的图片");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException("图片大小不能超过 2MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new BusinessException("图片格式仅支持 JPG、PNG、WebP");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String extension = dot >= 0 ? original.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BusinessException("图片扩展名仅支持 jpg、jpeg、png、webp");
        }
        try {
            byte[] bytes = file.getBytes();
            validateImageContent(bytes, extension, contentType);
            Files.createDirectories(uploadDir);
            String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
            Path target = uploadDir.resolve(filename).normalize();
            if (!target.startsWith(uploadDir)) {
                throw new BusinessException("图片文件名不合法");
            }
            Files.write(target, bytes);
            return "/uploads/" + filename;
        } catch (IOException ex) {
            throw new BusinessException("图片保存失败，请重试");
        }
    }

    private void validateImageContent(byte[] bytes, String extension, String contentType) throws IOException {
        boolean isWebp = "webp".equals(extension) || "image/webp".equalsIgnoreCase(contentType);
        if (isWebp) {
            if (!hasWebpMagic(bytes)) {
                throw new BusinessException("图片文件内容无效，请上传真实 WebP 图片");
            }
            return;
        }
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
        if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
            throw new BusinessException("图片文件内容无效，请上传真实图片");
        }
    }

    private boolean hasWebpMagic(byte[] bytes) {
        return bytes != null
                && bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
    }

    public Path getUploadDir() {
        return uploadDir;
    }
}
