package dev.gattiboni.sb3lat;

import android.app.Activity;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioMixerAttributes;
import android.media.AudioTimestamp;
import android.media.AudioTrack;
import android.media.midi.MidiDevice;
import android.media.midi.MidiDeviceInfo;
import android.media.midi.MidiManager;
import android.media.midi.MidiOutputPort;
import android.media.midi.MidiReceiver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * T1 (D23): latencia de audio por USB na DDJ-SB3.
 * Toca um clique quando chega uma nota MIDI da controladora (CUE, PLAY, pads)
 * ou quando o quadrado da tela e tocado. Seis modos de saida para comparar.
 */
public class MainActivity extends Activity {

    static { System.loadLibrary("t1"); }

    private native String nStart(int deviceId, int channels, boolean exclusive, int maskMode);
    private native void nStop();
    private native void nTrigger();
    private native String nStats();

    private static final String TAG = "T1LAT";
    private static final int RATE = 44100;
    private static final int CLICK_FRAMES = 1323;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private AudioManager am;
    private TextView status;
    private String header = "Escolha um modo. Depois aperte CUE ou PLAY na SB3, ou toque no quadrado.";
    private String modeName = "";
    private volatile boolean nativeMode;
    private volatile String lastMidi = "nenhuma mensagem ainda";
    private volatile int triggers;
    private int ticks;

    // ---- motor AudioTrack ----
    private AudioTrack track;
    private Thread thread;
    private volatile boolean running;
    private final AtomicBoolean trig = new AtomicBoolean(false);
    private volatile long written;
    private int atRate = RATE;
    private int atChunk = 192;
    private int atLastUnderruns;
    private AudioAttributes mixerAttrs;
    private AudioDeviceInfo mixerDevice;

    // ---- MIDI ----
    private MidiManager midi;
    private MidiDevice midiDevice;
    private MidiOutputPort midiPort;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        am = getSystemService(AudioManager.class);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(32, 32, 32, 32);

        LinearLayout r1 = row();
        r1.addView(btn("1 · AudioTrack 2 canais", () -> startTrack("1 · AudioTrack 2 canais", 2, false)));
        r1.addView(btn("2 · AudioTrack 4 canais", () -> startTrack("2 · AudioTrack 4 canais", 4, false)));
        r1.addView(btn("3 · AudioTrack 4 canais + mixer preferido", () -> startTrack("3 · AudioTrack 4 canais + mixer preferido", 4, true)));
        root.addView(r1);
        LinearLayout r2 = row();
        r2.addView(btn("4 · AAudio 2 canais exclusivo", () -> startNative("4 · AAudio 2 canais exclusivo", 2, true, 0)));
        r2.addView(btn("5 · AAudio 4 canais exclusivo", () -> startNative("5 · AAudio 4 canais exclusivo", 4, true, 0)));
        r2.addView(btn("6 · AAudio 4 canais compartilhado", () -> startNative("6 · AAudio 4 canais compartilhado", 4, false, 0)));
        r2.addView(btn("7 · AAudio 4 canais exclusivo (quad)", () -> startNative("7 · AAudio 4 canais exclusivo (quad)", 4, true, 1)));
        r2.addView(btn("PARAR", () -> { stopAll(); header = "Parado."; }));
        root.addView(r2);

