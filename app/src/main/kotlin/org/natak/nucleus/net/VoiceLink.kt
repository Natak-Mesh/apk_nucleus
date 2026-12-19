package org.natak.nucleus.net

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.LinkedBlockingDeque
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString

/** What the handset shows (web: voice.html DOM state). */
data class VoiceState(
  /** web: #h-ws — WebSocket open. */
  val linkUp: Boolean = false,
  val nodeId: String? = null,
  /** web: #h-hw — null until the daemon says. */
  val hardware: Boolean? = null,
  /** web: #ptt-warn — name of an unsupported PTT device. */
  val wrongPtt: String? = null,
  /** null = not loaded yet (web: "Loading channels…"). */
  val channels: List<Pair<Int, String>>? = null,
  val channel: Int? = null,
  /** "ip" | "stream" (| "lora" when set elsewhere). */
  val transport: String = "ip",
  /** web: streamInfo.enabled && streamInfo.ready */
  val streamOk: Boolean = false,
  /** web: renderTalkers labels. */
  val talkers: List<String> = emptyList(),
  /** web: .ptt-btn.talking — mic is open and PTT is down on the daemon. */
  val talking: Boolean = false,
  /** web: #banner (mic problems). */
  val banner: String? = null,
)

/**
 * The soft-PTT handset link (web: nucleusd/web/voice.html), talking to the
 * node's voice daemon over the `/voice-ws` WebSocket (nginx proxies it on :80,
 * so the app needs no HTTPS).
 *
 * Audio both ways is 16 kHz mono S16_LE in 20 ms frames (320 samples = 640
 * bytes), as binary messages. The daemon sends mixed RX audio continuously;
 * mic frames are only sent between `{"type":"ptt","down":true}` and
 * `{"type":"ptt","down":false}`.
 */
class VoiceLink {
  private val _state = MutableStateFlow(VoiceState())
  val state: StateFlow<VoiceState> = _state

  private val main = Handler(Looper.getMainLooper())
  private var api: NodeApi? = null

  /** True between open() and close(): reconnect while it is set. */
  @Volatile private var wanted = false

  /** Bumped on every connect/drop/close so callbacks of stale sockets are ignored. */
  @Volatile private var gen = 0
  @Volatile private var ws: WebSocket? = null
  private var player: Player? = null

  /** Physical TALK button state (web: pttHeld). */
  @Volatile private var held = false
  private var capture: Thread? = null

  // ── Connection (web: connect / onopen / onclose) ───────────────────
  /** Start the link and playback (page enter). */
  fun open(api: NodeApi) {
    close()
    this.api = api
    wanted = true
    player = Player().also { it.start() }
    connect()
  }

  /** Release PTT, close the socket and stop playback (page leave). */
  fun close() {
    wanted = false
    held = false
    gen++
    main.removeCallbacksAndMessages(null)
    val w = ws
    ws = null
    if (_state.value.talking) runCatching { w?.send("""{"type":"ptt","down":false}""") }
    runCatching { w?.close(1000, null) }
    player?.finish()
    player = null
    _state.value = VoiceState()
  }

