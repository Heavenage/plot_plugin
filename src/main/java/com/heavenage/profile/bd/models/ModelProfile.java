package com.heavenage.profile.bd.models;

import java.util.Set;
import java.util.UUID;

public class ModelProfile {
    public UUID ProfileUuid;
    public UUID PlayerOwnerUuid;

    public Set<UUID> SubOwners; // друзья, с которыми можно развиваться на общем Plot'е
    public int MaxOwners = 4;

    public UUID PlotUUID; // ссылка на плот
}
