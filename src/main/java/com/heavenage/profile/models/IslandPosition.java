package com.heavenage.profile.models;

import com.hypixel.hytale.math.vector.Vector3i;

public class IslandPosition {
    public final int chunkX; // центральный чанк по X
    public final int chunkZ; // центральный чанк по Z
    public final int minX, maxX;
    public final int minZ, maxZ;

    private static final int RADIUS = 2; // ISLAND_CHUNK_SIZE
    private static final int BLOCKS_PER_CHUNK = 32;

    public IslandPosition(int centerChunkX, int centerChunkZ) {
        this.chunkX = centerChunkX;
        this.chunkZ = centerChunkZ;
        this.minX = (centerChunkX - RADIUS) * BLOCKS_PER_CHUNK;
        this.maxX = (centerChunkX + RADIUS + 1) * BLOCKS_PER_CHUNK - 1;
        this.minZ = (centerChunkZ - RADIUS) * BLOCKS_PER_CHUNK;
        this.maxZ = (centerChunkZ + RADIUS + 1) * BLOCKS_PER_CHUNK - 1;
    }

    public Vector3i getCenter() {
        return new Vector3i(
                (minX + maxX) / 2,
                64,
                (minZ + maxZ) / 2
        );
    }
}
