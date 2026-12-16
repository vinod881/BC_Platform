package com.bcmanager.exports;

import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.common.persistence.CreatedEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/** The Excel file written for one completed month. There is at most one per month; regenerating replaces it. */
@Entity
@Table(name = "month_exports")
public class MonthExport extends CreatedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "collection_id")
    private MonthlyCollection collection;

    private String fileName;

    private String filePath;

    private long sizeBytes;

    private Instant generatedAt;

    public MonthExport() {
    }

    public MonthlyCollection getCollection() {
        return collection;
    }

    public void setCollection(MonthlyCollection collection) {
        this.collection = collection;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public void setSizeBytes(long sizeBytes) {
        this.sizeBytes = sizeBytes;
    }

    public Instant getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(Instant generatedAt) {
        this.generatedAt = generatedAt;
    }
}
