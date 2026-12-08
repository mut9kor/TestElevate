package com.bosch.automation.utilities;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

/**
 * Utility class to read test.properties.
 * <p>
 * The file is parsed ONCE per JVM and shared by every instance, so the many
 * {@code new ApplicationProperties()} call sites (some on hot paths such as self-healing)
 * no longer re-read the classpath resource each time.
 * <p>
 * A JVM system property with the same key wins over the file, e.g.
 * {@code mvn test -DEnable_MCP_Repair=false} - mirroring the environment-variable
 * overrides of the Playwright Properties.ts.
 */
public class ApplicationProperties {

    private static final String RESOURCE = "test.properties";
    private static final Properties SHARED = load();

    private final Properties properties = SHARED;

    private static Properties load() {
        Properties p = new Properties();
        try (InputStream in = ApplicationProperties.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IOException(RESOURCE + " not found on classpath");
            p.load(in);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return p;
    }

    public String readProperty(String keyName) {
        String override = System.getProperty(keyName);
        if (override != null && !override.isEmpty()) return override;
        return properties.getProperty(keyName, "Key not found");
    }

    public void setPropertySaveChanges(String keyName, String value) {
        synchronized (SHARED) {
            properties.setProperty(keyName, value);
            try {
                flush(keyName);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    public void flush(String key) throws IOException {
        try (OutputStream outputstream = new FileOutputStream("./src/main/resources/test.properties")) {
            properties.store(outputstream, "File Updated for key : " + key);
        }
    }
}

