package com.heavenage.profile.managers;

import com.heavenage.profile.bd.models.ModelProfile;

import java.util.UUID;

public class ProfileManager implements IProfileManager {

    private static ProfileManager _instnace;

    ProfileManager() {

    }

    @Override
    public ModelProfile LoadProfile(UUID profileUuid) {
        return null;
    }

    @Override
    public void SaveProfile(ModelProfile profile) {

    }

    @Override
    public ModelProfile[] GetUseProfiles(UUID userUuid) {
        return null;
//        new ModelProfile[0];
    }
}
