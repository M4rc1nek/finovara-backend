package com.finovara.authservice.util.profile;

import lombok.experimental.UtilityClass;

@UtilityClass
public class ProfileImageUrlBuilder {

    public static String buildProfileImageUrl(String profileImagePath) {
        if (profileImagePath == null) {
            return null;
        }

        if (profileImagePath.startsWith("http://") || profileImagePath.startsWith("https://")) {
            return profileImagePath;
        }

        int lastSeparator = Math.max(profileImagePath.lastIndexOf('/'), profileImagePath.lastIndexOf('\\'));
        String filename = profileImagePath.substring(lastSeparator + 1);

        boolean isDefault = "UserProf.png".equals(filename);

        return isDefault ? "/profile-images/default/" + filename : "/profile-images/" + filename;
    }
}
