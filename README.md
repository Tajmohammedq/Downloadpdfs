# DownloadPdfs

Java 17 standalone application to download electoral roll PDFs from the ECI URL pattern.

## Compile Downloader

```powershell
mkdir out -Force
javac -d out src\main\java\com\example\downloadpdfs\ElectoralRollPdfDownloader.java
```

## Run

Sequential mode:

```powershell
java -cp out com.example.downloadpdfs.ElectoralRollPdfDownloader
```

Custom output directory:

```powershell
java -cp out com.example.downloadpdfs.ElectoralRollPdfDownloader "D:\Downloads\ElectoralRolls"
```

Parallel mode with 10 threads:

```powershell
java -cp out com.example.downloadpdfs.ElectoralRollPdfDownloader "D:\Downloads\ElectoralRolls" --parallel
```

If no output directory is provided, files are saved to the local `downloads` folder.

## Merge PDFs Into One

PDF merging uses Apache PDFBox through Maven.

Build:

```powershell
mvn compile
```

Merge all PDFs from the default `downloads` folder into one file:

```powershell
mvn exec:java "-Dexec.mainClass=com.example.downloadpdfs.PdfMergerApplication"
```

Merge from a custom input folder and custom output file:

```powershell
mvn exec:java "-Dexec.mainClass=com.example.downloadpdfs.PdfMergerApplication" "-Dexec.args=D:\Downloads\ElectoralRolls D:\Downloads\merged.pdf"
```

## Download And Merge In One Step

The combined app now uses a hardcoded folder path from code:

```text
D:\MyFiles\Kurnool\Dhone
```

It downloads PDFs into that folder, creates the folder if needed, and then creates `merged-electoral-roll.pdf` in the same folder.

```powershell
mvn compile
mvn exec:java "-Dexec.mainClass=com.example.downloadpdfs.DownloadAndMergeApplication"
```

To change the folder, update the `DOWNLOAD_AND_MERGE_DIRECTORY` constant in:

`src\main\java\com\example\downloadpdfs\DownloadAndMergeApplication.java`
