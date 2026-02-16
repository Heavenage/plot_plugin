package com.heavenage.profile.managers;

import com.heavenage.profile.models.IslandSlot;
import com.heavenage.profile.utils.ObjectPool;

public class IslandObjectPool extends ObjectPool<IslandSlot> {
    private final int CHUNK_OFFSET = 8;
    private int nextIndex = 1; // Счётчик выданных слотов, начинаем с 1, т.к. чанк (0, 0) системный/спавнпоинт?

    public IslandObjectPool(int startPoolSize) {
        for (int i = 0; i < startPoolSize; i++) {
            create();
        }
    }

    @Override
    protected IslandSlot create() {
        // Вычисляем позицию в сетке
        int gridSide = (int) Math.ceil(Math.sqrt(nextIndex + 1));
        int gridX = nextIndex % gridSide;
        int gridZ = nextIndex / gridSide;

        // Центрируем сетку относительно (0, 0)
        int chunkX = (gridX - gridSide / 2) * CHUNK_OFFSET;
        int chunkZ = (gridZ - gridSide / 2) * CHUNK_OFFSET;

        var instance = new IslandSlot();
        instance.setChunkX(chunkX);
        instance.setChunkZ(chunkZ);

        nextIndex++;
        return instance;
    }
}
