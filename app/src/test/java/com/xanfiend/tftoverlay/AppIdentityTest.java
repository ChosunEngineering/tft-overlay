package com.xanfiend.tftoverlay;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;

import static org.junit.Assert.*;

/**
 * The fork's app ID differs from the Java package. These tests pin what depends on
 * the installed ID: own-window detection, the update installer and the version label.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class AppIdentityTest {

    private final Context ctx = ApplicationProvider.getApplicationContext();

    @Test public void installsUnderTheForksOwnId() {
        assertEquals("com.chosunengineering.tftoverlay", ctx.getPackageName());
    }

    @Test public void ownOverlayWindowIsNotAnAppSwitch() {
        String own = ctx.getPackageName();
        assertTrue(TFTAccessibilityService.isOwnOrSystem(own, own));
        assertTrue(TFTAccessibilityService.isOwnOrSystem("com.android.systemui", own));
        assertTrue(TFTAccessibilityService.isOwnOrSystem("android", own));
    }

    @Test public void otherAppsAreAnAppSwitch() {
        String own = ctx.getPackageName();
        // the upstream app is a separate app now
        assertFalse(TFTAccessibilityService.isOwnOrSystem("com.xanfiend.tftoverlay", own));
        assertFalse(TFTAccessibilityService.isOwnOrSystem("com.kakao.talk", own));
    }

    @Test public void versionLabelMatchesTheInstalledVersion() throws Exception {
        PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
        assertEquals("v" + pi.versionName, OverlayService.APP_VERSION);
    }

    @Test public void updateInstallerWorksUnderTheNewId() throws Exception {
        PackageManager pm = ctx.getPackageManager();
        // Updater.install() hands the APK over through this provider
        ProviderInfo p = pm.resolveContentProvider(ctx.getPackageName() + ".fileprovider", 0);
        assertNotNull(p);
        PackageInfo pi = pm.getPackageInfo(ctx.getPackageName(), PackageManager.GET_PERMISSIONS);
        assertTrue(Arrays.asList(pi.requestedPermissions)
                .contains("android.permission.REQUEST_INSTALL_PACKAGES"));
    }
}
