package com.tyl.xiangqi.ndxq;

import android.app.Application;

public final class NodeXqApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        I18n.init(this);
    }
}
