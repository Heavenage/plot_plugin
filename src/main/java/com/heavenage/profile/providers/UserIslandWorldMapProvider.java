package com.heavenage.profile.providers;

import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.worldgen.IWorldGen;
import com.hypixel.hytale.server.core.universe.world.worldmap.IWorldMap;
import com.hypixel.hytale.server.core.universe.world.worldmap.WorldMapLoadException;
import com.hypixel.hytale.server.core.universe.world.worldmap.provider.IWorldMapProvider;
import com.hypixel.hytale.server.core.universe.world.worldmap.provider.chunk.ChunkWorldMap;

public class UserIslandWorldMapProvider implements IWorldMapProvider {
    @Override
    public IWorldMap getGenerator(World world) throws WorldMapLoadException {
        IWorldGen generator = world.getChunkStore().getGenerator();
        return (IWorldMap)
                (generator instanceof IWorldMapProvider
                        ? ((IWorldMapProvider)generator).getGenerator(world)
                        : ChunkWorldMap.INSTANCE);

    }
}
