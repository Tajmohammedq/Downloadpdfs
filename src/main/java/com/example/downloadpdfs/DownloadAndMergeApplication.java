package com.example.downloadpdfs;

import java.nio.file.Path;
import java.util.logging.Logger;

public final class DownloadAndMergeApplication {

    private static final Logger LOGGER = Logger.getLogger(DownloadAndMergeApplication.class.getName());
    private static final String DEFAULT_MERGED_FILE_NAME = "merged-electoral-roll.pdf";
    private static final String DOWNLOAD_AND_MERGE_DIRECTORY = "D:\\MyFiles\\Kurnool\\Dhone";

    private DownloadAndMergeApplication() {
    }

    public static void main(String[] args) {
        Path outputDirectory = Path.of(DOWNLOAD_AND_MERGE_DIRECTORY).toAbsolutePath().normalize();

        LOGGER.info(() -> "Download and merge directory: " + outputDirectory);

        ElectoralRollPdfDownloader.run(ElectoralRollPdfDownloader.optionsForDirectory(outputDirectory));
        PdfMergerApplication.mergePdfs(outputDirectory, outputDirectory.resolve(DEFAULT_MERGED_FILE_NAME));
    }
}
