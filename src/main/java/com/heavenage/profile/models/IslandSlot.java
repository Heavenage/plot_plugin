package com.heavenage.profile.models;

import java.util.UUID;

public class IslandSlot {
    private final int CHUNK_RADUIS = 2;

    private int chunkX, chunkZ; // центр слота
    private volatile UUID owner = null;

    public IslandSlot(){}

    public void setOwner(UUID owner){
        this.owner = owner;
    }

    public void setChunkX(int cx){
        chunkX = cx;
    }

    public void setChunkZ(int cz){
        chunkZ = cz;
    }

    public int getChunkX(){
        return chunkX;
    }

    public int getChunkZ(){
        return chunkZ;
    }

    public UUID getOwner(){
        return owner;
    }

    public boolean containsChunk(int cx, int cz) {
        return cx >= chunkX - CHUNK_RADUIS && cx <= chunkX + CHUNK_RADUIS &&
                cz >= chunkZ - CHUNK_RADUIS && cz <= chunkZ + CHUNK_RADUIS;
    }

    public boolean containsBlock(int x, int z) {
        return x >> 5 >= chunkX - CHUNK_RADUIS && x >> 5 <= chunkX + CHUNK_RADUIS &&
                z >> 5 >= chunkZ - CHUNK_RADUIS && z >> 5 <= chunkZ + CHUNK_RADUIS;
    }
}
