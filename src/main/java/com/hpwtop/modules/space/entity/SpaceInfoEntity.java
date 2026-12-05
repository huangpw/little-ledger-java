package com.hpwtop.modules.space.entity;

import com.hpwtop.core.annotation.ColumnDefine;
import com.hpwtop.core.base.BaseEntity;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Table;
import lombok.Getter;
import lombok.Setter;
import org.dromara.autotable.annotation.Ignore;
import org.dromara.autotable.annotation.Index;

/**
 * 文件空间信息（同时支撑壁纸灵感库）
 */
@Getter
@Setter
@Table(value = "space_info", comment = "文件空间信息")
public class SpaceInfoEntity extends BaseEntity<SpaceInfoEntity> {
    @ColumnDefine(comment = "地址", notNull = true)
    private String url;

    @ColumnDefine(comment = "类型", notNull = true)
    private String type;

    @ColumnDefine(comment = "分类ID")
    private Integer classifyId;

    @Index()
    @ColumnDefine(comment = "文件id")
    private String fileId;

    @ColumnDefine(comment = "文件名")
    private String name;

    @ColumnDefine(comment = "图片/文件标题", length = 128)
    private String title;

    @ColumnDefine(comment = "文件大小")
    private Integer size;

    @ColumnDefine(comment = "文档版本", defaultValue = "1")
    private Long version;

    @ColumnDefine(comment = "文件位置")
    private String filePath;

    @ColumnDefine(comment = "排序序号", defaultValue = "0")
    private Integer orderNum;

    @ColumnDefine(comment = "备注说明", length = 255)
    private String remark;

    @Ignore
    @Column(ignore = true)
    private String key;

    @Ignore
    @Column(ignore = true)
    private String classifyName;

    public void setFilePath(String filePath) {
        this.filePath = filePath;
        this.key = filePath;
    }

    public void setKey(String key) {
        this.key = key;
        this.filePath = key;
    }
}
