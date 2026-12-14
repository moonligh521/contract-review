package com.moonligh.contract.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moonligh.consult.framework.Result;
import com.moonligh.consult.framework.Digests;
import com.moonligh.consult.security.AccountIds;
import com.moonligh.contract.api.document.DocumentDetail;
import com.moonligh.contract.api.document.DocumentUpload;
import com.moonligh.contract.api.enums.DocumentRole;
import com.moonligh.contract.api.enums.EnumCodes;
import com.moonligh.contract.service.DocumentService;
import com.moonligh.contract.service.idempotency.IdempotencyService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/** 合同文档上传与查询的 HTTP 入口。 */
@RestController
@RequestMapping("/api/contract-review")
public class DocumentController extends ControllerSupport {
    private final DocumentService documents;

    public DocumentController(DocumentService documents, IdempotencyService idempotency,
                              ObjectMapper mapper) {
        super(idempotency, mapper);
        this.documents = documents;
    }

    /** upload。 */

    @PostMapping("/matters/documents")
    public Result<DocumentUpload> upload(@RequestParam long matterId,
                                         @RequestParam(defaultValue = "1") int role,
                                         @RequestPart MultipartFile file,
                                         HttpServletRequest request) throws IOException {
        DocumentRole documentRole = EnumCodes.require(DocumentRole.class, role);
        String digest = Digests.sha256Hex(matterId + "|" + role + "|"
                + file.getOriginalFilename() + "|" + Digests.sha256Hex(file.getBytes()));
        return idempotentDigest(request, digest,
                () -> documents.upload(matterId, AccountIds.of(request), documentRole, file));
    }

    /** get。 */

    @GetMapping("/documents")
    public Result<DocumentDetail> get(@RequestParam long documentId,
                                      HttpServletRequest request) {
        return Result.ok(documents.get(documentId, AccountIds.of(request)));
    }
}