        Button pad = new Button(this);
        pad.setText("TOQUE AQUI PARA O CLIQUE");
        pad.setTextSize(22);
        pad.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) fire();
            return false;
        });
        root.addView(pad, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 220));

        status = new TextView(this);
        status.setTextSize(15);
        status.setTypeface(android.graphics.Typeface.MONOSPACE);
        status.setPadding(0, 24, 0, 0);
        ScrollView sc = new ScrollView(this);
        sc.addView(status);
        root.addView(sc);
        setContentView(root);

        openMidi();
        ui.post(this::refresh);
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER);
        return r;
    }

    private Button btn(String label, Runnable action) {
        Button x = new Button(this);
        x.setText(label);
        x.setTextSize(14);
        x.setAllCaps(false);
        x.setOnClickListener(v -> action.run());
        return x;
    }

    private void fire() {
        triggers++;
        if (nativeMode) nTrigger(); else trig.set(true);
    }

    private AudioDeviceInfo findUsb() {
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            if (d.getType() == AudioDeviceInfo.TYPE_USB_DEVICE || d.getType() == AudioDeviceInfo.TYPE_USB_HEADSET) return d;
        }
        return null;
    }

    // ================= AAudio =================
    private void startNative(String name, int channels, boolean exclusive, int maskMode) {
        stopAll();
        AudioDeviceInfo usb = findUsb();
        if (usb == null) { header = "ERRO: SB3 nao encontrada como saida de audio USB."; return; }
        modeName = name;
        String rep = nStart(usb.getId(), channels, exclusive, maskMode);
        nativeMode = !rep.startsWith("ERRO");
        header = "MODO " + name + "\n" + rep;
        Log.i(TAG, header);
    }

    // ================= AudioTrack =================
    private void startTrack(String name, int channels, boolean preferMixer) {
        stopAll();
        AudioDeviceInfo usb = findUsb();
        if (usb == null) { header = "ERRO: SB3 nao encontrada como saida de audio USB."; return; }
        modeName = name;
        StringBuilder rep = new StringBuilder("MODO " + name + "\n");
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setSpatializationBehavior(AudioAttributes.SPATIALIZATION_BEHAVIOR_NEVER)
                    .build();
            AudioFormat fmt;
            if (preferMixer) {
                List<AudioMixerAttributes> sup = am.getSupportedMixerAttributes(usb);
                rep.append("  atributos de mixer da placa: ").append(sup.size()).append("\n");
                AudioMixerAttributes chosen = null;
                for (AudioMixerAttributes m : sup) {
                    AudioFormat f = m.getFormat();
                    rep.append("    canais ").append(f.getChannelCount()).append(" | taxa ").append(f.getSampleRate())
                            .append(" | encoding ").append(f.getEncoding())
                            .append(" | comportamento ").append(m.getMixerBehavior() == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT ? "bit-perfect" : "padrao").append("\n");
                    boolean better = chosen == null || (m.getMixerBehavior() == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
                            && chosen.getMixerBehavior() != AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT);
                    if (f.getChannelCount() == channels && supportedEncoding(f.getEncoding()) && better) chosen = m;
                }
                if (chosen == null) {
                    header = rep.append("  ERRO: a placa nao oferece atributo de mixer com ").append(channels).append(" canais.").toString();
                    Log.i(TAG, header);
                    return;
                }
                boolean ok = am.setPreferredMixerAttributes(attrs, usb, chosen);
                mixerAttrs = attrs;
                mixerDevice = usb;
                rep.append("  setPreferredMixerAttributes: ").append(ok).append(" (")
                        .append(chosen.getMixerBehavior() == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT ? "bit-perfect" : "padrao").append(")\n");
                fmt = chosen.getFormat();
            } else {
                AudioFormat.Builder fb = new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE);
                if (channels == 2) fb.setChannelMask(AudioFormat.CHANNEL_OUT_STEREO); else fb.setChannelIndexMask(0xF);
                fmt = fb.build();
            }
            final int enc = fmt.getEncoding();
            final int ch = fmt.getChannelCount();
            atRate = fmt.getSampleRate();
            int burst = 192;
            try { burst = Integer.parseInt(am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)); } catch (Exception ignored) { }
            atChunk = Math.max(48, Math.min(256, burst));
            track = new AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(fmt)
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(atChunk * 4 * ch * bytesPer(enc))
                    .build();
            track.setPreferredDevice(usb);
            track.setBufferSizeInFrames(atChunk * 2);
            written = 0;
            atLastUnderruns = 0;
            running = true;
            track.play();
            final AudioTrack t = track;
            thread = new Thread(() -> render(t, ch, enc), "t1-audiotrack");
            thread.start();
            rep.append("  AudioTrack aberto | taxa ").append(atRate).append(" | canais ").append(ch).append(" | encoding ").append(enc)
                    .append("\n  desempenho: ").append(perfName(t.getPerformanceMode()))
                    .append(" | pedaco de escrita ").append(atChunk).append(" quadros")
                    .append(" | buffer ").append(t.getBufferSizeInFrames()).append(" | capacidade ").append(t.getBufferCapacityInFrames());
            nativeMode = false;
            header = rep.toString();
        } catch (Exception e) {
            header = rep.append("  ERRO: ").append(e).toString();
            stopAll();
        }
        Log.i(TAG, header);
    }

    private static boolean supportedEncoding(int enc) {
        return enc == AudioFormat.ENCODING_PCM_16BIT || enc == AudioFormat.ENCODING_PCM_FLOAT
                || enc == AudioFormat.ENCODING_PCM_24BIT_PACKED || enc == AudioFormat.ENCODING_PCM_32BIT;
    }

    private static int bytesPer(int enc) {
        if (enc == AudioFormat.ENCODING_PCM_16BIT) return 2;
        if (enc == AudioFormat.ENCODING_PCM_24BIT_PACKED) return 3;
        return 4;
    }

    private static String perfName(int m) {
        if (m == AudioTrack.PERFORMANCE_MODE_LOW_LATENCY) return "BAIXA LATENCIA";
        if (m == AudioTrack.PERFORMANCE_MODE_POWER_SAVING) return "economia";
        return "nenhum (caminho normal)";
    }

    private void render(AudioTrack t, int ch, int enc) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
        final int n = atChunk;
        final int bps = bytesPer(enc);
        short[] s16 = enc == AudioFormat.ENCODING_PCM_16BIT ? new short[n * ch] : null;
        float[] f32 = enc == AudioFormat.ENCODING_PCM_FLOAT ? new float[n * ch] : null;
        byte[] raw = (s16 == null && f32 == null) ? new byte[n * ch * bps] : null;
        int clickPos = -1;
        while (running) {
            if (trig.getAndSet(false)) clickPos = 0;
            for (int i = 0; i < n; i++) {
                float s = 0f;
                if (clickPos >= 0) {
                    s = (float) (0.5 * Math.sin(2 * Math.PI * 1000.0 * clickPos / atRate) * Math.exp(-clickPos / 300.0));
                    if (++clickPos >= CLICK_FRAMES) clickPos = -1;
                }
                for (int c = 0; c < ch; c++) {
                    int k = i * ch + c;
                    if (s16 != null) {
                        s16[k] = (short) (s * 32767f);
                    } else if (f32 != null) {
                        f32[k] = s;
                    } else if (bps == 3) {
                        int v = (int) (s * 8388607f);
                        raw[k * 3] = (byte) v; raw[k * 3 + 1] = (byte) (v >> 8); raw[k * 3 + 2] = (byte) (v >> 16);
                    } else {
                        int v = (int) (s * 2147483647.0);
                        raw[k * 4] = (byte) v; raw[k * 4 + 1] = (byte) (v >> 8); raw[k * 4 + 2] = (byte) (v >> 16); raw[k * 4 + 3] = (byte) (v >> 24);
                    }
                }
            }
            int w;
            if (s16 != null) w = t.write(s16, 0, s16.length, AudioTrack.WRITE_BLOCKING);
            else if (f32 != null) w = t.write(f32, 0, f32.length, AudioTrack.WRITE_BLOCKING);
            else w = t.write(raw, 0, raw.length, AudioTrack.WRITE_BLOCKING);
            if (w < 0) { Log.e(TAG, "write falhou: " + w); break; }
            written += n;
        }
    }

    private String trackStats() {
        AudioTrack t = track;
        if (t == null) return "";
        int buf = t.getBufferSizeInFrames();
        int und = t.getUnderrunCount();
        if (und > atLastUnderruns) {
            t.setBufferSizeInFrames(buf + atChunk);
            atLastUnderruns = und;
        }
        String lat = "sem dado";
        AudioTimestamp ts = new AudioTimestamp();
        if (t.getTimestamp(ts)) {
            double ms = (written - ts.framePosition) * 1000.0 / atRate - (System.nanoTime() - ts.nanoTime) / 1e6;
            lat = String.format("%.1f ms", ms);
        }
        AudioDeviceInfo r = t.getRoutedDevice();
        return String.format("  buffer %d quadros (%.1f ms) | falhas %d | latencia informada %s | saida: %s",
                buf, buf * 1000.0 / atRate, und, lat, r == null ? "?" : r.getProductName());
    }

    private void stopAll() {
        nStop();
        nativeMode = false;
        running = false;
        if (thread != null) {
            try { thread.join(800); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            thread = null;
        }
        if (track != null) {
            try { track.pause(); track.flush(); } catch (IllegalStateException ignored) { }
            track.release();
            track = null;
        }
        if (mixerAttrs != null && mixerDevice != null) {
            try { am.clearPreferredMixerAttributes(mixerAttrs, mixerDevice); } catch (Exception e) { Log.w(TAG, "clear mixer: " + e); }
            mixerAttrs = null;
            mixerDevice = null;
        }
        modeName = "";
    }

    // ================= MIDI =================
    private void openMidi() {
        midi = getSystemService(MidiManager.class);
        if (midi == null) { lastMidi = "MIDI indisponivel neste aparelho"; return; }
        MidiDeviceInfo pick = null;
        for (MidiDeviceInfo info : midi.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM)) {
            if (info.getOutputPortCount() > 0 && info.getType() == MidiDeviceInfo.TYPE_USB) pick = info;
        }
        if (pick == null) { lastMidi = "SB3 nao encontrada como MIDI"; return; }
        midi.openDevice(pick, device -> {
            if (device == null) { lastMidi = "falha ao abrir o MIDI"; return; }
            midiDevice = device;
            midiPort = device.openOutputPort(0);
            if (midiPort == null) { lastMidi = "porta MIDI ocupada"; return; }
            midiPort.connect(new MidiReceiver() {
                @Override
                public void onSend(byte[] msg, int offset, int count, long timestamp) {
                    int end = offset + count;
                    int i = offset;
                    while (i < end) {
                        int st = msg[i] & 0xFF;
                        int len = (st >= 0xC0 && st <= 0xDF) ? 2 : (st >= 0x80 && st <= 0xEF) ? 3 : 1;
                        if (i + len > end) break;
                        if ((st & 0xF0) == 0x90 && (msg[i + 2] & 0xFF) > 0) {
                            fire();
                            lastMidi = String.format("nota %02X %02X %02X", st, msg[i + 1] & 0xFF, msg[i + 2] & 0xFF);
                        }
                        i += len;
                    }
                }
            });
            lastMidi = "MIDI aberto, aguardando nota";
        }, ui);
    }

    // ================= tela =================
    private void refresh() {
        String stats = nativeMode ? nStats() : trackStats();
        String text = header + (stats.isEmpty() ? "" : "\n" + stats)
                + "\n\nMIDI: " + lastMidi + " | cliques disparados: " + triggers;
        status.setText(text);
        if (++ticks % 5 == 0 && !stats.isEmpty()) Log.i(TAG, modeName + " ::" + stats + " | cliques " + triggers);
        ui.postDelayed(this::refresh, 400);
    }

    @Override
    protected void onDestroy() {
        stopAll();
        try { if (midiPort != null) midiPort.close(); if (midiDevice != null) midiDevice.close(); } catch (Exception ignored) { }
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
