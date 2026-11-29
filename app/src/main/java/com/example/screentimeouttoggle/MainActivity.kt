package com.example.screentimeouttoggle

import android.Manifest
import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.Chronometer
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var toggle: Switch
    private lateinit var status: TextView
    private lateinit var grantWrite: Button
    private lateinit var grantAdmin: Button
    private lateinit var removeAdmin: Button
    private lateinit var btn25: Button
    private lateinit var btn50: Button
    private lateinit var cancel: Button
    private lateinit var timerStatus: TextView
    private lateinit var countdown: Chronometer
    private var updating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        toggle = findViewById(R.id.keep_awake_switch)
        status = findViewById(R.id.status_text)
        grantWrite = findViewById(R.id.grant_button)
        grantAdmin = findViewById(R.id.admin_button)
        removeAdmin = findViewById(R.id.remove_admin_button)
        btn25 = findViewById(R.id.btn_25)
        btn50 = findViewById(R.id.btn_50)
        cancel = findViewById(R.id.cancel_button)
        timerStatus = findViewById(R.id.timer_status)
        countdown = findViewById(R.id.countdown)
        countdown.isCountDown = true

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        grantWrite.setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
            )
        }
        grantAdmin.setOnClickListener {
            startActivity(
                Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, SleepTimer.adminComponent(this))
                    .putExtra(
                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        getString(R.string.admin_explanation)
                    )
            )
        }
        removeAdmin.setOnClickListener {
            SleepTimer.cancel(this)
            SleepTimer.removeAdmin(this)
            refresh()
        }
        toggle.setOnCheckedChangeListener { _, checked ->
            if (!updating) {
                TimeoutManager.setKeepAwake(this, checked)
                refresh()
            }
        }
        btn25.setOnClickListener { SleepTimer.start(this, 25); refresh() }
        btn50.setOnClickListener { SleepTimer.start(this, 50); refresh() }
        cancel.setOnClickListener { SleepTimer.cancel(this); refresh() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
        TimeoutManager.updateWidgets(this)
        if (SleepTimer.isActive(this)) SleepTimer.showNotification(this)
    }

    override fun onPause() {
        super.onPause()
        countdown.stop()
    }

    private fun refresh() {
        updating = true
        val canWrite = TimeoutManager.canWrite(this)
        val isAdmin = SleepTimer.isAdmin(this)
        val ready = canWrite && isAdmin

        grantWrite.visibility = if (canWrite) View.GONE else View.VISIBLE
        grantAdmin.visibility = if (isAdmin) View.GONE else View.VISIBLE
        removeAdmin.visibility = if (isAdmin) View.VISIBLE else View.GONE

        toggle.isEnabled = canWrite
        toggle.isChecked = TimeoutManager.isKeepAwake(this)
        status.setText(
            when {
                !canWrite -> R.string.status_need_permission
                toggle.isChecked -> R.string.status_on
                else -> R.string.status_off
            }
        )

        btn25.isEnabled = ready
        btn50.isEnabled = ready

        val timerOn = ready && SleepTimer.isActive(this)
        cancel.visibility = if (timerOn) View.VISIBLE else View.GONE
        countdown.visibility = if (timerOn) View.VISIBLE else View.GONE
        if (timerOn) {
            countdown.base = SleepTimer.chronoBase(this)
            countdown.start()
            timerStatus.setText(R.string.timer_running)
        } else {
            countdown.stop()
            timerStatus.setText(if (ready) R.string.timer_idle else R.string.timer_need_permission)
        }
        updating = false
    }
}
