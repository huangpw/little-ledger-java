package com.hpwtop.core.file.strategy;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import com.hpwtop.core.config.FileModeEnum;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.exception.HpwtopPreconditions;
import com.hpwtop.modules.plugin.entity.PluginInfoEntity;
import com.hpwtop.modules.space.service.SpaceInfoService;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.ClientConfig;
import com.qcloud.cos.auth.BasicCOSCredentials;
import com.qcloud.cos.auth.COSCredentials;
import com.qcloud.cos.http.HttpProtocol;
import com.qcloud.cos.model.ObjectMetadata;
import com.qcloud.cos.model.PutObjectRequest;
import com.qcloud.cos.region.Region;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Component("cosFileUploadStrategy")
@RequiredArgsConstructor
public class CosFileUploadStrategy implements FileUploadStrategy {

    private final SpaceInfoService spaceInfoService;

    @Value("${hpwtop.file.cos.bucket:}")
    private String bucket;

    @Value("${hpwtop.file.cos.region:}")
    private String region;

    @Value("${hpwtop.file.cos.domain:}")
    private String domain;

    @Value("${hpwtop.file.cos.path-prefix:upload}")
    private String pathPrefix;

    @Value("${hpwtop.file.cos.secret-id:}")
    private String secretId;

    @Value("${hpwtop.file.cos.secret-key:}")
    private String secretKey;

    private volatile COSClient cosClient;

    @Override
    public Object upload(MultipartFile[] files, HttpServletRequest request,
        PluginInfoEntity pluginInfoEntity) {
        HpwtopPreconditions.check(ArrayUtil.isEmpty(files), "上传文件不能为空");
        validateConfig();

        COSClient client = getCosClient();
        String baseUrl = resolveBaseUrl();
        String dateFolder = DateUtil.format(new Date(), DatePattern.PURE_DATE_PATTERN);
        String prefix = normalizePrefix(pathPrefix);
        Integer classifyId = parseClassifyId(request);
        List<String> fileUrls = new ArrayList<>();

        try {
            for (MultipartFile file : files) {
                if (file == null || file.isEmpty()) {
                    continue;
                }
                String originalFilename = StrUtil.blankToDefault(file.getOriginalFilename(), "");
                String ext = getExtensionName(originalFilename);
                String fileId = StrUtil.uuid().replace("-", "");
                String fileName = fileId + ext;
                String objectKey = StrUtil.isNotBlank(prefix)
                    ? prefix + "/" + dateFolder + "/" + fileName
                    : dateFolder + "/" + fileName;

                String contentType = StrUtil.blankToDefault(
                    file.getContentType(), MediaType.APPLICATION_OCTET_STREAM_VALUE);
                ObjectMetadata metadata = new ObjectMetadata();
                metadata.setContentLength(file.getSize());
                metadata.setContentType(contentType);

                try (InputStream inputStream = file.getInputStream()) {
                    PutObjectRequest putObjectRequest = new PutObjectRequest(
                        bucket.trim(),
                        objectKey,
                        inputStream,
                        metadata
                    );
                    client.putObject(putObjectRequest);
                }

                String fileUrl = baseUrl + "/" + objectKey;
                fileUrls.add(fileUrl);
                saveSpaceRecordSafely(fileUrl, objectKey, originalFilename, contentType,
                    file.getSize(), fileId, classifyId);
            }
            HpwtopPreconditions.check(fileUrls.isEmpty(), "上传文件内容为空");
            return fileUrls.size() == 1 ? fileUrls.get(0) : fileUrls;
        } catch (HpwtopException e) {
            throw e;
        } catch (Exception e) {
            log.error("腾讯云 COS 文件上传失败", e);
            throw new HpwtopException("腾讯云 COS 文件上传失败: " + e.getMessage(), e);
        }
    }

