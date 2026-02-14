package com.heavenage.profile.models;

import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedChunk;

import java.io.Serializable;

public class ChunkCachePart {
    public transient GeneratedChunk generatedChunk;
    public SerializableGeneratedChunk serializableChunk;

    public int chunkX;
    public int chunkZ;

    public void ensureGeneratedChunk(){
        if (generatedChunk == null && serializableChunk != null){
            generatedChunk = serializableChunk.toGeneratedChunk(chunkX, chunkZ);
        }
    }
}
