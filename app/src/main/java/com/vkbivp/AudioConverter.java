package com.vkbivp;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Locale;

/**
 * 本地音频格式转换：先由设备解码器把源音频解码为 16bit PCM，
 * 再封装为 WAV，或用 AAC 编码器封装为 m4a。
 * 不支持的源编码 / 编码器缺失时通过回调返回明确错误，不抛到 UI 层崩溃。
 */
public class AudioConverter {

    private static final String TAG = "AudioConverter";

    public interface Callback {
        void onSuccess(String outPath);
        void onError(String message);
    }

    private static class PcmData {
        byte[] pcm;
        int sampleRate;
        int channels;
        int bitsPerSample = 16;
    }

    public static void convert(final Context ctx, final Uri uri, final String targetFormat,
                               final File outDir, final Callback cb) {
        new Thread(() -> {
            try {
                PcmData pcm = decodeToPcm(ctx, uri);
                if (pcm.pcm.length == 0) {
                    cb.onError("未能解码出音频数据");
                    return;
                }
                if (!outDir.exists()) outDir.mkdirs();
                File out;
                if ("aac".equalsIgnoreCase(targetFormat) || "m4a".equalsIgnoreCase(targetFormat)) {
                    out = new File(outDir, buildOutName(uri, "m4a"));
                    encodeAac(pcm, out);
                } else {
                    out = new File(outDir, buildOutName(uri, "wav"));
                    writeWav(pcm, out);
                }
                cb.onSuccess(out.getAbsolutePath());
            } catch (Throwable t) {
                Log.e(TAG, "convert failed", t);
                cb.onError(t.getMessage() != null ? t.getMessage() : "转换失败");
            }
        }).start();
    }

    // 解码源音频为 16bit PCM
    private static PcmData decodeToPcm(Context ctx, Uri uri) throws IOException {
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        ByteArrayOutputStream pcmOut = new ByteArrayOutputStream();
        int sampleRate = 44100;
        int channels = 1;
        try {
            extractor.setDataSource(ctx, uri, null);
            int trackIndex = -1;
            MediaFormat srcFormat = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    trackIndex = i;
                    srcFormat = f;
                    break;
                }
            }
            if (trackIndex < 0) throw new IOException("未找到音频轨道");
            extractor.selectTrack(trackIndex);

