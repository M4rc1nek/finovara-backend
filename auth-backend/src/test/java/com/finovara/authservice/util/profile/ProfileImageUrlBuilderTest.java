package com.finovara.authservice.util.profile;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class ProfileImageUrlBuilderTest {

    @Nested
    class NullPathTests {
        private String profileImagePath;

        @BeforeEach
        void setUp() {
            profileImagePath = null;
        }

        @Test
        void shouldReturnNullWhenProfileImagePathIsNull() {
            String result = ProfileImageUrlBuilder.buildProfileImageUrl(profileImagePath);

            assertThat(result).isNull();
        }
    }

    @Nested
    class ExternalUrlTests {
        private String httpPath;
        private String httpsPath;

        @BeforeEach
        void setUp() {
            httpPath = "http://example.com/image.png";
            httpsPath = "https://example.com/image.png";
        }

        @Test
        void shouldReturnUnchangedHttpUrlWhenPathIsExternal() {
            String result = ProfileImageUrlBuilder.buildProfileImageUrl(httpPath);

            assertThat(result).isEqualTo(httpPath);
        }

        @Test
        void shouldReturnUnchangedHttpsUrlWhenPathIsExternal() {
            String result = ProfileImageUrlBuilder.buildProfileImageUrl(httpsPath);

            assertThat(result).isEqualTo(httpsPath);
        }
    }

    @Nested
    class DefaultProfileImageTests {

        private String defaultImagePath;
        private String defaultImageFilename;

        @BeforeEach
        void setUp() {
            defaultImagePath = "/uploads/default/UserProf.png";
            defaultImageFilename = "UserProf.png";
        }

        @Test
        void shouldBuildDefaultProfileImageUrlFromPathWhenUsingDefaultImage() {
            String result = ProfileImageUrlBuilder.buildProfileImageUrl(defaultImagePath);

            assertThat(result)
                    .isEqualTo("/profile-images/default/UserProf.png");
        }

        @Test
        void shouldBuildDefaultProfileImageUrlFromFilenameWhenUsingDefaultImage() {
            String result = ProfileImageUrlBuilder.buildProfileImageUrl(defaultImageFilename);

            assertThat(result)
                    .isEqualTo("/profile-images/default/UserProf.png");
        }
    }

    @Nested
    class CustomProfileImageTests {

        private String unixPath;
        private String windowsPath;
        private String filename;

        @BeforeEach
        void setUp() {
            unixPath = "/uploads/profile/avatar123.png";
            windowsPath = "C:\\images\\profile\\avatar.png";
            filename = "avatar.png";
        }

        @Test
        void shouldBuildRegularProfileImageUrlFromUnixPathWhenUsingCustomImage() {
            String result = ProfileImageUrlBuilder.buildProfileImageUrl(unixPath);

            assertThat(result)
                    .isEqualTo("/profile-images/avatar123.png");
        }

        @Test
        void shouldBuildRegularProfileImageUrlFromWindowsPathWhenUsingCustomImage() {
            String result = ProfileImageUrlBuilder.buildProfileImageUrl(windowsPath);

            assertThat(result)
                    .isEqualTo("/profile-images/avatar.png");
        }

        @Test
        void shouldBuildRegularProfileImageUrlFromFilenameWhenUsingCustomImage() {
            String result = ProfileImageUrlBuilder.buildProfileImageUrl(filename);

            assertThat(result)
                    .isEqualTo("/profile-images/avatar.png");
        }
    }
}