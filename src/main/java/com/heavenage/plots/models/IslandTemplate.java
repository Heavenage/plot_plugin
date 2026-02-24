package com.heavenage.plots.models;

public class IslandTemplate {
    public final Integer id;
    public final String prefabPath;
    public final String previewTexture;

    public IslandTemplate(Integer id, String prefabPath, String previewTexture) {
        this.id = id;
        this.prefabPath = prefabPath;
        this.previewTexture = previewTexture;
    }
}
