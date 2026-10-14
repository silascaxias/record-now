package com.silas.screenrecorder;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Surface;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

final class RecorderEngine {
    interface Listener {
        void onFinished(File output, Throwable error);
        void onProjectionStopped();
    }

    static final int AUDIO_NONE = 0;
    static final int AUDIO_MIC = 1;
    static final int AUDIO_DEVICE = 2;
    private static final int SAMPLE_RATE = 44_100;

    private final Context context;
    private final MediaProjection projection;
    private final File output;
    private final int width;
    private final int height;
    private final int density;
    private final int bitrate;
    private final int audioMode;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean pause = new AtomicBoolean(false);
    private final PauseClock pauseClock = new PauseClock();

    private MediaCodec videoCodec;
    private MediaCodec audioCodec;
    private AudioRecord audioRecord;
    private Surface inputSurface;
    private VirtualDisplay virtualDisplay;
    private Muxer muxer;
    private Thread worker;

    RecorderEngine(Context context, MediaProjection projection, File output,
                   int width, int height, int density, int bitrate, int audioMode,
                   Listener listener) {
        this.context = context.getApplicationContext();
        this.projection = projection;
        this.output = output;
        this.width = width;
        this.height = height;
        this.density = density;
        this.bitrate = bitrate;
        this.audioMode = audioMode;
        this.listener = listener;
    }

    void start() throws Exception {
        boolean withAudio = audioMode != AUDIO_NONE;
        muxer = new Muxer(output, withAudio);

        MediaFormat video = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height);
        video.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
        video.setInteger(MediaFormat.KEY_BIT_RATE, bitrate);
        video.setInteger(MediaFormat.KEY_FRAME_RATE, 30);
        video.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        videoCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
        videoCodec.configure(video, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        inputSurface = videoCodec.createInputSurface();

        if (withAudio) prepareAudio();

        projection.registerCallback(new MediaProjection.Callback() {
            @Override public void onStop() {
                requestStop();
                main.post(listener::onProjectionStopped);
            }
        }, main);

        videoCodec.start();
        if (audioCodec != null) audioCodec.start();
        if (audioRecord != null) audioRecord.startRecording();
        virtualDisplay = projection.createVirtualDisplay(
                "RecordNow", width, height, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                inputSurface, null, null);

        running.set(true);
        worker = new Thread(this::encodeLoop, "record-now-encoder");
        worker.start();
    }

    private void prepareAudio() throws Exception {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            throw new SecurityException("Permissão de áudio não concedida");
        }
        int channelMask = AudioFormat.CHANNEL_IN_MONO;
        int min = AudioRecord.getMinBufferSize(SAMPLE_RATE, channelMask, AudioFormat.ENCODING_PCM_16BIT);
        int bufferSize = Math.max(min * 2, 16_384);
        AudioFormat pcm = new AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(channelMask)
                .build();

