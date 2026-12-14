package com.moonligh.contract.api.document;

import lombok.Getter;
import lombok.Setter;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.ParseStatus;
import com.moonligh.contract.api.enums.SegmentMode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class DocumentDetail {
    private Long documentId;
    private Long matterId;
    private DocumentRole role;
    private String fileName;
    private String contentSha256;
    private ParseStatus parseStatus;
    private SegmentMode segmentMode;
    private Integer clauseCount;
    private Integer sourceUnitCount;
    private Integer includedSourceUnitCount;
    private List<SourceAnchorDto> sourceAnchors = new ArrayList<>();
    private List<ExcludedPart> excludedParts = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
    private SafeError error;
    private Instant updatedAt;
}
