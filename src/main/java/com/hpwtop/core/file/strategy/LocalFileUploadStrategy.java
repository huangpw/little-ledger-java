package com.hpwtop.core.file.strategy;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import com.hpwtop.core.config.FileModeEnum;
import com.hpwtop.core.config.LocalFileProperties;
import com.hpwtop.core.exception.HpwtopException;
import com.hpwtop.core.exception.HpwtopPreconditions;
import com.hpwtop.modules.plugin.entity.PluginInfoEntity;
import com.hpwtop.modules.space.service.SpaceInfoService;
import jakarta.servlet.http.HttpServletRequest;
import java.io.File;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Component("localFileUploadStrategy")
@RequiredArgsConstructor
public class LocalFileUploadStrategy implements FileUploadStrategy {

    final private LocalFileProperties localFileProperties;

    final private SpaceInfoService spaceInfoService;

    /**
     * 上传文件
     *
     * @param files 上传的文件
     * @return 文件路径
     */
    @Override
    public Object upload(MultipartFile[] files, HttpServletRequest request,
        PluginInfoEntity pluginInfoEntity) {
        HpwtopPreconditions.check(StrUtil.isEmpty(localFileProperties.getBaseUrl()),
            "filePath 或 baseUrl 未配置");
        try {
            List<String> fileUrls = new ArrayList<>();
            String baseUrl = localFileProperties.getBaseUrl();
            String date = DateUtil.format(new Date(),
                DatePattern.PURE_DATE_PATTERN);
            String absoluteUploadFolder = localFileProperties.getAbsoluteUploadFolder();
            String fullPath = absoluteUploadFolder + "/" + date;
            FileUtil.mkdir(fullPath);
            Integer classifyId = request != null && StrUtil.isNotBlank(request.getParameter("classifyId"))
                ? Convert.toInt(request.getParameter("classifyId"), null)
                : null;
            for (MultipartFile file : files) {
                if (file == null || file.isEmpty()) {
                    continue;
                }
                String originalFilename = Objects.requireNonNullElse(file.getOriginalFilename(), "");
                String fileId = StrUtil.uuid().replaceAll("-", "");
                String fileName = fileId + getExtensionName(originalFilename);
                String relativePath = date + "/" + fileName;
                file.transferTo(new File(fullPath + "/" + fileName));
                String fileUrl = baseUrl + "/" + relativePath;
                fileUrls.add(fileUrl);
                try {
                    spaceInfoService.recordUploadedFile(
                        fileUrl, relativePath, originalFilename, file.getContentType(),
                        file.getSize(), fileId, classifyId);
                } catch (Exception e) {
                    log.warn("本地文件上传成功，但写入 space_info 失败: {}", fileUrl, e);
                }
            }
            if (fileUrls.size() == 1) {
                return fileUrls.get(0);
            }
            return fileUrls;
        } catch (Exception e) {
            throw new HpwtopException("文件上传失败", e);
        }
    }

    /**
     * 文件上传模式
     *
     * @return 上传模式
     */
    public Map<String, String> getMode(String key) {
        return Map.of("mode", FileModeEnum.LOCAL.value(),
            "type", FileModeEnum.LOCAL.type());
    }
}
