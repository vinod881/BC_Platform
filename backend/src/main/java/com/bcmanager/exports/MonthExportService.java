package com.bcmanager.exports;

import com.bcmanager.audit.AuditService;
import com.bcmanager.collection.CollectionRepository;
import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.group.BcGroup;
import com.bcmanager.report.ReportFile;
import com.bcmanager.report.ReportService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes one Excel file per completed month into the exports folder: {@code <folder>/<groupId>-<name>/<yyyy-MM>-<name>.xlsx}.
 * Files are never deleted by the application.
 */
@Service
public class MonthExportService {

    private static final Logger log = LoggerFactory.getLogger(MonthExportService.class);

    private final ExportProperties properties;
    private final MonthExportRepository repository;
    private final CollectionRepository collectionRepository;
    private final ReportService reportService;
    private final AuditService auditService;
    private final Clock clock;

    public MonthExportService(ExportProperties properties, MonthExportRepository repository,
                              CollectionRepository collectionRepository, ReportService reportService,
                              AuditService auditService, Clock clock) {
        this.properties = properties;
        this.repository = repository;
        this.collectionRepository = collectionRepository;
        this.reportService = reportService;
        this.auditService = auditService;
        this.clock = clock;
    }

    /**
     * Builds the workbook for a month and saves it, replacing an earlier file of the same month. A new transaction is
     * used so this also works when called right after the locking transaction has committed.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ExportInfo generate(Long collectionId) {
        MonthlyCollection collection = collectionRepository.findDetailedById(collectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Month", collectionId));
        BcGroup group = collection.getBcGroup();
        YearMonth month = YearMonth.from(collection.getMonthStart());
        ReportFile workbook = reportService.monthWorkbook(collectionId);

        String groupSlug = slug(group.getName());
        String folder = group.getId() + "-" + groupSlug;
        String fileName = month + "-" + groupSlug + ".xlsx";
        Path directory = root().resolve(folder).normalize();
        Path target = directory.resolve(fileName).normalize();
        if (!target.startsWith(root())) {
            throw new BusinessRuleException("The Excel file name is not valid.");
        }
        try {
            Files.createDirectories(directory);
            Path temp = directory.resolve(fileName + ".part");
            Files.write(temp, workbook.content());
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            log.error("Could not write {}", target, ex);
            throw new BusinessRuleException("The Excel file could not be saved. Check that the exports folder is writable.");
        }

        MonthExport export = repository.findByCollectionId(collectionId).orElseGet(MonthExport::new);
        export.setCollection(collection);
        export.setFileName(fileName);
        export.setFilePath(folder + "/" + fileName);
        export.setSizeBytes(workbook.content().length);
        export.setGeneratedAt(clock.instant());
        MonthExport saved = repository.save(export);
        auditService.log("MONTH_EXPORTED", "MonthlyCollection", collectionId, group.getName() + " " + month + " -> " + saved.getFilePath());
        return toInfo(saved);
    }

    @Transactional(readOnly = true)
    public List<ExportInfo> list(Long groupId) {
        return repository.findForGroup(groupId).stream().map(this::toInfo).toList();
    }

    /** The saved file of a month, checked to belong to the BC in the URL and to lie inside the exports folder. */
    @Transactional(readOnly = true)
    public Path file(Long groupId, Long collectionId) {
        MonthExport export = repository.findByCollectionId(collectionId)
                .filter(e -> e.getCollection().getBcGroup().getId().equals(groupId))
                .orElseThrow(() -> new ResourceNotFoundException("Excel file for month", collectionId));
        Path path = root().resolve(export.getFilePath()).normalize();
        if (!path.startsWith(root()) || !Files.isRegularFile(path)) {
            throw new ResourceNotFoundException("Excel file for month", collectionId);
        }
        return path;
    }

    @Transactional(readOnly = true)
    public List<Long> missingCollectionIds() {
        return repository.findLockedCollectionIdsWithoutExport();
    }

    private Path root() {
        return Path.of(properties.directory()).toAbsolutePath().normalize();
    }

    private ExportInfo toInfo(MonthExport e) {
        return new ExportInfo(e.getCollection().getId(), YearMonth.from(e.getCollection().getMonthStart()), e.getFileName(),
                properties.directory().replaceAll("[/\\\\]+$", "") + "/" + e.getFilePath(), e.getSizeBytes(), e.getGeneratedAt());
    }

    /** Lower case letters and digits separated by single dashes, so a BC name is safe in a file name. */
    static String slug(String name) {
        String s = name == null ? "" : name.toLowerCase(Locale.ENGLISH).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (s.length() > 40) {
            s = s.substring(0, 40).replaceAll("-+$", "");
        }
        return s.isEmpty() ? "bc" : s;
    }
}
