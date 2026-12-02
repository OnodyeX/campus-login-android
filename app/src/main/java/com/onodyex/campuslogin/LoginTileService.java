package com.onodyex.campuslogin;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.TileService;

/**
 * 下拉快捷开关里的「校园网登录」磁贴：点一下打开登录页并自动登录、成功后退出。
 * 不常驻后台，也不需要通知权限。
 */
public class LoginTileService extends TileService {

    @Override
    public void onClick() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra("auto", true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        if (Build.VERSION.SDK_INT >= 34) {
            PendingIntent pending = PendingIntent.getActivity(
                    this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            startActivityAndCollapse(pending);
        } else {
            startActivityAndCollapse(intent);
        }
    }
}
