package app.flowbar

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ListView
import android.widget.TextView
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Data used per day, newest first. */
class UsageActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.usage)
        findViewById<View>(R.id.back).setOnClickListener { finish() }
    }

    override fun onStart() {
        super.onStart()
        val today = LocalDate.now()
        val days = UsageLog(this).days()
        val month = days.filter { it.first > today.minusDays(30) }.fold(Usage()) { sum, day -> sum + day.second }
        findViewById<TextView>(R.id.month).text = dataSize(month.total)
        findViewById<TextView>(R.id.month_split).text = split(month)
        findViewById<ListView>(R.id.days).apply {
            adapter = Days(days, today)
            emptyView = this@UsageActivity.findViewById(R.id.empty)
        }
    }

    private fun split(usage: Usage) =
        getString(R.string.usage_split, dataSize(usage.wifi), dataSize(usage.mobile))

    private inner class Days(
        private val days: List<Pair<LocalDate, Usage>>,
        private val today: LocalDate,
    ) : BaseAdapter() {
        private val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

        override fun getCount() = days.size
        override fun getItem(position: Int) = days[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun isEnabled(position: Int) = false

        override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
            val view = recycled ?: layoutInflater.inflate(R.layout.usage_day, parent, false)
            val (day, usage) = days[position]
            view.findViewById<TextView>(R.id.day).text = when (day) {
                today -> getString(R.string.today)
                today.minusDays(1) -> getString(R.string.yesterday)
                else -> day.format(format)
            }
            view.findViewById<TextView>(R.id.total).text = dataSize(usage.total)
            view.findViewById<TextView>(R.id.split).text = split(usage)
            view.findViewById<TextView>(R.id.directions).text =
                getString(R.string.notification_title, dataSize(usage.down), dataSize(usage.up))
            return view
        }
    }
}
