# DownloadPdfs

Java 17 standalone application to download electoral roll PDFs from the ECI URL pattern.

## Compile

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
