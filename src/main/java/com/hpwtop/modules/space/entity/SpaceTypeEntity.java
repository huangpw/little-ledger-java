package com.hpwtop.modules.space.entity;

import com.hpwtop.core.base.BaseEntity;
import com.mybatisflex.annotation.Table;
import com.hpwtop.core.annotation.ColumnDefine;
import lombok.Getter;
import lombok.Setter;

/**
 * 图片空间信息分类
 */
@Getter
@Setter
@Table(value = "space_type", comment = "图片空间信息分类")
public class SpaceTypeEntity extends BaseEntity<SpaceTypeEntity> {
    @ColumnDefine(comment = "类别名称", notNull = true)
    private String name;

    @ColumnDefine(comment = "分类编码", length = 64)
    private String code;

    @ColumnDefine(comment = "父分类ID")
    private Integer parentId;

    @ColumnDefine(comment = "排序序号", defaultValue = "0")
    private Integer orderNum;
}