  private fun connect() {
    if (!wanted) return
    val my = ++gen
    val listener =
      object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
          if (my != gen) return webSocket.cancel()
          _state.update { it.copy(linkUp = true) }
          webSocket.send("""{"type":"hello"}""")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
          if (my != gen) return
          runCatching { Json.parseToJsonElement(text) }.getOrNull()?.let { handleStatus(it) }
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
          if (my != gen) return
          player?.push(bytes.toByteArray())
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
          webSocket.close(1000, null)
          dropped(my)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = dropped(my)

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
          Log.w(TAG, "voice-ws failed: ${t.message}")
          dropped(my)
        }
      }
    ws = runCatching { api?.webSocket("/voice-ws", listener) }.getOrNull()
    if (ws == null) dropped(my)
  }

  /** web: ws.onclose — link down, TALK off, reconnect after 1.5 s. */
  private fun dropped(my: Int) {
    if (my != gen) return
    gen++
    ws = null
    _state.update { it.copy(linkUp = false, talking = false) }
    if (wanted) main.postDelayed({ connect() }, RECONNECT_MS)
  }

  // ── Server status (web: handleStatus) ──────────────────────────────
  private fun handleStatus(s: JsonElement) {
    // Status pushes are {"ok":true,...} without a "type"; skip others (e.g. "texts").
    val type = s["type"].str
    if (type != null && type != "status") return
    if (s["ok"].bool == false) return
    _state.update { st ->
      var n = st
      if (s["node_id"] != null) n = n.copy(nodeId = s["node_id"].js)
      if (s["hardware"] != null) n = n.copy(hardware = s["hardware"].truthy)
      n = n.copy(wrongPtt = if (s["wrong_ptt"].truthy) s["wrong_ptt"].js else null)
      val chs = s["channels"]
      if (chs is JsonArray) {
        n = n.copy(
          channels = chs.mapNotNull { c -> c["n"].int?.let { it to (c["label"].str ?: "") } },
          channel = s["channel"].int,
        )
      } else if (s["channel"] != null) {
        n = n.copy(channel = s["channel"].int)
      }
      s["transport"].str?.let { n = n.copy(transport = it) }
      if (s["stream"] != null) n = n.copy(streamOk = s["stream"]["enabled"].truthy && s["stream"]["ready"].truthy)
      n.copy(talkers = s["sources"].arr.map(::talkerLabel))
    }
  }

  // ── Transport / channel pickers (web: setTransport / selectChannel) ──
  fun setTransport(mode: String) {
    val st = _state.value
    val w = ws ?: return
    if (!st.linkUp || st.talking) return
    if (mode == "stream" && !st.streamOk) return
    w.send(jobj("type" to "transport", "mode" to mode).toString())
    _state.update { it.copy(transport = mode) } // optimistic; the status push confirms
  }

  fun selectChannel(n: Int) {
    val w = ws ?: return
    if (!_state.value.linkUp) return
    w.send(jobj("type" to "channel", "n" to n).toString())
    _state.update { it.copy(channel = n) }
  }

  /** web: banner(msg) — null hides it. */
  fun banner(text: String?) = _state.update { it.copy(banner = text) }

  // ── PTT (web: pttDown / pttUp / onMicData) ─────────────────────────
  /**
   * TALK pressed. The mic opens on a background thread; PTT goes down on the
   * daemon only once the mic is recording, and only if TALK is still held
   * (released during setup must not latch on). Call only with RECORD_AUDIO.
   */
  @Synchronized
  fun pttDown() {
    held = true
    if (ws == null || !_state.value.linkUp) return
    val prev = capture
    if (prev?.isAlive == true && _state.value.talking) return // already talking
    capture =
      Thread({
          prev?.join() // a previous mic session must release the mic first
          if (held) captureLoop()
        }, "voice-mic")
        .also { it.start() }
  }

  /** TALK released (also on page leave / app pause). */
  fun pttUp() {
    held = false
  }

  @SuppressLint("MissingPermission") // the handset page asks for RECORD_AUDIO before pttDown()
  private fun captureLoop() {
    val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
    val rec =
      try {
        // VOICE_COMMUNICATION = the platform's voice-call mic tuning
        // (web: echoCancellation / noiseSuppression / autoGainControl).
        AudioRecord(
          MediaRecorder.AudioSource.VOICE_COMMUNICATION,
          RATE,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
          maxOf(min, FRAME_BYTES * 4),
        )
      } catch (e: Exception) {
        banner("Microphone unavailable: ${e.message}")
        return
      }
    if (rec.state != AudioRecord.STATE_INITIALIZED) {
      rec.release()
      banner("Microphone unavailable (permission denied or in use)")
      return
    }
    val fx = voiceEffects(rec.audioSessionId)
    var down = false
    try {
      rec.startRecording()
      if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
        banner("Microphone could not start (in use by another app?)")
        return
      }
      banner(null)
      val w = ws
      if (!held || w == null) return
      down = w.send("""{"type":"ptt","down":true}""")
      _state.update { it.copy(talking = down) }
      val buf = ByteArray(FRAME_BYTES)
      while (held) {
        var off = 0
        while (off < FRAME_BYTES) {
          val n = rec.read(buf, off, FRAME_BYTES - off)
          if (n <= 0) break
          off += n
        }
        if (off < FRAME_BYTES) {
          banner("Microphone read error")
          break
        }
        // Socket dropped (or replaced by a reconnect): stop; PTT is gone with it.
        if (ws !== w || !w.send(buf.toByteString(0, FRAME_BYTES))) {
          down = false
          break
        }
      }
    } catch (e: Exception) {
      Log.w(TAG, "mic: ${e.message}")
      banner("Microphone error: ${e.message}")
    } finally {
      if (down) ws?.send("""{"type":"ptt","down":false}""")
      _state.update { it.copy(talking = false) }
      runCatching { rec.stop() }
      rec.release()
      fx.forEach { runCatching { it.release() } }
    }
  }

  /** Echo cancel / noise suppress / AGC on the mic session where the phone has them. */
  private fun voiceEffects(session: Int): List<AudioEffect> {
    val out = mutableListOf<AudioEffect>()
    runCatching { if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(session)?.let { out += it } }
    runCatching { if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(session)?.let { out += it } }
    runCatching { if (AutomaticGainControl.isAvailable()) AutomaticGainControl.create(session)?.let { out += it } }
    out.forEach { runCatching { it.enabled = true } }
    return out
  }

  /**
   * RX playback (web: handleAudio / schedulePlayback). Frames queue up; play
   * starts once JITTER_FRAMES are buffered and re-primes after an underrun.
   * The queue is capped at 2x so playback stays live (drop the oldest).
   */
  private class Player : Thread("voice-play") {
    private val q = LinkedBlockingDeque<ByteArray>()
    @Volatile private var run = true

    fun push(frame: ByteArray) {
      if (!run) return
      q.offerLast(frame)
      while (q.size > JITTER_FRAMES * 2) q.pollFirst()
    }

    fun finish() {
      run = false
      interrupt()
    }

    override fun run() {
      val min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
      val track =
        try {
          AudioTrack.Builder()
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA) // loudspeaker, media volume
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            )
            .setAudioFormat(
              AudioFormat.Builder()
                .setSampleRate(RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            )
            .setBufferSizeInBytes(maxOf(min, FRAME_BYTES * JITTER_FRAMES))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
        } catch (e: Exception) {
          Log.w(TAG, "speaker: ${e.message}")
          return
        }
      try {
        track.play()
        var primed = false
        while (run) {
          if (!primed) {
            if (q.size < JITTER_FRAMES) {
              sleep(5)
              continue
            }
            primed = true
          }
          val f = q.poll(100, TimeUnit.MILLISECONDS)
          if (f == null) {
            primed = false // underrun: rebuffer
            continue
          }
          track.write(f, 0, f.size)
        }
      } catch (_: InterruptedException) {
      } catch (e: Exception) {
        Log.w(TAG, "playback: ${e.message}")
      } finally {
        runCatching { track.stop() }
        track.release()
      }
    }
  }

  companion object {
    private const val TAG = "NucleusVoice"
    const val RATE = 16000
    const val FRAME_SAMPLES = 320 // 20 ms @ 16 kHz
    const val FRAME_BYTES = FRAME_SAMPLES * 2
    const val JITTER_FRAMES = 4 // ~80 ms
    const val RECONNECT_MS = 1500L

    /** web: renderTalkers — node id, "lora", or "lora-<short name | n>". */
    fun talkerLabel(id: JsonElement): String {
      val p = id as? JsonPrimitive ?: return id.toString()
      if (!p.isString) return "Node ${p.js}"
      val s = p.content
      if (s == "lora") return "LoRa voice"
      if (s.startsWith("lora-")) {
        val who = s.substring(5)
        return (if (who.isNotEmpty() && who.all { it.isDigit() }) "Node $who" else who) + " (LoRa)"
      }
      return "Node $s"
    }
  }
}
