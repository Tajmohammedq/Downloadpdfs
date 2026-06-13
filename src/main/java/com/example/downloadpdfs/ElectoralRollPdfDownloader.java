package com.example.downloadpdfs;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ElectoralRollPdfDownloader {

    private static final Logger LOGGER = Logger.getLogger(ElectoralRollPdfDownloader.class.getName());

    private static final String URL_TEMPLATE =
            "https://www.eci.gov.in/sir/f1/S01/data/OLDSIRROLL/S01/181/S01_181_%d.pdf";
    private static final String FILE_NAME_TEMPLATE = "S01_150_%d.pdf";
    private static final String USER_AGENT = "curl/8.9.1";

    private static final int START_PART = 1;
    private static final int END_PART = 186;
    private static final int THREAD_COUNT = 10;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(60);

    private static final String DEFAULT_OUTPUT_DIRECTORY = "D:\\MyFiles\\Kurnool\\Dhone";
    private static final String PDF_CONTENT_TYPE = "application/pdf";

    private ElectoralRollPdfDownloader() {
    }

    public static void main(String[] args) {

        ApplicationOptions options = parseArguments(args);
        Path outputDirectory = options.outputDirectory();
        boolean multithreaded = options.multithreaded();
        LOGGER.log(Level.SEVERE,"File location ="+ DEFAULT_OUTPUT_DIRECTORY);
        LOGGER.log(Level.SEVERE,"Output directory ="+ outputDirectory);

        try {
            createDirectoryIfNeeded(outputDirectory);
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Unable to create output directory: " + outputDirectory, e);
            return;
        }

        HttpClient httpClient = createHttpClient();

        DownloadSummary summary = options.singlePart().isPresent()
                ? downloadSinglePart(httpClient, outputDirectory, options.singlePart().get(), options.cookieHeader())
                : multithreaded
                ? downloadAllWithExecutor(httpClient, outputDirectory, options.cookieHeader())
                : downloadAllSequentially(httpClient, outputDirectory, options.cookieHeader());

        printSummary(summary);
    }

    private static HttpClient createHttpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(REQUEST_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .version(HttpClient.Version.HTTP_1_1)
                .build();
    }

    private static ApplicationOptions parseArguments(String[] args) {
        Path outputDirectory = Path.of(DEFAULT_OUTPUT_DIRECTORY).toAbsolutePath().normalize();
        boolean multithreaded = false;
        Integer singlePart = null;
        String cookieHeader = null;

        for (int index = 0; index < args.length; index++) {
            String arg = args[index];
            if ("--parallel".equalsIgnoreCase(arg)) {
                multithreaded = true;
            } else if ("--part".equalsIgnoreCase(arg) && index + 1 < args.length) {
                index++;
                singlePart = parsePartNumber(args[index]);
            } else if ("--cookie".equalsIgnoreCase(arg) && index + 1 < args.length) {
                index++;
                cookieHeader = args[index];
            } else if (!arg.isBlank()) {
                outputDirectory = Path.of(arg).toAbsolutePath().normalize();
            }
        }

        return new ApplicationOptions(
                outputDirectory,
                multithreaded,
                Optional.ofNullable(singlePart),
                Optional.ofNullable(cookieHeader).filter(value -> !value.isBlank()));
    }

    private static int parsePartNumber(String value) {
        int part = Integer.parseInt(value);
        if (part < START_PART || part > END_PART) {
            throw new IllegalArgumentException("Part must be between " + START_PART + " and " + END_PART + ".");
        }
        return part;
    }

    private static void createDirectoryIfNeeded(Path outputDirectory) throws IOException {
        Files.createDirectories(outputDirectory);
        LOGGER.info(() -> "Download directory Available: " + outputDirectory);
    }

    private static DownloadSummary downloadAllSequentially(
            HttpClient httpClient,
            Path outputDirectory,
            Optional<String> cookieHeader) {
        DownloadSummary summary = new DownloadSummary();

        for (int part = START_PART; part <= END_PART; part++) {
            summary.incrementAttempted();
            DownloadResult result = downloadSinglePdf(httpClient, outputDirectory, part, cookieHeader);
            summary.record(result);
        }

        return summary;
    }

    private static DownloadSummary downloadAllWithExecutor(
            HttpClient httpClient,
            Path outputDirectory,
            Optional<String> cookieHeader) {
        AtomicInteger attempted = new AtomicInteger();
        AtomicInteger successful = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        ExecutorService executorService = Executors.newFixedThreadPool(THREAD_COUNT);
        List<Future<DownloadResult>> futures = new ArrayList<>();

        try {
            for (int part = START_PART; part <= END_PART; part++) {
                final int currentPart = part;
                attempted.incrementAndGet();
                futures.add(executorService.submit(new Callable<>() {
                    @Override
                    public DownloadResult call() {
                        return downloadSinglePdf(httpClient, outputDirectory, currentPart, cookieHeader);
                    }
                }));
            }

            for (Future<DownloadResult> future : futures) {
                try {
                    DownloadResult result = future.get();
                    if (result.success()) {
                        successful.incrementAndGet();
                    } else {
                        failed.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    failed.incrementAndGet();
                    LOGGER.log(Level.SEVERE, "Parallel download interrupted while waiting for completion.", e);
                } catch (ExecutionException e) {
                    failed.incrementAndGet();
                    LOGGER.log(Level.SEVERE, "Unexpected failure in parallel download task.", e.getCause());
                }
            }
        } finally {
            shutdownExecutor(executorService);
        }

        return new DownloadSummary(attempted.get(), successful.get(), failed.get());
    }

    private static DownloadSummary downloadSinglePart(
            HttpClient httpClient,
            Path outputDirectory,
            int part,
            Optional<String> cookieHeader) {
        DownloadSummary summary = new DownloadSummary();
        summary.incrementAttempted();
        summary.record(downloadSinglePdf(httpClient, outputDirectory, part, cookieHeader));
        return summary;
    }

    private static void shutdownExecutor(ExecutorService executorService) {
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(30, TimeUnit.SECONDS)) {
                List<Runnable> droppedTasks = executorService.shutdownNow();
                LOGGER.warning(() -> "Executor did not terminate cleanly. Cancelled tasks: " + droppedTasks.size());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            List<Runnable> droppedTasks = executorService.shutdownNow();
            LOGGER.log(Level.WARNING,
                    "Interrupted while shutting down executor. Cancelled tasks: " + droppedTasks.size(), e);
        }
    }

    private static DownloadResult downloadSinglePdf(
            HttpClient httpClient,
            Path outputDirectory,
            int part,
            Optional<String> cookieHeader) {
        String fileName = FILE_NAME_TEMPLATE.formatted(part);
        String fileUrl = URL_TEMPLATE.formatted(part);
        Path targetFile = outputDirectory.resolve(fileName);

        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(fileUrl))
                .timeout(REQUEST_TIMEOUT)
                .header("User-Agent", USER_AGENT)
                .GET();

        cookieHeader.ifPresent(value -> requestBuilder.header("Cookie", value));

        HttpRequest request = requestBuilder.build();

        try {
            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            int statusCode = response.statusCode();

            if (statusCode != 200) {
                LOGGER.warning(() -> "Failed to download part " + part + ". HTTP status: " + statusCode
                        + ", URL: " + fileUrl);
                return DownloadResult.failure(part);
            }

            if (!isPdfContentType(response.headers())) {
                LOGGER.warning(() -> "Skipped part " + part + " because Content-Type was not PDF. URL: " + fileUrl
                        + ", Content-Type: " + response.headers().firstValue("Content-Type").orElse("missing"));
                return DownloadResult.failure(part);
            }

            try (InputStream inputStream = response.body()) {
                Files.copy(inputStream, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }

            LOGGER.info(() -> "Downloaded part " + part + " successfully to " + targetFile);
            return DownloadResult.success(part);
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "I/O error while downloading part " + part + " from " + fileUrl, e);
            return DownloadResult.failure(part);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOGGER.log(Level.SEVERE, "Download interrupted for part " + part + " from " + fileUrl, e);
            return DownloadResult.failure(part);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Unexpected error while downloading part " + part + " from " + fileUrl, e);
            return DownloadResult.failure(part);
        }
    }

    private static boolean isPdfContentType(HttpHeaders headers) {
        Optional<String> contentType = headers.firstValue("Content-Type");
        return contentType
                .map(String::toLowerCase)
                .map(value -> value.contains(PDF_CONTENT_TYPE))
                .orElse(false);
    }

    private static void printSummary(DownloadSummary summary) {
        LOGGER.info("Download run completed.");
        System.out.println("Total Attempted: " + summary.totalAttempted());
        System.out.println("Successful: " + summary.successfulDownloads());
        System.out.println("Failed: " + summary.failedDownloads());
    }

    private record DownloadResult(int part, boolean success) {
        private static DownloadResult success(int part) {
            return new DownloadResult(part, true);
        }

        private static DownloadResult failure(int part) {
            return new DownloadResult(part, false);
        }
    }

    private record ApplicationOptions(
            Path outputDirectory,
            boolean multithreaded,
            Optional<Integer> singlePart,
            Optional<String> cookieHeader) {
    }

    private static final class DownloadSummary {
        private int totalAttempted;
        private int successfulDownloads;
        private int failedDownloads;

        private DownloadSummary() {
        }

        private DownloadSummary(int totalAttempted, int successfulDownloads, int failedDownloads) {
            this.totalAttempted = totalAttempted;
            this.successfulDownloads = successfulDownloads;
            this.failedDownloads = failedDownloads;
        }

        private void incrementAttempted() {
            totalAttempted++;
        }

        private void record(DownloadResult result) {
            if (result.success()) {
                successfulDownloads++;
            } else {
                failedDownloads++;
            }
        }

        private int totalAttempted() {
            return totalAttempted;
        }

        private int successfulDownloads() {
            return successfulDownloads;
        }

        private int failedDownloads() {
            return failedDownloads;
        }
    }
}
