package com.heavenage.profile.serializers;

import com.heavenage.profile.models.ChunkCachePart;
import com.heavenage.profile.models.SerializableGeneratedChunk;

import java.io.*;
import java.util.Base64;

public class ChunkSerializer {

    // Сериализация в Base64
    public static String serializeToBase64(SerializableGeneratedChunk chunk) throws IOException {
        if (chunk == null) {
            throw new IllegalArgumentException("Chunk cannot be null");
        }

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(chunk);
            byte[] bytes = baos.toByteArray();
            return Base64.getEncoder().encodeToString(bytes);
        }
    }

    // Десериализация из Base64
    public static SerializableGeneratedChunk deserializeFromBase64(String base64) throws IOException, ClassNotFoundException {
        if (base64 == null || base64.isEmpty()) {
            throw new IllegalArgumentException("Base64 cannot be null or empty");
        }

        byte[] bytes = Base64.getDecoder().decode(base64);
        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
             ObjectInputStream ois = new ObjectInputStream(bais)) {
            return (SerializableGeneratedChunk) ois.readObject();
        }
    }
}
