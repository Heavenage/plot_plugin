package com.heavenage.plots.registries;

import com.heavenage.plots.managers.IslandManager;
import com.heavenage.plots.managers.LazyManager;

public class LazyIslandManagerRegistry {
    private static LazyManager<IslandManager> instance;
    
    public static void setInstance(LazyManager<IslandManager> manager) {
        instance = manager;
    }
    
    public static LazyManager<IslandManager> getInstance() {
        return instance;
    }
}