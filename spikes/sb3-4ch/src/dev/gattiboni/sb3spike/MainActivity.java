package dev.gattiboni.sb3spike;

import android.app.Activity;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Arrays;

/**
 * Teste go/no-go: o Android entrega 4 canais independentes para a DDJ-SB3?
 * Canais 0-1 = tom grave (220 Hz). Canais 2-3 = tom agudo (880 Hz).
 */
public class MainActivity extends Activity {

    private static final String TAG = "SB3SPIKE";
    private static final int RATE = 44100;
    private static final int CHANNELS = 4;
    private static final int CHANNEL_INDEX_MASK = 0xF;
    private static final double AMPLITUDE = 0.25 * Short.MAX_VALUE;
    private static final int FRAMES_PER_WRITE = 1024;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean pairAOn;
    private volatile boolean pairBOn;
    private volatile boolean running;
    private Thread worker;
    private AudioTrack track;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(48, 48, 48, 48);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.addView(button("GRAVE nos canais 1-2", () -> start(true, false)));
        row.addView(button("AGUDO nos canais 3-4", () -> start(false, true)));
        row.addView(button("OS DOIS juntos", () -> start(true, true)));
        row.addView(button("PARAR", this::stop));
        root.addView(row);

        status = new TextView(this);
        status.setTextSize(16);
        status.setPadding(0, 32, 0, 0);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(status);
        root.addView(scroll);

        setContentView(root);
        show("Pronto.\n\n" + describeOutputs());
    }

    private Button button(String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(18);
        b.setPadding(32, 48, 32, 48);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private AudioDeviceInfo findUsbOutput() {
        AudioManager am = getSystemService(AudioManager.class);
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            if (d.getType() == AudioDeviceInfo.TYPE_USB_DEVICE
                    || d.getType() == AudioDeviceInfo.TYPE_USB_HEADSET) {
                return d;
            }
        }
        return null;
    }

    private String describeOutputs() {
        AudioManager am = getSystemService(AudioManager.class);
        StringBuilder sb = new StringBuilder("Saidas de audio vistas pelo Android:\n");
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            sb.append("- tipo ").append(d.getType())
                    .append(" | ").append(d.getProductName())
                    .append(" | canais ").append(Arrays.toString(d.getChannelCounts()))
                    .append(" | indexMasks ").append(Arrays.toString(d.getChannelIndexMasks()))
                    .append(" | taxas ").append(Arrays.toString(d.getSampleRates()))
                    .append("\n");
        }
        return sb.toString();
    }

    private void start(boolean pairA, boolean pairB) {
        stop();
        AudioDeviceInfo usb = findUsbOutput();
        if (usb == null) {
            show("ERRO: nenhuma saida USB encontrada. A SB3 esta plugada?\n\n" + describeOutputs());
            return;
        }
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setSpatializationBehavior(AudioAttributes.SPATIALIZATION_BEHAVIOR_NEVER)
                    .build();
            AudioFormat format = new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE)
                    .setChannelIndexMask(CHANNEL_INDEX_MASK)
                    .build();
            int bufferBytes = FRAMES_PER_WRITE * CHANNELS * 2 * 8;
            track = new AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            boolean preferred = track.setPreferredDevice(usb);
            pairAOn = pairA;
            pairBOn = pairB;
            running = true;
            track.play();
            final AudioTrack t = track;
            worker = new Thread(() -> render(t), "sb3-spike-audio");
            worker.start();

            final String mode = (pairA ? "GRAVE 1-2 " : "") + (pairB ? "AGUDO 3-4" : "");
            ui.postDelayed(() -> {
                if (track != t) return;
                AudioDeviceInfo routed = t.getRoutedDevice();
                String msg = "TOCANDO: " + mode
                        + "\npreferredDevice aceito: " + preferred
                        + "\ncanais da trilha: " + t.getChannelCount()
                        + "\ntaxa da trilha: " + t.getSampleRate()
                        + "\nroteado para: " + (routed == null ? "null" : routed.getProductName()
                        + " (tipo " + routed.getType() + ")")
                        + "\n\n" + describeOutputs();
                Log.i(TAG, msg);
                show(msg);
            }, 500);
        } catch (Exception e) {
            Log.e(TAG, "falha ao abrir trilha de 4 canais", e);
            show("ERRO ao abrir trilha de 4 canais:\n" + e + "\n\n" + describeOutputs());
            stop();
        }
    }

    private void render(AudioTrack t) {
        short[] buf = new short[FRAMES_PER_WRITE * CHANNELS];
        double phaseA = 0;
        double phaseB = 0;
        final double stepA = 2 * Math.PI * 220.0 / RATE;
        final double stepB = 2 * Math.PI * 880.0 / RATE;
        while (running) {
            for (int i = 0; i < FRAMES_PER_WRITE; i++) {
                short a = pairAOn ? (short) (Math.sin(phaseA) * AMPLITUDE) : 0;
                short b = pairBOn ? (short) (Math.sin(phaseB) * AMPLITUDE) : 0;
                buf[i * CHANNELS] = a;
                buf[i * CHANNELS + 1] = a;
                buf[i * CHANNELS + 2] = b;
                buf[i * CHANNELS + 3] = b;
                phaseA += stepA;
                phaseB += stepB;
                if (phaseA > 2 * Math.PI) phaseA -= 2 * Math.PI;
                if (phaseB > 2 * Math.PI) phaseB -= 2 * Math.PI;
            }
            int written = t.write(buf, 0, buf.length);
            if (written < 0) {
                Log.e(TAG, "write falhou: " + written);
                ui.post(() -> show("ERRO: AudioTrack.write retornou " + written));
                break;
            }
        }
    }

    private void stop() {
        running = false;
        if (worker != null) {
            try {
                worker.join(1000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            worker = null;
        }
        if (track != null) {
            try {
                track.pause();
                track.flush();
            } catch (IllegalStateException ignored) {
                // trilha ja estava parada
            }
            track.release();
            track = null;
        }
        if (status != null) show("Parado.\n\n" + describeOutputs());
    }

    private void show(String text) {
        status.setText(text);
    }

    @Override
    protected void onPause() {
        super.onPause();
        stop();
    }
}
