package com.heavenage.profile.registries;

import com.heavenage.profile.managers.IslandManager;
import com.heavenage.profile.managers.LazyManager;

public class LazyIslandManagerRegistry {
    private static LazyManager<IslandManager> instance;
    
    public static void setInstance(LazyManager<IslandManager> manager) {
        instance = manager;
    }
    
    public static LazyManager<IslandManager> getInstance() {
        return instance;
    }
}