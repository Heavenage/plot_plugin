package com.heavenage.profile.utils;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class UIResourceUtil {
    public static String LoadHtml(String path) {
        try (InputStream in = UIResourceUtil.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new RuntimeException("Resource not found: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load HTML resource", e);
        }
    }
}