            String mime = srcFormat.getString(MediaFormat.KEY_MIME);
            sampleRate = srcFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)
                    ? srcFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) : sampleRate;
            channels = srcFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                    ? srcFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : channels;

            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(srcFormat, null, null, 0);
            codec.start();

            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean eos = false;
            while (!eos) {
                int inIndex = codec.dequeueInputBuffer(10000);
                if (inIndex >= 0) {
                    ByteBuffer inBuf = codec.getInputBuffer(inIndex);
                    int size = extractor.readSampleData(inBuf, 0);
                    if (size < 0) {
                        codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                        eos = true;
                    } else {
                        codec.queueInputBuffer(inIndex, 0, size, extractor.getSampleTime(), 0);
                        extractor.advance();
                    }
                }
                int outIndex = codec.dequeueOutputBuffer(info, 10000);
                while (outIndex >= 0) {
                    if (info.size > 0) {
                        ByteBuffer outBuf = codec.getOutputBuffer(outIndex);
                        byte[] chunk = new byte[info.size];
                        outBuf.get(chunk);
                        pcmOut.write(chunk);
                    }
                    codec.releaseOutputBuffer(outIndex, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        eos = true;
                        break;
                    }
                    outIndex = codec.dequeueOutputBuffer(info, 0);
                }
            }
        } finally {
            if (codec != null) {
                try { codec.stop(); codec.release(); } catch (Exception ignored) {}
            }
            try { extractor.release(); } catch (Exception ignored) {}
        }

        PcmData pcm = new PcmData();
        pcm.pcm = pcmOut.toByteArray();
        pcm.sampleRate = sampleRate;
        pcm.channels = channels;
        pcm.bitsPerSample = 16;
        return pcm;
    }

    // 封装 WAV（纯 Java，可靠）
    private static void writeWav(PcmData pcm, File out) throws IOException {
        long dataLen = pcm.pcm.length;
        long byteRate = pcm.sampleRate * pcm.channels * pcm.bitsPerSample / 8;
        int blockAlign = pcm.channels * pcm.bitsPerSample / 8;
        ByteBuffer header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        header.put("RIFF".getBytes());
        header.putInt((int) (36 + dataLen));
        header.put("WAVE".getBytes());
        header.put("fmt ".getBytes());
        header.putInt(16);
        header.putShort((short) 1); // PCM
        header.putShort((short) pcm.channels);
        header.putInt(pcm.sampleRate);
        header.putInt((int) byteRate);
        header.putShort((short) blockAlign);
        header.putShort((short) pcm.bitsPerSample);
        header.put("data".getBytes());
        header.putInt((int) dataLen);

        FileOutputStream fos = new FileOutputStream(out);
        fos.write(header.array());
        fos.write(pcm.pcm);
        fos.flush();
        fos.close();
    }

    // AAC 编码并封装为 m4a；设备无可用 AAC 编码器时抛异常由上层提示
    private static void encodeAac(PcmData pcm, File out) throws IOException {
        MediaCodec encoder = null;
        MediaMuxer muxer = null;
        try {
            MediaFormat format = MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC, pcm.sampleRate, pcm.channels);
            format.setInteger(MediaFormat.KEY_BIT_RATE, 128_000);
            format.setInteger(MediaFormat.KEY_AAC_PROFILE,
                    MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, pcm.pcm.length);

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            encoder.start();

            muxer = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int trackIndex = -1;
            boolean muxerStarted = false;

            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            ByteBuffer pcmBuf = ByteBuffer.wrap(pcm.pcm);
            long pts = 0;
            boolean inputEos = false;

            while (true) {
                if (!inputEos) {
                    int inIndex = encoder.dequeueInputBuffer(10000);
                    if (inIndex >= 0) {
                        ByteBuffer inBuf = encoder.getInputBuffer(inIndex);
                        int capacity = inBuf.capacity();
                        int avail = Math.min(capacity, pcmBuf.remaining());
                        if (avail > 0) {
                            byte[] chunk = new byte[avail];
                            pcmBuf.get(chunk);
                            inBuf.clear();
                            inBuf.put(chunk);
                            long frameDurUs = (long) (1_000_000.0 * avail
                                    / (pcm.sampleRate * pcm.channels * 2));
                            encoder.queueInputBuffer(inIndex, 0, avail, pts, 0);
                            pts += frameDurUs;
                        } else {
                            encoder.queueInputBuffer(inIndex, 0, 0, pts,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputEos = true;
                        }
                    }
                }

                int outIndex = encoder.dequeueOutputBuffer(info, 10000);
                if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (inputEos) break;
                    continue;
                } else if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (!muxerStarted) {
                        trackIndex = muxer.addTrack(encoder.getOutputFormat());
                        muxer.start();
                        muxerStarted = true;
                    }
                } else if (outIndex >= 0) {
                    ByteBuffer outBuf = encoder.getOutputBuffer(outIndex);
                    if (info.size > 0 && muxerStarted) {
                        ByteBuffer copied = ByteBuffer.allocateDirect(info.size);
                        outBuf.position(info.offset);
                        outBuf.limit(info.offset + info.size);
                        copied.put(outBuf);
                        copied.position(0);
                        muxer.writeSampleData(trackIndex, copied, info);
                    }
                    encoder.releaseOutputBuffer(outIndex, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
                }
            }
        } finally {
            if (muxer != null) {
                try { muxer.stop(); muxer.release(); } catch (Exception ignored) {}
            }
            if (encoder != null) {
                try { encoder.stop(); encoder.release(); } catch (Exception ignored) {}
            }
        }
    }

    private static String buildOutName(Uri uri, String ext) {
        String base = "audio_" + System.currentTimeMillis();
        try {
            String last = uri.getLastPathSegment();
            if (last != null) {
                int dot = last.lastIndexOf('.');
                if (dot > 0) base = last.substring(0, dot);
            }
        } catch (Exception ignored) {}
        return base.replaceAll("[^a-zA-Z0-9_\\-\\u4e00-\\u9fa5]", "_") + "." + ext;
    }
}
