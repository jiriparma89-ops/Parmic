package cz.parma.fit

import android.app.*
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.*
import android.provider.Settings
import android.speech.tts.TextToSpeech
import java.io.FileDescriptor
import java.io.PrintWriter

/** Only presents the user's running snapshot. Never writes the timer or confirms a workout. */
class TrainingService : Service() {
    companion object {
        private const val CHANNEL = "workout_clock"
        private const val UNAVAILABLE = "Český hlas není dostupný. Zkontroluj offline hlasy v nastavení Androidu."
        private const val INTERRUPTED = "Android nepovolil pokyny na pozadí. Časovač běží v aplikaci."

        private fun session(context: Context): GuidedSession? {
            val raw = context.diaryPrefs("guided_session_v1", MODE_PRIVATE)
                .getString("running", null) ?: return null
            val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
            return GuidedSession.decode(raw, boot)
        }

        // Called from visible UI only. Pausing also releases the partial wake lock.
        fun sync(context: Context) {
            val intent = Intent(context,TrainingService::class.java)
            val current = session(context)
            val running = current != null && !current.paused &&
                current.elapsed(SystemClock.elapsedRealtime()) < current.plan.totalSeconds
            runCatching {
                if (running) context.startForegroundService(intent) else context.stopService(intent)
            }.onFailure {
                context.diaryPrefs("guided_session_v1",MODE_PRIVATE)
                    .edit().putString("voiceStatus",INTERRUPTED).apply()
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { diaryPrefs("guided_session_v1", MODE_PRIVATE) }
    private var lock: PowerManager.WakeLock? = null
    private var tts: TextToSpeech? = null
    private var ready = false
    private var tone: ToneGenerator? = null
    private var snapshot: GuidedSession? = null
    private var interval = -1
    private var count = 0
    private val alerts = PulseAlerts()
    private val update = Runnable { tick() }
    private val finish = Runnable { stopSelf() }
    private val voiceEnabled get() = prefs.getBoolean("voice",true)
    private fun status(text: String) = prefs.edit().putString("voiceStatus",text).apply()

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val current = session(this)
        if (current == null || current.paused || current.elapsed(SystemClock.elapsedRealtime()) >= current.plan.totalSeconds) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        handler.removeCallbacks(finish)
        if (snapshot != current) interval = -1
        snapshot = current
        try {
            val channel = NotificationChannel(CHANNEL,"Tréninkový časovač", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
            val open = Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            startForeground(760, Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Parmic • trénink běží")
                .setContentText("Klepnutím se vrátíš k časovači.")
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this,760,open,PendingIntent.FLAG_IMMUTABLE))
                .build())
            if (lock == null) lock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Parmic:Training")
                .apply { setReferenceCounted(false) }
            val left = current.plan.totalSeconds - current.elapsed(SystemClock.elapsedRealtime())
            lock?.acquire((left.coerceIn(0,7200) + 10) * 1000L)
        } catch (_: RuntimeException) {
            status(INTERRUPTED)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (!voiceEnabled) {
            releaseVoice()
            status("Hlas je vypnutý.")
        } else if (tts == null) startVoice()
        tick()
        return START_STICKY
    }

    private fun startVoice() {
        status("Připravuji český hlas…")
        runCatching {
            tts = TextToSpeech(applicationContext) { code ->
                handler.post {
                    val engine = tts ?: return@post
                    ready = runCatching {
                        val voice = engine.voices?.firstOrNull {
                            it.locale.language == "cs" && !it.isNetworkConnectionRequired &&
                                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
                        }
                        code == TextToSpeech.SUCCESS && voice != null &&
                            engine.setVoice(voice) == TextToSpeech.SUCCESS
                    }.getOrDefault(false)
                    status(if (ready) "Český hlas • offline" else UNAVAILABLE)
                    val cue = snapshot?.let { trainingCue(it,SystemClock.elapsedRealtime()) }
                    if (ready && cue != null && cue.index == interval && cue.left >= 4) speak(cue)
                }
            }
        }.onFailure { status(UNAVAILABLE) }
    }

    private fun speak(cue: TrainingCue) {
        if (!ready || !voiceEnabled) return
        val result = runCatching {
            tts?.speak(cue.speech,TextToSpeech.QUEUE_FLUSH,null,"step-${cue.index}")
        }.getOrNull()
        if (result != TextToSpeech.SUCCESS) status(UNAVAILABLE)
    }

    private fun tick() {
        handler.removeCallbacks(update)
        val cue = snapshot?.let { trainingCue(it,SystemClock.elapsedRealtime()) } ?: return stopSelf()
        if (cue.index != interval) {
            interval = cue.index
            count++
            if (prefs.getBoolean("tones", true)) runCatching {
                if (tone == null) tone = ToneGenerator(AudioManager.STREAM_MUSIC,65)
                tone?.startTone(ToneGenerator.TONE_PROP_BEEP,120)
            }
            if (prefs.getBoolean("buzz", false)) runCatching {
                getSystemService(Vibrator::class.java)
                    .vibrate(VibrationEffect.createOneShot(180,VibrationEffect.DEFAULT_AMPLITUDE))
            }
            speak(cue)
        }
        if (cue.left == 0) {
            AntHeart.close()
            handler.postDelayed(finish,5000L)
            return
        }
        val now = SystemClock.elapsedRealtime()
        AntHeart.tick(this,now)
        val message = snapshot?.let {
            val step = it.plan.steps[cue.index]
            val main = if (step.cardio!=null) !it.plan.ceilingOnly(step)
                else cue.index == 1 || step.title.startsWith("Tempo •")
            alerts.during(now,AntHeart.pulse,it,main)
        }
        if (message != null && prefs.getString("mutePulse",null) != "true") {
            if (voiceEnabled && ready) runCatching {
                tts?.speak(message,TextToSpeech.QUEUE_ADD,null,"pulse-$now")
            }
            if (prefs.getBoolean("tones",true)) runCatching {
                tone?.startTone(ToneGenerator.TONE_PROP_BEEP2,220)
            }
        }
        handler.postDelayed(update,500L)
    }

    override fun dump(fd: FileDescriptor, writer: PrintWriter, args: Array<out String>) {
        val left = snapshot?.let { trainingCue(it,SystemClock.elapsedRealtime())?.left }
        writer.println("interval=$interval remaining=$left cues=$count wake=${lock?.isHeld} voice=$ready")
    }

    private fun releaseVoice() {
        ready = false
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        AntHeart.close()
        snapshot = null
        lock?.takeIf { it.isHeld }?.release()
        tone?.release()
        releaseVoice()
        super.onDestroy()
    }
}
