package com.example.resumerag.controller;

import com.example.resumerag.dto.ChatRequest;
import com.example.resumerag.dto.ChatResponse;
import com.example.resumerag.dto.UploadResponse;
import com.example.resumerag.service.RagQueryService;
import com.example.resumerag.service.ResumeIngestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@RestController
@RequestMapping("/api")
public class ResumeController {

    private final ResumeIngestService ingestService;
    private final RagQueryService ragQueryService;

    public ResumeController(ResumeIngestService ingestService, RagQueryService ragQueryService) {
        this.ingestService = ingestService;
        this.ragQueryService = ragQueryService;
    }

    @PostMapping(value = "/resumes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UploadResponse upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("candidateName") String candidateName,
            @RequestParam("candidatePhone") String candidatePhone,
            @RequestParam(value = "resumeName", required = false) String resumeName
    ) throws Exception {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请上传 Markdown 简历文件");
        }
        String original = file.getOriginalFilename();
        if (original == null || !original.toLowerCase(Locale.ROOT).endsWith(".md")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "仅支持 .md 文件");
        }
        if (!StringUtils.hasText(candidateName)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "候选人姓名不能为空");
        }
        if (!StringUtils.hasText(candidatePhone)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "候选人手机号不能为空");
        }

        String resolvedName = StringUtils.hasText(resumeName)
                ? resumeName.strip()
                : stripMdExtension(original);

        String markdown = new String(file.getBytes(), StandardCharsets.UTF_8);
        int chunks = ingestService.ingest(resolvedName, candidateName.strip(), candidatePhone.strip(), markdown);
        return new UploadResponse(resolvedName, chunks, "已写入向量库");
    }

    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody @Valid ChatRequest request) {
        String answer = ragQueryService.answer(request.question(), request.candidatePhone().strip());
        return new ChatResponse(answer);
    }

    private static String stripMdExtension(String filename) {
        String base = filename;
        int slash = Math.max(base.lastIndexOf('/'), base.lastIndexOf('\\'));
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        if (base.toLowerCase(Locale.ROOT).endsWith(".md")) {
            return base.substring(0, base.length() - 3);
        }
        return base;
    }
}
