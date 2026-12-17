package com.moonligh.contract.persistence.entity;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.ParseStatus;
import com.moonligh.contract.api.enums.SegmentMode;
import java.time.LocalDateTime;

/**
 * 合同文档表实体，对应 `document`。
 */
@Getter
@Setter
public class DocumentEntity {

    /** 主键 */
    private Long id;
    /** 事项ID */
    private Long matterId;
    /** 文档角色 */
    private DocumentRole role;
    /** 文件名 */
    private String fileName;
    /** MIME */
    private String mediaType;
    /** 文件哈希 */
    private String fileSha256;
    /** 规范文本哈希 */
    private String contentSha256;
    /** 规范文本 */
    private String canonicalText;
    /** 原始字节 */
    private byte[] originalBytes;
    /** 原始文件字节数 */
    private Long originalSize;
    /** 解析状态 */
    private ParseStatus parseStatus;
    /** 切分模式 */
    private SegmentMode segmentMode;
    /** 失败码 */
    private String failureCode;
    /** 失败说明 */
    private String failureMessage;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
