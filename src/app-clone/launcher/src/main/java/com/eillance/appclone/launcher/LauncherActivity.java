package com.eillance.appclone.launcher;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

/** Forwards a tap in the app drawer to App Clone, which starts the profile. */
public final class LauncherActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            Bundle values = getPackageManager()
                    .getApplicationInfo(getPackageName(), PackageManager.GET_META_DATA).metaData;
            String host = values.getString("appclone.host");
            startActivity(new Intent("com.eillance.appclone.LAUNCH")
                    .setClassName(host, "com.eillance.appclone.launch.LaunchCloneActivity")
                    .putExtra("appclone.profile", values.getString("appclone.profile"))
                    .putExtra("appclone.token", values.getString("appclone.token"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        } catch (PackageManager.NameNotFoundException | ActivityNotFoundException e) {
            Toast.makeText(this, "App Clone is not installed", Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
