package app.flowbar

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var settings: Settings
    private lateinit var down: TextView
    private lateinit var up: TextView
    private lateinit var link: TextView
    private lateinit var bars: SignalBarsView
    private lateinit var toggle: Button
    private lateinit var notice: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main)
        settings = Settings(this)
        down = findViewById(R.id.down)
        up = findViewById(R.id.up)
        link = findViewById(R.id.link)
        bars = findViewById(R.id.bars)
        toggle = findViewById(R.id.toggle)
        notice = findViewById(R.id.notice)

        toggle.setOnClickListener { if (settings.enabled) turnOff() else turnOn() }
        notice.setOnClickListener {
            startActivity(
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName))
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
        down.text = if (on) formatter.full(speed.down) else getString(R.string.none)
        up.text = if (on) formatter.full(speed.up) else getString(R.string.none)
        link.text = when {
            !on -> getString(R.string.meter_off)
            reading == null -> getString(R.string.starting)
            else -> connectionText(reading.connection)
        }
        val dbm = reading?.connection?.dbm
        bars.visibility = if (on && dbm != null) View.VISIBLE else View.GONE
        bars.bars = reading?.connection?.bars ?: 0
        toggle.setText(if (on) R.string.stop else R.string.start)
        val blocked = !getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        notice.visibility = if (on && blocked) View.VISIBLE else View.GONE
    }

    private fun choice(id: Int, labels: Int, selected: Int, onPick: (Int) -> Unit) {
        val spinner = findViewById<Spinner>(id)
        spinner.adapter = ArrayAdapter.createFromResource(this, labels, android.R.layout.simple_spinner_item)
            .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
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
