package com.hpwtop.core.file;

import static com.hpwtop.core.plugin.consts.PluginConsts.uploadHook;

import cn.hutool.core.util.ObjUtil;
import com.hpwtop.core.config.FileModeEnum;
import com.hpwtop.core.exception.HpwtopPreconditions;
import com.hpwtop.core.file.strategy.FileUploadStrategy;
import com.hpwtop.core.plugin.service.HpwtopPluginService;
import com.hpwtop.modules.plugin.entity.PluginInfoEntity;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Component
@RequiredArgsConstructor
public class FileUploadStrategyFactory {

	final private ApplicationContext applicationContext;

	final private HpwtopPluginService hpwtopPluginService;

	@Value("${hpwtop.file.mode:cos}")
	private String fileMode;

	private FileUploadStrategy getStrategy(PluginInfoEntity pluginInfoEntity) {
		if (ObjUtil.isNotEmpty(pluginInfoEntity)) {
			return applicationContext.getBean("cloudFileUploadStrategy", FileUploadStrategy.class);
		}
		if (FileModeEnum.LOCAL.value().equalsIgnoreCase(fileMode)) {
			return applicationContext.getBean("localFileUploadStrategy", FileUploadStrategy.class);
		}
		return applicationContext.getBean("cosFileUploadStrategy", FileUploadStrategy.class);
	}

	public Object upload(MultipartFile[] files, HttpServletRequest request) {
		PluginInfoEntity pluginInfoEntity = hpwtopPluginService.getPluginInfoEntityByHook(uploadHook);
		try {
			return getStrategy(pluginInfoEntity).upload(files, request, pluginInfoEntity);
		} catch (IOException e) {
			log.error("上传文件失败", e);
			HpwtopPreconditions.alwaysThrow("上传文件失败 {}", e.getMessage());
		}
		return null;
	}

	public Object getMode() {
		PluginInfoEntity pluginInfoEntity = hpwtopPluginService.getPluginInfoEntityByHook(uploadHook);
		String key = null;
		if (ObjUtil.isNotEmpty(pluginInfoEntity)) {
			key = pluginInfoEntity.getKey();
		}
		return getStrategy(pluginInfoEntity).getMode(key);
	}
}
