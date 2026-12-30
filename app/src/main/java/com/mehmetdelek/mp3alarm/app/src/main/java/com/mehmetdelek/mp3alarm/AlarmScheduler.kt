package com.mehmetdelek.mp3alarm

import android.Manifest
import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenDocument
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.mehmetdelek.mp3alarm.R
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private var selectedHour = 8
    private var selectedMinute = 0
    private var selectedMp3Uri: Uri? = null
    private var selectedMp3Label: String = "MP3 Dosyası Seç"

    private lateinit var tvSelectedTime: TextView
    private lateinit var btnPickMp3: Button
    private lateinit var btnSaveAlarm: Button
    private lateinit var btnStopActiveAlarm: Button
    private lateinit var rvAlarms: RecyclerView
    private lateinit var dayCheckboxes: Map<Int, CheckBox>

    private val alarms = mutableListOf<AlarmItem>()
    private lateinit var adapter: AlarmAdapter

    private val pickAudioLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val uri = result.data?.data ?: return@registerForActivityResult
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            selectedMp3Uri = uri
            selectedMp3Label = uri.lastPathSegment?.substringAfterLast('/') ?: "Seçilen MP3"
            btnPickMp3.text = "MP3: $selectedMp3Label"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        requestRuntimePermissions()

        tvSelectedTime = findViewById(R.id.tvSelectedTime)
        btnPickMp3 = findViewById(R.id.btnPickMp3)
        btnSaveAlarm = findViewById(R.id.btnSaveAlarm)
        btnStopActiveAlarm = findViewById(R.id.btnStopActiveAlarm)
        rvAlarms = findViewById(R.id.rvAlarms)

        dayCheckboxes = mapOf(
            Calendar.MONDAY to findViewById(R.id.cbMon),
            Calendar.TUESDAY to findViewById(R.id.cbTue),
            Calendar.WEDNESDAY to findViewById(R.id.cbWed),
            Calendar.THURSDAY to findViewById(R.id.cbThu),
            Calendar.FRIDAY to findViewById(R.id.cbFri),
            Calendar.SATURDAY to findViewById(R.id.cbSat),
            Calendar.SUNDAY to findViewById(R.id.cbSun)
        )

        updateTimeLabel()

        tvSelectedTime.setOnClickListener {
            TimePickerDialog(
                this,
                { _, hourOfDay, minute ->
                    selectedHour = hourOfDay
                    selectedMinute = minute
                    updateTimeLabel()
                },
                selectedHour,
                selectedMinute,
                true
            ).show()
        }

        btnPickMp3.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "audio/*"
                putExtra(OpenDocument.EXTRA_MIME_TYPES, arrayOf("audio/mpeg", "audio/*"))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            pickAudioLauncher.launch(intent)
        }

        btnSaveAlarm.setOnClickListener {
            val chosenDays = dayCheckboxes.filterValues { it.isChecked }.keys.toSet()
            if (chosenDays.isEmpty()) {
                Toast.makeText(this, "En az bir gün seçmelisin.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (selectedMp3Uri == null) {
                Toast.makeText(this, "Önce bir MP3 dosyası seç.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val nextId = ((alarms.maxOfOrNull { it.id } ?: 100) + 1)
            val newItem = AlarmItem(
                id = nextId,
                hour = selectedHour,
                minute = selectedMinute,
                daysOfWeek = chosenDays,
                mp3UriString = selectedMp3Uri.toString(),
                mp3Label = selectedMp3Label,
                enabled = true
            )

            alarms.add(0, newItem)
            AlarmStorage.saveAlarms(this, alarms)
            AlarmScheduler.scheduleAlarm(this, newItem)
            adapter.notifyItemInserted(0)
            Toast.makeText(this, "${newItem.formattedTime()} alarmı kuruldu.", Toast.LENGTH_SHORT).show()
        }

        btnStopActiveAlarm.setOnClickListener {
            val stopIntent = Intent(this, AlarmService::class.java).apply {
                action = AlarmService.ACTION_STOP
            }
            startService(stopIntent)
        }

        alarms.addAll(AlarmStorage.loadAlarms(this))
        adapter = AlarmAdapter(
            items = alarms,
            onToggle = { position, isChecked ->
                val updated = alarms[position].copy(enabled = isChecked)
                alarms[position] = updated
                AlarmStorage.saveAlarms(this, alarms)
                if (isChecked) AlarmScheduler.scheduleAlarm(this, updated)
                else AlarmScheduler.cancelAlarm(this, updated.id)
            },
            onDelete = { position ->
                val removed = alarms[position]
                AlarmScheduler.cancelAlarm(this, removed.id)
                alarms.removeAt(position)
                AlarmStorage.saveAlarms(this, alarms)
                adapter.notifyItemRemoved(position)
            }
        )

        rvAlarms.layoutManager = LinearLayoutManager(this)
        rvAlarms.adapter = adapter
    }

    private fun updateTimeLabel() {
        tvSelectedTime.text = String.format("%02d:%02d", selectedHour, selectedMinute)
    }

    private fun requestRuntimePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                } catch (_: Exception) {
                }
            }
        }
    }

    private class AlarmAdapter(
        private val items: List<AlarmItem>,
        private val onToggle: (Int, Boolean) -> Unit,
        private val onDelete: (Int) -> Unit
    ) : RecyclerView.Adapter<AlarmAdapter.VH>() {

        class VH(view: View) : RecyclerView.ViewHolder(view) {
            val tvTime: TextView = view.findViewById(R.id.tvItemTime)
            val tvDays: TextView = view.findViewById(R.id.tvItemDays)
            val tvMp3: TextView = view.findViewById(R.id.tvItemMp3)
            val swEnabled: SwitchCompat = view.findViewById(R.id.swItemEnabled)
            val btnDelete: Button = view.findViewById(R.id.btnItemDelete)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_alarm, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.tvTime.text = item.formattedTime()
            holder.tvDays.text = item.formattedDays()
            holder.tvMp3.text = item.mp3Label
            holder.swEnabled.setOnCheckedChangeListener(null)
            holder.swEnabled.isChecked = item.enabled
            holder.swEnabled.setOnCheckedChangeListener { _, checked ->
                onToggle(holder.bindingAdapterPosition, checked)
            }
            holder.btnDelete.setOnClickListener {
                onDelete(holder.bindingAdapterPosition)
            }
        }

        override fun getItemCount(): Int = items.size
    }
}
