package com.sentry.backend.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sentry.backend.common.CurrentLocale;
import com.sentry.backend.constants.CommonConstants;
import com.sentry.backend.entities.Project;
import com.sentry.backend.entities.SourceMap;
import com.sentry.backend.repository.ProjectRepository;
import com.sentry.backend.repository.SourceMapRepository;
import com.sentry.backend.security.IngestLimits;
import com.sentry.backend.security.Secrets;
import com.sentry.backend.services.sourceMap.SourceMapService;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/upload")
public class SourceMapUploadController {

    private final ProjectRepository projectRepository;
    private final SourceMapRepository sourceMapRepository;
    private final SourceMapService sourceMapService;
    private final IngestLimits limits;
    private final MessageSource messageSource;

    public SourceMapUploadController(ProjectRepository projectRepository, SourceMapRepository sourceMapRepository,SourceMapService sourceMapService, IngestLimits limits, MessageSource messageSource) {
        this.projectRepository = projectRepository;
        this.sourceMapRepository = sourceMapRepository;
        this.sourceMapService = sourceMapService;
        this.limits = limits;
        this.messageSource = messageSource;
    }

    @PostMapping("/projects/{projectId}/sourcemaps")
    public ResponseEntity<Map<String, String>> upload(@PathVariable UUID projectId, @RequestParam String release, @RequestParam String file, @RequestHeader(value = "X-MiniSentry-Upload-Token", required = false) String token,HttpServletRequest request) throws IOException {

        if (!limits.allowIp(request.getRemoteAddr())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("error", messageSource.getMessage("sourcemap.upload.rateLimited", null, CurrentLocale.getCurrentLocale())));
        }

        Project project = projectRepository.findById(projectId).orElse(null);
        
        if (project == null || token == null || !Secrets.constantTimeEquals(project.getTokenHash(), Secrets.sha256Hex(token))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", messageSource.getMessage("sourcemap.upload.unauthorized", null, CurrentLocale.getCurrentLocale())));
        }
        
        if (!CommonConstants.RELEASE_PATTERN.matcher(release).matches() || !CommonConstants.SOURCEMAP_FILE_PATTERN.matcher(file).matches()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", messageSource.getMessage("sourcemap.upload.invalidRequest", null, CurrentLocale.getCurrentLocale())));
        }
        
        if (request.getContentLengthLong() > CommonConstants.MAX_SOURCEMAP_BYTES) {
            return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(Map.of("error", messageSource.getMessage("sourcemap.upload.payloadTooLarge", null, CurrentLocale.getCurrentLocale())));
        }
        
        byte[] body = request.getInputStream().readNBytes(CommonConstants.MAX_SOURCEMAP_BYTES + 1);
        
        if (body.length > CommonConstants.MAX_SOURCEMAP_BYTES) {
            return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(Map.of("error", messageSource.getMessage("sourcemap.upload.payloadTooLarge", null, CurrentLocale.getCurrentLocale())));
        }
        
        String content = new String(body, StandardCharsets.UTF_8);
        
        try {
            sourceMapService.validate(content);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", messageSource.getMessage("sourcemap.upload.invalidSourceMap", null, CurrentLocale.getCurrentLocale())));
        }

        Optional<SourceMap> existing = sourceMapRepository.findByProjectIdAndAppReleaseAndFile(projectId, release, file);
        if (existing.isEmpty() && sourceMapRepository.countByProjectId(projectId) >= CommonConstants.MAX_MAPS_PER_PROJECT) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", messageSource.getMessage("sourcemap.upload.tooManySourceMaps", null, CurrentLocale.getCurrentLocale())));
        }
        if (existing.isPresent()) {
            SourceMap current = existing.get();
            current.replaceContent(content);
            sourceMapRepository.save(current);
        } else {
            sourceMapRepository.save(new SourceMap(null, projectId, release, file, content, Instant.now()));
        }
        sourceMapService.invalidate(projectId, release, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("status", messageSource.getMessage("sourcemap.upload.stored", null, CurrentLocale.getCurrentLocale())));
    }
}
