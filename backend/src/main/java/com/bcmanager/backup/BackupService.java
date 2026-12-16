package com.bcmanager.backup;

import com.bcmanager.audit.AuditService;
import com.bcmanager.backup.dto.BackupInfo;
import com.bcmanager.common.exception.BadRequestException;
import com.bcmanager.common.exception.BusinessRuleException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.settings.SettingService;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Creates and restores gzip-compressed mysqldump files using the mysql client tools installed on the server. */
@Service
public class BackupService {

    private static final Logger log = LoggerFactory.getLogger(BackupService.class);
    private static final Pattern NAME = Pattern.compile("bcmanager-\\d{8}-\\d{6}-(auto|manual|prerestore)\\.sql\\.gz");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final BackupProperties props;
    private final SettingService settings;
    private final AuditService audit;
    private final Clock clock;
    private final ReentrantLock lock = new ReentrantLock();

    public BackupService(BackupProperties props, SettingService settings, AuditService audit, Clock clock) {
        this.props = props;
        this.settings = settings;
        this.audit = audit;
        this.clock = clock;
    }

    public BackupInfo create(String kind) {
        if (!lock.tryLock()) {
            throw new BusinessRuleException("A backup or restore is already running. Try again in a minute.");
        }
        try {
            return doCreate(kind);
        } finally {
            lock.unlock();
        }
    }

    private BackupInfo doCreate(String kind) {
        Path dir = directory();
        String name = "bcmanager-" + LocalDateTime.now(clock).format(STAMP) + "-" + kind + ".sql.gz";
        Path target = dir.resolve(name);
        Path temp = dir.resolve(name + ".part");
        List<String> cmd = List.of("mysqldump", "--host=" + props.dbHost(), "--port=" + props.dbPort(),
                "--user=" + props.dbUser(), "--single-transaction", "--routines", "--triggers", "--no-tablespaces",
                "--set-gtid-purged=OFF", "--default-character-set=utf8mb4", props.dbName());
        try {
            Process process = start(cmd);
            Thread errors = drain(process);
            try (InputStream in = process.getInputStream(); OutputStream out = new GZIPOutputStream(Files.newOutputStream(temp))) {
                in.transferTo(out);
            }
            int code = waitFor(process);
            errors.join(2000);
            if (code != 0) {
                throw new IOException("mysqldump exited with code " + code);
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            deleteQuietly(temp);
            log.error("Backup failed", ex);
            throw new BusinessRuleException("The backup could not be created. Check that the database tools are installed and the backup folder is writable.");
        }
        audit.log("BACKUP_CREATED", "Backup", name, kind);
        applyRetention();
        return info(target);
    }

    public List<BackupInfo> list() {
        try (Stream<Path> files = Files.list(directory())) {
            return files.filter(p -> NAME.matcher(p.getFileName().toString()).matches())
                    .map(BackupService::info)
                    .sorted(Comparator.comparing(BackupInfo::createdAt).reversed())
                    .toList();
        } catch (IOException ex) {
            throw new BusinessRuleException("The backup folder could not be read.");
        }
    }

    public Path file(String filename) {
        if (filename == null || !NAME.matcher(filename).matches()) {
            throw new BadRequestException("That is not a valid backup file name.");
        }
        Path path = directory().resolve(filename).normalize();
        if (!path.startsWith(directory()) || !Files.isRegularFile(path)) {
            throw new ResourceNotFoundException("Backup", filename);
        }
        return path;
    }

    public void delete(String filename) {
        Path path = file(filename);
        try {
            Files.delete(path);
        } catch (IOException ex) {
            throw new BusinessRuleException("The backup file could not be deleted.");
        }
        audit.log("BACKUP_DELETED", "Backup", filename, null);
    }

    /** Restores a backup. A fresh backup of the current data is taken first so the restore can be undone. */
    public void restore(String filename) {
        Path source = file(filename);
        if (!lock.tryLock()) {
            throw new BusinessRuleException("A backup or restore is already running. Try again in a minute.");
        }
        try {
            BackupInfo safety = doCreate("prerestore");
            List<String> cmd = List.of("mysql", "--host=" + props.dbHost(), "--port=" + props.dbPort(),
                    "--user=" + props.dbUser(), "--default-character-set=utf8mb4", props.dbName());
            Process process = start(cmd);
            Thread errors = drain(process);
            try (InputStream in = new GZIPInputStream(Files.newInputStream(source)); OutputStream out = process.getOutputStream()) {
                in.transferTo(out);
            }
            int code = waitFor(process);
            errors.join(2000);
            if (code != 0) {
                throw new IOException("mysql exited with code " + code);
            }
            audit.log("BACKUP_RESTORED", "Backup", filename, "safety copy " + safety.filename());
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.error("Restore failed", ex);
            throw new BusinessRuleException("The restore failed. A safety copy of the data from before the restore was kept in the backup list.");
        } finally {
            lock.unlock();
        }
    }

    public void runScheduled() {
        if (!settings.getBoolean(SettingService.BACKUP_AUTO)) {
            return;
        }
        try {
            create("auto");
        } catch (RuntimeException ex) {
            log.error("Scheduled backup failed", ex);
        }
    }

    private void applyRetention() {
        int keep = settings.getInt(SettingService.BACKUP_RETENTION);
        List<BackupInfo> autos = new ArrayList<>(list().stream().filter(b -> "auto".equals(b.kind())).toList());
        for (int i = keep; i < autos.size(); i++) {
            deleteQuietly(directory().resolve(autos.get(i).filename()));
        }
    }

    private Path directory() {
        try {
            Path dir = Path.of(props.directory()).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            return dir;
        } catch (IOException ex) {
            throw new BusinessRuleException("The backup folder could not be created.");
        }
    }

    private Process start(List<String> cmd) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.environment().put("MYSQL_PWD", props.dbPassword());
        return pb.start();
    }

    private static Thread drain(Process process) {
        Thread t = new Thread(() -> {
            try (InputStream err = process.getErrorStream()) {
                String text = new String(err.readAllBytes());
                if (!text.isBlank()) {
                    log.warn("Database tool said: {}", text.strip());
                }
            } catch (IOException ignored) {
                // nothing more to read
            }
        }, "backup-stderr");
        t.setDaemon(true);
        t.start();
        return t;
    }

    private static int waitFor(Process process) throws InterruptedException {
        if (!process.waitFor(30, TimeUnit.MINUTES)) {
            process.destroyForcibly();
            return -1;
        }
        return process.exitValue();
    }

    private static BackupInfo info(Path p) {
        String name = p.getFileName().toString();
        String kind = name.substring(name.lastIndexOf('-') + 1, name.indexOf(".sql.gz"));
        try {
            return new BackupInfo(name, Files.size(p), Files.getLastModifiedTime(p).toInstant(), kind);
        } catch (IOException ex) {
            return new BackupInfo(name, 0, java.time.Instant.EPOCH, kind);
        }
    }

    private static void deleteQuietly(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException ignored) {
            // best effort
        }
    }
}
