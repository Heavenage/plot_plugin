package com.heavenage.profile.models;

import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedChunk;

public class ChunkCachePart {
    public transient GeneratedChunk generatedChunk;
    public SerializableGeneratedChunk serializableChunk;

    public int chunkX;
    public int chunkZ;

    /// Преобразуем сериализованные данные абстрактного чанка в данные конкретного чанка
    public void ensureGeneratedChunk(int cx, int cz){
        if (generatedChunk == null && serializableChunk != null){
            generatedChunk = serializableChunk.toGeneratedChunk(cx, cz);
        }
    }
}
