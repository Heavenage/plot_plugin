package com.heavenage.profile.models;

import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedBlockChunk;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedBlockStateChunk;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedChunk;
import com.hypixel.hytale.server.core.universe.world.worldgen.GeneratedEntityChunk;

import java.io.Serializable;

public class SerializableGeneratedChunk implements Serializable {
    private static final long serialVersionUID = 1L;

    // Block data
    public int[] blockIds = new int[32 * 320 * 32];
    public int[] rotations = new int[32 * 320 * 32];
    public int[] fillers = new int[32 * 320 * 32];

    // Environment & Tint
    public int[] envs = new int[32 * 320 * 32];
    public int[] tints = new int[32 * 32];

    // Конструктор из GeneratedChunk
    public SerializableGeneratedChunk(GeneratedChunk chunk) {
        GeneratedBlockChunk blockChunk = chunk.getBlockChunk();

        // Копируем блоки
        for (int x = 0; x < 32; x++) {
            for (int z = 0; z < 32; z++) {
                for (int y = 0; y < 320; y++) {
                    var section = blockChunk.getSection(y); // section is null
                    if (section == null) continue;

                    int idx = x * 320 * 32 + z * 320 + y;
                    this.blockIds[idx] = blockChunk.getBlock(x, y, z);
                    this.rotations[idx] = blockChunk.getRotationIndex(x, y, z);
                    this.fillers[idx] = section.getFiller(x, y, z);
                    this.envs[idx] = blockChunk.getEnvironment(x, y, z);
                }
                int envIdx = x * 32 + z;
                this.tints[envIdx] = blockChunk.getTint(x, z);
            }
        }
    }

    // Восстанавливаем GeneratedChunk
    public GeneratedChunk toGeneratedChunk(int chunkX, int chunkZ) {
        GeneratedBlockChunk blockChunk = new GeneratedBlockChunk(ChunkUtil.indexChunk(chunkX, chunkZ), chunkX, chunkZ);

        // Восстанавливаем блоки
        for (int x = 0; x < 32; x++) {
            for (int z = 0; z < 32; z++) {
                blockChunk.setTint(x, z, tints[x * 32 + z]);

                for (int y = 0; y < 320; y++) {
                    int idx = x * 320 * 32 + z * 320 + y;
                    blockChunk.setBlock(x, y, z, blockIds[idx], rotations[idx], fillers[idx]);
                    blockChunk.setEnvironmentColumn(x, z, envs[idx]);
                }
            }
        }

        return new GeneratedChunk(
                blockChunk,
                new GeneratedBlockStateChunk(),
                new GeneratedEntityChunk(),
                GeneratedChunk.makeSections()
        );
    }
}
