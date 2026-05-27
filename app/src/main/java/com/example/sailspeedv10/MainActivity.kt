package com.example.sailspeedv10

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity(), LocationListener, SensorEventListener {

    // VMG
    private var windwardLat: Double? = null
    private var windwardLon: Double? = null
    private var leewardLat: Double? = null
    private var leewardLon: Double? = null
    private var activeMarkLabel: String = ""
    private lateinit var btnSetWindward: Button
    private lateinit var btnSetLeeward: Button
    private lateinit var textMarkInfo: TextView
    private var headingToWindward: Boolean = true  // true = sailing toward windward, false = leeward
    private lateinit var btnToggleDirection: Button
    private lateinit var btnResetMark: Button

    //sensor
    private lateinit var sensorManager: SensorManager
    private var accelerometerValues = FloatArray(3)
    private var magnetometerValues = FloatArray(3)

    // UI elements
    private lateinit var textSpeed: TextView
    private lateinit var textSpeedKmh: TextView
    private lateinit var textHeading: TextView
    private lateinit var textCourse: TextView
    private lateinit var textCourseDelta: TextView
    private lateinit var textVMG: TextView
    private lateinit var textTimer: TextView
    private lateinit var textTimerLabel: TextView
    private lateinit var textFlagStatus: TextView
    private lateinit var textFlagNow: TextView
    private lateinit var textFlagNext: TextView
    private lateinit var btn3min: Button
    private lateinit var btn5min: Button
    private lateinit var btnStart3: Button
    private lateinit var btnStart2: Button
    private lateinit var btnStart1: Button
    private lateinit var btnReset: Button

    // GPS
    private lateinit var locationManager: LocationManager
    private var currentHeading: Float = 0f
    private var currentCourse: Float = 0f
    private var hasGpsCourse: Boolean = false
    private var smoothedSpeedKnots: Float = 0f
    private var smoothedSpeedKmh: Float = 0f
    private var smoothedCourse: Float = 0f
    private val gpsAlpha = 0.15f  // lower = smoother, higher = more responsive

    // Timer
    private var timerDurationMs: Long = 3 * 60 * 1000L
    private var timerRemainingMs: Long = timerDurationMs
    private var timerRunning: Boolean = false
    private var timerHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var timerRunnable: Runnable? = null
    private var selectedDurationMins: Int = 3

    companion object {
        private const val LOCATION_PERMISSION_REQUEST = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        bindViews()
        setupButtons()
        requestLocationPermission()
        startCompass()
    }

    private fun startCompass() {
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        sensorManager.registerListener(
            this,
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
            SensorManager.SENSOR_DELAY_UI
        )
        sensorManager.registerListener(
            this,
            sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD),
            SensorManager.SENSOR_DELAY_UI
        )
    }
    private fun bindViews() {
        textSpeed = findViewById(R.id.textSpeed)
        textSpeedKmh = findViewById(R.id.textSpeedKmh)
        textHeading = findViewById(R.id.textHeading)
        textCourse = findViewById(R.id.textCourse)
        textCourseDelta = findViewById(R.id.textCourseDelta)
        textVMG = findViewById(R.id.textVMG)
        textTimer = findViewById(R.id.textTimer)
        textTimerLabel = findViewById(R.id.textTimerLabel)
        textFlagNow = findViewById(R.id.textFlagNow)
        textFlagNext = findViewById(R.id.textFlagNext)
        btn3min = findViewById(R.id.btn3min)
        btn5min = findViewById(R.id.btn5min)
        btnStart3 = findViewById(R.id.btnStart3)
        btnStart2 = findViewById(R.id.btnStart2)
        btnStart1 = findViewById(R.id.btnStart1)
        btnReset = findViewById(R.id.btnReset)
        btnSetWindward = findViewById(R.id.btnSetWindward)
        btnSetLeeward = findViewById(R.id.btnSetLeeward)
        textMarkInfo = findViewById(R.id.textMarkInfo)
        btnToggleDirection = findViewById(R.id.btnToggleDirection)
        btnResetMark = findViewById(R.id.btnResetMark)
        updateButtonsForDuration(3)
    }

    private fun setupButtons() {
        // Duration selectors
        btn3min.setOnClickListener {
            setTimerDuration(3)
            highlightDurationButton(true)
        }
        btn5min.setOnClickListener {
            setTimerDuration(5)
            highlightDurationButton(false)
        }

        // Start at 3/2/1 — syncs timer to that minute mark and starts
        btnStart3.setOnClickListener {
            syncAndStart(if (selectedDurationMins == 5) 5 else 3)
        }
        btnStart2.setOnClickListener {
            syncAndStart(if (selectedDurationMins == 5) 4 else 2)
        }
        btnStart1.setOnClickListener {
            syncAndStart(1)
        }

        // Reset
        btnReset.setOnClickListener { resetTimer() }

        // Mark
        // Direction toggle
        btnToggleDirection.setOnClickListener {
            headingToWindward = !headingToWindward
            updateDirectionButton()
        }

        // Set windward mark
        btnSetWindward.setOnClickListener {
            val location = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            if (location != null) {
                if (windwardLat != null) {
                    // Already set — confirm before overwriting
                    androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("Update Windward Mark?")
                        .setMessage("Windward mark is already set. Replace with current GPS position?")
                        .setPositiveButton("Update") { _, _ ->
                            windwardLat = location.latitude
                            windwardLon = location.longitude
                            headingToWindward = false // just rounded windward, now heading leeward
                            updateDirectionButton()
                            btnSetWindward.backgroundTintList =
                                ContextCompat.getColorStateList(this, android.R.color.holo_blue_dark)
                            updateMarkInfo()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                } else {
                    windwardLat = location.latitude
                    windwardLon = location.longitude
                    headingToWindward = false // just rounded windward, now heading leeward
                    updateDirectionButton()
                    btnSetWindward.backgroundTintList =
                        ContextCompat.getColorStateList(this, android.R.color.holo_blue_dark)
                    updateMarkInfo()
                }
            } else {
                textMarkInfo.text = "No GPS fix yet"
            }
        }

        // Set leeward mark
        btnSetLeeward.setOnClickListener {
            val location = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            if (location != null) {
                if (leewardLat != null) {
                    androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("Update Leeward Mark?")
                        .setMessage("Leeward mark is already set. Replace with current GPS position?")
                        .setPositiveButton("Update") { _, _ ->
                            leewardLat = location.latitude
                            leewardLon = location.longitude
                            headingToWindward = true // just rounded leeward, now heading windward
                            updateDirectionButton()
                            btnSetLeeward.backgroundTintList =
                                ContextCompat.getColorStateList(this, android.R.color.holo_blue_dark)
                            updateMarkInfo()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                } else {
                    leewardLat = location.latitude
                    leewardLon = location.longitude
                    headingToWindward = true // just rounded leeward, now heading windward
                    updateDirectionButton()
                    btnSetLeeward.backgroundTintList =
                        ContextCompat.getColorStateList(this, android.R.color.holo_blue_dark)
                    updateMarkInfo()
                }
            } else {
                textMarkInfo.text = "No GPS fix yet"
            }
        }

        // Reset mark GPS
        btnResetMark.setOnClickListener {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Reset Mark GPS")
                .setMessage("Which mark do you want to reset?\n (Press outside of box to cancel)")
                .setPositiveButton("Windward") { _, _ ->
                    windwardLat = null
                    windwardLon = null
                    btnSetWindward.backgroundTintList =
                        ContextCompat.getColorStateList(this, android.R.color.darker_gray)
                    updateMarkInfo()
                }
                .setNegativeButton("Leeward") { _, _ ->
                    leewardLat = null
                    leewardLon = null
                    btnSetLeeward.backgroundTintList =
                        ContextCompat.getColorStateList(this, android.R.color.darker_gray)
                    updateMarkInfo()
                }
                .setNeutralButton("Both") { _, _ ->
                    windwardLat = null
                    windwardLon = null
                    leewardLat = null
                    leewardLon = null
                    btnSetWindward.backgroundTintList =
                        ContextCompat.getColorStateList(this, android.R.color.darker_gray)
                    btnSetLeeward.backgroundTintList =
                        ContextCompat.getColorStateList(this, android.R.color.darker_gray)
                    updateMarkInfo()
                }
                .show()
        }
    }
    private fun updateDirectionButton() {
        if (headingToWindward) {
            btnToggleDirection.text = "▲ To Windward"
            btnToggleDirection.backgroundTintList =
                ContextCompat.getColorStateList(this, android.R.color.holo_blue_dark)
        } else {
            btnToggleDirection.text = "▼ To Leeward"
            btnToggleDirection.backgroundTintList =
                ContextCompat.getColorStateList(this, android.R.color.holo_orange_dark)
        }
    }
    private fun updateMarkInfo() {
        val wSet = windwardLat != null
        val lSet = leewardLat != null
        textMarkInfo.text = when {
            wSet && lSet -> "W ✓  L ✓"
            wSet -> "Windward ✓  Leeward: not set"
            lSet -> "Windward: not set  Leeward ✓"
            else -> "No marks set"
        }
        textMarkInfo.setTextColor(
            if (wSet && lSet) 0xFF00CCAA.toInt() else 0xFFFF9944.toInt()
        )
    }
    private fun setDurationButtonsEnabled(enabled: Boolean) {
        btn3min.isEnabled = enabled
        btn5min.isEnabled = enabled
        btn3min.alpha = if (enabled) 1.0f else 0.3f
        btn5min.alpha = if (enabled) 1.0f else 0.3f
    }

    // -------------------------
    // TIMER LOGIC
    // -------------------------

    private fun setTimerDuration(minutes: Int) {
        if (timerRunning) return
        timerDurationMs = minutes * 60 * 1000L
        timerRemainingMs = timerDurationMs
        updateButtonsForDuration(minutes)
        updateTimerDisplay()
        updateFlagStatus()
    }

    private fun highlightDurationButton(is3min: Boolean) {
        btn3min.backgroundTintList = ContextCompat.getColorStateList(
            this, if (is3min) android.R.color.holo_blue_dark else android.R.color.darker_gray)
        btn5min.backgroundTintList = ContextCompat.getColorStateList(
            this, if (is3min) android.R.color.darker_gray else android.R.color.holo_blue_dark)
    }

    private fun syncAndStart(minute: Int) {
        timerRemainingMs = minute * 60 * 1000L
        if (!timerRunning) startTimer()
        updateTimerDisplay()
        updateFlagStatus()
    }

    private fun startTimer() {
        timerRunning = true
        setDurationButtonsEnabled(false)
        timerRunnable = object : Runnable {
            override fun run() {
                if (timerRemainingMs > 0) {
                    timerRemainingMs -= 1000
                    updateTimerDisplay()
                    updateFlagStatus()
                    timerHandler.postDelayed(this, 1000)
                } else {
                    timerRemainingMs = 0
                    timerRunning = false
                    updateTimerDisplay()
                    updateFlagStatus()
                    startElapsedTimer()
                }
            }
        }
        timerHandler.postDelayed(timerRunnable!!, 1000)
    }

    private fun startElapsedTimer() {
        textTimerLabel.text = "RACING"
        textTimer.setTextColor(0xFF00FF88.toInt())
        var elapsedSeconds = 0L
        timerRunning = true
        timerRunnable = object : Runnable {
            override fun run() {
                elapsedSeconds++
                val mins = elapsedSeconds / 60
                val secs = elapsedSeconds % 60
                textTimer.text = String.format("%d:%02d", mins, secs)
                timerHandler.postDelayed(this, 1000)
            }
        }
        timerHandler.postDelayed(timerRunnable!!, 1000)
    }

    private fun resetTimer() {
        timerHandler.removeCallbacks(timerRunnable ?: return)
        timerRunning = false
        timerRemainingMs = timerDurationMs
        textTimerLabel.text = "START SEQUENCE"
        textTimer.setTextColor(0xFFFFCC00.toInt())
        setDurationButtonsEnabled(true)
        updateTimerDisplay()
        updateFlagStatus()
    }

    private fun updateTimerDisplay() {
        val mins = timerRemainingMs / 60000
        val secs = (timerRemainingMs % 60000) / 1000
        textTimer.text = String.format("%d:%02d", mins, secs)
    }
    private fun updateButtonsForDuration(mins: Int) {
        selectedDurationMins = mins
        when (mins) {
            3 -> {
                btnStart3.text = "Start @ 3"
                btnStart2.text = "Start @ 2"
                btnStart1.text = "Start @ 1"
            }
            5 -> {
                btnStart3.text = "Start @ 5"
                btnStart2.text = "Start @ 4"
                btnStart1.text = "Start @ 1"
            }
        }
    }

    private fun updateFlagStatus() {
        val mins = timerRemainingMs / 60000
        when {
            !timerRunning && timerRemainingMs == timerDurationMs -> {
                textFlagNow.text = "No flags up"
                textFlagNext.text = when (selectedDurationMins) {
                    5 -> "Class Flag will go up at 5"
                    else -> "Class Flag will go up at 3"
                }
            }
            selectedDurationMins == 5 -> when {
                mins >= 4 -> {
                    textFlagNow.text = "Class Flag is up"
                    textFlagNext.text = "Prep Flag will go up at 4:00"
                }
                mins >= 1 -> {
                    textFlagNow.text = "Class and Prep Flags are up"
                    textFlagNext.text = "Prep Flag will go down at 1:00"
                }
                timerRemainingMs > 0 -> {
                    textFlagNow.text = "Class Flag is up"
                    textFlagNext.text = "Class Flag will go down at Start"
                }
                else -> {
                    textFlagNow.text = "🏁 GO!"
                    textFlagNext.text = ""
                }
            }
            else -> when {
                mins >= 2 -> {
                    textFlagNow.text = "Class Flag is up"
                    textFlagNext.text = "Prep Flag will go up at 2:00"
                }
                mins >= 1 -> {
                    textFlagNow.text = "Class and Prep Flags are up"
                    textFlagNext.text = "Prep Flag will go down at 1:00"
                }
                timerRemainingMs > 0 -> {
                    textFlagNow.text = "Class Flag is up"
                    textFlagNext.text = "Class Flag will go down at Start"
                }
                else -> {
                    textFlagNow.text = "🏁 GO!"
                    textFlagNext.text = ""
                }
            }
        }
    }
    // -------------------------
    // GPS LOGIC
    // -------------------------

    private fun requestLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                LOCATION_PERMISSION_REQUEST
            )
        } else {
            startGPS()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startGPS()
        }
    }

    private fun startGPS() {
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER, 250, 0f, this)
        }
    }

    private fun bearingToMark(
        currentLat: Double, currentLon: Double,
        markLat: Double, markLon: Double
    ): Float {
        val lat1 = Math.toRadians(currentLat)
        val lat2 = Math.toRadians(markLat)
        val dLon = Math.toRadians(markLon - currentLon)
        val y = Math.sin(dLon) * Math.cos(lat2)
        val x = Math.cos(lat1) * Math.sin(lat2) -
                Math.sin(lat1) * Math.cos(lat2) * Math.cos(dLon)
        val bearing = Math.toDegrees(Math.atan2(y, x))
        return ((bearing + 360) % 360).toFloat()
    }

    private fun distanceToMark(
        currentLat: Double, currentLon: Double,
        markLat: Double, markLon: Double
    ): Int {
        val results = FloatArray(1)
        Location.distanceBetween(currentLat, currentLon, markLat, markLon, results)
        return results[0].toInt()
    }

    override fun onLocationChanged(location: Location) {
        val speedMs = location.speed
        val rawKnots = speedMs * 1.94384f
        val rawKmh = speedMs * 3.6f
        // Smooth speed
        smoothedSpeedKnots = gpsAlpha * rawKnots + (1 - gpsAlpha) * smoothedSpeedKnots
        smoothedSpeedKmh = gpsAlpha * rawKmh + (1 - gpsAlpha) * smoothedSpeedKmh
        val speedKnots = smoothedSpeedKnots

        textSpeed.text = String.format("%.1f", smoothedSpeedKnots)
        textSpeedKmh.text = String.format("%.1f km/h", smoothedSpeedKmh)

        // Smooth course
        if (location.hasBearing()) {
            val rawCourse = location.bearing
            // Handle 359° → 1° wrap-around correctly
            var delta = rawCourse - smoothedCourse
            if (delta > 180) delta -= 360
            if (delta < -180) delta += 360
            smoothedCourse = (smoothedCourse + gpsAlpha * delta + 360) % 360
            currentCourse = smoothedCourse
            hasGpsCourse = true

            val courseInt = currentCourse.roundToInt()
            textCourse.text = "${courseInt}°"

            // Course delta vs heading
            var courseDelta = currentCourse - currentHeading
            if (courseDelta > 180) courseDelta -= 360
            if (courseDelta < -180) courseDelta += 360
            val deltaInt = courseDelta.roundToInt()
            textCourseDelta.text = if (deltaInt >= 0) "Δ +${deltaInt}°" else "Δ ${deltaInt}°"
            textCourseDelta.setTextColor(
                if (deltaInt >= 0) 0xFF00CC66.toInt() else 0xFFCC3333.toInt()
            )

            // VMG — use closest mark that has been set
            val currentLat = location.latitude
            val currentLon = location.longitude

            val wLat = windwardLat
            val wLon = windwardLon
            val lLat = leewardLat
            val lLon = leewardLon

            // Pick target mark based on user-set direction, not distance
            val targetLat: Double?
            val targetLon: Double?
            when {
                headingToWindward && windwardLat != null -> {
                    targetLat = windwardLat; targetLon = windwardLon
                    val dist = distanceToMark(currentLat, currentLon, targetLat!!, targetLon!!)
                    activeMarkLabel = "▲ Windward ${dist}m"
                }
                !headingToWindward && leewardLat != null -> {
                    targetLat = leewardLat; targetLon = leewardLon
                    val dist = distanceToMark(currentLat, currentLon, targetLat!!, targetLon!!)
                    activeMarkLabel = "▼ Leeward ${dist}m"
                }
                windwardLat != null -> {
                    targetLat = windwardLat; targetLon = windwardLon
                    val dist = distanceToMark(currentLat, currentLon, targetLat!!, targetLon!!)
                    activeMarkLabel = "▲ Windward ${dist}m"
                }
                leewardLat != null -> {
                    targetLat = leewardLat; targetLon = leewardLon
                    val dist = distanceToMark(currentLat, currentLon, targetLat!!, targetLon!!)
                    activeMarkLabel = "▼ Leeward ${dist}m"
                }
                else -> {
                    targetLat = null; targetLon = null
                    activeMarkLabel = ""
                }
            }

            if (targetLat != null && targetLon != null) {
                val bearingToTarget = bearingToMark(currentLat, currentLon, targetLat, targetLon)
                var angleToMark = bearingToTarget - currentCourse
                if (angleToMark > 180) angleToMark -= 360
                if (angleToMark < -180) angleToMark += 360
                val vmg = speedKnots * Math.cos(Math.toRadians(angleToMark.toDouble())).toFloat()
                textVMG.text = String.format("%.1f", abs(vmg))
                textVMG.setTextColor(
                    if (vmg > 0) 0xFF00DDAA.toInt() else 0xFFCC3333.toInt()
                )
                textMarkInfo.text = activeMarkLabel
                textMarkInfo.setTextColor(0xFF00CCAA.toInt())
            } else {
                textVMG.text = "--.-"
                updateMarkInfo()
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val alpha = 0.08f // lower = smoother but slower, higher = faster but noisier
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                accelerometerValues[0] = alpha * event.values[0] + (1 - alpha) * accelerometerValues[0]
                accelerometerValues[1] = alpha * event.values[1] + (1 - alpha) * accelerometerValues[1]
                accelerometerValues[2] = alpha * event.values[2] + (1 - alpha) * accelerometerValues[2]
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                magnetometerValues[0] = alpha * event.values[0] + (1 - alpha) * magnetometerValues[0]
                magnetometerValues[1] = alpha * event.values[1] + (1 - alpha) * magnetometerValues[1]
                magnetometerValues[2] = alpha * event.values[2] + (1 - alpha) * magnetometerValues[2]
            }
        }
        val rotationMatrix = FloatArray(9)
        val success = SensorManager.getRotationMatrix(
            rotationMatrix, null, accelerometerValues, magnetometerValues)
        if (success) {
            val orientation = FloatArray(3)
            // Use remapCoordinateSystem for landscape orientation
            val remappedMatrix = FloatArray(9)
            SensorManager.remapCoordinateSystem(
                rotationMatrix,
                SensorManager.AXIS_Y,
                SensorManager.AXIS_MINUS_X,
                remappedMatrix
            )
            SensorManager.getOrientation(remappedMatrix, orientation)
            currentHeading = ((Math.toDegrees(orientation[0].toDouble()) + 360) % 360).toFloat()
            textHeading.text = "${currentHeading.roundToInt()}°"
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}

    override fun onDestroy() {
        super.onDestroy()
        if (::locationManager.isInitialized) {
            locationManager.removeUpdates(this)
        }
        if (::sensorManager.isInitialized) {
            sensorManager.unregisterListener(this)
        }
        timerHandler.removeCallbacks(timerRunnable ?: return)
    }
}