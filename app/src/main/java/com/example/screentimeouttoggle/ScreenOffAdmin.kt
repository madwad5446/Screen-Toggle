package com.example.screentimeouttoggle

import android.app.admin.DeviceAdminReceiver

/** Needed only so the app is allowed to turn the screen off when the sleep timer ends. */
class ScreenOffAdmin : DeviceAdminReceiver()
