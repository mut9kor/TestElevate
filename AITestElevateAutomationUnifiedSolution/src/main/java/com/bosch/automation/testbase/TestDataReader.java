package com.bosch.automation.testbase;

import com.bosch.automation.utilities.ApplicationProperties;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.testng.Assert;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Utility class to read test data from excel sheet **/
public class TestDataReader {
    public static ApplicationProperties properties = new ApplicationProperties();

    public Map<String,String> getTestData(String tcId, String sheetName,String testDataPath,String testDataSheetName) throws IOException {

             Map<String, String> rowMap = new HashMap<>();
             String[] columnNames = null;
             boolean result=false;
             int count = 0;
             int columnNameCounter=0; // counter to collect all column names
//             int cellCount=0;  // this counter is used to read data for the test case

        FileInputStream input = new FileInputStream(testDataPath+testDataSheetName);
            XSSFWorkbook wb = new XSSFWorkbook(input);
            Sheet excelSheet = wb.getSheet(sheetName);

        for (Row row : excelSheet) {
                if (count == 0) {
                    int columnCount = row.getLastCellNum() - row.getFirstCellNum();
                    columnNames = new String[columnCount];
                    for (Cell cell : row) {
                        columnNames[columnNameCounter] = cell.toString();
                        columnNameCounter++;
                    }
                    count++;
                } else {
                    for (Cell cell : row) {
                        if(tcId.equals(row.getCell(0).getStringCellValue()))
                        {
                            if(cell.getCellType()!= CellType.BLANK){
                                if(cell.getCellType()==CellType.STRING)
                                rowMap.put(columnNames[cell.getColumnIndex()], cell.toString());
                                else if(cell.getCellType()==CellType.NUMERIC)
                                    rowMap.put(columnNames[cell.getColumnIndex()], Integer.toString((int) cell.getNumericCellValue()));
                                else
                                    Assert.fail("Data provided in excel is not in correct format");
                            }
                            result = true;
                        }
                    }
                    count++;
                }
            if(result)
            {
                break;
            }
        }
        Assert.assertTrue(result,"Test case ID :"+ tcId + " not found in excel sheet ");
        return rowMap;
    }

    public Map<String,String> getTestData(String tcId, String sheetName1,String sheetName2,String sheetName3,String testDataPath,String testDataSheetName) throws IOException {

        Map<String, String> rowMap = new HashMap<>();
        String[] columnNames = null;
        boolean result=false;
        int count = 0;
        int columnNameCounter=0; // counter to collect all column names
//             int cellCount=0;  // this counter is used to read data for the test case

        FileInputStream input = new FileInputStream(testDataPath+testDataSheetName);
        XSSFWorkbook wb = new XSSFWorkbook(input);
       Sheet excelSheet1 = wb.getSheet(sheetName1);
        Sheet excelSheet2 = wb.getSheet(sheetName2);
        Sheet excelSheet3 = wb.getSheet(sheetName3);
        for (Row row : excelSheet1) {
            if (count == 0) {
                int columnCount = row.getLastCellNum() - row.getFirstCellNum();
                columnNames = new String[columnCount];
                for (Cell cell : row) {
                    columnNames[columnNameCounter] = cell.toString();
                    columnNameCounter++;
                }
                count++;
            } else {
                for (Cell cell : row) {
                    if(tcId.equals(row.getCell(0).getStringCellValue()))
                    {
                        if(cell.getCellType()!= CellType.BLANK){
                            if(cell.getCellType()==CellType.STRING)
                                rowMap.put(columnNames[cell.getColumnIndex()], cell.toString());
                            else if(cell.getCellType()==CellType.NUMERIC)
                                rowMap.put(columnNames[cell.getColumnIndex()], Integer.toString((int) cell.getNumericCellValue()));
                            else
                                Assert.fail("Data provided in excel is not in correct format");
                        }
                        result = true;
                    }
                }
                count++;
            }
            if(result)
            {
                break;
            }
        }
        for (Row row : excelSheet2) {
            if (count == 0) {
                int columnCount = row.getLastCellNum() - row.getFirstCellNum();
                columnNames = new String[columnCount];
                for (Cell cell : row) {
                    columnNames[columnNameCounter] = cell.toString();
                    columnNameCounter++;
                }
                count++;
            } else {
                for (Cell cell : row) {
                    if(tcId.equals(row.getCell(0).getStringCellValue()))
                    {
                        if(cell.getCellType()!= CellType.BLANK){
                            if(cell.getCellType()==CellType.STRING)
                                rowMap.put(columnNames[cell.getColumnIndex()], cell.toString());
                            else if(cell.getCellType()==CellType.NUMERIC)
                                rowMap.put(columnNames[cell.getColumnIndex()], Integer.toString((int) cell.getNumericCellValue()));
                            else
                                Assert.fail("Data provided in excel is not in correct format");
                        }
                        result = true;
                    }
                }
                count++;
            }
            if(result)
            {
                break;
            }
        }
        for (Row row : excelSheet3) {
            if (count == 0) {
                int columnCount = row.getLastCellNum() - row.getFirstCellNum();
                columnNames = new String[columnCount];
                for (Cell cell : row) {
                    columnNames[columnNameCounter] = cell.toString();
                    columnNameCounter++;
                }
                count++;
            } else {
                for (Cell cell : row) {
                    if(tcId.equals(row.getCell(0).getStringCellValue()))
                    {
                        if(cell.getCellType()!= CellType.BLANK){
                            if(cell.getCellType()==CellType.STRING)
                                rowMap.put(columnNames[cell.getColumnIndex()], cell.toString());
                            else if(cell.getCellType()==CellType.NUMERIC)
                                rowMap.put(columnNames[cell.getColumnIndex()], Integer.toString((int) cell.getNumericCellValue()));
                            else
                                Assert.fail("Data provided in excel is not in correct format");
                        }
                        result = true;
                    }
                }
                count++;
            }
            if(result)
            {
                break;
            }
        }
        Assert.assertTrue(result,"Test case ID :"+ tcId + " not found in excel sheet ");
        return rowMap;
    }

    public List<String> getColumnValues(String filePath, String sheetName, String columnName) {
        List<String> columnValues = new ArrayList<>();

        try (FileInputStream fis = new FileInputStream(new File(filePath));
             Workbook workbook = new XSSFWorkbook(fis)) {

            Sheet sheet = workbook.getSheet(sheetName);
            if (sheet == null) {
                throw new IllegalArgumentException("Sheet '" + sheetName + "' not found.");
            }

            // Get column index from header
            Row headerRow = sheet.getRow(0);
            int columnIndex = -1;
            for (Cell cell : headerRow) {
                if (cell.getStringCellValue().trim().equalsIgnoreCase(columnName.trim())) {
                    columnIndex = cell.getColumnIndex();
                    break;
                }
            }

            if (columnIndex == -1) {
                throw new IllegalArgumentException("Column '" + columnName + "' not found in sheet '" + sheetName + "'");
            }

            // Read values, skip blanks
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row != null) {
                    Cell cell = row.getCell(columnIndex);
                    if (cell != null) {
                        String value = cell.toString().trim();
                        if (!value.isEmpty()) {
                            columnValues.add(value);
                        }
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return columnValues;
    }



}