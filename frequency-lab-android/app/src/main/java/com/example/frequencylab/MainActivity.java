package com.example.frequencylab;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.AudioManager;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

import java.util.Locale;

public class MainActivity extends Activity {
    private static final int MIC_PERMISSION_REQUEST = 91;
    private static final int OUTPUT_SAMPLE_RATE = 48000;
    private static final int MIN_HZ = 20;
    private static final int MAX_HZ = 22000;

    private volatile boolean playing = false;
    private volatile double currentFrequency = 21000.0;
    private volatile double amplitude = 0.04;
    private AudioTrack audioTrack;
    private Thread audioThread;
    private Thread scanThread;

    private TextView frequencyValue;
    private TextView playbackStatus;
    private TextView deviceInfo;
    private TextView micInfo;
    private TextView minResult;
    private TextView maxResult;
    private TextView scanStatus;
    private EditText frequencyInput;
    private SeekBar frequencySlider;
    private SeekBar volumeSlider;
    private Button playButton;
    private Button stopButton;
    private Button scanButton;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(13, 20, 36));
        getWindow().setNavigationBarColor(Color.rgb(13, 20, 36));
        buildUi();
        updateFrequency(21000);
        int nativeRate = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
        deviceInfo.setText(String.format(Locale.US,
                "端末の標準出力レート：約 %,d Hz\n出力の理論上限：約 %,d Hz（実スピーカーの音響上限とは異なります）",
                nativeRate, nativeRate / 2));
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(22), dp(18), dp(30));
        page.setBackgroundColor(Color.rgb(11, 16, 31));
        scroll.addView(page);

        TextView title = text("Frequency Lab", 29, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        page.addView(title);
        TextView subtitle = text("スマホで周波数を指定して音を再生", 13, Color.rgb(166, 180, 205), false);
        subtitle.setGravity(Gravity.CENTER);
        addGap(page, 4);
        page.addView(subtitle);

        LinearLayout mainCard = card();
        addGap(page, 20);
        page.addView(mainCard);
        frequencyValue = text("21,000 Hz", 42, Color.WHITE, true);
        frequencyValue.setGravity(Gravity.CENTER);
        mainCard.addView(frequencyValue);
        playbackStatus = text("● 停止中", 13, Color.rgb(165, 180, 205), false);
        playbackStatus.setGravity(Gravity.CENTER);
        mainCard.addView(playbackStatus);

        addGap(mainCard, 16);
        mainCard.addView(text("周波数（20～22,000 Hz）", 14, Color.WHITE, true));
        frequencyInput = new EditText(this);
        frequencyInput.setSingleLine(true);
        frequencyInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        frequencyInput.setImeOptions(EditorInfo.IME_ACTION_DONE);
        frequencyInput.setText("21000");
        frequencyInput.setTextColor(Color.WHITE);
        frequencyInput.setTextSize(20);
        frequencyInput.setPadding(dp(12), dp(9), dp(12), dp(9));
        frequencyInput.setBackground(roundRect(Color.rgb(10, 19, 36), Color.rgb(52, 70, 101), 12));
        mainCard.addView(frequencyInput, matchWrap());
        frequencySlider = new SeekBar(this);
        frequencySlider.setMax(MAX_HZ - MIN_HZ);
        frequencySlider.setProgress(21000 - MIN_HZ);
        frequencySlider.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.rgb(120, 169, 255)));
        frequencySlider.setThumbTintList(android.content.res.ColorStateList.valueOf(Color.rgb(145, 190, 255)));
        mainCard.addView(frequencySlider, matchWrap());
        LinearLayout bounds = new LinearLayout(this);
        bounds.setOrientation(LinearLayout.HORIZONTAL);
        TextView lo = text("20 Hz", 11, Color.LTGRAY, false);
        TextView hi = text("22,000 Hz", 11, Color.LTGRAY, false);
        bounds.addView(lo, new LinearLayout.LayoutParams(0, -2, 1));
        hi.setGravity(Gravity.RIGHT);
        bounds.addView(hi, new LinearLayout.LayoutParams(0, -2, 1));
        mainCard.addView(bounds);

        frequencyInput.setOnEditorActionListener((v, actionId, event) -> {
            applyInputFrequency();
            frequencyInput.clearFocus();
            return true;
        });
        frequencyInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) applyInputFrequency();
        });
        frequencySlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) updateFrequency(progress + MIN_HZ);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        addGap(mainCard, 14);
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        playButton = button("▶ 再生", Color.rgb(119, 169, 255), Color.rgb(8, 18, 36));
        stopButton = button("■ 停止", Color.rgb(42, 56, 80), Color.WHITE);
        controls.addView(playButton, new LinearLayout.LayoutParams(0, dp(52), 1));
        LinearLayout.LayoutParams stopParams = new LinearLayout.LayoutParams(0, dp(52), 1);
        stopParams.leftMargin = dp(8);
        controls.addView(stopButton, stopParams);
        mainCard.addView(controls);
        playButton.setOnClickListener(v -> startTone());
        stopButton.setOnClickListener(v -> stopTone());

        LinearLayout testCard = card();
        addGap(page, 14);
        page.addView(testCard);
        testCard.addView(text("周波数プリセット", 17, Color.WHITE, true));
        String[] presets = {"1 kHz", "10 kHz", "18 kHz", "20 kHz", "20.5 kHz", "21 kHz", "21.5 kHz", "22 kHz"};
        int[] values = {1000, 10000, 18000, 20000, 20500, 21000, 21500, 22000};
        for (int row = 0; row < 4; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            addGap(testCard, 7);
            for (int col = 0; col < 2; col++) {
                int index = row * 2 + col;
                Button preset = button(presets[index], Color.rgb(29, 43, 69), Color.WHITE);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1);
                if (col == 1) lp.leftMargin = dp(8);
                line.addView(preset, lp);
                preset.setOnClickListener(v -> updateFrequency(values[index]));
            }
            testCard.addView(line);
        }

        LinearLayout volumeCard = card();
        addGap(page, 14);
        page.addView(volumeCard);
        LinearLayout volumeHeader = new LinearLayout(this);
        volumeHeader.setOrientation(LinearLayout.HORIZONTAL);
        TextView volumeTitle = text("音量", 16, Color.WHITE, true);
        TextView volumeValue = text("4%", 16, Color.WHITE, true);
        volumeHeader.addView(volumeTitle, new LinearLayout.LayoutParams(0, -2, 1));
        volumeValue.setGravity(Gravity.RIGHT);
        volumeHeader.addView(volumeValue);
        volumeCard.addView(volumeHeader);
        volumeSlider = new SeekBar(this);
        volumeSlider.setMax(10);
        volumeSlider.setProgress(4);
        volumeSlider.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.rgb(120, 169, 255)));
        volumeSlider.setThumbTintList(android.content.res.ColorStateList.valueOf(Color.rgb(145, 190, 255)));
        volumeCard.addView(volumeSlider);
        volumeSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                amplitude = value / 100.0;
                volumeValue.setText(value + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        addGap(volumeCard, 8);
        volumeCard.addView(text("純音（サイン波）のみを出力します。アプリ内レベル上限は10%。端末本体のメディア音量も低くしてください。", 12, Color.rgb(165, 180, 205), false));

        LinearLayout scanCard = card();
        addGap(page, 14);
        page.addView(scanCard);
        scanCard.addView(text("マイク周波数レンジ測定", 17, Color.WHITE, true));
        addGap(scanCard, 6);
        scanCard.addView(text("内蔵スピーカーから低レベルの純音を順に出し、マイク入力のスペクトルで検出します。特に20.5～22kHzの超音波帯も細かく確認します。結果はスピーカー＋マイク＋OS音声処理を合わせた測定です。", 12, Color.rgb(165, 180, 205), false));
        addGap(scanCard, 12);
        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.HORIZONTAL);
        minResult = text("最小：未測定", 15, Color.WHITE, true);
        maxResult = text("最大：未測定", 15, Color.WHITE, true);
        results.addView(minResult, new LinearLayout.LayoutParams(0, -2, 1));
        results.addView(maxResult, new LinearLayout.LayoutParams(0, -2, 1));
        scanCard.addView(results);
        addGap(scanCard, 8);
        scanStatus = text("まだ測定していません。", 12, Color.rgb(165, 180, 205), false);
        scanCard.addView(scanStatus);
        addGap(scanCard, 10);
        scanButton = button("マイク周波数を測定", Color.rgb(48, 76, 122), Color.WHITE);
        scanCard.addView(scanButton, matchWrap());
        scanButton.setOnClickListener(v -> requestAndStartScan());

        LinearLayout infoCard = card();
        addGap(page, 14);
        page.addView(infoCard);
        infoCard.addView(text("端末のオーディオ情報", 16, Color.WHITE, true));
        addGap(infoCard, 6);
        deviceInfo = text("", 12, Color.rgb(165, 180, 205), false);
        infoCard.addView(deviceInfo);
        addGap(infoCard, 8);
        micInfo = text("マイク情報：測定開始後に調査します。", 12, Color.rgb(165, 180, 205), false);
        infoCard.addView(micInfo);
        addGap(infoCard, 10);
        infoCard.addView(text("20kHz超は一般に聞こえにくい超音波帯ですが、聴覚・スピーカーの歪み・周辺機器により可聴成分が出る場合があります。不可聴を保証できません。耳や動物に向けず、低音量で短時間だけ測定してください。", 12, Color.rgb(238, 205, 139), false));

        TextView foot = text("端末内で音声を生成します。ネット接続は不要です。", 11, Color.rgb(120, 136, 163), false);
        foot.setGravity(Gravity.CENTER);
        addGap(page, 16);
        page.addView(foot);
        setContentView(scroll);
    }

    private void applyInputFrequency() {
        String value = frequencyInput.getText().toString().trim();
        if (value.isEmpty()) return;
        try {
            int hz = Integer.parseInt(value);
            updateFrequency(hz);
        } catch (NumberFormatException ignored) {
            updateFrequency((int) currentFrequency);
        }
    }

    private void updateFrequency(int requested) {
        int hz = Math.max(MIN_HZ, Math.min(MAX_HZ, requested));
        currentFrequency = hz;
        if (frequencyValue != null) frequencyValue.setText(String.format(Locale.US, "%,d Hz", hz));
        if (frequencyInput != null && !frequencyInput.hasFocus()) frequencyInput.setText(String.valueOf(hz));
        if (frequencySlider != null) frequencySlider.setProgress(hz - MIN_HZ);
    }

    private void startTone() {
        if (playing) return;
        int minBytes = AudioTrack.getMinBufferSize(OUTPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minBytes <= 0) {
            playbackStatus.setText("音声出力を初期化できません");
            return;
        }
        int bufferBytes = Math.max(minBytes, 4096);
        try {
            audioTrack = new AudioTrack(AudioManager.STREAM_MUSIC, OUTPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes, AudioTrack.MODE_STREAM);
            if (audioTrack.getState() != AudioTrack.STATE_INITIALIZED) {
                audioTrack.release();
                audioTrack = null;
                playbackStatus.setText("音声出力を初期化できません");
                return;
            }
            audioTrack.play();
            playing = true;
            playbackStatus.setText("● 再生中");
            playButton.setEnabled(false);
            stopButton.setEnabled(true);
            audioThread = new Thread(() -> {
                short[] samples = new short[1024];
                double phase = 0.0;
                while (playing) {
                    double hz = currentFrequency;
                    double level = amplitude;
                    for (int i = 0; i < samples.length; i++) {
                        samples[i] = (short) (Math.sin(phase) * level * 32767.0);
                        phase += 2.0 * Math.PI * hz / OUTPUT_SAMPLE_RATE;
                        if (phase >= 2.0 * Math.PI) phase -= 2.0 * Math.PI;
                    }
                    AudioTrack track = audioTrack;
                    if (track == null) break;
                    try {
                        int written = track.write(samples, 0, samples.length, AudioTrack.WRITE_BLOCKING);
                        if (written < 0) break;
                    } catch (IllegalStateException ex) {
                        break;
                    }
                }
            }, "FrequencyTone");
            audioThread.start();
        } catch (Exception e) {
            playing = false;
            playbackStatus.setText("再生エラー：" + e.getClass().getSimpleName());
            if (audioTrack != null) {
                try { audioTrack.release(); } catch (Exception ignored) {}
                audioTrack = null;
            }
        }
    }

    private void stopTone() {
        playing = false;
        AudioTrack oldTrack = audioTrack;
        audioTrack = null;
        if (oldTrack != null) {
            try { oldTrack.pause(); } catch (Exception ignored) {}
            try { oldTrack.flush(); } catch (Exception ignored) {}
            try { oldTrack.stop(); } catch (Exception ignored) {}
        }
        Thread oldThread = audioThread;
        audioThread = null;
        if (oldThread != null && oldThread != Thread.currentThread()) {
            try { oldThread.join(250); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        if (oldTrack != null) {
            try { oldTrack.release(); } catch (Exception ignored) {}
        }
        Runnable updateUi = () -> {
            if (playbackStatus != null) playbackStatus.setText("● 停止中");
            if (playButton != null) playButton.setEnabled(true);
            if (stopButton != null) stopButton.setEnabled(false);
        };
        if (Looper.myLooper() == Looper.getMainLooper()) updateUi.run();
        else runOnUiThread(updateUi);
    }

    private void requestAndStartScan() {
        if (Build.VERSION.SDK_INT >= 23 &&
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_PERMISSION_REQUEST);
            return;
        }
        startScan();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == MIC_PERMISSION_REQUEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startScan();
            } else {
                scanStatus.setText("マイクが許可されていないため測定できません。");
            }
        }
    }

    private boolean supportsUnprocessedCapture() {
        if (Build.VERSION.SDK_INT < 24) return false;
        AudioManager manager = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (manager == null) return false;
        String property = manager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED);
        return "true".equalsIgnoreCase(property);
    }

    private int[] preferredCaptureSources() {
        if (supportsUnprocessedCapture()) {
            return new int[]{MediaRecorder.AudioSource.UNPROCESSED,
                    MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC};
        }
        return new int[]{MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC};
    }

    private String captureSourceName(int source) {
        if (source == MediaRecorder.AudioSource.UNPROCESSED) return "UNPROCESSED（未加工入力）";
        if (source == MediaRecorder.AudioSource.VOICE_RECOGNITION) return "VOICE_RECOGNITION（音声処理を抑えた入力）";
        return "MIC（標準入力）";
    }

    private AudioRecord openRecorder(int rate, int[] selectedSource) {
        int minBuffer = AudioRecord.getMinBufferSize(rate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minBuffer <= 0) return null;
        int bufferBytes = Math.max(minBuffer * 2, rate / 2);
        for (int source : preferredCaptureSources()) {
            AudioRecord candidate = null;
            try {
                candidate = new AudioRecord(source, rate, AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, bufferBytes);
                if (candidate.getState() == AudioRecord.STATE_INITIALIZED) {
                    selectedSource[0] = source;
                    return candidate;
                }
            } catch (Exception ignored) {
                // Try the next capture preset.
            }
            if (candidate != null) {
                try { candidate.release(); } catch (Exception ignored) {}
            }
        }
        return null;
    }

    private String probeInputRates() {
        int[] rates = {96000, 48000, 44100};
        java.util.ArrayList<Integer> accepted = new java.util.ArrayList<>();
        int highest = 0;
        for (int rate : rates) {
            int[] source = new int[]{MediaRecorder.AudioSource.MIC};
            AudioRecord probe = openRecorder(rate, source);
            if (probe != null) {
                int configured = probe.getSampleRate();
                accepted.add(configured);
                highest = Math.max(highest, configured);
                try { probe.release(); } catch (Exception ignored) {}
            }
        }
        StringBuilder result = new StringBuilder();
        if (accepted.isEmpty()) {
            result.append("録音入力レート：初期化できませんでした");
        } else {
            result.append("AudioRecordで初期化できた設定：");
            for (int i = 0; i < accepted.size(); i++) {
                if (i > 0) result.append(" / ");
                result.append(String.format(Locale.US, "%,d Hz", accepted.get(i)));
            }
            result.append(String.format(Locale.US,
                    "\n最高設定値のナイキスト上限：%,d Hz（API設定上の理論値）", highest / 2));
        }
        result.append("\n未加工入力対応：").append(supportsUnprocessedCapture() ? "OSが対応を通知" : "OSから対応通知なし");
        return result.toString();
    }

    private void requestAndStartScan() {
        if (Build.VERSION.SDK_INT >= 23 &&
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_PERMISSION_REQUEST);
            return;
        }
        startScan();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == MIC_PERMISSION_REQUEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startScan();
            } else {
                scanStatus.setText("マイクが許可されていないため測定できません。");
                micInfo.setText("マイク情報：権限がありません。");
            }
        }
    }

    private void startScan() {
        if (scanThread != null && scanThread.isAlive()) return;

        final int restoreFrequency = (int) currentFrequency;
        final double restoreAmplitude = amplitude;
        stopTone();
        amplitude = 0.04; // low digital level for the acoustic loopback test
        currentFrequency = 1000;
        scanButton.setEnabled(false);
        minResult.setText("最小：測定中");
        maxResult.setText("最大：測定中");
        scanStatus.setText("マイク入力を調査中…");
        micInfo.setText(probeInputRates());
        startTone();
        if (!playing) {
            amplitude = restoreAmplitude;
            updateFrequency(restoreFrequency);
            scanButton.setEnabled(true);
            scanStatus.setText("テスト音を開始できませんでした。");
            return;
        }

        scanThread = new Thread(() -> {
            AudioRecord recorder = null;
            int selectedSource = MediaRecorder.AudioSource.MIC;
            int captureRate = 48000;
            java.util.ArrayList<Integer> detected = new java.util.ArrayList<>();
            java.util.ArrayList<Integer> ultrasonicDetected = new java.util.ArrayList<>();
            int[] testFrequencies = {
                    100, 150, 200, 300, 400, 500, 700, 1000, 1500, 2000,
                    3000, 4000, 5000, 6000, 7000, 8000, 9000, 10000, 11000, 12000,
                    13000, 14000, 15000, 16000, 17000, 18000, 18500, 19000, 19500,
                    20000, 20250, 20500, 20750, 21000, 21250, 21500, 21750, 22000
            };
            try {
                int[] sourceBox = new int[]{MediaRecorder.AudioSource.MIC};
                recorder = openRecorder(48000, sourceBox);
                if (recorder == null) {
                    recorder = openRecorder(44100, sourceBox);
                    if (recorder == null) recorder = openRecorder(96000, sourceBox);
                }
                if (recorder == null) throw new IllegalStateException("48kHz/44.1kHz/96kHzの録音入力を初期化できません");
                selectedSource = sourceBox[0];
                captureRate = recorder.getSampleRate();
                recorder.startRecording();
                if (recorder.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                    throw new IllegalStateException("マイク録音を開始できません");
                }

                final String sourceText = captureSourceName(selectedSource);
                final int rateText = captureRate;
                runOnUiThread(() -> micInfo.setText(
                        "測定中の入力：" + sourceText + "\n録音ストリーム設定：" +
                                String.format(Locale.US, "%,d Hz（ナイキスト %,d Hz）", rateText, rateText / 2) +
                                "\n" + micInfo.getText()));

                short[] discard = new short[4096];
                short[] data = new short[8192];
                for (int i = 0; i < testFrequencies.length; i++) {
                    final int hz = testFrequencies[i];
                    currentFrequency = hz;
                    final int progress = i + 1;
                    runOnUiThread(() -> scanStatus.setText(String.format(Locale.US,
                            "測定中 %d / %d：%,d Hz", progress, testFrequencies.length, hz)));

                    // Let the playback pipeline settle, discard old samples, then analyze a fresh block.
                    Thread.sleep(90);
                    int discarded = recorder.read(discard, 0, discard.length, AudioRecord.READ_BLOCKING);
                    int read = recorder.read(data, 0, data.length, AudioRecord.READ_BLOCKING);
                    if (discarded > 0 && read == data.length &&
                            detectTone(data, read, hz, captureRate)) {
                        detected.add(hz);
                        if (hz >= 20000) ultrasonicDetected.add(hz);
                    }
                }
            } catch (Exception e) {
                final String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                runOnUiThread(() -> scanStatus.setText("測定できませんでした：" + message));
            } finally {
                stopTone();
                if (recorder != null) {
                    try { recorder.stop(); } catch (Exception ignored) {}
                    try { recorder.release(); } catch (Exception ignored) {}
                }
                amplitude = restoreAmplitude;
                currentFrequency = restoreFrequency;
                final boolean found = !detected.isEmpty();
                final int minHz = found ? detected.get(0) : 0;
                final int maxHz = found ? detected.get(detected.size() - 1) : 0;
                final StringBuilder ultraText = new StringBuilder();
                if (ultrasonicDetected.isEmpty()) {
                    ultraText.append("20kHz超：未検出");
                } else {
                    ultraText.append(String.format(Locale.US, "20kHz超：%,d～%,d Hz",
                            ultrasonicDetected.get(0), ultrasonicDetected.get(ultrasonicDetected.size() - 1)));
                }
                runOnUiThread(() -> {
                    updateFrequency(restoreFrequency);
                    if (found) {
                        minResult.setText(String.format(Locale.US, "検出最小：%,d Hz", minHz));
                        maxResult.setText(String.format(Locale.US, "検出最大：%,d Hz", maxHz));
                        scanStatus.setText("検出：" + detected.size() + " / " + testFrequencies.length +
                                "点\n" + ultraText + "\n未検出はマイク非対応とは限りません。スピーカー・距離・音量・OS処理の影響があります。");
                    } else if (!scanStatus.getText().toString().startsWith("測定できませんでした")) {
                        minResult.setText("検出最小：なし");
                        maxResult.setText("検出最大：なし");
                        scanStatus.setText("テスト音を検出できませんでした。端末のメディア音量を少し上げ、マイクとスピーカーを近づけて再測定してください。");
                    }
                    scanButton.setEnabled(true);
                });
            }
        }, "FrequencyScan");
        scanThread.start();
    }

    private boolean detectTone(short[] samples, int length, int targetHz, int sampleRate) {
        double target = goertzelAmplitude(samples, length, targetHz, sampleRate);
        double offset = Math.max(60.0, targetHz * 0.004);
        double sideA = goertzelAmplitude(samples, length, Math.max(30.0, targetHz - offset), sampleRate);
        double sideB = goertzelAmplitude(samples, length, Math.min(sampleRate / 2.0 - 30.0, targetHz + offset), sampleRate);
        double localNoise = Math.max(sideA, sideB);
        return target > 0.000035 && target > localNoise * 1.8;
    }

    // Hann-windowed Goertzel measurement at an exact frequency, avoiding nearest-bin rounding.
    private double goertzelAmplitude(short[] samples, int length, double frequency, int sampleRate) {
        int n = Math.min(length, 8192);
        if (n < 1024 || frequency <= 0 || frequency >= sampleRate / 2.0) return 0.0;
        double mean = 0.0;
        for (int i = 0; i < n; i++) mean += samples[i] / 32768.0;
        mean /= n;

        double omega = 2.0 * Math.PI * frequency / sampleRate;
        double coeff = 2.0 * Math.cos(omega);
        double q1 = 0.0, q2 = 0.0, windowSum = 0.0;
        for (int i = 0; i < n; i++) {
            double window = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * i / (n - 1));
            double x = (samples[i] / 32768.0 - mean) * window;
            double q0 = coeff * q1 - q2 + x;
            q2 = q1;
            q1 = q0;
            windowSum += window;
        }
        double power = q1 * q1 + q2 * q2 - coeff * q1 * q2;
        return 2.0 * Math.sqrt(Math.max(0.0, power)) / Math.max(1.0, windowSum);
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(17), dp(17), dp(17), dp(17));
        box.setBackground(roundRect(Color.rgb(22, 31, 50), Color.rgb(43, 57, 82), 20));
        return box;
    }

    private GradientDrawable roundRect(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private Button button(String value, int background, int foreground) {
        Button b = new Button(this);
        b.setText(value);
        b.setTextSize(14);
        b.setAllCaps(false);
        b.setTextColor(foreground);
        b.setBackground(roundRect(background, background, 12));
        return b;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private void addGap(LinearLayout parent, int heightDp) {
        View gap = new View(this);
        parent.addView(gap, new LinearLayout.LayoutParams(1, dp(heightDp)));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        stopTone();
        if (scanThread != null) scanThread.interrupt();
        super.onDestroy();
    }
}
