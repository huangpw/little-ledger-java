package com.hpwtop.modules.ledger.service;

import com.hpwtop.core.request.PageResult;
import com.hpwtop.modules.ledger.model.entity.LedgerAppReleaseEntity;
import com.hpwtop.modules.ledger.model.form.LedgerAppReleaseForm;
import com.hpwtop.modules.ledger.model.form.LedgerAppReleaseQueryForm;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;

/** 客户端多版本发布管理服务 */
public interface LedgerAppReleaseService {
    Long add(LedgerAppReleaseForm form, Long operatorId);

    void update(LedgerAppReleaseForm form, Long operatorId);

    void delete(List<Long> ids, Long operatorId);

    LedgerAppReleaseEntity info(Long id);

    List<LedgerAppReleaseEntity> list(LedgerAppReleaseQueryForm form);

    PageResult<LedgerAppReleaseEntity> page(LedgerAppReleaseQueryForm form);

    /** 将指定版本设为所属平台当前推荐最新版（自动发布并取消同平台其他最新版标记） */
    void setLatest(Long id, Long operatorId);

    /** 上传打包好的客户端安装包（自动计算大小、格式、SHA-256 并返回下载地址） */
    Map<String, Object> uploadPackage(MultipartFile file, HttpServletRequest request);

    /** 获取每个平台当前已发布的最新版本（供 /download 与 Tauri 检查更新使用） */
    List<LedgerAppReleaseEntity> listPublishedLatestByPlatform();

    /** 根据 ID 获取可下载的已发布版本并累加下载次数 */
    LedgerAppReleaseEntity recordDownload(Long id);
}