    /**
     * 服务端直接上传字节数组至腾讯云 COS（用于远程商品封面图转存），返回可访问 URL。
     */
    public String uploadBytes(byte[] content, String originalFilename, String contentType, String spaceType) {
        HpwtopPreconditions.check(content == null || content.length == 0, "上传文件内容不能为空");
        validateConfig();

        COSClient client = getCosClient();
        String baseUrl = resolveBaseUrl();
        String dateFolder = DateUtil.format(new Date(), DatePattern.PURE_DATE_PATTERN);
        String prefix = normalizePrefix(pathPrefix);
        String safeName = StrUtil.blankToDefault(originalFilename, "cover.jpg");
        String ext = getExtensionName(safeName);
        if (StrUtil.isBlank(ext)) {
            ext = ".jpg";
        }
        String fileId = StrUtil.uuid().replace("-", "");
        String fileName = fileId + ext;
        String objectKey = StrUtil.isNotBlank(prefix)
            ? prefix + "/" + dateFolder + "/" + fileName
            : dateFolder + "/" + fileName;

        String resolvedContentType = StrUtil.blankToDefault(contentType, MediaType.IMAGE_JPEG_VALUE);
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(content.length);
        metadata.setContentType(resolvedContentType);

        try (InputStream inputStream = new ByteArrayInputStream(content)) {
            client.putObject(new PutObjectRequest(bucket.trim(), objectKey, inputStream, metadata));
        } catch (Exception e) {
            log.warn("腾讯云 COS 字节流上传失败: {}", safeName, e);
            throw new HpwtopException("腾讯云 COS 上传失败: " + e.getMessage(), e);
        }

        String fileUrl = baseUrl + "/" + objectKey;
        Integer classifyId = StrUtil.isNotBlank(spaceType)
            ? spaceInfoService.ensureSpaceTypeByName(spaceType)
            : null;
        saveSpaceRecordSafely(fileUrl, objectKey, safeName, resolvedContentType, content.length, fileId, classifyId);
        return fileUrl;
    }

    @Override
    public Map<String, String> getMode(String key) {
        // 服务端中转上传至 COS，前端沿用 multipart 直传 /upload 接口并直接拿到可访问 URL
        return Map.of(
            "mode", FileModeEnum.LOCAL.value(),
            "type", FileModeEnum.COS.type()
        );
    }

    private void saveSpaceRecordSafely(String fileUrl, String objectKey, String originalFilename,
        String contentType, long size, String fileId, Integer classifyId) {
        try {
            spaceInfoService.recordUploadedFile(
                fileUrl, objectKey, originalFilename, contentType, size, fileId, classifyId);
        } catch (Exception e) {
            log.warn("文件已上传至 COS，但写入 space_info 失败: {}", fileUrl, e);
        }
    }

    private Integer parseClassifyId(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String raw = request.getParameter("classifyId");
        Integer classifyId = StrUtil.isNotBlank(raw) ? Convert.toInt(raw, null) : null;
        if (classifyId != null) {
            return classifyId;
        }
        String spaceType = request.getParameter("spaceType");
        if (StrUtil.isNotBlank(spaceType)) {
            return spaceInfoService.ensureSpaceTypeByName(spaceType);
        }
        return null;
    }

    private String resolveBaseUrl() {
        if (StrUtil.isNotBlank(domain)) {
            String trimmed = StrUtil.removeSuffix(domain.trim(), "/");
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                return trimmed;
            }
            return "https://" + trimmed;
        }
        return "https://" + bucket.trim() + ".cos." + region.trim() + ".myqcloud.com";
    }

    private void validateConfig() {
        HpwtopPreconditions.check(StrUtil.isBlank(bucket), "腾讯云 COS 存储桶 bucket 未配置");
        HpwtopPreconditions.check(StrUtil.isBlank(region), "腾讯云 COS 地域 region 未配置");
        HpwtopPreconditions.check(StrUtil.isBlank(secretId), "腾讯云 COS SecretId 未配置");
        HpwtopPreconditions.check(StrUtil.isBlank(secretKey),
            "腾讯云 COS SecretKey 未配置，请在 hpwtop.file.cos.secret-key 或环境变量 COS_SECRET_KEY 中填写");
    }

    private COSClient getCosClient() {
        if (cosClient == null) {
            synchronized (this) {
                if (cosClient == null) {
                    COSCredentials cred = new BasicCOSCredentials(secretId.trim(), secretKey.trim());
                    ClientConfig clientConfig = new ClientConfig(new Region(region.trim()));
                    clientConfig.setHttpProtocol(HttpProtocol.https);
                    cosClient = new COSClient(cred, clientConfig);
                }
            }
        }
        return cosClient;
    }

    private String normalizePrefix(String value) {
        if (StrUtil.isBlank(value)) {
            return "";
        }
        String normalized = StrUtil.removePrefix(value.trim(), "/");
        return StrUtil.removeSuffix(normalized, "/");
    }

    @PreDestroy
    public void destroy() {
        if (cosClient != null) {
            cosClient.shutdown();
        }
    }
}
