package com.bosch.automation.utilities;
import org.apache.poi.ss.usermodel.*;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.Path;

public class ExcelFeatureImporter {

    private static final String EXCEL =
            "src/main/resources/TestCases/TestCases.xlsx";



    private Path generatedFeature;


    public Path getGeneratedFeature() {
        return generatedFeature;
    }

    public Path generateFeatures() throws Exception {
        ApplicationProperties properties = new ApplicationProperties();
        String featureName = properties.readProperty("Imported_Excel_FileName");

        generatedFeature = Paths.get(
                "src/test/resources/features/web",
                featureName + ".feature");
        //generatedFeature=Paths.get(FEATURE);
        try (FileInputStream fis = new FileInputStream(EXCEL);
             Workbook workbook = WorkbookFactory.create(fis);
             BufferedWriter writer = Files.newBufferedWriter(generatedFeature)) {

            Sheet sheet = workbook.getSheetAt(0);

            for (Row row : sheet) {

                Cell cell = row.getCell(0);

                if (cell == null)
                    continue;

                String line = cell.toString().trim();

                if (!line.isEmpty()) {
                    writer.write(line);
                    writer.newLine();
                }
            }
        }

        return  generatedFeature;
    }
}