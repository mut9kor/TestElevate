package com.bosch.automation.utilities;

import java.util.List;

public class PlaywrightExcelReaderTest {

    public static void main(String[] args)
            throws Exception {

        ExcelPlaywrightTestReader reader =
                new ExcelPlaywrightTestReader();

        List<PlaywrightTestModel> testCases =
                reader.read();

        for (PlaywrightTestModel testCase :
                testCases) {

            System.out.println();
            System.out.println(
                    "========================================");

            System.out.println(
                    "Test Case: "
                            + testCase.getTestCaseId());

            System.out.println(
                    "Description: "
                            + testCase.getDescription());

            System.out.println(
                    "\nTEST DATA:");

            testCase.getTestData()
                    .forEach(
                            (key, value) ->
                                    System.out.println(
                                            key + " = " + value));

            System.out.println(
                    "\nACTUAL:");

            testCase.getActualSteps()
                    .forEach(
                            step ->
                                    System.out.println(
                                            step));

            System.out.println(
                    "\nEXPECTED:");

            testCase.getExpectedSteps()
                    .forEach(
                            step ->
                                    System.out.println(
                                            step));
        }
    }
}