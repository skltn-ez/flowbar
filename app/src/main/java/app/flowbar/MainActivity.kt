package app.flowbar

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION
import android.provider.Settings.EXTRA_APP_PACKAGE
import android.provider.Settings.canDrawOverlays
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import java.time.LocalDate

class MainActivity : Activity() {
    private lateinit var settings: Settings
    private lateinit var down: TextView
    private lateinit var up: TextView
    private lateinit var downBar: FlowBarView
    private lateinit var upBar: FlowBarView
    private lateinit var link: TextView
    private lateinit var strength: TextView
    private lateinit var usage: UsageLog
    private lateinit var usedToday: TextView
    private lateinit var bars: SignalBarsView
    private lateinit var toggle: Button
    private lateinit var notice: TextView
    private lateinit var floating: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main)
        settings = Settings(this)
        usage = UsageLog(this)
        down = findViewById(R.id.down)
        up = findViewById(R.id.up)
        downBar = findViewById(R.id.down_bar)
        upBar = findViewById(R.id.up_bar)
        downBar.setUp(getColor(R.color.down), rising = false)
        upBar.setUp(getColor(R.color.up), rising = true)
        link = findViewById(R.id.link)
        strength = findViewById(R.id.strength)
        usedToday = findViewById(R.id.used_today)
        findViewById<View>(R.id.usage).setOnClickListener { startActivity(Intent(this, UsageActivity::class.java)) }
        bars = findViewById(R.id.bars)
        toggle = findViewById(R.id.toggle)
        notice = findViewById(R.id.notice)

        toggle.setOnClickListener { if (settings.enabled) turnOff() else turnOn() }
        notice.setOnClickListener { openNotificationSettings() }
        findViewById<View>(R.id.hide_notification).setOnClickListener { openNotificationSettings() }

        floating = findViewById(R.id.floating)
        floating.setOnCheckedChangeListener { _, checked ->
            settings.floating = checked
            showFloatingOptions()
            if (checked && !canDrawOverlays(this)) {
                startActivity(Intent(ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }
        findViewById<SeekBar>(R.id.position).apply {
            progress = settings.floatingPosition
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                    if (fromUser) settings.floatingPosition = value
                }

                override fun onStartTrackingTouch(bar: SeekBar) = Unit
                override fun onStopTrackingTouch(bar: SeekBar) = Unit
            })
        }

        choice(R.id.units, R.array.units, if (settings.useBits) 1 else 0) { settings.useBits = it == 1 }
        choice(R.id.refresh, R.array.refresh, REFRESH.indexOf(settings.refreshSeconds)) {
            settings.refreshSeconds = REFRESH[it]
        }
        choice(R.id.icon_mode, R.array.icon_modes, settings.iconMode.ordinal) {
            settings.iconMode = IconMode.entries[it]
        }
        findViewById<Switch>(R.id.boot).apply {
            isChecked = settings.startOnBoot
            setOnCheckedChangeListener { _, checked -> settings.startOnBoot = checked }
        }
    }

    override fun onStart() {
        super.onStart()
        // Back from Android's permission screen, or the permission was taken away since.
        if (settings.floating && !canDrawOverlays(this)) settings.floating = false
        floating.isChecked = settings.floating
        showFloatingOptions()
        Meter.listener = ::render
        // Android can kill the service without the user turning it off; bring it back.
        if (settings.enabled && Meter.latest == null) MeterService.start(this)
        render(Meter.latest)
    }

    override fun onStop() {
        Meter.listener = null
        super.onStop()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, results: IntArray) {
        if (settings.enabled) MeterService.start(this)
        render(Meter.latest)
    }

    private fun showFloatingOptions() {
        findViewById<View>(R.id.floating_options).visibility =
            if (floating.isChecked) View.VISIBLE else View.GONE
    }

    private fun openNotificationSettings() {
        startActivity(Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, packageName))
    }

    private fun turnOn() {
        settings.enabled = true
        MeterService.start(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        render(Meter.latest)
    }

    private fun turnOff() {
        settings.enabled = false
        MeterService.stop(this)
        render(null)
    }

    private fun render(reading: Reading?) {
        val on = settings.enabled
        val formatter = SpeedFormatter(settings.useBits)
        val speed = reading?.speed ?: Speed.ZERO
        down.text = if (on) figure(formatter.parts(speed.down)) else getString(R.string.none)
        up.text = if (on) figure(formatter.parts(speed.up)) else getString(R.string.none)
        downBar.setSpeed(if (on) speed.down else 0)
        upBar.setSpeed(if (on) speed.up else 0)
        val percent = if (on) reading?.connection?.percent else null
        link.text = when {
            !on -> getString(R.string.meter_off)
            reading == null -> getString(R.string.starting)
            percent != null -> getString(R.string.wifi_strength_label)
            else -> connectionText(reading.connection)
        }
        bars.visibility = if (percent != null) View.VISIBLE else View.GONE
        strength.visibility = bars.visibility
        if (percent != null) {
            bars.percent = percent
            strength.text = getString(R.string.percent, percent)
        }
        usedToday.text = dataSize(usage.on(LocalDate.now()).total)
        toggle.setText(if (on) R.string.stop else R.string.start)
        toggle.setTextColor(getColor(if (on) R.color.ink else R.color.on_button))
        toggle.backgroundTintList = ColorStateList.valueOf(getColor(if (on) R.color.track else R.color.button))
        val blocked = !getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        notice.visibility = if (on && blocked && !settings.floating) View.VISIBLE else View.GONE
    }

    /** A large number with a smaller unit after it. */
    private fun figure(parts: Pair<String, String>) = SpannableStringBuilder(parts.first).apply {
        append(" ${parts.second}", RelativeSizeSpan(0.36f), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun choice(id: Int, labels: Int, selected: Int, onPick: (Int) -> Unit) {
        val spinner = findViewById<Spinner>(id)
        spinner.adapter = ArrayAdapter.createFromResource(this, labels, R.layout.choice)
            .apply { setDropDownViewResource(R.layout.choice_option) }
        spinner.setSelection(selected.coerceAtLeast(0), false)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, itemId: Long) {
                onPick(position)
                render(Meter.latest)
            }

            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }
    }

    private companion object { val REFRESH = listOf(1, 2, 5) }
}
