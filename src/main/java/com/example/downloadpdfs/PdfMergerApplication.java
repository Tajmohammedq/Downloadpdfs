package com.example.downloadpdfs;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;
import org.apache.pdfbox.multipdf.PDFMergerUtility;

public final class PdfMergerApplication {

    private static final Logger LOGGER = Logger.getLogger(PdfMergerApplication.class.getName());

    private static final String DEFAULT_INPUT_DIRECTORY = "downloads";
    private static final String DEFAULT_OUTPUT_FILE = "merged-electoral-roll.pdf";
    private static final String PDF_EXTENSION = ".pdf";

    private PdfMergerApplication() {
    }

    public static void main(String[] args) {
        Path inputDirectory = args.length > 0 && !args[0].isBlank()
                ? Path.of(args[0]).toAbsolutePath().normalize()
                : Path.of(DEFAULT_INPUT_DIRECTORY).toAbsolutePath().normalize();

        Path outputFile = args.length > 1 && !args[1].isBlank()
                ? Path.of(args[1]).toAbsolutePath().normalize()
                : inputDirectory.resolve(DEFAULT_OUTPUT_FILE).toAbsolutePath().normalize();

        mergePdfs(inputDirectory, outputFile);
    }

    public static void mergePdfs(Path inputDirectory, Path outputFile) {
        try {
            doMergePdfs(inputDirectory, outputFile);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to merge PDF files.", e);
        }
    }

    private static void doMergePdfs(Path inputDirectory, Path outputFile) throws IOException {
        if (!Files.isDirectory(inputDirectory)) {
            throw new IOException("Input directory does not exist: " + inputDirectory);
        }

        List<Path> pdfFiles = findPdfFiles(inputDirectory);
        if (pdfFiles.isEmpty()) {
            throw new IOException("No PDF files found in: " + inputDirectory);
        }

        Files.createDirectories(outputFile.getParent());

        PDFMergerUtility mergerUtility = new PDFMergerUtility();
        mergerUtility.setDestinationFileName(outputFile.toString());

        for (Path pdfFile : pdfFiles) {
            mergerUtility.addSource(new RandomAccessReadBufferedFile(pdfFile.toFile()));
            LOGGER.info(() -> "Queued for merge: " + pdfFile.getFileName());
        }

        mergerUtility.mergeDocuments(null);

        LOGGER.info(() -> "Merged " + pdfFiles.size() + " PDF files into " + outputFile);
        System.out.println("Merged PDF created at: " + outputFile);
    }

    private static List<Path> findPdfFiles(Path inputDirectory) throws IOException {
        try (Stream<Path> stream = Files.list(inputDirectory)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(PDF_EXTENSION))
                    .filter(path -> !path.getFileName().toString().equalsIgnoreCase(DEFAULT_OUTPUT_FILE))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString(), PdfMergerApplication::comparePdfNames))
                    .collect(Collectors.toList());
        }
    }

    private static int comparePdfNames(String left, String right) {
        return extractPartNumber(left) - extractPartNumber(right);
    }

    private static int extractPartNumber(String fileName) {
        int underscoreIndex = fileName.lastIndexOf('_');
        int extensionIndex = fileName.toLowerCase(Locale.ROOT).lastIndexOf(PDF_EXTENSION);
        if (underscoreIndex < 0 || extensionIndex <= underscoreIndex) {
            return Integer.MAX_VALUE;
        }

        try {
            return Integer.parseInt(fileName.substring(underscoreIndex + 1, extensionIndex));
        } catch (NumberFormatException e) {
            return Integer.MAX_VALUE;
        }
    }
}
