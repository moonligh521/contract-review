package com.moonligh.contract.api.document;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.ParseStatus;

import java.time.Instant;

@Getter
@Setter
public class DocumentUpload {
    private Long documentId;
    private Long matterId;
    private DocumentRole role;
    private String fileName;
    private String mediaType;
    private Long size;
    private String contentSha256;
    private ParseStatus parseStatus;
    private Instant createdAt;
}
