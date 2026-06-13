package com.example.downloadpdfs;

final class DownloadSummary {

    private int totalAttempted;
    private int successfulDownloads;
    private int failedDownloads;

    DownloadSummary() {
    }

    DownloadSummary(int totalAttempted, int successfulDownloads, int failedDownloads) {
        this.totalAttempted = totalAttempted;
        this.successfulDownloads = successfulDownloads;
        this.failedDownloads = failedDownloads;
    }

    void incrementAttempted() {
        totalAttempted++;
    }

    void record(boolean success) {
        if (success) {
            successfulDownloads++;
        } else {
            failedDownloads++;
        }
    }

    int totalAttempted() {
        return totalAttempted;
    }

    int successfulDownloads() {
        return successfulDownloads;
    }

    int failedDownloads() {
        return failedDownloads;
    }
}
