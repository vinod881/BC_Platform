package com.bcmanager.exports;

import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.file.Path;
import java.util.List;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Monthly Excel files")
public class ExportController {

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final MonthExportService service;

    public ExportController(MonthExportService service) {
        this.service = service;
    }

    @GetMapping("/groups/{groupId}/exports")
    public List<ExportInfo> list(@PathVariable Long groupId) {
        return service.list(groupId);
    }

    @GetMapping("/groups/{groupId}/exports/{collectionId}/download")
    public ResponseEntity<Resource> download(@PathVariable Long groupId, @PathVariable Long collectionId) {
        Path path = service.file(groupId, collectionId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(XLSX))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(path.getFileName().toString()).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(new FileSystemResource(path));
    }

    /** Writes (or rewrites) the Excel file of a month right now. */
    @PostMapping("/collections/{collectionId}/export")
    public ExportInfo create(@PathVariable Long collectionId) {
        return service.generate(collectionId);
    }
}
