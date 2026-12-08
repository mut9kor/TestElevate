package com.bosch.automation.utilities;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

public class JsonReader  {
    public static String jsonToString(String path) throws IOException {
        // Read JSON file as string
        String content = new String(Files.readAllBytes(Paths.get(path)));
        return content;
    }
}
