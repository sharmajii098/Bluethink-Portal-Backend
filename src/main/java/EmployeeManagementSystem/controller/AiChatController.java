package EmployeeManagementSystem.controller;

import EmployeeManagementSystem.aiservice.ChatService;
import EmployeeManagementSystem.aiservice.DocumentIngestionService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.Objects;

@RestController
@RequestMapping("/api/ai")
public class AiChatController {

    private static final long MAX_POLICY_PDF_BYTES = 10L * 1024 * 1024;
    private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII);

    private final ChatService chatService;
    private final DocumentIngestionService documentIngestionService;

    public AiChatController(ChatService chatService, DocumentIngestionService documentIngestionService) {
        this.chatService = chatService;
        this.documentIngestionService = documentIngestionService;
    }

    @PostMapping("/documents/ingest")
    public ResponseEntity<Integer> ingestPdf() {
        return ResponseEntity.ok(documentIngestionService.ingestPdf());
    }

    @PostMapping(value = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Integer> uploadPolicyPdf(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a PDF file to upload.");
        }
        if (file.getSize() > MAX_POLICY_PDF_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "PDF files must be 10 MB or smaller.");
        }

        byte[] content = file.getBytes();
        if (!hasPdfSignature(content)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file is not a valid PDF.");
        }

        String filename = StringUtils.cleanPath(Objects.requireNonNullElse(file.getOriginalFilename(), "policy.pdf"));
        Resource resource = new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return filename.isBlank() ? "policy.pdf" : filename;
            }
        };
        return ResponseEntity.ok(documentIngestionService.ingestPdf(resource));
    }

    @GetMapping("/chat")
    public ResponseEntity<String> chat(
            @RequestParam(value = "query", required = true) String query
            //   @RequestHeader("userId") String userId
    ) {
        return ResponseEntity.ok(chatService.getResponse(query));
    }

    private boolean hasPdfSignature(byte[] content) {
        if (content.length < PDF_SIGNATURE.length) {
            return false;
        }
        for (int i = 0; i < PDF_SIGNATURE.length; i++) {
            if (content[i] != PDF_SIGNATURE[i]) {
                return false;
            }
        }
        return true;
    }
}