        if (audioMode == AUDIO_DEVICE) {
            if (Build.VERSION.SDK_INT < 29) throw new IllegalStateException("Áudio interno requer Android 10+");
            AudioPlaybackCaptureConfiguration capture = new AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build();
            audioRecord = new AudioRecord.Builder()
                    .setAudioFormat(pcm)
                    .setBufferSizeInBytes(bufferSize)
                    .setAudioPlaybackCaptureConfig(capture)
                    .build();
        } else {
            audioRecord = new AudioRecord.Builder()
                    .setAudioSource(MediaRecorder.AudioSource.MIC)
                    .setAudioFormat(pcm)
                    .setBufferSizeInBytes(bufferSize)
                    .build();
        }
        if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
            throw new IllegalStateException("Não foi possível inicializar a captura de áudio");
        }

        MediaFormat aac = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, 1);
        aac.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        aac.setInteger(MediaFormat.KEY_BIT_RATE, 128_000);
        aac.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, bufferSize);
        audioCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
        audioCodec.configure(aac, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
    }

    void setPaused(boolean value) {
        if (!running.get() || pause.get() == value) return;
        pause.set(value);
        if (value) pauseClock.begin(); else pauseClock.end();
    }

    boolean isPaused() { return pause.get(); }

    void requestStop() {
        if (running.compareAndSet(true, false) && pause.getAndSet(false)) pauseClock.end();
    }

    /** Releases partially prepared resources when start() fails before the worker owns them. */
    void abortStart() {
        running.set(false);
        releaseAll();
    }

    private void encodeLoop() {
        Throwable failure = null;
        boolean videoEos = false;
        boolean audioEos = audioCodec == null;
        boolean videoInputEnded = false;
        boolean audioInputEnded = audioCodec == null;
        try {
            MediaCodec.BufferInfo videoInfo = new MediaCodec.BufferInfo();
            MediaCodec.BufferInfo audioInfo = new MediaCodec.BufferInfo();
            while (!videoEos || !audioEos) {
                if (running.get()) {
                    if (audioCodec != null) feedAudio(false);
                } else {
                    if (!videoInputEnded) {
                        videoInputEnded = true;
                        videoCodec.signalEndOfInputStream();
                        if (audioRecord != null) {
                            try { audioRecord.stop(); } catch (Exception ignored) { }
                        }
                    }
                    if (!audioInputEnded) audioInputEnded = feedAudio(true);
                }

                videoEos = drain(videoCodec, videoInfo, true, videoEos);
                if (audioCodec != null) audioEos = drain(audioCodec, audioInfo, false, audioEos);
                if (running.get()) Thread.sleep(3);
            }
        } catch (Throwable error) {
            failure = error;
        } finally {
            releaseAll();
            Throwable finalFailure = failure;
            main.post(() -> listener.onFinished(output, finalFailure));
        }
    }

    private boolean feedAudio(boolean end) {
        int index = audioCodec.dequeueInputBuffer(10_000);
        if (index < 0) return false;
        ByteBuffer input = audioCodec.getInputBuffer(index);
        if (input == null) {
            audioCodec.queueInputBuffer(index, 0, 0, System.nanoTime() / 1_000,
                    end ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
            return end;
        }
        input.clear();
        if (end) {
            audioCodec.queueInputBuffer(index, 0, 0, System.nanoTime() / 1_000,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM);
            return true;
        }
        int read = audioRecord.read(input, input.remaining(), AudioRecord.READ_NON_BLOCKING);
        if (read < 0) read = 0;
        if (pause.get()) read = 0;
        audioCodec.queueInputBuffer(index, 0, read, System.nanoTime() / 1_000, 0);
        return false;
    }

    private boolean drain(MediaCodec codec, MediaCodec.BufferInfo info, boolean video, boolean alreadyEos) {
        if (alreadyEos) return true;
        while (true) {
            int index = codec.dequeueOutputBuffer(info, 0);
            if (index == MediaCodec.INFO_TRY_AGAIN_LATER) return false;
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                muxer.addTrack(video, codec.getOutputFormat());
                continue;
            }
            if (index < 0) continue;
            ByteBuffer data = codec.getOutputBuffer(index);
            boolean config = (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0;
            if (!config && info.size > 0 && data != null && !pause.get()) {
                data.position(info.offset);
                data.limit(info.offset + info.size);
                muxer.write(video, data, info, pauseClock.totalMicros());
            }
            boolean eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
            codec.releaseOutputBuffer(index, false);
            if (eos) return true;
        }
    }

    private void releaseAll() {
        try { if (virtualDisplay != null) virtualDisplay.release(); } catch (Exception ignored) { }
        try { if (inputSurface != null) inputSurface.release(); } catch (Exception ignored) { }
        try { if (videoCodec != null) videoCodec.stop(); } catch (Exception ignored) { }
        try { if (videoCodec != null) videoCodec.release(); } catch (Exception ignored) { }
        try { if (audioCodec != null) audioCodec.stop(); } catch (Exception ignored) { }
        try { if (audioCodec != null) audioCodec.release(); } catch (Exception ignored) { }
        try { if (audioRecord != null) audioRecord.release(); } catch (Exception ignored) { }
        try { if (muxer != null) muxer.close(); } catch (Exception ignored) { }
        try { projection.stop(); } catch (Exception ignored) { }
    }

    private static final class PauseClock {
        private long pauseStartNs;
        private long pausedNs;
        synchronized void begin() { pauseStartNs = System.nanoTime(); }
        synchronized void end() {
            if (pauseStartNs != 0) pausedNs += System.nanoTime() - pauseStartNs;
            pauseStartNs = 0;
        }
        synchronized long totalMicros() { return pausedNs / 1_000; }
    }

    private static final class Muxer {
        private final MediaMuxer muxer;
        private final boolean expectAudio;
        private int videoTrack = -1;
        private int audioTrack = -1;
        private boolean started;
        private long videoOrigin = -1;
        private long audioOrigin = -1;

        Muxer(File file, boolean expectAudio) throws Exception {
            this.expectAudio = expectAudio;
            muxer = new MediaMuxer(file.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        }

        synchronized void addTrack(boolean video, MediaFormat format) {
            if (video && videoTrack < 0) videoTrack = muxer.addTrack(format);
            if (!video && audioTrack < 0) audioTrack = muxer.addTrack(format);
            if (!started && videoTrack >= 0 && (!expectAudio || audioTrack >= 0)) {
                muxer.start();
                started = true;
            }
        }

        synchronized void write(boolean video, ByteBuffer data, MediaCodec.BufferInfo source, long pausedUs) {
            if (!started) return;
            long origin = video ? videoOrigin : audioOrigin;
            if (origin < 0) {
                origin = source.presentationTimeUs;
                if (video) videoOrigin = origin; else audioOrigin = origin;
            }
            MediaCodec.BufferInfo adjusted = new MediaCodec.BufferInfo();
            adjusted.set(source.offset, source.size,
                    Math.max(0, source.presentationTimeUs - origin - pausedUs), source.flags);
            muxer.writeSampleData(video ? videoTrack : audioTrack, data, adjusted);
        }

        synchronized void close() {
            if (started) {
                try { muxer.stop(); } catch (Exception ignored) { }
            }
            muxer.release();
        }
    }
}
