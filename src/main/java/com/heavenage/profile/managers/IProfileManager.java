package com.heavenage.profile.managers;

import com.heavenage.profile.bd.models.ModelProfile;

import java.util.UUID;

public interface IProfileManager {
    ModelProfile LoadProfile(UUID profileUuid);
    void SaveProfile(ModelProfile profile);

    ModelProfile[] GetUseProfiles(UUID userUuid);
}
